# 上架材料（Google Play / App Store）

> 提交前必须先解决许可证问题（见 README 的 License 一节）。本文只覆盖文案、表单、素材与技术合规。

## 1. 基本信息

| 项 | Android / Play | iOS / App Store |
|---|---|---|
| 应用名 | 键盘 | 键盘（CFBundleDisplayName 已是「键盘」） |
| 包名 / Bundle ID | `com.xp.keyboard` | `com.xp.keyboard` |
| 版本 | `versionName 1.0` / `versionCode 1` | `MARKETING_VERSION 1.0` / `CURRENT_PROJECT_VERSION 1` |
| 分类 | 工具（Tools） | 工具（Utilities） |
| 价格 | 免费 | 免费 |
| 隐私政策 URL | 必填，见 §5 | 必填，见 §5 |

iOS 副标题（≤30 字符）：`手机变蓝牙键盘

## 2. 商店文案

### Android 短描述（≤80 字符）

> 把手机变成蓝牙键盘、触摸板、手柄和媒体遥控器，无需在电脑装任何软件。

### iOS 推广文本（≤170 字符）

> 手机即键盘。通过蓝牙 HID 直接给电脑、电视、平板打字，附带触摸板、手柄与媒体遥控，主机端零安装。

### 完整描述（两端通用，Play 限 4000 字符）

```
把手机变成一把蓝牙机械键盘。

无需在电脑、电视或平板上安装任何软件——手机以标准蓝牙 HID 设备身份与主机配对，系统自动识别为键盘、鼠标和手柄，即连即用。

■ 键盘
· 完整 QWERTY 布局，支持 Fn 媒体键、方向键与数字键区
· 可调键位尺寸、按键音方案与振动反馈
· 按键音可在键盘工具栏快速轮换

■ 触摸板
· 单指移动、双指滚动、点按拖拽、左右键
· 灵敏度可在设置中调节

■ 手柄
· 原生 / 安卓 / 网页 三种模式，适配 Windows、Linux、Android 与浏览器游戏
· 带摇杆、十字键与肩键的完整布局

■ 媒体遥控
· 播放/暂停、音量、上一曲/下一曲、快进快退
· 横屏演示式遥控面板，适合接电视或投影

■ 连接
· 自动扫描并在启动时重连上一次的设备
· 默认 BLE 模式，只显示指定前缀的接收器，避免误连
· 可切换到经典蓝牙 HID 模式，连接任意支持 HID Host 的设备

■ 说明
· 需要一台蓝牙键盘接收器（HID Host）配合使用
· iOS 端仅支持 BLE（HID over GATT），经典蓝牙 HID 仅限 Android
· 无广告、无账号、不联网，所有设置只保存在本机

开源项目，源码与更新记录见 GitHub。
```

### iOS 关键词（≤100 字符，逗号分隔）

```
蓝牙键盘,键盘,触摸板,鼠标,手柄,遥控器,HID,外设,打字,keyboard
```

## 3. 表单答案

### Google Play · 数据安全（Data safety）

| 问题 | 答案 |
|---|---|
| 是否收集或共享用户数据 | 否 |
| 数据传输是否加密 | 不适用（不传输） |
| 用户能否请求删除数据 | 不适用（无数据收集） |
| 是否有第三方 SDK 收集数据 | 无 |

### Google Play · 权限声明

- `ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION`：需填「权限声明表单」，选择用途 **「设备连接 / Bluetooth scanning」**，并说明仅用于 Android 11 及以下的蓝牙扫描、不用于定位（Manifest 已加 `neverForLocation` 与 `maxSdkVersion="30"`）。
- 其余权限（BLUETOOTH_*、VIBRATE）为普通权限，无需额外声明。

### Google Play · 内容分级问卷

所有问题选「否」（无暴力、无性内容、无脏话、无受控物质、无赌博、无用户生成内容、不分享位置、不涉及金融交易）。

### App Store · App 隐私（App Privacy）

选择 **“Data Not Collected”（不收集数据）**，其余问卷无需填写。

### App Store · 出口合规

`Info.plist` 已设 `ITSAppUsesNonExemptEncryption = false`（仅使用系统标准加密，不涉及自研加密）。

## 4. 审核备注（关键，直接决定能否过审）

### App Store · App Review Information → Notes（英文，可直接粘贴）

```
This app turns the phone into a standard Bluetooth HID keyboard/mouse/gamepad.

IMPORTANT FOR REVIEW: the app requires a Bluetooth HID host to be fully
exercised — a phone alone cannot show the keyboard working end to end.
The app pairs with a BLE HID host (a small Bluetooth receiver) and sends
standard HID reports to it; the host then types on a computer.

A 90-second screen recording is attached showing: app launch → Bluetooth
permission → automatic scan → connect to the receiver → typing "hello"
appearing on a Mac in TextEdit → touchpad cursor movement → gamepad test
in a browser game controller page.

The app works entirely offline. It contains no accounts, no analytics, no
ads, no network requests, and collects no user data.
```

### Google Play · 审核说明

同上内容的英文版 + 一句：`Test account: not required. No login.`

## 5. 隐私政策托管

Play 与 App Store 都要求一个**公开可访问**的 URL。

当前仓库是 Private，GitHub Pages 无法从私有仓库发布（需 Pro）。三个低成本方案，任选其一：

1. 新建一个 Public 仓库，只放 `PRIVACY.md`，开 Pages（推荐，最稳）；
2. 用 GitHub Gist 建公开 gist，填 gist raw 链接；
3. 放到你自己的域名/静态托管（Cloudflare Pages、Vercel 均可）。

拿到 URL 后同时填进 Play Console 与 App Store Connect。

## 6. 素材清单

| 素材 | Android / Play | iOS / App Store |
|---|---|---|
| 应用图标 | 512×512 PNG（32 位，无透明） | 1024×1024 PNG（无 alpha，已有） |
| 手机截图 | 至少 4 张，16:9 或 9:16，最短边 ≥320px | 6.9"（1320×2868）与 6.5"（1284×2778）各一组 |
| 平板截图 | 可选 | iPad 13" 一组（应用支持 iPad 时必填） |
| 特色图 | 1024×500 PNG/JPG | 无 |
| 宣传视频 | 可选（YouTube 链接） | 可选 |

建议截图顺序：① 键盘页（顶栏显示已连接设备名）② 蓝牙扫描列表 ③ 触摸板 ④ 手柄 ⑤ 设置›连接方式 ⑥ 媒体遥控。

## 7. 技术合规核对表

| 项 | 状态 |
|---|---|
| Play targetSdk | 36 ✅（新应用要求 35+） |
| Play minSdk | 24 ✅ |
| AAB 构建 | 待出包（`./gradlew :androidApp:bundleRelease`，需签名配置） |
| Play App Signing | 待开启 |
| iOS deployment target | 18.2 ⚠️ 建议降到 16.0 |
| iOS TEAM_ID | 空 ⚠️ 需填 |
| iOS 隐私清单 | ✅ 已加 `iosApp/iosApp/PrivacyInfo.xcprivacy`，已确认打包进 .app |
| 位置权限 `maxSdkVersion` | ✅ 已限 maxSdkVersion=30（仅 Android 11 及以下生效） |
| 隐私政策正文 | ✅ `PRIVACY.md`（中英双语） |
| 双端隐私政策 URL | 待托管到公开地址 |
| 许可证 | ❗未解决，提交前必须完成 |
