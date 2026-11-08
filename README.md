# Keyboard BLE（KMP）

Kotlin Multiplatform 蓝牙低功耗（BLE）键盘项目。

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
