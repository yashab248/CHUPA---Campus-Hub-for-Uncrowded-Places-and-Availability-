package ca.ubc.chupa.model;

import static org.junit.jupiter.api.Assertions.*;

import ca.ubc.chupa.model.StudySpot.Crowding;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class OccupancyRepositoryTest {

    private static final String SPOT = "koerner-quiet";

    @TempDir Path tmp;
    private StudySpotRepository spots;
    private Path file;

    @BeforeEach
    void setUp() throws IOException {
        spots = StudySpotRepository.load(Path.of("data", "study_spaces.json"));
        file = tmp.resolve("occupancy.json");
    }

    private OccupancyRepository repo() {
        return new OccupancyRepository(spots, file);
    }

    @Test
    void submitStoresAndReturnsReport() throws IOException {
        OccupancyRepository repo = repo();
        OccupancyReport r = repo.submit(SPOT, Crowding.HIGH);
        assertEquals(Crowding.HIGH, r.getLevel());
        assertEquals(List.of(r), repo.getReports(SPOT));
        assertTrue(repo.getReports("nest-pit").isEmpty());
    }

    @Test
    void rejectsUnknownSpotAndUnknownLevel() {
        OccupancyRepository repo = repo();
        assertThrows(UnknownStudySpotException.class, () -> repo.submit("nope", Crowding.LOW));
        assertThrows(UnknownStudySpotException.class, () -> repo.submit(null, Crowding.LOW));
        assertThrows(IllegalArgumentException.class, () -> repo.submit(SPOT, Crowding.UNKNOWN));
        assertThrows(IllegalArgumentException.class, () -> repo.submit(SPOT, null));
        assertThrows(UnknownStudySpotException.class, () -> repo.getReports("nope"));
    }

    @Test
    void reportsSurviveRestart() throws IOException {
        OccupancyRepository first = repo();
        OccupancyReport a = first.submit(SPOT, Crowding.LOW);
        OccupancyReport b = first.submit("nest-study", Crowding.HIGH);

        OccupancyRepository second = repo();
        second.load();
        assertEquals(List.of(a), second.getReports(SPOT));
        assertEquals(List.of(b), second.getReports("nest-study"));
        assertTrue(second.getWarnings().isEmpty());
    }

    @Test
    void missingOrEmptyFileMeansEmptyStore() throws IOException {
        OccupancyRepository repo = repo();
        repo.load();
        assertTrue(repo.getReports(SPOT).isEmpty());
        Files.write(file, new byte[0]);
        repo.load();
        assertTrue(repo.getReports(SPOT).isEmpty());
    }

    @Test
    void corruptFileIsReportedNotSilentlyOverwritten() throws IOException {
        Files.write(file, "{ definitely not json".getBytes(StandardCharsets.UTF_8));
        assertThrows(IOException.class, () -> repo().load());
        Files.write(file, "{\"a\":1}".getBytes(StandardCharsets.UTF_8));
        assertThrows(IOException.class, () -> repo().load());
    }

    @Test
    void invalidOrphanedAndDuplicateRecordsAreSkippedOnLoad() throws IOException {
        String now = Instant.now().toString();
        String json = "[" +
            "{\"id\":\"1\",\"spotId\":\"" + SPOT + "\",\"level\":\"LOW\",\"timestamp\":\"" + now + "\"}," +
            "{\"id\":\"1\",\"spotId\":\"" + SPOT + "\",\"level\":\"HIGH\",\"timestamp\":\"" + now + "\"}," +
            "{\"id\":\"2\",\"spotId\":\"ghost\",\"level\":\"LOW\",\"timestamp\":\"" + now + "\"}," +
            "{\"id\":\"3\",\"spotId\":\"" + SPOT + "\",\"level\":\"UNKNOWN\",\"timestamp\":\"" + now + "\"}," +
            "{\"id\":\"4\",\"spotId\":\"" + SPOT + "\",\"level\":\"LOW\",\"timestamp\":\"garbage\"}" +
            "]";
        Files.write(file, json.getBytes(StandardCharsets.UTF_8));
        OccupancyRepository repo = repo();
        repo.load();
        assertEquals(1, repo.getReports(SPOT).size());
        assertEquals(4, repo.getWarnings().size());
    }

    @Test
    void expiredReportsArePrunedOnLoad() throws IOException {
        Instant t0 = Instant.parse("2026-11-26T08:00:00Z");
        Clock early = Clock.fixed(t0, ZoneOffset.UTC);
        OccupancyRepository old = new OccupancyRepository(spots, file, early, Duration.ofHours(24));
        old.submit(SPOT, Crowding.HIGH);

        Clock later = Clock.fixed(t0.plus(Duration.ofHours(25)), ZoneOffset.UTC);
        OccupancyRepository fresh = new OccupancyRepository(spots, file, later, Duration.ofHours(24));
        fresh.load();
        assertTrue(fresh.getReports(SPOT).isEmpty());

        OccupancyRepository keep = new OccupancyRepository(spots, file, early, Duration.ofHours(24));
        keep.load();
        assertEquals(1, keep.getReports(SPOT).size());
    }

    @Test
    void failedPersistenceLeavesMemoryUnchanged() throws IOException {
        // Make the "file" a directory so the atomic move cannot replace it.
        Path blocked = tmp.resolve("blocked");
        Files.createDirectories(blocked.resolve("child"));
        OccupancyRepository repo = new OccupancyRepository(spots, blocked);
        assertThrows(IOException.class, () -> repo.submit(SPOT, Crowding.LOW));
        assertTrue(repo.getReports(SPOT).isEmpty());
    }

    @Test
    void inMemoryStoreWorksWithoutFile() throws IOException {
        OccupancyRepository repo = new OccupancyRepository(spots, null);
        repo.submit(SPOT, Crowding.MODERATE);
        assertEquals(1, repo.getReports(SPOT).size());
    }

    @Test
    void concurrentSubmissionsAreAllRetainedAndPersisted() throws Exception {
        int threads = 16, perThread = 10;
        OccupancyRepository repo = repo();
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<?>> futures = new ArrayList<>();
        for (int t = 0; t < threads; t++) {
            futures.add(pool.submit(() -> {
                start.await();
                for (int i = 0; i < perThread; i++) {
                    repo.submit(SPOT, Crowding.MODERATE);
                }
                return null;
            }));
        }
        start.countDown();
        for (Future<?> f : futures) f.get();
        pool.shutdown();

        assertEquals(threads * perThread, repo.getReports(SPOT).size());
        long distinctIds = repo.getReports(SPOT).stream().map(OccupancyReport::getId).distinct().count();
        assertEquals(threads * perThread, distinctIds);

        OccupancyRepository reloaded = repo();
        reloaded.load();
        assertEquals(threads * perThread, reloaded.getReports(SPOT).size());
    }

    @Test
    void readersNeverSeeInconsistentStateDuringWrites() throws Exception {
        OccupancyRepository repo = repo();
        ExecutorService pool = Executors.newFixedThreadPool(4);
        Future<?> writer = pool.submit(() -> {
            for (int i = 0; i < 50; i++) repo.submit(SPOT, Crowding.LOW);
            return null;
        });
        Future<Boolean> reader = pool.submit(() -> {
            int last = 0;
            while (!writer.isDone()) {
                int size = repo.getReports(SPOT).size();
                if (size < last) return false; // count must never go backwards
                last = size;
            }
            return true;
        });
        writer.get();
        assertTrue(reader.get());
        pool.shutdown();
    }
}
