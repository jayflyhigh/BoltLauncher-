# Bolt Launcher ⚡

Bolt Launcher is a search-first Android launcher developed by **jayfly1293**. It’s built around a bottom search bar and fast keyboard navigation.

- Search apps, contacts, and launcher settings from one place.
- Use custom search aliases to send queries to your favorite apps and sites.
- Use Thunder Mode to open an app automatically when your search narrows to one match.
- Customize the launcher with themes and wallpaper-based colors.
- Hold the Thunder icon to open the handhelds menu with Bolt Blocks, Bolt Four, and Bolt Snake.

## Screenshots

| Home screen | Regular search | Handhelds |
| --- | --- | --- |
| <img src="docs/screenshots/home.webp" width="240" alt="Bolt Launcher home screen with its bottom search bar"> | <img src="docs/screenshots/search.webp" width="240" alt="Bolt Launcher search showing app and Settings results above the keyboard"> | <img src="docs/screenshots/handhelds.webp" width="240" alt="Handhelds picker showing gameplay previews for Bolt Blocks, Bolt Four, and Bolt Snake"> |

## Themes

The same search in each theme, captured in Bolt Launcher.

| Default | Cozy Quest | E-Ink |
| --- | --- | --- |
| <img src="docs/screenshots/themes/default.webp" width="240" alt="Bolt Launcher regular search in the Default theme"> | <img src="docs/screenshots/themes/cozy-quest.webp" width="240" alt="Bolt Launcher regular search in the Cozy Quest theme"> | <img src="docs/screenshots/themes/e-ink.webp" width="240" alt="Bolt Launcher regular search in the E-Ink theme"> |

| Frosted Glass | Liquid Glass | Paper Notebook |
| --- | --- | --- |
| <img src="docs/screenshots/themes/frosted-glass.webp" width="240" alt="Bolt Launcher regular search in the Frosted Glass theme"> | <img src="docs/screenshots/themes/liquid-glass.webp" width="240" alt="Bolt Launcher regular search in the Liquid Glass theme"> | <img src="docs/screenshots/themes/paper-notebook.webp" width="240" alt="Bolt Launcher regular search in the Paper Notebook theme"> |

| Smoked Glass | Wii U | Windows XP |
| --- | --- | --- |
| <img src="docs/screenshots/themes/smoked-glass.webp" width="240" alt="Bolt Launcher regular search in the Smoked Glass theme"> | <img src="docs/screenshots/themes/wii-u.webp" width="240" alt="Bolt Launcher regular search in the Wii U theme"> | <img src="docs/screenshots/themes/windows-xp.webp" width="240" alt="Bolt Launcher regular search in the Windows XP theme"> |

## Build from source

Open the project in Android Studio, or use JDK 17 and the Android SDK to build a debug APK:

```sh
./gradlew assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`. Debug builds from CI are available as artifacts on successful packaging runs in [GitHub Actions](https://github.com/jayflyhigh/BoltLauncher-/actions).

## Credits and license

Bolt Launcher is a fork of [Olauncher by Tanuj](https://github.com/tanujnotes/Olauncher). The source is licensed under [GNU GPL v3](LICENSE).
