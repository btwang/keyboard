// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.ble.ui

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.app.keyboard.ble.permission.BlePermission
import com.app.keyboard.ble.ui.navigation.BleNavHost
import com.app.keyboard.ble.ui.theme.KeyboardTheme

/**
 * Android 端应用根组件。
 *
 * 启动流程：
 * 1. 申请 BLE 权限
 * 2. 权限通过后进入设备选择导航图
 */
@Composable
fun BleApp() {
    KeyboardTheme {
        var permissionsGranted by remember { mutableStateOf(false) }

        val permissionLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestMultiplePermissions(),
        ) { result ->
            permissionsGranted = BlePermission.areAllGranted(result)
        }

        LaunchedEffect(Unit) {
            permissionLauncher.launch(BlePermission.requiredPermissions)
        }

        if (permissionsGranted) {
            BleNavHost(modifier = Modifier.fillMaxSize())
        } else {
            PermissionRationaleView(
                onRetry = {
                    permissionLauncher.launch(BlePermission.requiredPermissions)
                },
            )
        }
    }
}

@Composable
private fun PermissionRationaleView(
    onRetry: () -> Unit,
) {
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = "需要蓝牙权限才能扫描并连接 BLE 设备",
            style = MaterialTheme.typography.titleMedium,
        )
        Button(
            onClick = onRetry,
            modifier = Modifier.padding(top = 16.dp),
        ) {
            Text("授予权限")
        }
        Button(
            onClick = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                } else {
                    context.startActivity(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
                }
            },
            modifier = Modifier.padding(top = 8.dp),
        ) {
            Text("打开蓝牙设置")
        }
    }
}
