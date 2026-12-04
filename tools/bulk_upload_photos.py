#!/usr/bin/env python3
"""Batch upload user-owned/licensed photos to the LOCAL CHUPA Java backend.

Usage:
  python tools/bulk_upload_photos.py --dry-run
  python tools/bulk_upload_photos.py
  python tools/bulk_upload_photos.py --append

Put files at photos_inbox/<spot-id>.jpg, photos_inbox/<spot-id>__02.png,
or photos_inbox/<spot-id>/01.jpg.  Install Pillow for PNG/HEIC conversions:
  python -m pip install Pillow
"""
import argparse
import base64
from io import BytesIO
import json
from pathlib import Path
import urllib.error
import urllib.request

MAX_BYTES = 1_300_000
MAX_EDGE = 1400


def get_json(url):
    with urllib.request.urlopen(url, timeout=12) as response:
        return json.load(response)


def photo_files(folder, known_ids):
    allowed = {'.jpeg', '.jpg', '.png', '.webp', '.bmp', '.tiff'}
    for path in sorted(folder.rglob('*')):
        if not path.is_file() or path.suffix.lower() not in allowed:
            continue
        name = path.parent.name if path.parent != folder else path.stem.split('__', 1)[0]
        if name in known_ids:
            yield name, path
        else:
            print(f'SKIP unknown ID: {path} (expected a name from PHOTO_MANIFEST.csv)')


def as_jpeg(path):
    try:
        from PIL import Image, ImageOps
    except ImportError:
        if path.suffix.lower() in {'.jpg', '.jpeg'}:
            data = path.read_bytes()
            if len(data) <= MAX_BYTES and data[:2] == b'\xff\xd8' and data[-2:] == b'\xff\xd9':
                return data
        raise RuntimeError('Install Pillow to resize, rotate, or convert this photo: python -m pip install Pillow')

    with Image.open(path) as loaded:
        image = ImageOps.exif_transpose(loaded).convert('RGB')
        image.thumbnail((MAX_EDGE, MAX_EDGE), Image.Resampling.LANCZOS)
        for quality in (82, 74, 64, 54, 44):
            output = BytesIO()
            image.save(output, format='JPEG', quality=quality, optimize=True)
            if output.tell() <= MAX_BYTES:
                return output.getvalue()
        raise RuntimeError(f'File cannot be reduced below {MAX_BYTES} bytes')


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--folder', default='photos_inbox', help='Folder of images named by study-space ID')
    parser.add_argument('--server', default='http://localhost:8080', help='Local CHUPA backend URL')
    parser.add_argument('--dry-run', action='store_true', help='Show planned uploads without changing data')
    parser.add_argument('--append', action='store_true', help='Also add photos to places already having server photos')
    args = parser.parse_args()
    folder = Path(args.folder)
    if not folder.is_dir():
        raise SystemExit(f'Folder not found: {folder}. Create it or see PHOTO_GUIDE.md.')
    root = args.server.rstrip('/')
    try:
        catalog = get_json(root + '/api/catalog')
        existing = get_json(root + '/api/web/photos')
    except (urllib.error.URLError, ValueError) as exc:
        raise SystemExit('Cannot reach running CHUPA ServerMain at ' + root + ': ' + str(exc))
    known = {x['id'] for x in catalog}
    found = list(photo_files(folder, known))
    print(f'Found {len(found)} image file(s); backend knows {len(known)} locations.')
    completed, skipped, failed = 0, 0, 0
    for spot_id, path in found:
        if not args.append and existing.get(spot_id):
            print(f'SKIP {spot_id}: photo already exists on the server; use --append to add more.')
            skipped += 1
            continue
        print(f'{"PLAN" if args.dry_run else "UPLOAD"} {spot_id} <- {path}')
        if args.dry_run:
            continue
        try:
            data = as_jpeg(path)
            payload = json.dumps({'spotId': spot_id, 'dataUrl': 'data:image/jpeg;base64,' + base64.b64encode(data).decode('ascii')}).encode('utf-8')
            req = urllib.request.Request(root + '/api/web/photos', data=payload, headers={'Content-Type': 'application/json'}, method='POST')
            with urllib.request.urlopen(req, timeout=25) as response:
                result = json.load(response)
                if not result.get('url'):
                    raise ValueError('Server returned no image URL')
            completed += 1
        except (OSError, ValueError, RuntimeError, urllib.error.URLError) as exc:
            failed += 1
            print(f'FAILED {path}: {exc}')
    print(f'Finished. Uploaded: {completed}. Skipped: {skipped}. Failed: {failed}.')
    if failed:
        raise SystemExit(1)


if __name__ == '__main__':
    main()
