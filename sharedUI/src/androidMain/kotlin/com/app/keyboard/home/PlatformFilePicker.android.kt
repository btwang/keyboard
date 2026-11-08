package com.app.keyboard.home

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

@Composable
actual fun rememberFilePicker(): FilePickerLauncher {
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        currentCallback?.invoke(uri?.toString())
        currentCallback = null
    }

    return remember {
        object : FilePickerLauncher {
            override fun launch(
                mimeTypes: List<String>,
                onFileSelected: (String?) -> Unit,
            ) {
                currentCallback = onFileSelected
                launcher.launch(mimeTypes.toTypedArray())
            }
        }
    }
}

private var currentCallback: ((String?) -> Unit)? = null
