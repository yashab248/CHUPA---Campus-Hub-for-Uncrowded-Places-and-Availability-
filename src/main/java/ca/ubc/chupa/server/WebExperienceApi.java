package ca.ubc.chupa.server;

import java.io.IOException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import ca.ubc.chupa.model.StudySpot;
import ca.ubc.chupa.model.StudySpotRepository;
import ca.ubc.chupa.processing.Amenity;
import ca.ubc.chupa.processing.OccupancyEstimate;
import ca.ubc.chupa.processing.OccupancyService;
import ca.ubc.chupa.processing.Recommendation;
import ca.ubc.chupa.processing.RecommendationEngine;
import ca.ubc.chupa.processing.RecommendationRequest;
import ca.ubc.chupa.processing.ScoreWeights;

/**
 * Browser-facing adapter for the existing CHUPA Java backend.
 *
 * <p>This complements, but does NOT replace, the team's original /api/spaces contract.
 * The original immutable StudySpot ADT deliberately ignores optional enrichment data;
 * /api/catalog exposes those curated JSON fields for the web interface. Rankings are
 * always calculated by the Java RecommendationEngine, never by bundled sample JS data.
 *
 * <p>Anonymous ratings, image submissions and vending suggestions are intended for
 * a local course demo. There is no login or moderation, so do not expose this service
 * on a public network without authentication, validation and abuse controls.
 */
final class WebExperienceApi {
    private static final int MAX_JSON = 2_000_000;
    private static final int MAX_IMAGE = 1_300_000;
    private final ObjectMapper mapper = new ObjectMapper();
    private final StudySpotRepository repo;
    private final OccupancyService occupancy;
    private final RecommendationEngine engine = new RecommendationEngine();
    private final Path datasetPath;
    private final Path dataDir;
    private final Set<String> validIds;
    // Ephemeral device-location pairing. Coordinates exist in RAM only, never persisted.
    private static final long LOCATION_TTL_MS = 5 * 60 * 1000L;
    private static final class LocationTicket {
        final long issuedAt = System.currentTimeMillis();
        volatile Double latitude;
        volatile Double longitude;
    }
    private final Map<String, LocationTicket> locationTickets = new ConcurrentHashMap<>();

    WebExperienceApi(StudySpotRepository repo, OccupancyService occupancy, Path datasetPath) {
        this.repo = repo;
        this.occupancy = occupancy;
        this.datasetPath = datasetPath;
        this.dataDir = datasetPath != null && datasetPath.toAbsolutePath().getParent() != null
                ? datasetPath.toAbsolutePath().getParent() : Path.of("data").toAbsolutePath();
        this.validIds = new HashSet<>();
        for (StudySpot spot : repo.getAll()) validIds.add(spot.getId());
    }

    void register(HttpServer http) {
        http.createContext("/", this::serveWebPage);
        http.createContext("/assets/", exchange -> guarded(exchange, this::serveWebAsset));
        http.createContext("/api/catalog", exchange -> guarded(exchange, this::catalog));
        http.createContext("/api/web/health", exchange -> guarded(exchange, this::health));
        http.createContext("/api/web/recommendations", exchange -> guarded(exchange, this::recommend));
        http.createContext("/api/web/busyness", exchange -> guarded(exchange, this::busyness));
        http.createContext("/api/web/ratings", exchange -> guarded(exchange, this::ratings));
        http.createContext("/api/web/photos", exchange -> guarded(exchange, this::photos));
        http.createContext("/api/web/photo/", exchange -> guarded(exchange, this::photoFile));
        http.createContext("/api/web/vending", exchange -> guarded(exchange, this::vending));
        http.createContext("/api/web/location/start", exchange -> guarded(exchange, this::startLocation));
        http.createContext("/api/web/location/status", exchange -> guarded(exchange, this::statusLocation));
        http.createContext("/api/web/location/submit", exchange -> guarded(exchange, this::submitLocation));
        http.createContext("/location/share", exchange -> guarded(exchange, this::shareLocationPage));
    }

    private interface Handler { void handle(HttpExchange exchange) throws IOException; }

    private void guarded(HttpExchange exchange, Handler handler) throws IOException {
        try {
            handler.handle(exchange);
        } catch (IllegalArgumentException e) {
            error(exchange, 400, "Invalid request parameters");
        } catch (Exception e) {
            System.err.println("Web API error: " + e.getMessage());
            error(exchange, 500, "Server error");
        }
    }

