#!/usr/bin/env python3
"""Build and verify the bundled periodic-table element image assets."""

from __future__ import annotations

import argparse
import concurrent.futures
from html.parser import HTMLParser
import json
import os
import re
import subprocess
import sys
import tempfile
import time
import urllib.error
import urllib.parse
import urllib.request
from pathlib import Path
from typing import Any


REPO_ROOT = Path(__file__).resolve().parents[1]
DEFAULT_ASSETS_DIR = REPO_ROOT / "app" / "src" / "main" / "assets"
FFMPEG = Path(
    r"C:\Program Files\ffmpeg-4.3.1-2020-10-01-full_build\bin\ffmpeg.exe"
)
FFPROBE = FFMPEG.with_name("ffprobe.exe")

DATASET_REVISION = "a4859536499c2cb7ddf2666d8273e4ec98084d0a"
DATASET_URL = (
    "https://raw.githubusercontent.com/Bowserinator/Periodic-Table-JSON/"
    f"{DATASET_REVISION}/PeriodicTableJSON.json"
)
DATASET_REPOSITORY = "https://github.com/Bowserinator/Periodic-Table-JSON"
DATASET_LICENSE = "CC BY-SA 3.0"
DATASET_LICENSE_URL = "https://creativecommons.org/licenses/by-sa/3.0/"
IMAGES_OF_ELEMENTS_LICENSE = "CC BY 3.0 Unported"
IMAGES_OF_ELEMENTS_LICENSE_URL = "https://creativecommons.org/licenses/by/3.0/"

HERO_WIDTH = 960
HERO_HEIGHT = 600
MAX_IMAGE_BYTES = 80 * 1024
MAX_TOTAL_BYTES = 10 * 1024 * 1024
LAST_PHOTO_ATOMIC_NUMBER = 104
QUALITY_STEPS = (78, 72, 66, 60, 54, 48, 42, 36, 30, 24, 18)
USER_AGENT = (
    "PeriodicTableMaintain-element-image-builder/1.0 "
    "(educational app; reproducible asset generation)"
)


def run(command: list[str], *, capture: bool = False) -> subprocess.CompletedProcess[str]:
    return subprocess.run(
        command,
        check=True,
        text=True,
        encoding="utf-8",
        errors="replace",
        stdout=subprocess.PIPE if capture else None,
        stderr=subprocess.PIPE if capture else None,
    )


def fetch_bytes(
    url: str, *, attempts: int = 4, timeout: int = 90, allow_html: bool = False
) -> bytes:
    last_error: Exception | None = None
    for attempt in range(1, attempts + 1):
        request = urllib.request.Request(
            url,
            headers={
                "User-Agent": USER_AGENT,
                "Accept": "image/avif,image/webp,image/png,image/jpeg,application/json,*/*;q=0.8",
            },
        )
        try:
            with urllib.request.urlopen(request, timeout=timeout) as response:
                payload = response.read()
                content_type = response.headers.get("Content-Type", "")
                if not payload:
                    raise ValueError("empty response")
                if (
                    "text/html" in content_type.lower()
                    and not allow_html
                    and not url.endswith(".json")
                ):
                    raise ValueError(f"unexpected HTML response ({content_type})")
                return payload
        except (urllib.error.URLError, urllib.error.HTTPError, TimeoutError, OSError, ValueError) as exc:
            last_error = exc
            if attempt < attempts:
                time.sleep(min(2 ** (attempt - 1), 8))
    raise RuntimeError(f"download failed after {attempts} attempts: {url}: {last_error}")


