// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.ble

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import com.app.keyboard.ble.model.BleDevice
import com.app.keyboard.ble.model.BleScanState
import com.app.keyboard.ble.model.isTargetDeviceName
import com.app.keyboard.ble.model.passesScanFilter
import com.app.keyboard.ble.model.upsertScan
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Android BLE 扫描器。
 *
 * 使用 [BluetoothAdapter.getBluetoothLeScanner] 进行低功耗扫描，
 * 相比经典蓝牙 [BluetoothAdapter.startDiscovery] 更省电、更适合 BLE 键盘场景。
 */
internal class AndroidBleScanner(
    private val context: Context,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var scanTimeoutJob: Job? = null
    private var discoveryReceiverRegistered = false
    private var pendingScanDurationMs: Long? = null

    private val bluetoothManager: BluetoothManager? =
        context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter? = bluetoothManager?.adapter

    private val _isBluetoothEnabled = MutableStateFlow(bluetoothAdapter?.isEnabled == true)
    val isBluetoothEnabled: StateFlow<Boolean> = _isBluetoothEnabled.asStateFlow()

    private val _scanState = MutableStateFlow<BleScanState>(BleScanState.Idle)
    val scanState: StateFlow<BleScanState> = _scanState.asStateFlow()

    private val _scannedDevices = MutableStateFlow<List<BleDevice>>(emptyList())
    val scannedDevices: StateFlow<List<BleDevice>> = _scannedDevices.asStateFlow()

    /** 监听系统蓝牙开关变化 */
    private val bluetoothStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            if (intent?.action == BluetoothAdapter.ACTION_STATE_CHANGED) {
                val state = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
                _isBluetoothEnabled.value = state == BluetoothAdapter.STATE_ON
                if (state == BluetoothAdapter.STATE_ON) {
                    // 蓝牙刚开启：如果用户在就绪前点过扫描，自动开始
                    pendingScanDurationMs?.let { duration ->
                        pendingScanDurationMs = null
                        scope.launch { startScan(duration) }
                    }
                } else {
                    stopScan()
                    _scannedDevices.value = emptyList()
                }
            }
        }
    }

    init {
        context.registerReceiver(
            bluetoothStateReceiver,
            IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED),
        )
    }

    /**
     * 开始 BLE 扫描。
     *
     * 扫描结果按 RSSI 降序排列，方便用户优先看到信号更好的设备。
     */
    @SuppressLint("MissingPermission")
    fun startScan(durationMs: Long) {
        if (!hasScanPermission()) {
            _scanState.value = BleScanState.Failed("缺少蓝牙扫描权限")
            return
        }
        if (bluetoothAdapter?.isEnabled != true) {
            // 蓝牙未就绪：记住本次扫描请求，等 STATE_ON 广播自动开始
            pendingScanDurationMs = durationMs
            _scanState.value = BleScanState.Scanning
            return
        }

        beginScan(durationMs)
    }

    @SuppressLint("MissingPermission")
    private fun beginScan(durationMs: Long) {
        val scanner = bluetoothAdapter?.bluetoothLeScanner
        if (scanner == null) {
            _scanState.value = BleScanState.Failed("当前设备不支持 BLE 扫描")
            return
        }

        stopScan()
        _scannedDevices.value = emptyList()
        _scanState.value = BleScanState.Scanning

        // BLE 扫描：显式 LOW_LATENCY + 不延迟上报。
        // 默认扫描设置窗口较稀疏，像 CH572 这种低频广播的外设很容易整轮都扫不到。
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .setReportDelay(0L)
            .build()
        scanner.startScan(null, settings, scanCallback)

        // 经典发现：同时抓取经典/双模设备（如电脑主机）
        startClassicDiscovery()

        scanTimeoutJob = scope.launch {
            delay(durationMs)
            stopScan()
        }
    }

    @SuppressLint("MissingPermission")
    private fun startClassicDiscovery() {
        if (!hasConnectPermission()) return
        val adapter = bluetoothAdapter ?: return
        if (!discoveryReceiverRegistered) {
            try {
                val filter = IntentFilter(BluetoothDevice.ACTION_FOUND)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    context.registerReceiver(discoveryReceiver, filter, Context.RECEIVER_EXPORTED)
                } else {
                    context.registerReceiver(discoveryReceiver, filter)
                }
                discoveryReceiverRegistered = true
            } catch (e: Exception) {
                Log.e(TAG, "register discovery receiver failed", e)
            }
        }
        try {
            if (adapter.isDiscovering) adapter.cancelDiscovery()
            adapter.startDiscovery()
        } catch (e: Exception) {
            Log.e(TAG, "startDiscovery failed", e)
        }
    }

    @SuppressLint("MissingPermission")
    fun stopScan() {
        scanTimeoutJob?.cancel()
        scanTimeoutJob = null

        if (hasScanPermission()) {
            bluetoothAdapter?.bluetoothLeScanner?.stopScan(scanCallback)
        }

        if (hasConnectPermission()) {
            try {
                if (bluetoothAdapter?.isDiscovering == true) bluetoothAdapter.cancelDiscovery()
            } catch (e: Exception) {
                Log.e(TAG, "cancelDiscovery failed", e)
            }
        }
        if (discoveryReceiverRegistered) {
            try { context.unregisterReceiver(discoveryReceiver) } catch (_: Exception) {}
            discoveryReceiverRegistered = false
        }

        if (_scanState.value is BleScanState.Scanning) {
            _scanState.value = BleScanState.Idle
        }
    }

    fun close() {
        stopScan()
        runCatching { context.unregisterReceiver(bluetoothStateReceiver) }
    }

    private val discoveryReceiver = object : BroadcastReceiver() {
        @SuppressLint("MissingPermission")
        override fun onReceive(ctx: Context?, intent: Intent?) {
            if (intent?.action != BluetoothDevice.ACTION_FOUND) return
            val device = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE)
            } ?: return
            val address = device.address ?: return
            val btClass = runCatching { device.bluetoothClass }.getOrNull()
            val rssi = intent.getShortExtra(BluetoothDevice.EXTRA_RSSI, Short.MIN_VALUE).toInt()
            val name = device.name?.takeIf { it.isNotBlank() } ?: "Unknown Device"
            // BLE 模式只放行 XP_ 外设；经典蓝牙模式不过滤
            if (!name.passesScanFilter()) return
            val bleDevice = BleDevice(
                id = address,
                name = name,
                rssi = if (rssi == Short.MIN_VALUE.toInt()) 0 else rssi,
                deviceClass = btClass?.deviceClass,
                majorClass = btClass?.majorDeviceClass,
                deviceType = runCatching { device.type }.getOrNull(),
            )
            _scannedDevices.value = _scannedDevices.value.upsertScan(bleDevice)
        }
    }

    private val scanCallback = object : ScanCallback() {
        @SuppressLint("MissingPermission")
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            if (!hasConnectPermission()) return

            val device = result.device ?: return
            val address = device.address ?: return
            // 广播包里的 deviceName 是本次扫描现拿到的，最可靠（如 "simple peripheral"）；
            // device.name 依赖系统缓存，对没配对过的 BLE 外设经常是 null。
            val name = result.scanRecord?.deviceName?.takeIf { it.isNotBlank() }
                ?: device.name?.takeIf { it.isNotBlank() }
                ?: "Unknown Device"
            // BLE 模式只放行 XP_ 外设；经典蓝牙模式不过滤
            if (!name.passesScanFilter()) return
            val btClass = runCatching { device.bluetoothClass }.getOrNull()
            val bleDevice = BleDevice(
                id = address,
                name = name,
                rssi = result.rssi,
                deviceClass = btClass?.deviceClass,
                majorClass = btClass?.majorDeviceClass,
                deviceType = runCatching { device.type }.getOrNull(),
            )

            _scannedDevices.value = _scannedDevices.value.upsertScan(bleDevice)
        }

        override fun onScanFailed(errorCode: Int) {
            // 主动 stop 之后系统仍可能回调。这时界面已经是 Ready，不能再盖成失败。
            if (_scanState.value !is BleScanState.Scanning) return
            // 上一轮还没停干净就又开始，扫描其实还在，不算失败。
            if (errorCode == SCAN_FAILED_ALREADY_STARTED) return
            _scanState.value = BleScanState.Failed("扫描失败，错误码: $errorCode")
        }
    }

    private fun hasScanPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED
        }
    }

    private fun hasConnectPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    companion object {
        private const val TAG = "BleScanner"
    }
}
