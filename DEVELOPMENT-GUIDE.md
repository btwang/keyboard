# 键盘（keyboard）KMP 开发指南

> 面向后续人工开发：先讲"这个项目能干什么"，再讲"代码怎么实现、坑在哪"，最后给"要改某个功能动哪些文件"。
> 依据：main 分支最新提交 `4a4e22c`（2026-12-17）源码通读 + `ble-benchmark-report.md` 实测数据。

---

## 1. 项目定位

**一句话**：把手机变成蓝牙键盘 / 触摸板 / 游戏手柄 / 多媒体遥控器，通过 BLE GATT 或经典蓝牙 HID 把 HID 报文发给电脑等 Host。

| 维度 | 事实 |
|---|---|
| 包名 / 应用名 | `com.xp.keyboard`，桌面显示名「键盘」（iOS `CFBundleDisplayName` 同为「键盘」） |
| 架构 | Kotlin Multiplatform：`sharedLogic`（协议与业务）+ `sharedUI`（Compose MP 全量 UI）+ `androidApp` / `iosApp` 薄壳 |
| Android 能力 | BLE GATT 透传（CH572 类 dongle）+ **经典蓝牙 HID Device**（手机自身当 HID 外设）双通道 |
| iOS 能力 | 仅 BLE GATT（iOS 不允许第三方 App 注册经典 HID Device） |
| UI | Android/iOS 共用同一套 Compose UI；iOS 用 `ComposeUIViewController` 包一层 SwiftUI |
| 语言 | 中文默认 + 英文，运行中可即时切换（`i18n/Localization.kt`） |
| 版本 | Kotlin 2.4.0 / AGP 9.0.1 / Gradle 9.1.0 / Compose MP 1.11.1 / material3 1.11.0-alpha07 / coroutines 1.10.2 |
| SDK | compileSdk 36 / minSdk 24 / targetSdk 36；iOS 部署目标 **18.2**；Apple 目标仅 `iosArm64` + `iosSimulatorArm64` |
| 规模 | Kotlin 源码约 1.7 万行（不含资源与构建产物） |

**不是**系统输入法/IME，也**不需要**"键盘扩展"；它是"外设模拟器"。

---

## 2. 模块与目录职责

```
keyboard/
├─ sharedLogic/                 # 无 UI 依赖，可单独测
│  ├─ commonMain/
│  │  ├─ ble/                   # BleRepository 接口、BleDeviceSelectionController、模型、UUID/常量
│  │  │  └─ model/ScanFilter.kt # 扫描名称过滤开关（BLE 只留 XP_ / 经典蓝牙不过滤）
│  │  ├─ hid/                   # 报文编码、发送器、队列、按键状态机、手柄状态、LED 解析
│  │  └─ prefs/                 # AppPreferences expect + PrefKeys
│  ├─ androidMain/ble/          # AndroidBleScanner / AndroidBleGattClient / AndroidClassicHidClient
│  └─ iosMain/ble/              # CoreBleNativeHandler（纯 K/N 调 CoreBluetooth）+ IosBleRepository
├─ sharedUI/                    # Compose Multiplatform，android/ios 各一份平台 actual
│  ├─ commonMain/i18n/          # Localization.kt：AppLanguage / LocaleState / t(zh, en)
│  ├─ commonMain/home/          # HomeScreen、Settings 全家族、Keyboard/Touchpad/Gamepad/Media 四大模式
│  │  ├─ OnboardingScreen.kt    # 首启仅蓝牙授权单页（授权后自动进入）
│  │  ├─ ConnectionModeScreen.kt# 设置 › 控制与连接 › 连接方式（BLE / 经典蓝牙 HID）
│  │  └─ BehaviorScreen.kt      # 设置 › 控制与连接 › 行为（重连 / 自动扫描 / 隐藏类开关）
│  ├─ commonMain/keyboard/      # KLE 布局解析、键帽绘制、主题目录、Fn 媒体映射
│  ├─ commonMain/sound,haptic/  # 按键音、振动（expect/actual）
│  └─ commonMain/composeResources/files/audio/  # ⚠ 目前未被引用（见 §7）
├─ androidApp/                  # MainActivity、权限门、Manifest、图标资源、assets/audio
├─ iosApp/                      # SwiftUI 壳 + AppDelegate 方向锁 + audio_flat + AppIcon
└─ release-output/              # 已构建的 apk / app.zip（被 .gitignore 忽略）
```

### 依赖方向（重要）
`androidApp` → `sharedUI` → `sharedLogic`（`sharedUI` 用 `api(projects.sharedLogic)`，App 只依赖 sharedUI 也能拿到 Logic）。
iOS 侧 `SharedUI` 是 **static framework**，`Config.xcconfig` 只 `-framework SharedUI`，无需再链 SharedLogic。

---

## 3. 软件功能清单（用户视角）

### 3.1 连接方式与扫描
- **连接方式**（设置 › 控制与连接 › 连接方式）：
  - `BLE`（默认）：只扫描并显示 `XP_` 前缀外设（`TARGET_DEVICE_NAME_PREFIX = "XP_"`，`isTargetDeviceName()` 大小写不敏感 + `trim`）。
  - `经典蓝牙 HID`：取消名称过滤，可扫到并连接电脑、电视等经典/双模主设备（Android 9+ 才有 `BluetoothHidDevice`；iOS 没有系统级经典 HID，选它等于"取消过滤"）。
  - 持久化 `connect_mode`，启动时 `ScanFilter.setRestrict(...)` 同步；设置首页该条目副标题实时显示当前模式。
