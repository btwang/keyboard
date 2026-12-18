// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.bluetooth.BluetoothAdapter
import android.content.IntentFilter
import android.os.Bundle
import android.util.Log
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.keyboard.ble.BleControllerFactory
import com.app.keyboard.ble.permission.BlePermission
import com.app.keyboard.home.HomeScreen
import com.app.keyboard.input.BackKeyActivity
import com.app.keyboard.input.VolumeKeyActivity
import com.app.keyboard.input.VolumeKeyHandler
import com.app.keyboard.prefs.createAppPreferences

class MainActivity : ComponentActivity(), VolumeKeyActivity, BackKeyActivity {
    private var volumeKeyHandler: VolumeKeyHandler? = null
    private val backHandlers = ArrayDeque<() -> Unit>()
    private val backCallback = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() {
            backHandlers.lastOrNull()?.invoke()
        }
    }

    override fun pushBackHandler(handler: () -> Unit) {
        backHandlers.addLast(handler)
        backCallback.isEnabled = true
    }

    override fun removeBackHandler(handler: () -> Unit) {
        backHandlers.remove(handler)
        backCallback.isEnabled = backHandlers.isNotEmpty()
    }

    override fun setVolumeKeyHandler(handler: VolumeKeyHandler?) {
        volumeKeyHandler = handler
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (dispatchVolumeKey(keyCode, pressed = true, event.repeatCount)) return true
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        if (dispatchVolumeKey(keyCode, pressed = false, repeatCount = 0)) return true
        return super.onKeyUp(keyCode, event)
    }

    override fun onDestroy() {
        volumeKeyHandler = null
        super.onDestroy()
    }

    private fun dispatchVolumeKey(keyCode: Int, pressed: Boolean, repeatCount: Int): Boolean {
        val up = when (keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP -> true
            KeyEvent.KEYCODE_VOLUME_DOWN -> false
            else -> return false
        }
        val handler = volumeKeyHandler ?: return false
        if (!pressed || repeatCount == 0) handler.onVolumeKey(up, pressed)
        return true
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        com.app.keyboard.diagnostics.DiagAndroid.attach(applicationContext)
        com.app.keyboard.update.UpdateAndroid.attach(applicationContext)
        onBackPressedDispatcher.addCallback(this, backCallback)
        val controller = com.app.keyboard.ble.createAndroidDeviceSelectionController(applicationContext)
        val prefs = createAppPreferences(applicationContext)

        // 注册 benchmark 广播：adb shell am broadcast -a com.xp.keyboard.BENCH
        val benchReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                Log.i("BLE_BENCH", "收到 benchmark 广播，开始测试...")
                val repo = (controller as? com.app.keyboard.ble.BleDeviceSelectionController)?.repository
                val gatt = (repo as? com.app.keyboard.ble.AndroidBleRepository)?.gattClient
                if (gatt != null) {
                    gatt.startBenchmark()
                } else {
                    Log.w("BLE_BENCH", "找不到 gattClient，repo=$repo")
                }
            }
        }
        registerReceiver(benchReceiver, IntentFilter("com.xp.keyboard.BENCH"), Context.RECEIVER_NOT_EXPORTED)

        setContent {
            var granted by remember { mutableStateOf(BlePermission.hasAll(this@MainActivity)) }
            var hasSeenOnboarding by remember { mutableStateOf(prefs.getBoolean("has_seen_onboarding", false)) }
            val launcher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestMultiplePermissions(),
            ) { result ->
                granted = BlePermission.areAllGranted(result)
            }

            androidx.compose.runtime.LaunchedEffect(Unit) {
                val lastCheck = prefs.getString("update_last_check_ms")?.toLongOrNull() ?: 0L
                val now = System.currentTimeMillis()
                if (prefs.getBoolean("update_auto_check", true) && now - lastCheck > 12 * 60 * 60 * 1000L) {
                    prefs.putString("update_last_check_ms", now.toString())
                    com.app.keyboard.update.UpdateManager.check()
                }
            }

            if (!hasSeenOnboarding) {
                com.app.keyboard.home.OnboardingScreen(
                    prefs = prefs,
                    requestPermissions = { launcher.launch(BlePermission.requiredPermissions) },
                    checkPermissions = { BlePermission.hasAll(this@MainActivity) },
                    onComplete = { hasSeenOnboarding = true },
                )
            } else if (granted) {
                val enableBtLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.StartActivityForResult(),
                ) { }
                HomeScreen(
                    controller = controller,
                    prefs = prefs,
                    onEnableBluetooth = {
                        enableBtLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
                    },
                )
            } else {
                LaunchedEffect(Unit) { launcher.launch(BlePermission.requiredPermissions) }
                PermissionGate(onRetry = { launcher.launch(BlePermission.requiredPermissions) })
            }
        }
    }
}

@Composable
private fun PermissionGate(onRetry: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = "需要蓝牙扫描、连接和广播权限。经典蓝牙连电脑要广播 HID，BLE 透传要扫描连接。",
            fontSize = 16.sp,
        )
        Button(onClick = onRetry, modifier = Modifier.padding(top = 16.dp)) {
            Text("授予权限")
        }
    }
}
