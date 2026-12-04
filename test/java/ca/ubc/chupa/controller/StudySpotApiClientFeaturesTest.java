package ca.ubc.chupa.controller;

import ca.ubc.chupa.model.OccupancyReport;
import ca.ubc.chupa.model.StudySpot;
import ca.ubc.chupa.processing.Amenity;
import ca.ubc.chupa.processing.RecommendationRequest;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.DayOfWeek;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** JUnit 5-only tests for occupancy and recommendation client methods. */
class StudySpotApiClientFeaturesTest {
    private HttpServer server;
    private StudySpotApiClient api;

    @AfterEach
    void tearDown() {
        if (server != null) server.stop(0);
    }

    @Test
    void submitsOccupancyAndReadsCreatedReport() throws Exception {
        AtomicReference<String> received = new AtomicReference<>();
        AtomicReference<String> method = new AtomicReference<>();
        AtomicReference<String> path = new AtomicReference<>();
        start(exchange -> {
            method.set(exchange.getRequestMethod());
            path.set(exchange.getRequestURI().getPath());
            received.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            reply(exchange, 201, "{\"id\":\"report-1\",\"spotId\":\"ikb\","
                    + "\"level\":\"HIGH\",\"timestamp\":\"2026-11-27T21:59:19Z\"}");
        });

        OccupancyReport report = api.submitOccupancy("ikb", StudySpot.Crowding.HIGH);
        assertEquals("POST", method.get());
        assertEquals("/api/spaces/ikb/occupancy", path.get());
        assertEquals("report-1", report.getId());
        assertEquals("ikb", report.getSpotId());
        assertEquals(StudySpot.Crowding.HIGH, report.getLevel());
        assertEquals("{\"level\":\"HIGH\"}", received.get());
    }

    @Test
    void rejectsInvalidOccupancyBeforeSending() {
        api = new StudySpotApiClient(URI.create("http://127.0.0.1:8080"));
        assertThrows(IllegalArgumentException.class,
                () -> api.submitOccupancy("ikb", StudySpot.Crowding.UNKNOWN));
        assertThrows(IllegalArgumentException.class,
                () -> api.submitOccupancy(" ", StudySpot.Crowding.LOW));
    }

    @Test
    void fetchesOccupancyEstimate() throws Exception {
        start(exchange -> reply(exchange, 200,
                "{\"spotId\":\"ikb\",\"category\":\"HIGH\","
                + "\"value\":2.8,\"reportsUsed\":2,\"available\":true}"));
        Optional<StudySpotApiClient.OccupancyStatus> result = api.fetchOccupancyEstimate("ikb");
        assertTrue(result.isPresent());
        assertEquals(StudySpot.Crowding.HIGH, result.get().category());
        assertEquals(2.8, result.get().value());
        assertEquals(2, result.get().reportsUsed());
    }

    @Test
    void unknownOccupancySpotReturnsEmpty() throws Exception {
        start(exchange -> reply(exchange, 404, "{\"error\":\"Not found\"}"));
        assertTrue(api.fetchOccupancyEstimate("missing").isEmpty());
    }

    @Test
    void fetchesRecommendationsWithPreferences() throws Exception {
        AtomicReference<String> query = new AtomicReference<>();
        AtomicReference<String> method = new AtomicReference<>();
        AtomicReference<String> path = new AtomicReference<>();
        start(exchange -> {
            method.set(exchange.getRequestMethod());
            path.set(exchange.getRequestURI().getPath());
            query.set(exchange.getRequestURI().getRawQuery());
            reply(exchange, 200, "[{\"spot\":" + spotJson()
                    + ",\"score\":87.5,\"quietScore\":100,"
                    + "\"occupancyScore\":50,\"distanceScore\":0,"
                    + "\"amenitiesScore\":100,\"distanceMeters\":null,"
                    + "\"notes\":[\"No current reports\"]}]");
        });

        RecommendationRequest preferences = RecommendationRequest.builder()
                .limit(3).require(Amenity.CHARGING_OUTLETS).build();
        List<StudySpotApiClient.RankedSpot> results = api.fetchRecommendations(preferences);
        assertEquals("GET", method.get());
        assertEquals("/api/spaces/recommendations", path.get());
        assertEquals(1, results.size());
        assertEquals("ikb", results.get(0).spot().getId());
        assertEquals(87.5, results.get(0).score());
        assertTrue(query.get().contains("limit=3"));
        assertTrue(query.get().contains("required=CHARGING_OUTLETS"));
    }

    private void start(HttpHandler handler) throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/spaces", handler);
        server.start();
        api = new StudySpotApiClient(
                URI.create("http://127.0.0.1:" + server.getAddress().getPort()));
    }

    private static void reply(HttpExchange exchange, int code, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(code, bytes.length);
        try (var output = exchange.getResponseBody()) {
            output.write(bytes);
        }
    }

    private static String spotJson() {
        StringBuilder week = new StringBuilder();
        for (DayOfWeek day : DayOfWeek.values()) {
            if (week.length() > 0) week.append(",");
            week.append('"').append(day.name()).append("\":{\"closed\":true}");
        }
        return "{\"id\":\"ikb\",\"name\":\"IKB\",\"building\":\"IKB\","
                + "\"individualStudy\":true,\"groupStudy\":true,"
                + "\"chargingOutlets\":true,\"crowding\":\"UNKNOWN\","
                + "\"weeklyHours\":{" + week + "}}";
    }
}