def infer_license(attribution: str) -> tuple[str, str | None]:
    public_domain = "public domain" in attribution.lower()
    if public_domain:
        return "Public domain", "https://creativecommons.org/publicdomain/mark/1.0/"

    match = re.search(r"CC BY-SA\s*(\d+(?:\.\d+)?)", attribution, re.IGNORECASE)
    if match:
        version = match.group(1)
        return f"CC BY-SA {version}", f"https://creativecommons.org/licenses/by-sa/{version}/"

    match = re.search(r"CC BY\s*(\d+(?:\.\d+)?)", attribution, re.IGNORECASE)
    if match:
        version = match.group(1)
        return f"CC BY {version}", f"https://creativecommons.org/licenses/by/{version}/"

    match = re.search(
        r"Creative Commons Attribution\s+(\d+(?:\.\d+)?)\s+Unported",
        attribution,
        re.IGNORECASE,
    )
    if match:
        version = match.group(1)
        return (
            f"CC BY {version} Unported",
            f"https://creativecommons.org/licenses/by/{version}/",
        )

    return "License not stated in upstream attribution", None


def license_for_image(entry: dict[str, Any]) -> tuple[str, str | None]:
    image = entry["image"]
    source_url = str(image["url"])
    attribution = str(image.get("attribution") or "")
    host = (urllib.parse.urlparse(source_url).hostname or "").lower()
    if host == "images-of-elements.com":
        return IMAGES_OF_ELEMENTS_LICENSE, IMAGES_OF_ELEMENTS_LICENSE_URL

    return infer_license(attribution)


def source_download_url(source_url: str) -> str:
    parsed = urllib.parse.urlparse(source_url)
    if parsed.hostname != "upload.wikimedia.org":
        return source_url
    output = "png" if Path(parsed.path).suffix.lower() == ".png" else "jpg"
    query = urllib.parse.urlencode(
        {
            "url": source_url,
            "w": "1600",
            "q": "92",
            "output": output,
        }
    )
    return f"https://wsrv.nl/?{query}"


class ElementPageImageParser(HTMLParser):
    def __init__(self) -> None:
        super().__init__()
        self.image_url: str | None = None
        self.alt_text = ""

    def handle_starttag(
        self, tag: str, attributes: list[tuple[str, str | None]]
    ) -> None:
        if tag.lower() != "img" or self.image_url:
            return
        values = {key.lower(): value or "" for key, value in attributes}
        source = values.get("src", "")
        if values.get("width") == "400" and source.startswith("s/"):
            self.image_url = source
            self.alt_text = values.get("alt", "")


def ioe_page_candidates(entry: dict[str, Any]) -> list[str]:
    attribution = str(entry["image"].get("attribution") or "")
    match = re.search(
        r"https?://images-of-elements\.com/([a-z0-9_-]+)\.(?:php|jpg)",
        attribution,
        re.IGNORECASE,
    )
    slugs = []
    if match:
        slugs.append(match.group(1).lower())
    name_slug = re.sub(r"[^a-z0-9]+", "", str(entry["name"]).lower())
    aliases = {
        "aluminium": "aluminum",
        "cesium": "caesium",
        "sulfur": "sulphur",
    }
    slugs.append(aliases.get(name_slug, name_slug))
    urls = []
    for slug in slugs:
        url = f"https://images-of-elements.com/{slug}.php"
        if url not in urls:
            urls.append(url)
    return urls


def download_ioe_fallback(
    entry: dict[str, Any],
) -> tuple[bytes | None, str | None, str | None, str | None]:
    last_error: Exception | None = None
    for page_url in ioe_page_candidates(entry):
        try:
            page = fetch_bytes(
                page_url, attempts=1, timeout=35, allow_html=True
            ).decode("utf-8", "replace")
            parser = ElementPageImageParser()
            parser.feed(page)
            if not parser.image_url:
                continue
            image_url = urllib.parse.urljoin(page_url, parser.image_url)
            payload = fetch_bytes(image_url, attempts=2, timeout=45)
            return payload, image_url, page_url, parser.alt_text
        except Exception as exc:
            last_error = exc
    if last_error:
        return None, None, None, str(last_error)
    return None, None, None, "no element image found"


