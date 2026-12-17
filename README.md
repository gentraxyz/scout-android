# Scout for Android

Scout is a coding agent that runs on free AI models. This is its Android app: a lighter, phone-first take on the
[Scout desktop app](https://scoutcode.dev), written in Kotlin and Jetpack Compose.

It is being built to do two jobs:

- work on its own, as an agent that reads and edits files on the phone and runs commands;
- act as a remote for the Scout running on your PC, so you can start work, answer its questions and watch it from
  anywhere.

<p>
  <img src="docs/screenshots/sign-in.png" width="24%" alt="The sign-in screen: the name Scout and a Sign in with ScoutCode button">
  <img src="docs/screenshots/empty.png" width="24%" alt="A new chat: the model's name at the top and a prompt box at the bottom">
  <img src="docs/screenshots/working.png" width="24%" alt="An answer arriving: the Send button has become Stop">
  <img src="docs/screenshots/chat.png" width="24%" alt="A finished answer explaining a Python error">
</p>

The pictures are the app's real screens, drawn on an emulator by the
[Screenshots workflow](.github/workflows/screenshots.yml) with made-up chat content.

## Where it is today

The app is early. This much is written and builds:

- Sign in with a ScoutCode account in the browser. The sign-in is stored encrypted with a key that stays on the phone.
- Pick one of the models your account can use, free ones first.
- Chat with it. Answers stream in as they are written, and you can stop one part-way.

It has been drawn on an emulator but not yet used on a real phone, and signing in needs a change on scoutcode.dev
that isn't live yet. Chats are plain text and are not saved when the app closes.

## What comes next

1. The agent itself: tools to read, write and search files, in the app's own folder and in folders you pick, with
   chats saved on the phone.
2. Commands: Android's built-in shell, and [Termux](https://termux.dev) when you have it installed, for git, Node,
   Python and the rest.
3. The PC remote: see every chat on your PC, send prompts, and answer permission requests and questions.
4. Notifications when Scout needs you or finishes, and photos in chats.
5. A Play Store release.

## Try a build

Every push is built by GitHub Actions. To install the latest debug build, open the newest green run on the
[Actions tab](https://github.com/gentraxyz/scout-android/actions/workflows/build.yml), download the
`scout-debug-apk` artifact (GitHub asks you to sign in for that), unzip it and open the APK on your phone. It needs
Android 8 or later.

## Building

There is no Gradle wrapper in the repo. With Gradle 9.6 and JDK 17 installed:

```
gradle testDebugUnitTest lintDebug assembleDebug
```

That is the same command CI runs. Versions are pinned in [`gradle/libs.versions.toml`](gradle/libs.versions.toml).

To retake the pictures, run the Screenshots workflow from the Actions tab and download its `screenshots` artifact.

## How it is put together

| Folder | What is in it |
| --- | --- |
| `app/src/main/kotlin/.../auth` | Browser sign-in (OAuth with PKCE) and the encrypted token |
| `app/src/main/kotlin/.../api` | ScoutCode's API: the model list and streamed chat |
| `app/src/main/kotlin/.../ui` | The Compose screens and the theme |
| `app/src/debug` | A debug-only screen that shows made-up content for the pictures |

The app uses few libraries on purpose: Compose, the browser tab for signing in, and coroutines. Networking and JSON
are the ones that come with Android. [`AGENTS.md`](AGENTS.md) has the conventions for anyone, person or agent, working
on the code.
