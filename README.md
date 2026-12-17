# Keyboard BLE（KMP）

用 Kotlin Multiplatform 写的「手机变输入设备」App：把 Android / iOS 手机变成键盘、触控板、游戏手柄和多媒体遥控，用来操作电脑、电视、车机等主机。共享业务逻辑与 UI，双端各留一层薄壳。

- **两种链路**：BLE + 专用 USB HID 接收器（双端可用）；经典蓝牙 HID 直连（仅 Android，无需接收器）
- **四种输入形态**：键盘 / 触控板 / 手柄 / 多媒体
- **7 种键盘布局**：经典 75%、标准 65%、HHKB 60%、均衡 65%、直列 75%、紧凑 75%、扩展 65%
- **键盘主题**：内置主题 + 以任意主题为底生成可编辑副本
- **按键音**：Cherry MX Browns/Blacks/Blues、Holy Pandas、Alpacas、Kailh Box Navies、Buckling Spring 等
- **手柄兼容模式**：原生（Windows/Linux）/ 安卓 / 网页，切换即时生效、无需重连
- **中英双语**：设置内可随时切换，首启为中文
- **细节开关**：启动时重连、自动扫描（单轮）、隐藏无名设备、显示 MAC 地址、动态取色、深色与高对比、触感反馈、按键灵敏度、屏幕方向
- 内置 **BLE 压力测试**页，用于排查吞吐与 Notify 表现

## 下载