- **扫描**：Android 上 LE + 经典 `startDiscovery` 并行；iOS 只有 BLE。默认窗口 `DEFAULT_SCAN_DURATION_MS = 10s`，结束停在「准备扫描」。
- **自动扫描**（设置 › 控制与连接 › 行为 › 自动扫描，默认开）：进入设备页**只自动扫一轮**，扫完不循环补扫；关掉后进页面不发扫描，需手动点「扫描」。
- **列表**：`已发现设备` 按**首次发现顺序追加**，不按 RSSI 排序（同一条目原地更新 RSSI），避免扫描时上下跳动；当前活动连接的设备只出现在「当前连接」。
- **已配对**：Android 读系统 `bondedDevices`（只读）；iOS 自己存 `bonded_device_ids/names`，支持左滑删除。BLE 模式下同样受 `XP_` 过滤。
- **启动自动连接**：记住最后连接的设备 id/name，蓝牙就绪后直接连并自动进键盘页；「启动时重连」开关控制。
- **键盘页断线**：60s 自动重连窗口，单次尝试 35s 兜底，退避 1s/2s/4s，超窗转手动「重新连接」。
- **主动断开**：先补发 4 个清零帧（8B 键盘 / 4B 鼠标 / 2B consumer / 14B 手柄中立）→ `disconnect` → 回调里 `close()`，状态回 `Idle`，并清空 `connectionTargetId` 防止立刻被自动重连抓回；外设随后恢复广播，可被别的 Host 重新发现。
- **未连接态**：键盘页顶栏设备位显示「未连接」（不再显示「预览」）。

### 3.2 四种输入模式（横屏）
| 模式 | 能力 |
|---|---|
| Keyboard | 7 种物理几何（75%/65%/60% 等）+ 6 种字符布局（QWERTY/AZERTY/QWERTZ/Dvorak/Colemak/ЙЦУКЕН）；修饰键；6 键无冲；Caps/Num/Scroll/FN 指示灯；键盘面滑动可当鼠标；Shift+空格循环切布局；Fn 层映射媒体键 |
| Touchpad | 单指移动、轻点/拖拽（tap-drag）、双指滚动、Clickpad / 2 键 / 3 键模式、左右修饰键栏、NumLock LED 网格、速度/滚动灵敏度分档 |
| Gamepad | Xbox Series / PS5 两套外观；19 键 + 5 轴（X/Y/Z/Rx/Rz）+ Hat；D-pad 三种输出模式（Native Hat / Android 键位 / Web 宏键） |
| Multimedia | Consumer 媒体键（静音/音量/上下曲/播放暂停）+ 键盘导航键 + Android 音量键劫持控制 Host 音量 |

> 顶栏三个指示灯 `CAPS / NUM / FN`：点击先本地翻灯（手感即时），再发对应按键脉冲给 Host；`NUM` 发的是 Num Lock（usage `0x53`），`FN` 是"Fn 锁定"，决定 Fn 层是否常驻。

### 3.3 首启流程
- 只有一个授权页（`OnboardingScreen`）：标题「需要以下权限」+ 蓝牙说明 + 「授予权限」。
- Android 12+ 申请 `BLUETOOTH_SCAN/CONNECT/ADVERTISE`，12 以下 `ACCESS_FINE_LOCATION`；iOS 读 `CBManager.authorization`。
- 授权成功 → `LaunchedEffect` 延迟 300ms 自动 `finish()` 进键盘页，**不再需要点「继续」**；只有未授权时才显示「授予权限」按钮。

### 3.4 个性化
- 外观：强调色、动态取色、深色模式（浅/深/跟随系统）、High Contrast、Monochrome/Vibrant 调色。
- 键盘：10 套内置主题（Olivia/Dracula/Cafe/HHKB/Model M/Mizu/Laser/Oblivion/9009/8008），支持自定义主题（`custom:xxx`）。
- 音效：12 种轴体 + 空格/回车/退格专用样本 + Random 变体；振动按键/触摸板/手柄分别可关。
- 语言：设置首页顶部「语言」组，中文 / English 分段按钮，点击即时全量切换并落盘 `app_language`。

### 3.5 品牌与图标
- 应用名：`androidApp/src/main/res/values/strings.xml` 的 `app_name=键盘`；`iosApp/iosApp/Info.plist` 的 `CFBundleDisplayName=键盘`。
- Android adaptive icon：`mipmap-anydpi-v26/ic_launcher{,_round}.xml` → background `@color/ic_launcher_bg`（`#FF1B1C21`）+ foreground `@mipmap/ic_launcher_foreground`（深色圆角卡片占 70%，四周留白）+ monochrome `@drawable/ic_launcher_monochrome`；各 dpi 另有位图 fallback。
  - 三星桌面会忽略自适应背景层强制白底，所以"深色卡片 + 留白"画在前景层里绕过。
- iOS：`AppIcon.appiconset/AppIcon-1024.png`，1024 画布 `#1B1C21` 铺底 + 原始构图等比缩到键帽约 62%，与安卓实机观感一致。

