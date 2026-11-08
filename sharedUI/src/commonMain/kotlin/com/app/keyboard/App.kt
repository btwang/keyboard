package com.app.keyboard

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.app.keyboard.keyboard.KeyboardCharacterLayout
import com.app.keyboard.keyboard.KeyboardGeometry
import com.app.keyboard.keyboard.KeyboardThemeCatalog
import com.app.keyboard.keyboard.KeyboardView

@Composable
fun AppRoot() {
    MaterialTheme {
        Surface(modifier = Modifier.fillMaxSize()) {
            KeyboardView(
                geometry = KeyboardGeometry.COMPACT_75,
                theme = KeyboardThemeCatalog.defaultTheme,
                characterLayout = KeyboardCharacterLayout.US_QWERTY,
                activePressedKeys = emptyList(),
                isConnected = false,
                isCapsLockActive = false,
                isNumLockActive = false,
                isScrollLockActive = false,
                onKeyPressChange = { _, _ -> },
            )
        }
    }
}
