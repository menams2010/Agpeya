"""Manage the app's operational Remote Config switches without an app release.

Remote Config values are readable by anyone holding the app's API key: never store secrets here.
Apps fetch at most once an hour, on app start, so a change reaches most devices within hours.

Usage (from the repository root, signed in with ``gcloud auth application-default login``):

    python tools\\remote_config.py show
    python tools\\remote_config.py init                      # add missing keys with app defaults
    python tools\\remote_config.py set events_enabled=false  # emergency stop for gatherings
    python tools\\remote_config.py set events_daily_reads=100 events_auto_refresh_minutes=30
    python tools\\remote_config.py unset events_backend_url  # fall back to the bundled value

Add ``--dry-run`` to print the change without publishing it.
"""
from __future__ import annotations

import argparse
import sys
from pathlib import Path
from urllib.parse import urlsplit

ROOT = Path(__file__).resolve().parents[1]
SCOPES = ["https://www.googleapis.com/auth/cloud-platform"]

# key: (type, default, (min, max) or None, description). Ranges match the app's clamping.
PARAMETERS = {
    "events_enabled": ("BOOLEAN", "true", None, "Gathering sharing on/off. Saved reminders keep working."),
    "events_backend_url": ("STRING", None, None, "HTTPS origin of the gatherings Worker; empty uses the bundled one."),
    "events_daily_reads": ("NUMBER", "200", (1, 1000), "Per-device daily gathering reads."),
    "events_daily_writes": ("NUMBER", "20", (1, 100), "Per-device daily gathering writes."),
    "events_auto_refresh_minutes": ("NUMBER", "15", (5, 1440), "Minimum minutes between automatic refreshes."),
    "events_manual_refresh_seconds": ("NUMBER", "60", (30, 3600), "Minimum seconds between manual refreshes."),
    "content_sync_enabled": ("BOOLEAN", "true", None, "Prayer content downloads on/off."),
}


def read_properties() -> dict[str, str]:
    config = ROOT / "firebase-events.properties"
    if not config.is_file():
        return {}
    values = {}
    for line in config.read_text(encoding="utf-8").splitlines():
        key, _, value = line.partition("=")
        if key.strip() and not key.lstrip().startswith("#"):
            values[key.strip()] = value.strip()
    return values


def validate(key: str, value: str) -> str:
    if key not in PARAMETERS:
        sys.exit(f"Unknown key {key}. Known keys: {', '.join(PARAMETERS)}")
    kind, _, bounds, _ = PARAMETERS[key]
    if kind == "BOOLEAN":
        if value.lower() not in ("true", "false"):
            sys.exit(f"{key} must be true or false")
        return value.lower()
    if kind == "NUMBER":
        if not value.lstrip("-").isdigit():
            sys.exit(f"{key} must be a whole number")
        low, high = bounds
        if not low <= int(value) <= high:
            sys.exit(f"{key} must be between {low} and {high}; the app clamps other values")
        return str(int(value))
    parts = urlsplit(value)
    if parts.scheme != "https" or not parts.hostname or parts.username or parts.query or parts.fragment \
            or parts.path.strip("/"):
        sys.exit(f"{key} must be an HTTPS origin such as https://name.account.workers.dev")
    return value.rstrip("/")


def entry(key: str, value: str) -> dict:
    kind, _, _, description = PARAMETERS[key]
    return {"defaultValue": {"value": value}, "valueType": kind, "description": description}


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("command", choices=["show", "init", "set", "unset"])
    parser.add_argument("pairs", nargs="*", help="key=value for set, key for unset")
    parser.add_argument("--project", default=read_properties().get("project_id"))
    parser.add_argument("--dry-run", action="store_true")
    args = parser.parse_args()
    if not args.project:
        sys.exit("Pass --project or set project_id in firebase-events.properties")

    import google.auth
    from google.auth.transport.requests import AuthorizedSession

    credentials, _ = google.auth.default(scopes=SCOPES)
    session = AuthorizedSession(credentials)
    url = f"https://firebaseremoteconfig.googleapis.com/v1/projects/{args.project}/remoteConfig"
    current = session.get(url, timeout=60)
    current.raise_for_status()
    template = current.json()
    parameters = template.setdefault("parameters", {})

    if args.command == "show":
        for key in PARAMETERS:
            value = parameters.get(key, {}).get("defaultValue", {}).get("value", "(app default)")
            print(f"{key} = {value}")
        return

    changes: dict[str, str | None] = {}
    if args.command == "init":
        backend = read_properties().get("backend_url", "")
        for key, (_, default, _, _) in PARAMETERS.items():
            value = backend if key == "events_backend_url" else default
            if key not in parameters and value:
                changes[key] = validate(key, value)
    elif args.command == "set":
        if not args.pairs:
            sys.exit("set needs key=value pairs")
        for pair in args.pairs:
            key, sep, value = pair.partition("=")
            if not sep:
                sys.exit(f"Expected key=value, got {pair}")
            changes[key.strip()] = validate(key.strip(), value.strip())
    else:
        for key in args.pairs:
            if key not in PARAMETERS:
                sys.exit(f"Unknown key {key}")
            changes[key] = None

    if not changes:
        print("Nothing to change")
        return
    for key, value in changes.items():
        print(f"{key}: {parameters.get(key, {}).get('defaultValue', {}).get('value', '(app default)')}"
              f" -> {value if value is not None else '(app default)'}")
        if value is None:
            parameters.pop(key, None)
        else:
            parameters[key] = entry(key, value)
    if args.dry_run:
        print("Dry run: nothing published")
        return
    updated = session.put(
        url,
        json=template,
        headers={"If-Match": current.headers["ETag"], "Content-Type": "application/json; UTF-8"},
        timeout=60,
    )
    updated.raise_for_status()
    print(f"Published Remote Config version {updated.json().get('version', {}).get('versionNumber')}")


if __name__ == "__main__":
    main()
