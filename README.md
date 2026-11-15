# Android Arcade

A multi-module Android project (Kotlin, Gradle) that builds five separate APKs, one per game.

| Module | applicationId | Label | Status |
| --- | --- | --- | --- |
| `guessnumber` | `com.arcade.guessnumber` | Guess the Number | Full game |
| `tictactoe` | `com.arcade.tictactoe` | Tic-Tac-Toe | Stub |
| `memorymatch` | `com.arcade.memorymatch` | Memory Match | Stub |
| `snake` | `com.arcade.snake` | Snake | Stub |
| `whackamole` | `com.arcade.whackamole` | Whack-a-Mole | Stub |

## Toolchain

- Android Gradle Plugin 8.2.2
- Gradle 8.5
- Kotlin 1.9.22
- JDK 17
- compileSdk 34, targetSdk 34, minSdk 24
- No third-party dependencies (Android framework only)

## Prerequisites

- JDK 17 (Temurin recommended on Ubuntu 22.04)
- Android Studio or the Android command-line SDK with platform 34 installed

### Install JDK 17 on Ubuntu 22.04

```bash
sudo apt update
sudo apt install -y openjdk-17-jdk
java -version
```

## Generate the Gradle wrapper (required once)

The `gradle-wrapper.jar` binary is not committed. Generate it with a locally installed
Gradle 8.5:

```bash
# Install Gradle 8.5 if you do not have it
# (or use the Gradle bundled with Android Studio / SDKMAN)
gradle wrapper --gradle-version 8.5
```

After this, use `./gradlew` for all subsequent commands. CI does not need the wrapper
jar because it uses `gradle/actions/setup-gradle` with `gradle-version: 8.5`.

## Build all APKs locally

```bash
./gradlew assembleDebug
```

APKs are written to `<module>/build/outputs/apk/debug/`.

## Run the unit tests

```bash
./gradlew :guessnumber:testDebugUnitTest
```

## Run in Android Studio on Ubuntu 22.04

1. Open Android Studio, choose **Open**, and select the `android-arcade` directory.
2. Let Gradle sync finish (it will download AGP 8.2.2 / Kotlin 1.9.22 on first sync).
3. Enable **USB debugging** on your phone: *Settings > About phone* — tap *Build
   number* 7 times, then *Settings > System > Developer options > USB debugging*.
4. Plug the phone in via USB and accept the "Allow USB debugging?" prompt on the phone.
5. Select the `guessnumber` run configuration (or any of the five app modules) and press
   **Run**.

## Install an APK over adb

```bash
adb install -r guessnumber/build/outputs/apk/debug/guessnumber-debug.apk
```

`-r` reinstalls while keeping app data. Use `adb install path/to/app-debug.apk` for a
fresh install.

## Download APK artifacts from GitHub Actions

1. Push to `main` (or run the **Build APKs** workflow manually via *Actions > Build APKs >
   Run workflow*).
2. Open the completed run.
3. Scroll to **Artifacts** — there are five artifacts named `guessnumber`,
   `tictactoe`, `memorymatch`, `snake`, and `whackamole`.
4. Each artifact is a ZIP containing that module's `*-debug.apk`. Download, unzip, and
   `adb install` it.

## Create the GitHub repo and push

```bash
cd android-arcade
git init
git add .
git commit -m "Initial commit: multi-module Android Arcade (Guess the Number + 4 stubs)"
git branch -M main
git remote add origin https://github.com/<your-user>/android-arcade.git
git push -u origin main
```

Create the empty repository on GitHub first (no README/license), then run the commands
above with your own URL.

## Troubleshooting

### adb: "unauthorized"

The phone has not accepted the debugging authorization yet. Unplug and replug the USB
cable, watch the phone screen for the **Allow USB debugging?** dialog, and tap **Allow**
(consider "Always allow from this computer"). Then:

```bash
adb kill-server
adb start-server
adb devices
```

### adb: "no permissions" / "insufficient permissions for device"

The udev rules on Linux are blocking access. Add a udev rule for your vendor:

```bash
lsusb          # find the vendor id, e.g. 18d1
sudo tee /etc/udev/rules.d/51-android.rules >/dev/null <<'EOF'
SUBSYSTEM=="usb", ATTR{idVendor}=="18d1", MODE="0666", GROUP="plugdev"
EOF
sudo udevadm control --reload-rules
sudo udevadm trigger
adb kill-server && adb start-server
```

Alternatively run `adb` with `sudo` (not recommended long-term).

### Gradle: "java.lang.OutOfMemoryError: Java heap space"

The project sets `org.gradle.jvmargs=-Xmx2g`. If the machine is swapping, close other
apps, or lower to `-Xmx1536m` in `gradle.properties`. Do not raise it above available
RAM (8 GB machine).

### Gradle sync fails in Android Studio

- Ensure JDK 17 is selected: *File > Settings > Build, Execution, Deployment > Build Tools
  > Gradle > Gradle JDK*.
- Ensure the Android SDK platform 34 is installed via *SDK Manager*.
- Run `./gradlew --stop` and re-sync.
- If `gradle-wrapper.jar` is missing, run `gradle wrapper --gradle-version 8.5` first.

### "SDK location not found"

Create a `local.properties` file at the project root with:

```properties
sdk.dir=/home/<user>/Android/Sdk
```

Android Studio generates this automatically; only add it manually for CLI builds.

## Assumptions

- The five apps are independent (no shared library module); each owns its own resources.
- Stubs are intentionally minimal: a single Activity showing the game name and
  "Coming soon".
- The launcher icon is a vector drawable (works on API 24+); no adaptive/mipmap icons are
  provided, so on API 26+ the system wraps the vector automatically.
- Best score is stored per-app in `SharedPreferences` file `guess_prefs` (key
  `best_tries`); it lives in the Activity, not in `GameEngine`, because the engine is
  kept free of Android imports as required.
- The winning guess is shown as a green chip in the history (the spec lists orange/blue
  chips; green is used for the correct guess to match the win status color).