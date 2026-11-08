package com.app.keyboard.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun HelpGuideScreen() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        StepSection(
            icon = HomeIcons.Bluetooth,
            title = "Connect a new host",
            steps = listOf(
                "Make the computer, TV, tablet, or phone visible in its Bluetooth settings.",
                "Scan in Bluke and tap the host name.",
                "Accept the matching pairing prompt on both devices.",
                "Wait for Bluke's status dot to turn green before sending input.",
            ),
        )
        StepSection(
            icon = HomeIcons.BluetoothConnected,
            title = "Repair a stale pairing",
            steps = listOf(
                "Forget the host in this phone's Bluetooth settings.",
                "Remove Bluke or this phone from the host's Bluetooth settings.",
                "Toggle Bluetooth on both sides, then pair again from Bluke.",
                "Reinstalling Bluke alone does not clear the host's cached HID layout.",
            ),
        )
        StepSection(
            icon = HomeIcons.Warning,
            title = "Pairing was refused",
            isWarning = true,
            steps = listOf(
                "A refusal means the host or phone rejected the request; it does not prove HID is unsupported.",
                "Retry once and accept every prompt on both devices.",
                "If it repeats, use the full repair steps above.",
            ),
        )
        StepSection(
            icon = HomeIcons.ErrorOutline,
            title = "Controller and browser games",
            isWarning = true,
            steps = listOf(
                "Choose Native for Windows/Linux games, Android for Android games, or Web when a browser game ignores directions.",
                "Tap the controller mode button to cycle Native / Android / Web. Hold it to open Controller compatibility settings. All modes switch live without reconnecting. After updating to the shared controller descriptor, forget both devices and pair again once; subsequent mode switches need no re-pairing.",
                "For Steam, enable the controller in Steam Input and verify it in Steam's controller test or the operating system's game-controller panel.",
                "Bluke is a generic HID gamepad, not an Xbox XInput device. Some newer Windows games accept only XInput without a compatibility layer.",
            ),
        )
        StepSection(
            icon = HomeIcons.Warning,
            title = "Platform limitations",
            steps = listOf(
                "Support depends on the phone firmware exposing Android's Bluetooth HID Device role.",
                "Apple hosts may pair but can restrict composite keyboard, pointer, or gamepad functions; behavior varies by iOS/iPadOS release.",
                "Host audio routing prevention is a best-effort workaround for Linux and may be undone by the host or phone firmware.",
                "If Android repeatedly rejects HID registration, use Retry once. The incompatible-device screen appears only after the registration attempt ceiling.",
            ),
        )
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun StepSection(
    icon: ImageVector,
    title: String,
    steps: List<String>,
    isWarning: Boolean = false,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isWarning)
            LocalHomeColors.current.errorContainer.copy(alpha = 0.5f)
        else
            LocalHomeColors.current.surfaceVariant,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(
                            if (isWarning) LocalHomeColors.current.error
                            else LocalHomeColors.current.primary,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (isWarning) LocalHomeColors.current.onError
                        else LocalHomeColors.current.onPrimary,
                        modifier = Modifier.size(24.dp),
                    )
                }
                Spacer(Modifier.width(16.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (isWarning)
                        LocalHomeColors.current.onErrorContainer
                    else
                        LocalHomeColors.current.onSurface,
                )
            }
            Spacer(Modifier.height(16.dp))
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                steps.forEachIndexed { index, step ->
                    Row(verticalAlignment = Alignment.Top) {
                        Box(
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isWarning)
                                        LocalHomeColors.current.error.copy(alpha = 0.2f)
                                    else
                                        LocalHomeColors.current.primary.copy(alpha = 0.2f),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "${index + 1}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isWarning)
                                    LocalHomeColors.current.error
                                else
                                    LocalHomeColors.current.primary,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = step,
                            style = MaterialTheme.typography.bodyMedium,
                            color = LocalHomeColors.current.onSurfaceVariant,
                            modifier = Modifier.padding(top = 1.dp),
                        )
                    }
                }
            }
        }
    }
}
