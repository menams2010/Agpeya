"""Publish the prayer database so installed apps download it without an app update.

The app checks the Remote Config parameter ``prayer_content_v<schema>``. When it is newer than
the installed content, the app downloads the Firestore document ``prayer_content/v<schema>``
once, verifies it, and applies it on the next start.

Usage (from the repository root):

    pip install google-auth requests
    $env:GOOGLE_APPLICATION_CREDENTIALS = "C:\\path\\to\\service-account.json"
    python tools\\publish_prayer_content.py --version 2 --dry-run
    python tools\\publish_prayer_content.py --version 2

Only after both uploads succeed is ``content_version`` written into the bundled asset, so the
next app release ships the same content and new installs never download it. Commit the asset.
"""
from __future__ import annotations

import argparse
import base64
import gzip
import hashlib
import shutil
import sqlite3
import sys
import tempfile
from datetime import datetime, timezone
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
DEFAULT_DATABASE = ROOT / "app" / "src" / "main" / "assets" / "agpeya.db"
COLLECTION = "prayer_content"
VERSION_KEY = "content_version"
BUNDLED_VERSION = 1
MAX_COMPRESSED_BYTES = 1_000_000  # Firestore documents are limited to 1 MiB.
SCOPES = ["https://www.googleapis.com/auth/cloud-platform"]


def read_project_id() -> str | None:
    config = ROOT / "firebase-events.properties"
    if not config.is_file():
        return None
    for line in config.read_text(encoding="utf-8").splitlines():
        key, _, value = line.partition("=")
        if key.strip() == "project_id" and value.strip():
            return value.strip()
    return None


def prepare(database: Path, version: int, work: Path) -> tuple[int, bytes]:
    shutil.copyfile(database, work)
    db = sqlite3.connect(work)
    try:
        schema = db.execute("PRAGMA user_version").fetchone()[0]
        row = db.execute("SELECT value FROM translation_metadata WHERE key = ?", (VERSION_KEY,)).fetchone()
        current = int(row[0]) if row else BUNDLED_VERSION
        if version <= current:
            sys.exit(f"--version must be greater than the current content version {current}")
        if db.execute("PRAGMA integrity_check").fetchone()[0] != "ok":
            sys.exit("The prayer database failed PRAGMA integrity_check")
        for table in ("prayers", "prayers_order"):
            if db.execute(f"SELECT COUNT(*) FROM {table}").fetchone()[0] == 0:
                sys.exit(f"The {table} table is empty")
        db.execute("INSERT OR REPLACE INTO translation_metadata (key, value) VALUES (?, ?)",
                   (VERSION_KEY, str(version)))
        db.commit()
        db.execute("VACUUM")
    finally:
        db.close()
    return schema, work.read_bytes()


def publish(project: str, schema: int, version: int, payload: bytes) -> None:
    import google.auth
    from google.auth.transport.requests import AuthorizedSession

    credentials, _ = google.auth.default(scopes=SCOPES)
    session = AuthorizedSession(credentials)
    compressed = gzip.compress(payload, compresslevel=9, mtime=0)
    if len(compressed) > MAX_COMPRESSED_BYTES:
        sys.exit(f"Compressed database is {len(compressed)} bytes; the limit is {MAX_COMPRESSED_BYTES}")

    document = f"v{schema}"
    response = session.patch(
        f"https://firestore.googleapis.com/v1/projects/{project}/databases/(default)/documents/"
        f"{COLLECTION}/{document}",
        json={"fields": {
            "version": {"integerValue": str(version)},
            "schema": {"integerValue": str(schema)},
            "sha256": {"stringValue": hashlib.sha256(payload).hexdigest()},
            "size": {"integerValue": str(len(payload))},
            "publishedAt": {"timestampValue": datetime.now(timezone.utc).isoformat().replace("+00:00", "Z")},
            "data": {"bytesValue": base64.b64encode(compressed).decode("ascii")},
        }},
        timeout=60,
    )
    response.raise_for_status()
    print(f"Uploaded {COLLECTION}/{document}: {len(payload)} bytes ({len(compressed)} compressed)")

    # Remote Config is updated last, so apps never see a version before its document exists.
    url = f"https://firebaseremoteconfig.googleapis.com/v1/projects/{project}/remoteConfig"
    current = session.get(url, headers={"Accept-Encoding": "gzip"}, timeout=60)
    current.raise_for_status()
    template = current.json()
    template.setdefault("parameters", {})[f"prayer_content_v{schema}"] = {
        "defaultValue": {"value": str(version)},
        "valueType": "NUMBER",
        "description": f"Latest {COLLECTION}/{document} version; apps download it when newer.",
    }
    template.pop("version", None)
    updated = session.put(
        url,
        json=template,
        headers={"If-Match": current.headers["ETag"], "Content-Type": "application/json; UTF-8"},
        timeout=60,
    )
    updated.raise_for_status()
    print(f"Remote Config prayer_content_v{schema} = {version}")


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--version", type=int, required=True, help="new content version (> current)")
    parser.add_argument("--database", type=Path, default=DEFAULT_DATABASE)
    parser.add_argument("--project", default=read_project_id(), help="Firebase project ID")
    parser.add_argument("--dry-run", action="store_true", help="validate and report without uploading")
    args = parser.parse_args()
    if not args.project:
        sys.exit("Pass --project or set project_id in firebase-events.properties")

    with tempfile.TemporaryDirectory() as temp:
        work = Path(temp) / "agpeya.db"
        schema, payload = prepare(args.database, args.version, work)
        print(f"Prepared content version {args.version} for schema {schema} ({len(payload)} bytes, "
              f"{len(gzip.compress(payload, 9, mtime=0))} compressed)")
        if args.dry_run:
            print("Dry run: nothing uploaded and the asset was not changed")
            return
        publish(args.project, schema, args.version, payload)
        shutil.copyfile(work, args.database)
        print(f"Updated {args.database.relative_to(ROOT)}; commit it so new installs ship this version")


if __name__ == "__main__":
    main()
