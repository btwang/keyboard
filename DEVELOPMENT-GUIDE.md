# Bluke-KMP 开发指南

> 面向后续人工开发：先讲"这个项目能干什么"，再讲"代码是怎么实现的、坑在哪"，最后给"要改某个功能该动哪些文件"。
> 依据：当前 main 分支（最新提交 `aae8364`，2026-11-09）源码通读 + `ble-benchmark-report.md` 实测数据。

---

## 1. 项目定位

**一句话**：把手机变成蓝牙键盘/触摸板/游戏手柄/多媒体遥控器，通过 BLE GATT 或经典蓝牙 HID 把 HID 报文发送给电脑等 Host。

| 维度 | 事实 |
|---|---|
| 架构 | Kotlin Multiplatform：`sharedLogic`（协议与业务）+ `sharedUI`（Compose MP 全量 UI）+ `androidApp` / `iosApp` 薄壳 |
| Android 能力 | BLE GATT 透传（CH572 类 dongle）+ **经典蓝牙 HID Device**（手机自身当 HID 外设）双通道 |
| iOS 能力 | 仅 BLE GATT（iOS 不允许第三方 App 注册经典 HID Device） |
| UI | Android/iOS 共用同一套 Compose UI；iOS 用 `ComposeUIViewController` 包一层 SwiftUI |
| 版本 | Kotlin 2.4.0 / AGP 9.0.1 / Gradle 9.1.0 / Compose MP 1.11.1 / material3 1.11.0-alpha07 / coroutines 1.10.2 |
| SDK | compileSdk 36 / minSdk 24 / targetSdk 36；iOS 部署目标 **18.2**；Apple 目标仅 `iosArm64` + `iosSimulatorArm64`（无 x64 模拟器） |
| 规模 | Kotlin 源码约 1.65 万行（不含资源与构建产物）；3 端共 3 份音频资源 |

**不是**系统输入法/IME，也**不需要**"键盘扩展"；它是"外设模拟器"。

---

## 2. 模块与目录职责

```
bluke-kmp/
├─ sharedLogic/                 # 无 UI 依赖，可单独测
│  ├─ commonMain/
│  │  ├─ ble/                   # BleRepository 接口、BleDeviceSelectionController、模型、UUID/常量
│  │  ├─ hid/                   # 报文编码、发送器、队列、按键状态机、手柄状态、LED 解析
│  │  └─ prefs/                 # AppPreferences expect + PrefKeys
│  ├─ androidMain/ble/          # AndroidBleScanner / AndroidBleGattClient / AndroidClassicHidClient
│  └─ iosMain/ble/             # CoreBleNativeHandler（纯 K/N 调 CoreBluetooth）+ IosBleRepository
├─ sharedUI/                    # Compose Multiplatform，android/ios 各一份平台 actual
│  ├─ commonMain/home/          # HomeScreen、Settings 全家族、Keyboard/Touchpad/Gamepad/Media 四大模式
│  ├─ commonMain/keyboard/      # KLE 布局解析、键帽绘制、主题目录、Fn 媒体映射
│  ├─ commonMain/sound,haptic/  # 按键音、振动（expect/actual）
│  └─ commonMain/composeResources/files/audio/  # ⚠ 目前未被引用（见 §7）
├─ androidApp/                  # MainActivity、权限门、Manifest；assets/audio 为 Android 真正使用的音效
├─ iosApp/                      # SwiftUI 壳 + AppDelegate 方向锁 + audio_flat 扁平音效
└─ release-output/              # 已构建的 apk / app.zip（被 .gitignore 忽略）
```

### 依赖方向（重要）
`androidApp` → `sharedUI` → `sharedLogic`（`sharedUI` 用 `api(projects.sharedLogic)`，所以 App 只依赖 sharedUI 也能拿到 Logic）。
iOS 侧 `SharedUI` 是 **static framework**，`Config.xcconfig` 只 `-framework SharedUI`，无需再链 SharedLogic。

---

## 3. 软件功能清单（用户视角）

### 3.1 连接管理
- 扫描：BLE + 经典蓝牙**同时扫**（Android 两套扫描并行；iOS 只有 BLE）；默认 10s 自动停。
- 列表分区：`DISCOVERED DEVICES` **列出本轮扫到的全部外设**（只剔除当前活动连接，已配对/不像 Host 的也照样出现）；`PAIRED DEVICES` 是历史快捷入口，会和扫描列表并存。分类只决定图标，不再隐藏设备。
- 两个过滤开关（隐藏无名字设备 / 隐藏"不像 Host"的设备）**默认关闭**，只在用户手动打开时才过滤；显示 MAC 默认关。
- 启动自动连接：记住最后连接的设备 id/name，蓝牙就绪后直接连并**自动进键盘页**。
- 键盘页内意外断线：**60s 自动重连窗口**，单次尝试 35s 兜底，退避 1s/2s/4s，超窗转"手动 Reconnect"。
- 主动点 Close：只退出输入页，**不断蓝牙**（避免用户以为被踢下线）。

