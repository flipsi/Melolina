# Melolina

A basic Android app that allows repeatedly picking the next song from a Spotify playlist without interrupting playback of the current, with a real simple UI.

Using the
[Spotify Android SDK](https://github.com/spotify/android-sdk) (App Remote).

See `specs.md` for the spec.

## Prerequisites

- JDK 17+ (21 works)
- Android SDK with `platforms;android-34`, `build-tools;34.0.0` and `platform-tools`
  (command-line tools are enough, Android Studio is not required)
- An Android phone with USB debugging enabled
- The Spotify app installed and logged in on the phone (Premium is needed for on-demand playback)

## One-time setup

1. **SDK location:** create `local.properties` (gitignored) with
   ```
   sdk.dir=/path/to/Android/Sdk
   ```
2. **Spotify SDK:** `app/libs/spotify-app-remote-release-0.8.0.aar` must exist. Download it from
   <https://github.com/spotify/android-sdk/releases> if it is missing.
3. **Spotify app registration** at <https://developer.spotify.com/dashboard>:
   - Redirect URI: `melolina://callback`
   - Package name: `com.melolina.app`
   - Add the SHA-1 fingerprint of every key you install with (debug and release, see below)
   - Put the Client ID into `SPOTIFY_CLIENT_ID` in `app/build.gradle.kts`

## Development install (debug build)

Signed with the auto-generated debug key.

```sh
# SHA-1 to register in the Spotify dashboard
keytool -list -v -keystore ~/.android/debug.keystore -alias androiddebugkey -storepass android | grep SHA1

adb devices              # the phone should be listed as "device"
./gradlew installDebug   # build and install
adb shell am start -n com.melolina.app/.MainActivity
```

## Release install (signed APK)

### Create a release keystore (once)

Keep the keystore outside the repo and back it up. Updates must be signed with the same key.

```sh
keytool -genkeypair -keystore ~/.android/melolina-release.jks -alias melolina \
  -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Melolina"
```

Add the signing details to `local.properties` (gitignored, never commit it):

```
release.storeFile=/home/you/.android/melolina-release.jks
release.storePassword=...
release.keyAlias=melolina
release.keyPassword=...
```

Register the release key's SHA-1 in the Spotify dashboard:

```sh
keytool -list -v -keystore ~/.android/melolina-release.jks -alias melolina | grep SHA1
```

### Build and install

```sh
./gradlew assembleRelease
# output: app/build/outputs/apk/release/app-release.apk

adb install app/build/outputs/apk/release/app-release.apk
```

Or copy the APK to the phone and open it (allow "install unknown apps" for your file manager).

**Switching between debug and release:** Android refuses to install over an app signed with a
different key. Uninstall first:

```sh
adb uninstall com.melolina.app
```

## Troubleshooting

- **"Connection failed" in the app:** check package name, redirect URI and SHA-1 in the Spotify
  dashboard, that Spotify is logged in on the phone, and that you approved the auth prompt.
- **`adb` not found:** it lives in `<sdk.dir>/platform-tools/`.
