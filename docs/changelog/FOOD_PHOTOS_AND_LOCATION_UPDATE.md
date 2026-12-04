# CHUPA: Food photos and actual-location support

This version is based on the previous CHUPA_Distance_And_Campus_Food_Expanded_FULL_PROJECT.zip.

## Food

- 54 photos from the 33-page supplied `All new food locations.pdf` were matched in visual order to their businesses and rendered as 960x600 (8:5) JPEG crops. PDF page backgrounds and margins were not imported.
- Removed Rogers Chocolates and The Soup Market, explicitly flagged as closed in the supplied PDF.
- Replaced a generic Tim Hortons entry with **Forestry**, **North Parkade**, and **Sauder Building** entries.
- Added Freshslice at the AMS Nest, Freshslice in University Village and Ramen Danbo UBC.
- All originally listed study spots and photo uploads remain unchanged. Open Kitchen had no image in the submitted PDF; it retains the original placeholder.
- Images are supplied by the project team. Confirm reuse rights for any third-party photos before publishing CHUPA publicly.

## Location

- **Use my location** in the embedded desktop starts a one-time token on the LOCAL Java server, opens the operating-system default browser to localhost, and asks for browser geolocation permission.
- After permission, the browser submits device coordinates to the local server *in memory only*; CHUPA polls the result and updates study and food distances in its desktop window. Nothing is transmitted to a cloud service and coordinates are not stored on disk.
- A desktop WebView cannot directly use navigator.geolocation reliably; the browser permission handoff is intentional.
- Windows and browser Location Services must be allowed, and the browser must be able to access localhost. If not, the user can pick an honest reference point.
- All distances are approximate *straight-line* distances; some food outlets have venue-area location anchors, not individually surveyed storefront coordinates. This is disclosed on their cards.
- Coordinates are not refreshed continuously; use the button again after moving.

## Start

PowerShell in the folder with `gradlew.bat`:

```
.\gradlew.bat runServer --console=plain
```

In another PowerShell terminal:

```
.\gradlew.bat runDesktop
```

Test the location button from **Explore** or **Food & Coffee**. A browser permission page will open; click Share location there and return to the CHUPA desktop window.

## Source of new photo/name mapping