### 3.6 开发者功能
- `is_developer_mode` 打开后出现 Developer options：BLE Stress Test、Developer Logs、Mock 首页错误态/更新弹窗/手柄引导。
- BLE 压测：确定性映射（2B/4B/8B 固定内容核对 Host 端点）→ 无应答高速 → 2B 稳态低速；p50/p95/p99 输出到 `BLE_BENCH`。
- Android 额外广播入口：`am broadcast -a com.xp.keyboard.BENCH`。

---

## 4. 关键数据流

### 4.1 启动 → 连接
```
MainActivity / ComposeUIViewController
  → OnboardingScreen（权限页；已授权则直接 finish）
  → createAndroidDeviceSelectionController(context) | BleControllerFactory.createDeviceSelectionController(null)
      → AndroidBleRepository(Scanner + GattClient + ClassicClient) | IosBleRepository(CoreBleNativeHandler)
      → BleDeviceSelectionController（combine 6 条 StateFlow → BleSelectionUiState）
  → HomeScreen：读取 app_language / connect_mode / auto_scan / last_device_* 后进键盘页或设备页
```
`BleDeviceSelectionController` 的 `combine` 里第 5 个 flow 是 `ScanFilter.restrictToTargetPrefix`，`devices` / `bondedDevices` 都过 `passesScanFilter()`。

### 4.2 连接后的输入链路
```
UI(Compose) onKeyPressChange(usage, pressed)
  → HidInputController（修饰键计数 / 6 键无冲 / 媒体键栈 / 手柄状态）
    → HidReportBuilder（组 8B 键盘、4B 鼠标、14B 手柄）
      → HidReportSender → HidWireEncoder（按 HidWireFormat）
        → BleRepository.sendData(bytes)
          → Android: AndroidBleGattClient / AndroidClassicHidClient
          → iOS: CoreBleNativeHandler → CBPeripheral.writeValue
```

### 4.3 Host → 手机（LED 回报）
```
Notify / InterruptData / onSetReport
  → HidLedReport.parse(1B 或 [0x01, led])
  → BleRepository.lockState → UI Caps/Num/Scroll 灯
```
> UI 点击锁键先本地翻灯再发脉冲，不等 Host 回送，避免手感延迟。

---

## 5. HID 协议层（最需要吃透的部分）

### 5.1 报文格式
| 类型 | 长度 | 布局 |
|---|---|---|
| 键盘 | 8B | `[Modifier, 0x00, Key1..Key6]` |
| 鼠标 | 4B | `[Buttons, dx, dy, wheel]`（限幅 ±127） |
| Consumer | 2B | `[Usage(16bit 低字节), 高字节]`，如 `0xCD 00` = 播放暂停 |
| 手柄 | 14B | `3B` 19 键位图 + `1B` 低 4bit Hat(0..7，中立 0x0F) + `10B` 5 个 16bit 轴（中位 32768） |

### 5.2 三种编码策略 `HidWireFormat`
- `BOOT_RAW`（默认，CH572 类透传固件）：2B 键盘 payload 展开成 8B；鼠标 4B 原样；遥控 2B 原样。
- `WITH_REPORT_ID`：首字节拼 Report ID（部分 BLE HID 固件要求）。
- `BTREMOTE_COMPAT`：完全透传。

> Fn 层媒体键（F1=Mute、F2=Vol−、F3=Vol+、F4=Prev、F5=Play、F6=Next、F7=Dim、F8=Bright、F12=Sleep）走 2B consumer 帧。经典 HID 通道有独立 Consumer report，天然可用；BLE 通道取决于接收器固件是否透传 2B 遥控帧。

### 5.3 Report ID 的两套编号（**易踩坑**）
| 用途 | `HidReportId`（共享模型，BtRemote 遗留） | `ClassicHidDescriptor` / Android 经典客户端 |
|---|---|---|
| 键盘 | 1 | 1 |
| 遥控/Consumer | **2** | **4** |
| 鼠标 | **3** | **2** |
| 手柄 | —（按 14B 长度识别） | 3 |

经典客户端**按报文长度路由 Report ID**（8→1、4→2、14→3、2→4）；若切到 `WITH_REPORT_ID` 或新增 Report，**必须按描述符的 1/2/3/4 编号**，不能沿用 `HidReportId` 常量。

### 5.4 队列策略 `HidOutboundQueue`
- 三条队列：`priority`（失败重放插队）、`keyboard`、鼠标累加器。
- 键盘帧是"完整状态"：只有"新帧覆盖旧帧全部按键"时才可合并；按下/松开都不可丢。
- 媒体键是单次用法，2B 帧之间**不互相覆盖**。
- 鼠标只累加位移；**按键变化时先把已积累位移 drain 成独立帧**，否则点击会被并进一帧丢掉。
- 手柄默认只留最新一帧；按键/帽子变化必须保留上一帧。
- 上限 `MAX_QUEUED_REPORTS = 32`；溢出时只丢"未发出的按下"，绝不动清除帧。

### 5.5 按键状态机 `HidInputController`
- 修饰键用**位 + 引用计数**；普通键用**引用计数 + 6 键上限 + 溢出 FIFO**。
- `releaseAllHeldInput()` 在 `ON_STOP` 调用；`releaseKeyboard()` 在离开键盘/触摸板时调用——**防"键粘住"的关键**。
- 媒体键用栈：`pressRemote` 可多源按住，`releaseRemote(cmd)` 只弹对应那一条。

