package ca.ubc.chupa.controller;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.DayOfWeek;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import ca.ubc.chupa.model.DailyHours;
import ca.ubc.chupa.model.OccupancyReport;
import ca.ubc.chupa.model.StudySpot;
import ca.ubc.chupa.processing.RecommendationRequest;
import ca.ubc.chupa.processing.ScoreWeights;

/** Client-side HTTP/JSON adapter; never directly accesses server files. */
public final class StudySpotApiClient {

    private final URI baseUri;
    private final HttpClient client;
    private final ObjectMapper mapper;

    /** Pre: baseUri nonnull and absolute. Post: adapter targets baseUri. */
    public StudySpotApiClient(URI baseUri) {
        if (baseUri == null || !baseUri.isAbsolute()) {
            throw new IllegalArgumentException("Base URI must be absolute");
        }

        this.baseUri = baseUri;
        this.client = HttpClient.newHttpClient();
        this.mapper = new ObjectMapper();
    }

    /**
     * Pre: server is configured.
     * Post: returns catalog from GET /api/spaces.
     *
     * @throws IOException if request, decoding, or HTTP handling fails.
     */
    public List<StudySpot> fetchAll() throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(
                baseUri.resolve("/api/spaces")).GET().build();

        HttpResponse<String> response = client.send(request,
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

        if (response.statusCode() != 200) {
            throw new IOException("Server returned HTTP " + response.statusCode());
        }

        JsonNode data = mapper.readTree(response.body());

        if (data == null || !data.isArray()) {
            throw new IOException("Expected a JSON array of study spaces");
        }

        List<StudySpot> spots = new ArrayList<>();

        for (JsonNode item : data) {
            spots.add(toStudySpot(item));
        }

        return spots;
    }

    /**
     * Pre: id nonblank.
     * Post: returns matching record or empty on HTTP 404.
     *
     * @throws IOException if request, decoding, or other HTTP handling fails.
     */
    public Optional<StudySpot> fetchById(String id)
            throws IOException, InterruptedException {

        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Study-space ID must not be blank");
        }

        String encodedId = URLEncoder.encode(id, StandardCharsets.UTF_8)
                .replace("+", "%20");

        HttpRequest request = HttpRequest.newBuilder(
                baseUri.resolve("/api/spaces/" + encodedId)).GET().build();

        HttpResponse<String> response = client.send(request,
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

        if (response.statusCode() == 404) {
            return Optional.empty();
        }

        if (response.statusCode() != 200) {
            throw new IOException("Server returned HTTP " + response.statusCode());
        }

        JsonNode data = mapper.readTree(response.body());

        return Optional.of(toStudySpot(data));
    }