def download_one(
    entry: dict[str, Any], source_dir: Path
) -> tuple[
    int,
    Path | None,
    str | None,
    str | None,
    str | None,
    str | None,
]:
    atomic_number = int(entry["number"])
    source_url = str(entry["image"]["url"])
    try:
        license_name, _ = license_for_image(entry)
        if license_name == "License not stated in upstream attribution":
            raise RuntimeError("upstream image record has no explicit license")
        payload = fetch_bytes(
            source_download_url(source_url),
            attempts=3,
            timeout=60,
        )
        destination = source_dir / f"{atomic_number:03d}.source"
        destination.write_bytes(payload)
        return atomic_number, destination, None, source_url, None, None
    except Exception as primary_error:
        (
            payload,
            fallback_url,
            fallback_page,
            fallback_title_or_error,
        ) = download_ioe_fallback(entry)
        if payload and fallback_url and fallback_page:
            destination = source_dir / f"{atomic_number:03d}.source"
            destination.write_bytes(payload)
            return (
                atomic_number,
                destination,
                None,
                fallback_url,
                fallback_page,
                fallback_title_or_error or "",
            )
        fallback_error = fallback_title_or_error or "no fallback image"
        return (
            atomic_number,
            None,
            f"{primary_error}; fallback: {fallback_error}",
            None,
            None,
            None,
        )


def convert_to_webp(source: Path, destination: Path) -> int:
    filter_graph = (
        f"scale={HERO_WIDTH}:{HERO_HEIGHT}:"
        "force_original_aspect_ratio=increase:flags=lanczos,"
        f"crop={HERO_WIDTH}:{HERO_HEIGHT},setsar=1,format=yuv420p"
    )
    temporary = destination.with_suffix(".tmp.webp")
    for quality in QUALITY_STEPS:
        temporary.unlink(missing_ok=True)
        try:
            run(
                [
                    str(FFMPEG),
                    "-hide_banner",
                    "-loglevel",
                    "error",
                    "-y",
                    "-i",
                    str(source),
                    "-map_metadata",
                    "-1",
                    "-vf",
                    filter_graph,
                    "-frames:v",
                    "1",
                    "-c:v",
                    "libwebp",
                    "-lossless",
                    "0",
                    "-compression_level",
                    "6",
                    "-quality",
                    str(quality),
                    "-preset",
                    "picture",
                    str(temporary),
                ],
                capture=True,
            )
        except subprocess.CalledProcessError:
            temporary.unlink(missing_ok=True)
            continue

        size = temporary.stat().st_size
        if size <= MAX_IMAGE_BYTES:
            os.replace(temporary, destination)
            return size
        temporary.unlink(missing_ok=True)

    raise RuntimeError(
        f"could not encode {source.name} below {MAX_IMAGE_BYTES} bytes"
    )


def probe_dimensions(path: Path) -> tuple[int, int, str]:
    completed = run(
        [
            str(FFPROBE),
            "-v",
            "error",
            "-select_streams",
            "v:0",
            "-show_entries",
            "stream=width,height,codec_name",
            "-of",
            "json",
            str(path),
        ],
        capture=True,
    )
    streams = json.loads(completed.stdout or "{}").get("streams") or []
    if not streams:
        raise RuntimeError(f"no video stream found in {path}")
    stream = streams[0]
    return int(stream["width"]), int(stream["height"]), str(stream.get("codec_name", ""))


def decode_check(path: Path) -> None:
    run(
        [
            str(FFMPEG),
            "-v",
            "error",
            "-i",
            str(path),
            "-f",
            "null",
            "-",
        ],
        capture=True,
    )


