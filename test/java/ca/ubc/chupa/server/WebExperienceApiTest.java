package ca.ubc.chupa.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import ca.ubc.chupa.model.StudySpotRepository;

/** Tests new browser endpoints without changing the team's original API tests. */
class WebExperienceApiTest {
    @TempDir Path temp;
    private StudySpotServer server;
    private int port;
    private final HttpClient client = HttpClient.newHttpClient();
    private final ObjectMapper mapper = new ObjectMapper();

    @BeforeEach
    void start() throws Exception {
        Path catalog = temp.resolve("study_spaces.json");
        Files.copy(Path.of("data", "study_spaces.json"), catalog, StandardCopyOption.REPLACE_EXISTING);
        StudySpotRepository repo = StudySpotRepository.load(catalog);
        try (ServerSocket s = new ServerSocket(0)) { port = s.getLocalPort(); }
        server = new StudySpotServer(repo, null, port, catalog);
        server.start();
    }

    @AfterEach
    void stop() { if (server != null) server.stop(); }

    @Test
    void servesRealBrowserFrontend() throws Exception {
        HttpResponse<String> r = get("/");
        assertEquals(200, r.statusCode());
        assertTrue(r.body().contains("CHUPA"));
        assertTrue(r.headers().firstValue("Content-Type").orElse("").contains("text/html"));
    }

    @Test
    void servesEnrichedCatalogFromDataset() throws Exception {
        HttpResponse<String> r = get("/api/catalog");
        assertEquals(200, r.statusCode());
        JsonNode catalog = mapper.readTree(r.body());
        assertTrue(catalog.isArray());
        assertEquals(77, catalog.size());
        assertTrue(catalog.get(0).has("accessPolicy"));
        assertTrue(catalog.get(0).has("nearbyFood"));
    }

    @Test
    void calculatesActualJavaRecommendations() throws Exception {
        HttpResponse<String> r = get("/api/web/recommendations?limit=5&mode=group&power=yes&major=Engineering");
        assertEquals(200, r.statusCode());
        JsonNode matches = mapper.readTree(r.body());
        assertTrue(matches.isArray());
        assertFalse(matches.isEmpty());
        assertTrue(matches.size() <= 5);
        assertTrue(matches.get(0).has("engineScore"));
        assertTrue(matches.get(0).has("score"));
    }

    @Test
    void supportsTwentyRankedMatchesWithCalibratedScores() throws Exception {
        JsonNode matches = mapper.readTree(get("/api/web/recommendations?limit=20&mode=individual"
                + "&noise=QUIET&power=yes&priority=quiet&time=afternoon&session=medium").body());
        assertEquals(20, matches.size(), "The UI needs enough eligible results for ranks 11-20");
        java.util.Set<Double> distinct = new java.util.HashSet<>();
        double prior = 100;
        for (JsonNode row : matches) {
            double score = row.path("score").asDouble();
            assertTrue(score < 100, "Without verified availability no fit should be 100%");
            assertTrue(score <= prior, "Results must be returned in ranked order");
            assertEquals("CALIBRATED_FIT_V2", row.path("scoreMethod").asText());
            distinct.add(score);
            prior = score;
        }
        assertTrue(distinct.size() >= 5, "Ranking should distinguish real profile/data differences");
    }

    @Test
    void finalsAdjustmentChangesServerForecast() throws Exception {
        JsonNode regular = mapper.readTree(get("/api/web/busyness?hour=15&finals=false").body());
        JsonNode finals = mapper.readTree(get("/api/web/busyness?hour=15&finals=true").body());
        int a = regular.path("spaces").path("ikb-main-floor").path("percent").asInt();
        int b = finals.path("spaces").path("ikb-main-floor").path("percent").asInt();
        assertTrue(b > a);
        assertEquals(16, finals.path("spaces").path("ikb-main-floor").path("hourly").size());
    }

    @Test
    void persistsCommunityRatingsInTemporaryDataDirectory() throws Exception {
        HttpRequest post = HttpRequest.newBuilder(url("/api/web/ratings"))
                .timeout(Duration.ofSeconds(5))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{\"spotId\":\"ikb-main-floor\",\"rating\":5}"))
                .build();
        HttpResponse<String> submit = client.send(post, HttpResponse.BodyHandlers.ofString());
        assertEquals(201, submit.statusCode());
        JsonNode result = mapper.readTree(get("/api/web/ratings").body());
        assertEquals(5.0, result.path("ikb-main-floor").path("average").asDouble());
        assertEquals(1, result.path("ikb-main-floor").path("count").asInt());
        assertTrue(Files.exists(temp.resolve("community_ratings.json")));
    }

    private URI url(String path) { return URI.create("http://127.0.0.1:" + port + path); }
    private HttpResponse<String> get(String path) throws Exception {
        return client.send(HttpRequest.newBuilder(url(path)).timeout(Duration.ofSeconds(5)).GET().build(),
                HttpResponse.BodyHandlers.ofString());
    }
}