    private void serveWebPage(HttpExchange ex) throws IOException {
        String path = ex.getRequestURI().getPath();
        if (!"/".equals(path) && !"/index.html".equals(path)) {
            error(ex, 404, "Not found");
            return;
        }
        if (!"GET".equals(ex.getRequestMethod())) { error(ex, 405, "Method not allowed"); return; }
        try (var in = getClass().getResourceAsStream("/chupa/web/index.html")) {
            if (in == null) { error(ex, 503, "Web assets not bundled"); return; }
            sendBytes(ex, 200, in.readAllBytes(), "text/html; charset=utf-8");
        }
    }


/** Serve packaged image files with a bounded whitelist and long-lived local cache. */
private void serveWebAsset(HttpExchange ex) throws IOException {
    if (!"GET".equals(ex.getRequestMethod())) { error(ex, 405, "Method not allowed"); return; }
    String path = ex.getRequestURI().getPath();
    if (!path.startsWith("/assets/")) { error(ex, 404, "Asset not found"); return; }
    String filename = path.substring("/assets/".length());
    if (!filename.matches("[a-z0-9][a-z0-9-]*\\.(?:png|jpg)")) {
        error(ex, 404, "Asset not found"); return;
    }
    String name = "/chupa/web/assets/" + filename;
    try (var in = getClass().getResourceAsStream(name)) {
        if (in == null) { error(ex, 404, "Asset not found"); return; }
        byte[] image = in.readAllBytes();
        ex.getResponseHeaders().set("Content-Type", filename.endsWith(".png") ? "image/png" : "image/jpeg");
        ex.getResponseHeaders().set("Cache-Control", "public, max-age=86400");
        ex.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        ex.sendResponseHeaders(200, image.length);
        try (var response = ex.getResponseBody()) { response.write(image); }
    }
}


