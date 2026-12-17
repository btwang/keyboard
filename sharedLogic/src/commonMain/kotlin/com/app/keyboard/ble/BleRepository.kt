// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.ble

import com.app.keyboard.ble.model.BleConnectionState
import com.app.keyboard.ble.model.BleDevice
import com.app.keyboard.ble.model.BleScanState
import kotlinx.coroutines.flow.StateFlow

/**
 * BLE 数据仓库抽象。
 *
 * 平台层负责实现扫描、连接、CCCD 订阅等底层细节；
 * 上层 Controller / UI 只依赖该接口，保持业务与系统 API 解耦。
 */
interface BleRepository {

    /** 蓝牙开关状态 */
    val isBluetoothEnabled: StateFlow<Boolean>

    /** 扫描状态 */
    val scanState: StateFlow<BleScanState>

    /** 当前扫描到的设备列表（按信号强度排序） */
    val scannedDevices: StateFlow<List<BleDevice>>

    /** 已配对（bonded）设备列表 */
    val bondedDevices: StateFlow<List<BleDevice>>

    /** GATT 连接状态 */
    val connectionState: StateFlow<BleConnectionState>

    /** HID 发送/写入失败时的提示（由平台层设置，UI 通过 Controller 展示） */
    val transportMessage: StateFlow<String?>

    /** 主机回送的键盘锁键（Caps/Num/Scroll）LED 状态 */
    val lockState: StateFlow<com.app.keyboard.hid.HidLockState>

    /**
     * 开始扫描 BLE 外设。
     *
     * @param durationMs 扫描持续时间，到期后自动停止。
     */
    fun startScan(durationMs: Long = BleConstants.DEFAULT_SCAN_DURATION_MS)

    /** 立即停止扫描 */
    fun stopScan()

    /** 连接指定外设，自动发现 write/notify 特征并开启 CCCD */
    fun connect(device: BleDevice)

    /** 断开当前连接 */
    fun disconnect()

    /**
     * 从已配对列表移除设备（仅移除 App 内记录，不改变系统级蓝牙配对）。
     * 当前仅 iOS 端真正实现（iOS 由 App 自行管理 bonded 记录）。
     */
    fun removeBondedDevice(device: BleDevice)

    /**
     * 发送 HID 原始报文到外设（键盘 8 字节 / 鼠标 4 字节）。
     * 参考 Keyboard_Mouse 项目的 [BluetoothService.sendData]。
     */
    fun sendData(data: ByteArray)

    /** 清除 [transportMessage]（成功写入后可由平台层调用） */
    fun clearTransportMessage()

    /** 释放资源，Activity / ViewController 销毁时调用 */
    fun close()

    /**
     * 触发系统蓝牙关闭弹窗（仅 iOS 有效）。
     * 弹窗上的"设置"按钮直接打开蓝牙设置页面。
     */
    fun showPowerAlert()
}