### 5.6 鼠标键（ML/MR）与长按语义
- 鼠标报文是**无状态增量帧**，`Buttons` 位掩码（`0x01` 左、`0x02` 右、`0x04` 中），**每帧都要带当前按住位**，全松开才是 `00 00 00 00`。
- `KeyboardModeContent` 用 `mouseButtonsHeld` 保存位掩码，`onMouseMove` 位移帧必须带上它。
- 鼠标键用本地专用键码 `KEY_MOUSE_LEFT = 0xF001` / `KEY_MOUSE_RIGHT = 0xF002`（同 `KEY_FN = 0x100`），**必须在进 HID 之前 return**，否则 `toByte()` 会截成 `0x01`（ErrorRollOver）。
- `releaseKeyboard()` 末尾补发 `sendMouseReport(0,0,0)`：离页、断线、`ON_STOP` 都不能让 Host 卡住左键。

---

## 6. 平台实现要点与已知坑

### 6.1 Android BLE GATT（`AndroidBleGattClient`）
1. **连接前先静 600ms**：扫描刚停就 `connectGatt` 在部分机型直接回 133。
2. **10s 连接看门狗 × 3 次**，退避 `500ms × attempt`；可重试状态码 `{8, 19, 22, 133}`；物理连上后立即撤掉看门狗。
3. **不请求 MTU**：HID 最大 8B，默认 23 够用。
4. **特征选择**：优先锁 `ffe0/ffe1`，否则"第一个可写 + 同服务第一个可通知"；有通知特征时**必须等 CCCD 写完**才 `Connected`。
5. **写类型**：属性含 `WRITE_NO_RESPONSE` 就用无应答写（有应答写会把键鼠卡成一顿一顿）。
6. **无应答写没有回调**：靠 `paceRunnable`（8ms）推进；有应答写用 200ms 超时兜底，两条路径**不能都推进**。
7. **失败重试**：清除帧可重试 24 次，普通帧 8 次；普通帧最终失败要补发一帧全 0。
8. **连接参数**：CH572 会把 interval 拉到 ~120ms；"连接建立"和"空闲 250ms 后恢复写入"时请求 `CONNECTION_PRIORITY_HIGH`，2s 节流。**不要周期性 request**（`reprioritizeRunnable` 已是死代码）。
9. **断开前主动清场**：写 8B/4B/2B/14B 四个全 0 帧，再 `disconnect` → `close()`。
10. 双通道合并：`activeTransport` 保证同一时刻只有一条通道能写 `connectionState`。

### 6.2 Android 经典 HID（`AndroidClassicHidClient`）
1. 流程强序：`getProfileProxy(HID_DEVICE)` → `registerApp(复合描述符)` → **先配对** → `connect` → 发数据。
2. **未加密链路 macOS 会注册设备但不产生输入**——`ensureBonded()` 必需，别为省弹窗跳过。
3. `registerApp` 对残留 SDP 会同步返回 false：先 `unregisterApp`，最多 4 次、间隔 400ms。
4. 一次注册暴露 4 类设备（键盘/鼠标/手柄/Consumer），描述符在 `ClassicHidDescriptor.kt`。
5. `onSetReport` 必须回 `reportError(..., ERROR_RSP_SUCCESS)`。
6. 可选"音频留在手机"：连上后对同一 Host 断 A2DP/Headset 共 3 次（反射调 `disconnect`，best-effort）。
7. 需要 `BLUETOOTH_ADVERTISE`，否则 `registerApp` 被系统拒绝。

### 6.3 iOS CoreBluetooth（`CoreBleNativeHandler`）
1. **必须尽早创建 `CBCentralManager`**，否则 `isBluetoothEnabled=false` 让扫描按钮永远被拦；未 PoweredOn 时把请求存 `pendingScanDurationMs`。
2. 蓝牙状态用 **1s NSTimer 轮询 + `UIApplicationDidBecomeActive` 刷新**；进后台停轮询。
3. 自动重连时外设可能不在扫描缓存：`retrievePeripheralsWithIdentifiers(NSUUID(id))` 找回。
4. **服务发现懒加载**：`service.characteristics()` 可能为 nil，需要补 `discoverCharacteristics`；`ffe1` 优先。
5. 无应答写看 `peripheral.canSendWriteWithoutResponse` 并在 `peripheralIsReadyToSendWriteWithoutResponse` 续发。
6. 有应答写 200ms 超时 → `staleWrite` 再延迟 200ms 清障。
7. 鼠标节流：4ms 重试 / 15ms 攒批 / 24ms settle；键盘不等待。
8. 断开：先把 4 个清除帧**逐帧串行写完**（`DISCONNECT_RELEASE_MS = 500`）再 `cancelPeripheralConnection`。
9. 连接看门狗用单调递增 `connectWatchToken`，比 `removeCallbacks` 可靠。
10. `CBPeripheral.identifier.UUIDString` 就是 `BleDevice.id`；名称优先 `kCBAdvDataLocalName`，回退 `peripheral.name`。
11. **重扫必须先 `stopScan`**：已在扫描时再 `scanForPeripherals` 是空操作；配合 `AllowDuplicates=true` 与 `scanToken`。
12. 扫描窗口必须有定时器收尾，否则一次广播都没收到时会永远挂着 `isScanning=true`。

