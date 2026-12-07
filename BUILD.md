# Building CryptCage

Command line only: Git, the Android SDK tools, Gradle and adb. Android Studio is optional.

## What you need

- Git
- JDK 17. Other versions can fail with a "class file" or "source release" error.
- Android SDK command-line tools.
- Internet for the first build. Gradle 8.13 and the libraries download then.
- A phone with USB debugging on, or an emulator, if you want to install.

## SDK parts (once)

Put the command-line tools in `$ANDROID_HOME/cmdline-tools/latest`, then install what the project needs:

    sdkmanager --licenses
    sdkmanager "platform-tools" "platforms;android-36" "build-tools;36.0.0"

`ANDROID_HOME` is:

- macOS: `$HOME/Library/Android/sdk` (Android Studio uses the same path)
- Linux: `$HOME/Android/Sdk`

Add it to your shell profile, like `~/.zshrc` on macOS:

    export ANDROID_HOME=$HOME/Library/Android/sdk
    export PATH=$PATH:$ANDROID_HOME/platform-tools

Open a new terminal after you change it.

## Get the source

    git clone https://github.com/hidefbi/cryptcage.git
    cd cryptcage

Gradle needs the SDK path in `local.properties`, in the project folder. Git ignores that file. Write it once:

    echo "sdk.dir=$HOME/Library/Android/sdk" > local.properties

On Linux, use `$HOME/Android/Sdk`. Setting `ANDROID_HOME` works too, but only in terminals opened after you set it, so the file is safer.

## Build and test

    ./gradlew testDebugUnitTest
    ./gradlew assembleDebug

The first run is slow because Gradle downloads itself and the libraries. Later runs are fast.

The debug APK is `app/build/outputs/apk/debug/app-debug.apk`.

## Install on a phone

Plug in the phone, allow USB debugging, and check it shows up:

    adb devices

Install the debug APK:

    adb install -r app/build/outputs/apk/debug/app-debug.apk

Or let Gradle do both steps:

    ./gradlew installDebug

`-r` keeps the data of an existing install. It only works when the signature matches.

## Signed release build

Make a keystore once and keep it safe. If you lose it, existing installs can't be updated.

    keytool -genkeypair -v -keystore $HOME/cryptcage-release.jks \
        -alias cryptcage -keyalg RSA -keysize 4096 -validity 10000

Add these to `~/.gradle/gradle.properties` (not the project):

    CC_KEYSTORE=/full/path/to/cryptcage-release.jks
    CC_KEY_ALIAS=cryptcage
    CC_STORE_PASS=...
    CC_KEY_PASS=...

Then build:

    ./gradlew assembleRelease

The signed APK is `app/build/outputs/apk/release/app-release.apk`.

With no signing values, the build still runs. The APK comes out unsigned and Gradle warns. To build unsigned on purpose and sign it later, leave the keystore empty:

    ./gradlew assembleRelease -PCC_KEYSTORE=

That gives `app/build/outputs/apk/release/app-release-unsigned.apk`. Sign it with `apksigner sign`, and check it with `apksigner verify --print-certs`. To make a missing signing value fail the build, add `-PrequireSigning=true`.

## Heads up

- Databases live in the app's private storage. Uninstalling deletes them, so export first.
- Debug and release builds have different signatures. Installing one over the other fails until you uninstall, which deletes the data.
- Vaults from 1.x and the old NCP2 format aren't read by this version.

## Troubleshooting

- `Permission denied` on `./gradlew`: run `chmod +x gradlew` once.
- `SDK location not found`: `local.properties` is missing or wrong. See "Get the source".
- `Failed to find target with hash string 'android-36'`: run `sdkmanager "platforms;android-36"`.
- `Unsupported class file major version` or `invalid source release: 17`: `java -version` isn't JDK 17.
- `Could not resolve` or `Could not GET`: no internet. Check your network or proxy.
- `No connected devices` from `installDebug`: run `adb devices` and check the phone.

## Before a release

    ./gradlew testDebugUnitTest
    ./gradlew lintDebug
    ./gradlew assembleRelease

Read the lint report at app/build/reports/lint-results-debug.html before you publish.

The GitHub workflow in `.github/workflows/build.yml` runs the unit tests, `assembleDebug` and `lintDebug` on each push and pull request. It doesn't build or sign the release APK.
