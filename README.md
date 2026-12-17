# Keyboard BLE（KMP）

Kotlin Multiplatform 蓝牙低功耗（BLE）键盘项目。

## 使用前提：需要配套的 BLE 转 USB HID 接收器

本应用**不是**把手机直接变成系统级蓝牙键盘，而是把手机当输入设备，通过 BLE 把按键报文透传给一只 **BLE 透传 USB HID dongle（接收器）**，由接收器以标准 USB HID 键盘/鼠标的身份把输入交给电脑。

```
手机 App ──BLE(GATT 透传，服务 0xFFE0 / 特征 0xFFE1)──► BLE→USB HID 接收器 ──USB HID──► 电脑
```

因此实际使用时：

- 接收器需插在目标电脑（或主机）的 USB 口上，电脑侧免驱，按标准 HID 设备识别；
- App 必须连上接收器才有意义，**没有接收器就无法操作任何电脑**；
- 接收器广播里带 `0xFFE0` 服务，设备名默认以 `XP_` 开头。BLE 模式下扫描只显示这类设备，避免列表里混入耳机、音箱等无关蓝牙设备；
- 需要连接电脑、电视等经典蓝牙主设备时，在「设置 → 控制与连接 → 连接方式」切到 **Classic HID**，此时取消 `XP_` 名称过滤；
- 支持的输入形态：键盘、触摸板/鼠标、游戏手柄、媒体遥控。

This app is not a system-level Bluetooth keyboard. It streams HID reports over BLE to a dedicated **BLE-to-USB-HID dongle** (bridge service `0xFFE0`, characteristic `0xFFE1`), and the dongle presents itself to the host as a standard USB HID keyboard/mouse. The dongle must be plugged into the target computer; without it the app cannot control anything. In BLE mode the scan list is limited to dongles whose name starts with `XP_`; switch to Classic HID in Settings → Connection to drop that filter.

## Android 经典蓝牙 HID 模式（无需接收器）

Android 端还支持另一条链路：把手机直接注册成**经典蓝牙 HID 外设**，与电脑、电视、车机等经典蓝牙主设备配对后直接发送按键，**不需要 USB 接收器**。这条链路只存在于 Android。

```
Android 手机（HID Device）──经典蓝牙 BR/EDR (BluetoothHidDevice)──► 电脑 / 电视 / 车机（HID Host）
```

实现要点：

- 通过系统 `BluetoothHidDevice` profile 注册一个复合 HID 描述符（键盘 + 鼠标 + 游戏手柄 + 媒体键），手机侧是 HID Device，对端是 HID Host；
- 打开方式：在「设置 → 控制与连接 → 连接方式」切到 **Classic HID**，此时扫描不再过滤 `XP_` 前缀，能看到电脑、电视等普通蓝牙设备；
- 配对/连接流程：先与目标设备在系统层面配对，再在 App 列表里点“连接”，成功后按键直接以系统 HID 报文发出，电脑侧免驱；
- Report ID 由系统蓝牙栈在 `sendReport` 时按报文长度挑选，App 只负责组包，与 BLE 链路的编码逻辑共用 `HidWireEncoder`；
- 与 BLE 模式互斥：同一时间只用一种连接方式，切回 BLE 模式后恢复只扫描 `XP_` 接收器；
- **iOS 不支持这条链路**：iOS 没有对外提供经典蓝牙 HID Device profile，App Store 分发的 iOS 端只能用 BLE + 接收器的方式工作。

Android additionally supports a second link that needs **no dongle**: the phone registers itself as a **classic Bluetooth HID device** (`BluetoothHidDevice`, keyboard + mouse + gamepad + media descriptor) and connects straight to a PC, TV or car head unit acting as HID host. Enable it via Settings → Connection → **Classic HID**; the `XP_` name filter is then dropped so ordinary Bluetooth hosts show up. Pair the target first, then connect from the app. This path is Android-only — iOS exposes no classic HID device profile, so the iOS build still requires the BLE dongle.

## 界面