    private boolean isLocal(HttpExchange ex) {
        return ex.getRemoteAddress().getAddress().isLoopbackAddress();
    }
    private LocationTicket getLocationTicket(String ticket) {
        if (ticket == null || !ticket.matches("[0-9a-f\\-]{36}")) return null;
        LocationTicket record = locationTickets.get(ticket);
        if (record == null) return null;
        if (System.currentTimeMillis() - record.issuedAt > LOCATION_TTL_MS) {
            locationTickets.remove(ticket);
            return null;
        }
        return record;
    }
    private void startLocation(HttpExchange ex) throws IOException {
        if (!isLocal(ex)) { error(ex, 403, "Location is only available on this device"); return; }
        if (!"POST".equals(ex.getRequestMethod())) { error(ex,405,"POST required"); return; }
        locationTickets.entrySet().removeIf(e -> System.currentTimeMillis() - e.getValue().issuedAt > LOCATION_TTL_MS);
        String ticket = UUID.randomUUID().toString();
        locationTickets.put(ticket, new LocationTicket());
        ObjectNode body = mapper.createObjectNode();
        body.put("ticket",ticket);
        sendJson(ex,200,body);
    }
    private void statusLocation(HttpExchange ex) throws IOException {
        if (!isLocal(ex)) { error(ex,403,"Local requests only"); return; }
        if (!"GET".equals(ex.getRequestMethod())) { error(ex,405,"GET required"); return; }
        Map<String,String> query=params(ex); only(query,"ticket");
        LocationTicket record=getLocationTicket(query.get("ticket"));
        ObjectNode body=mapper.createObjectNode();
        if(record==null){body.put("status","expired");}
        else if(record.latitude==null || record.longitude==null){body.put("status","waiting");}
        else{body.put("status","ready");body.put("latitude",record.latitude);body.put("longitude",record.longitude);}
        sendJson(ex,200,body);
    }
    private void submitLocation(HttpExchange ex) throws IOException {
        if (!isLocal(ex)) { error(ex,403,"Local requests only"); return; }
        if (!"POST".equals(ex.getRequestMethod())) { error(ex,405,"POST required"); return; }
        JsonNode body=readBody(ex);
        LocationTicket record=getLocationTicket(body.path("ticket").asText(""));
        if(record==null){error(ex,404,"Location request expired");return;}
        if(!body.path("latitude").isNumber()||!body.path("longitude").isNumber()){
            error(ex,400,"Coordinates required");return;
        }
        double lat=body.path("latitude").asDouble();
        double lon=body.path("longitude").asDouble();
        if(!Double.isFinite(lat)||!Double.isFinite(lon)||Math.abs(lat)>90||Math.abs(lon)>180){
            error(ex,400,"Invalid coordinates");return;
        }
        record.latitude=lat;record.longitude=lon;
        ObjectNode result=mapper.createObjectNode();result.put("status","saved-in-memory");
        sendJson(ex,200,result);
    }
    private void shareLocationPage(HttpExchange ex) throws IOException {
        if(!isLocal(ex)){error(ex,403,"Local requests only");return;}
        if(!"GET".equals(ex.getRequestMethod())){error(ex,405,"GET required");return;}
        Map<String,String> query=params(ex);only(query,"ticket");
        String ticket=query.get("ticket");
        if(getLocationTicket(ticket)==null){error(ex,404,"Expired location request");return;}
        String page="""
<!doctype html><html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>CHUPA · Share device location</title><style>
body{margin:0;background:#071522;color:#eafff7;font:16px/1.5 system-ui,-apple-system,Segoe UI,sans-serif;display:grid;place-items:center;min-height:100vh}
main{background:#152f39;max-width:490px;padding:35px;border-radius:22px;margin:20px}button{background:#63ddb4;border:0;padding:13px 22px;border-radius:12px;color:#07342b;font-weight:800;cursor:pointer}p{color:#cbdfdb}small{color:#9ab5ae}
</style></head><body><main><h1>⌖ Use your actual location</h1><p>Click the button below and allow your browser to access this device's location. Your location is sent only to CHUPA's local server on this computer, and is not saved to disk.</p><button id="allow">Share location with CHUPA</button><p id="status" role="status">Location access needs your permission.</p><small>CHUPA stays open in its desktop window. Return there after you see “Location shared.” If location is blocked, enable Windows Location Services and browser location permissions, or use a campus reference instead.</small></main>
<script>
const ticket="__LOCATION_TICKET__";
const button=document.getElementById('allow'),status=document.getElementById('status');
button.onclick=()=>{
 if(!navigator.geolocation){status.textContent='This browser does not support location. Try Chrome or Edge and enable Location Services.';return;}
 button.disabled=true;status.textContent='Waiting for your location permission…';
 navigator.geolocation.getCurrentPosition(async pos=>{
   try{
    const response=await fetch('/api/web/location/submit',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({ticket,latitude:pos.coords.latitude,longitude:pos.coords.longitude})});
    if(!response.ok)throw Error('Local server rejected the location');
    status.textContent='✓ Location shared. Return to the CHUPA desktop app.';
   }catch(e){status.textContent='Could not transfer location: '+e.message;button.disabled=false;}
 },err=>{button.disabled=false;status.textContent='Location blocked or unavailable ('+err.message+'). Check Windows and browser permissions, or use a campus reference.';},{enableHighAccuracy:true,maximumAge:30000,timeout:20000});
};
</script></body></html>
""".replace("__LOCATION_TICKET__",ticket);
        ex.getResponseHeaders().set("Cache-Control","no-store");
        sendBytes(ex,200,page.getBytes(StandardCharsets.UTF_8),"text/html; charset=utf-8");
    }

    private void catalog(HttpExchange ex) throws IOException {
        if (!"GET".equals(ex.getRequestMethod())) { error(ex, 405, "Method not allowed"); return; }
        JsonNode list = datasetPath != null && Files.exists(datasetPath)
                ? mapper.readTree(Files.readString(datasetPath, StandardCharsets.UTF_8))
                : mapper.valueToTree(repo.getAll());
        if (!list.isArray()) { error(ex, 500, "Catalog is not an array"); return; }
        ArrayNode validated = mapper.createArrayNode();
        for (JsonNode item : list) {
            if (item.isObject() && validIds.contains(item.path("id").asText(""))) validated.add(item);
        }
        sendJson(ex, 200, validated);
    }

    private void health(HttpExchange ex) throws IOException {
        if (!"GET".equals(ex.getRequestMethod())) { error(ex, 405, "Method not allowed"); return; }
        ObjectNode health = mapper.createObjectNode();
        health.put("status", "ok"); health.put("source", "Java CHUPA backend");
        health.put("studySpots", repo.getAll().size());
        sendJson(ex, 200, health);
    }