### 3.2 四种输入模式（横屏）
| 模式 | 能力 |
|---|---|
| Keyboard | 7 种物理几何（75%/65%/60% 等）+ 6 种字符布局（QWERTY/AZERTY/QWERTZ/Dvorak/Colemak/ЙЦУКЕН）；修饰键；6 键无冲；Caps/Num/Scroll/FN 指示灯；键盘面滑动可当鼠标；Shift+空格循环切布局；Fn 层映射媒体键 |
| Touchpad | 单指移动、轻点/拖拽（tap-drag）、双指滚动、Clickpad / 2 键 / 3 键模式、左右修饰键栏、NumLock LED 网格、速度/滚动灵敏度分档 |
| Gamepad | Xbox Series / PS5 两套外观；19 键 + 5 轴（X/Y/Z/Rx/Rz）+ Hat；D-pad 三种输出模式（Native Hat / Android 键位 / Web 宏键） |
| Multimedia | Consumer 媒体键（静音/音量/上下曲/播放暂停）+ 键盘导航键（Esc/Home/End/PgUp/PgDn）+ Android 音量键劫持控制 Host 音量 |

### 3.3 个性化
- 外观：强调色、动态取色、深色模式（浅/深/跟随系统）、High Contrast、Monochrome/Vibrant 调色。
- 键盘：10 套内置主题（Olivia/Dracula/Cafe/HHKB/Model M/Mizu/Laser/Oblivion/9009/8008），支持自定义主题（持久化为 `custom:xxx`）。
- 音效：12 种轴体（Cherry MX Brown/Black/Blue、Holy Panda、Alpaca、Tealios、Gateron Black Ink、Box Navy、Buckling Spring、Blue Alps、Topre、Cream）；空格/回车/退格有专用样本；Random 变体（GENERIC_R0..R4）。
- 振动：按键/触摸板/手柄分别可关；统一走 `HapticPlayer.gated`。
- 设置导航：14 个页面，统一 `SettingsHost` 内部返回栈 + `LargeTopAppBar` 折叠。

### 3.4 开发者功能
- `is_developer_mode` 打开后出现 Developer options：BLE Stress Test、Developer Logs、Mock 首页错误态/更新弹窗/手柄引导。
- BLE 压测：确定性映射阶段（2B/4B/8B 固定内容，核对 Host 端点归属）→ 无应答高速 → 2B 稳态低速；输出 p50/p95/p99 到 `BLE_BENCH`。
- Android 额外有广播入口：`am broadcast -a com.xp.keyboard.BENCH`。

---

## 4. 关键数据流

### 4.1 启动 → 连接
```
MainActivity / ComposeUIViewController
  → createAndroidDeviceSelectionController(context) | BleControllerFactory.createDeviceSelectionController(null)
      → AndroidBleRepository(Scanner + GattClient + ClassicClient) | IosBleRepository(CoreBleNativeHandler)
      → BleDeviceSelectionController（combine 6 条 StateFlow → BleSelectionUiState）
  → HomeScreen：权限/Onboarding → 设备列表
```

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
> UI 侧点击锁键会**先本地翻灯**再发按键脉冲，不等 Host 回送，避免手感延迟。

---

## 5. HID 协议层（最需要吃透的部分）

### 5.1 报文格式
| 类型 | 长度 | 布局 |
|---|---|---|
| 键盘 | 8B | `[Modifier, 0x00, Key1..Key6]` |
| 鼠标 | 4B | `[Buttons, dx, dy, wheel]`（dx/dy/wheel 限幅 ±127） |
| Consumer | 2B | `[Usage(16bit 低字节), 高字节]`，如 `0xCD 00` = 播放暂停 |
| 手柄 | 14B | `3B` 19 键位图 + `1B` 低 4bit Hat(0..7，中立 0x0F) + `10B` 5 个 16bit 轴（中位 32768） |

### 5.2 三种编码策略 `HidWireFormat`
- `BOOT_RAW`（默认，CH572 类透传固件）：2B 键盘 payload 展开成 8B；鼠标 4B 原样；遥控 2B 原样。
- `WITH_REPORT_ID`：首字节拼 Report ID（部分 BLE HID 固件要求）。
- `BTREMOTE_COMPAT`：完全透传。

