# CHUPA — Pixel-Matched Desktop Edition

This is the **full Java CHUPA project**, with the complete enhanced 77-record dataset, Java server, models, algorithms, photos, ratings, persistent occupancy reports, original Swing screens, and tests. The default desktop launcher has been rebuilt.

## What changed and why

The previous Swing dashboard approximated the HTML design with native labels and drop-downs; its alignment, spacing, cards, and questionnaire were visibly different. The default `ChupaDesktopApp` now creates a real **Java Swing `JFrame` with a JavaFX `JFXPanel` and embedded `WebView`**. That embedded engine renders the **EXACT same** `src/main/resources/chupa/web/index.html` source as the HTML design. The application opens **inside its own desktop window**, with no Chrome tab, URL bar, or browser installation required.

Your real backend is **unchanged**. The page is served from `ServerMain` and requests Java API endpoints on `localhost:8080`: `/api/catalog`, `/api/web/recommendations`, `/api/web/busyness`, `/api/web/ratings`, `/api/web/photos`, `/api/web/vending`, and the original `/api/spaces/*`. Your team's backend calculates the recommendations; the application is not a fake standalone preview.

## Exactly how to run it in IntelliJ (Windows)

1. Extract the ZIP and **open the inner `CHUPA_Desktop_Ranking_Photos_2026_12_01` directory** (the folder containing `build.gradle`).
2. Use JDK **21 or later** as your IntelliJ Project SDK and Gradle JVM. Wait for Gradle to import its dependencies, including **JavaFX**, on first launch (internet required).
3. Run `ca.ubc.chupa.server.ServerMain.main()` from `src/main/java/ca/ubc/chupa/server/ServerMain.java`. Keep it running. Expected: Java server started with 77 study-space records on port 8080.
4. Run `ca.ubc.chupa.app.ChupaDesktopApp.main()` from `src/main/java/ca/ubc/chupa/app/ChupaDesktopApp.java`.
5. The **CHUPA app window** opens. Explore/Find My Spot/Food & Coffee are all in this window, rendered with the original design. Maximize the app for the expected 1600px desktop layout.

### Terminal alternative

In terminal A: `./gradlew runServer` (Windows: `.\gradlew.bat runServer`).

In terminal B: `./gradlew runDesktop` (Windows: `.\gradlew.bat runDesktop`).

Or on Windows, double-click `START_CHUPA_SERVER_WINDOWS.bat`, then `START_CHUPA_DESKTOP_WINDOWS.bat`.

## Testing

Run `.\gradlew.bat clean test` on Windows (`./gradlew clean test` on macOS/Linux).

`test/java` contains the existing JUnit suite; the configured Gradle `sourceSets.test` includes it. Confirm test counts in `build/reports/tests/test/index.html` rather than relying only on `BUILD SUCCESSFUL`.

**Important validation note:** JavaFX WebView and its native platform libraries have to be downloaded from Maven Central on first build. The project can be reviewed from source in this environment, but its actual Windows embedded-view display must be confirmed on your own machine. Exact HTML/CSS markup is reused, although JavaFX's WebKit engine can differ slightly from Chromium in font rasterization and input widgets. This is an embedded application, not an external browser.

## What is preserved

- All Java backend and HTTP API source files from the 77-space project.
- `data/study_spaces.json` and all data resources, documentation, Gradle wrapper and tests.
- The original V5 Swing application, still launched with `ChupaClassicDesktopApp` or Gradle `runClassicDesktop`.
- The previous native-controls dashboard, still available via `ChupaLegacyDashboardApp` or Gradle `runLegacyDashboard` (for comparison only).
- The web-served HTML, retained as an asset of the desktop app; it is **not** opened in Chrome by the default launcher.

## Troubleshooting

- **The app says server offline:** Start `ServerMain`, verify `http://localhost:8080/api/web/health`, then choose **Try connecting again** in the app window.
- **JavaFX class not found:** Refresh the Gradle project in IntelliJ and ensure your JDK and Gradle JVM are set to 21+; the new OpenJFX dependencies must finish downloading.
- **Empty screen:** Verify the server runs with the **project root as working directory**, so `data/study_spaces.json` exists. Review the server's console output.
- **Wrong outer folder:** Open the directory containing `build.gradle` (not the containing ZIP extraction folder).
- **Other Java server running on port 8080:** Stop the older copy before starting this project's `ServerMain`.

No changes are made to your GitHub milestone branch by extracting or running this ZIP.
