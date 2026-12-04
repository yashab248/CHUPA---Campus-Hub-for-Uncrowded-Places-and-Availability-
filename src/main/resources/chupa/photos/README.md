# CHUPA photos — replace illustrations with your real campus photographs

Each folder is named after the study space's **exact** `StudySpot.getId()` value (not the name).
For each location, add up to three distinct photos: `01.jpg`, `02.jpg`, `03.jpg`.
PNG is also supported; `.jpeg` works too. Mixed extensions work, e.g. `01.png`, `02.jpg`, `03.jpeg`.
No photos are bundled with this starter kit: the example illustrated cards are placeholders, **not photographs of the actual buildings**.

Examples:

```
src/main/resources/chupa/photos/
  ikb/01.jpg
  ikb/02.jpg
  ikb/03.jpg
  koerner/01.jpg
  koerner/02.jpg
  koerner/03.jpg
  nest/01.jpg
  nest/02.jpg
  nest/03.jpg
```

If the IDs in your dataset differ, rename the folder to exactly match each ID.

When you launch with Gradle or from a built JAR, images can be loaded from the classpath resources.
When working on the repository, CHUPA first looks under `src/main/resources/chupa/photos` so you can edit the images without a full rebuild.
To keep the photos outside the Git repo, launch with `-Dchupa.photos.dir=C:/path/to/my/chupa/photos`.

The image gallery supports zero, one, two, or three photos: arrow buttons appear only when there are at least two. Production with no photographs shows a static neutral illustration and the text `PHOTOS COMING SOON`. The standalone sample preview shows three different **illustrations** per location to demonstrate the navigation; it clearly labels them as illustrative.

The refresh button clears the image cache; after replacing photos, click Refresh. You can also restart the app.

Please only use images that your team has permission to distribute. Aim for a building exterior, a representative study area, and an interior/amenities photo for each location. Avoid images with clearly identifiable students unless you have permission to use those images.
