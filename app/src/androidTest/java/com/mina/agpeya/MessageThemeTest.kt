package com.mina.agpeya

import androidx.activity.compose.setContent
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MessageThemeTest {
    @Test
    fun appThemeAppliesSelectedColorToMessages() {
        val result = AtomicReference<List<Any>>()
        val composed = CountDownLatch(1)
        val selected = Color(0xFF345678)
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    AgpeyaTheme(selected) {
                        val appContent = LocalContentColor.current
                        val appSurface = MaterialTheme.colorScheme.onSurface
                        MessageTheme {
                            result.set(listOf(appContent, appSurface, LocalContentColor.current))
                            composed.countDown()
                        }
                    }
                }
            }
            assertTrue("Themes were not composed", composed.await(10, TimeUnit.SECONDS))
            val values = result.get()
            assertEquals(selected, values[0])
            assertEquals(selected, values[1])
            assertEquals(selected, values[2])
        }
    }

    @Test
    fun messageThemeInheritsCustomizedAppearance() {
        val result = AtomicReference<List<Any>>()
        val composed = CountDownLatch(1)
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    MaterialTheme(
                        colorScheme = darkColorScheme(),
                        typography = Typography().let {
                            it.copy(bodyLarge = it.bodyLarge.copy(
                                color = Color.White,
                                shadow = Shadow(Color.Red, Offset(1f, 1f), 2f),
                            ))
                        },
                    ) {
                        CompositionLocalProvider(
                            LocalContentColor provides Color.Red,
                            LocalTextStyle provides TextStyle(color = Color.Red),
                        ) {
                            MessageTheme {
                                result.set(
                                    listOf(
                                        MaterialTheme.colorScheme,
                                        MaterialTheme.typography,
                                        LocalContentColor.current,
                                        LocalTextStyle.current,
                                    ),
                                )
                                composed.countDown()
                            }
                        }
                    }
                }
            }
            assertTrue("Message theme was not composed", composed.await(10, TimeUnit.SECONDS))
            val values = result.get()
            assertEquals(darkColorScheme().surface, (values[0] as androidx.compose.material3.ColorScheme).surface)
            assertEquals(darkColorScheme().primary, (values[0] as androidx.compose.material3.ColorScheme).primary)
            assertEquals(Color.White, (values[1] as Typography).bodyLarge.color)
            assertEquals(darkColorScheme().onSurface, values[2])
            assertEquals(TextStyle.Default, values[3])
        }
    }
}