    private void recommend(HttpExchange ex) throws IOException {
        if (!"GET".equals(ex.getRequestMethod())) { error(ex, 405, "Method not allowed"); return; }
        Map<String, String> q = params(ex);
        only(q, "limit", "mode", "noise", "power", "crowd", "priority", "major", "year", "residence", "time", "session");
        int limit = clampInt(parseInt(q.getOrDefault("limit", "8")), 1, 25);
        String mode = q.getOrDefault("mode", "individual");
        String noise = q.getOrDefault("noise", "QUIET").toUpperCase(Locale.ROOT);
        String priority = q.getOrDefault("priority", "quiet");
        boolean needPower = "yes".equals(q.get("power"));
        String major = facultyCode(q.getOrDefault("major", ""));
        String year = q.getOrDefault("year", "");
        String residence = q.getOrDefault("residence", "Not living in residence");
        String studyTime = q.getOrDefault("time", "afternoon");
        String session = q.getOrDefault("session", "medium");

        RecommendationRequest.Builder builder = RecommendationRequest.builder()
                .limit(Math.max(150, repo.getAll().size()));
        if ("group".equals(mode)) builder.require(Amenity.GROUP_STUDY);
        else if ("individual".equals(mode)) builder.require(Amenity.INDIVIDUAL_STUDY);
        if (needPower) builder.require(Amenity.CHARGING_OUTLETS);
        if ("low".equals(q.get("crowd")) || "lowcrowd".equals(priority)) {
            builder.weights(ScoreWeights.of(0.26, 0.47, 0.07, 0.20));
        } else if ("quiet".equals(priority) || "QUIET".equals(noise)) {
            builder.weights(ScoreWeights.of(0.44, 0.30, 0.06, 0.20));
        } else {
            builder.weights(ScoreWeights.of(0.30, 0.32, 0.08, 0.30));
        }

        // Enriched metadata provides audience/access guidance but not verified card access.
        Map<String, JsonNode> extra = enrichedById();
        List<ObjectNode> ranked = new ArrayList<>();
        for (Recommendation result : engine.recommend(repo.getAll(), builder.build(),
                s -> occupancy == null ? OccupancyEstimate.unavailable() : occupancy.estimateFor(s))) {
            StudySpot s = result.getSpot();
            JsonNode detail = extra.get(s.getId());
            String access = detail == null ? "" : detail.path("accessPolicy").asText("");
            String assignedResidence = detail == null ? "" : detail.path("residence").asText("");
            if ("RESIDENTS_ONLY".equals(access) && !assignedResidence.equalsIgnoreCase(residence)) continue;
            double bonus = 0;
            ArrayNode notes = mapper.createArrayNode();
            result.getNotes().forEach(notes::add);
            if (detail != null) {
                for (JsonNode audience : detail.path("audience")) {
                    if (!major.isBlank() && audience.asText().equalsIgnoreCase(major)) {
                        bonus += 7;
                        notes.add("Relevant to your faculty; building access is not guaranteed");
                        break;
                    }
                    if (year.equalsIgnoreCase("First year") && "FIRST_YEAR".equals(audience.asText())) {
                        bonus += 4;
                        notes.add("First-year study-area match");
                        break;
                    }
                }
                if ("RESIDENTS_ONLY".equals(access)) {
                    bonus += 10;
                    notes.add("Residence matches your selection; verify room-card access");
                }
                if ("LIVELY".equals(noise) && "LIVELY".equalsIgnoreCase(detail.path("noiseLevel").asText())) bonus += 5;
                if ("MODERATE".equals(noise) && "MODERATE".equalsIgnoreCase(detail.path("noiseLevel").asText())) bonus += 4;
                if ("QUIET".equals(noise) && "QUIET".equalsIgnoreCase(detail.path("noiseLevel").asText())) bonus += 4;
            }
            ObjectNode node = mapper.createObjectNode();
            node.put("id", s.getId());
            node.put("score", RecommendationFitScorer.score(result, detail, major, year,
                    mode, noise, priority, studyTime, session));
            node.put("scoreMethod", "CALIBRATED_FIT_V2");
            node.put("engineScore", Math.round(result.getScore() * 10) / 10.0);
            // Previous bonus is informational only; not added to the calibrated score.
            node.put("facultyResidenceBonus", bonus);
            node.put("quietScore", result.getQuietScore());
            node.put("occupancyScore", result.getOccupancyScore());
            node.put("amenitiesScore", result.getAmenitiesScore());
            node.put("distanceScore", result.getDistanceScore());
            if (result.getDistanceMeters() != null) node.put("distanceMeters", result.getDistanceMeters());
            else node.putNull("distanceMeters");
            node.set("notes", notes);
            ranked.add(node);
        }
        ranked.sort(Comparator.comparingDouble((ObjectNode v) -> v.path("score").asDouble()).reversed());
        ArrayNode array = mapper.createArrayNode();
        for (int i = 0; i < Math.min(limit, ranked.size()); i++) array.add(ranked.get(i));
        sendJson(ex, 200, array);
    }

