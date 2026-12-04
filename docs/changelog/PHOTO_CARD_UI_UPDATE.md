# CHUPA photo-card cleanup and scrolling performance

- Removed the black translucent “Location photo” label and the large “Add photo” buttons from all **Explore** study-space cards.
- Removed “Add photo” from café cards and result thumbnails. Photos appear unblocked; bookmarks and Details still work.
- Kept the photo-upload controls **inside each location Details view** for future corrections or missing photos. The saved photos were not deleted.
- Removed the desktop wheel-event animation loop; JavaFX WebView now uses native wheel scrolling without JS interception.
- Debounced search rendering (90 ms) and avoided redrawing hidden pages during crowd updates.
- Photo URLs are now browser-cacheable (7 days) with distinct UUID filenames; images remain stored by the Java backend.
- Recompressed the 74 included photo-cache JPEGs to ≤920 px long edge, preserving originals in collected_photos. This reduces upload memory and image decode work.
- Reduced expensive hover repaint effects only in embedded desktop mode; left the HTML visual design intact.

## Start

Open the extracted project root (the folder containing build.gradle) in IntelliJ. Run ServerMain from the project root using `./gradlew runServer` (`.\gradlew.bat runServer --console=plain` on Windows), then launch `ChupaDesktopApp` (`.\gradlew.bat runDesktop` in a second terminal). Only one backend can use port 8080.

For existing working projects that already include a newer Gateway entry, apply just the two changed source files from this package instead of replacing the full data directory.

**Note:** Native scrolling on Windows/JavaFX still needs real-device validation; removing the wheel interception fixes a known source of delay but exact smoothness depends on hardware and JavaFX rendering.