### 5.3 Report ID 的两套编号（**易踩坑**）
| 用途 | `HidReportId`（共享模型，BtRemote 遗留） | `ClassicHidDescriptor` / Android 经典客户端 |
|---|---|---|
| 键盘 | 1 | 1 |
| 遥控/Consumer | **2** | **4** |
| 鼠标 | **3** | **2** |
| 手柄 | —（按 14B 长度识别） | 3 |

经典客户端**按报文长度路由 Report ID**（8→1、4→2、14→3、2→4），所以运行没问题；但如果你切到 `WITH_REPORT_ID` 或新增 Report，**必须按描述符的 1/2/3/4 编号**，不能直接沿用 `HidReportId` 常量。

### 5.4 队列策略 `HidOutboundQueue`
- 分三条队列：`priority`（失败重放插队）、`keyboard`、鼠标累加器。
- 键盘帧是"完整状态"：只有"新帧覆盖旧帧全部按键"时才可合并；按下/松开都不可丢。
- 鼠标只累加位移；**按键变化时先把已积累的位移 drain 成独立帧**，否则点击会被并进一帧丢掉。
- 手柄默认只留最新一帧；**按键/帽子变化必须保留上一帧**，否则点按会被松手覆盖。
- 上限 `MAX_QUEUED_REPORTS = 32`；溢出时只丢"未发出的按下"，绝不动"清除帧"，并合并相邻清除帧。

### 5.5 按键状态机 `HidInputController`
- 修饰键用**位 + 引用计数**（键盘/数字键两处按同一 Shift，松一处不灭）。
- 普通键用**引用计数 + 6 键上限 + 溢出 FIFO**：第 7 个键把最早的挤出报告，松手后按 FIFO 回到报告。
- `releaseAllHeldInput()` 在 `ON_STOP` 调用；`releaseKeyboard()` 在离开键盘/触摸板时调用——**这是防"键粘住"的关键**。
- 媒体键用栈：`pressRemote` 可多源按住，`releaseRemote(cmd)` 只弹对应那一条。

### 5.6 鼠标键（ML/MR）与"长按"语义
- 鼠标报文是**无状态增量帧**：4B `[Buttons, dx, dy, wheel]`，`Buttons` 为位掩码（`0x01` 左、`0x02` 右、`0x04` 中），**每一帧都要重发当前按住的位**，全松开才是 `00 00 00 00`。
- 所以不能"按下发一帧、松开发一帧"了事：按住左键滑动时，位移帧若带 `00`，宿主就认为按键已松开。`KeyboardModeContent` 用 `mouseButtonsHeld` 保存位掩码，`onMouseMove` 的位移帧必须带上它。
- 鼠标键用**本地专用键码** `KEY_MOUSE_LEFT = 0xF001` / `KEY_MOUSE_RIGHT = 0xF002`（同 `KEY_FN = 0x100`），并且**必须在进 HID 之前 return**。漏了拦截时 `usage.toByte()` 会把 `0xF001` 截成 `0x01`，即键盘 HID 的 ErrorRollOver。
- `HidInputController.releaseKeyboard()` 末尾补发 `sendMouseReport(0, 0, 0)`：离开键盘页、断线、`ON_STOP` 都不能让宿主卡在"左键按住"（会变成一整段拖选）。

---

## 6. 平台实现要点与已知坑

### 6.1 Android BLE GATT（`AndroidBleGattClient`）
1. **连接前先静 600ms**：扫描刚停就 `connectGatt` 在部分机型直接回 133。
2. **10s 连接看门狗 × 3 次**，退避 `500ms × attempt`；可重试状态码 `{8, 19, 22, 133}`；物理连上后立即撤掉看门狗（避免服务发现被超时打断）。
3. **不请求 MTU**：HID 最大 8B，默认 23 足够；请求大 MTU 反而有固件不兼容断连风险（`onMtuChanged` 保留兼容分支）。
4. **特征选择**：优先锁 `ffe0/ffe1`，否则遍历"第一个可写"并配"同服务第一个可通知"；有通知特征时**必须等 CCCD 写完**才 `Connected`，否则首包会丢。
5. **写类型**：属性含 `WRITE_NO_RESPONSE` 就用无应答写（有应答写会把键鼠卡成一顿一顿）。
6. **无应答写没有回调**：靠 `paceRunnable`（8ms）推进；有应答写用 200ms 超时兜底。两条路径**不能都推进**，否则同一段位移发两次。
7. **失败重试语义**：清除帧（全 0）可重试 24 次，普通帧 8 次；**普通帧最终失败要补发一帧全 0**，否则 Host 上键粘住。
8. **连接参数**：CH572 会把 interval 拉到 ~120ms；在"连接建立"和"空闲 250ms 后恢复写入"时请求 `CONNECTION_PRIORITY_HIGH`，并做 2s 节流。**不要周期性 request**——每 20s 协商一次会把 supervision timeout 拉到 5s，反而拖慢断线检测（代码里 `reprioritizeRunnable` 已是死代码）。
9. **断开前主动清场**：写 8B/4B/2B/14B 四个全 0 帧，再 `disconnect`。
10. 双通道合并：`activeTransport` 保证同一时刻只有一条通道能写 `connectionState`；对外 `Idle` 由该通道自己的 collector 复位。

