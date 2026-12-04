package ca.ubc.chupa.server;

import java.net.ServerSocket;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import ca.ubc.chupa.model.StudySpot;
import ca.ubc.chupa.model.StudySpotRepository;

/** HTTP integration tests for StudySpotServer, using JUnit 5 only. */
class StudySpotServerTest {

    // Change this to the actual file accepted by StudySpotRepository.load(Path).
    private static final Path DATA_FILE = Path.of("data", "study_spaces.json");

    private StudySpotRepository repo;
    private StudySpotServer server;
    private int port;
    private final ObjectMapper mapper = new ObjectMapper();

    @BeforeEach
    void setUp() throws Exception {
        repo = StudySpotRepository.load(DATA_FILE);
        try (ServerSocket socket = new ServerSocket(0)) {
            port = socket.getLocalPort();
        }
    }

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.stop();
        }
    }

    @Test
    void constructorRejectsNullRepositoryAndInvalidPort() {
        assertThrows(IllegalArgumentException.class,
                () -> new StudySpotServer(null, port));
        assertThrows(IllegalArgumentException.class,
                () -> new StudySpotServer(repo, 0));
        assertThrows(IllegalArgumentException.class,
                () -> new StudySpotServer(repo, 65536));
    }

    @Test
    void getAllReturnsJsonArray() throws Exception {
        startServer();
        HttpResponse<String> response = request("GET", "/api/spaces");

        assertEquals(200, response.statusCode());
        assertTrue(response.headers().firstValue("Content-Type").orElse("")
                .contains("application/json"));

        JsonNode result = mapper.readTree(response.body());
        assertTrue(result.isArray());
        List<StudySpot> expected = repo.getAll();
        assertEquals(expected.size(), result.size());

        if (!expected.isEmpty()) {
            assertEquals(expected.get(0).getId(), result.get(0).get("id").asText());
            assertEquals(expected.get(0).getName(), result.get(0).get("name").asText());
            assertEquals(7, result.get(0).get("weeklyHours").size());
        }
    }

    @Test
    void getByIdReturnsMatchingStudySpot() throws Exception {
        List<StudySpot> spots = repo.getAll();
        assertFalse(spots.isEmpty(), "The test dataset needs at least one study space");
        StudySpot expected = spots.get(0);
        String id = URLEncoder.encode(expected.getId(), StandardCharsets.UTF_8)
                .replace("+", "%20");

        startServer();
        HttpResponse<String> response = request("GET", "/api/spaces/" + id);

        assertEquals(200, response.statusCode());
        JsonNode actual = mapper.readTree(response.body());
        assertEquals(expected.getId(), actual.get("id").asText());
        assertEquals(expected.getName(), actual.get("name").asText());
    }

    @Test
    void getByIdReturns404WhenMissing() throws Exception {
        startServer();
        String missing = "missing-" + UUID.randomUUID();
        HttpResponse<String> response = request("GET", "/api/spaces/" + missing);

        assertEquals(404, response.statusCode());
        assertTrue(mapper.readTree(response.body()).has("error"));
    }

    @Test
    void rejectsNonGetRequests() throws Exception {
        startServer();
        HttpResponse<String> response = request("POST", "/api/spaces");
        assertEquals(405, response.statusCode());
    }

    @Test
    void cannotStartServerTwice() {
        startServer();
        assertThrows(IllegalStateException.class, () -> server.start());
    }

    @Test
    void stoppingServerTwiceIsAllowed() {
        startServer();
        server.stop();
        server.stop();
    }

    private void startServer() {
        server = new StudySpotServer(repo, port);
        server.start();
    }

    private HttpResponse<String> request(String method, String path) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(
                URI.create("http://127.0.0.1:" + port + path))
                .timeout(Duration.ofSeconds(5));

        if (method.equals("GET")) {
            request.GET();
        } else {
            request.method(method, HttpRequest.BodyPublishers.noBody());
        }

        return HttpClient.newHttpClient().send(
                request.build(), HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void handlesConcurrentGetRequests() throws Exception {
        startServer();

        ExecutorService clients = Executors.newFixedThreadPool(8);

        try {
            List<Future<Integer>> results = new ArrayList<>();

            for (int i = 0; i < 20; i++) {
                results.add(clients.submit(() ->
                        request("GET", "/api/spaces").statusCode()
                ));
            }

            for (Future<Integer> result : results) {
                assertEquals(200, result.get(15, TimeUnit.SECONDS));
            }
        } finally {
            clients.shutdownNow();
        }
    }

}
