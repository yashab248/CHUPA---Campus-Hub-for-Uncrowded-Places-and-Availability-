# CHUPA Desktop — UI & Photo Refinements (December 1, 2026)

This folder is the **complete Java project**, not just a UI patch. `ChupaDesktopApp` still launches the CHUPA desktop window via Swing + embedded JavaFX WebView. `ServerMain` still provides the existing backend APIs, and the previous native Swing application remains in the project.

## Changes in this revision

- **First screen:** The dark lamp hero expands to the available desktop viewport. The three white statistics tiles begin **below the fold** and appear when you scroll.
- **Lamp:** Two existing photo assets fade smoothly over approximately **1.55 seconds** when you press the light button. No instantaneous background-image swap.
- **Smoothness:** Images are now loaded as individually cached static assets instead of embedding about 1.7 MB of Base64 data inside JavaScript. Blur effects on scrolling overlays are removed. Desktop-only wheel interpolation reduces sudden jumps; time-of-day forecast changes are debounced to prevent bursts of HTTP requests. These measures should help the JavaFX WebView, but hardware performance still needs to be checked on the user's Windows machine.
- **Photos:** The backend's existing `/api/web/photos` upload/storage service remains intact. Desktop Explore details accept **multiple photos**, and Food & coffee cards display actual images whenever they are available; the cards now have a direct **Add photo** action. No location is represented with a fabricated photograph.
- **Batching:** New `PHOTO_MANIFEST.csv`, `photos_inbox/`, and `tools/bulk_upload_photos.py` make it possible to prepare and upload pictures for the **77 catalog locations, including 14 cafes**. See `PHOTO_GUIDE.md`.

## Launching

1. Open the folder containing `build.gradle` in IntelliJ.
2. Stop any previously running CHUPA server that uses port 8080.
3. Run `ca.ubc.chupa.server.ServerMain` and leave it running.
4. Run `ca.ubc.chupa.app.ChupaDesktopApp` to open the **desktop application window**, not Chrome.
5. Scroll down from the Home screen to see the three statistics tiles.

You can also use the existing `START_CHUPA_SERVER_WINDOWS.bat` and `START_CHUPA_DESKTOP_WINDOWS.bat` scripts. For the Gradle test suite, run `./gradlew clean test` (macOS/Linux) or `.\gradlew.bat clean test` (Windows).

## Photos and rights

The project still contains the original residence reference images that came from the team's PDF; they are now separate resource files. The team must confirm permissions before publishing copies. Other study spaces and cafes show honest placeholders until you add original or properly licensed photos. **Do not bulk-download Google Maps user photos to include in a downloadable ZIP** without appropriate usage rights and required attribution.

Uploaded images are saved by the running server under `data/user_photos/`, with an index in `data/photo_index.json`. Include both when distributing a ZIP with populated photos. This uploader is for a local class project, not a publicly exposed production service.

## Verification performed

- All **42 production Java files compiled** against dependency API-compatible stubs; this is not a substitute for a full Gradle build.
- JavaScript passed `node --check`.
- Browser-compatibility checks using mocked Java API responses: 77 catalog records, 14 cafes, Koerner search (2 matches), quiz and ranking display, lamp opacity mid-transition, white stats strip outside initial viewport, and uploading a cafe image through the photo POST endpoint.
- Not performed here: a full Gradle test run with actual downloaded dependencies; benchmarked JavaFX/WebView scrolling performance on Windows.
