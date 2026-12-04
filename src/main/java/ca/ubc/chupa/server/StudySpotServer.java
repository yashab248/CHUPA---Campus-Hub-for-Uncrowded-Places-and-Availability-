
package ca.ubc.chupa.server;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import ca.ubc.chupa.model.DailyHours;
import ca.ubc.chupa.model.OccupancyReport;
import ca.ubc.chupa.model.OccupancyRepository;
import ca.ubc.chupa.model.StudySpot;
import ca.ubc.chupa.model.StudySpotRepository;
import ca.ubc.chupa.processing.Amenity;
import ca.ubc.chupa.processing.OccupancyEstimate;
import ca.ubc.chupa.processing.OccupancyService;
import ca.ubc.chupa.processing.Recommendation;
import ca.ubc.chupa.processing.RecommendationEngine;
import ca.ubc.chupa.processing.RecommendationRequest;
import ca.ubc.chupa.processing.ScoreWeights;

/** Handles HTTP requests for the CHUPA study-space catalog. */
public final class StudySpotServer {

    private final StudySpotRepository repo;
    private final OccupancyService occupancyService;
    private final RecommendationEngine recommendationEngine = new RecommendationEngine();
    private final int port;
    private final Path webDatasetPath;
    private HttpServer server;
    private ExecutorService executor;
    private boolean loopbackOnly;

    /**
     * When true, the server only accepts connections from this computer (127.0.0.1) instead of
     * every network interface. The packaged desktop app uses this so Windows Firewall never
     * prompts and nobody else on the network can reach the API. Default: false (unchanged).
     * Must be called before {@link #start()}.
     */
    public void setLoopbackOnly(boolean loopbackOnly) {
        if (server != null) {
            throw new IllegalStateException("Server already started");
        }
        this.loopbackOnly = loopbackOnly;
    }
    private final ObjectMapper mapper = new ObjectMapper();

    /** Retains the original API for existing catalog-only tests and callers. */
    public StudySpotServer(StudySpotRepository repo, int port) {
        this(repo, null, port);
    }

    /** Pre: repo != null; 1 <= port <= 65535. */
    public StudySpotServer(StudySpotRepository repo, OccupancyRepository occupancy, int port) {
        this(repo, occupancy, port, null);
    }

    /** Optional enriched dataset for the browser UI, preserving older constructors. */
    public StudySpotServer(StudySpotRepository repo, OccupancyRepository occupancy, int port, Path webDatasetPath) {
        if (repo == null) {
            throw new IllegalArgumentException("Repository cannot be null");
        }
        if (port < 1 || port > 65535) {
            throw new IllegalArgumentException("Invalid port");
        }
        this.repo = repo;
        this.occupancyService = occupancy == null ? null : new OccupancyService(occupancy);
        this.port = port;
        this.webDatasetPath = webDatasetPath;
    }

