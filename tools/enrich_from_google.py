#!/usr/bin/env python3
"""
One-time (offline) enrichment of study spots from Google Maps Platform, Places API (New).

  set GOOGLE_MAPS_API_KEY=your_key            (Windows cmd)   |   $env:GOOGLE_MAPS_API_KEY="your_key"  (PowerShell)
  python tools/enrich_from_google.py          -> writes data/google_enrichment.json
  python tools/build_dataset.py               -> merges it into data/study_spaces.json

What it fetches per spot: exact latitude/longitude, Google rating + rating count, place id.
Results are CACHED in data/google_enrichment.json, so the demo never needs the network or the key.

IMPORTANT: the Places API does NOT return the "Popular times" busyness graph. Busyness in CHUPA is
predicted by the BusynessModel (time of day x day of week x exam season), not read from Google.

Requires: billing enabled on the Google Cloud project and "Places API (New)" turned on.
NOTE: written without network access, so it has not been run yet. If it errors, paste the output.
"""
import json, os, pathlib, sys, time, urllib.request, urllib.error

ROOT = pathlib.Path(__file__).resolve().parent.parent
URL = "https://places.googleapis.com/v1/places:searchText"
FIELDS = "places.id,places.displayName,places.location,places.rating,places.userRatingCount,places.formattedAddress"
UBC_CENTER = {"latitude": 49.2606, "longitude": -123.2460}   # bias results to UBC Point Grey campus

def search(key, query):
    body = json.dumps({"textQuery": query, "maxResultCount": 1,
                       "locationBias": {"circle": {"center": UBC_CENTER, "radius": 2500.0}}}).encode()
    req = urllib.request.Request(URL, data=body, method="POST", headers={
        "Content-Type": "application/json", "X-Goog-Api-Key": key, "X-Goog-FieldMask": FIELDS})
    with urllib.request.urlopen(req, timeout=20) as resp:
        return json.load(resp).get("places", [])

def main():
    key = os.environ.get("GOOGLE_MAPS_API_KEY")
    if not key:
        sys.exit("Set GOOGLE_MAPS_API_KEY first (see the top of this file).")
    spots = json.load(open(ROOT / "data" / "study_spaces.json", encoding="utf-8"))
    cache_path = ROOT / "data" / "google_enrichment.json"
    cache = json.load(open(cache_path, encoding="utf-8")) if cache_path.exists() else {}
    for s in spots:
        if s["id"] in cache or s.get("category") == "RESIDENCE":    # residences are not publicly listed spots
            continue
        query = f'{s["name"]} UBC Vancouver' if s["category"] != "CAFE" else f'{s["name"]} {s.get("address","")} Vancouver'
        try:
            hits = search(key, query)
        except urllib.error.HTTPError as e:
            print(f'{s["id"]}: HTTP {e.code} {e.read()[:200]!r}'); continue
        if not hits:
            print(f'{s["id"]}: no match for "{query}"'); continue
        p = hits[0]; loc = p.get("location", {})
        cache[s["id"]] = {"placeId": p.get("id"), "matchedName": p.get("displayName", {}).get("text"),
                          "address": p.get("formattedAddress"), "lat": loc.get("latitude"), "lng": loc.get("longitude"),
                          "rating": p.get("rating"), "ratingCount": p.get("userRatingCount")}
        print(f'{s["id"]}: matched "{cache[s["id"]]["matchedName"]}"')
        json.dump(cache, open(cache_path, "w", encoding="utf-8"), indent=2, ensure_ascii=False)
        time.sleep(0.15)
    print(f"Done. {len(cache)} spots cached in {cache_path}. Now run: python tools/build_dataset.py")
    print("Review 'matchedName' in the cache: a wrong match means the spot's name needs a better query.")

if __name__ == "__main__":
    main()