    private Map<String, JsonNode> enrichedById() throws IOException {
        Map<String, JsonNode> byId = new HashMap<>();
        if (datasetPath != null && Files.exists(datasetPath)) {
            JsonNode root = mapper.readTree(datasetPath.toFile());
            if (root.isArray()) for (JsonNode row : root) byId.put(row.path("id").asText(), row);
        }
        return byId;
    }

    private String facultyCode(String major) {
        switch (major.toLowerCase(Locale.ROOT)) {
            case "engineering": return "ENGINEERING";
            case "computer science": return "COMPUTER_SCIENCE";
            case "science": return "SCIENCE";
            case "arts": return "ARTS";
            case "commerce / sauder": return "COMMERCE";
            case "kinesiology": return "MEDICINE";
            case "medicine / health": return "MEDICINE";
            case "forestry": return "FORESTRY";
            case "education": return "EDUCATION";
            case "law": return "LAW";
            default: return "";
        }
    }

    private void busyness(HttpExchange ex) throws IOException {
        if (!"GET".equals(ex.getRequestMethod())) { error(ex, 405, "Method not allowed"); return; }
        Map<String, String> q = params(ex);
        only(q, "hour", "finals");
        int hour = clampInt(parseInt(q.getOrDefault("hour", "15")), 0, 23);
        boolean finals = "true".equalsIgnoreCase(q.getOrDefault("finals", "false"));
        ObjectNode all = mapper.createObjectNode();
        all.put("hour", hour); all.put("finals", finals);
        ObjectNode records = all.putObject("spaces");
        for (StudySpot s : repo.getAll()) {
            OccupancyEstimate estimate = occupancy == null ? OccupancyEstimate.unavailable() : occupancy.estimateFor(s);
            boolean recent = estimate.isAvailable();
            int base;
            if (recent) base = (int)Math.round(22 + (estimate.getValue() - 1) * 27);
            else {
                switch (s.getCrowding()) {
                    case LOW: base = 24; break;
                    case MODERATE: base = 49; break;
                    case HIGH: base = 70; break;
                    default: base = 47; break;
                }
            }
            ObjectNode entry = records.putObject(s.getId());
            entry.put("percent", crowdForecast(base, hour, finals));
            entry.put("source", recent ? "recent community reports" : "recorded crowding label");
            entry.put("reportsUsed", estimate.getReportsUsed());
            entry.put("category", recent ? estimate.getCategory().name() : s.getCrowding().name());
            ArrayNode hourly = entry.putArray("hourly");
            for (int h = 7; h <= 22; h++) hourly.add(crowdForecast(base, h, finals));
        }
        all.put("disclaimer", "Modelled estimate, not live occupancy or Google Maps popular times");
        sendJson(ex, 200, all);
    }

    private int crowdForecast(int base, int hour, boolean finals) {
        double curve = 17 * Math.exp(-Math.pow((hour - 13) / 3.8, 2))
                + 12 * Math.exp(-Math.pow((hour - 18) / 3.3, 2)) - 12;
        return clampInt((int)Math.round(base + curve + (finals ? 18 : 0)), 8, 98);
    }

