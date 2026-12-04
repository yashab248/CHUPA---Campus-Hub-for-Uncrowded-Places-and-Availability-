package ca.ubc.chupa.controller;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.DayOfWeek;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import ca.ubc.chupa.model.StudySpot;

/** Tests the HTTP client against a controlled local HTTP server. */
class StudySpotApiClientTest {

    private HttpServer testServer;
    private StudySpotApiClient api;

    @AfterEach
    void tearDown() {
        if (testServer != null) {
            testServer.stop(0);
        }
    }

    @Test
    void constructorRejectsInvalidBaseUri() {
        assertThrows(IllegalArgumentException.class,
                () -> new StudySpotApiClient(null));
        assertThrows(IllegalArgumentException.class,
                () -> new StudySpotApiClient(URI.create("relative/path")));
    }

    @Test
    void fetchAllDecodesStudySpaces() throws Exception {
        startServer(exchange -> reply(exchange, 200, "[" + spotJson() + "]"));

        List<StudySpot> result = api.fetchAll();

        assertEquals(1, result.size());
        assertEquals("ikb", result.get(0).getId());
        assertEquals("IKB", result.get(0).getBuilding());
        assertEquals("08:00", result.get(0).getWeeklyHours()
                .get(DayOfWeek.MONDAY).getOpens());
    }

    @Test
    void fetchAllAcceptsEmptyCatalog() throws Exception {
        startServer(exchange -> reply(exchange, 200, "[]"));

        assertTrue(api.fetchAll().isEmpty());
    }

    @Test
    void fetchByIdDecodesMatchingStudySpace() throws Exception {
        startServer(exchange -> {
            if (exchange.getRequestURI().getPath().equals("/api/spaces/ikb")) {
                reply(exchange, 200, spotJson());
            } else {
                reply(exchange, 404, "{\"error\":\"Not found\"}");
            }
        });

        Optional<StudySpot> result = api.fetchById("ikb");

        assertTrue(result.isPresent());
        assertEquals("ikb", result.get().getId());
    }

    @Test
    void fetchByIdReturnsEmptyOn404() throws Exception {
        startServer(exchange -> reply(exchange, 404, "{\"error\":\"Not found\"}"));

        assertTrue(api.fetchById("missing").isEmpty());
    }

    @Test
    void fetchByIdRejectsBlankId() {
        api = new StudySpotApiClient(URI.create("http://127.0.0.1:8080"));

        assertThrows(IllegalArgumentException.class, () -> api.fetchById(""));
        assertThrows(IllegalArgumentException.class, () -> api.fetchById("  "));
        assertThrows(IllegalArgumentException.class, () -> api.fetchById(null));
    }

    @Test
    void fetchAllThrowsOnServerError() throws Exception {
        startServer(exchange -> reply(exchange, 500, "{\"error\":\"Server error\"}"));

        assertThrows(IOException.class, () -> api.fetchAll());
    }

    @Test
    void fetchByIdThrowsOnServerErrorOtherThan404() throws Exception {
        startServer(exchange -> reply(exchange, 503, "{\"error\":\"Unavailable\"}"));

        assertThrows(IOException.class, () -> api.fetchById("ikb"));
    }

    @Test
    void fetchAllRejectsMalformedResponse() throws Exception {
        startServer(exchange -> reply(exchange, 200, "{\"not\":\"an array\"}"));

        assertThrows(IOException.class, () -> api.fetchAll());
    }

    @Test
    void fetchByIdRejectsMissingRequiredFields() throws Exception {
        startServer(exchange -> reply(exchange, 200, "{\"id\":\"ikb\"}"));

        assertThrows(IOException.class, () -> api.fetchById("ikb"));
    }

    private void startServer(HttpHandler handler) throws IOException {
        testServer = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        testServer.createContext("/api/spaces", handler);
        testServer.start();
        int port = testServer.getAddress().getPort();
        api = new StudySpotApiClient(URI.create("http://127.0.0.1:" + port));
    }

    private static void reply(HttpExchange exchange, int status, String body)
            throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        try (var output = exchange.getResponseBody()) {
            output.write(bytes);
        }
    }

    /** One record using the JSON fields emitted by StudySpotServer. */
    private String spotJson() {
        StringBuilder week = new StringBuilder();
        for (DayOfWeek day : DayOfWeek.values()) {
            if (week.length() > 0) {
                week.append(",");
            }
            week.append("\"").append(day.name()).append("\":");
            if (day == DayOfWeek.MONDAY) {
                week.append("{\"closed\":false,\"opens\":\"08:00\",\"closes\":\"22:00\"}");
            } else {
                week.append("{\"closed\":true}");
            }
        }

        return "{\"id\":\"ikb\",\"name\":\"Irving K. Barber\",\"building\":\"IKB\","
                + "\"individualStudy\":true,\"groupStudy\":true,"
                + "\"chargingOutlets\":true,\"crowding\":\"UNKNOWN\","
                + "\"weeklyHours\":{" + week + "}}";
    }
}
