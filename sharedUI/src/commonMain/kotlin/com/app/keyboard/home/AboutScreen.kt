package com.app.keyboard.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.app.keyboard.prefs.AppPreferences

private const val GITHUB_URL = "https://github.com/arnav-kr/Bluke"
private const val EMAIL_URL = "mailto:bluke@arnv.dev"

@Composable
fun AboutScreen(prefs: AppPreferences) {
    val openUrl = rememberOpenUrl()
    var tapCount by remember { mutableIntStateOf(0) }
    val isDev = remember { prefs.getBoolean("is_developer_mode", false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(24.dp))

        Box(
            modifier = Modifier
                .size(100.dp)
                .clip(CircleShape)
                .background(LocalHomeColors.current.primary)
                .clickable {
                    if (isDev) return@clickable
                    tapCount += 1
                    if (tapCount >= 5) {
                        prefs.putBoolean("is_developer_mode", true)
                        tapCount = 0
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = HomeIcons.Keyboard,
                contentDescription = null,
                tint = LocalHomeColors.current.onPrimary,
                modifier = Modifier.size(52.dp),
            )
        }

        Spacer(Modifier.height(16.dp))
        Text(
            text = "Bluke",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = LocalHomeColors.current.onSurface,
        )
        Text(
            text = "Version 1.0.0",
            style = MaterialTheme.typography.bodyMedium,
            color = LocalHomeColors.current.onSurfaceVariant,
        )

        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SocialChip(
                icon = HomeIcons.Code,
                label = "GitHub",
                onClick = { openUrl(GITHUB_URL) },
            )
            SocialChip(
                icon = HomeIcons.Email,
                label = "Email",
                onClick = { openUrl(EMAIL_URL) },
            )
        }

        Spacer(Modifier.height(16.dp))

        SettingsGroup(title = "Developer") {
            Column(modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .padding(end = 16.dp)
                            .size(44.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(LocalHomeColors.current.primary),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            HomeIcons.Code,
                            null,
                            tint = LocalHomeColors.current.onPrimary,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Arnav Kumar",
                            style = MaterialTheme.typography.titleMedium,
                            color = LocalHomeColors.current.onSurface,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                        )
                        Text(
                            "@arnav-kr",
                            style = MaterialTheme.typography.bodyMedium,
                            color = LocalHomeColors.current.onSurfaceVariant,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                androidx.compose.material3.HorizontalDivider(
                    color = LocalHomeColors.current.onSurfaceVariant.copy(alpha = 0.12f),
                )
                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SocialChip(
                        icon = HomeIcons.Code,
                        label = "GitHub",
                        onClick = { openUrl("https://github.com/arnav-kr") },
                    )
                    SocialChip(
                        icon = HomeIcons.Coffee,
                        label = "Buy Me a Coffee",
                        onClick = { openUrl("https://buymeacoffee.com/arnavkr") },
                    )
                }
            }
        }

        SettingsGroup(title = "App") {
            SettingsItem(
                title = "Changelogs",
                icon = {
                    Icon(
                        HomeIcons.History,
                        null,
                        tint = LocalHomeColors.current.primary,
                    )
                },
                onClick = { openUrl("$GITHUB_URL/releases") },
            )
            SettingsItem(
                title = "Licenses",
                icon = {
                    Icon(
                        HomeIcons.Policy,
                        null,
                        tint = LocalHomeColors.current.primary,
                    )
                },
            )
            SettingsItem(
                title = "Report issue",
                icon = {
                    Icon(
                        HomeIcons.BugReport,
                        null,
                        tint = LocalHomeColors.current.primary,
                    )
                },
                onClick = { openUrl("$GITHUB_URL/issues/new") },
            )
            SettingsItem(
                title = "Feature request",
                icon = {
                    Icon(
                        HomeIcons.Lightbulb,
                        null,
                        tint = LocalHomeColors.current.primary,
                    )
                },
                onClick = { openUrl("$GITHUB_URL/issues/new") },
            )
        }

        Spacer(Modifier.height(32.dp))
    }
}

@Composable
private fun SocialChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(LocalHomeColors.current.tertiaryContainer)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = LocalHomeColors.current.onTertiaryContainer,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.size(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = LocalHomeColors.current.onTertiaryContainer,
        )
    }
}
