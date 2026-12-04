package ca.ubc.chupa.server;

import ca.ubc.chupa.model.OccupancyRepository;
import ca.ubc.chupa.model.StudySpotRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** JUnit 5 HTTP tests using a temporary, real occupancy repository. No Mockito. */
class OccupancyApiTest {

    @TempDir
    Path temporaryDirectory;

    private StudySpotRepository spots;
    private OccupancyRepository occupancy;
    private StudySpotServer server;
    private final ObjectMapper mapper = new ObjectMapper();
    private final HttpClient client = HttpClient.newHttpClient();
    private Path storagePath;
    private int port;
    private String spotId;

    @BeforeEach
    void setUp() throws Exception {
        spots = StudySpotRepository.load(Path.of("data", "study_spaces.json"));
        assertFalse(spots.getAll().isEmpty());
        spotId = spots.getAll().get(0).getId();
        storagePath = temporaryDirectory.resolve("occupancy_reports.json");
        occupancy = new OccupancyRepository(spots, storagePath);
        occupancy.load();

        try (ServerSocket socket = new ServerSocket(0)) {
            port = socket.getLocalPort();
        }
        server = new StudySpotServer(spots, occupancy, port);
        server.start();
    }

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.stop();
        }
    }

    @Test
    void acceptsValidReport() throws Exception {
        HttpResponse<String> response = post(spotId, "{\"level\":\"LOW\"}");

        assertEquals(201, response.statusCode());
        JsonNode result = mapper.readTree(response.body());
        assertTrue(result.hasNonNull("id"));
        assertEquals(spotId, result.get("spotId").asText());
        assertEquals("LOW", result.get("level").asText());
        assertTrue(result.hasNonNull("timestamp"));
        assertEquals(1, occupancy.getReports(spotId).size());
    }

    @Test
    void rejectsInvalidOrMissingLevel() throws Exception {
        assertEquals(400, post(spotId, "{\"level\":\"UNKNOWN\"}").statusCode());
        assertEquals(400, post(spotId, "{\"level\":\"INVALID\"}").statusCode());
        assertEquals(400, post(spotId, "{}").statusCode());
        assertEquals(400, post(spotId, "{\"level\":3}").statusCode());
        assertTrue(occupancy.getReports(spotId).isEmpty());
    }

    @Test
    void rejectsMalformedJson() throws Exception {
        assertEquals(400, post(spotId, "{broken").statusCode());
        assertTrue(occupancy.getReports(spotId).isEmpty());
    }

    @Test
    void returns404ForUnknownStudySpace() throws Exception {
        assertEquals(404, post("nonexistent-study-spot", "{\"level\":\"LOW\"}").statusCode());
    }

    @Test
    void reportsSurviveReloadFromDisk() throws Exception {
        assertEquals(201, post(spotId, "{\"level\":\"HIGH\"}").statusCode());
        OccupancyRepository reloaded = new OccupancyRepository(spots, storagePath);
        reloaded.load();

        assertEquals(1, reloaded.getReports(spotId).size());
        assertEquals("HIGH", reloaded.getReports(spotId).get(0).getLevel().name());
    }

    @Test
    void simultaneousSubmissionsAreAllRetained() throws Exception {
        int count = 12;
        ExecutorService clients = Executors.newFixedThreadPool(8);
        try {
            List<Future<Integer>> statuses = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                statuses.add(clients.submit(() ->
                        post(spotId, "{\"level\":\"MODERATE\"}").statusCode()));
            }
            for (Future<Integer> status : statuses) {
                assertEquals(201, status.get(20, TimeUnit.SECONDS));
            }
        } finally {
            clients.shutdownNow();
        }
        assertEquals(count, occupancy.getReports(spotId).size());

        OccupancyRepository reloaded = new OccupancyRepository(spots, storagePath);
        reloaded.load();
        assertEquals(count, reloaded.getReports(spotId).size());
    }

    private HttpResponse<String> post(String id, String json) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(
                URI.create("http://127.0.0.1:" + port + "/api/spaces/" + id + "/occupancy"))
                .header("Content-Type", "application/json")
                .timeout(Duration.ofSeconds(15))
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }
}