### 6.2 Android 经典 HID（`AndroidClassicHidClient`）
1. 流程强序：`getProfileProxy(HID_DEVICE)` → `registerApp(复合描述符)` → **先配对** → `connect` → 发数据。
2. **未加密链路 macOS 会注册设备但不产生输入**——所以 `ensureBonded()` 是必需的，别为了省一次弹窗跳过。
3. `registerApp` 对残留 SDP 会同步返回 false：先 `unregisterApp`，最多 4 次、间隔 400ms。
4. 一次注册同时暴露 4 类设备（键盘/鼠标/手柄/Consumer），描述符在 `ClassicHidDescriptor.kt`。
5. `onSetReport` 必须回 `reportError(..., ERROR_RSP_SUCCESS)`，否则 Host 可能认为设备异常。
6. 可选"把音频留在手机"：连上后对同一 Host 断 A2DP/Headset 共 3 次（`disconnect_audio_profiles`）；通过反射调 `disconnect`，属 best-effort。
7. 需要 `BLUETOOTH_ADVERTISE` 权限，否则 `registerApp` 被系统拒绝。

### 6.3 iOS CoreBluetooth（`CoreBleNativeHandler`）
1. **必须尽早创建 `CBCentralManager`**：否则 `isBluetoothEnabled=false` 会让"扫描按钮"永远被拦，形成死锁；未 PoweredOn 时把扫描请求存 `pendingScanDurationMs`，`PoweredOn` 回调再自动开始。
2. 蓝牙状态用 **1s NSTimer 轮询 + `UIApplicationDidBecomeActive` 刷新**（CBCentralManager 在后台不一定回调）；进后台停轮询。
3. 自动重连时外设可能不在扫描缓存里：用 `retrievePeripheralsWithIdentifiers(NSUUID(id))` 找回。
4. **服务发现是懒加载**：`service.characteristics()` 可能为 nil，需要按服务补 `discoverCharacteristics`；`ffe1` 优先。
5. 无应答写必须看 `peripheral.canSendWriteWithoutResponse`，并在 `peripheralIsReadyToSendWriteWithoutResponse` 里续发。
6. 有应答写 200ms 超时 → 标记 `staleWrite` 再延迟 200ms 清障（系统可能迟到一个回调，直接重发会把队列打乱）。
7. 鼠标节流：4ms 重试 / 15ms 攒批 / 24ms settle；键盘不等待。
8. 断开：先把 4 个清除帧**逐帧串行写完**（500ms 后）再 `cancelPeripheralConnection`。
9. 连接看门狗用"单调递增 token"，任何新动作都 `connectWatchToken++` 让旧回调失效——比 `removeCallbacks` 更可靠。
10. `CBPeripheral.identifier.UUIDString` 就是 `BleDevice.id`；名称优先取 `kCBAdvDataLocalName`，取不到回退 `peripheral.name`。
11. **重扫必须先 `stopScan` 再 `scanForPeripherals`**（"窗口到期后设备再也不显示"的根因）：已在扫描时再调 `scanForPeripherals` 在 CoreBluetooth 里是**空操作**，会话不重启；配上 `AllowDuplicates=false`，本轮已上报过的外设不会再报，而 `beginScan` 又把列表清空了 → 设备消失且无法恢复。现在 `beginScan` 先把上一次扫描停掉，并开 `AllowDuplicates=true`（与 Android 一致，RSSI 能持续刷新）。
12. 扫描窗口必须有**定时器**收尾：`after(durationMs)` + `scanToken` 校验。只靠 `onDiscovered` 里判断"广播是否已过时"来 `stopScan`，窗口内一次广播都没收到就会永远挂着 `isScanning=true`、UI 永远 Scanning。

### 6.4 平台差异表
| 能力 | Android | iOS |
|---|---|---|
| 已配对列表 | 系统 `bondedDevices`（只读，删除是 no-op） | App 自己在 `NSUserDefaults` 存 `bonded_device_ids/names`，支持左滑删除 |
| 打开蓝牙 | `ACTION_REQUEST_ENABLE` 系统弹窗 | 重建带 `ShowPowerAlertKey` 的 CBCentralManager |
| 扫描 | LE 扫描 + 经典 `startDiscovery` 并行 | 仅 `scanForPeripherals`，`allowDuplicates=true`（重扫前先 `stopScan`） |
| 断开清场 | 直接写 4 帧后 disconnect | 串行写 4 帧 + 500ms 后再断 |
| 方向锁 | `requestedOrientation` + 隐藏系统栏 | `OrientationGate` + `requestGeometryUpdate` + AppDelegate 兜底 |