- PDF p. 1: Blenz Coffee → `src/main/resources/chupa/web/assets/food-blenz-coffee.jpg`
- PDF p. 2: Chef Hung Taiwanese Beef Noodle → `src/main/resources/chupa/web/assets/food-chef-hung-taiwanese-beef-noodle.jpg`
- PDF p. 2: Doughgirls → `src/main/resources/chupa/web/assets/food-doughgirls-comfort-kitchen-bakeshop.jpg`
- PDF p. 3: Freshii → `src/main/resources/chupa/web/assets/food-freshii.jpg`
- PDF p. 3: Neptune Chinese Kitchen → `src/main/resources/chupa/web/assets/food-neptune-chinese-kitchen.jpg`
- PDF p. 4: Togo Sushi → `src/main/resources/chupa/web/assets/food-togo-sushi-wesbrook.jpg`
- PDF p. 4: Big Star Sandwich → `src/main/resources/chupa/web/assets/food-big-star-sandwich-wesbrook.jpg`
- PDF p. 5: Sports Illustrated Clubhouse → `src/main/resources/chupa/web/assets/food-sports-illustrated-clubhouse.jpg`
- PDF p. 6: ShareTea → `src/main/resources/chupa/web/assets/food-sharetea-wesbrook.jpg`
- PDF p. 7: Poke by Ryuu → `src/main/resources/chupa/web/assets/food-poke-by-ryuu.jpg`
- PDF p. 7: Lucky’s Exotic Bodega → `src/main/resources/chupa/web/assets/food-lucky-s-exotic-bodega.jpg`
- PDF p. 8: Ryuu Japanese Kitchen → `src/main/resources/chupa/web/assets/food-ryuu-japanese-kitchen.jpg`
- PDF p. 8: Murchie’s Fine Tea & Coffee → `src/main/resources/chupa/web/assets/food-murchie-s-fine-tea-coffee-wesbrook.jpg`
- PDF p. 9: Body Energy Club → `src/main/resources/chupa/web/assets/food-body-energy-club-ubc.jpg`
- PDF p. 9: Browns Crafthouse → `src/main/resources/chupa/web/assets/food-browns-crafthouse.jpg`
- PDF p. 10: Chipotle → `src/main/resources/chupa/web/assets/food-chipotle-ubc.jpg`
- PDF p. 10: Chachi’s Sandwiches → `src/main/resources/chupa/web/assets/food-chachi-s-sandwiches-ubc.jpg`
- PDF p. 10: Chatime → `src/main/resources/chupa/web/assets/food-chatime-ubc.jpg`
- PDF p. 11: DownLow Chicken Shack → `src/main/resources/chupa/web/assets/food-downlow-chicken-shack-ubc.jpg`
- PDF p. 12: Kinton Ramen → `src/main/resources/chupa/web/assets/food-kinton-ramen-ubc.jpg`
- PDF p. 13: Nori Bento & Udon → `src/main/resources/chupa/web/assets/food-nori-bento-udon.jpg`
- PDF p. 13: Osmow’s Shawarma → `src/main/resources/chupa/web/assets/food-osmow-s-shawarma-ubc.jpg`
- PDF p. 14: Rain or Shine Ice Cream → `src/main/resources/chupa/web/assets/food-rain-or-shine-ice-cream-ubc.jpg`
- PDF p. 14: Sesame → `src/main/resources/chupa/web/assets/food-sesame-ubc.jpg`
- PDF p. 14: Steve’s Poké Bar → `src/main/resources/chupa/web/assets/food-steve-s-pok-bar-ubc.jpg`
- PDF p. 15: Uncle Fatih’s Pizza → `src/main/resources/chupa/web/assets/food-uncle-fatih-s-pizza-ubc.jpg`
- PDF p. 15: Grand Noodle Emporium → `src/main/resources/chupa/web/assets/food-grand-noodle-emporium.jpg`
- PDF p. 16: Honour Roll Sushi → `src/main/resources/chupa/web/assets/food-honour-roll-sushi.jpg`
- PDF p. 16: Kyros Kitchen → `src/main/resources/chupa/web/assets/food-kyros-kitchen.jpg`
- PDF p. 17: The Delly → `src/main/resources/chupa/web/assets/food-the-delly.jpg`
- PDF p. 17: Seoul Hotdog → `src/main/resources/chupa/web/assets/food-seoul-hotdog.jpg`
- PDF p. 18: Presto → `src/main/resources/chupa/web/assets/food-presto-main-mall.jpg`
- PDF p. 18: Tim Hortons (Forestry) → `src/main/resources/chupa/web/assets/food-tim-hortons-forestry.jpg`
- PDF p. 18: Tim Hortons (North Parkade) → `src/main/resources/chupa/web/assets/food-tim-hortons-north-parkade.jpg`
- PDF p. 19: Tim Hortons (Sauder Building) → `src/main/resources/chupa/web/assets/food-tim-hortons-sauder.jpg`
- PDF p. 20: Triple O’s → `src/main/resources/chupa/web/assets/food-triple-o-s-ubc.jpg`
- PDF p. 20: A&W → `src/main/resources/chupa/web/assets/food-a-w-university-village.jpg`
- PDF p. 21: Beyond Plus → `src/main/resources/chupa/web/assets/food-beyond-plus.jpg`
- PDF p. 21: Big Way Hot Pot → `src/main/resources/chupa/web/assets/food-big-way-hot-pot-ubc.jpg`
- PDF p. 22: Burgers n Fries Forever → `src/main/resources/chupa/web/assets/food-burgers-n-fries-forever.jpg`
- PDF p. 23: Chirpyhut Fried Chicken → `src/main/resources/chupa/web/assets/food-chirpyhut-fried-chicken-ubc.jpg`
- PDF p. 24: Crab Hot Lau → `src/main/resources/chupa/web/assets/food-crab-hot-lau.jpg`
- PDF p. 25: Donair Town → `src/main/resources/chupa/web/assets/food-donair-town.jpg`
- PDF p. 26: McDonald’s → `src/main/resources/chupa/web/assets/food-mcdonald-s-university-village.jpg`
- PDF p. 26: My Home Cuisine → `src/main/resources/chupa/web/assets/food-my-home-cuisine.jpg`
- PDF p. 27: Only U Café → `src/main/resources/chupa/web/assets/food-only-u-caf.jpg`
- PDF p. 28: Pearl Fever Tea House → `src/main/resources/chupa/web/assets/food-pearl-fever-tea-house.jpg`
- PDF p. 28: Pita Pit → `src/main/resources/chupa/web/assets/food-pita-pit-university-village.jpg`
- PDF p. 29: Pizza Garden → `src/main/resources/chupa/web/assets/food-pizza-garden-ubc.jpg`
- PDF p. 29: Sahel Persian Restaurant → `src/main/resources/chupa/web/assets/food-sahel-persian-restaurant.jpg`
- PDF p. 30: Subway → `src/main/resources/chupa/web/assets/food-subway-university-village.jpg`
- PDF p. 31: Freshslice (Nest) → `src/main/resources/chupa/web/assets/food-freshslice-nest.jpg`
- PDF p. 32: Freshslice (University Village) → `src/main/resources/chupa/web/assets/food-freshslice-village.jpg`
- PDF p. 33: Ramen Danbo (UBC) → `src/main/resources/chupa/web/assets/food-ramen-danbo-ubc.jpg`
