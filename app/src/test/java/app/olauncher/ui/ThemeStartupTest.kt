package app.olauncher.ui

import app.olauncher.data.Prefs.LauncherTheme
import org.junit.Assert.*
import org.junit.Test

class ThemeStartupTest {
    @Test fun allThemesHaveDistinctAudibleFiniteStartupSounds() {
        val rate = 22050
        val signatures = mutableSetOf<Int>()
        LauncherTheme.entries.forEach { theme ->
            val samples = ThemeStartup.render(theme, rate)
            assertEquals((rate * 2.4).toInt(), samples.size)
            assertTrue(samples.any { kotlin.math.abs(it.toInt()) > 500 })
            assertEquals(0, samples.last().toInt())
            assertTrue("Duplicate sound for ${theme.name}", signatures.add(samples.contentHashCode()))
        }
    }
}
