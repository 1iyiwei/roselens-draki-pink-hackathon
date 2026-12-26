# Install and run

RoséLens is a native Android app (Kotlin, Jetpack Compose, CameraX). It is not on an
app store; build it from source and install it on your phone over USB.
To prepare a store release, see [publishing](publishing.md).

## What you need

- **A phone with Android 13 or later** (API 33). The vision filters use AGSL runtime
  shaders, which older versions do not have. An emulator starts, but its camera is a
  synthetic scene, so a real phone is much more useful.
- **JDK 17** and the **Android SDK** with platform 36. Installing
  [Android Studio](https://developer.android.com/studio) gives you both. The Gradle
  wrapper in the repository downloads the right Gradle version (8.14) on first run.
- **`adb`** (part of the SDK's platform tools) on your `PATH` for command-line installs.

Tell Gradle where the SDK is, either with the `ANDROID_HOME` environment variable or a
`local.properties` file in the repository root (Android Studio writes this for you):

```
sdk.dir=/Users/you/Library/Android/sdk
```

## Prepare the phone

1. Turn on developer options: *Settings → About phone*, tap *Build number* seven times.
2. Turn on *Settings → System → Developer options → USB debugging*.
3. Connect the phone by USB and accept the "Allow USB debugging?" prompt on it.
4. Check that the computer sees it:

```bash
adb devices
```

The phone should be listed with the state `device`.

## Build and install

From the repository root:

```bash
./gradlew :app:assembleDebug
```

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Then open **RoséLens** from the phone's app drawer and allow camera access. Or build,
install and launch in one step with Android Studio: open the repository folder, pick
your phone in the device menu, and press *Run*.

## Optional: AI naming

Tapping the camera image names the colour there. That works offline. With an API key
the app also asks a vision model for a lighting-corrected colour name, and adds an
**Object** mode that names the tapped thing and reads short text on it. Add the key to
`local.properties` (never committed):

```
ai.apiKey=...
ai.baseUrl=https://api.openai.com/v1
ai.model=gpt-4.1-mini
```

Only `ai.apiKey` is required; the other two are the defaults. Any OpenAI-compatible
endpoint works. If `ai.apiKey` is missing, the build uses the `OPENAI_API_KEY`
environment variable instead. Rebuild and reinstall after changing these.

AI naming is for debug builds only. The key is compiled into the debug APK, so do not
share one built with your own key. Release builds never contain a key and do not ask for
internet access, so they always name colours offline. When
the app has no key or no internet connection, it hides the Color / Object switch and
names colours offline only.

## Using the app

- **Normal / Simulate / Correct / Compare** (bottom panel): the plain camera, how a
  person with the chosen condition sees, a corrected view for that person, and a split
  view with a draggable divider.
- **Color vision** and **Focus** chips: pick one from each group, either, or neither.
  Tapping a selected chip clears it. Each has its own severity slider.
- **Photo / Video** and the round shutter save what is on screen, filters included, to
  *Pictures/RoseLens* or *Movies/RoseLens*.
- **Tap to name** (top left): tap anywhere on the camera image. *Color* or *Object*
  picks the question; *Voice* or *Mute* turns spoken answers on or off.
- The chosen conditions, all slider values, the divider position and *Voice* / *Mute* are
  remembered between launches. The app always opens in *Normal*. *Reset adjustments*
  returns the correction sliders to their defaults.
- **Hide** collapses the panel to show more of the camera view.

## Tests

Unit tests for the colour, focus and AI-request logic run on the computer:

```bash
./gradlew :core:test
```

GPU tests check that the shader on the phone matches the reference math. They need the
phone connected; see [Does the GPU match?](algorithms.md#does-the-gpu-match) for the
commands.

## Troubleshooting

- **`adb devices` shows `unauthorized`:** unlock the phone and accept the USB debugging
  prompt; if it does not appear, unplug and replug the cable.
- **`INSTALL_FAILED_UPDATE_INCOMPATIBLE`:** an APK signed with a different key is
  installed. Remove it with `adb uninstall com.dragoniac.roselens`, then install again.
- **Black camera view:** another app may be holding the camera; close it and reopen
  RoséLens.
- **"The AI service rejected the API key"** or **"out of credit"** on a tap: check the
  key and the account balance with your provider.
