# Privacy policy draft — Agpeyaty

> **Publisher: complete before publishing.** Replace every bracketed
> placeholder, confirm the practices against the release build and all SDKs,
> and publish this policy at a stable public HTTPS URL. This draft is not legal
> advice.

**Last updated:** [DATE]

**Publisher:** [LEGAL NAME OR PUBLISHER NAME]  
**Contact:** [MONITORED SUPPORT EMAIL]  
**App:** Agpeyaty (`com.mina.agpeya`)

## Information handled by the app

Agpeyaty stores your reading and reminder preferences on your device. These can
include prayer reminder times and enabled prayers, psalm selections, reader
appearance, and your selected reading mode. If you connect Google Drive backup,
the app also stores the selected Google account name/email locally so it can
use that account for later backup actions.

The app does not send these settings to an Agpeyaty-operated server. The app does
not persist Google authorization access tokens. The app's source does not
include an advertising or analytics integration; the publisher must verify
third-party SDK behavior in the release build before relying on this statement.

## Optional Google Drive backup

Connecting backup is optional. If you choose it, Google sign-in authorizes the
app to use the Google Drive `appDataFolder` scope for this app. The app uploads
your saved prayer and reminder preferences and reader settings to a file in
that private app-data area. The backup excludes prayer texts, images, and
custom ringtone URIs/files. The app can download the settings file when you
choose restore. Network requests to Google use HTTPS.

Google processes account and Drive data under its own terms and privacy
policies. The app publisher does not receive a copy of the Drive backup through
an Agpeyaty server. Google's Drive app-data area is separate from the ordinary
Drive file list and is intended for app-specific data.

You can disconnect automatic backup in Agpeyaty settings. Disconnecting stops
future automatic uploads but does not delete a backup already stored in your
Google account. **Before publishing, the publisher must add and test a clear
way to request deletion of that existing backup, and replace this notice with
the actual deletion instructions:** [PUBLISHER: ADD WORKING DRIVE-BACKUP
DELETION INSTRUCTIONS].

## Permissions and device functions

Agpeyaty may request notification permission to show prayer reminders, schedule
alarms for times you choose, and play a reminder sound with an Android
notification that can stop playback. It may reschedule reminders after device
restart. Internet access is used for Google Drive backup and restore. You can
manage app permissions in Android settings; refusing or revoking a permission
may disable the related reminder behavior.

Android device backup and device-transfer behavior is controlled by Android
and device settings in addition to Agpeyaty's optional Google Drive feature.

## Retention and choices

Preferences remain on the device until you clear app data or uninstall the
app, subject to Android device backup and restore behavior. If Drive backup is
enabled, the most recent backup can remain in your Google account after you
disconnect the feature. Use the completed deletion instructions above to
remove it.

## Children

[PUBLISHER: STATE THE ACTUAL INTENDED AUDIENCE AND CHILD-DIRECTED DATA
PRACTICES. Do not publish a generic assertion without reviewing Play Console's
target-audience and Families requirements.]

## Changes and contact

The publisher may update this policy when app practices change. The latest
version will be available at [PUBLIC PRIVACY POLICY URL]. For privacy
questions or requests, contact [MONITORED SUPPORT EMAIL].
