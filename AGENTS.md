# Scout for Android

A light, phone-first spinoff of the Scout desktop app (`../scout/gui`). Two jobs: a standalone coding agent on the
phone, and a remote for the Scout running on the user's PC. Kotlin and Jetpack Compose only, no native code of our own.

## Building

Never build, or download build tools, on the owner's PC. Everything compiles on GitHub Actions
(`.github/workflows/build.yml`: unit tests, lint, a debug APK as the `scout-debug-apk` artifact). There is no Gradle
wrapper in the repo; the workflow pins Gradle, and `gradle/libs.versions.toml` pins the rest. AGP 9 compiles Kotlin
itself, so there is no `kotlin-android` plugin, and the Compose plugin's version picks the Kotlin version.

Code written here has not been compiled until CI says so. After a push, read the run (`gh run watch`, `gh run view
--log-failed`) and fix what it reports before calling a change done.

## Pictures of the screens

`gh workflow run screenshots.yml` draws the real screens on an emulator (about 4 minutes) through the debug-only
`DemoActivity` (`app/src/debug`, made-up content from `AppState.demo`) and `scripts/screenshots.sh`. Download them with
`gh run download <id> -n screenshots`, look at every picture before using it (the emulator sometimes puts its own
dialogs on top), and copy them to `docs/screenshots/` for the README. A new screen or state gets a `screen` value in
`DemoActivity` and a `shot` line in the script. Use it to check UI changes, since nothing renders on the owner's PC.

## Dependencies

Kept few on purpose: Compose, `androidx.browser` (sign-in tab), coroutines. HTTP is `HttpURLConnection` and JSON is
`org.json`, both part of Android. `org.json` is only a stub in JVM unit tests, so code under test must not touch it
(that is why `Sse` is separate from `ScoutApi`).

## Layout

- `auth/`: browser sign-in (`SignIn`, PKCE in `Pkce`) and the encrypted token (`TokenStore`, Android Keystore).
- `api/`: ScoutCode's API (`ScoutApi`): model list, streamed chat through the relay with the site as fallback.
- `AppState`: the one state holder the screens draw from; lives as long as the process.
- `ui/`: Compose screens. Every string the user sees is in `res/values/strings.xml`.

## Design (the owner's direction)

- Round edges on everything: corners come from `Round` in `ui/Theme.kt` (12dp at the smallest); no square boxes.
- Idiot-proof. Assume a first-time user with one thumb:
  - Anything that loses work or can't be undone asks first, in plain words that say what will be lost.
  - No dead ends: every error says what happened and has a button for the next step (retry, sign in again).
  - Nothing can be pressed twice or in the wrong state: disable or swap the control (Send becomes Stop).
  - Every state has a screen: loading, empty, offline, failed. Never a blank page or a spinner with no words.
  - Touch targets at least 48dp. No gestures as the only way to do something.
- It should feel like a stable, clean Android app: system back, edge-to-edge and the keyboard all behave as Android
  users expect. Light on features rather than clever.

## The site's side

- Sign-in is client `scout-android` with the redirect `dev.scoutcode.android:/oauth` (`ANDROID_CLIENT_ID`,
  `ANDROID_REDIRECT` in `../scout/src/lib/oauth.ts`). The token is the same kind the desktop app gets
  (`scout-oauth-…`): desktop credit, the models approved for the desktop app.
- Streamed chats must send `x-scout-desktop-version`, or the site answers "Scout needs an update"
  (`../scout/src/lib/desktop-update.ts`).

## Plan

1. Sign-in and a plain chat with ScoutCode's models (written, CI builds it; not yet tried on a phone, and the site's side isn't deployed).
2. Agent loop and file tools: the app's own folder, and folders picked with Android's folder picker.
3. Shell: Android's own `sh`, then Termux when it is installed (its run-command service; projects in Termux's home).
4. Remote for the PC: needs a new protocol on the site and desktop, since ScoutMote only mirrors the PC's open chat.
5. Push notifications (Firebase), photos, Play Store closed test.
