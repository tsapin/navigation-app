# Speedometer

A simple Android app that shows your phone's current speed in large numbers, using GPS. Built for the Samsung Galaxy S22 series (Android 12 or newer).

## Features

- **Speed screen:** large, real-time speed with the unit below it. Shows "--" until GPS has a fix.
- **Trip screen:** distance and top speed since the app was started, elapsed time, and a Reset trip button (asks for confirmation).
- **Units:** km/h, mph, or knots. Distance follows the chosen unit (km, mi, or nautical miles).
- **Settings:** unit, GPS update rate (0.5 s, 1 s, 2 s, 5 s), and keep screen on.
- **Close (X) button:** on every screen, closes the app with one tap.

## Privacy and permissions

- Asks only for **precise location**, used to read speed from the GPS satellites.
- Two normal (install-time) permissions, **foreground service** and **foreground service location**, let GPS keep running while the screen is locked. No background-location permission.
- GPS keeps running after the app is closed, so speed is ready when you reopen it. Settings > Location > Stop GPS turns it off.
- If location is off when the app opens, the app asks you to turn it on.
- **No internet permission.** The app cannot send data anywhere.
- Stores only the chosen settings on the phone. No positions, routes or trip history are saved.
- No Google Play Services or third-party location libraries.

## Requirements

- Android 12 (API 31) or newer
- Android Studio or the Android SDK with JDK 17 to build

## Build

```powershell
.\gradlew.bat assembleDebug
```

The debug APK is written to `app\build\outputs\apk\debug\app-debug.apk`.

## Test and verify

```powershell
.\gradlew.bat check lintDebug
```

- **Unit tests** cover the trip maths and unit conversions.
- **Compose UI tests** run on the JVM with Robolectric; no phone or emulator needed.
- **Manifest security check** fails the build if the merged manifest gains a permission
  other than precise location and the two foreground-service permissions, a forbidden permission (such as INTERNET), or an exported
  component other than the launcher. It runs as part of `check`.
- **Lint** runs on the debug build.

## Install on a phone

1. Copy the APK to the phone (USB, Google Drive, or any file share).
2. Open it from the Files app and allow installs from that app.
3. Open Speedometer and allow location access.

Or, with USB debugging on, run:

```powershell
adb install -r app-debug.apk
```

## Notes

- GPS speed is approximate and is not a certified speedometer.
- GPS works best outdoors with a clear view of the sky.
- Release builds are not signed yet; use the debug APK for local installs.

## License

No license has been chosen yet.
