#!/usr/bin/env python3
"""Non-destructive import of photos supplied with CHUPA Pictures.pdf.

Usage from the CHUPA project root:
    python tools/install_collected_photos.py --dry-run
    python tools/install_collected_photos.py
Or from a separate Photo_AddOn folder:
    python Photo_AddOn/install_photos.py --project . --photos Photo_AddOn/collected_photos
"""
from __future__ import annotations

import argparse
import hashlib
import json
from pathlib import Path
import re
import shutil
import sys
import uuid

IMAGE_PATTERN = re.compile(r"^(?P<id>[a-z0-9-]+)__(?P<order>\d{2})\.jpg$", re.I)

def main() -> int:
    parser = argparse.ArgumentParser(description="Attach already-extracted CHUPA PDF photos to your local Java server.")
    parser.add_argument("--project", type=Path, default=Path.cwd(), help="CHUPA root containing data/study_spaces.json")
    parser.add_argument("--photos", type=Path, default=None, help="Folder containing <spot-id>__01.jpg files")
    parser.add_argument("--dry-run", action="store_true", help="Preview without changing any files")
    args = parser.parse_args()

    project = args.project.resolve()
    photo_dir = (args.photos or (project / "collected_photos")).resolve()
    dataset_path = project / "data/study_spaces.json"
    if not dataset_path.is_file():
        print(f"ERROR: No dataset: {dataset_path}", file=sys.stderr)
        return 2
    if not photo_dir.is_dir():
        print(f"ERROR: No photo folder: {photo_dir}", file=sys.stderr)
        return 2

    catalog = json.loads(dataset_path.read_text(encoding="utf-8"))
    known = {s["id"]: s for s in catalog}
    def matched_id(name: str):
        if name in known:
            return name
        if name == "gateway-building":
            options = [
                s["id"] for s in catalog
                if "gateway" in (s.get("id", "") + " " + s.get("name", "") + " " + s.get("building", "")).lower()
            ]
            if len(options) == 1:
                return options[0]
            if len(options) > 1:
                print("WARNING: Multiple Gateway records; photos left staged:", ", ".join(options))
        return None

    index_path = project / "data/photo_index.json"
    existing_index = json.loads(index_path.read_text(encoding="utf-8")) if index_path.exists() else {}
    if not isinstance(existing_index, dict):
        print(f"ERROR: Existing {index_path} is not a JSON object; refusing to overwrite.", file=sys.stderr)
        return 2

    index = {k: list(v) for k, v in existing_index.items()}
    dest_dir = project / "data/user_photos"
    added, skipped, unmatched = [], [], []
    for src in sorted(photo_dir.glob("*.jpg")):
        m = IMAGE_PATTERN.match(src.name)
        if not m:
            skipped.append(src.name + " (unexpected filename)")
            continue
        data = src.read_bytes()
        if len(data) < 40 or len(data) > 1_250_000 or data[:2] != b"\xff\xd8" or data[-2:] != b"\xff\xd9":
            skipped.append(src.name + " (invalid/oversized JPEG)")
            continue
        target = matched_id(m.group("id"))
        if target is None:
            unmatched.append(src.name)
            continue
        image_hash = hashlib.sha256(data).hexdigest()
        name = str(uuid.uuid5(uuid.NAMESPACE_URL, "CHUPA-Pictures.pdf:"+target+":"+image_hash)) + ".jpg"
        arr = index.setdefault(target, [])
        dest = dest_dir / name
        if name in arr:
            skipped.append(src.name + " (already indexed)")
            continue
        if not args.dry_run:
            dest_dir.mkdir(exist_ok=True, parents=True)
            if not dest.exists():
                shutil.copyfile(src, dest)
        arr.append(name)
        added.append((target, src.name))

    if not args.dry_run and added:
        if index_path.exists():
            backup = index_path.with_name("photo_index.before_pdf_import.json")
            if not backup.exists():
                shutil.copy2(index_path, backup)
        temporary = index_path.with_suffix(".json.tmp")
        temporary.write_text(json.dumps(index, indent=2, ensure_ascii=False)+"\n", encoding="utf-8")
        temporary.replace(index_path)

    verb = "WOULD ADD" if args.dry_run else "ADDED"
    print(f"{verb}: {len(added)} photos for {len({x[0] for x in added})} places")
    print(f"SKIPPED: {len(skipped)} already present, invalid, or incorrectly named")
    print(f"NOT IN LOCAL CATALOG: {len(unmatched)} files")
    if unmatched:
        print("  " + "\n  ".join(unmatched[:20]))
        print("  Add the missing record to data/study_spaces.json and re-run the importer.")
    if args.dry_run:
        print("Preview complete. Re-run without --dry-run to install.")
    else:
        print("Restart ServerMain and ChupaDesktopApp to refresh photos.")
    return 0

if __name__ == "__main__":
    raise SystemExit(main())
