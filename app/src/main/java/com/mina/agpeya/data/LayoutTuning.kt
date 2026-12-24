package com.mina.agpeya.data

import android.content.Context
import android.content.pm.ApplicationInfo
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File

/** The numbers (sizes, gaps, counts, proportions) one home design reads instead of fixing them in code. */
data class LayoutTuning(val version: Long, val values: Map<String, Float>) {
    companion object {
        val EMPTY = LayoutTuning(0L, emptyMap())
    }
}

/**
 * Home design numbers from the bundled `layout_tuning.json`:
 * `{"DESIGN": {"version": 1, "values": {"image.maxSize": 96, ...}}, ...}`.
 *
 * Every design keeps a fallback for each number in code, so a missing or invalid entry never breaks a
 * screen. Debug builds also read a file of the same shape and name from the app's private files folder,
 * whose numbers win over the bundled ones: a design can be adjusted by restarting the app, with no build.
 */
object LayoutTunings {
    const val FILE = "layout_tuning.json"
    private const val TAG = "LayoutTunings"
    private const val MAX_VALUES = 200
    private const val LIMIT = 2000.0
    private val KEY = Regex("[a-z][A-Za-z0-9]*(\\.[a-z][A-Za-z0-9]*)*")

    private val _tunings = MutableStateFlow<Map<String, LayoutTuning>>(emptyMap())
    val tunings: StateFlow<Map<String, LayoutTuning>> = _tunings.asStateFlow()

    suspend fun load(context: Context) = withContext(Dispatchers.IO) {
        val bundled = runCatching { parse(context.assets.open(FILE).bufferedReader().use { it.readText() }) }
            .onFailure { Log.e(TAG, "Unable to read the bundled layout numbers", it) }
            .getOrDefault(emptyMap())
        _tunings.value = merge(bundled, debugOverride(context))
    }

    private fun debugOverride(context: Context): Map<String, LayoutTuning> {
        if (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE == 0) return emptyMap()
        val file = File(context.filesDir, FILE)
        if (!file.exists()) return emptyMap()
        return runCatching { parse(file.readText()) }
            .onFailure { Log.e(TAG, "Unable to read the debug layout numbers", it) }
            .getOrDefault(emptyMap())
    }

    /** Numbers in [override] replace the same ones in [base]; all others stay. */
    internal fun merge(base: Map<String, LayoutTuning>, override: Map<String, LayoutTuning>): Map<String, LayoutTuning> =
        base + override.mapValues { (design, tuning) ->
            LayoutTuning(tuning.version, base[design]?.values.orEmpty() + tuning.values)
        }

    /** A malformed design or number is skipped on its own, so the rest of the file stays in use. */
    fun parse(json: String): Map<String, LayoutTuning> {
        val root = JSONObject(json)
        return root.keys().asSequence().mapNotNull { design ->
            val item = root.optJSONObject(design) ?: return@mapNotNull null
            val values = item.optJSONObject("values") ?: return@mapNotNull null
            val version = item.optLong("version", 0L)
            if (version <= 0L || values.length() > MAX_VALUES) return@mapNotNull null
            design to LayoutTuning(
                version,
                values.keys().asSequence().filter(KEY::matches).mapNotNull { key ->
                    (values.opt(key) as? Number)?.toDouble()
                        ?.takeIf { it in -LIMIT..LIMIT }
                        ?.let { key to it.toFloat() }
                }.toMap(),
            )
        }.toMap()
    }
}