    /** Submits an occupancy observation to POST /api/spaces/{id}/occupancy. */
    public OccupancyReport submitOccupancy(String id, StudySpot.Crowding level)
            throws IOException, InterruptedException {
        String encodedId = encodeId(id);
        if (level == null || level == StudySpot.Crowding.UNKNOWN) {
            throw new IllegalArgumentException("Level must be LOW, MODERATE, or HIGH");
        }

        String body = mapper.createObjectNode().put("level", level.name()).toString();
        HttpRequest request = HttpRequest.newBuilder(
                        baseUri.resolve("/api/spaces/" + encodedId + "/occupancy"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                .build();
        HttpResponse<String> response = client.send(request,
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode() != 201) {
            throw new IOException("Server returned HTTP " + response.statusCode());
        }
        try {
            return mapper.readValue(response.body(), OccupancyReport.class);
        } catch (RuntimeException e) {
            throw new IOException("Invalid occupancy report JSON", e);
        }
    }

    /** Immutable HTTP representation of an occupancy estimate. */
    public record OccupancyStatus(String spotId, StudySpot.Crowding category,
                                  Double value, int reportsUsed, boolean available) { }

    /** GET /api/spaces/{id}/occupancy; empty when that study space doesn't exist. */
    public Optional<OccupancyStatus> fetchOccupancyEstimate(String id)
            throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(baseUri.resolve(
                "/api/spaces/" + encodeId(id) + "/occupancy")).GET().build();
        HttpResponse<String> response = client.send(request,
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode() == 404) {
            return Optional.empty();
        }
        if (response.statusCode() != 200) {
            throw new IOException("Server returned HTTP " + response.statusCode());
        }
        try {
            JsonNode data = mapper.readTree(response.body());
            if (data == null || !data.isObject()
                    || !data.path("spotId").isTextual()
                    || !data.path("category").isTextual()
                    || !data.path("reportsUsed").isIntegralNumber()
                    || !data.path("available").isBoolean()
                    || !(data.path("value").isNull() || data.path("value").isNumber())) {
                throw new IllegalArgumentException("Missing or invalid occupancy estimate fields");
            }
            return Optional.of(new OccupancyStatus(
                    data.get("spotId").asText(),
                    StudySpot.Crowding.valueOf(data.get("category").asText()),
                    data.get("value").isNull() ? null : data.get("value").doubleValue(),
                    data.get("reportsUsed").intValue(),
                    data.get("available").booleanValue()));
        } catch (RuntimeException e) {
            throw new IOException("Invalid occupancy estimate JSON", e);
        }
    }

    /** Immutable HTTP representation of one ranked recommendation. */
    public record RankedSpot(StudySpot spot, double score, double quietScore, double occupancyScore, double distanceScore,
                             double amenitiesScore, Double distanceMeters, List<String> notes) { }

    /** Gets ranked study-space recommendations using the given preferences. */
    public List<RankedSpot> fetchRecommendations(RecommendationRequest preferences)
            throws IOException, InterruptedException {
        if (preferences == null) {
            throw new IllegalArgumentException("Preferences cannot be null");
        }

        List<String> params = new ArrayList<>();
        addParam(params, "limit", String.valueOf(preferences.getLimit()));
        if (!preferences.getRequired().isEmpty()) {
            addParam(params, "required", String.join(",", preferences.getRequired()
                    .stream().map(Enum::name).toList()));
        }
        if (!preferences.getPreferred().isEmpty()) {
            addParam(params, "preferred", String.join(",", preferences.getPreferred()
                    .stream().map(Enum::name).toList()));
        }
        if (preferences.hasOrigin()) {
            addParam(params, "latitude", String.valueOf(preferences.getOriginLatitude()));
            addParam(params, "longitude", String.valueOf(preferences.getOriginLongitude()));
        }
        if (preferences.getMaxDistanceMeters() != null) {
            addParam(params, "maxDistanceMeters",
                    String.valueOf(preferences.getMaxDistanceMeters()));
        }
        addParam(params, "walkingRangeMeters",
                String.valueOf(preferences.getWalkingRangeMeters()));
        ScoreWeights weights = preferences.getWeights();
        addParam(params, "quietWeight", String.valueOf(weights.getQuiet()));
        addParam(params, "occupancyWeight", String.valueOf(weights.getOccupancy()));
        addParam(params, "distanceWeight", String.valueOf(weights.getDistance()));
        addParam(params, "amenitiesWeight", String.valueOf(weights.getAmenities()));

        HttpRequest request = HttpRequest.newBuilder(baseUri.resolve(
                "/api/spaces/recommendations?" + String.join("&", params))).GET().build();
        HttpResponse<String> response = client.send(request,
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode() != 200) {
            throw new IOException("Server returned HTTP " + response.statusCode());
        }

        JsonNode array = mapper.readTree(response.body());
        if (array == null || !array.isArray()) {
            throw new IOException("Expected a JSON array of recommendations");
        }
        List<RankedSpot> results = new ArrayList<>();
        for (JsonNode item : array) {
            try {
                if (!item.isObject() || !item.path("spot").isObject()
                        || !item.path("score").isNumber()
                        || !item.path("quietScore").isNumber()
                        || !item.path("occupancyScore").isNumber()
                        || !item.path("distanceScore").isNumber()
                        || !item.path("amenitiesScore").isNumber()
                        || !(item.path("distanceMeters").isNull()
                        || item.path("distanceMeters").isNumber())
                        || !item.path("notes").isArray()) {
                    throw new IllegalArgumentException("Invalid recommendation fields");
                }
                List<String> notes = new ArrayList<>();
                for (JsonNode note : item.get("notes")) {
                    if (!note.isTextual()) {
                        throw new IllegalArgumentException("Invalid recommendation note");
                    }
                    notes.add(note.asText());
                }
                results.add(new RankedSpot(
                        toStudySpot(item.get("spot")),
                        item.get("score").doubleValue(),
                        item.get("quietScore").doubleValue(),
                        item.get("occupancyScore").doubleValue(),
                        item.get("distanceScore").doubleValue(),
                        item.get("amenitiesScore").doubleValue(),
                        item.get("distanceMeters").isNull() ? null
                                : item.get("distanceMeters").doubleValue(),
                        List.copyOf(notes)));
            } catch (RuntimeException e) {
                throw new IOException("Invalid recommendation JSON", e);
            }
        }
        return results;
    }

    /** Gets ranked recommendations using the processing component's default preferences. */
    public List<RankedSpot> fetchRecommendations() throws IOException, InterruptedException {
        return fetchRecommendations(RecommendationRequest.builder().build());
    }

    private static String encodeId(String id) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Study-space ID must not be blank");
        }
        return URLEncoder.encode(id, StandardCharsets.UTF_8).replace("+", "%20");
    }

    private static void addParam(List<String> params, String key, String value) {
        params.add(URLEncoder.encode(key, StandardCharsets.UTF_8) + "="
                + URLEncoder.encode(value, StandardCharsets.UTF_8));
    }

    /** converts one JSON study-space record into the shared model */
    private StudySpot toStudySpot(JsonNode data) throws IOException {
        try {
            if (data == null || !data.isObject()) {
                throw new IllegalArgumentException("Not a JSON object");
            }

            if (!data.path("id").isTextual()
                    || !data.path("name").isTextual()
                    || !data.path("building").isTextual()
                    || !data.path("crowding").isTextual()
                    || !data.path("individualStudy").isBoolean()
                    || !data.path("groupStudy").isBoolean()
                    || !data.path("chargingOutlets").isBoolean()
                    || !data.path("weeklyHours").isObject()) {
                throw new IllegalArgumentException("Missing or invalid fields");
            }

            Map<DayOfWeek, DailyHours> weeklyHours = new EnumMap<>(DayOfWeek.class);

            for (DayOfWeek day : DayOfWeek.values()) {
                JsonNode hours = data.get("weeklyHours").get(day.name());

                if (hours == null || !hours.isObject()
                        || !hours.path("closed").isBoolean()) {
                    throw new IllegalArgumentException("Invalid hours for " + day);
                }

                boolean closed = hours.get("closed").booleanValue();

                if (!closed && (!hours.path("opens").isTextual()
                        || !hours.path("closes").isTextual())) {
                    throw new IllegalArgumentException("Invalid opening times for " + day);
                }

                String opens = closed ? null : hours.get("opens").textValue();
                String closes = closed ? null : hours.get("closes").textValue();

                weeklyHours.put(day, new DailyHours(closed, opens, closes));
            }

            return new StudySpot(
                    data.get("id").textValue(),
                    data.get("name").textValue(),
                    data.get("building").textValue(),
                    data.get("individualStudy").booleanValue(),
                    data.get("groupStudy").booleanValue(),
                    data.get("chargingOutlets").booleanValue(),
                    StudySpot.Crowding.valueOf(data.get("crowding").textValue()),
                    weeklyHours);

        } catch (RuntimeException e) {
            throw new IOException("Invalid study-space JSON", e);
        }
    }
}