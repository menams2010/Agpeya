# Google Play publishing pack

This pack is a publisher-facing draft for Agpeyaty. Verify every declaration
against the final release build and the publisher's actual policies before
submitting it. Do not publish while any item in **Release blockers** is open.

## App and release details

| Field | Draft value |
|---|---|
| App name | Agpeyaty - أجبيتى |
| Package name | `com.mina.agpeya` |
| Version | Calculated from the commit messages; run `build/Get-Version.ps1` (`-Explain` lists each commit). Android `versionCode` is the first-parent commit count, so keep release history linear to avoid duplicate codes across branches. |
| Minimum Android version | Android 7.0 (API 24) |
| Target API | 37 |
| Category suggestion | Books & Reference |
| Ads | No ads SDK or ad placement was found in the app source; verify the final dependency/SDK inventory before declaring this in Play Console. |
| Privacy policy | Host `privacy-policy-draft.md` at a public, stable HTTPS URL after completing its publisher placeholders and deletion instructions. |
| Release artifact | `app/build/outputs/bundle/release/app-release.aab` |

Build and verify the release AAB's signature before uploading it as the
upload-key-signed bundle. Enroll in Play App Signing if Play Console offers it
for this app. Keep the upload keystore and its passwords private and backed up.
The Google Play app-signing certificate is different from the upload
certificate; register the Play app-signing SHA-1 in the Google Cloud Android
OAuth client used by Drive backup.

### Native debug-symbol recommendation

Release builds request `ndk.debugSymbolLevel = "FULL"` so Gradle can include
available native debug symbols in the AAB. The current native libraries come
from AndroidX: `libandroidx.graphics.path.so` and
`libdatastore_shared_counter.so`. Gradle reports that their debug metadata was
already stripped by the dependencies, so the current bundle has no native
debug-symbol entries and no native-symbol ZIP is generated. This information
cannot be reconstructed from the stripped libraries. Google Play's missing
native symbols message is a recommendation, not a release blocker; complete
native crash symbolication requires matching symbols from the library provider.
Do not upload an arbitrary ZIP of stripped libraries or symbols from a different
build. The AAB already includes the R8 mapping for Kotlin/Java crash reports,
which is separate from native symbols.

## Store listing copy

### English

**App name (17/30):** Agpeyaty - أجبيتى

**Short description (80/80):**

Read Arabic Coptic Orthodox prayers, personalize your reader, and set reminders.

**Full description:**

Read Coptic Orthodox prayers in Arabic.

Browse the daily prayers and additional prayers in a focused reader. Choose
scrolling or page-by-page reading, adjust text size, font, color and background,
and personalize the reading experience to suit you.
Font color applies across the app; text size, font family, style, and shadow
apply to prayer text.
The selected background image, contrast, and transparency apply across screens;
dialogs and pop-up messages retain their default appearance.

Set optional reminders for prayer times, choose which psalms to include, and
select a reminder sound and volume. Notifications and alarm scheduling depend
on the permissions and settings available on your device.

You can optionally connect a Google account to back up and restore app
preferences in that account's private Google Drive app data. This backup
contains preferences, not prayer texts, images, or custom ringtone files.
Google Drive backup is optional; the prayer reader works without connecting an
account.

The app's prayer text and interface are in Arabic.

### Arabic

**اسم التطبيق:** Agpeyaty - أجبيتى

**الوصف المختصر:**

اقرأ صلوات أجبيتى بالعربية، وخصّص القراءة، واضبط تذكيرات الصلاة.

**الوصف الكامل:**

اقرأ صلوات أجبيتى القبطية الأرثوذكسية باللغة العربية.

تصفّح صلوات السواعي اليومية وصلوات أخرى في قارئ مخصص. اختر القراءة بالتمرير
أو صفحة بصفحة، وغيّر حجم الخط ونوعه ولونه والخلفية لتناسب تفضيلاتك.
تنطبق إعدادات الخط على نص الصلاة، والخلفية على شاشات التطبيق، بينما تحتفظ
مربعات الحوار والرسائل المنبثقة بمظهرها الافتراضي.

اضبط تذكيرات اختيارية لمواعيد الصلاة، واختر المزامير التي تريد تضمينها ونغمة
التذكير ومستوى صوتها. يعتمد عمل الإشعارات والمنبهات على الأذونات والإعدادات
المتاحة على جهازك.

يمكنك اختيار ربط حساب Google لنسخ تفضيلات التطبيق واستعادتها في مساحة بيانات
التطبيق الخاصة في Google Drive. لا تتضمن النسخة الاحتياطية نصوص الصلاة أو الصور
أو ملفات نغمات الرنين المخصصة. النسخ الاحتياطي اختياري، ويمكن استخدام قارئ
الصلوات دون ربط حساب.

## Data safety and privacy declaration notes

Use these implementation facts to complete the Play Console Data safety form;
they are not a substitute for reviewing every SDK and the final build:

