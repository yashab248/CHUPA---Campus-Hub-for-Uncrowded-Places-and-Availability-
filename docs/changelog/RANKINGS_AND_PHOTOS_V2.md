# CHUPA rankings and photo update (December 2026)

## More meaningful percentage differences
`/api/web/recommendations` is calculated entirely in Java and now uses `RecommendationFitScorer` to produce a stricter **comparative fit index**. The team's original `RecommendationEngine` is not modified and its score is still returned as `engineScore` for inspection. The displayed `score` considers the raw engine result, preferred noise, typical weekday opening hours at the requested time/session, academic relevance, data confidence, stated priority, and known conveniences. Estimated information earns less weight than sourced information. Scores are capped below 100 because access and availability are not verified. **These are not probabilities of seat availability.** Identical data can still result in legitimate ties; no fake differences are injected. The calendar-hours check uses recorded typical Monday hours, not today's actual hours or holidays.

The UI requests **up to 20** matches but displays **10** initially. Click **Show 10 more matches ↓** to reveal ranks **11–20** with the same sorted results and original rank numbers. If fewer than 20 spots meet hard requirements, the button reveals only the remaining matches or stays hidden.

## Photos
All Explore study-space cards, match results, and detail drawers now show **PHOTO NOT ADDED YET** when no matching photo is available and include a direct **Add photo** button. Cafés retain their photo-upload controls. Images uploaded through the desktop window go to `/api/web/photos` on the Java server and are stored in `data/user_photos` with `data/photo_index.json`. The bulk importer `tools/bulk_upload_photos.py` remains available; use `PHOTO_MANIFEST.csv` for exact IDs.

### Licensed building reference photographs
A few additional exterior/building photos are linked to Wikimedia Commons and are shown **only if the user's computer can fetch the image from the internet**. They are clearly labeled as building references, *not photos of the specific room*. These are **not bundled into the ZIP** and are distinct from locally uploaded images. Source/license and attribution details are recorded in `PHOTO_CREDITS.md`. Local uploads take priority over all remote references. For an offline demo, use the built-in upload or bulk importer to add team-captured photos. Photos for cafés and most study areas remain unfilled rather than represented by fabricated imagery.

## Launch
Run `ServerMain`, then `ChupaDesktopApp` in IntelliJ, or the corresponding Windows scripts. Run tests with `./gradlew test` (`.\gradlew.bat test` on Windows). No changes have been pushed to the group's GitHub branch.
