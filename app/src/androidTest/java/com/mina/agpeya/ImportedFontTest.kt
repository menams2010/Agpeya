package com.mina.agpeya

import android.net.Uri
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import android.content.Context
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ImportedFontTest {
    @Test
    fun importedFontLoadsAndAppliesToAppAndMessages() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = importFont(context, Uri.fromFile(File("/system/fonts/Roboto-Regular.ttf")))
        try {
            val family = loadImportedFont(context, name)
            assertNotNull(family)
            val result = AtomicReference<List<Any?>>()
            val composed = CountDownLatch(1)
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    activity.setContent {
                        AgpeyaTheme(Color.White, fontFamily = family) {
                            val appFont = MaterialTheme.typography.bodyLarge.fontFamily
                            MessageTheme {
                                result.set(listOf(appFont, MaterialTheme.typography.bodyMedium.fontFamily))
                                composed.countDown()
                            }
                        }
                    }
                }
                assertTrue(composed.await(10, TimeUnit.SECONDS))
                assertEquals(family, result.get()[0])
                assertEquals(family, result.get()[1])
            }
        } finally {
            assertTrue(File(context.filesDir, "fonts/$name").delete())
        }
    }

    @Test
    fun invalidFontIsRejected() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val file = File.createTempFile("invalid-font", ".ttf", context.cacheDir)
        try {
            file.writeText("not a font")
            assertThrows(Exception::class.java) { importFont(context, Uri.fromFile(file)) }
        } finally {
            assertTrue(file.delete())
        }
    }
}