键盘主界面（Android 实机，已连接接收器 `XP_E2285B`）：顶部为连接状态、修饰键状态、键盘布局与音效，下方整屏为键位区。

![键盘主界面](docs/images/keyboard-android.png)

空格键两侧的两颗键是鼠标按键：

| 键位 | 含义 |
|------|------|
| **ML** | Mouse Left，鼠标左键（单击 / 按住拖选） |
| **MR** | Mouse Right，鼠标右键（单击唤出上下文菜单） |

配合顶部的触摸板/鼠标模式使用，可以在不碰电脑的情况下完成点击与右键菜单操作。

The two keys beside the spacebar are mouse buttons: **ML** = Mouse Left (left click / click-and-drag), **MR** = Mouse Right (right click / context menu).

## 架构

```
sharedLogic/                  # 共享业务逻辑
  commonMain/ble/             # BleRepository、BleDeviceSelectionController、模型
  commonMain/hid/             # HidInputController、HidWireEncoder、KeyboardLayout
  androidMain/ble/            # Android BLE 扫描 + GATT
  iosMain/ble/                # IosBleRepository + IosBleSession + IosBleNativeHandler
  iosMain/                    # Swift CoreBluetooth 实现 IosBleNativeHandler

androidApp/                   # Compose UI → BleDeviceSelectionController
iosApp/iosApp/Ble/            # SwiftUI + BleManager(CoreBluetooth) → IosBleSession
```

### 平台分工

| 能力 | Android | iOS |
|------|---------|-----|
| BLE 状态/模型 | Kotlin `AndroidBleRepository` | Kotlin `IosBleRepository` |
| BLE 底层操作 | Kotlin GATT | Swift `BleManager`（桥接 `IosBleNativeHandler`） |
| 设备选择控制器 | `BleDeviceSelectionController` | **同上（共享）** |
| HID 状态机 | `HidInputController` | **同上（共享）** |
| 报文编码 | `HidWireEncoder` | **同上（共享）** |
| 键盘布局 | `KeyboardLayout` | **同上（共享）** |
| UI | Compose | SwiftUI（独立，只绑定共享状态） |

### iOS 数据流

```
SwiftUI
  → BleDeviceSelectionController（Kotlin）
    → IosBleRepository（Kotlin 状态流）
      ↔ BleManager（Swift CoreBluetooth）
```

## 运行

```bash
./gradlew :androidApp:assembleDebug   # Android
# iOS：Xcode 打开 iosApp（自动编译 SharedLogic.framework）
```

## 开发方式 / How it was built

本项目的代码主要由 AI 编程助手（大语言模型代码生成）完成。代码未经人工逐行审阅，仅在 Android 与 iOS 真机上做过实际使用层面的功能验证。使用前请自行评估风险，不建议用于对可靠性、安全性有严格要求的场景。

Most of the code in this project was written with an AI coding assistant. It has not been reviewed line by line by a human; it has only been validated functionally through real use on Android and iOS devices. Assess the risks yourself before using it, and avoid it for anything with strict reliability or security requirements.

## 许可 / License

本项目以 **GNU Affero General Public License v3.0（AGPL-3.0）** 发布，全文见 [`LICENSE`](LICENSE)。

本作品是 [Bluke](https://github.com/arnav-kr/Bluke)（作者 Arnav Kumar，AGPL-3.0）的衍生作品；来源、衍生范围与修改说明见 [`NOTICE`](NOTICE)。

- 重新分发二进制时，必须同时提供完整对应源码；源码地址：<https://github.com/btwang/keyboard>
- 修改后的分发必须保留同样的 AGPL-3.0 许可，不得附加更严格的条款
- 应用内「设置 → 关于 → 开源许可」内置了许可证全文，可离线查看
- 隐私政策见 [`PRIVACY.md`](PRIVACY.md)

This project is licensed under the GNU Affero General Public License v3.0.
It is a derivative work of [Bluke](https://github.com/arnav-kr/Bluke) by Arnav
Kumar; see [`NOTICE`](NOTICE) for provenance and the list of modifications.