### 6.4 平台差异表
| 能力 | Android | iOS |
|---|---|---|
| 已配对列表 | 系统 `bondedDevices`（只读，删除是 no-op） | App 自己存 `NSUserDefaults` 的 `bonded_device_ids/names`，支持左滑删除 |
| 经典 HID | 支持（9+），可连电脑/电视 | 不支持，仅取消名称过滤 |
| 打开蓝牙 | `ACTION_REQUEST_ENABLE` | 重建带 `ShowPowerAlertKey` 的 CBCentralManager |
| 扫描 | LE + 经典 `startDiscovery` 并行 | 仅 `scanForPeripherals`（重扫前先 `stopScan`） |
| 断开清场 | 写 4 帧后 disconnect | 串行写 4 帧 + 500ms 后断 |
| 方向锁 | `requestedOrientation` + 隐藏系统栏 | `OrientationGate` + `requestGeometryUpdate` + AppDelegate 兜底 |

### 6.5 扫描列表"扫到什么列什么"
- **不按分类过滤**：`classifyDevice` 只决定图标；`hide_unknown` 等开关默认关。
- **不按"已配对"剔除**：`已发现设备` 只排除当前活动连接。
- **Android 名称取广播**：`BluetoothDevice.name` 依赖系统缓存，未配对外设常为 null → 优先 `result.scanRecord.deviceName`。
- **Android 扫描设置**：显式 `SCAN_MODE_LOW_LATENCY` + `reportDelay=0`。
- **顺序稳定**：`BleDevice.upsertScan()` 新设备追加末尾、已存在原地更新，不再 `sortedByDescending { rssi }`；控制器输出也保持到达顺序。
- **iOS 平台限制**：CoreBluetooth 只看得到 BLE，经典-only 设备在 iOS 上永不出现。

### 6.6 一台外设只能服务一个 Host（排障必读）
`XP_` 接收器被某个 Host 连着时**停止广播**，其它手机就"扫不到"它——这是外设行为，不是 App 的过滤问题。表现与判定：

| 现象 | 判定 |
|---|---|
| 另一台手机完全扫不到该 `XP_` 设备 | 它正被别的手机/电脑连着（或被本机连着，只显示在「当前连接」） |
| 强行连接报 `status=133` | 同上，目标已被占用；或连接与扫描重叠（已有 600ms 静默） |
| 目标机在别的设备上点「断开」后立刻出现 | 确认是占用问题 |

排查手段：`adb logcat | grep -E "onScanResult|Remote Device name is"` 看系统是否收到广播；`adb shell run-as com.xp.keyboard cat shared_prefs/bluke_prefs.xml` 看 `connect_mode / auto_scan / last_device_*`。

---

## 7. 技术债 / 待办（动手前先看这张表）

| 优先级 | 问题 | 位置 | 建议 |
|---|---|---|---|
| P0 | README 架构段与代码不符（写着 Swift `BleManager`、`iosApp/iosApp/Ble/`，实际是纯 Kotlin `CoreBleNativeHandler`） | `README.md` | 重写架构段 |
| P0 | 自定义音效包导入是占位实现（只建一条 "Imported pack"） | `SoundPacksScreen.kt` | 实现 zip 解包+落盘，或隐藏入口 |
| P1 | `androidApp/ble/ui/*` 无人引用 | `androidApp/src/main/kotlin/com/app/keyboard/ble/ui/` | 整体删除 |
| P1 | `sharedUI/.../composeResources/files/audio/`（约 624KB）无代码引用 | `sharedUI` | 删掉或改为唯一音源 |
| P1 | MainActivity 从不 `controller.close()` | `MainActivity.kt` | `onDestroy` 里关 |
| P1 | 压测广播接收器 release 也注册 | `MainActivity.kt` | `BuildConfig.DEBUG` 包一层 |
| P1 | `auto_scan` 只作用于设备页；键盘模式的自动发现/自动连接循环不受它控制 | `HomeScreen.kt` | 若要求"全关"，需把该循环也并入开关 |
| P2 | 已连接的设备从「已发现设备」里剔除，只留「当前连接」 | `BleDeviceSelectionController` | 可改为列出并标「已连接」，避免"扫不到"的错觉 |
| P2 | i18n 是 `t(zh, en)` 双参函数，文案分散在 UI 文件里 | `sharedUI/**` | 条目多到一定程度再抽资源表 |
| P2 | `nearestKey()` 实现未使用，`pointerInput` 另写一套命中测试 | `KeyboardView.kt` | 二选一 |
| P2 | `reprioritizeRunnable` 定义齐全但从未 `postDelayed` | `AndroidBleGattClient.kt` | 删除 |
| P2 | `HidReportSender.sendReport` 永远返回 true | `HidReportSender.kt` | 要做发送确认需逐层回传 |
| P2 | 2B 帧语义歧义（Consumer vs BtRemote 键盘 payload），队列按长度分流 | `HidOutboundQueue` | 新增短帧类型走 `priority` |
| P3 | material3 / lifecycle 为预览版 | `libs.versions.toml` | 上架前评估稳定版 |
| P3 | Android release 无 `signingConfig`、`minifyEnabled=false` | `androidApp/build.gradle.kts` | 补签名与 R8 keep 规则 |
| P3 | `jvmToolchain(21)` 但 `jvmTarget=11` | 各 build.gradle | 统一到 17 |

---

## 8. 二次开发配方（改哪儿）