    private synchronized void ratings(HttpExchange ex) throws IOException {
        Path path = dataDir.resolve("community_ratings.json");
        ObjectNode ratings = readObject(path);
        if ("GET".equals(ex.getRequestMethod())) {
            ObjectNode result = mapper.createObjectNode();
            for (String id : validIds) {
                JsonNode votes = ratings.path(id);
                if (!votes.isArray() || votes.isEmpty()) continue;
                double sum = 0;
                for (JsonNode value : votes) sum += value.asInt();
                ObjectNode n = result.putObject(id);
                n.put("average", Math.round(sum / votes.size() * 10) / 10.0);
                n.put("count", votes.size());
            }
            sendJson(ex, 200, result);
        } else if ("POST".equals(ex.getRequestMethod())) {
            JsonNode request = readBody(ex);
            String spotId = request.path("spotId").asText("");
            int rating = request.path("rating").asInt(-1);
            if (!validIds.contains(spotId) || rating < 1 || rating > 5) {
                error(ex, 400, "Invalid space or rating"); return;
            }
            ArrayNode votes = ratings.withArray(spotId);
            if (votes.size() >= 10000) { error(ex, 429, "Too many ratings"); return; }
            votes.add(rating);
            save(path, ratings);
            ObjectNode response = mapper.createObjectNode();
            response.put("saved", true);
            response.put("note", "Anonymous community-demo rating; no identity verification");
            sendJson(ex, 201, response);
        } else error(ex, 405, "Method not allowed");
    }

    private synchronized void photos(HttpExchange ex) throws IOException {
        Path indexPath = dataDir.resolve("photo_index.json");
        ObjectNode index = readObject(indexPath);
        if ("GET".equals(ex.getRequestMethod())) {
            ObjectNode result = mapper.createObjectNode();
            for (String id : validIds) {
                JsonNode list = index.path(id);
                if (list.isArray() && !list.isEmpty()) {
                    ArrayNode urls = result.putArray(id);
                    for (JsonNode item : list) urls.add("/api/web/photo/" + item.asText());
                }
            }
            sendJson(ex, 200, result);
        } else if ("POST".equals(ex.getRequestMethod())) {
            JsonNode request = readBody(ex);
            String id = request.path("spotId").asText("");
            String dataUrl = request.path("dataUrl").asText("");
            if (!validIds.contains(id) || !dataUrl.startsWith("data:image/jpeg;base64,")) {
                error(ex, 400, "Expected known spot and JPEG data URL"); return;
            }
            byte[] bytes;
            try { bytes = Base64.getDecoder().decode(dataUrl.substring("data:image/jpeg;base64,".length())); }
            catch (IllegalArgumentException e) { error(ex, 400, "Bad JPEG data"); return; }
            if (bytes.length < 40 || bytes.length > MAX_IMAGE || (bytes[0] & 255) != 255
                    || (bytes[1] & 255) != 216 || (bytes[bytes.length - 2] & 255) != 255
                    || (bytes[bytes.length - 1] & 255) != 217) {
                error(ex, 400, "Invalid or oversized JPEG"); return;
            }
            String file = UUID.randomUUID() + ".jpg";
            Path imageDir = dataDir.resolve("user_photos");
            Files.createDirectories(imageDir);
            Files.write(imageDir.resolve(file), bytes);
            index.withArray(id).add(file);
            save(indexPath, index);
            ObjectNode response = mapper.createObjectNode();
            response.put("url", "/api/web/photo/" + file);
            response.put("spotId", id);
            response.put("note", "Unmoderated course-demo upload on the local server");
            sendJson(ex, 201, response);
        } else error(ex, 405, "Method not allowed");
    }

    private void photoFile(HttpExchange ex) throws IOException {
        if (!"GET".equals(ex.getRequestMethod())) { error(ex, 405, "Method not allowed"); return; }
        String file = ex.getRequestURI().getPath().substring("/api/web/photo/".length());
        if (!file.matches("[0-9a-fA-F-]{36}\\.jpg")) { error(ex, 404, "Photo not found"); return; }
        Path path = dataDir.resolve("user_photos").resolve(file);
        if (!Files.isRegularFile(path)) { error(ex, 404, "Photo not found"); return; }
        sendBytes(ex, 200, Files.readAllBytes(path), "image/jpeg");
    }