### 6.5 扫描列表必须"扫到什么列什么"
- **不按分类过滤**：`classifyDevice` 只决定图标；`passesDeviceListFilter` 背后的两个开关默认关闭。
- **不按"已配对"剔除**：`DISCOVERED DEVICES` 只排除当前活动连接。以前把已配对设备从发现列表里剔掉，导致"连过一次的 CH572 再也扫不到"（iOS 的 `bonded_device_ids` 是永久存的，症状最明显）。
- **Android 名称取广播**：`BluetoothDevice.name` 依赖系统缓存，未配对外设常为 null → 只会显示 `Unknown Device`。优先取 `result.scanRecord.deviceName`。
- **Android 扫描设置**：显式 `SCAN_MODE_LOW_LATENCY` + `reportDelay=0`。默认窗口较稀疏，CH572 这类低频广播容易整轮漏掉。
- **iOS 平台限制**：CoreBluetooth 只能看到 BLE；经典-only 设备（老式键鼠/部分音箱）在 iOS 上永远不出现，这不是逻辑问题。

---

## 7. 技术债 / 待办（建议动手前先看这张表）

| 优先级 | 问题 | 位置 | 建议 |
|---|---|---|---|
| P0 | README 与代码不符（写着 Swift `BleManager` 实现 CoreBluetooth、`iosApp/iosApp/Ble/`，实际已迁到纯 Kotlin `CoreBleNativeHandler`） | `README.md`、`IosBleNativeHandler` 注释 | 重写 README 架构段，避免新人找错文件 |
| P0 | 自定义音效包导入是**占位实现**（`TODO: 实际的 zip 解析和导入逻辑`，只建一条 "Imported pack"） | `SoundPacksScreen.kt` | 要么实现 zip 解包 + 落盘 + 加载，要么先隐藏入口 |
| P1 | `androidApp/ble/ui/*`（BleApp、BleNavHost、DeviceSelectionScreen、KeyboardScreen、DeviceItemView、LoadingDialog、SignalStrengthBar、KeyboardTheme）**无人引用** | `androidApp/src/main/kotlin/com/app/keyboard/ble/ui/` | 整体删除，减少误改风险 |
| P1 | `sharedUI/src/commonMain/composeResources/files/audio/`（约 624KB）**没有任何代码引用**（无 `Res.` 调用） | `sharedUI/.../composeResources` | 删掉或改为唯一音源，现在 Android assets 与 iOS audio_flat 各存一份 |
| P1 | MainActivity 从不 `controller.close()`，Activity 重建会累积仓库/Scope | `MainActivity.kt` | `onDestroy` 里 `controller.close()` |
| P1 | 压测广播接收器在 release 也注册（`RECEIVER_NOT_EXPORTED`） | `MainActivity.kt` | 用 `BuildConfig.DEBUG` 包一层，正式包不注册 |
| P2 | `nearestKey()` 已实现但未被使用，`pointerInput` 里另写了一套命中测试 | `KeyboardView.kt` | 二选一，统一到 `nearestKey`（它的"缝隙半径"策略更合理） |
| P2 | `reprioritizeRunnable` 定义齐全但从未 `postDelayed` | `AndroidBleGattClient.kt` | 删掉，注释已说明不该周期性协商 |
| P2 | `findWritableCharacteristic(preferBridge)` 两个分支逻辑完全相同 | `CoreBleNativeHandler.kt` | 去掉参数或真正区分 |
| P2 | `HidReportSender.sendReport` 永远返回 true，失败只体现为 `transportMessage` | `HidReportSender.kt` | 若要做发送确认，需回传 Boolean 并逐层处理 |
| P2 | 2B 帧语义歧义：既是 Consumer 又是 BtRemote 键盘 payload，队列按"长度=2 就当媒体键"处理 | `HidOutboundQueue` | 新增短帧类型时务必走 `priority` 或扩展类型，别混进 2B 分支 |
| P2 | 主题色板里 `KeyboardLayoutType` 与 `KeyboardGeometry` 是两套枚举，靠 `legacySource` 映射 | `KeyboardLayouts.kt` | 新增几何时必须两边都加，否则 `fromStoredName` 回落默认 |
| P3 | `material3 1.11.0-alpha07`、`lifecycle 2.11.0-beta01` 为预览版 | `libs.versions.toml` | 上架前评估升到稳定版的风险 |
| P3 | Android release 未配 `signingConfig`、`minifyEnabled=false` | `androidApp/build.gradle.kts` | 正式发布补签名与 R8 规则（反射调 `disconnect` 在 classic 里，注意 keep） |
| P3 | `androidApp` `jvmToolchain(21)` 但 `jvmTarget=11`，`sharedLogic` 也是 11 | 各 build.gradle | 统一到 17 更省事（AGP 9 已要求 JDK 17+） |

