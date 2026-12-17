# 隐私政策 / Privacy Policy

**应用名称 / App**：键盘（Keyboard）
**开发者 / Developer**：xpwang
**联系方式 / Contact**：https://github.com/btwang/keyboard/issues
**生效日期 / Effective date**：2026-12-17

---

## 中文

### 一句话摘要

键盘不收集、不上传、不共享你的任何个人信息。所有设置只存在你自己的手机里。

### 1. 我们收集什么

**什么都不收集。** 本应用没有服务器、没有账号系统、没有统计分析、没有广告 SDK，也不含任何第三方数据采集组件。

### 2. 蓝牙权限用来做什么

本应用需要蓝牙权限，用途只有一个：把你正在配对的蓝牙键盘接收器（设备名以 `XP_` 开头，或在“经典蓝牙 HID”模式下你选择的其它接收器）找出来并建立连接，以便把你在手机上按下的按键发送给电脑、电视或平板。

- 扫描结果仅在应用界面内实时展示，不写入日志、不上传；
- 不读取、不存储其它蓝牙设备的名称、地址或配对记录；
- 应用不会在后台持续扫描，只在“蓝牙扫描”页面开启期间扫描。

### 3. 位置权限说明（仅 Android 12 及以下）

Android 11 及更早版本把“扫描蓝牙设备”归类为位置相关能力，因此系统要求声明位置权限才能扫描。**本应用不会获取、也不会使用你的实际地理位置**，扫描权限已声明 `neverForLocation`。系统升级到 Android 12 及以上后，此权限不再被使用。

### 4. 本地存储

应用在本机保存少量设置（界面语言、键盘布局、按键音方案、上次连接的设备名称与地址、手柄模式等）。这些数据保存在系统为本应用分配的私有目录中，卸载即删除，任何情况下都不会离开设备。

### 5. 网络

本应用不主动发起任何网络请求，不使用云服务，不上传日志或崩溃信息。

### 6. 权限明细

| 平台 | 权限 | 用途 |
|---|---|---|
| Android | `BLUETOOTH_SCAN` / `BLUETOOTH_CONNECT` / `BLUETOOTH_ADVERTISE` | 发现并连接蓝牙键盘接收器、以 HID 设备身份广播 |
| Android（≤12） | `ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION` | 系统对蓝牙扫描的强制要求，不用于定位 |
| Android | `VIBRATE` | 按键振动反馈 |
| iOS | 蓝牙（`NSBluetoothAlwaysUsageDescription`） | 发现并连接 BLE 接收器、作为 HID 外设广播 |

### 7. 儿童隐私

应用不收集任何人的数据，包括儿童。

### 8. 第三方组件

应用包含的开源库及其许可证可在应用内「设置 → 关于 → 开源许可」查看。这些库不进行数据采集。

### 9. 政策变更

若未来版本引入任何数据相关能力，本政策会先更新并在应用内提示。

### 10. 联系方式

对本政策有疑问，请在本项目的 GitHub Issues 提交：https://github.com/btwang/keyboard/issues

---

## English

### Summary in one sentence

Keyboard collects nothing, uploads nothing, shares nothing. All settings stay on your own device.

### 1. What we collect

**Nothing.** The app has no backend, no accounts, no analytics, no advertising SDKs, and no third-party data-collection components.

### 2. What the Bluetooth permission is for

Bluetooth access is used for exactly one purpose: discovering and connecting the Bluetooth keyboard receiver you are pairing with (devices named with the `XP_` prefix, or any other receiver you select in Classic HID mode), so the keys you press on the phone reach your computer, TV, or tablet.

- Scan results are shown only in the app UI. They are never logged or uploaded.
- Names, addresses, and pairing records of other Bluetooth devices are not read or stored.
- The app does not scan in the background; scanning runs only while the scan screen is open.

### 3. Location permission (Android 12 and below only)

Android 11 and earlier classify Bluetooth scanning as a location capability, so the system requires a location permission to scan. **The actual geographic location is never accessed or used**, and the scan permission is declared with `neverForLocation`. On Android 12 and above the permission is no longer used.

### 4. Local storage

The app stores a small amount of settings locally (UI language, keyboard layout, key-click profile, last connected device name and address, controller mode). These values live in the app's private directory, are removed on uninstall, and never leave the device.

### 5. Network

The app makes no network requests, uses no cloud services, and uploads no logs or crash reports.

### 6. Permission details

| Platform | Permission | Purpose |
|---|---|---|
| Android | `BLUETOOTH_SCAN` / `BLUETOOTH_CONNECT` / `BLUETOOTH_ADVERTISE` | Discover and connect the receiver; advertise as an HID device |
| Android (≤12) | `ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION` | Required by the OS for Bluetooth scanning; not used for location |
| Android | `VIBRATE` | Key-press haptics |
| iOS | Bluetooth usage description | Discover and connect BLE receivers; advertise as an HID peripheral |

### 7. Children's privacy

The app collects no data from anyone, including children.

### 8. Third-party components

Open-source libraries and their licenses are listed in-app under Settings → About → Licenses. None of them perform data collection.

### 9. Changes

If a future version introduces any data-related capability, this policy will be updated first and disclosed in the app.

### 10. Contact

Questions about this policy: open an issue at https://github.com/btwang/keyboard/issues