    private synchronized void vending(HttpExchange ex) throws IOException {
        Path path = dataDir.resolve("vending_suggestions.json");
        ArrayNode list = readArray(path);
        if ("GET".equals(ex.getRequestMethod())) {
            sendJson(ex, 200, list);
        } else if ("POST".equals(ex.getRequestMethod())) {
            JsonNode request = readBody(ex);
            String place = request.path("place").asText("").trim();
            String items = request.path("items").asText("").trim();
            if (place.isBlank() || place.length() > 160 || items.length() > 280) {
                error(ex, 400, "Invalid location or description"); return;
            }
            ObjectNode entry = mapper.createObjectNode();
            entry.put("place", place); entry.put("items", items);
            entry.put("submittedAt", Instant.now().toString());
            list.add(entry);
            if (list.size() > 500) list.remove(0);
            save(path, list);
            sendJson(ex, 201, entry);
        } else error(ex, 405, "Method not allowed");
    }

    private ObjectNode readObject(Path path) throws IOException {
        if (!Files.exists(path)) return mapper.createObjectNode();
        JsonNode node = mapper.readTree(path.toFile());
        return node != null && node.isObject() ? (ObjectNode)node : mapper.createObjectNode();
    }
    private ArrayNode readArray(Path path) throws IOException {
        if (!Files.exists(path)) return mapper.createArrayNode();
        JsonNode node = mapper.readTree(path.toFile());
        return node != null && node.isArray() ? (ArrayNode)node : mapper.createArrayNode();
    }
    private void save(Path path, JsonNode value) throws IOException {
        Files.createDirectories(path.getParent());
        Path tmp = Files.createTempFile(path.getParent(), "chupa-", ".tmp");
        try {
            mapper.writerWithDefaultPrettyPrinter().writeValue(tmp.toFile(), value);
            try { Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE); }
            catch (AtomicMoveNotSupportedException e) { Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING); }
        } finally { Files.deleteIfExists(tmp); }
    }

    private JsonNode readBody(HttpExchange ex) throws IOException {
        byte[] bytes = ex.getRequestBody().readNBytes(MAX_JSON + 1);
        if (bytes.length > MAX_JSON) throw new IllegalArgumentException("Request exceeds limit");
        JsonNode node;
        try { node = mapper.readTree(bytes); }
        catch (JsonProcessingException e) { throw new IllegalArgumentException("Malformed request JSON", e); }
        if (node == null || !node.isObject()) throw new IllegalArgumentException("JSON object required");
        return node;
    }
    private Map<String, String> params(HttpExchange ex) {
        Map<String, String> map = new LinkedHashMap<>();
        String raw = ex.getRequestURI().getRawQuery();
        if (raw == null || raw.isEmpty()) return map;
        for (String pair : raw.split("&")) {
            String[] kv = pair.split("=", 2);
            String k = URLDecoder.decode(kv[0], StandardCharsets.UTF_8);
            String v = URLDecoder.decode(kv.length == 2 ? kv[1] : "", StandardCharsets.UTF_8);
            if (k.isBlank() || map.putIfAbsent(k, v) != null) throw new IllegalArgumentException("Bad query");
        }
        return map;
    }
    private void only(Map<String, String> query, String... allowed) {
        if (!Set.of(allowed).containsAll(query.keySet())) throw new IllegalArgumentException("Unknown query parameter");
    }
    private int parseInt(String value) { try { return Integer.parseInt(value); }
        catch (NumberFormatException e) { throw new IllegalArgumentException("Expected integer"); } }
    private int clampInt(int n, int min, int max) { return Math.max(min, Math.min(max, n)); }
    private void error(HttpExchange ex, int status, String description) throws IOException {
        ObjectNode node = mapper.createObjectNode(); node.put("error", description);
        sendJson(ex, status, node);
    }
    private void sendJson(HttpExchange ex, int status, JsonNode node) throws IOException {
        sendBytes(ex, status, mapper.writeValueAsBytes(node), "application/json; charset=utf-8");
    }
    private void sendBytes(HttpExchange ex, int status, byte[] content, String type) throws IOException {
        ex.getResponseHeaders().set("Content-Type", type);
        ex.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        // User photo files are immutable UUID-named resources. Keep them cached so
        // re-rendering Explore/Matches never re-downloads the same JPEG.
        ex.getResponseHeaders().set("Cache-Control", type.startsWith("image/")
                ? "private, max-age=604800" : "no-store");
        ex.sendResponseHeaders(status, content.length);
        try (var output = ex.getResponseBody()) { output.write(content); }
    }
}