---

## 8. 二次开发配方（改哪儿）

### 8.1 加一个普通按键
1. `KeyboardLayouts.kt`：加 `KEY_xxx` 常量（USB HID Usage 表 0x07）。
2. 对应 KLE 字符串里加键帽图例（`"Xxx"` 或 `"Shift图例\n基础图例"`）。
3. `getKeycodeForLegend()`：图例 → keyCode；`getCategoryForLegend()`：决定 ALPHA/MOD/ACCENT 配色。
4. 若是修饰键：`KeyboardModeContent.modifierBit()` 加 0xE0..0xE7 映射。
5. 若是 Fn 层媒体：`FnMediaShortcut.kt` 加 `ConsumerControl` + `fnLegendForKey`。

### 8.2 加一个媒体指令
1. `HidRemoteCommand.kt` 加 2B 常量（Consumer Page 0x0C）。
2. `MediaScreen.kt` 的 `RemoteAction` 列表加条目（图标在 `HomeIcons.kt`）。
3. 想上键盘 Fn 层就同步改 `FnMediaShortcut`。

### 8.3 加一种轴体音效
1. `KeyClickPlayer.kt` 的 `KeyClickProfile` 加枚举（`label` + `assetDir`）。
2. Android：`androidApp/src/main/assets/audio/<assetDir>/press/{GENERIC_R0..R4,SPACE,ENTER,BACKSPACE}.mp3` + `release/{GENERIC,SPACE,ENTER,BACKSPACE}.mp3`（加载器固定读这 5 个变体，缺文件会静默跳过）。
3. iOS：`iosApp/iosApp/audio_flat/<assetDir>_press_GENERIC_R0.mp3` 这种**扁平命名**，且必须加入 Xcode target 的 Copy Bundle Resources。
4. `SoundPacksScreen` 的"工具栏循环"列表会自动带上新枚举。

### 8.4 加一套键盘主题
- 方式 A（内置）：`BuiltinKeyboardTheme` 加枚举 → `Colorways.PALETTES` 加色板 → `KeyboardLayoutType` 加 KLE 字符串（几何可从现有 `KeyboardGeometry` 复用）。
- 方式 B（自定义）：走 `KeyboardThemesScreen` 的编辑器，持久化 `custom_keyboard_theme_ids`，id 前缀 `custom:`。

### 8.5 加一个键盘几何
`KeyboardLayoutType` 加 KLE → `KeyboardGeometry` 加枚举（`legacySource` 指过去）→ `fromStoredName()` 增加别名（兼容老用户存的旧值）→ `fromLegacy()` 补映射。

### 8.6 适配一块新的 BLE 透传板
1. `AndroidBleGattClient`：`BRIDGE_SERVICE_UUID/BRIDGE_CHAR_UUID`，或让"第一个可写特征"兜底逻辑命中。
2. `CoreBleNativeHandler.isBridgeService/isBridgeChar`：支持 16 位短 UUID 与 128 位长 UUID 两种写法（现有 `isUuid` 已做 `startsWith("0000ffe1")`）。
3. 广播名含 `simple/peripheral/ch572` 会被当成"强制走 GATT 的桥接模式"——`BleDeviceSelectionController.connect` 与 `AndroidBleRepository.useClassicHid` 两处**必须同时改**。
4. 若固件要求 Report ID 前缀，把 `HidWireFormat` 切成 `WITH_REPORT_ID`，并核对 §5.3 的编号。

### 8.7 调重连/超时手感
- 平台层：`CONNECT_TIMEOUT_MS / CONNECT_RETRY_MAX / CONNECT_RETRY_BASE_MS`（Android GATT、Android Classic、iOS 三处各自一份）。
- 体验层：`HomeScreen` 的 `AUTO_RECONNECT_WINDOW_MS(60s)`、`ATTEMPT_CAP_MS(35s)`、`reconnectBackoffMs()`。
- 写节流：Android `PACE_MS(8)` / iOS `MOUSE_PACE_MS(15)`、`SETTLE_MS(24)`。