    /** Pre: port available and server not started.
     * Post: accepts HTTP requests. */
    public void start() {
        if (server != null) {
            throw new IllegalStateException("Server already started");
        }

        try {
            server = HttpServer.create(new InetSocketAddress(loopbackOnly ? InetAddress.getLoopbackAddress() : null, port), 0);

            server.createContext("/api/spaces", exchange -> {
                String path = exchange.getRequestURI().getPath();
                String method = exchange.getRequestMethod();

                try {
                    if (path.equals("/api/spaces")) {
                        if (method.equals("GET")) {
                            handleList(exchange);
                        } else {
                            sendResponse(exchange, 405, "{\"error\":\"Method not allowed\"}");
                        }
                    } else if (path.equals("/api/spaces/recommendations")) {
                        if (method.equals("GET")) {
                            handleRecommendations(exchange);
                        } else {
                            sendResponse(exchange, 405, "{\"error\":\"Method not allowed\"}");
                        }
                    } else if (path.startsWith("/api/spaces/")) {
                        String rest = path.substring("/api/spaces/".length());
                        if (rest.endsWith("/occupancy") && !rest.equals("/occupancy")) {
                            String id = rest.substring(0, rest.length() - "/occupancy".length());
                            if (id.isBlank() || id.contains("/")) {
                                sendResponse(exchange, 404, "{\"error\":\"Not found\"}");
                            } else if (method.equals("POST")) {
                                handleSubmitOccupancy(exchange, id);
                            } else if (method.equals("GET")) {
                                handleGetOccupancy(exchange, id);
                            } else {
                                sendResponse(exchange, 405, "{\"error\":\"Method not allowed\"}");
                            }
                        } else if (!rest.isBlank() && !rest.contains("/")) {
                            if (method.equals("GET")) {
                                handleGetById(exchange, rest);
                            } else {
                                sendResponse(exchange, 405, "{\"error\":\"Method not allowed\"}");
                            }
                        } else {
                            sendResponse(exchange, 404, "{\"error\":\"Not found\"}");
                        }
                    } else {
                        sendResponse(exchange, 404, "{\"error\":\"Not found\"}");
                    }
                } catch (RuntimeException e) {
                    sendResponse(exchange, 500, "{\"error\":\"Internal server error\"}");
                }
            });

            new WebExperienceApi(repo, occupancyService, webDatasetPath).register(server);

            executor = Executors.newFixedThreadPool(4);
            server.setExecutor(executor);
            server.start();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Stops the HTTP server and its worker pool. */
    public void stop() {
        if (server != null) {
            server.stop(0);
            server = null;
        }
        if (executor != null) {
            executor.shutdown();
            executor = null;
        }
    }

    /** Pre: server started.
     * Post: sends all study spaces as JSON with status 200. */
    public void handleList(HttpExchange exchange) throws IOException {
        StringBuilder json = new StringBuilder("[");
        boolean first = true;

        for (StudySpot spot : repo.getAll()) {
            if (!first) {
                json.append(",");
            }
            json.append(toJson(spot));
            first = false;
        }

        json.append("]");
        sendResponse(exchange, 200, json.toString());
    }

    /** Pre: server started; id nonblank.
     * Post: sends matching study space or 404. */
    public void handleGetById(HttpExchange exchange, String id)
            throws IOException {

        Optional<StudySpot> spot = repo.findById(id);

        if (spot.isEmpty()) {
            sendResponse(exchange, 404, "{\"error\":\"Study space not found\"}");
        } else {
            sendResponse(exchange, 200, toJson(spot.get()));
        }
    }

    /** Accepts {"level":"LOW|MODERATE|HIGH"}; repository creates id and timestamp. */
    private void handleSubmitOccupancy(HttpExchange exchange, String id) throws IOException {
        if (occupancyService == null) {
            sendResponse(exchange, 503, "{\"error\":\"Occupancy service unavailable\"}");
            return;
        }
        if (repo.findById(id).isEmpty()) {
            sendResponse(exchange, 404, "{\"error\":\"Study space not found\"}");
            return;
        }

        JsonNode body;
        try {
            body = mapper.readTree(exchange.getRequestBody());
        } catch (JsonProcessingException e) {
            sendResponse(exchange, 400, "{\"error\":\"Malformed JSON\"}");
            return;
        }
        if (body == null || !body.isObject() || !body.path("level").isTextual()) {
            sendResponse(exchange, 400, "{\"error\":\"Expected a level string\"}");
            return;
        }

        StudySpot.Crowding level;
        try {
            level = StudySpot.Crowding.valueOf(body.get("level").asText());
        } catch (IllegalArgumentException e) {
            sendResponse(exchange, 400, "{\"error\":\"Invalid occupancy level\"}");
            return;
        }
        if (level == StudySpot.Crowding.UNKNOWN) {
            sendResponse(exchange, 400, "{\"error\":\"Invalid occupancy level\"}");
            return;
        }

        try {
            OccupancyReport report = occupancyService.submit(id, level);
            sendResponse(exchange, 201, mapper.writeValueAsString(report));
        } catch (IllegalArgumentException e) {
            sendResponse(exchange, 400, "{\"error\":\"Invalid occupancy report\"}");
        } catch (IOException e) {
            sendResponse(exchange, 500, "{\"error\":\"Could not save occupancy report\"}");
        }
    }


    /** Returns the time-weighted occupancy estimate for a study space. */
    private void handleGetOccupancy(HttpExchange exchange, String id) throws IOException {
        if (occupancyService == null) {
            sendResponse(exchange, 503, "{\"error\":\"Occupancy service unavailable\"}");
            return;
        }
        if (repo.findById(id).isEmpty()) {
            sendResponse(exchange, 404, "{\"error\":\"Study space not found\"}");
            return;
        }

        OccupancyEstimate estimate = occupancyService.estimate(id);
        ObjectNode result = mapper.createObjectNode();
        result.put("spotId", id);
        result.put("category", estimate.getCategory().name());
        if (estimate.getValue() == null) {
            result.putNull("value");
        } else {
            result.put("value", estimate.getValue());
        }
        result.put("reportsUsed", estimate.getReportsUsed());
        result.put("available", estimate.isAvailable());
        sendResponse(exchange, 200, mapper.writeValueAsString(result));
    }

    /** Delegates preference-based rankings to the existing recommendation engine. */
    private void handleRecommendations(HttpExchange exchange) throws IOException {
        RecommendationRequest request;
        try {
            request = parseRecommendationRequest(exchange.getRequestURI().getRawQuery());
        } catch (IllegalArgumentException e) {
            sendResponse(exchange, 400, "{\"error\":\"Invalid recommendation parameters\"}");
            return;
        }

        List<Recommendation> recommendations = recommendationEngine.recommend(
                repo.getAll(), request,
                spot -> occupancyService == null
                        ? OccupancyEstimate.unavailable()
                        : occupancyService.estimateFor(spot));

        ArrayNode results = mapper.createArrayNode();
        for (Recommendation recommendation : recommendations) {
            ObjectNode item = mapper.createObjectNode();
            // Reuse the study-space JSON format already consumed by StudySpotApiClient.
            item.set("spot", mapper.readTree(toJson(recommendation.getSpot())));
            item.put("score", recommendation.getScore());
            item.put("quietScore", recommendation.getQuietScore());
            item.put("occupancyScore", recommendation.getOccupancyScore());
            item.put("distanceScore", recommendation.getDistanceScore());
            item.put("amenitiesScore", recommendation.getAmenitiesScore());
            if (recommendation.getDistanceMeters() == null) {
                item.putNull("distanceMeters");
            } else {
                item.put("distanceMeters", recommendation.getDistanceMeters());
            }
            item.set("notes", mapper.valueToTree(recommendation.getNotes()));
            results.add(item);
        }
        sendResponse(exchange, 200, mapper.writeValueAsString(results));
    }

    /** Parses optional GET query parameters into the processing component's request ADT. */
    private RecommendationRequest parseRecommendationRequest(String rawQuery) {
        Map<String, String> params = new HashMap<>();
        if (rawQuery != null && !rawQuery.isBlank()) {
            for (String pair : rawQuery.split("&")) {
                String[] keyValue = pair.split("=", 2);
                String key = URLDecoder.decode(keyValue[0], StandardCharsets.UTF_8);
                String value = URLDecoder.decode(keyValue.length == 2 ? keyValue[1] : "",
                        StandardCharsets.UTF_8);
                if (key.isBlank() || params.putIfAbsent(key, value) != null) {
                    throw new IllegalArgumentException("Invalid or duplicate query parameter");
                }
            }
        }

        Set<String> allowed = Set.of("limit", "required", "preferred", "latitude", "longitude",
                "maxDistanceMeters", "walkingRangeMeters", "quietWeight", "occupancyWeight",
                "distanceWeight", "amenitiesWeight");
        if (!allowed.containsAll(params.keySet())) {
            throw new IllegalArgumentException("Unknown query parameter");
        }

        RecommendationRequest.Builder builder = RecommendationRequest.builder();
        if (params.containsKey("limit")) {
            builder.limit(Integer.parseInt(params.get("limit")));
        }
        if (params.containsKey("required")) {
            builder.require(parseAmenities(params.get("required")));
        }
        if (params.containsKey("preferred")) {
            builder.prefer(parseAmenities(params.get("preferred")));
        }
        boolean latitude = params.containsKey("latitude");
        boolean longitude = params.containsKey("longitude");
        if (latitude != longitude) {
            throw new IllegalArgumentException("Both latitude and longitude are required");
        }
        if (latitude) {
            builder.origin(Double.parseDouble(params.get("latitude")),
                    Double.parseDouble(params.get("longitude")));
        }
        if (params.containsKey("maxDistanceMeters")) {
            builder.maxDistanceMeters(Double.parseDouble(params.get("maxDistanceMeters")));
        }
        if (params.containsKey("walkingRangeMeters")) {
            builder.walkingRangeMeters(Double.parseDouble(params.get("walkingRangeMeters")));
        }
        if (params.keySet().stream().anyMatch(name -> name.endsWith("Weight"))) {
            builder.weights(ScoreWeights.of(
                    Double.parseDouble(params.getOrDefault("quietWeight", "0.30")),
                    Double.parseDouble(params.getOrDefault("occupancyWeight", "0.30")),
                    Double.parseDouble(params.getOrDefault("distanceWeight", "0.20")),
                    Double.parseDouble(params.getOrDefault("amenitiesWeight", "0.20"))));
        }
        return builder.build();
    }

    private Amenity[] parseAmenities(String text) {
        if (text.isBlank()) {
            return new Amenity[0];
        }
        String[] names = text.split(",");
        Amenity[] amenities = new Amenity[names.length];
        for (int i = 0; i < names.length; i++) {
            amenities[i] = Amenity.valueOf(names[i].trim().toUpperCase(Locale.ROOT));
        }
        return amenities;
    }

    /** Converts one study space to JSON. */
    private String toJson(StudySpot spot) {
        StringBuilder json = new StringBuilder("{");

        json.append("\"id\":").append(jsonString(spot.getId())).append(",");
        json.append("\"name\":").append(jsonString(spot.getName())).append(",");
        json.append("\"building\":").append(jsonString(spot.getBuilding())).append(",");
        json.append("\"individualStudy\":").append(spot.supportsIndividualStudy()).append(",");
        json.append("\"groupStudy\":").append(spot.supportsGroupStudy()).append(",");
        json.append("\"chargingOutlets\":").append(spot.hasChargingOutlets()).append(",");
        json.append("\"crowding\":").append(jsonString(spot.getCrowding().name())).append(",");
        json.append("\"weeklyHours\":{");

        boolean first = true;

        for (DayOfWeek day : DayOfWeek.values()) {
            if (!first) {
                json.append(",");
            }

            DailyHours hours = spot.getWeeklyHours().get(day);

            json.append(jsonString(day.name())).append(":{");
            json.append("\"closed\":").append(hours.isClosed());

            if (!hours.isClosed()) {
                json.append(",\"opens\":").append(jsonString(hours.getOpens()));
                json.append(",\"closes\":").append(jsonString(hours.getCloses()));
            }

            json.append("}");
            first = false;
        }

        json.append("}}");
        return json.toString();
    }

    /** Escapes special characters inside JSON strings. */
    private String jsonString(String text) {
        StringBuilder result = new StringBuilder("\"");

        for (char ch : text.toCharArray()) {
            switch (ch) {
                case '"': result.append("\\\""); break;
                case '\\': result.append("\\\\"); break;
                case '\n': result.append("\\n"); break;
                case '\r': result.append("\\r"); break;
                case '\t': result.append("\\t"); break;
                case '\b': result.append("\\b"); break;
                case '\f': result.append("\\f"); break;
                default:
                    if (ch < 0x20) {
                        result.append(String.format("\\u%04x", (int) ch));
                    } else {
                        result.append(ch);
                    }
            }
        }

        return result.append("\"").toString();
    }

    /** Sends an HTTP status and JSON response body. */
    private void sendResponse(HttpExchange exchange, int status, String body)
            throws IOException {

        byte[] data = body.getBytes(StandardCharsets.UTF_8);

        exchange.getResponseHeaders().set(
                "Content-Type", "application/json; charset=UTF-8");

        exchange.sendResponseHeaders(status, data.length);

        try (var output = exchange.getResponseBody()) {
            output.write(data);
        }
    }
}