### 8.1 加一条界面文案 / 加一种语言
1. 文案写 `t("中文", "English")`（`i18n/Localization.kt`），两侧都要给。
2. 加语言：`AppLanguage` 加枚举（`code` + `displayName`），`fromCode()` 自动兜底到 ZH；`t()` 改成 `when (LocaleState.language)` 分支；`SettingsRootScreen` 的「语言」组加分段按钮。
3. 有意保留英文、不套 `t()` 的：键帽字符（Esc/Tab/Backspace…）、主题名（Oblivion…）、轴体音效名（Cherry MX Browns…）、`LicensesScreen` 许可正文、输入布局名（QWERTY）。

### 8.2 加一个普通按键
1. `KeyboardLayouts.kt`：加 `KEY_xxx`（USB HID Usage 0x07 表）。
2. KLE 字符串里加图例。
3. `getKeycodeForLegend()` 图例→keyCode；`getCategoryForLegend()` 决定配色。
4. 修饰键：`KeyboardModeContent.modifierBit()` 加 0xE0..0xE7。
5. Fn 层媒体：`FnMediaShortcut.kt` 加 `ConsumerControl` + `fnLegendForKey`。

### 8.3 加一个媒体指令
1. `HidRemoteCommand.kt` 加 2B 常量（Consumer Page 0x0C）。
2. `MediaScreen.kt` 的 `RemoteAction` 列表加条目（图标在 `HomeIcons.kt`）。
3. 要上键盘 Fn 层就同步 `FnMediaShortcut`。

### 8.4 加一种轴体音效
1. `KeyClickPlayer.kt` 的 `KeyClickProfile` 加枚举（`label` + `assetDir`）。
2. Android：`androidApp/src/main/assets/audio/<assetDir>/press/{GENERIC_R0..R4,SPACE,ENTER,BACKSPACE}.mp3` + `release/{GENERIC,SPACE,ENTER,BACKSPACE}.mp3`（缺文件静默跳过）。
3. iOS：`iosApp/iosApp/audio_flat/<assetDir>_press_GENERIC_R0.mp3` 扁平命名，且必须加进 Xcode target 的 Copy Bundle Resources。

### 8.5 加一套键盘主题 / 几何
- 内置主题：`BuiltinKeyboardTheme` 加枚举 → `Colorways.PALETTES` 加色板 → `KeyboardLayoutType` 加 KLE（几何复用现有 `KeyboardGeometry`）。
- 自定义主题：`KeyboardThemesScreen` 编辑器，持久化 `custom_keyboard_theme_ids`，id 前缀 `custom:`。
- 新几何：`KeyboardLayoutType` 加 KLE → `KeyboardGeometry` 加枚举（`legacySource` 指过去）→ `fromStoredName()` 补别名 → `fromLegacy()` 补映射。

### 8.6 换应用图标
1. 源图建议 1536² 以上，方形、主体居中留 30% 边距（安卓前景层会再裁 10%~15%）。
2. Android：生成 5 档 `mipmap-*/ic_launcher(_round).png` + `ic_launcher_foreground.png`；`values/colors.xml` 的 `ic_launcher_bg` 改底色；`mipmap-anydpi-v26/*.xml` 结构一般不用动。
3. iOS：`iosApp/iosApp/Assets.xcassets/AppIcon.appiconset/AppIcon-1024.png`（不透明、无 alpha）。
4. 验查看：三星/小米桌面会忽略 adaptive background，务必以真实桌面截图为准；把主体画在前景层里最稳。

### 8.7 改扫描过滤 / 连接方式
1. 过滤规则：`BleDevice.kt` 的 `TARGET_DEVICE_NAME_PREFIX` 与 `isTargetDeviceName()`。
2. 开关状态：`ScanFilter.restrictToTargetPrefix`（`MutableStateFlow`），入口统一 `passesScanFilter()`。
3. 过滤落点共 4 处，改逻辑要全改：`AndroidBleScanner`（BLE `onScanResult` + 经典 `ACTION_FOUND`）、`CoreBleNativeHandler`（iOS）、`BleDeviceSelectionController`（`devices` / `bondedDevices`）。
4. 设置 UI：`ConnectionModeScreen.kt`（两个 Switch + 平台相关说明卡片）；入口在 `SettingsRootScreen` 的「控制与连接」组里「行为」之后，副标题按 `connect_mode` 渲染。
5. 启动同步：`HomeScreen` 读 `PrefKeys.CONNECT_MODE` 后 `ScanFilter.setRestrict(...)`。

### 8.8 改自动扫描行为
- 开关：`PrefKeys.AUTO_SCAN`（默认 true），UI 在 `BehaviorScreen.kt`「启动时重连」下方。
- 触发点：`DeviceListScreen` 的 `LaunchedEffect(Unit) { delay(300); onAutoScan() }`（只一次）；生命周期 `ON_START/ON_RESUME` 也会调一次（已在扫描时被 `onAutoScan` 里的 `scanState` 判断挡掉）。
- 要恢复"持续扫描"：改成 `while (true) { onAutoScan(); delay(1200) }`，但列表会持续刷新。