### 8.8 加一个鼠标键（ML/MR）
1. **KLE**：底排插 `{w:1},"ML"` / `{w:1},"MR"`，同时把空格 `w` 减 2。**总宽必须不变**，否则整套键等比缩小。现有 10 套布局空格宽度：65% 系 `6.25 → 4.25`、HHKB `6 → 4`、75%/TKL `7 → 5`。
2. **键码**：`getKeycodeForLegend()` 加 `"ml" -> KEY_MOUSE_LEFT`、`"mr" -> KEY_MOUSE_RIGHT`。**放任落到 `else -> 0` 会出两个错**：两键 keyCode 都是 0，`activePressedKeys.contains(0)` 会让按一个、两个一起亮；同时走 `onKeyDown(0)` 发无效报文。
3. **发送**：`KeyboardModeContent` 维护 `mouseButtonsHeld` 位掩码，按下 `or bit`、松开 `and bit.inv()`，变化时 `sendMouseReport(mask, 0, 0)`；`onMouseMove` 的位移帧带同一掩码（见 §5.6）。
4. **长按**：把键码加进 `KeyboardView.kt` 的 `HOLD_KEY_CODES`。键盘页开着 `onMouseMove`（滑动转鼠标）时，非修饰键默认**只在抬手时补发一次按下+抬起**，不进这个集合就只能单击、按不住。
5. **配色**：`getCategoryForLegend()` 未登记的图例归 `ALPHA`（浅色）。要和 Alt 一排统一就加进 `mods` 列表。

**长按/拖拽要同时满足三条（缺一就失效）**
- 按下即 `dragCommitted.add(pid)`，让 `newPointerStates` 立刻带上键码，否则要等抬手才发按下；
- 移动时只发位移、**不释放键**，且 `dragHold` 指针固定用按下时的键集合，手指滑出键帽也不松；
- 把「移动 >20px 就转鼠标模式并松键」的分支用 `!dragHold.contains(pid)` 排除，否则一动就断。

**Fn 同理**：`HOLD_KEY_CODES` 里也放了 `KEY_FN`。不进集合时 Fn 只在抬手生效，Fn+字母的媒体组合根本按不出来（第 4 步是同一个坑）。

**布局侧差异**：75% 与 TKL 五套（OLIVIA / DRACULA / MODEL_M / 9009 / 8008）底排右侧没有真 Alt，MR 落在空格与 Win 之间；65% 系与 HHKB 才是「空格 — MR — 右 Alt」。

---

## 9. 关键参数速查

| 常量 | 值 | 作用 |
|---|---|---|
| `DEFAULT_SCAN_DURATION_MS` | 10000 | 默认扫描时长 |
| `KEY_RELEASE_DELAY_MS` | 50 | 单击类操作按下→抬起间隔 |
| `KEYBOARD_REPORT_SIZE` / `MOUSE` / Consumer / Gamepad | 8 / 4 / 2 / 14 | 报文长度（**队列靠长度分流**） |
| `MAX_KEYS_IN_REPORT` | 6 | 无冲上限 |
| `MAX_QUEUED_REPORTS` | 32 | 键盘队列上限 |
| Android GATT `CONNECT_SETTLE_MS` | 600 | 扫描后静默再连 |
| Android GATT `CONNECT_TIMEOUT_MS` ×`MAX` | 10000 × 3 | 连接看门狗 |
| Android GATT `PACE_MS` / `WRITE_TIMEOUT_MS` | 8 / 200 | 无应答节流 / 有应答超时 |
| Android GATT `MAX_SEND_RETRIES` | 8（清除帧 ×3） | 写失败重试 |
| Android Classic `SEND_PACE_MS` | 4 | 报文间隔 |
| iOS `WRITE_TIMEOUT_MS` | 200 | 有应答写超时 |
| iOS `DISCONNECT_RELEASE_MS` | 500 | 断开前清场等待 |
| iOS `CONNECT_TIMEOUT_MS` ×`MAX` | 10000 × 3 | 连接看门狗 |
| 扫描 qos | `CONNECTION_PRIORITY_HIGH` | 仅连接建立/空闲恢复时请求，2s 节流 |
| `KEY_FN` / `KEY_MOUSE_LEFT` / `KEY_MOUSE_RIGHT` | 0x100 / 0xF001 / 0xF002 | 本地专用键码，发 HID 前拦截，**绝不能被 `toByte()` 截断** |

---

## 10. 构建 / 运行 / 调试

### Android
```bash
./gradlew :androidApp:assembleDebug          # Debug
./gradlew :androidApp:assembleRelease        # Release（当前无签名配置）
./gradlew :androidApp:installDebug
```
- 国内依赖走 `settings.gradle.kts` 里的阿里云镜像；`gradle.properties` 开了 configuration-cache + build-cache。
- 权限（Android 12+）：`BLUETOOTH_SCAN`（neverForLocation）+ `BLUETOOTH_CONNECT` + `BLUETOOTH_ADVERTISE`；12 以下要 `ACCESS_FINE_LOCATION`。
- 压测入口：`adb shell am broadcast -a com.xp.keyboard.BENCH`（形态为 `RECEIVER_NOT_EXPORTED`，adb 可能需要 `-p com.xp.keyboard` 或用 root，必要时临时改导出）。

