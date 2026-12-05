# Prayer content sync

The bundled `app/src/main/assets/agpeya.db` is the offline source of prayer texts.
Corrections can be published without an app release:

1. On start the app schedules one background job that needs a network connection.
   It fetches the Remote Config parameter `prayer_content_v<schema>`. Remote
   Config fetches are free and unlimited; the app fetches at most once an hour.
   Setting `content_sync_enabled` to `false` stops all downloads
   (`python tools\remote_config.py set content_sync_enabled=false`).
2. If that number is greater than the installed `content_version` (stored in
   the database's `translation_metadata` table; `1` when absent), the app
   downloads the Firestore document `prayer_content/v<schema>` once using the
   Firestore REST API. The Firestore SDK is not included in the app.
3. The download is verified before use: SHA-256 of the gzip-decompressed file,
   size limits, `PRAGMA integrity_check`, the Room schema version, the content
   version, Room's schema validation, and a full English translation pack load.
   A rejected version is never downloaded again; publish a new version number.
4. A verified file is staged as `agpeya-pending.db` and replaces `agpeya.db`
   before Room opens on the next cold start. Network failures retry up to three
   times, then wait for the next app start.

`<schema>` is the Room database version (`PRAYER_DATABASE_VERSION`, currently 3).
Apps on an older schema keep reading their own document, so a schema change
needs an app release plus a publish for the new schema.

The prayer database contains only content. User settings, bookmarks, and event
data live elsewhere, so replacing it never loses user data.

## One-time Firebase setup

1. In the Firebase console for the project in `firebase-events.properties`,
   create a **Firestore** database (Native mode) on the Spark plan.
2. Deploy the rules, which allow public `get` of `prayer_content/v<n>` only:

   ```powershell
   firebase deploy --only firestore:rules
   ```

3. Make sure the Android API key in `firebase-events.properties` is allowed to
   call **Firebase Remote Config API**, **Firebase Installations API**, and
   **Cloud Firestore API** (Google Cloud console > APIs & Services > Credentials).
4. Create a service account with the *Cloud Datastore User* and *Firebase Remote
   Config Admin* roles and download its JSON key. Never commit it.

## Publishing a correction

1. Edit `app/src/main/assets/agpeya.db` and commit the content change.
2. Publish with a version greater than the current one:

   ```powershell
   pip install google-auth requests
   $env:GOOGLE_APPLICATION_CREDENTIALS = "C:\path\to\service-account.json"
   python tools\publish_prayer_content.py --version 2 --dry-run
   python tools\publish_prayer_content.py --version 2
   ```

   The script uploads the Firestore document first and updates Remote Config
   last. Only after both succeed does it write `content_version` into the asset.
3. Commit the updated asset so new installs ship that version and never
   download it.

## Free-plan usage

| Resource | Spark limit | Usage |
|---|---|---|
| Remote Config fetches | Unlimited | At most one per device per hour, on app start |
| Firestore reads | 50,000/day | One per device per published version |
| Firestore egress | 10 GiB/month | About 0.17 MB per download (gzip + base64) |
| Firestore storage | 1 GiB | About 0.17 MB per schema |

Spark hard-stops at its limits and never bills. If the daily reads are used up,
remaining devices retry on a later app start.