def verify_assets(assets_dir: Path) -> dict[str, Any]:
    metadata_path = assets_dir / "element_images.json"
    if not metadata_path.is_file():
        raise RuntimeError(f"metadata file is missing: {metadata_path}")

    payload = json.loads(metadata_path.read_text(encoding="utf-8"))
    records = payload.get("elements")
    if not isinstance(records, list):
        raise RuntimeError("element_images.json must contain an elements array")

    numbers = [int(record.get("atomicNumber", 0)) for record in records]
    if len(records) != 118 or numbers != list(range(1, 119)):
        raise RuntimeError("metadata must contain exactly one ordered record for 1..118")

    required = (
        "atomicNumber",
        "assetPath",
        "title",
        "attribution",
        "sourceUrl",
        "license",
    )
    sizes: list[int] = []
    max_size_record: tuple[int, int] | None = None

    for record in records:
        atomic_number = int(record.get("atomicNumber", 0))
        missing = [key for key in required if record.get(key) in (None, "")]
        if atomic_number >= 105 and "assetPath" in missing:
            missing.remove("assetPath")
        if missing:
            raise RuntimeError(
                f"element {record.get('atomicNumber')} missing: {', '.join(missing)}"
            )
        if atomic_number >= 105:
            if record.get("assetPath"):
                raise RuntimeError(
                    f"element {atomic_number} must not claim a sample photo"
                )
            if record.get("title") != "No public sample photograph":
                raise RuntimeError(
                    f"element {atomic_number} must use the explicit no-photo title"
                )
            continue

        asset_path = assets_dir / str(record["assetPath"])
        if not asset_path.is_file():
            raise RuntimeError(f"missing asset: {asset_path}")
        if asset_path.suffix.lower() != ".webp":
            raise RuntimeError(f"asset is not WebP: {asset_path}")
        size = asset_path.stat().st_size
        if size > MAX_IMAGE_BYTES:
            raise RuntimeError(
                f"{asset_path.name} is {size} bytes; limit is {MAX_IMAGE_BYTES}"
            )
        width, height, codec = probe_dimensions(asset_path)
        if (width, height) != (HERO_WIDTH, HERO_HEIGHT):
            raise RuntimeError(
                f"{asset_path.name} is {width}x{height}; expected "
                f"{HERO_WIDTH}x{HERO_HEIGHT}"
            )
        if codec.lower() != "webp":
            raise RuntimeError(f"{asset_path.name} codec is {codec}, not webp")
        decode_check(asset_path)
        sizes.append(size)
        if max_size_record is None or size > max_size_record[1]:
            max_size_record = (int(record["atomicNumber"]), size)

    total_size = sum(sizes)
    if total_size > MAX_TOTAL_BYTES:
        raise RuntimeError(
            f"total image size is {total_size} bytes; limit is {MAX_TOTAL_BYTES}"
        )
    expected_files = {
        (assets_dir / str(record["assetPath"])).resolve()
        for record in records
        if record.get("assetPath")
    }
    actual_files = {
        path.resolve() for path in (assets_dir / "images" / "elements").glob("*.webp")
    }
    if actual_files != expected_files:
        extra = sorted(str(path) for path in actual_files - expected_files)
        missing = sorted(str(path) for path in expected_files - actual_files)
        raise RuntimeError(f"asset inventory mismatch; extra={extra}, missing={missing}")

    result = {
        "records": len(records),
        "files": len(sizes),
        "totalBytes": total_size,
        "maxBytes": max(sizes),
        "maxAtomicNumber": max_size_record[0] if max_size_record else None,
        "placeholderCount": sum(
            1
            for record in records
            if int(record.get("atomicNumber", 0)) >= 105
            and not record.get("assetPath")
        ),
    }
    return result


def print_verification(result: dict[str, Any]) -> None:
    print(
        "Verified: "
        f"{result['records']} records, {result['files']} decodable WebP files, "
        f"{HERO_WIDTH}x{HERO_HEIGHT}, "
        f"total {result['totalBytes']} bytes "
        f"({result['totalBytes'] / (1024 * 1024):.2f} MiB), "
        f"max {result['maxBytes']} bytes at #{result['maxAtomicNumber']}, "
        f"explicit no-photo records {result['placeholderCount']}."
    )


