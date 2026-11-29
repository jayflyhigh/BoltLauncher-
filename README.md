# Bolt Launcher ⚡

Bolt Launcher is a search-first Android launcher developed by **jayfly1293**. It’s built around a bottom search bar and fast keyboard navigation.

## Table of Contents

- ✨ [Features](#features)
- 🗝️ [Hidden Features](#hidden-features)
- 📸 [Screenshots](#screenshots)
- 🎨 [Themes](#themes)
- 🛠️ [Build from source](#build-from-source)
- 🤝 [Credits and license](#credits-and-license)

## Features

### 🔎 Search and launch

- **Bottom search bar** — tap **Search anything** or swipe up from the home screen. The bar stays above the keyboard, with the best match nearest to it. Press Enter to open the highlighted result.
- **Apps, Contacts, and Settings in one list** — search installed apps, phone contacts, and launcher actions from the same field. Results are grouped by category.
- **Settings search** — find items such as Launcher Settings, System Settings, Theme, Set Wallpaper, and Power Menu. Wallpaper scan actions are available with the Default theme.
- **Contact shortcuts** — select a contact to show Call, Message, and WhatsApp in the search bar. Contacts permission is required. If a contact has multiple numbers, choose which one to use.
- **Web search** — tap the globe to search Google. A web-search result also appears when a query has no local matches.
- **Thunder Mode** — tap the lightning icon to search apps. Bolt launches automatically when a query narrows to one launchable match. When several apps still match, next-letter hints can help narrow the list.

### 🌐 Search destinations and aliases

- **Built-in destinations** — tap the magnifying glass on the home dock for Google Play Store (`play`), Google Maps (`maps`), Pinterest (`pin`), and Reddit (`rd`).
- **Search inside an app or site** — select a destination to enter its search. Bolt opens the matching app where supported and can use a browser for web links.
- **Custom destinations** — add an alias with its own code, label, color, and search URL. Use `{query}` in the URL where the search terms should go.

### 🎨 Themes and wallpaper

- **Theme picker** — hold a blank part of the home screen, then choose **Appearance → Theme**. Preview each theme before applying it.
- **Built-in themes** — Default, Cozy Quest, E-Ink, Frosted Glass, Liquid Glass, Paper Notebook, Seattle Seahawks, Smoked Glass, Wii U, and Windows XP.
- **Themed search UI** — themes style result rows, highlights, icons, search hints, and the handheld picker.
- **Wallpaper tools** — choose and crop a home wallpaper. In Default, use **Scan Wallpaper** to match the current wallpaper or a chosen image, preview a palette, invert its colors, or reset the sampled colors.
- **Launcher settings** — choose light or dark app mode, adjust text size and bold text, show or hide the status bar, and manage automatic keyboard and daily-wallpaper settings.

### 🗂️ Apps and Android integration

- **App actions** — hold an app result during search for Rename, Play Store, App Info, Uninstall, and Add Alias where applicable.
- **Pinned shortcuts and profiles** — launch supported Android pinned shortcuts and apps from available profiles. Android Private Space appears in supported setups, with controls to lock or unlock it.
- **Home and system access** — set Bolt as the default launcher, swipe down on the home screen to open notifications, or open the Android power menu from the home menu with the required accessibility permission.

### 🎮 Handheld games

Hold the **lightning icon** on the home screen to open **Handhelds**. The picker shows gameplay previews of all three games.

- **Bolt Blocks** — falling-block puzzle with directional controls, rotation, soft drop, and hard drop.
- **Bolt Four** — play four-in-a-row against the CPU or a second player on the same phone. Use the arrows to select a mode or column and **Drop** to confirm or place a piece.
- **Bolt Snake** — start from the LCD screen, steer with the four direction buttons, and collect food to grow and speed up. **Start** also pauses the game. **Sound** remembers your preference.

## Hidden Features

### ⌨️ Keyboard and search shortcuts

| Feature | How to use it |
| --- | --- |
| **Move Mode** | Add two commas to a nonempty regular-search query, such as `camera,,`. Press **Z** to move up, **X** to move down, and **Enter** to open the highlighted result. Press **Back** to leave Move Mode. |
| **Contact initials and reversed names** | Try `jm` for Jamie Morgan or `morgan jamie`. You can also search for a contact by phone number. |
| **Open the full contact card** | Hold a contact result to open it in Android Contacts. Tap a contact to select or deselect its shortcuts. |
| **Typo and accent tolerance** | Search can suggest a nearby spelling when no direct match is found. It also matches names without accents or common separators, such as `cafe` for Café. |
| **Wrapped Thunder matching** | Start in the middle of an app name and wrap to the beginning. For example, `bookface` can match Facebook in Thunder Mode. |
| **Reset a renamed app** | Hold its search result, choose **Rename**, clear the custom label, and confirm to restore the original name. |
| **Keep the search you came from** | When you return from a supported app action, such as App Info or Play Store, Bolt restores the search and its scroll position. |
| **Back closes inline controls first** | If app actions or contact shortcuts are open, press **Back** to dismiss them and keep searching. |

### 🧮 Calculator and weather

| Feature | How to use it |
| --- | --- |
| **Live calculator** | Type an expression like `(12 + 8) / 4` into regular search to see the answer as a result. |
| **Calculator keypad** | Open regular search with an empty field and tap the calculator icon. The keypad includes parentheses, percentages, delete, clear, and equals. |
| **ZIP-code weather** | Type a five-digit U.S. ZIP code such as `98101`, then tap the weather icon to open Google’s weather results. |

### 🏷️ Alias shortcuts

| Feature | How to use it |
| --- | --- |
| **Type an alias** | Open Search destinations with the home magnifying glass and type a code followed by a space, such as `maps `, then enter your query and press Enter. |
| **Use or edit a chip** | Tap an alias chip to activate it. Hold the chip to edit its label, code, color, or URL. Tap the active chip or use backspace in an empty query to clear it. |
| **Add an alias from an app** | Hold the app in regular search and choose **Add Alias**. |
| **Restore a hidden built-in destination** | Hold the home magnifying glass to show hidden built-in destinations. Open one to edit and save it again. |

### ⚙️ Launcher controls

| Feature | How to use it |
| --- | --- |
| **Hidden Apps** | Open **Hidden Apps** in Launcher Settings to see previously hidden apps. Hold an entry and choose **Show** to restore it. **Hide** is available in app menus that show the full action list. |
| **Follow Android's light/dark setting** | Hold **Theme mode** in Launcher Settings to reveal the **System** option. |
| **Switch to a plain wallpaper** | Hold **Daily wallpaper update** in Launcher Settings. |
| **Match app-list text alignment** | Hold **Alignment** in Launcher Settings to apply the current home alignment to app-list labels. |
| **Private Space settings** | On a compatible device with Private Space set up, hold its heading in the app list to open its settings. |

### 🕹️ Game controls

| Feature | How to use it |
| --- | --- |
| **Bolt Blocks save slots** | Hold **Start/Pause** to open the game options. There are two save slots with preview images, a load menu, and separate music and sound switches. |
| **Hold to repeat in Bolt Blocks** | Hold **Left**, **Right**, or **Down** to repeat that movement. Use **Drop** to send the piece straight to its landing position, or **Reset** to restart. |
| **Return to the handheld picker** | Use the handheld’s power or off button. |
| **Bolt Snake quick turns** | The direction buttons respond on touch-down and can queue two turns. Movement glides between cells when animations are enabled. |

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
