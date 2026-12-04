## Study Space Data Management & Processing (Yash Kulkarni)

This component owns how CHUPA stores, loads, validates and analyses its data. It has no
dependency on the UI or the HTTP layer: the server calls it, and it never calls the server.

### What it provides

| Capability | Classes | Package |
|---|---|---|
| Validated, immutable domain objects | `StudySpot` (with nested `Crowding` enum), `DailyHours`, `NoiseLevel`, `OccupancyReport` | `ca.ubc.chupa.model` |
| Read-only study-space catalog loaded from JSON | `StudySpotRepository` | `model` |
| Thread-safe, persistent community occupancy reports | `OccupancyRepository` | `model` |
| Time-weighted occupancy estimation | `OccupancyEstimator`, `OccupancyEstimate`, `OccupancyService` | `ca.ubc.chupa.processing` |
| Haversine distance | `GeoUtils` | `processing` |
| Multi-criteria recommendation ranking | `RecommendationEngine`, `RecommendationRequest`, `ScoreWeights`, `Recommendation`, `Amenity` | `processing` |

### Data files

| File | Purpose |
|---|---|
| `data/study_spaces.json` | Study-space catalog (UTF-8 JSON array), read at startup. Hand-curated sample data: hours, noise levels and coordinates are approximate and **not guaranteed accurate**. |
| `data/occupancy_reports.json` | Created at runtime. Persists community occupancy reports across server restarts. Safe to delete (it is recreated). |

A study-space record looks like this. `weeklyHours` uses the same `{closed, opens, closes}` shape the
server sends to the client, and `latitude`, `longitude`, `noiseLevel`, `accessibleEntry` and
`crowdingTimestamp` are optional:

```json
{
  "id": "koerner-quiet",
  "name": "Koerner Library - Quiet Floors",
  "building": "Koerner Library",
  "individualStudy": true,
  "groupStudy": false,
  "chargingOutlets": true,
  "crowding": "MODERATE",
  "noiseLevel": "QUIET",
  "latitude": 49.2666,
  "longitude": -123.2552,
  "weeklyHours": {
    "MONDAY": { "closed": false, "opens": "08:00", "closes": "22:00" },
    "SUNDAY": { "closed": true }
  }
}
```

### Design decisions

**Validation at the boundary.** `StudySpot` and `OccupancyReport` enforce their invariants in the
constructor (non-blank ids, a full seven-day schedule, coordinates in range, valid enum values), so an
invalid object cannot exist anywhere downstream. This satisfies requirements R01-R08.

**Fail loudly on a broken file, tolerate a broken record.** If the catalog file is missing, is not
valid JSON, or is not an array, `StudySpotRepository.load` throws an `IOException` (requirement R28).
If a single record is invalid or duplicated, that record is skipped and described in `getWarnings()`
so one typo cannot take down the whole server.

**Concurrency.** The catalog is immutable once loaded, and the occupancy store publishes immutable
snapshots through a `volatile` field, so request threads read without locking and never observe a
half-updated state.
Writes to the occupancy store (`submit`, `load`) are `synchronized`, so simultaneous submissions are
serialized and none is lost. This is verified by tests that fire 160 submissions from 16 threads and
check that every one is retained and persisted.

**Crash-safe persistence.** A report is written to disk *before* it becomes visible in memory. The file
is written to a temporary sibling and moved into place atomically, so an interrupted write cannot
corrupt the data file. If the write fails, the submission is rejected and memory is unchanged, so
memory and disk never disagree. Reports older than 24 hours are pruned.

### Algorithms

**Time-weighted occupancy estimate.** Each report of age *t* minutes gets weight
`w = exp(-lambda * t)` with `lambda = ln 2 / 30`, so a report loses half its influence every 30
minutes. Reports older than 120 minutes are ignored. With LOW = 1, MODERATE = 2, HIGH = 3,

`O = sum(w_i * o_i) / sum(w_i)`

and `O` maps back to a category (`< 5/3` LOW, `< 7/3` MODERATE, otherwise HIGH). If there are no
sufficiently recent reports the result is explicitly **unavailable**; it is never guessed.
Complexity is O(n) in the number of reports.

