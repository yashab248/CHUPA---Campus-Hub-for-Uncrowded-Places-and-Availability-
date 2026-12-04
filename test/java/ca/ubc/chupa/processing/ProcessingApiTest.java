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

import static org.junit.jupiter.api.Assertions.*;

/** Integration tests for the occupancy estimate and recommendation HTTP endpoints. */
class ProcessingApiTest {

    @TempDir
    Path temporaryDirectory;

    private StudySpotServer server;
    private String spotId;
    private int port;
    private final ObjectMapper mapper = new ObjectMapper();
    private final HttpClient client = HttpClient.newHttpClient();

    @BeforeEach
    void setUp() throws Exception {
        StudySpotRepository spots = StudySpotRepository.load(Path.of("data", "study_spaces.json"));
        assertFalse(spots.getAll().isEmpty());
        spotId = spots.getAll().get(0).getId();

        OccupancyRepository occupancy = new OccupancyRepository(
                spots, temporaryDirectory.resolve("occupancy_reports.json"));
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
    void noRecentReportsReturnsUnknownEstimate() throws Exception {
        HttpResponse<String> response = get("/api/spaces/" + spotId + "/occupancy");
        assertEquals(200, response.statusCode());
        JsonNode estimate = mapper.readTree(response.body());
        assertEquals(spotId, estimate.get("spotId").asText());
        assertEquals("UNKNOWN", estimate.get("category").asText());
        assertTrue(estimate.get("value").isNull());
        assertEquals(0, estimate.get("reportsUsed").asInt());
        assertFalse(estimate.get("available").asBoolean());
    }

    @Test
    void submittedReportInfluencesEstimate() throws Exception {
        assertEquals(201, post("/api/spaces/" + spotId + "/occupancy",
                "{\"level\":\"HIGH\"}").statusCode());

        HttpResponse<String> response = get("/api/spaces/" + spotId + "/occupancy");
        assertEquals(200, response.statusCode());
        JsonNode estimate = mapper.readTree(response.body());
        assertEquals("HIGH", estimate.get("category").asText());
        assertEquals(3.0, estimate.get("value").asDouble(), 1e-9);
        assertEquals(1, estimate.get("reportsUsed").asInt());
        assertTrue(estimate.get("available").asBoolean());
    }

    @Test
    void missingSpaceReturns404ForEstimate() throws Exception {
        assertEquals(404, get("/api/spaces/nonexistent-study-spot/occupancy").statusCode());
    }

    @Test
    void recommendationsReturnRankedScoresAndStudySpaces() throws Exception {
        HttpResponse<String> response = get("/api/spaces/recommendations?limit=3");
        assertEquals(200, response.statusCode());
        JsonNode results = mapper.readTree(response.body());
        assertTrue(results.isArray());
        assertEquals(3, results.size());
        for (int i = 0; i < results.size(); i++) {
            assertTrue(results.get(i).get("spot").hasNonNull("id"));
            assertTrue(results.get(i).get("score").isNumber());
            assertTrue(results.get(i).get("notes").isArray());
            if (i > 0) {
                assertTrue(results.get(i - 1).get("score").asDouble()
                        >= results.get(i).get("score").asDouble());
            }
        }
    }

    @Test
    void requiredAmenitiesAreRespected() throws Exception {
        HttpResponse<String> response = get(
                "/api/spaces/recommendations?required=CHARGING_OUTLETS&limit=20");
        assertEquals(200, response.statusCode());
        for (JsonNode result : mapper.readTree(response.body())) {
            assertTrue(result.get("spot").get("chargingOutlets").asBoolean());
        }
    }

    @Test
    void invalidRecommendationParametersReturn400() throws Exception {
        assertEquals(400, get("/api/spaces/recommendations?limit=0").statusCode());
        assertEquals(400, get("/api/spaces/recommendations?required=NOT_AN_AMENITY").statusCode());
        assertEquals(400, get("/api/spaces/recommendations?latitude=49.26").statusCode());
        assertEquals(400, get("/api/spaces/recommendations?maxDistanceMeters=1000").statusCode());
    }

    private HttpResponse<String> get(String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(
                URI.create("http://127.0.0.1:" + port + path))
                .timeout(Duration.ofSeconds(10))
                .GET().build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> post(String path, String json) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(
                URI.create("http://127.0.0.1:" + port + path))
                .timeout(Duration.ofSeconds(10))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json)).build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }
}
