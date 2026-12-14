# PanafixedYourTerribleApp
Panasonic Image App is seriously the worst app I have ever used. It's slow, unreliable, and confusing to use. This is a full recreation of that app but actually good.

## Screenshots

| Home & Camera Status | Media Gallery (Dual SD) | Video Preview & Trim |
| :---: | :---: | :---: |
| <img src="assets/screenshots/home.png" width="230" alt="Home screen"> | <img src="assets/screenshots/gallery.png" width="230" alt="Media gallery"> | <img src="assets/screenshots/video-trim.png" width="230" alt="Video preview and trim"> |

| Target-Size Compression | Batch Transfers | Live View & Exposure HUD |
| :---: | :---: | :---: |
| <img src="assets/screenshots/compression.png" width="230" alt="Target-size compression presets"> | <img src="assets/screenshots/transfers.png" width="230" alt="Multiple files transferring"> | <img src="assets/screenshots/live-view.png" width="230" alt="Live View"> |

---

## Download & Install

Grab the latest build from [**GitHub Releases**](../../releases):

### Android (Android 11 / API 30+)
1. Download the `.apk` file from the latest release (`PanaFixed-*-android.apk` or `PanaFixed-*-android-debug.apk`).
2. Open the downloaded `.apk` on your phone and allow installation from your browser or file manager if prompted.