Android 安装包见 [Releases](https://github.com/btwang/keyboard/releases/latest)：

- 文件名 `keyboard-android-1.0.apk`（约 10 MB，versionName 1.0 / versionCode 1）
- 直链：<https://github.com/btwang/keyboard/releases/download/v1.0/keyboard-android-1.0.apk>
- debug 证书签名，安装时需在系统里允许「安装未知来源应用」；仓库目前为 private，需登录 GitHub 账号才能下载
- 需要 Android 7.0（API 24）及以上，经典 HID 链路另需 Android 9（API 28）及以上

iOS 端暂不提供分发包（AGPL 与 App Store 条款冲突，见「许可」一节），只能自行编译安装。

## 使用前提：需要配套的 BLE 转 USB HID 接收器

BLE 链路下，本应用**不是**把手机直接变成系统级蓝牙键盘，而是把手机当输入设备，通过 BLE 把按键报文透传给一只 **BLE 透传 USB HID dongle（接收器）**，由接收器以标准 USB HID 键盘/鼠标的身份把输入交给电脑。

```
手机 App ──BLE(GATT 透传，服务 0xFFE0 / 特征 0xFFE1)──► BLE→USB HID 接收器 ──USB HID──► 电脑
```

因此实际使用时：

- 接收器需插在目标电脑（或主机）的 USB 口上，电脑侧免驱，按标准 HID 设备识别；
- App 必须连上接收器才有意义，**没有接收器就无法操作任何电脑**；
- 接收器广播里带 `0xFFE0` 服务，设备名默认以 `XP_` 开头。BLE 模式下扫描只显示这类设备（iOS 端直接按 `0xFFE0` 服务过滤），避免列表里混入耳机、音箱等无关蓝牙设备；
- 支持的输入形态：键盘、触摸板/鼠标、游戏手柄、媒体遥控。

## 两种连接方式

| | BLE + 接收器 | 经典蓝牙 HID 直连 |
|---|---|---|
| 平台 | Android、iOS | 仅 Android |
| 是否需要接收器 | 需要（插在电脑 USB 口） | 不需要 |
| 对端设备 | 接收器（名称 `XP_` 开头） | 电脑、电视、车机等 HID Host |
| 扫描过滤 | 只显示 `XP_` 设备 | 不过滤，显示普通蓝牙设备 |
| 典型用途 | 电脑上免驱、跨平台、低延迟 | 没有接收器时直连主机 |
| 切换位置 | 设置 → 控制与连接 → 连接方式 | 同上（两者互斥） |

### Android 经典蓝牙 HID 模式（无需接收器）

Android 端把手机直接注册成**经典蓝牙 HID 外设**（`BluetoothHidDevice`，键盘 + 鼠标 + 游戏手柄 + 媒体键复合描述符），与主设备配对后直接发送按键。要点：

- 先与目标设备在系统层面配对，再在 App 列表里点“连接”，成功后电脑侧免驱；
- Report ID 由系统蓝牙栈在 `sendReport` 时按报文长度挑选，App 只负责组包，与 BLE 链路共用 `HidWireEncoder`；
- 与 BLE 模式互斥：同一时间只用一种连接方式，切回 BLE 后恢复只扫描 `XP_` 接收器；
- 需要 Android 9（API 28）及以上；
- **iOS 不支持这条链路**：系统未对外提供经典 HID Device profile，iOS 端只能用 BLE + 接收器。

## 界面

键盘主界面（Android 实机，已连接接收器 `XP_E2285B`）：顶部为连接状态、修饰键状态、键盘布局与音效入口，下方整屏为键位区。

![键盘主界面](docs/images/keyboard-android.png)

空格键两侧的两颗键是鼠标按键：

| 键位 | 含义 |
|------|------|
| **ML** | Mouse Left，鼠标左键（单击 / 按住拖选） |
| **MR** | Mouse Right，鼠标右键（单击唤出上下文菜单） |

配合顶部的触控板/鼠标模式，可以在不碰电脑的情况下完成点击与右键菜单操作。

## 快速开始

环境要求：

| 项 | 版本 |
|---|---|
| JDK | 21（Gradle toolchain） |
| Android | compileSdk / targetSdk 36，minSdk 24（经典 HID 需 API 28+） |
| iOS | Xcode 16+，部署目标 iOS 18.2 |
| 构建工具 | Gradle 9.1、AGP 9.0.1、Kotlin 2.4.0、Compose Multiplatform 1.11.1 |

```bash
# Android：编译 Debug 包
./gradlew :androidApp:assembleDebug
# 产物：androidApp/build/outputs/apk/debug/androidApp-debug.apk
adb install -r androidApp/build/outputs/apk/debug/androidApp-debug.apk

# iOS：用 Xcode 打开 iosApp/iosApp.xcodeproj，选真机后 Run
# （构建时会自动编译 SharedLogic / SharedUI 的 Kotlin framework）
```

首次启动是一页蓝牙授权页（Android 12 及以下还需位置权限用于 BLE 扫描），授权后直接进入键盘主界面。

## 目录结构

| 路径 | 内容 |
|---|---|
| `sharedLogic/` | 共享业务逻辑：BLE 仓库与控制器、HID 状态机与报文编码、键盘布局、偏好存储 |
| `sharedUI/` | Compose Multiplatform 双端共用 UI：主界面、四种输入模式、设置页、主题与音效 |
| `androidApp/` | Android 壳：`MainActivity`、蓝牙权限声明、图标与主题资源 |
| `iosApp/` | iOS 壳：SwiftUI 宿主 + `AppDelegate`，绑定共享状态 |
| `docs/` | 上架文案（`STORE-LISTING.md`）、截图资源 |
| `NOTICE` / `LICENSE` | 上游来源说明与 AGPL-3.0 全文 |
| `PRIVACY.md` | 隐私政策（不收集、不上传、无第三方 SDK） |

## 架构

```
sharedLogic/
  commonMain/ble/     # 仓库接口、BleDeviceSelectionController、设备与扫描模型
  commonMain/hid/     # HidInputController、HidWireEncoder、KeyboardLayout、Report ID
  androidMain/ble/    # AndroidBleScanner（LE + 经典发现）、AndroidBleGattClient、AndroidClassicHidClient
  iosMain/ble/        # IosBleRepository + CoreBleNativeHandler（纯 Kotlin/Native 的 CoreBluetooth）

sharedUI/
  commonMain/         # 全部界面与交互（HomeScreen、四种输入模式、设置、主题、音效）
  androidMain/iosMain # 平台薄封装（系统栏、方向锁定、URL 打开、权限）

androidApp/           # MainActivity + Compose 入口
iosApp/               # SwiftUI 容器 + AppDelegate
```

### 平台分工

| 能力 | Android | iOS |
|------|---------|-----|
| BLE 状态/模型 | Kotlin `AndroidBleRepository` | Kotlin `IosBleRepository` |
| BLE 底层操作 | Kotlin GATT（`BluetoothGatt`） | Kotlin/Native CoreBluetooth（`CoreBleNativeHandler`） |
| 经典蓝牙 HID | `BluetoothHidDevice` | 不支持 |
| 设备选择控制器 | `BleDeviceSelectionController` | 同上（共享） |
| HID 状态机 / 报文编码 | `HidInputController` / `HidWireEncoder` | 同上（共享） |
| 键盘布局 | `KeyboardLayout` | 同上（共享） |
| UI | Compose Multiplatform | Compose Multiplatform |

### 数据流（BLE）

```
UI（Compose）
  → BleDeviceSelectionController（共享）
    → BleRepository（平台实现）
      ↔ GATT / CoreBluetooth
        → 接收器 → USB HID → 电脑
```

## 设置项速查

| 分组 | 主要选项 |
|---|---|
| 界面语言 | 中文 / English |
| 外观与手感 | 动态取色、调色板样式、深色主题、高对比、触感反馈、按键音 |
| 键盘 | 输入行为、键盘布局、键盘主题、按键音与灵敏度 |
| 手柄 | 手柄兼容模式（原生 / 安卓 / 网页） |
| 行为 | 启动时重连、自动扫描、隐藏无名设备、隐藏不太可能的主机、显示 MAC 地址、音频保留在本机 |
| 控制与连接 | 连接方式（BLE / Classic HID）、BLE 压力测试、配对修复 |
| 帮助与排障 | 配对修复、手柄设置、浏览器游戏、已知限制 |
| 关于 | 版本、GitHub、问题反馈、更新日志、开源许可、引用项目 |

## 常见问题

**扫描不到接收器？**
确认接收器已插好并通电；接收器同一时间只服务一台主机，先用另一台手机/平板「断开」；iOS 端请确认蓝牙权限为「允许」。

**连上了但电脑没反应？**
接收器要在目标电脑上被识别为 HID 键盘（可在系统设备列表确认）；部分主机需要先唤醒或用后置 USB 口。

**iOS 能用经典蓝牙直连电脑吗？**
不能，iOS 没有经典 HID Device profile，只能走 BLE + 接收器。

**换了新手机需要重新配对吗？**
BLE 链路无需系统配对，连上接收器即可；经典 HID 链路需要在系统设置里先配对一次。

## 已知限制

- BLE 链路完全依赖接收器，没有接收器时 App 无法操作任何主机；
- 经典 HID 链路仅 Android 9+，且不同主机的 HID 描述符兼容性存在差异（手柄部分建议按主机切换兼容模式）；
- iOS 后台行为受系统限制，长时间后台后可能需要重新扫描；
- 代码未经人工逐行审阅，见下节「开发方式」。

## 开发方式 / How it was built

本项目的代码主要由 AI 编程助手（大语言模型代码生成）完成。代码未经人工逐行审阅，仅在 Android 与 iOS 真机上做过实际使用层面的功能验证。使用前请自行评估风险，不建议用于对可靠性、安全性有严格要求的场景。

Most of the code in this project was written with an AI coding assistant. It has not been reviewed line by line by a human; it has only been validated functionally through real use on Android and iOS devices. Assess the risks yourself before using it, and avoid it for anything with strict reliability or security requirements.

## 反馈与贡献

- 问题反馈、功能建议：<https://github.com/btwang/keyboard/issues>
- 提交前请确保 `./gradlew :androidApp:assembleDebug` 能通过，并说明测试的机型与系统版本。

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
