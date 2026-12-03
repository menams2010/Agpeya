package com.mina.agpeya

import android.Manifest
import android.app.Notification
import android.content.pm.PackageManager
import android.os.Build
import android.view.View
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.mina.agpeya.alarm.PrayerNotification
import com.mina.agpeya.data.BackupStatus
import com.mina.agpeya.data.PrayerCatalog
import com.mina.agpeya.data.PrayerLanguage
import com.mina.agpeya.data.PrayerSettingsRepository
import com.mina.agpeya.data.cacheAppLanguage
import com.mina.agpeya.data.contextForLanguage
import com.mina.agpeya.data.localizedContext
import com.mina.agpeya.data.savedAppLanguage
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppLocalizationTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext

    @Test
    fun allInterfaceResourcesHaveEnglishTextAndCorrectLayout() {
        val english = contextForLanguage(context, PrayerLanguage.ENGLISH)
        val arabic = contextForLanguage(context, PrayerLanguage.ARABIC)
        assertEquals(View.LAYOUT_DIRECTION_LTR, english.resources.configuration.layoutDirection)
        assertEquals(View.LAYOUT_DIRECTION_RTL, arabic.resources.configuration.layoutDirection)
        val fields = R.string::class.java.fields.filter {
            it.name.startsWith("ui_") ||
                (it.name.startsWith("events_") && !it.name.startsWith("events_firebase_") &&
                    it.name != "events_backend_url") ||
                it.name.startsWith("core_") || it.name.startsWith("prayer_") ||
                it.name.startsWith("backup_")
        }
        assertTrue(fields.size > 100)
        fields.forEach { field ->
            val resource = field.getInt(null)
            val text = english.getString(resource)
            assertTrue("${field.name} is blank", text.isNotBlank())
            assertFalse("${field.name} falls back to Arabic: $text", Regex("[\\u0600-\\u06ff]").containsMatchIn(text))
        }
        R.plurals::class.java.fields.filter { it.name.startsWith("events_") }.forEach { field ->
            listOf(0, 1, 2, 3, 11, 100).forEach { quantity ->
                val text = english.resources.getQuantityString(field.getInt(null), quantity, quantity)
                assertTrue("${field.name} is blank for $quantity", text.isNotBlank())
                assertFalse(
                    "${field.name} falls back to Arabic for $quantity",
                    Regex("[\\u0600-\\u06ff]").containsMatchIn(text),
                )
            }
        }
        PrayerCatalog.canonicalPrayers.forEach {
            assertFalse(Regex("[\\u0600-\\u06ff]").containsMatchIn(PrayerCatalog.titleFor(it.key, english)))
            assertEquals(it.title, PrayerCatalog.titleFor(it.key, arabic))
        }
    }

    @Test
    fun persistedBackupStatusesFollowSelectedLanguageIncludingLegacyMessages() {
        val english = contextForLanguage(context, PrayerLanguage.ENGLISH)
        val arabic = contextForLanguage(context, PrayerLanguage.ARABIC)
        BackupStatus.entries.forEach { status ->
            assertEquals(
                english.getString(status.message),
                BackupStatus.message(context, status.name, PrayerLanguage.ENGLISH),
            )
            assertEquals(
                english.getString(status.message),
                BackupStatus.message(context, arabic.getString(status.message), PrayerLanguage.ENGLISH),
            )
            assertEquals(
                arabic.getString(status.message),
                BackupStatus.message(context, status.name, PrayerLanguage.ARABIC),
            )
        }
    }

    @Test
    fun activityAndNotificationsFollowSavedLanguageAcrossRecreationAndRelaunch() = runBlocking {
        val repository = PrayerSettingsRepository(context)
        val original = repository.backupSnapshot().settings
        val originalCache = savedAppLanguage(context)
        val grantNotifications = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        fun save(language: PrayerLanguage) = runBlocking {
            repository.saveSettings(original.prayers, original.font, original.pagedReading, language)
        }
        try {
            if (grantNotifications) {
                instrumentation.uiAutomation.grantRuntimePermission(
                    context.packageName, Manifest.permission.POST_NOTIFICATIONS,
                )
            }
            save(PrayerLanguage.ARABIC)
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                awaitLanguage(scenario, "ar")
                save(PrayerLanguage.ENGLISH)
                awaitLanguage(scenario, "en")
                awaitVisibleText(PrayerCatalog.titleFor("Prime", localizedContext(context)))
                assertEquals(PrayerLanguage.ENGLISH, savedAppLanguage(context))
                val notification = PrayerNotification.build(context, "Prime")
                assertEquals(
                    localizedContext(context).getString(R.string.core_prayer_due),
                    notification.extras.getString(Notification.EXTRA_TEXT),
                )
                assertEquals(
                    PrayerCatalog.titleFor("Prime", localizedContext(context)),
                    notification.extras.getString(Notification.EXTRA_TITLE),
                )
                scenario.recreate()
                awaitLanguage(scenario, "en")
            }
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                awaitLanguage(scenario, "en")
                save(PrayerLanguage.ARABIC)
                awaitLanguage(scenario, "ar")
                awaitVisibleText(PrayerCatalog.titleFor("Prime", localizedContext(context)))
                val notification = PrayerNotification.build(context, "Prime")
                assertEquals(
                    contextForLanguage(context, PrayerLanguage.ARABIC).getString(R.string.core_prayer_due),
                    notification.extras.getString(Notification.EXTRA_TEXT),
                )
            }
        } finally {
            repository.saveSettings(original.prayers, original.font, original.pagedReading, original.prayerLanguage)
            cacheAppLanguage(context, originalCache)
        }
    }

    private fun awaitLanguage(scenario: ActivityScenario<MainActivity>, language: String) {
        val deadline = android.os.SystemClock.uptimeMillis() + 10_000
        var current = ""
        while (android.os.SystemClock.uptimeMillis() < deadline) {
            instrumentation.waitForIdleSync()
            scenario.onActivity { activity ->
                current = activity.resources.configuration.locales[0].language
                if (current == language) {
                    assertEquals(
                        if (language == "ar") View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR,
                        activity.resources.configuration.layoutDirection,
                    )
                }
            }
            if (current == language) return
            Thread.sleep(100)
        }
        assertEquals("Activity did not apply the saved language", language, current)
    }

    private fun awaitVisibleText(expected: String) {
        fun containsText(node: android.view.accessibility.AccessibilityNodeInfo?): Boolean {
            if (node == null) return false
            if (node.isVisibleToUser && node.text?.toString() == expected) return true
            return (0 until node.childCount).any { containsText(node.getChild(it)) }
        }
        val deadline = android.os.SystemClock.uptimeMillis() + 10_000
        while (android.os.SystemClock.uptimeMillis() < deadline) {
            instrumentation.waitForIdleSync()
            val root = instrumentation.uiAutomation.rootInActiveWindow
            if (containsText(root)) return
            Thread.sleep(100)
        }
        val root = instrumentation.uiAutomation.rootInActiveWindow
        fun dump(node: android.view.accessibility.AccessibilityNodeInfo?, depth: Int = 0): String {
            if (node == null) return ""
            return "${" ".repeat(depth)}text=${node.text}, description=${node.contentDescription}\n" +
                (0 until node.childCount).joinToString("") { dump(node.getChild(it), depth + 1) }
        }
        fail("Localized prayer name was not visible: $expected\n${dump(root)}")
    }
}
