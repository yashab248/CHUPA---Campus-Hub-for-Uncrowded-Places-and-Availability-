# CHUPA — integrated browser frontend (Group 24)

This package starts from the supplied milestone-4 project with **77 study-space records**. It retains the complete existing Swing app, Java backend, data files, source code, test suite, Gradle wrappers, and project documentation. The new responsive frontend is the cinematic browser design, served by the same Java HTTP server.

## Quick start (Windows)

1. Extract **the entire ZIP** into a writable folder. Do not run inside the ZIP archive.
2. Install **JDK 21+** (the Java Development Kit). A separate IntelliJ installation is **not** required.
3. Double-click **`START_CHUPA_WINDOWS.bat`**. On the first launch the Gradle wrapper needs internet to download Gradle and Jackson.
4. Your browser should open. If it does not, manually visit **http://localhost:8080/** while the black console window is running.
5. Keep that console running during your demo. Close it (or press Ctrl+C) to stop the server.

Alternatively use IntelliJ: open the project root and run `ServerMain.java`, then browse to http://localhost:8080/. The original Swing application still launches from `ChupaDesktopApp.java` if you want it.

**macOS/Linux:** `./START_CHUPA_MAC_LINUX.sh` after granting executable permissions if needed. Chrome/Edge/Firefox are supported browsers; the site is responsive.

**IMPORTANT:** Unlike the previous standalone HTML preview, **do not open `src/main/resources/chupa/web/index.html` directly**. It needs the server for data and interactions. All requests are same-origin under http://localhost:8080/.

## What is connected to the Java backend

| Browser feature | Java data/service | Notes |
| --- | --- | --- |
| Explore, search, filters | `GET /api/catalog` + validated `StudySpotRepository` | Enriched JSON with 77 records, rather than only the 16 old seed records. |
| Faculty, year, residence, noise/outlets preferences | `GET /api/web/recommendations` + actual `RecommendationEngine` | Engine score plus clearly separated faculty/residence relevance adjustments. Residence-only records are excluded unless the chosen residence matches; **the app does not verify identity or grant access**. |
| Crowd busyness slider / finals adjustment | `GET /api/web/busyness` + Java `OccupancyService` | Modelled estimates based on recent reports or baseline labels plus a time-of-day/finals curve; **not live Google Maps data**. |
| Report crowding | `POST /api/spaces/{id}/occupancy` | Uses the team's existing persistent `OccupancyRepository`. |
| Personal and community ratings | `GET/POST /api/web/ratings` | Anonymous ratings persisted in `data/community_ratings.json`. Your selected stars are also remembered in your browser; do not mistake demo ratings for verified user reviews. |
| Photos | `GET/POST /api/web/photos` | Uploads compressed JPEGs to `data/user_photos/`, tracked in `data/photo_index.json`. Some residence photos in the page originate from the research PDF; verify image rights before publishing. |
| Nearby cafés and vending notes | Enriched `data/study_spaces.json` | Food cards come from the 14 CAFE records. Campus building directory remains **research-only**. |
| Vending suggestions | `GET/POST /api/web/vending` | Saved to `data/vending_suggestions.json`; no moderation in this course demo. |
| Google Maps | External Google Maps search/directions links | **No official Google popular-times feed/API** is integrated; cached source ratings in the dataset are not real-time. |

All new browser routes were added through `WebExperienceApi.java`, leaving the original `/api/spaces`, `/api/spaces/recommendations`, `/api/spaces/{id}`, and `/api/spaces/{id}/occupancy` routes and the team’s model/processing classes in place.

## Source layout

- `src/main/resources/chupa/web/index.html` — fully self-contained responsive HTML/CSS/JS frontend with bundled hero/logo assets, loaded by the server at `/`.
- `src/main/java/ca/ubc/chupa/server/WebExperienceApi.java` — browser API adapter and additional feedback persistence.
- `src/main/java/ca/ubc/chupa/server/WebAppMain.java` — single-command launcher that opens the default browser.
- `ServerMain.java` and `StudySpotServer.java` — minimally modified to register the web adapter and pass the enriched dataset path.
- Original Java Swing files remain in `src/main/java/ca/ubc/chupa/view/` and `src/main/java/ca/ubc/chupa/app/`.
- Original tests remain in `test/java/ca/ubc/chupa/`.

## Updating the dataset

Edit `data/study_spaces.json`, validate with `python tools/build_dataset.py` as appropriate, and restart the server. Only records accepted by the `StudySpotRepository` are presented. The web page no longer silently imports unrelated JSON as a fake client-side catalog. The `data/verification_checklist.csv` describes further items that need manual validation.

## Testing

```powershell
.\gradlew.bat clean test
```

For a quick API check while the server runs, visit `/api/web/health`, `/api/catalog`, and `/api/web/recommendations?limit=5` in a browser. The web page itself should show 77 spaces, and both filters and questionnaire rankings should work. Verify photo/rating/occupancy submissions locally before use in the demo. The supplied environment used to prepare this package could validate the browser JavaScript syntax and run browser-based integration simulations, but could not download the project's pinned Gradle distribution, so a full real Java/Gradle run is still required on your computer.

## Known limitations and security

- **No direct HTML file mode.** The Java backend must be running. This is intentional: the page does not simulate a database when the server is absent.
- **No Google popular-times API.** All busyness percentages are **forecasts**, not real crowds or guaranteed seats.
- **Dataset verification required.** New entries include estimated/approximate coordinates, operating hours, access notes, and restricted residence spaces. The faculty/year/residence questionnaire is not an entitlement check.
- **Feedback is an unauthenticated, local course-demo feature.** Do not expose this server to the public internet without login, rate limiting, moderation, and stronger upload restrictions. Persistent feedback is written alongside the dataset; the server needs write permission for the `data/` directory.
- **Photos may be incomplete.** A fallback illustration is shown when no photo is available.
- **No standalone executable yet.** The launch scripts require a JDK; a distributable Windows installer would need a separate jpackage build.

This is a new integration package. It does **not** modify the existing GitHub `milestone-4` branch until you explicitly choose to commit or push it. Keep the group's contributions and source history intact when merging.
