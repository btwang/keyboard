# Keyboard BLE (KMP)

[中文](README.md) | **English**

A Kotlin Multiplatform app that turns an Android or iOS phone into a wireless input device — keyboard, touchpad/mouse, gamepad and media remote — for controlling a PC, TV or car head unit. Business logic and UI are shared; each platform keeps a thin shell.

- **Two links**: BLE plus a dedicated USB HID dongle (both platforms); classic Bluetooth HID direct connection (Android only, no dongle needed)
- **Four input modes**: keyboard / touchpad / gamepad / multimedia
- **7 keyboard layouts**: Classic 75%, Standard 65%, HHKB 60%, Balanced 65%, Inline 75%, Compact 75%, Extended 65%
- **Keyboard themes**: built-in themes, plus one-click editable copies of any theme
- **Key sounds**: Cherry MX Browns/Blacks/Blues, Holy Pandas, Alpacas, Kailh Box Navies, Buckling Spring and more
- **Gamepad compatibility modes**: Native (Windows/Linux) / Android / Web — switch live, no reconnect
- **Bilingual UI**: Chinese and English, switchable in Settings; Chinese by default
- **Fine-grained toggles**: reconnect on launch, auto scan (single round), hide unnamed devices, show MAC addresses, dynamic color, dark and high-contrast themes, haptics, key sensitivity, screen orientation
- Built-in **BLE stress test** screen for throughput and Notify diagnostics

## Download

