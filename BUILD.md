# Building CryptCage from the terminal

These steps use the Android command-line tools, Gradle and adb. Android Studio is not needed.

## Requirements

- JDK 17
- Android SDK command-line tools, with platform 36 (compileSdk is 36) and a recent build-tools. The release steps use its `apksigner` and `aapt2`.
- Gradle is not installed separately. The wrapper in the repo runs Gradle 8.13, and the Android Gradle Plugin is 8.13.2.
- A phone with USB debugging enabled, or an emulator, for installing

## Build and test

    export ANDROID_HOME=$HOME/Android/Sdk
    export PATH=$PATH:$ANDROID_HOME/platform-tools
    cd CryptCage
    echo "sdk.dir=$ANDROID_HOME" > local.properties
    ./gradlew testDebugUnitTest
    ./gradlew assembleDebug

The debug APK is written to app/build/outputs/apk/debug/app-debug.apk.

## Signed release build

Create a keystore once and keep it safe. Losing it means existing installs can no longer be updated.

    keytool -genkeypair -v -keystore $HOME/cryptcage-release.jks \
        -alias cryptcage -keyalg RSA -keysize 4096 -validity 10000

Add these lines to ~/.gradle/gradle.properties (not to the project):

    CC_KEYSTORE=/home/you/cryptcage-release.jks
    CC_KEY_ALIAS=cryptcage
    CC_STORE_PASS=...
    CC_KEY_PASS=...

Then build:

    ./gradlew assembleRelease

The signed APK is app/build/outputs/apk/release/app-release.apk.

If the signing values are missing, the build still runs. The APK comes out unsigned, and Gradle prints a warning. To build unsigned on purpose and sign it by hand later, leave the keystore empty:

    ./gradlew assembleRelease -PCC_KEYSTORE=

The file is then app/build/outputs/apk/release/app-release-unsigned.apk. Sign it with `apksigner sign`, and check it with `apksigner verify --print-certs`. To make a release build without the signing values fail instead of warning, add `-PrequireSigning=true`.

## Install

    adb devices
    adb install -r app/build/outputs/apk/release/app-release.apk

Use -r to keep the data of an existing install. This only works when the signature matches the installed app.

## Warnings

- Databases are stored in the app's private storage. Uninstalling the app deletes them. Export every database first.
- The debug and release builds have different signatures. Installing one over the other fails until the app is uninstalled, which deletes the data.
- Databases from version 1.x, and the older NCP2 single-file format, are not read by this version. Keep a build that can read them if you still need them.

## Checks before a release

    ./gradlew testDebugUnitTest
    ./gradlew lintDebug
    ./gradlew assembleRelease

`lintDebug` reports API problems, missing translations and manifest issues. Read its HTML report at
app/build/reports/lint-results-debug.html before publishing.

The GitHub workflow in `.github/workflows/build.yml` runs the unit tests, `assembleDebug` and `lintDebug` on every push and pull request. It does not build or sign the release APK.
