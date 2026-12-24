"""Publish new colour palettes for one design so installed apps get them without an app update.

Each design's catalogue lives in the Firestore document ``colour_catalogues/<DESIGN>`` (one string
field, ``json``). The Remote Config parameter ``colour_catalogue_versions`` maps each published
design to its version, for example ``{"ICONOSTASIS": 2}``. An app downloads a design's catalogue
only when that design is in use or its Colours page is opened, and only if the announced version
is newer than the copy it has, so a change to one design costs each device about 600 bytes.

Usage (from the repository root):

    pip install google-auth requests
    $env:GOOGLE_APPLICATION_CREDENTIALS = "C:\\path\\to\\service-account.json"
    python tools\\publish_colour_catalogues.py --design ICONOSTASIS --file iconostasis.json --dry-run
    python tools\\publish_colour_catalogues.py --design ICONOSTASIS --file iconostasis.json

The file holds one catalogue: ``{"version": 2, "palettes": [{"id": "original", ...}, ...]}`` in the
format of ``app/src/main/assets/colour_catalogues.json``. It is checked with the same rules the
app applies, so a catalogue the app would reject is never uploaded. After both uploads succeed it
is written into the bundled asset, so the next release ships it and new installs never download
it. Commit the asset.
"""
from __future__ import annotations

import argparse
import gzip
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
ASSET = ROOT / "app" / "src" / "main" / "assets" / "colour_catalogues.json"
COLLECTION = "colour_catalogues"
VERSIONS_KEY = "colour_catalogue_versions"
SCOPES = ["https://www.googleapis.com/auth/cloud-platform"]
MAX_COMPRESSED_BYTES = 64 * 1024  # The app refuses larger downloads.
# Kept equal to the rules in ColourCatalogue.kt.
ORIGINAL = "original"
MAX_PALETTES = 8
MAX_NAME_LENGTH = 40
MIN_CONTRAST = 4.5
DESIGN = re.compile(r"[A-Z0-9_]{1,40}")
PALETTE_ID = re.compile(r"[a-z0-9_-]{1,24}")
HEX_COLOR = re.compile(r"#[0-9A-Fa-f]{6}")


def read_project_id() -> str | None:
    config = ROOT / "firebase-events.properties"
    if not config.is_file():
        return None
    for line in config.read_text(encoding="utf-8").splitlines():
        key, _, value = line.partition("=")
        if key.strip() == "project_id" and value.strip():
            return value.strip()
    return None


def luminance(hex_color: str) -> float:
    def channel(value: int) -> float:
        c = value / 255
        return c / 12.92 if c <= 0.03928 else ((c + 0.055) / 1.055) ** 2.4
    r, g, b = (int(hex_color[i:i + 2], 16) for i in (1, 3, 5))
    return 0.2126 * channel(r) + 0.7152 * channel(g) + 0.0722 * channel(b)


def contrast(first: str, second: str) -> float:
    high, low = sorted((luminance(first), luminance(second)), reverse=True)
    return (high + 0.05) / (low + 0.05)


def check_scheme(where: str, scheme: dict, dark: bool) -> None:
    for name in ("surface", "card", "accent", "text"):
        value = scheme.get(name)
        if not isinstance(value, str) or not HEX_COLOR.fullmatch(value):
            sys.exit(f"{where}: {name} must be a #RRGGBB colour")
    # The app treats a surface as dark below this luminance (isDarkColor).
    if (luminance(scheme["surface"]) < 0.4) != dark:
        sys.exit(f"{where}: the {'dark' if dark else 'light'} look needs a matching surface")
    for foreground, background in (("accent", "card"), ("text", "surface"), ("text", "card")):
        ratio = contrast(scheme[foreground], scheme[background])
        if ratio < MIN_CONTRAST:
            sys.exit(f"{where}: {foreground} on {background} is {ratio:.2f}:1; at least {MIN_CONTRAST}:1 is needed")


