# CHUPA — Pictures.pdf photo integration

This project is the complete native Java desktop CHUPA application, with the photographs
from the team's `Pictures.pdf` preloaded into the existing Java photo storage.

## Results

- **76** photograph images extracted from `Pictures.pdf`.
- **74 of the existing 77 catalog entries** now have one preloaded photo automatically.
- **2 Gateway Building photos** are supplied in `collected_photos/`, but Gateway is NOT in
  the 77-entry `data/study_spaces.json` bundled with the latest project source provided
  to this assistant. If your local copy includes a Gateway record, use the importer
  below to attach the photos to that record automatically.
- The PDF contains no extractable photograph for:
  - `nest-pit` — The Nest - The Pit (the PDF explicitly says "no foto yet").
  - `eos-lounge` — Earth and Ocean Sciences - Study Area.
  - `cedar-cafe-moa` — Cedar Cafe at MOA.

## Option A — Open this complete project

1. Extract the `CHUPA_Desktop_With_Pictures_Full_Project.zip` archive.
2. Open the extracted project folder containing `build.gradle` in IntelliJ.
3. Start the Java server from the project root:

   `./gradlew runServer` on macOS/Linux, or `\.\gradlew.bat runServer` on Windows.

4. In a second terminal, start the native JavaFX-in-Swing desktop client:

   `./gradlew runDesktop` on macOS/Linux, or `\.\gradlew.bat runDesktop` on Windows.

5. Visit Explore and Food & Coffee; images should appear automatically. The files
   are already registered in `data/photo_index.json`, and their JPEGs are stored
   in `data/user_photos/`. No individual upload clicks or Python steps are required.

## Option B — Keep YOUR latest local project, including your Gateway addition

**Recommended if you've already made changes after the last project ZIP.** Extract
`CHUPA_Pictures_Only_AddOn.zip` and copy its `CHUPA_Pictures_AddOn` directory into
your current project root. You do not need to replace any Java or other project files.

From your project's IntelliJ PowerShell terminal run:

    python CHUPA_Pictures_AddOn/install_photos.py --project . --photos CHUPA_Pictures_AddOn/collected_photos --dry-run

Then, to actually import all missing images:

    python CHUPA_Pictures_AddOn/install_photos.py --project . --photos CHUPA_Pictures_AddOn/collected_photos

The importer does NOT replace your own photos or remove old entries. It matches
location IDs, detects Gateway using the record's name, and writes new files to
`data/user_photos` while updating `data/photo_index.json`. It is safe to rerun;
matching photos are skipped. Existing `photo_index.json` is backed up as
`data/photo_index.before_pdf_import.json` before the first update.

Restart the Java server and desktop app after importing.

## Verification and provenance

`PHOTO_MATCH_REPORT.csv` traces every extracted picture to its PDF page and
corresponding CHUPA spot ID. `collected_photos/` contains all extracted compressed
JPEG images. The JPGs were resized if needed (max 1440 px) so the backend accepts
them. Their identities are based on the labels in the supplied PDF, not on an
independent on-site verification. Some labels use photographs of a building rather
than a particular study lounge.

**Before public distribution:** Photos in `Pictures.pdf` were supplied by the team,
but their photographers, licences, consent and redistribution rights have not been
independently verified. Confirm permissions and appropriate attribution before
publishing images beyond a local course demo.

The app's existing anonymous photo endpoint is appropriate for a trusted local
demo only. Do not expose it directly to the public internet without moderation
and authentication.
