# What was actually verified for this release

## Passed source/build checks

- The exact `<style>` contents and header from the standalone HTML mockup are **byte-for-byte identical** to `src/main/resources/chupa/web/index.html`.
- No original project source file, resource, test file or data file was dropped from the prior native-desktop ZIP.
- 42 production Java source files compile against API-compatible stand-ins for Jackson and JavaFX, catching Java syntax, signatures and most integration type errors.
- A Chromium test of this **same HTML asset**, using mocked API responses with the 77-record dataset, confirmed: 77 places visible, Koerner search returns two entries, 14 cafés render, the three-step questionnaire triggers a recommendation request, detail view loads, ratings are submitted, and occupancy requests are sent. No JavaScript page errors were observed.
- The default `ChupaDesktopApp` no longer launches a normal browser or the prior hand-made Swing dashboard. It creates a `JFrame` containing a `JFXPanel` and `WebView` connected to `ServerMain`.

## Not yet verified

- Full Gradle `clean test` with real dependencies, because Gradle 9.7.1 and the native JavaFX libraries could not be fetched in this packaging environment.
- Native Windows JavaFX WebView rendering and interactions; confirm them on your Windows machine before grading or merging. WebKit and Chromium can have minor rendering differences despite identical HTML/CSS.
- Live Google Maps popular-time data; crowd estimates are from the project's Java model, not the Google Maps popular-times feed.

**Release gate:** In IntelliJ on Windows run `ServerMain`, `ChupaDesktopApp`, and `./gradlew.bat clean test`; confirm all three key screens visually and test ratings and recommendations against the local Java server.