### iOS
1. Xcode 打开 `iosApp/iosApp.xcodeproj`；
2. 签名：`Config.xcconfig` 的 `TEAM_ID` 为空**不影响真机**——pbxproj 里已有 `DEVELOPMENT_TEAM = 5TG64T2VLH` + `CODE_SIGN_STYLE = Automatic`，会自动匹配 "Apple Development: wxp24@126.com" 描述文件。**别去填 xcconfig，填了会拼进 bundle id。**
   命令行构建 + 装机（不用开 Xcode）：
   ```bash
   xcodebuild -project iosApp/iosApp.xcodeproj -scheme iosApp -configuration Debug \
     -destination 'id=<设备UDID>' -derivedDataPath /tmp/bluke-ios-dd build
   xcrun devicectl device install app --device <设备UDID> /tmp/bluke-ios-dd/Build/Products/Debug-iphoneos/keyboard.app
   ```
   **校验 Kotlin 改动真进了包**：Debug 的 Kotlin 代码在 `keyboard.app/keyboard.debug.dylib` 里，且字符串是 **UTF-16LE**，用 `strings` 搜不到；要用 python 按 UTF-16LE 搜源串（例：`w:1},"ML"` 应出现 10 次）。
3. Build Phase 已挂 `./gradlew :sharedUI:embedAndSignAppleFrameworkForXcode`，改 Kotlin 后直接 Run 即可；
4. 部署目标 18.2，低版本设备不支持；
5. `Info.plist` 已带 `NSBluetoothAlwaysUsageDescription`。

### 日志过滤
| 平台 | tag |
|---|---|
| Android | `BLE_BENCH`（逐包+统计）、`BleGatt`、`ClassicHid`、`BleScanner`、`KeySound` |
| iOS | `BLEDBG`、`BLUKE`、`BlukeOrientation` |

`BLE_BENCH` 的 `STAT|...|p50=...|p95=...` 是压测结论来源，改动写入策略后建议重跑并对比 `ble-benchmark-report.md`。

---

## 11. 改动后的回归清单（建议逐条过）

**连接**
- [ ] BLE 透传板首次连接 / 二次连接（缓存/retrieve 分支）
- [ ] 经典蓝牙连 Mac（首次需配对；拒绝配对要有明确提示）
- [ ] 扫描中途关蓝牙 → 开蓝牙 → 能否继续扫描
- [ ] 连接中拔电源/走远（133/8/19 分支）→ 自动重试是否收敛
- [ ] 键盘页断线 → 60s 内自动回连；超时出现 Reconnect 按钮

**输入**
- [ ] 大小写/Shift+字母、Ctrl+C、Alt+Tab 组合
- [ ] 同时按 7 个键（第 7 个被挤出，松手后回来）
- [ ] 按住键切后台再回来（不能粘键）
- [ ] 键盘面滑动转鼠标（10px 阈值，按下未移动仍算点击）
- [ ] ML/MR 单击、长按 ≥1s、按住拖拽（位移帧必须带 `0x01`/`0x02`）
- [ ] 按住 ML/MR 时离开键盘页或断线，宿主不残留按住（`releaseKeyboard` 发零帧）
- [ ] 触摸板轻点 / 拖拽 / 双指滚动 / 三种按键模式
- [ ] 手柄两套外观、三种 D-pad 模式、摇杆回中
- [ ] 媒体键、Fn 层、FnLock 关闭时不留残留媒体键
- [ ] Caps/Num/Scroll 灯与 Host 实际状态一致

**界面/持久化**
- [ ] 横竖屏切换（连接页竖屏、输入页横屏、设置页退出横屏）
- [ ] 主题/布局/字符布局/音效重启后保持
- [ ] iOS 已配对左滑删除只删 App 记录；Android 删除为 no-op
- [ ] 权限拒绝 → 引导页可重试；从设置授权返回能恢复

**协议**
- [ ] 改写入节奏后重跑 `BLE_BENCH`，p95 不应明显劣化
- [ ] 断开后 Host 无残留按键（四类清除帧都发出）

---

## 12. 一句话总结给后来者

> 这个项目的"骨架"很清晰：**业务在 `BleDeviceSelectionController`，协议在 `hid/`，平台只在 `sendData` 一个点上分叉**。
> 真正难的不是 UI，而是 **BLE 写入节奏、失败重试的"清除帧优先"、以及不要周期性折腾连接参数**——这三件事决定了"打字会不会粘键、触摸板会不会一顿一顿"。改任何一条，先看 §6 和 §11。