### iOS (iOS 15+, Unsigned IPA)
1. Download `PanaFixed-*-iOS-unsigned.ipa` from the latest release.
2. Sideload it onto your iPhone or iPad using [AltStore](https://altstore.io/), [SideStore](https://sidestore.io/), or TrollStore.

---

## Quick-Start Pairing

### Option 1: Bluetooth Wake + Auto Wi-Fi (Recommended)
1. On your Lumix camera, press **MENU/SET** → **Setup (Wrench)** → **Bluetooth** → set **Bluetooth** and **Remote Wakeup** to **ON**, then select **Bluetooth settings → Pairing**.
2. Open **PanaFixed** on your phone, tap **Pair by Bluetooth** (or open the in-app **First-time setup** walkthrough), and select your camera.
3. Confirm the pairing prompt on the camera LCD. Once paired, a single tap wakes the camera and joins its Wi-Fi automatically.

### Option 2: Wi-Fi / QR Code
1. On your camera, open **MENU/SET** → **Wi-Fi** → **Wi-Fi Function** → **New Connection** → **Remote Shooting & View**.
2. In **PanaFixed**, scan the QR code shown on the camera LCD (or connect to the camera's Wi-Fi network in your phone's settings and tap **Connect**).

> **Tip:** Want to explore the UI before pairing a camera? Open **Settings** (gear icon on the top right) and toggle **Demo Mode**.

---

<details>
<summary><strong>Technical Details, Architecture & Building from Source</strong></summary>

### Architecture & KMP Targets

PanaFixed is built with **Kotlin Multiplatform** and **Compose Multiplatform** (`composeApp/`), sharing UI, camera protocol, media indexing, transfer queue, and state management across platforms:

| Target | Entry Point | Notes |
|---|---|---|
| **Android** (`androidTarget`, JVM 17, minSdk 30, targetSdk 35, compileSdk 36) | `MainActivity.kt` | BLE GATT wake/handover, `WifiNetworkSpecifier` SoftAP binding, `CameraSessionForegroundService`, Media3 compression/trimming |
| **iOS** (`iosX64`, `iosArm64`, `iosSimulatorArm64`, iOS 15+) | `MainViewController.kt` + `iosApp/` | SwiftUI wrapper (`ContentView.swift`) hosting `MainViewControllerKt.MainViewController()`, packaged into `ComposeApp.xcframework` and an unsigned `.ipa` |
| **Desktop** (`jvm("desktop")`) | `Main.kt` | Compose Desktop app for local development, protocol testing, and Demo Mode |

### Lumix Protocol Notes

The shared protocol implementation in `composeApp/src/commonMain/kotlin/com/panafixed/gh5/protocol/` covers:
- **BLE GATT (`0x003A`)**: Manufacturer advertisement state decoding (awake, asleep, pairing, fast standby), client UUID registration, wake/Wi-Fi handover, encrypted SoftAP credential decoding, GPS & clock sync, and BLE remote shutter (`LumixBleProtocol.kt`).
- **Discovery & Control**: Multicast SSDP `MediaServer:1` discovery (`CameraDiscovery.kt`), UPnP `ContentDirectory:1` DIDL-Lite browsing with `RAW+JPEG` `.RW2`/`.JPG` pairing (`LumixXmlParsers.kt`), and prioritized `cam.cgi` command dispatching (`PriorityCgiDispatcher.kt`, `RealLumixCameraClient.kt`).
- **Live View & Streaming**: UDP Live View packet parsing with AF box, histogram, and stereo audio level extraction (`LumixUdpLiveViewParser.kt`) plus UDP video playback (`LumixUdpPlaybackParser.kt`).

### Repository Structure

```text
├── composeApp/           # Kotlin Multiplatform shared app, Android, Desktop, and iOS Kotlin code
├── iosApp/               # SwiftUI iOS host app, Info.plist, Assets.xcassets, and XcodeGen project.yml
├── assets/               # App icon and README screenshots
└── .github/workflows/    # CI (build.yml) and tagged Release (release.yml) workflows
```

### Building from Source

#### Prerequisites
- **JDK 17** (or JDK 21 with Gradle toolchain)
- **Android SDK** (platform 36 / build-tools for Android builds)
- **macOS + Xcode 15/16 + [XcodeGen](https://github.com/yonaskolb/XcodeGen)** (only for iOS `.ipa` / `XCFramework` builds)

#### Gradle Commands

```bash
# Run Android & Desktop unit tests
./gradlew :composeApp:testDebugUnitTest :composeApp:desktopTest

# Build Android Debug APK
./gradlew :composeApp:assembleDebug

# Build Android Release APK (unsigned unless signing properties/keystore are supplied)
./gradlew :composeApp:assembleRelease

# Run the Desktop Compose app
./gradlew :composeApp:run
```

#### iOS Build (macOS)

```bash
# Generate iosApp/iosApp.xcodeproj from iosApp/project.yml
cd iosApp && xcodegen generate && cd ..

# Build universal ComposeApp.xcframework
./gradlew :composeApp:assembleComposeAppReleaseXCFramework

# Build unsigned iOS app bundle & package .ipa
xcodebuild \
  -project iosApp/iosApp.xcodeproj \
  -scheme iosApp \
  -configuration Release \
  -sdk iphoneos \
  -destination 'generic/platform=iOS' \
  CODE_SIGNING_ALLOWED=NO \
  CODE_SIGNING_REQUIRED=NO \
  CODE_SIGN_IDENTITY="" \
  DEVELOPMENT_TEAM="" \
  -derivedDataPath build/ios \
  build

mkdir -p build/ipa/Payload
cp -R build/ios/Build/Products/Release-iphoneos/PanaFixed.app build/ipa/Payload/
(cd build/ipa && zip -r -y ../PanaFixed-iOS-unsigned.ipa Payload)
```

### Cutting a Release

Push a semantic version tag (`v*`, e.g., `git tag v0.1.0 && git push origin v0.1.0`) or run the **Release** workflow manually from GitHub Actions (`workflow_dispatch`).
- If repository secrets `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, and `ANDROID_KEY_PASSWORD` are configured, the Android job signs the release APK automatically. Otherwise, it attaches both the installable debug APK and the unsigned release APK.
- The iOS job builds and attaches `PanaFixed-<version>-iOS-unsigned.ipa` and `ComposeApp-<version>-XCFramework.zip`.

### Contributing

1. Fork the repository and create a feature branch.
2. Run `./gradlew :composeApp:testDebugUnitTest :composeApp:desktopTest` before opening a pull request.
3. Keep changes focused and ensure CI passes on both Android/Desktop and iOS.

</details>