**Haversine distance.** `a = sin^2(dPhi/2) + cos(phi1) cos(phi2) sin^2(dLambda/2)`,
`d = 2R asin(sqrt(a))`, with `R = 6,371,000 m`. This is straight-line distance, an approximation of
walking distance.

**Recommendation score.** Spaces missing a *required* amenity (or outside an optional radius) are
eliminated first. Each remaining space is scored 0-100 on four criteria and combined:

`S = 0.30 Q + 0.30 O + 0.20 D + 0.20 A` (default weights; adjustable and re-normalized)

| Criterion | Definition |
|---|---|
| Quietness Q | QUIET 100, MODERATE 50, LIVELY 0 |
| Occupancy O | `(3 - v) / 2 * 100` from the time-weighted estimate `v`; falls back to the recorded crowding label if there are no recent reports |
| Distance D | `100 * (1 - d / walkingRange)`, clamped to 0-100 (default range 1500 m) |
| Amenities A | Percentage of *preferred* amenities the space provides |

Results are sorted by score (ties broken by name, then id): O(n log n). Missing data is scored
neutrally (50) and an explanatory note is attached to the result, so incomplete data cannot create a
misleadingly high or low ranking. If no origin is supplied, distance is dropped and its weight is
redistributed over the other criteria.

### Integration guide for the server layer

```java
// startup
StudySpotRepository spots = StudySpotRepository.load(Path.of("data", "study_spaces.json")); // IOException => startup error (R28)

OccupancyRepository reports = new OccupancyRepository(spots, Path.of("data", "occupancy_reports.json"));
reports.load();                                            // missing file is fine (first run)

OccupancyService occupancy = new OccupancyService(reports);
RecommendationEngine engine = new RecommendationEngine();
ObjectMapper mapper = StudySpotRepository.mapper();        // shared JSON configuration
```

The existing `StudySpotServer` already serves `GET /api/spaces` and `GET /api/spaces/{id}` from a
`StudySpotRepository`. The occupancy and recommendation endpoints below are provided by this component
and are ready to be wired into the server:

| Endpoint | Call | Errors |
|---|---|---|
| `GET /spots` | `spots.getAll()` | |
| `GET /spots/{id}` | `spots.findById(id)` | empty Optional -> 404 |
| `GET /spots/{id}/occupancy` | `occupancy.estimate(id)` | `UnknownStudySpotException` -> 404 |
| `POST /spots/{id}/occupancy` | `occupancy.submit(id, level)` | `UnknownStudySpotException` -> 404, `IllegalArgumentException` -> 400, `IOException` -> 500 |
| `GET /spots/recommendations` | `engine.recommend(spots.getAll(), request, occupancy::estimateFor)` | `IllegalArgumentException` while building the request -> 400 |

### Running

```
./gradlew runServer --args="data/study_spaces.json 8080"
```

This loads the dataset and starts the HTTP server on the given port (defaults: `data/study_spaces.json`,
8080). If the dataset cannot be read or parsed, the program prints a startup error and exits (R28).

### Testing

Tests live in the root-level `test/` folder (configured in `build.gradle`).

```
./gradlew test
```

| Test class | What it verifies |
|---|---|
| `DailyHoursTest` | Parsing, boundaries, rejection of malformed hours |
| `StudySpotRepositoryTest` | Loading, skipped bad/duplicate records, missing/malformed/non-array files, JSON round trip, concurrent reads |
| `OccupancyEstimatorTest` | Recent reports outweigh old ones, half-life weighting, freshness window, future timestamps, unavailable estimate |
| `OccupancyRepositoryTest` | Validation, persistence across restart, corrupt file handling, pruning, failed-write rollback, 160 concurrent submissions |
| `GeoUtilsTest` | Known distances, symmetry, invalid coordinates |
| `RecommendationEngineTest` | Mandatory filtering, each criterion, radius, neutral scoring of missing data, ordering and ties |

### Known limitations

- Crowding labels and occupancy estimates come from a static dataset and community reports. They are
  **not** live measurements, and weekly hours do not account for holidays or closures.
- Distance is straight-line, not walking distance.
- Reports are anonymous and unmoderated; there is no spam protection beyond validation.