### 8.9 适配一块新的 BLE 透传板
1. `AndroidBleGattClient`：`BRIDGE_SERVICE_UUID/BRIDGE_CHAR_UUID`，或靠"第一个可写特征"兜底。
2. `CoreBleNativeHandler.isBridgeService/isBridgeChar`：同时支持 16 位短 UUID 与 128 位长 UUID。
3. 广播名含 `simple/peripheral/ch572` 会被当成"强制走 GATT 的桥接模式"——`BleDeviceSelectionController.connect` 与 `AndroidBleRepository.useClassicHid` 两处**必须同时改**。
4. 固件要求 Report ID 前缀时把 `HidWireFormat` 切成 `WITH_REPORT_ID`，并核对 §5.3 编号。

### 8.10 加一个鼠标键（ML/MR）
1. **KLE** 底排插 `{w:1},"ML"` / `{w:1},"MR"`，空格 `w` 减 2，**总宽必须不变**（65% 系 `6.25→4.25`、HHKB `6→4`、75%/TKL `7→5`）。
2. `getKeycodeForLegend()` 加映射；放任落 `else -> 0` 会让两键同时亮并发出无效报文。
3. 发送见 §5.6 的 `mouseButtonsHeld`。
4. 长按要把键码加进 `KeyboardView.kt` 的 `HOLD_KEY_CODES`（Fn 也在里面）。
5. 配色未登记会归 `ALPHA`，要和 Alt 一排统一就加进 `mods`。

---

## 9. 关键参数与偏好键速查

### 9.1 常量
| 常量 | 值 | 作用 |
|---|---|---|
| `DEFAULT_SCAN_DURATION_MS` | 10000 | 单轮扫描时长 |
| `KEY_RELEASE_DELAY_MS` | 50 | 单击类按下→抬起间隔 |
| `KEYBOARD_REPORT_SIZE` / `MOUSE` / Consumer / Gamepad | 8 / 4 / 2 / 14 | 报文长度（**队列靠长度分流**） |
| `MAX_KEYS_IN_REPORT` | 6 | 无冲上限 |
| `MAX_QUEUED_REPORTS` | 32 | 键盘队列上限 |
| Android GATT `CONNECT_SETTLE_MS` | 600 | 扫描后静默再连 |
| Android GATT `CONNECT_TIMEOUT_MS` ×`MAX` | 10000 × 3 | 连接看门狗 |
| Android GATT `PACE_MS` / `WRITE_TIMEOUT_MS` | 8 / 200 | 无应答节流 / 有应答超时 |
| Android GATT `MAX_SEND_RETRIES` | 8（清除帧 ×3） | 写失败重试 |
| Android Classic `SEND_PACE_MS` | 4 | 报文间隔 |
| iOS `WRITE_TIMEOUT_MS` / `DISCONNECT_RELEASE_MS` | 200 / 500 | 有应答超时 / 断开前清场 |
| iOS `MOUSE_PACE_MS` / `SETTLE_MS` | 15 / 24 | 鼠标攒批 / 静止帧 |
| `KEY_FN` / `KEY_MOUSE_LEFT` / `KEY_MOUSE_RIGHT` | 0x100 / 0xF001 / 0xF002 | 本地专用键码，发 HID 前拦截 |
| `TARGET_DEVICE_NAME_PREFIX` | `"XP_"` | BLE 模式只认这个前缀 |

### 9.2 偏好键（`PrefKeys`）
Android 落在 `shared_prefs/bluke_prefs.xml`，iOS 落在 `NSUserDefaults`。

| 键 | 类型 | 默认 | 含义 |
|---|---|---|---|
| `app_language` | string | `zh` | 界面语言 `zh` / `en` |
| `connect_mode` | string | `ble` | `ble` 只连 `XP_`；`classic` 取消名称过滤 |
| `auto_scan` | bool | `true` | 进入设备页是否自动扫一轮 |
| `auto_connect` | bool | — | 启动时重连 |
| `last_device_id` / `last_device_name` | string | — | 最近使用的设备 |
| `keyboard_geometry` / `keyboard_theme` / `character_layout` | string | — | 键盘外观与布局 |
| `launch_mode` | int | — | 连上后默认进入的输入模式 |
| `key_click_profile` / `key_sensitivity` / `haptics_enabled` | string/float/bool | — | 音效与手感 |
| `hide_unknown` / `show_mac` / `dynamic_color` | bool | false | 列表与主题开关 |
| `has_seen_onboarding` | bool | false | 首启授权页是否已过 |

---

## 10. 构建 / 运行 / 调试

### Android
```bash
JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home" \
  ./gradlew :androidApp:assembleDebug --no-configuration-cache
# 产物：androidApp/build/outputs/apk/debug/keyboard.apk（早期版本名为 androidApp-debug.apk）

adb install -r androidApp/build/outputs/apk/debug/keyboard.apk
adb shell am start -n com.xp.keyboard/com.app.keyboard.MainActivity
adb exec-out screencap -p > /tmp/shot.png
adb shell uiautomator dump /sdcard/u.xml && adb pull /sdcard/u.xml /tmp/u.xml   # 取 bounds 再点击
```
- 国内依赖走 `settings.gradle.kts` 的阿里云镜像；`gradle.properties` 开了 configuration-cache + build-cache（偶发"误判 UP-TO-DATE"时加 `--no-configuration-cache`，或清 `.gradle` + 各 `build`）。
- 权限（12+）：`BLUETOOTH_SCAN`（neverForLocation）+ `BLUETOOTH_CONNECT` + `BLUETOOTH_ADVERTISE`；12 以下要 `ACCESS_FINE_LOCATION`。
- 想复现首启授权页：`adb shell pm revoke com.xp.keyboard android.permission.BLUETOOTH_SCAN` + `pm clear com.xp.keyboard`（卸载重装后权限仍 granted 是三星常见行为）。
- 压测：`adb shell am broadcast -a com.xp.keyboard.BENCH`。

