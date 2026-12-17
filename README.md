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

## 开发方式 / How it was built

本项目的代码主要由 AI 编程助手（大语言模型代码生成）完成，需求定义、技术方案取舍、真机联调与验收由维护者 xpwang 负责；所有改动均经人工审阅，并在 Android 与 iOS 真机上验证后才提交。因此代码风格与实现细节可能带有明显的机器生成痕迹，请以实际行为和测试结果为准。

Most of the code in this project was written with an AI coding assistant. Requirements, technical decisions, on-device integration and acceptance testing were handled by the maintainer, xpwang. Every change is human-reviewed and verified on real Android and iOS devices before it is committed. Expect a machine-generated flavour in parts of the code; judge it by behaviour and test results rather than by style.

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
