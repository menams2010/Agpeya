package com.mina.agpeya.data

import android.content.Context
import com.mina.agpeya.R

data class PrayerSpec(
    val key: String,
    val title: String,
    val defaultTime: String,
    val hasReminder: Boolean = true,
    /** Whether prayer gatherings may include this hour; older app versions only know the original nine. */
    val inGatherings: Boolean = true,
)

object PrayerCatalog {
    val canonicalPrayers = listOf(
        PrayerSpec("Prime", "صلاة باكر", "06:00"),
        PrayerSpec("Terce", "صلاة الساعة الثالثة", "09:00"),
        PrayerSpec("Sext", "صلاة الساعة السادسة", "12:00"),
        PrayerSpec("None", "صلاة الساعة التاسعة", "15:00"),
        PrayerSpec("Vespers", "صلاة الغروب", "17:00"),
        PrayerSpec("Compline", "صلاة النوم", "21:00"),
        PrayerSpec("Midnight_1", "صلاة نصف الليل - الخدمة الأولى", "00:00"),
        PrayerSpec("Midnight_2", "صلاة نصف الليل - الخدمة الثانية", "00:30"),
        PrayerSpec("Midnight_3", "صلاة نصف الليل - الخدمة الثالثة", "01:00"),
        PrayerSpec("Viel", "صلاة الستار", "22:00", inGatherings = false),
    )

    private val additionalTitles = mapOf(
        "contrition" to "صلاة التوبة",
        "before_confession" to "قبل الاعتراف",
        "after_confession" to "بعد الاعتراف",
        "before_communion" to "قبل التناول",
        "after_communion" to "بعد التناول",
        "before_eating" to "قبل الطعام",
        "after_eating" to "بعد الطعام",
        "consultation" to "طلب إرشاد",
        "yearly" to "صلاة سنوية",
        "before_exam" to "قبل الامتحان",
    )

    fun titleFor(key: String): String =
        canonicalPrayers.firstOrNull { it.key == key }?.title
            ?: additionalTitles[key]
            ?: key

    fun isCanonical(key: String): Boolean =
        canonicalPrayers.any { it.key == key }

    /** The hours a prayer gathering can include. */
    val gatheringPrayers: List<PrayerSpec> get() = canonicalPrayers.filter { it.inGatherings }

    fun isGatheringPrayer(key: String): Boolean = gatheringPrayers.any { it.key == key }

    /** Hours added after settings backups were introduced; a backup without them keeps the local values. */
    val addedAfterBackupV1: Set<String> = setOf("Viel")

    fun titleFor(key: String, context: Context): String = when (key) {
        "Prime" -> R.string.prayer_prime
        "Terce" -> R.string.prayer_terce
        "Sext" -> R.string.prayer_sext
        "None" -> R.string.prayer_none
        "Vespers" -> R.string.prayer_vespers
        "Compline" -> R.string.prayer_compline
        "Midnight_1" -> R.string.prayer_midnight_1
        "Midnight_2" -> R.string.prayer_midnight_2
        "Midnight_3" -> R.string.prayer_midnight_3
        "Viel" -> R.string.prayer_veil
        "contrition" -> R.string.prayer_contrition
        "before_confession" -> R.string.prayer_before_confession
        "after_confession" -> R.string.prayer_after_confession
        "before_communion" -> R.string.prayer_before_communion
        "after_communion" -> R.string.prayer_after_communion
        "before_eating" -> R.string.prayer_before_eating
        "after_eating" -> R.string.prayer_after_eating
        "consultation" -> R.string.prayer_consultation
        "yearly" -> R.string.prayer_yearly
        "before_exam" -> R.string.prayer_before_exam
        else -> null
    }?.let(context::getString) ?: key
}
