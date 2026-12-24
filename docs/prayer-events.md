# Private prayer events (Cloudflare Free)

The Prayer Events tab supports creating and editing a scheduled event with one
to nine prayers, joining with an invitation link, QR picture or 32-character code,
sharing invitations with
Android's share sheet, local reminder opt-out, leaving, and host cancellation.
Prayer buttons open the existing reader. This is shared scheduling, not live
audio/video or attendance tracking. Joining is stored on the participant's
device; no participant names, roster, or counts are uploaded.

## Deploy the shared quota backend

The app must not use Firestore for events. Shared event reads and writes go
through one Cloudflare Worker and one SQLite-backed Durable Object. The Durable
Object keeps project-wide counters and event data in one strongly consistent
database, so accounts cannot bypass the limits by using more installations.
(Firestore only serves read-only prayer content; see
[prayer-content-sync.md](prayer-content-sync.md).)

1. Keep the Firebase project on **Spark** with billing disabled. Register
   `com.mina.agpeya` and enable **Authentication > Sign-in method > Anonymous**.
   For events, the Firebase project is used only for anonymous sign-in and
   signed ID tokens.
2. Create a Cloudflare account on the **Workers Free** plan. Do not upgrade it
   to Workers Paid. Free-plan limits are hard ceilings rather than pay-as-you-go
   charges. Check [current Workers pricing](https://developers.cloudflare.com/workers/platform/pricing/)
   and [Durable Objects pricing](https://developers.cloudflare.com/durable-objects/platform/pricing/)
   before public launch; account usage from other services shares some quotas.
3. Install Node.js, then in `cloudflare/prayer-events` install dependencies and
   authenticate the Wrangler CLI:

   ```powershell
   npm.cmd install
   npx.cmd wrangler login
   ```

4. Edit `cloudflare/prayer-events/wrangler.jsonc` and replace
   `FIREBASE_PROJECT_ID` with the exact Firebase project ID. The configured
   global ceilings start at 80,000 authorized API operations/day, 500 writes/day,
   10,000 retained events, and 128 MiB of event data. They are capped in code at
   these maxima; a Wrangler configuration cannot raise them. Do not increase the
   code-level ceilings without reviewing the account's free quotas.
5. From `cloudflare/prayer-events`, run the local integration tests and deploy:

   ```powershell
   npm.cmd test
   npm.cmd run deploy
   ```

   Wrangler provisions the SQLite Durable Object migration on deploy and prints
   the Worker URL. Keep the object binding and migration in `wrangler.jsonc` for
   all future deploys. Do not delete the Durable Object or change its identity:
   it contains the shared counters and events.
6. Create `firebase-events.properties` at the repository root:

   ```properties
   project_id=YOUR_FIREBASE_PROJECT_ID
   application_id=YOUR_FIREBASE_ANDROID_APP_ID
   api_key=YOUR_FIREBASE_ANDROID_API_KEY
   backend_url=https://YOUR_WORKER.YOUR_ACCOUNT.workers.dev
   ```

   Get the first three values from Firebase project settings / the Android app's
   `google-services.json`: `project_id`, `mobilesdk_app_id`, and `current_key`,
   respectively. The application ID is the Firebase app ID
   (`1:...:android:...`), not the Android package name. Use the HTTPS URL Wrangler
   prints for `backend_url`. This properties file is gitignored. The Firebase
   API key is a public client identifier; never put a service-account key,
   private signing key, or Cloudflare API token in the Android app.
7. Rebuild and install the app. A build without these values keeps existing
   prayer features working but disables event creation and joining.

The Worker verifies each Firebase ID token's RS256 signature against Google's
published Firebase signing keys, as well as issuer, project audience, expiry,
and anonymous sign-in provider. The app forwards no client-controlled identity
header. The Worker then adds the verified UID for its private Durable Object
request. Firebase project ID and public API key are not backend secrets.

**Existing Firestore records are not automatically migrated.** After switching,
the app no longer reads its old Firestore collection. Export and review any
events you need to preserve before enabling the Worker; import/migration tooling
is not included.

Anonymous host identity is device-installation-specific. Clearing app data or
reinstalling can lose hosting permissions permanently. Keep invitation codes to
rejoin as a participant. Account linking / cross-device host recovery is not
part of this first version.

## Shared limits and storage behavior

- One named Durable Object serializes all users' event API requests and persists
  the daily request/write counters in SQLite. The counters reset at **00:00
  UTC**. The first 80,000 valid authenticated event operations per UTC day are
  admitted, with at most 500 write attempts; further operations receive HTTP
  429 until reset. Failed writes consume the write allowance too.
- At most 10,000 event records and 128 MiB of event data can be stored. New
  creates stop with HTTP 507 when a limit is reached. The free Durable Object
  plan also has its own hard per-account storage limit; this lower per-app cap
  leaves room for database overhead. Expired and cancelled events are retained,
  so an administrator must review and remove stale records using a future
  maintenance tool or a controlled migration. There is no public delete API.
- Daily limit values in `wrangler.jsonc` may be lowered for testing/deployment,
  but Worker code will not allow them to exceed 80,000 operations, 500 writes,
  10,000 records, or 128 MiB. This is an application-level ceiling; Cloudflare
  still enforces the account's Free-plan limits across all its projects and
  services.
- Cloudflare Free currently includes 100,000 Worker requests/day, 100,000
  Durable Object requests/day and 100,000 SQLite rows written/day; this Worker
  stops at 80,000 event operations/day. Each operation writes the shared usage
  counter row, so the remaining headroom covers event writes and other traffic.
  Keep the account on the **Free** plan: Cloudflare says operations above a Free
  plan's hard limits fail rather than being billed. Do not upgrade the account
  to a paid plan if a strict no-charge guarantee is required. Review the
  [official pricing and quotas](https://developers.cloudflare.com/durable-objects/platform/pricing/)
  before launch.
- For events, Firebase is used only for anonymous authentication. Event code
  makes no Firestore document reads or writes, so events do not consume
  Firestore quotas or need Firebase billing.
- A separate per-device guard also limits an installation to 200 reads and 20
  writes per Pacific calendar day and throttles automatic/manual refresh.
  Those local guards are additional protection; the Durable Object's counters
  are the authoritative shared limits.
- These limits, the Worker origin, and an `events_enabled` emergency switch can
  be changed without a release through Remote Config (see
  [Remote Config switches](#remote-config-switches)).
- Every authorized event request, including missing invitation codes, counts
  against the shared request ceiling. Every create/update/cancel attempt counts
  against the shared write ceiling. The Worker checks request size, event
  schema, title length, supported prayer keys, and time bounds before storage.
- Invitation codes are random UUIDs without separators. Possession of a code
  grants read access and the ability to reshare it; this is invitation-based
  access, not a verified private membership boundary. Do not put sensitive
  personal information in event titles.
- The backend stores only the anonymous host UID, title, schedule, reminder
  settings and cancellation flag. The SQLite database belongs to the Cloudflare
  account, not to the app installation. Do not delete the Durable Object or
  unregister its migration: that would destroy data and reset the quota
  counters. Update the published privacy policy and Play Data Safety
  declarations before distribution.

The Free plans avoid usage charges by hard-stopping over-quota requests, but
they do not guarantee uninterrupted service if this Worker shares its account
with other workloads or a free quota is exhausted. This design adds a shared
limit for this app and explicit data-size ceilings; no client-side architecture
can reserve capacity against unrelated account usage.

## Invitation links

An invitation is `https://agpeya1988.web.app/join#CODE`. The QR picture holds the
same link. The code follows `#`, so browsers never send it to the website. The
app shows the gathering first and joins only when the user confirms. The join
field also accepts the link, the code, or the whole shared message.

The host is set once, as `invitationHost` in `app/build.gradle.kts`; the page
`hosting/join.html` repeats it in its script. The Content-Security-Policy in
`firebase.json` allows that one script by its SHA-256 hash, and a unit test fails
when the two differ.

**Publish the website before releasing an app version that shares links.** Until
then the links lead to a missing page.

1. In Play Console, open the app signing page and copy the **SHA-256
   certificate fingerprint of the app signing key** (not the upload key).
2. Create `hosting/.well-known/assetlinks.json`:

   ```json
   [{
     "relation": ["delegate_permission/common.handle_all_urls"],
     "target": {
       "namespace": "android_app",
       "package_name": "com.mina.agpeya",
       "sha256_cert_fingerprints": ["APP_SIGNING_KEY_SHA256"]
     }
   }]
   ```

3. Deploy with `firebase deploy --only hosting`, then open
   `https://agpeya1988.web.app/.well-known/assetlinks.json` to check it.

Without a verified `assetlinks.json`, Android 12 and later open the link in the
browser instead of the app.

## Alerts and synchronization

- Event times are absolute epoch milliseconds. The editor uses the host's device
  time zone; each participant sees their own local date/time and time-zone ID.
  Prayer offsets are elapsed minutes (0–1440) after the start; the first is zero,
  with unique prayers in chronological order.
- Hosts choose no event reminder, a reminder at the start, or 5/15/30/60 minutes
  beforehand; they also choose whether every prayer has a reminder. Participants
  can mute all alerts for an individual event on their own device.
- Reminders are normal notifications using a separate Android notification
  channel, not forced full-screen alarms or automatic prayer audio. Tapping a
  prayer reminder opens that prayer; an event reminder opens the Events tab.
- Once synchronized, upcoming reminders work offline. The cache and reminders
  survive app restarts and reboot. Already-passed reminders are not replayed.
  Event invitations are excluded from Android backup and device transfer.
- Notification permission/channel settings, exact alarm permission, device
  battery restrictions, force-stop, and Android's limits on closely spaced
  idle alarms can delay or prevent delivery. The Events screen links to system
  permissions. Participants always retain control of notification sound.
- Opening/resuming the app refreshes upcoming joined events at most once per 15
  minutes; **Refresh events** allows an earlier refresh, at most once per minute.
  These cooldowns persist across process restarts and include failed attempts.
  No background polling, persistent listeners, push server, Cloud Functions,
  or scheduler is used.
- Edits and cancellations are **not immediate** on other devices. Until the next
  successful sync, an offline participant can receive an old reminder. For
  last-minute changes, hosts should also message participants through the
  invitation channel. Offline sync errors leave the last downloaded schedule
  intact and are shown to the user.
- A 429 response blocks further event requests on this installation until
  00:00 UTC as well as on the backend. Cached schedules, local alerts, muting
  and leaving remain available. Host cancellation needs a cloud write and can
  be blocked; notify participants through the invitation channel in that case.

## Verification

Run `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug :app:lintDebug`
with a configured JDK for Android. From `cloudflare/prayer-events`, run
`npm.cmd test` for Cloudflare Worker tests. The Worker tests verify Firebase
token claims, shared request/write exhaustion, cross-user access, optimistic
updates, terminal cancellation, and invite reads. Live authentication and
deployment must still be verified using your own Firebase and Cloudflare
projects.

Before distribution, test with two devices against the deployed HTTPS Worker:

1. Host an event with multiple prayers; share its code and join on another
   device. Check each local time and reminder setting.
2. Confirm a different anonymous user cannot edit or cancel the host's event.
3. Edit then refresh on the participant; confirm the old alarm times are
   replaced. Cancel then refresh; confirm all event alarms are removed.
4. Mute or leave an event; no later alert should appear on that device.
5. Reboot with a future event cached, stay offline, and verify its local alert.
6. Deny notifications/exact alarms; verify warnings and system settings links.
7. Disconnect the network and refresh; verify the visible error and retention of
   the last schedule. Verify that cloud edits are not claimed to work offline.

## Remote Config switches

The app reads these Remote Config parameters (they are public, so never store
secrets). Missing or malformed values fall back to the bundled defaults, and
numbers are clamped to the ranges below. Apps fetch at most once an hour, on
start, and apply the values the next time the gatherings screen opens.

| Parameter | Default | Range | Purpose |
|---|---|---|---|
| `events_enabled` | `true` | | Pause all gathering sync; saved reminders keep working |
| `events_backend_url` | bundled `backend_url` | HTTPS origin | Move to a new Worker |
| `events_daily_reads` | `200` | 1-1000 | Per-device daily reads |
| `events_daily_writes` | `20` | 1-100 | Per-device daily writes |
| `events_auto_refresh_minutes` | `15` | 5-1440 | Automatic refresh interval |
| `events_manual_refresh_seconds` | `60` | 30-3600 | Manual refresh interval |
| `content_sync_enabled` | `true` | | Stop prayer content downloads |

Change them with `tools\remote_config.py` (signed in with
`gcloud auth application-default login`):

```powershell
python tools\remote_config.py show
python tools\remote_config.py set events_enabled=false --dry-run
python tools\remote_config.py set events_enabled=false
python tools\remote_config.py unset events_backend_url
```

`events_backend_url` receives users' Firebase ID tokens, so point it only at a
Worker you deploy. The Worker's shared counters remain the real cost limit.