Android builds are published under [Releases](https://github.com/btwang/keyboard/releases/latest):

- Asset name `keyboard-android-1.0.apk` (about 10 MB, versionName 1.0 / versionCode 1)
- Direct link: <https://github.com/btwang/keyboard/releases/download/v1.0/keyboard-android-1.0.apk>
- Signed with a debug certificate, so the device must allow installing from unknown sources; the repository is currently private, so a signed-in GitHub account is required
- Requires Android 7.0 (API 24) or newer; the classic HID link additionally requires Android 9 (API 28) or newer

No iOS distribution is provided (AGPL conflicts with the App Store terms — see License), so the iOS app must be built and installed from source.

## Prerequisite: a BLE-to-USB-HID dongle

On the BLE link this app is **not** a system-level Bluetooth keyboard. It streams HID reports over BLE to a dedicated **BLE-to-USB-HID dongle**, which presents itself to the host as a standard USB HID keyboard/mouse.

```
Phone app ──BLE (GATT passthrough, service 0xFFE0 / characteristic 0xFFE1)──► BLE→USB HID dongle ──USB HID──► Computer
```

In practice:

- The dongle must be plugged into a USB port of the target computer; no driver is needed, the host sees a standard HID device;
- The app is only useful once it is connected to the dongle — **without a dongle it cannot control any computer**;
- Dongles advertise service `0xFFE0` and their names start with `XP_`. In BLE mode the scan list only shows such devices (iOS filters directly on the `0xFFE0` service), keeping headphones and speakers out of the list;
- Supported input modes: keyboard, touchpad/mouse, gamepad, media remote.

## The two connection modes

| | BLE + dongle | Classic Bluetooth HID |
|---|---|---|
| Platforms | Android, iOS | Android only |
| Dongle required | Yes (plugged into the host) | No |
| Peer device | Dongle (`XP_` prefix) | PC, TV, head unit — any HID host |
| Scan filter | Only `XP_` devices | No filter, ordinary Bluetooth devices listed |
| Typical use | Driver-free on a PC, cross-platform, low latency | Connect straight to a host without a dongle |
| Where to switch | Settings → Control & Connection → Connection mode | Same place (the two are mutually exclusive) |

### Android classic Bluetooth HID mode (no dongle)

On Android the phone registers itself as a **classic Bluetooth HID device** (`BluetoothHidDevice`, with a composite keyboard + mouse + gamepad + media descriptor) and sends key reports directly once paired with a host. Notes:

- Pair with the target at system level first, then tap “Connect” in the app; no driver is needed on the host;
- The report ID is chosen by the system Bluetooth stack inside `sendReport` based on report length; the app only packs reports, sharing `HidWireEncoder` with the BLE link;
- Mutually exclusive with BLE mode: only one link is active at a time, and switching back to BLE restores the `XP_`-only scan filter;
- Requires Android 9 (API 28) or newer;
- **iOS does not support this link**: the system exposes no classic HID device profile, so iOS can only use BLE plus a dongle.

## Screens

Keyboard main screen (Android device, connected to dongle `XP_E2285B`): connection state, modifier state, layout and sound shortcuts on top, the full key area below.

![Keyboard main screen](docs/images/keyboard-android.png)

The two keys flanking the spacebar are mouse buttons:

| Key | Meaning |
|------|------|
| **ML** | Mouse Left — left click / click-and-drag |
| **MR** | Mouse Right — right click / context menu |

Combined with the touchpad mode in the toolbar, you can click and open context menus without touching the computer.

## Quick start

Requirements:

| Item | Version |
|---|---|
| JDK | 21 (Gradle toolchain) |
| Android | compileSdk / targetSdk 36, minSdk 24 (classic HID needs API 28+) |
| iOS | Xcode 16+, deployment target iOS 18.2 |
| Toolchain | Gradle 9.1, AGP 9.0.1, Kotlin 2.4.0, Compose Multiplatform 1.11.1 |

```bash
# Android: build a debug APK
./gradlew :androidApp:assembleDebug
# Output: androidApp/build/outputs/apk/debug/androidApp-debug.apk
adb install -r androidApp/build/outputs/apk/debug/androidApp-debug.apk

# iOS: open iosApp/iosApp.xcodeproj in Xcode, pick a device and Run
# (the Kotlin frameworks for SharedLogic / SharedUI are built automatically)
```

The first launch shows a single Bluetooth permission page (Android 12 and below also needs location permission for BLE scanning); after granting it the keyboard screen opens directly.

## Project layout

| Path | Contents |
|---|---|
| `sharedLogic/` | Shared logic: BLE repositories and controllers, HID state machine and wire encoding, keyboard layouts, preference storage |
| `sharedUI/` | Compose Multiplatform UI shared by both platforms: main screen, four input modes, settings, themes and sounds |
| `androidApp/` | Android shell: `MainActivity`, Bluetooth permissions, icons and theme resources |
| `iosApp/` | iOS shell: SwiftUI host plus `AppDelegate`, bound to the shared state |
| `docs/` | Store listing copy (`STORE-LISTING.md`) and screenshot assets |
| `NOTICE` / `LICENSE` | Upstream provenance and the full AGPL-3.0 text |
| `PRIVACY.md` | Privacy policy (no collection, no uploads, no third-party SDKs) |

## Architecture

```
sharedLogic/
  commonMain/ble/     # repository interfaces, BleDeviceSelectionController, device and scan models
  commonMain/hid/     # HidInputController, HidWireEncoder, KeyboardLayout, report IDs
  androidMain/ble/    # AndroidBleScanner (LE + classic discovery), AndroidBleGattClient, AndroidClassicHidClient
  iosMain/ble/        # IosBleRepository + CoreBleNativeHandler (CoreBluetooth in pure Kotlin/Native)

sharedUI/
  commonMain/         # all screens and interactions (HomeScreen, input modes, settings, themes, sounds)
  androidMain/iosMain # thin platform helpers (system bars, orientation lock, URL opening, permissions)

androidApp/           # MainActivity + Compose entry point
iosApp/               # SwiftUI container + AppDelegate
```

### Platform split

| Capability | Android | iOS |
|------|---------|-----|
| BLE state/model | Kotlin `AndroidBleRepository` | Kotlin `IosBleRepository` |
| BLE transport | Kotlin GATT (`BluetoothGatt`) | Kotlin/Native CoreBluetooth (`CoreBleNativeHandler`) |
| Classic Bluetooth HID | `BluetoothHidDevice` | Not supported |
| Device selection controller | `BleDeviceSelectionController` | Shared |
| HID state machine / wire encoding | `HidInputController` / `HidWireEncoder` | Shared |
| Keyboard layouts | `KeyboardLayout` | Shared |
| UI | Compose Multiplatform | Compose Multiplatform |

### Data flow (BLE)

```
UI (Compose)
  → BleDeviceSelectionController (shared)
    → BleRepository (platform implementation)
      ↔ GATT / CoreBluetooth
        → dongle → USB HID → computer
```

## Settings at a glance

| Group | Main options |
|---|---|
| Language | 中文 / English |
| Look & feel | Dynamic color, palette style, dark theme, high contrast, haptics, key sounds |
| Keyboard | Input behaviour, layouts, themes, key sounds and sensitivity |
| Gamepad | Compatibility mode (Native / Android / Web) |
| Behaviour | Reconnect on launch, auto scan, hide unnamed devices, hide unlikely hosts, show MAC addresses, keep audio on this phone |
| Control & connection | Connection mode (BLE / Classic HID), BLE stress test, pairing repair |
| Help & troubleshooting | Pairing repair, gamepad setup, browser games, known limitations |
| About | Version, GitHub, issue tracker, changelog, open-source licenses, credits |

## FAQ

**The dongle does not appear in the scan list?**
Check that the dongle is plugged in and powered; a dongle serves only one host at a time, so disconnect it from any other phone or tablet first; on iOS make sure Bluetooth permission is granted.

**Connected, but the computer does not react?**
The host must recognise the dongle as an HID keyboard (check the system device list); some hosts need to be woken up or use a rear USB port.

**Can iOS connect to a computer over classic Bluetooth?**
No. iOS has no classic HID device profile, so it can only use BLE plus a dongle.

**Do I need to pair again with a new phone?**
No on the BLE link — just connect to the dongle. The classic HID link requires a one-time system pairing.

## Known limitations

- The BLE link depends entirely on the dongle; without one the app cannot control any host;
- The classic HID link requires Android 9+ and HID descriptor compatibility varies between hosts (switch the gamepad compatibility mode per host if needed);
- iOS background behaviour is limited by the system; after a long time in the background a rescan may be necessary;
- The code has not been reviewed line by line by a human — see “How it was built”.

## How it was built

Most of the code in this project was written with an AI coding assistant. It has not been reviewed line by line by a human; it has only been validated functionally through real use on Android and iOS devices. Assess the risks yourself before using it, and avoid it for anything with strict reliability or security requirements.

## Feedback and contributions

- Bug reports and feature requests: <https://github.com/btwang/keyboard/issues>
- Before submitting, make sure `./gradlew :androidApp:assembleDebug` passes and state the device model and OS version you tested.

## License

This project is licensed under the **GNU Affero General Public License v3.0 (AGPL-3.0)**; the full text is in [`LICENSE`](LICENSE).

It is a derivative work of [Bluke](https://github.com/arnav-kr/Bluke) by Arnav Kumar (AGPL-3.0); see [`NOTICE`](NOTICE) for provenance, the scope of the derivative work and the list of modifications.

- When redistributing binaries you must also provide the complete corresponding source code: <https://github.com/btwang/keyboard>
- Modified distributions must keep the same AGPL-3.0 license and may not add stricter terms
- The full license text is bundled in the app under Settings → About → Open-source licenses, readable offline
- Privacy policy: [`PRIVACY.md`](PRIVACY.md)