def build(assets_dir: Path, jobs: int) -> dict[str, Any]:
    if not FFMPEG.is_file() or not FFPROBE.is_file():
        raise RuntimeError(f"ffmpeg/ffprobe not found under {FFMPEG.parent}")

    print("Loading pinned upstream dataset...", flush=True)
    raw_dataset = json.loads(
        fetch_bytes(DATASET_URL, attempts=3, timeout=30).decode("utf-8")
    )
    entries = sorted(
        (
            entry
            for entry in raw_dataset.get("elements", [])
            if isinstance(entry.get("number"), (int, float))
            and 1 <= int(entry["number"]) <= 118
        ),
        key=lambda entry: int(entry["number"]),
    )
    if len(entries) != 118:
        raise RuntimeError(f"upstream dataset yielded {len(entries)} records, expected 118")

    image_dir = assets_dir / "images" / "elements"
    image_dir.mkdir(parents=True, exist_ok=True)
    for stale in image_dir.glob("*.webp"):
        stale.unlink()

    records: list[dict[str, Any]] = []
    downloads: dict[int, dict[str, str | Path]] = {}
    failures: dict[int, str] = {}
    photo_entries = [
        entry for entry in entries if int(entry["number"]) <= LAST_PHOTO_ATOMIC_NUMBER
    ]

    with tempfile.TemporaryDirectory(prefix="periodic-element-images-") as temp_name:
        source_dir = Path(temp_name)
        print(
            f"Downloading {len(photo_entries)} source images with "
            f"{max(1, min(jobs, 8))} workers...",
            flush=True,
        )
        with concurrent.futures.ThreadPoolExecutor(
            max_workers=max(1, min(jobs, 8))
        ) as executor:
            futures = [
                executor.submit(download_one, entry, source_dir)
                for entry in photo_entries
            ]
            completed = 0
            for future in concurrent.futures.as_completed(futures):
                (
                    atomic_number,
                    source_path,
                    error,
                    actual_url,
                    fallback_page,
                    fallback_title,
                ) = future.result()
                if source_path:
                    downloads[atomic_number] = {
                        "path": source_path,
                        "actualUrl": actual_url or "",
                        "fallbackPage": fallback_page or "",
                        "fallbackTitle": fallback_title or "",
                    }
                else:
                    failures[atomic_number] = error or "unknown download failure"
                completed += 1
                if completed % 26 == 0 or completed == len(photo_entries):
                    print(
                        f"  downloaded {completed}/{len(photo_entries)} "
                        f"({len(failures)} failed)",
                        flush=True,
                    )
        print(
            f"Source download phase complete: {len(downloads)} succeeded, "
            f"{len(failures)} failed.",
            flush=True,
        )

        print(f"Encoding and validating {len(photo_entries)} WebP assets...", flush=True)

        for entry in entries:
            atomic_number = int(entry["number"])
            image = entry["image"]
            title = str(image.get("title") or "").strip()
            attribution = str(image.get("attribution") or "").strip()
            source_url = str(image["url"])
            license_name, _ = license_for_image(entry)
            asset_path = ""

            if atomic_number > LAST_PHOTO_ATOMIC_NUMBER:
                title = "No public sample photograph"
            else:
                downloaded = downloads.get(atomic_number)
                source_path = downloaded["path"] if downloaded else None
                if source_path:
                    downloaded_source_url = str(downloaded["actualUrl"])
                    fallback_page = str(downloaded["fallbackPage"])
                    fallback_title = str(downloaded["fallbackTitle"])
                    if downloaded_source_url != source_url:
                        source_url = downloaded_source_url
                        title = fallback_title or f"{entry.get('name', 'Element')} sample"
                        license_name = IMAGES_OF_ELEMENTS_LICENSE
                        attribution = (
                            "Images of Elements, CC BY 3.0 Unported "
                            f"<{IMAGES_OF_ELEMENTS_LICENSE_URL}>, "
                            f"source: {fallback_page}; upstream image record: "
                            f"{attribution or 'attribution not provided'}"
                        )
                    destination = image_dir / f"{atomic_number:03d}.webp"
                    try:
                        convert_to_webp(Path(source_path), destination)
                        asset_path = f"images/elements/{atomic_number:03d}.webp"
                    except Exception as exc:
                        failures[atomic_number] = f"encode: {exc}"
                if atomic_number % 26 == 0:
                    print(
                        f"  encoded {atomic_number}/{LAST_PHOTO_ATOMIC_NUMBER} "
                        f"({len(failures)} failed)",
                        flush=True,
                    )

            records.append(
                {
                    "atomicNumber": atomic_number,
                    "assetPath": asset_path,
                    "title": title or f"Element {atomic_number} image",
                    "attribution": attribution or "Attribution not provided upstream",
                    "sourceUrl": source_url,
                    "license": license_name,
                }
            )

    metadata = {
        "metadata": {
            "sources": [
                {
                    "name": "Periodic-Table-JSON",
                    "creator": "Bowserinator and contributors",
                    "url": DATASET_URL,
                    "revision": DATASET_REVISION,
                    "license": DATASET_LICENSE,
                    "licenseUrl": DATASET_LICENSE_URL,
                },
                {
                    "name": "Wikimedia Commons",
                    "url": "https://commons.wikimedia.org/",
                    "license": "Per-image; see each element license field",
                },
                {
                    "name": "Images of Elements",
                    "url": "https://images-of-elements.com/",
                    "license": IMAGES_OF_ELEMENTS_LICENSE,
                    "licenseUrl": IMAGES_OF_ELEMENTS_LICENSE_URL,
                },
                {
                    "name": "wsrv.nl image cache",
                    "url": "https://wsrv.nl/",
                    "note": "Transport fallback for inaccessible canonical Wikimedia image URLs; no independent authorship.",
                },
            ]
        },
        "elements": records,
    }
    metadata_path = assets_dir / "element_images.json"
    metadata_path.write_text(
        json.dumps(metadata, ensure_ascii=False, indent=2) + "\n",
        encoding="utf-8",
    )

    missing_photos = sorted(
        int(record["atomicNumber"])
        for record in records
        if int(record["atomicNumber"]) <= LAST_PHOTO_ATOMIC_NUMBER
        and not record["assetPath"]
    )
    accepted_photos = LAST_PHOTO_ATOMIC_NUMBER - len(missing_photos)
    fallback_count = sum(
        1 for downloaded in downloads.values() if downloaded["fallbackPage"]
    )
    print(
        f"Downloaded and decoded {accepted_photos}/{len(photo_entries)} "
        f"sample photographs; missing sample records "
        f"{len(missing_photos)}; published-source fallbacks {fallback_count}; "
        f"explicit no-photo records 14."
    )
    if failures:
        for atomic_number in sorted(failures):
            print(f"Warning #{atomic_number:03d}: {failures[atomic_number]}")
    result = verify_assets(assets_dir)
    print_verification(result)
    return result


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument(
        "--assets-dir",
        type=Path,
        default=DEFAULT_ASSETS_DIR,
        help="assets directory (default: app/src/main/assets)",
    )
    parser.add_argument(
        "--jobs",
        type=int,
        default=4,
        help="concurrent source downloads (default: 4)",
    )
    parser.add_argument(
        "--verify-only",
        action="store_true",
        help="verify existing files without downloading or rewriting",
    )
    args = parser.parse_args()

    try:
        if args.verify_only:
            print_verification(verify_assets(args.assets_dir.resolve()))
        else:
            build(args.assets_dir.resolve(), args.jobs)
    except (RuntimeError, subprocess.CalledProcessError, json.JSONDecodeError) as exc:
        print(f"ERROR: {exc}", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