| Data or behavior | What the app does | Console review |
|---|---|---|
| Reading and reminder preferences | Stores selected prayers, reminder times and settings, psalm selections, reader appearance and page mode on device. | Confirm whether any applicable Play category covers the preferences and app interactions in the questionnaire. |
| Google account | The user chooses an account for optional Drive backup. Its account name/email is stored locally as the selected backup account; the authorization token is used in memory, not persisted by the app. | Review Google Play services/Google identity SDK disclosures. Do not claim that no data leaves the device when Drive backup is used. |
| Drive backup | Only after the user connects backup, the app uploads saved prayer/reminder and reader preferences to `agpeya-settings-v1.json` in that account's private Drive `appDataFolder`, and can download that file on restore. Requests use HTTPS and Google's Drive API. | Disclose the transmitted data accurately, including relevant data types, purpose, optionality, sharing/processing and deletion behavior. Google Drive is the selected cloud provider; the app publisher does not operate a backend for this feature. |
| Not in the Drive backup | Prayer text/database, images, and custom ringtone URIs/files are excluded from the JSON backup. | Verify this remains true if backup code changes. |
| Device permissions | Notifications, scheduled alarms, boot rescheduling, and foreground audio playback support optional prayer reminders. Internet access is used by optional Drive backup. | Explain the exact-alarm and media playback foreground-service use in the relevant Play Console declarations. |
| Ads and analytics | No ad or analytics integration was found in the app source inspected for this pack. | Recheck the final merged manifest and all bundled SDKs; disclose SDK behavior even if the app has no first-party analytics. |

The app has no publisher-operated account or server-side data store in the
inspected source. The user can disconnect automatic backup in app settings;
that action stops future backups but **does not delete an existing Drive copy**.
The current app has no delete-backup control. Add a workable deletion method
and describe it in the hosted privacy policy before release. Android device
backup and transfer behavior is also subject to Android and device settings.

## Play Console setup and review access

- Create or select the Play Console app using package `com.mina.agpeya`.
- Complete the store listing, contact details, app category, content rating
questionnaire, target audience, and pricing/distribution choices accurately.
- Full app screenshots captured from the release build are in
`docs/play-store-assets/screenshots/`: `01-prayer-library.png`,
`02-prayer-reader.png`, `03-settings-overview.png`,
`04-prayer-reminders.png`, and `05-reader-customization.png`. They are opaque
24-bit 1080 x 2000 PNGs with emulator status/navigation bars removed. The
prayer-library and reader screenshots show bundled religious artwork whose
redistribution rights are not yet verified; do not upload screenshots that
display those assets until rights are cleared or the assets are replaced.
Prepare a feature graphic and any other assets requested by the listing.
- Add the hosted privacy-policy URL and complete Data safety after reviewing
the release APK/AAB, merged manifest, dependencies, and SDK disclosures.
- In **App access**, state that the prayer reader works without an account and
that Google sign-in is only needed for optional Drive backup. Give reviewers
clear English steps to connect a test Google account, save settings, back up,
and restore. Do not put credentials in the app or repository; use Play Console
review-access fields if credentials are required.
- In **Foreground service** declarations, explain that the app plays the
user-configured prayer reminder sound after a scheduled reminder and provides
a notification/control to stop playback. Submit any required permission
declaration and supporting video or explanation.
- Explain the exact-alarm use as user-scheduled prayer reminders and complete
any exact-alarm permission declaration shown by Play Console.
- Configure Google Drive API, OAuth consent, and an Android OAuth client for
the Play App Signing certificate. Publish/verify the OAuth consent setup so
reviewers and users can authorize Drive backup. See
`docs/google-drive-setup.txt`.
- If this is a personal developer account created after November 13, 2023,
complete the required closed test with at least 12 opted-in testers for 14
continuous days and apply for production access.
- Upload `app/build/outputs/bundle/release/app-release.aab` to the chosen
testing track first. Test install/update, reading, reminder scheduling and
delivery, reboot rescheduling, notification permission denial, exact-alarm
permission behavior, audio stop controls, and Drive connect/backup/restore.
- Fix review warnings, then promote the tested release to production when
Play Console allows it.

## Release blockers

1. **Artwork rights:** `app/src/main/assets/image_sources.txt` says the prayer
   artwork was cropped from a supplied screenshot and the original artist and
   license are unverified. Obtain written redistribution rights or replace the
   artwork with assets that are cleared for commercial distribution. The
   prayer-library and reader screenshots also display this uncleared artwork.
2. **Prayer-text/database rights:** The bundled `agpeya.db` has no source or
   license attribution in the repository. Establish and document redistribution
   rights for all included texts and database content before publishing.
3. **Privacy policy:** Replace every publisher placeholder in
   `privacy-policy-draft.md`, choose and implement a way for users to delete
   their existing Drive backup, then host the completed policy at a public
   HTTPS URL.
4. **Publisher contacts:** Add a monitored support email and any required
   developer contact details in Play Console and the policy.
5. **Drive review readiness:** Confirm production OAuth consent and a Play
   App Signing certificate OAuth client, then test authorization and backup
   using the release distribution path.
6. **Play Console declarations:** Complete the Data safety, content rating,
   target audience, app access, foreground service, exact alarm, and any other
   declarations prompted by Play Console based on the actual app and target
   markets.