### iOS
1. Xcode 打开 `iosApp/iosApp.xcodeproj`；
2. 签名：`Config.xcconfig` 的 `TEAM_ID` 留空**不影响真机**——pbxproj 里已有 `DEVELOPMENT_TEAM` + Automatic；**别填 xcconfig，会拼进 bundle id**。
3. 命令行构建 + 装机：
```bash
xcodebuild -project iosApp/iosApp.xcodeproj -scheme iosApp -configuration Debug \
  -destination 'id=<设备UDID>' -derivedDataPath /tmp/kbd-ios-dd -allowProvisioningUpdates build
xcrun devicectl device install app --device <设备UDID> /tmp/kbd-ios-dd/Build/Products/Debug-iphoneos/keyboard.app
xcrun devicectl device process launch --device <设备UDID> com.xp.keyboard
```
- 重装后启动报 `invalid code signature` / `not trusted`：去手机 设置 › 通用 › VPN与设备管理 信任开发者；锁屏时 `devicectl launch` 报 `Locked`，解锁后重试。
- 校验 Kotlin 改动真进包：Debug 代码在 `keyboard.app/keyboard.debug.dylib`，字符串是 **UTF-16LE**，`strings` 搜不到，要用 python 按 UTF-16LE 搜。
- 部署目标 18.2；`Info.plist` 已带 `NSBluetoothAlwaysUsageDescription`。

### 日志过滤
| 平台 | tag / 关键词 |
|---|---|
| Android | `BLE_BENCH`、`BleGatt`、`ClassicHid`、`BleScanner`、`KeySound`、`BLUKE`、`Remote Device name is`、`onScanResult` |
| iOS | `BLEDBG`、`BLUKE`、`BlukeOrientation` |

`BLE_BENCH` 的 `STAT|...|p50=...|p95=...` 是压测结论来源，改写入策略后重跑并对比 `ble-benchmark-report.md`。

---

## 11. 改动后的回归清单

**首启与语言**
- [ ] 全新安装（清数据）→ 只有授权页 → 点「授予权限」→ 系统弹窗允许 → 自动进键盘页，无需点「继续」
- [ ] 默认中文；设置 › 语言 切 EN 立即全量变英文；杀进程重启保持
- [ ] 应用名显示「键盘」，图标深色卡片完整不被裁

**连接**
- [ ] BLE 模式：只出现 `XP_` 设备；经典 HID 模式：出现电脑/电视等全部设备
- [ ] 切换连接方式后回设备页，过滤立即生效；设置首页副标题显示当前模式
- [ ] 「自动扫描」开：进设备页自动扫一轮并停；关：停在「准备扫描」等手动点
- [ ] 扫描过程中列表不上下跳动（按首次发现顺序）
- [ ] 单台外设被其它 Host 占用时本机扫不到、连接回 133（属预期，见 §6.6）
- [ ] 已配对列表只含连过的 `XP_` 设备（BLE 模式）
- [ ] 键盘页断线 → 60s 内自动回连；超时出现「重新连接」
- [ ] 主动「断开」后 Host 无残留按键，且该外设能被别的手机重新扫到

**输入**
- [ ] 大小写/Shift+字母、Ctrl+C、Alt+Tab
- [ ] 同时按 7 个键（第 7 个被挤出，松手回来）
- [ ] 按住键切后台再回来（不粘键）
- [ ] 键盘面滑动转鼠标；ML/MR 单击、长按、按住拖拽
- [ ] 触摸板轻点/拖拽/双指滚动/三种按键模式
- [ ] 手柄两套外观、三种 D-pad、摇杆回中
- [ ] Fn 层媒体键（Android 经典通道必测；iOS 走 BLE 由接收器决定）、FnLock 关闭不留残留
- [ ] Caps/Num/Scroll 灯与 Host 实际状态一致

**界面/持久化**
- [ ] 横竖屏切换（连接页竖屏、输入页横屏、设置页退出横屏）
- [ ] 主题/布局/字符布局/音效/语言重启后保持
- [ ] 未连接时顶栏显示「未连接」

---

## 12. 变更记录

| 日期 | 内容 |
|---|---|
| 2026-12-17 | 全应用中英切换 + 设置入口；单页首启授权并自动进入；BLE/经典 HID 连接方式与 `XP_` 过滤；扫描列表去 RSSI 排序；设备页自动扫描改为**单轮**并加「自动扫描」开关；未连接顶栏；新图标与中文应用名 |
| 2026-11-09 | 基线文档：双端功能正常版（设置对齐、连接超时、音效系统、BLE 压测） |

---

## 13. 一句话总结给后来者

> 骨架很清晰：**业务在 `BleDeviceSelectionController`，协议在 `hid/`，平台只在 `sendData` 一个点上分叉，文案在 `t(zh, en)`**。
> 真正难的不是 UI，而是 **BLE 写入节奏、失败重试的"清除帧优先"、不要周期性折腾连接参数**——这三件事决定"打字会不会粘键、触摸板会不会一顿一顿"。排障先看 §6，改功能先看 §8。
