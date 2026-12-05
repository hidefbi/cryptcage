# Building CryptCage from the source

These steps use the command line only: Git, the Android SDK tools, Gradle and adb. Android Studio is optional.

## What you need

- Git
- JDK 17. Other versions may fail with a "class file" or "source release" error.
- The Android SDK command-line tools.
- Internet access for the first build. Gradle 8.13 and the libraries are downloaded then.
- A phone with USB debugging on, or an emulator, if you want to install the app.

## Install the SDK parts (once)

Put the command-line tools in `$ANDROID_HOME/cmdline-tools/latest`. Then install what the project needs:

    sdkmanager --licenses
    sdkmanager "platform-tools" "platforms;android-36" "build-tools;36.0.0"

Where `ANDROID_HOME` is:

- macOS: `$HOME/Library/Android/sdk` (this is where Android Studio puts it too)
- Linux: `$HOME/Android/Sdk`

Add the variables to your shell profile, for example `~/.zshrc` on macOS:

    export ANDROID_HOME=$HOME/Library/Android/sdk
    export PATH=$PATH:$ANDROID_HOME/platform-tools

Open a new terminal after you change it.

## Get the source

    git clone https://github.com/hidefbi/cryptcage.git
    cd cryptcage

Gradle needs the SDK path in `local.properties`, in the project folder. That file is ignored by git. Write it once:

    echo "sdk.dir=$HOME/Library/Android/sdk" > local.properties

On Linux, use `$HOME/Android/Sdk` instead. Setting `ANDROID_HOME` also works, but only in terminals opened after you set it, so the file is the safer choice.

## Build and test

    ./gradlew testDebugUnitTest
    ./gradlew assembleDebug

The first run takes a while because Gradle downloads itself and the libraries. Later runs are much faster.

The debug APK is at `app/build/outputs/apk/debug/app-debug.apk`.

## Install on a phone

Connect the phone, allow USB debugging, and check that it shows up:

    adb devices

Then install the debug APK:

    adb install -r app/build/outputs/apk/debug/app-debug.apk

Or let Gradle do both steps:

    ./gradlew installDebug

Use `-r` to keep the data of an existing install. This only works when the signature matches the installed app.

## Signed release build

Create a keystore once and keep it safe. Losing it means existing installs can no longer be updated.

    keytool -genkeypair -v -keystore $HOME/cryptcage-release.jks \
        -alias cryptcage -keyalg RSA -keysize 4096 -validity 10000

Add these lines to ~/.gradle/gradle.properties (not to the project):

    CC_KEYSTORE=/full/path/to/cryptcage-release.jks
    CC_KEY_ALIAS=cryptcage
    CC_STORE_PASS=...
    CC_KEY_PASS=...

Then build:

    ./gradlew assembleRelease

The signed APK is app/build/outputs/apk/release/app-release.apk.

If the signing values are missing, the build still runs. The APK comes out unsigned, and Gradle prints a warning. To build unsigned on purpose and sign it by hand later, leave the keystore empty:

    ./gradlew assembleRelease -PCC_KEYSTORE=

The file is then app/build/outputs/apk/release/app-release-unsigned.apk. Sign it with `apksigner sign`, and check it with `apksigner verify --print-certs`. To make a release build without the signing values fail instead of warning, add `-PrequireSigning=true`.

## Warnings

- Databases are stored in the app's private storage. Uninstalling the app deletes them. Export every database first.
- The debug and release builds have different signatures. Installing one over the other fails until the app is uninstalled, which deletes the data.
- Databases from version 1.x, and the older NCP2 single-file format, are not read by this version. Keep a build that can read them if you still need them.

## Troubleshooting

- `Permission denied` when running `./gradlew`: run `chmod +x gradlew` once.
- `SDK location not found`: the `local.properties` file is missing or has the wrong path. Write it as shown in "Get the source".
- `Failed to find target with hash string 'android-36'`: install the platform with `sdkmanager "platforms;android-36"`.
- `Unsupported class file major version` or `invalid source release: 17`: your `java -version` is not JDK 17.
- `Could not resolve` or `Could not GET`: the build cannot reach the internet. Check the network or your proxy and try again.
- `No connected devices` from `installDebug`: run `adb devices` and check the phone.

## Checks before a release

    ./gradlew testDebugUnitTest
    ./gradlew lintDebug
    ./gradlew assembleRelease

`lintDebug` reports API problems, missing translations and manifest issues. Read its HTML report at
app/build/reports/lint-results-debug.html before publishing.

The GitHub workflow in `.github/workflows/build.yml` runs the unit tests, `assembleDebug` and `lintDebug` on every push and pull request. It does not build or sign the release APK.
