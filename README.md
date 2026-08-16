# Blind Launcher

An accessible Android home-screen launcher designed for blind and low-vision
users, inspired by the iOS home screen. It is a pure Android SDK + Kotlin
project with **zero external dependencies** (no AndroidX), so it builds quickly
and stays small.

## Features

- **Replacement home screen** — registers as `android.intent.category.HOME`.
- **Text-only pages** — every app is shown as a line of text (no icon
  grid). Apps are in install order (not alphabetical), 12 per page, so your
  layout stays stable and new apps land on the last page.
- **Page navigation** — "Previous page" and "Next page" buttons, plus a
  `Page 2 / 5` switcher. Every change is spoken: `Page 1/5` → next →
  `Page 2/5` → previous → `Page 1/5`.
- **Page announcements** — every page change is spoken as "Page 2 of 5".
- **Edit mode** — long-press an app (like the iOS "wiggle" mode). Tap an app
  in edit mode (or long-press any time) for actions: Open, Move to page,
  Remove from Home, App info, Uninstall.
- **Auto-indexing** — newly installed apps appear automatically on Home.
  Uninstalled apps are removed automatically. This is driven by a
  package-add/remove/change broadcast receiver, so it works even while the
  launcher is closed.
- **App Library** — a separate alphabetical list of *every* installed app.
  Apps "removed from Home" stay here and can be added back.
- **TalkBack support** — apps and the pages strip expose proper content
  descriptions and accessibility actions.

## Accessibility / TalkBack notes

- **Without TalkBack**: swipe down/up on the pages strip to flip pages.
- **With TalkBack**: focus the pages strip, then use the **Actions** menu
  (swipe up then right, or the "Actions" entry in the local context menu) and
  choose **Scroll forward** (next page) or **Scroll backward** (previous page).
  Double-tapping the strip speaks the current page. TalkBack also announces the
  page automatically after every change.
- Long-press in TalkBack is **double-tap and hold**.

## Build

1. Open this folder in **Android Studio** (the IDE bundles the JDK and Gradle;
   the Gradle wrapper config is included — if the `gradlew` files are missing,
   run `gradle wrapper --gradle-version 8.2` once).
2. Let Gradle sync.
3. Connect a device or start an emulator, then **Run**.

Requirements: Android Studio, JDK 17+ (Android Studio's bundled JBR works),
AGP 8.6.0 / Kotlin 1.9.24 / Gradle 8.7, `compileSdk 35`, `minSdk 26`
(Android 8.0+), `targetSdk 35`.

## Using it as your home screen

After installing, press the system **Home** button. Android will ask which
launcher to use; choose **Blind Launcher** and set it as "Always". You can
also go to **Settings → Apps → Default apps → Home app** to switch it.

## Notes

- The `QUERY_ALL_PACKAGES` permission is required for any launcher on Android
  11+ to enumerate all installed apps. This app is intended for personal use;
  Play Store distribution would need to justify this permission.
- Page layout and hidden-app state are persisted as JSON in SharedPreferences,
  so your arrangement survives restarts.
