package app.olauncher.data

import app.olauncher.data.Prefs.LauncherTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class LauncherThemeTest {
    @Test fun retiredThemesAreNotSelectableAndRestoreDefault() {
        val retired = setOf("e_ink", "ios_spotlight", "ocarina", "seattle_seahawks", "smoked_glass", "windows_95")
        retired.forEach { key ->
            assertFalse(LauncherTheme.entries.any { it.key == key })
            assertEquals(LauncherTheme.DEFAULT, LauncherTheme.fromSavedKey(key))
        }
        assertEquals(LauncherTheme.DEFAULT, LauncherTheme.fromSavedKey("wallpaper"))
        assertEquals(LauncherTheme.DEFAULT, LauncherTheme.fromSavedKey("unknown"))
    }

    @Test fun remainingThemesRestoreByOriginalKey() {
        LauncherTheme.entries.filter { it != LauncherTheme.WALLPAPER }.forEach { theme ->
            assertEquals(theme, LauncherTheme.fromSavedKey(theme.key))
        }
        assertEquals(LauncherTheme.WINDOWS_XP, LauncherTheme.fromSavedKey("windows_xp"))
    }
}
