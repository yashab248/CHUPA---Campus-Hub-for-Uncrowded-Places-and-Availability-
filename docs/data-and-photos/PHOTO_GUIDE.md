# CHUPA — Fast photo workflow for 77 locations

## What already works

The **Java backend already stores images by spot ID**. In the new desktop UI, open **Explore → any study space → View details → Add photos**, or go to **Food & coffee → Add photo**. You can select several pictures at once. The client converts them to smaller JPEGs and posts them to `/api/web/photos`; the local server saves them in `data/user_photos/` and updates `data/photo_index.json`. On next launch, those images appear in the cards and details. The 14 cafes are valid catalog IDs and are handled the same as other spaces.

The bundled residence reference images were obtained from the team's supplied research PDF; **check source permissions before publishing the app**. Do not present generic placeholder illustrations as actual photos of a venue.

## Recommended team workflow (fastest)

1. Open **`PHOTO_MANIFEST.csv`**, which lists the **exact 77 record IDs** and suggested filenames. Assign sections (libraries, engineering, residences, cafes) among teammates.
2. Take your own photos (respect room rules and people's privacy), or locate appropriately licensed images with permission and attribution. Capture the exterior/entrance and the actual study seating, ideally 2 photos per place. **Do not download and redistribute Google Maps user photos without rights**.
3. Save the photos in `photos_inbox/` as `<spot-id>.jpg`, `<spot-id>__02.jpg`, etc. Spaces and cafes use the same convention, e.g. `koerner-quiet.jpg` and `blue-chip-nest.jpg`. Alternatively use a folder named `photos_inbox/<spot-id>/` for several images.
4. On Windows, open a terminal **in the project root** and start `ServerMain` in IntelliJ. Install Python 3 if you don't have it. For PNG/WebP/oversized photos, install Pillow with `python -m pip install Pillow` (JPEG images smaller than 1.3 MB work without Pillow).
5. Preview the matches first:
   ```powershell
   python tools/bulk_upload_photos.py --dry-run
   ```
6. Import everything:
   ```powershell
   python tools/bulk_upload_photos.py
   ```
   The command skips records that already have photos on the server. Run with `--append` to add more images to those records.
7. Restart the CHUPA desktop window or revisit the Explore/Food page to see the images.

### Keeping photos when sharing the final ZIP

Before distributing the final application, include **`data/user_photos/` and `data/photo_index.json`** in the new release ZIP. These are where the server stores uploaded content. Just copying the HTML or the CSV does **not** transfer photos. Do not include unrelated private photos, faces without consent, or restricted residence interiors. When acquiring licensed photos, keep their source URL, creator, rights/licence, and any required attribution in a shared document.

### Limitations

The local photo-upload endpoint is anonymous and unmoderated; it is for the course demonstration on a trusted local computer, **not for exposing directly to the public internet**. Only images for IDs already in the 77-record dataset are accepted. Images are capped by the backend (approximately 1.3 MB per uploaded JPEG), so the browser and batch script resize/compress them before upload.

The UI supports *user-provided or suitably licensed images*. It does not automatically and legally pull photos from Google Maps; Google Places photo data involves provider terms, attribution, and potentially billing.