def check_catalogue(design: str, catalogue: dict, bundled_version: int) -> None:
    version = catalogue.get("version")
    if not isinstance(version, int) or version <= bundled_version:
        sys.exit(f"version must be a whole number greater than the shipped version {bundled_version}")
    palettes = catalogue.get("palettes")
    if not isinstance(palettes, list) or not 1 <= len(palettes) <= MAX_PALETTES:
        sys.exit(f"palettes must hold 1 to {MAX_PALETTES} entries")
    ids = [palette.get("id") for palette in palettes]
    if ids[0] != ORIGINAL:
        sys.exit(f'The first palette must be "{ORIGINAL}", the design\'s own colours')
    if len(set(ids)) != len(ids):
        sys.exit("Palette ids must be unique")
    for palette in palettes:
        where = f"{design}/{palette.get('id')}"
        if not isinstance(palette.get("id"), str) or not PALETTE_ID.fullmatch(palette["id"]):
            sys.exit(f"{where}: ids use a-z, 0-9, _ and -, up to 24 characters")
        for language in ("ar", "en"):
            name = palette.get(language)
            if not isinstance(name, str) or not 1 <= len(name.strip()) <= MAX_NAME_LENGTH:
                sys.exit(f"{where}: the {language} name must be 1 to {MAX_NAME_LENGTH} characters")
        if palette["id"] != ORIGINAL:
            check_scheme(f"{where} light", palette.get("light") or {}, dark=False)
            check_scheme(f"{where} dark", palette.get("dark") or {}, dark=True)


def publish(project: str, design: str, version: int, text: str) -> None:
    import google.auth
    from google.auth.transport.requests import AuthorizedSession

    session = AuthorizedSession(google.auth.default(scopes=SCOPES)[0])
    response = session.patch(
        f"https://firestore.googleapis.com/v1/projects/{project}/databases/(default)/documents/"
        f"{COLLECTION}/{design}",
        json={"fields": {"json": {"stringValue": text}}},
        timeout=60,
    )
    response.raise_for_status()
    print(f"Uploaded {COLLECTION}/{design}")

    # Remote Config is updated last, so apps never see a version before its document exists.
    url = f"https://firebaseremoteconfig.googleapis.com/v1/projects/{project}/remoteConfig"
    current = session.get(url, headers={"Accept-Encoding": "gzip"}, timeout=60)
    current.raise_for_status()
    template = current.json()
    parameters = template.setdefault("parameters", {})
    try:
        versions = json.loads(parameters.get(VERSIONS_KEY, {}).get("defaultValue", {}).get("value", "{}"))
    except ValueError:
        versions = {}
    versions[design] = version
    parameters[VERSIONS_KEY] = {
        "defaultValue": {"value": json.dumps(versions, sort_keys=True, separators=(",", ":"))},
        "valueType": "JSON",
        "description": f"Latest {COLLECTION}/<DESIGN> version per design; apps download a design's palettes when newer.",
    }
    template.pop("version", None)
    updated = session.put(
        url,
        json=template,
        headers={"If-Match": current.headers["ETag"], "Content-Type": "application/json; UTF-8"},
        timeout=60,
    )
    updated.raise_for_status()
    print(f"Remote Config {VERSIONS_KEY}[{design}] = {version}")


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--design", required=True, help="design key, for example ICONOSTASIS")
    parser.add_argument("--file", type=Path, required=True, help="the design's new catalogue (JSON)")
    parser.add_argument("--project", default=read_project_id(), help="Firebase project ID")
    parser.add_argument("--dry-run", action="store_true", help="validate and report without uploading")
    args = parser.parse_args()
    if not args.project and not args.dry_run:
        sys.exit("Pass --project or set project_id in firebase-events.properties")
    if not DESIGN.fullmatch(args.design):
        sys.exit("--design uses A-Z, 0-9 and _ (the AppLayoutStyle name)")

    bundle = json.loads(ASSET.read_text(encoding="utf-8"))
    if args.design not in bundle:
        sys.exit(f"Unknown design {args.design}; the app ships {len(bundle)} designs")
    catalogue = json.loads(args.file.read_text(encoding="utf-8"))
    check_catalogue(args.design, catalogue, bundle[args.design]["version"])
    text = json.dumps(catalogue, ensure_ascii=False, separators=(",", ":"))
    compressed = len(gzip.compress(text.encode("utf-8"), 9, mtime=0))
    if compressed > MAX_COMPRESSED_BYTES:
        sys.exit(f"The catalogue is {compressed} bytes compressed; the app accepts up to {MAX_COMPRESSED_BYTES}")
    print(f"{args.design} version {catalogue['version']}: {len(catalogue['palettes'])} palettes, "
          f"{len(text.encode('utf-8'))} bytes ({compressed} compressed per download)")
    if args.dry_run:
        print("Dry run: nothing uploaded and the asset was not changed")
        return
    publish(args.project, args.design, catalogue["version"], text)
    bundle[args.design] = catalogue
    ASSET.write_text(json.dumps(bundle, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
    print(f"Updated {ASSET.relative_to(ROOT)}; commit it so new installs ship this version")


if __name__ == "__main__":
    main()
