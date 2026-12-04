package ca.ubc.chupa.model;

import static org.junit.jupiter.api.Assertions.*;

import ca.ubc.chupa.model.StudySpot.Crowding;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class StudySpotRepositoryTest {

    @TempDir Path tmp;

    private static String week(String opens, String closes) {
        String[] days = {"MONDAY","TUESDAY","WEDNESDAY","THURSDAY","FRIDAY","SATURDAY","SUNDAY"};
        StringBuilder sb = new StringBuilder("{");
        for (int i = 0; i < days.length; i++) {
            sb.append("\"").append(days[i]).append("\":{\"closed\":false,\"opens\":\"")
              .append(opens).append("\",\"closes\":\"").append(closes).append("\"}");
            if (i < days.length - 1) sb.append(",");
        }
        return sb.append("}").toString();
    }

    private static String record(String id, String name, String crowding) {
        return "{\"id\":\"" + id + "\",\"name\":\"" + name + "\",\"building\":\"B\","
             + "\"individualStudy\":true,\"groupStudy\":false,\"chargingOutlets\":true,"
             + "\"crowding\":\"" + crowding + "\",\"weeklyHours\":" + week("08:00", "22:00") + "}";
    }

    private Path write(String content) throws IOException {
        Path p = tmp.resolve("data.json");
        Files.write(p, content.getBytes(StandardCharsets.UTF_8));
        return p;
    }

    @Test
    void loadsValidRecordsAndFindsById() throws IOException {
        StudySpotRepository repo = StudySpotRepository.load(
                write("[" + record("a", "Alpha", "LOW") + "," + record("b", "Beta", "UNKNOWN") + "]"));
        assertEquals(2, repo.getAll().size());
        assertEquals("Alpha", repo.findById("a").get().getName());
        assertEquals(Crowding.UNKNOWN, repo.findById("b").get().getCrowding());
        assertTrue(repo.findById("zzz").isEmpty());
        assertTrue(repo.findById(null).isEmpty());
    }

    @Test
    void skipsInvalidAndDuplicateRecords() throws IOException {
        StudySpotRepository repo = StudySpotRepository.load(write("[" + record("a", "Alpha", "LOW") + ","
                + record("a", "Dup", "LOW") + "," + record("c", "  ", "LOW") + ","
                + record("d", "Delta", "BOGUS") + "]"));
        assertEquals(1, repo.getAll().size());
        assertEquals(3, repo.getWarnings().size());
    }

    @Test
    void missingFileThrows() {
        assertThrows(IOException.class, () -> StudySpotRepository.load(tmp.resolve("nope.json")));
    }

    @Test
    void malformedJsonThrows() throws IOException {
        Path p = write("{ not json");
        assertThrows(IOException.class, () -> StudySpotRepository.load(p));
    }

    @Test
    void nonArrayThrows() throws IOException {
        Path p = write("{\"id\":\"a\"}");
        assertThrows(IOException.class, () -> StudySpotRepository.load(p));
    }

    @Test
    void noValidRecordsThrows() throws IOException {
        Path p = write("[" + record("", "X", "LOW") + "]");
        assertThrows(IOException.class, () -> StudySpotRepository.load(p));
    }

    @Test
    void returnedListIsUnmodifiable() throws IOException {
        StudySpotRepository repo = StudySpotRepository.load(write("[" + record("a", "Alpha", "LOW") + "]"));
        assertThrows(UnsupportedOperationException.class, () -> repo.getAll().clear());
    }

    @Test
    void sampleDatasetLoadsWithoutWarnings() throws IOException {
        StudySpotRepository repo = StudySpotRepository.load(Path.of("data", "study_spaces.json"));
        assertTrue(repo.getAll().size() >= 15);
        assertTrue(repo.getWarnings().isEmpty(), repo.getWarnings().toString());
    }

    @Test
    void jsonRoundTripPreservesSpot() throws Exception {
        StudySpotRepository repo = StudySpotRepository.load(Path.of("data", "study_spaces.json"));
        StudySpot original = repo.getAll().get(0);
        String json = StudySpotRepository.mapper().writeValueAsString(original);
        StudySpot copy = StudySpotRepository.mapper().readValue(json, StudySpot.class);
        assertEquals(original, copy);
        assertEquals(original.getWeeklyHours(), copy.getWeeklyHours());
    }

    @Test
    void concurrentReadsAreConsistent() throws Exception {
        StudySpotRepository repo = StudySpotRepository.load(
                write("[" + record("a", "Alpha", "LOW") + "," + record("b", "Beta", "LOW") + "]"));
        ExecutorService pool = Executors.newFixedThreadPool(8);
        List<Future<Boolean>> results = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            results.add(pool.submit(() -> {
                for (int j = 0; j < 1000; j++) {
                    if (repo.getAll().size() != 2 || repo.findById("a").isEmpty()) return false;
                }
                return true;
            }));
        }
        for (Future<Boolean> f : results) assertTrue(f.get());
        pool.shutdown();
    }
}
