# CHUPA – Distance and Food & Coffee extension

This version is based on the user-supplied `presentation-NOT_PART_OF_MILESTONE_4_HASGOODFOTOS` ZIP. Existing study-space records, Java business logic, photos, search, recommendations and ratings are unchanged.

## Distances

Every existing non-CAFE study-location card now has a distance line immediately above its crowd estimate. It uses the Haversine formula and approximate campus building entrances or existing dataset coordinates. **It is straight-line distance, NOT walking-route distance, and may differ significantly from walking distances.** Distances are rounded (~10 m when under 1 km, 0.1 km when over).

The starting point is clearly labelled IKB as a **default reference only**. Go to Explore and choose `I'm near` to identify your current landmark, or press `Use my location` to request device location permission where supported. JavaFX WebView may not expose geolocation on all computers; the landmark selector works offline. No GPS coordinate is persisted; only a manually selected landmark is remembered locally.

Building locations are from [UBCGeodata / ubcv-locations](https://github.com/UBCGeodata/ubcv-locations), particularly [building main entrances (CSV)](https://github.com/UBCGeodata/ubcv-locations/blob/master/csv/ubcv_main_entrances.csv) (2016, Public Domain Dedication and License 1.0), supplemented by existing CHUPA approximate coordinates for newer facilities. Approximate building entrances do not imply a specific room or entrance access.

## Food & coffee

52 additional food vendors, dining rooms and restaurants are included alongside the original 14 study-café records (66 total before filtering). Entries are research listings, not new study-space records; they are not included in crowd estimates or study recommendations. The existing four area filters have an added `Wesbrook Village` option. Search includes food types and venue. Cards use the original style and have a functional details panel and Google Maps link. The existing photo-based study café cards and details are not altered.

Listings are drawn from UBC's campus food directories (accessed December 2, 2026):
- [Wesbrook Village](https://visit.ubc.ca/eat-drink-and-stay/restaurants/food-courts/wesbrook-village-food-court/)
- [University Boulevard](https://visit.ubc.ca/eat-drink-and-stay/restaurants/food-courts/university-boulevard-central-food-court/)
- [AMS Student Nest](https://visit.ubc.ca/eat-drink-and-stay/restaurants/food-courts/ams-nest-food-court/)
- [University Village](https://visit.ubc.ca/eat-drink-and-stay/restaurants/food-courts/university-village-food-court/)
- [Main Mall](https://visit.ubc.ca/eat-drink-and-stay/restaurants/food-courts/main-mall-food-court/)
- [UBC Dining overview](https://visit.ubc.ca/eat-drink-and-stay/restaurants/)

Food vendors and hours can change; **no prices, hours, star ratings, or photos were invented for new places**. The address is a shared venue/retail-zone address rather than a claimed exact storefront when not individually verified. One recently reported closure (Nicli Pizzeria Wesbrook, November 2026) was omitted pending verification. Check maps before traveling.

## Run on Windows

From the folder containing `gradlew.bat`, in separate terminals:

```powershell
.\gradlew.bat runServer --console=plain
.\gradlew.bat runDesktop
```

The only existing source file modified is `src/main/resources/chupa/web/index.html`. This documentation file is new. The ZIP contains all original supplied files, including photos and dataset. No changes have been pushed to GitHub.
