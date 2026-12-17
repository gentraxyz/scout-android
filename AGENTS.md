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

## Dependencies

Kept few on purpose: Compose, `androidx.browser` (sign-in tab), coroutines. HTTP is `HttpURLConnection` and JSON is
`org.json`, both part of Android. `org.json` is only a stub in JVM unit tests, so code under test must not touch it
(that is why `Sse` is separate from `ScoutApi`).

## Layout

- `auth/`: browser sign-in (`SignIn`, PKCE in `Pkce`) and the encrypted token (`TokenStore`, Android Keystore).
- `api/`: ScoutCode's API (`ScoutApi`): model list, streamed chat through the relay with the site as fallback.
- `AppState`: the one state holder the screens draw from; lives as long as the process.
- `ui/`: Compose screens. Every string the user sees is in `res/values/strings.xml`.

## The site's side

- Sign-in is client `scout-android` with the redirect `dev.scoutcode.android:/oauth` (`ANDROID_CLIENT_ID`,
  `ANDROID_REDIRECT` in `../scout/src/lib/oauth.ts`). The token is the same kind the desktop app gets
  (`scout-oauth-…`): desktop credit, the models approved for the desktop app.
- Streamed chats must send `x-scout-desktop-version`, or the site answers "Scout needs an update"
  (`../scout/src/lib/desktop-update.ts`).

## Plan

1. Sign-in and a plain chat with ScoutCode's models (done, unproven until CI and a phone say so).
2. Agent loop and file tools: the app's own folder, and folders picked with Android's folder picker.
3. Shell: Android's own `sh`, then Termux when it is installed (its run-command service; projects in Termux's home).
4. Remote for the PC: needs a new protocol on the site and desktop, since ScoutMote only mirrors the PC's open chat.
5. Push notifications (Firebase), photos, Play Store closed test.
