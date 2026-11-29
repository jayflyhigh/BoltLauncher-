# Bolt Launcher ⚡

Bolt Launcher is a search-first Android launcher built around a bottom search bar and fast keyboard navigation.

- Search apps, contacts, and launcher settings from one place.
- Use custom search aliases to send queries to your favorite apps and sites.
- Use Thunder Mode to open an app automatically when your search narrows to one match.
- Customize the launcher with themes and wallpaper-based colors.
- Hold the Thunder icon to open the handhelds menu with Bolt Blocks, Bolt Four, and Bolt Snake.

## Screenshots

| Home screen | Regular search | Handhelds |
| --- | --- | --- |
| <img src="docs/screenshots/home.webp" width="240" alt="Bolt Launcher home screen with its bottom search bar"> | <img src="docs/screenshots/search.webp" width="240" alt="Bolt Launcher search showing app and Settings results above the keyboard"> | <img src="docs/screenshots/handhelds.webp" width="240" alt="Handhelds picker showing gameplay previews for Bolt Blocks, Bolt Four, and Bolt Snake"> |

## Build from source

Open the project in Android Studio, or use JDK 17 and the Android SDK to build a debug APK:

```sh
./gradlew assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`. Debug builds from CI are available as artifacts on successful packaging runs in [GitHub Actions](https://github.com/jayflyhigh/BoltLauncher-/actions).

## Credits and license

Bolt Launcher is a fork of [Olauncher by Tanuj](https://github.com/tanujnotes/Olauncher). The source is licensed under [GNU GPL v3](LICENSE).
