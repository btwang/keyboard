// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.home

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.PathNode
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * 跨平台 Material 矢量图标（commonMain 不依赖 material-icons-extended，
 * 用官方 24dp 路径数据自建，保证 Android/iOS 一致）。
 */
object HomeIcons {

    val Settings: ImageVector = materialIcon(
        "Settings",
        "M19.14 12.94c.04-.3.06-.61.06-.94 0-.32-.02-.64-.07-.94l2.03-1.58c.18-.14.23-.41.12-.61l-1.92-3.32c-.12-.22-.37-.29-.59-.22l-2.39.96c-.5-.38-1.03-.7-1.62-.94l-.36-2.54c-.04-.24-.24-.41-.48-.41h-3.84c-.24 0-.43.17-.47.41l-.36 2.54c-.59.24-1.13.57-1.62.94l-2.39-.96c-.22-.08-.47 0-.59.22L2.74 8.87c-.12.21-.08.47.12.61l2.03 1.58c-.05.3-.09.63-.09.94s.02.64.07.94l-2.03 1.58c-.18.14-.23.41-.12.61l1.92 3.32c.12.22.37.29.59.22l2.39-.96c.5.38 1.03.7 1.62.94l.36 2.54c.05.24.24.41.48.41h3.84c.24 0 .44-.17.47-.41l.36-2.54c.59-.24 1.13-.56 1.62-.94l2.39.96c.22.08.47 0 .59-.22l1.92-3.32c.12-.22.07-.47-.12-.61l-2.01-1.58zM12 15.6c-1.98 0-3.6-1.62-3.6-3.6s1.62-3.6 3.6-3.6 3.6 1.62 3.6 3.6-1.62 3.6-3.6 3.6z",
    )

    val Bluetooth: ImageVector = materialIcon(
        "Bluetooth",
        "M17.71 7.71L12 2h-1v7.59L6.41 5 5 6.41 10.59 12 5 17.59 6.41 19 11 14.41V22h1l5.71-5.71-4.3-4.29 4.3-4.29zM13 5.83l1.88 1.88L13 9.59V5.83zm1.88 12.34L13 16.29v3.76l1.88-1.88z",
    )

    val Keyboard: ImageVector = materialIcon(
        "Keyboard",
        "M20,5H4C2.9,5,2,5.9,2,7v10c0,1.1,0.9,2,2,2h16c1.1,0,2-0.9,2-2V7C22,5.9,21.1,5,20,5z M11,8h2v2h-2V8z M11,11h2v2h-2V11z M8,8h2v2H8V8z M8,11h2v2H8V11z M5,11h2v2H5V11z M5,8h2v2H5V8z M8,14h8v1H8V14z M14,11h2v2h-2V11z M14,8h2v2h-2V8z M17,11h2v2h-2V11z M17,8h2v2h-2V8z",
    )

    val Mouse: ImageVector = materialIcon(
        "Mouse",
        "M13 1.07V9h7c0-4.08-3.05-7.44-7-7.93zM4 15c0 4.42 3.58 8 8 8s8-3.58 8-8v-4H4v4zm7-13.93C7.05 1.56 4 4.92 4 9h7V1.07z",
    )

    val Headphones: ImageVector = materialIcon(
        "Headphones",
        "M12 3c-4.97 0-9 4.03-9 9v7c0 1.1.9 2 2 2h4v-8H5v-1c0-3.87 3.13-7 7-7s7 3.13 7 7v1h-4v8h4c1.1 0 2-.9 2-2v-7c0-4.97-4.03-9-9-9z",
    )

    val Play: ImageVector = materialIcon("PlayArrow", "M8 5v14l11-7z")

    val SystemUpdate: ImageVector = materialIcon(
        "SystemUpdate",
        "M17 1.01 7 1c-1.1 0-2 .9-2 2v18c0 1.1.9 2 2 2h10c1.1 0 2-.9 2-2V3c0-1.1-.9-1.99-2-1.99zM17 19H7V5h10v14zm-1-6h-3V8h-2v5H8l4 4 4-4z",
    )

    val Refresh: ImageVector = materialIcon(
        "Refresh",
        "M17.65 6.35C16.2 4.9 14.21 4 12 4c-4.42 0-7.99 3.58-7.99 8s3.57 8 7.99 8c3.73 0 6.84-2.55 7.73-6h-2.08c-.82 2.33-3.04 4-5.65 4-3.31 0-6-2.69-6-6s2.69-6 6-6c1.66 0 3.14.69 4.22 1.78L13 11h7V4l-2.35 2.35z",
    )

    val Close: ImageVector = materialIcon(
        "Close",
        "M19 6.41L17.59 5 12 10.59 6.41 5 5 6.41 10.59 12 5 17.59 6.41 19 12 13.41 17.59 19 19 17.59 13.41 12z",
    )

    val ArrowUp: ImageVector = materialIcon(
        "ArrowUp",
        "M7.41 15.41L12 10.83l4.59 4.58L18 14l-6-6-6 6z",
    )

    val ArrowDown: ImageVector = materialIcon(
        "ArrowDown",
        "M7.41 8.59L12 13.17l4.59-4.58L18 10l-6 6-6-6 1.41-1.41z",
    )

    val Laptop: ImageVector = materialIcon(
        "Laptop",
        "M20 18c1.1 0 1.99-.9 1.99-2L22 6c0-1.1-.9-2-2-2H4c-1.1 0-2 .9-2 2v10c0 1.1.9 2 2 2H0v2h24v-2h-4zM4 6h16v10H4V6z",
    )

    val Phone: ImageVector = materialIcon(
        "Phone",
        "M16 1H8C6.34 1 5 2.34 5 4v16c0 1.66 1.34 3 3 3h8c1.66 0 3-1.34 3-3V4c0-1.66-1.34-3-3-3zm-2 20h-4v-1h4v1zm3.25-3H6.75V4h10.5v14z",
    )

    val Tv: ImageVector = materialIcon(
        "Tv",
        "M21 3H3c-1.1 0-2 .9-2 2v12c0 1.1.9 2 2 2h5v2h8v-2h5c1.1 0 1.99-.9 1.99-2L23 5c0-1.1-.9-2-2-2zm0 14H3V5h18v12z",
    )

    val Watch: ImageVector = materialIcon(
        "Watch",
        "M20 12c0-2.54-1.19-4.81-3.04-6.27L16 0H8l-.95 5.73C5.19 7.19 4 9.45 4 12s1.19 4.81 3.05 6.27L8 24h8l.96-5.73C18.81 16.81 20 14.54 20 12zm-8 6c-3.31 0-6-2.69-6-6s2.69-6 6-6 6 2.69 6 6-2.69 6-6 6z",
    )

    val MusicNote: ImageVector = materialIcon(
        "MusicNote",
        "M12 3v10.55c-.59-.34-1.27-.55-2-.55-2.21 0-4 1.79-4 4s1.79 4 4 4 4-1.79 4-4V7h4V3h-6z",
    )

    val VolumeUp: ImageVector = materialIcon(
        "VolumeUp",
        "M3 9v6h4l5 5V4L7 9H3zm13.5 3c0-1.77-1.02-3.29-2.5-4.03v8.05c1.48-.73 2.5-2.25 2.5-4.02zM14 3.23v2.06c2.89.86 5 3.54 5 6.71s-2.11 5.85-5 6.71v2.06c4.01-.91 7-4.49 7-8.77s-2.99-7.86-7-8.77z",
    )

    val VolumeOff: ImageVector = materialIcon(
        "VolumeOff",
        "M16.5 12c0-1.77-1.02-3.29-2.5-4.03v2.21l2.45 2.45c.03-.2.05-.41.05-.63zm2.5 0c0 .94-.2 1.82-.54 2.64l1.51 1.51C20.63 14.91 21 13.5 21 12c0-4.28-2.99-7.86-7-8.77v2.06c2.89.86 5 3.54 5 6.71zM4.27 3L3 4.27 7.73 9H3v6h4l5 5v-6.73l4.25 4.25c-.67.52-1.42.93-2.25 1.18v2.06c1.38-.31 2.63-.95 3.69-1.81L19.73 21 21 19.73l-9-9L4.27 3zM12 4L9.91 6.09 12 8.18V4z",
    )

    val ArrowBack: ImageVector = materialIcon(
        "ArrowBack",
        "M20 11H7.83l5.59-5.59L12 4l-8 8 8 8 1.41-1.41L7.83 13H20v-2z",
    )

    val Palette: ImageVector = materialIcon(
        "Palette",
        "M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10c1.1 0 2-.9 2-2 0-.51-.2-.97-.51-1.33-.3-.35-.49-.81-.49-1.32 0-1.1.9-2 2-2h2.37c2.62 0 4.63-2.61 4.63-5.26C22 5.98 17.52 2 12 2zm-5.5 11c-.83 0-1.5-.67-1.5-1.5S5.67 10 6.5 10s1.5.67 1.5 1.5S7.33 13 6.5 13zm3-4C8.67 9 8 8.33 8 7.5S8.67 6 9.5 6s1.5.67 1.5 1.5S10.33 9 9.5 9zm5 0c-.83 0-1.5-.67-1.5-1.5S13.67 6 14.5 6s1.5.67 1.5 1.5S15.33 9 14.5 9zm3 4c-.83 0-1.5-.67-1.5-1.5s.67-1.5 1.5-1.5 1.5.67 1.5 1.5-.67 1.5-1.5 1.5z",
    )

    val Vibration: ImageVector = materialIcon(
        "Vibration",
        "M0 15h2V9H0v6zm3 2h2V7H3v10zm19-8v6h2V9h-2zm-3 8h2V7h-2v10zM16.5 3h-9C6.67 3 6 3.67 6 4.5v15c0 .83.67 1.5 1.5 1.5h9c.83 0 1.5-.67 1.5-1.5v-15c0-.83-.67-1.5-1.5-1.5zM16 19H8V5h8v14z",
    )

    val VibrationOff: ImageVector = materialIcon(
        "VibrationOff",
        "M0 15H2V9H0V15ZM3 17H5V7H3V17ZM22 9V15H24V9H22Z " +
            "M2.93 4.34L6 7.41L8 9.41L16 17.4L18 19.4L19.66 21.06L21.07 19.65L18 16.58L16 14.58L8 6.59L6 4.59L4.34 2.93L2.93 4.34Z " +
            "M21 7H19V14.75L21 16.75V7Z " +
            "M16.5 3H7.5C7.42 3 7.34 3.01 7.26 3.02L9.24 5H16V11.76L18 13.75V4.5C18 3.67 17.33 3 16.5 3Z " +
            "M6 19.5C6 20.33 6.67 21 7.5 21H16.5C17.33 21 18 20.33 18 19.5V19.4L16 17.4V19H8V9.41L6 7.41V19.5Z",
    )

    val Warning: ImageVector = materialIcon(
        "Warning",
        "M1 21h22L12 2 1 21zm12-3h-2v-2h2v2zm0-4h-2v-4h2v4z",
    )

    val Fingerprint: ImageVector = materialIcon(
        "Fingerprint",
        "M17.81 4.47c-.15 0-.31.04-.45.12C15.66 5.5 13.88 6.05 12 6.05c-1.86 0-3.63-.54-5.31-1.44-.31-.17-.7-.06-.87.25-.17.31-.06.7.25.87 1.82.98 3.82 1.5 5.93 1.5 2.12 0 4.13-.62 6.02-1.68.31-.17.42-.56.25-.87-.12-.21-.34-.31-.56-.31zm-1.2 3.02c-2.16-.78-4.66-.72-6.77.17-.34.14-.5.53-.36.87.14.34.53.5.87.36 1.81-.76 3.95-.81 5.82-.14 2.07.74 3.66 2.44 4.3 4.48.36 1.15.54 2.37.54 3.62v1.5c0 .37.3.67.67.67s.67-.3.67-.67v-1.5c0-1.4-.2-2.77-.61-4.08-.74-2.37-2.6-4.34-4.97-5.2zm-7.7 1.16c-.2-.02-.4.05-.54.2-.87.93-1.46 2.1-1.7 3.4-.12.65-.18 1.32-.18 2v4.5c0 .37.3.67.67.67s.67-.3.67-.67v-4.5c0-.58.05-1.15.15-1.7.2-1.05.67-1.98 1.36-2.72.24-.28.22-.7-.06-.94-.14-.13-.34-.19-.52-.17zm4.27.61c-2.62 0-4.75 2.12-4.75 4.74v4.5c0 .37.3.67.67.67s.67-.3.67-.67v-4.5c0-1.88 1.53-3.4 3.4-3.4s3.4 1.53 3.4 3.4v4.5c0 .37.3.67.67.67s.67-.3.67-.67v-4.5c0-2.62-2.12-4.74-4.74-4.74zm-.06 4.2c-.37 0-.67.3-.67.67v.5c0 2.5-.82 4.86-2.36 6.82-.22.28-.17.7.11.92.28.22.7.17.92-.11 1.75-2.22 2.67-4.88 2.67-7.63v-.5c0-.37-.3-.67-.67-.67zm.06-2.1c-.37 0-.67.3-.67.67v2.6c0 1.6-.4 3.15-1.16 4.52-.18.32-.06.72.26.9.32.18.72.06.9-.26.87-1.56 1.33-3.32 1.33-5.16v-2.6c0-.37-.3-.67-.67-.67z",
    )

    val Check: ImageVector = materialIcon(
        "Check",
        "M9 16.17L4.83 12l-1.42 1.41L9 19 21 7l-1.41-1.41z",
    )

    val ChevronRight: ImageVector = materialIcon(
        "ChevronRight",
        "M10 6L8.59 7.41 13.17 12l-4.58 4.59L10 18l6-6z",
    )

    val ColorLens: ImageVector = materialIcon(
        "ColorLens",
        "M12 22C6.49 22 2 17.51 2 12S6.49 2 12 2s10 4.04 10 9c0 3.31-2.69 6-6 6h-1.77c-.28 0-.5.22-.5.5 0 .12.05.23.13.33.41.47.64 1.06.64 1.67A2.5 2.5 0 0 1 12 22zm0-18c-4.41 0-8 3.59-8 8s3.59 8 8 8c.28 0 .5-.22.5-.5a.54.54 0 0 0-.14-.35c-.41-.46-.63-1.05-.63-1.65a2.5 2.5 0 0 1 2.5-2.5H16c2.21 0 4-1.79 4-4 0-3.86-3.59-7-8-7zM6.5 11.5c-.83 0-1.5-.67-1.5-1.5s.67-1.5 1.5-1.5 1.5.67 1.5 1.5-.67 1.5-1.5 1.5zm3-4C8.67 7.5 8 6.83 8 6s.67-1.5 1.5-1.5S11 5.17 11 6s-.67 1.5-1.5 1.5zm5 0c-.83 0-1.5-.67-1.5-1.5s.67-1.5 1.5-1.5 1.5.67 1.5 1.5-.67 1.5-1.5 1.5zm3 4c-.83 0-1.5-.67-1.5-1.5S16.67 8.5 17.5 8.5s1.5.67 1.5 1.5-.67 1.5-1.5 1.5z",
    )

    val Gamepad: ImageVector = materialIcon(
        "Gamepad",
        "M21.58 16.09l-1.09-7.66C20.21 6.46 18.52 5 16.53 5H7.47C5.48 5 3.79 6.46 3.51 8.43l-1.09 7.66C2.2 17.63 3.39 19 4.94 19c.68 0 1.32-.27 1.8-.75L9 16h6l2.25 2.25c.48.48 1.13.75 1.8.75 1.55 0 2.75-1.37 2.53-2.91zM10 11H8v2H7v-2H5v-1h2V8h1v2h2v1zm4-1c-.55 0-1-.45-1-1s.45-1 1-1 1 .45 1 1-.45 1-1 1zm2 3c-.55 0-1-.45-1-1s.45-1 1-1 1 .45 1 1-.45 1-1 1z",
    )

    val HelpOutline: ImageVector = materialIcon(
        "HelpOutline",
        "M11 18h2v-2h-2v2zm1-16C6.48 2 2 6.48 2 12s4.48 10 10 10-4.48 10 10S17.52 2 12 2zm0 18c-4.41 0-8-3.59-8-8s3.59-8 8-8 8 3.59 8 8-3.59 8-8 8zm0-14c-2.21 0-4 1.79-4 4h2c0-1.1.9-2 2-2s2 .9 2 2c0 2-3 1.75-3 5h2c0-2.25 3-2.5 3-5 0-2.21-1.79-4-4-4z",
    )

    val Info: ImageVector = materialIcon(
        "Info",
        "M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm1 15h-2v-6h2v6zm0-8h-2V7h2v2z",
    )

    val ErrorOutline: ImageVector = materialIcon(
        "ErrorOutline",
        "M11 15h2v2h-2zm0-8h2v6h-2zm.99-5C6.47 2 2 6.48 2 12s4.47 10 9.99 10C17.52 22 22 17.52 22 12S17.52 2 11.99 2zM12 20c-4.42 0-8-3.58-8-8s3.58-8 8-8 8 3.58 8 8-3.58 8-8 8z",
    )

    val Code: ImageVector = materialIcon(
        "Code",
        "M9.4 16.6L4.8 12l4.6-4.6L8 6l-6 6 6 6 1.4-1.4zm5.2 0l4.6-4.6-4.6-4.6L16 6l6 6-6 6-1.4 1.4z",
    )

    val FormatPaint: ImageVector = materialIcon(
        "FormatPaint",
        "M18 4V3c0-.55-.45-1-1-1H5c-.55 0-1 .45-1 1v4c0 .55.45 1 1 1h12c.55 0 1-.45 1-1V6h1v4H9v11c0 .55.45 1 1 1h2c.55 0 1-.45 1-1v-9h8V4h-3z",
    )

    val DarkMode: ImageVector = materialIcon(
        "DarkMode",
        "M12 3a9 9 0 1 0 9 9c0-.46-.04-.92-.1-1.36a5.389 5.389 0 0 1-4.4 2.26 5.403 5.403 0 0 1-3.14-9.8c-.44-.06-.9-.1-1.36-.1z",
    )

    val GraphicEq: ImageVector = materialIcon(
        "GraphicEq",
        "M7 18h2V6H7v12zm4 4h2V2h-2v20zm-8-8h2v-4H3v4zm12 4h2V8h-2v10zm4-6v2h2v-2h-2z",
    )

    val BluetoothConnected: ImageVector = materialIcon(
        "BluetoothConnected",
        "M17.71 7.71L12 2h-1v7.59L6.41 5 5 6.41 10.59 12 5 17.59 6.41 19 11 14.41V22h1l5.71-5.71-4.3-4.29 4.3-4.29zM13 5.83l1.88 1.88L13 9.59V5.83zm1.88 12.34L13 16.29v3.76l1.88-1.88zM19 15h4v-2h-4v2zm-18-2h4v2H1v-2z",
    )

    val FilterAltOff: ImageVector = materialIcon(
        "FilterAltOff",
        "M16.95 10.05L12 5.1l-1.41 1.41 2.05 2.05L3 18v2h14l-4-4 3.95-3.95 2.79 2.79 1.41-1.41-4.2-4.38zM21 15h-2.17l-2.5-2.5H21v2.5z",
    )

    val Email: ImageVector = materialIcon(
        "Email",
        "M20 4H4c-1.1 0-1.99.9-1.99 2L2 18c0 1.1.9 2 2 2h16c1.1 0 2-.9 2-2V6c0-1.1-.9-2-2-2zm0 4l-8 5-8-5V6l8 5 8-5v2z",
    )

    val Coffee: ImageVector = materialIcon(
        "Coffee",
        "M20 3H4v10c0 2.21 1.79 4 4 4h6c2.21 0 4-1.79 4-4v-3h2c1.11 0 2-.89 2-2V5c0-1.11-.89-2-2-2zm0 5h-2V5h2v3zM4 19h16v2H4z",
    )

    val History: ImageVector = materialIcon(
        "History",
        "M13 3a9 9 0 0 0-9 9H1l3.89 3.89.07.14L9 12H6c0-3.87 3.13-7 7-7s7 3.13 7 7-3.13 7-7 7c-1.93 0-3.68-.79-4.94-2.06l-1.42 1.42A8.954 8.954 0 0 0 13 21a9 9 0 0 0 0-18zm-1 5v5l4.28 2.54.72-1.21-3.5-2.08V8H12z",
    )

    val Policy: ImageVector = materialIcon(
        "Policy",
        "M12 1L3 5v6c0 5.55 3.84 10.74 9 12 5.16-1.26 9-6.45 9-12V5l-9-4zm0 10.99h7c-.53 4.12-3.28 7.79-7 8.94V12H5V6.3l7-3.11v8.8z",
    )

    val BugReport: ImageVector = materialIcon(
        "BugReport",
        "M20 8h-2.81c-.45-.78-1.07-1.45-1.82-1.96L17 4.41 15.59 3l-2.17 2.17C12.96 5.06 12.49 5 12 5c-.49 0-.96.06-1.41.17L8.41 3 7 4.41l1.62 1.63C7.88 6.55 7.26 7.22 6.81 8H4v2h2.09c-.05.33-.09.66-.09 1v1H4v2h2v1c0 1.1.9 2 2 2h2v2h4v-2h2c1.1 0 2-.9 2-2v-1h2v-2h-2v-1c0-.34-.04-.67-.09-1H20V8zm-6 8h-4v-2h4v2zm0-4h-4v-2h4v2z",
    )

    val Lightbulb: ImageVector = materialIcon(
        "Lightbulb",
        "M9 21c0 .55.45 1 1 1h4c.55 0 1-.45 1-1v-1H9v1zm3-19C8.14 2 5 5.14 5 9c0 2.38 1.19 4.47 3 5.74V17c0 .55.45 1 1 1h6c.55 0 1-.45 1-1v-2.26c1.81-1.27 3-3.36 3-5.74 0-3.86-3.14-7-7-7z",
    )

    val ListAlt: ImageVector = materialIcon(
        "ListAlt",
        "M19 5v14H5V5h14m0-2H5c-1.1 0-2 .9-2 2v14c0 1.1.9 2 2 2h14c1.1 0 2-.9 2-2V5c0-1.1-.9-2-2-2zm-9 12H7v2h3v-2zm6-4H7v2h9v-2zm0-4H7v2h9V7z",
    )

    val SkipPrevious: ImageVector = materialIcon(
        "SkipPrevious",
        "M6 6h2v12H6zm3.5 6l8.5 6V6z",
    )

    val SkipNext: ImageVector = materialIcon(
        "SkipNext",
        "M6 18l8.5-6L6 6v12zM16 6v12h2V6h-2z",
    )

    val VolumeDown: ImageVector = materialIcon(
        "VolumeDown",
        "M16 7.97v8.05c1.48-.73 2.5-2.25 2.5-4.02s-1.02-3.29-2.5-4.03zM5 9v6h4l5 5V4L9 9H5z",
    )

    val ArrowRight: ImageVector = materialIcon(
        "ArrowRight",
        "M8.59 16.59L13.17 12 8.59 7.41 10 6l6 6-6 6-1.41-1.41z",
    )

    val Dialpad: ImageVector = materialIcon(
        "Dialpad",
        "M12 19c1.1 0 2 .9 2 2s-.9 2-2 2-2-.9-2-2 .9-2 2-2zM6 1c1.1 0 2 .9 2 2s-.9 2-2 2-2-.9-2-2 .9-2 2-2zm0 6c1.1 0 2 .9 2 2s-.9 2-2 2-2-.9-2-2 .9-2 2-2zm0 6c1.1 0 2 .9 2 2s-.9 2-2 2-2-.9-2-2 .9-2 2-2zm12-8c1.1 0 2 .9 2 2s-.9 2-2 2-2-.9-2-2 .9-2 2-2zm-6 0c1.1 0 2 .9 2 2s-.9 2-2 2-2-.9-2-2 .9-2 2-2zm6 6c1.1 0 2 .9 2 2s-.9 2-2 2-2-.9-2-2 .9-2 2-2zm-6 0c1.1 0 2 .9 2 2s-.9 2-2 2-2-.9-2-2 .9-2 2-2zm0-6c1.1 0 2 .9 2 2s-.9 2-2 2-2-.9-2-2 .9-2 2-2zm6 6c1.1 0 2 .9 2 2s-.9 2-2 2-2-.9-2-2 .9-2 2-2zm0 6c1.1 0 2 .9 2 2s-.9 2-2 2-2-.9-2-2 .9-2 2-2z",
    )

    val Speed: ImageVector = materialIcon(
        "Speed",
        "M20.39 8.56l-1.24 1.86a8 8 0 01-.22 7.58H5.07A8 8 0 0115.58 6.85l1.85-1.24A10 10 0 004 20h16a10 10 0 00.38-11.44zM10.69 15.4a2 2 0 102.83-2.83l4.34-4.34-1.42-1.41-4.34 4.34a2 2 0 00-1.41 4.24z",
    )

    val KeyboardDoubleArrowUp: ImageVector = materialIcon(
        "KeyboardDoubleArrowUp",
        "M6 17.59L7.41 19 12 14.42 16.59 19 18 17.59l-6-6z M6 11l1.41 1.41L12 6.83l4.59 5.58L18 11l-6-6z",
    )

    val Add: ImageVector = materialIcon(
        "Add",
        "M19 13h-6v6h-2v-6H5v-2h6V5h2v6h6v2z",
    )

    val MoreVert: ImageVector = materialIcon(
        "MoreVert",
        "M12 8c1.1 0 2-.9 2-2s-.9-2-2-2-2 .9-2 2 .9 2 2 2zm0 2c-1.1 0-2 .9-2 2s.9 2 2 2 2-.9 2-2-.9-2-2-2zm0 6c-1.1 0-2 .9-2 2s.9 2 2 2 2-.9 2-2-.9-2-2-2z",
    )

    val Search: ImageVector = materialIcon(
        "Search",
        "M15.5 14h-.79l-.28-.27C15.41 12.59 16 11.11 16 9.5 16 5.91 13.09 3 9.5 3S3 5.91 3 9.5 5.91 16 9.5 16c1.61 0 3.09-.59 4.23-1.57l.27.28v.79l5 4.99L20.49 19l-4.99-5zm-6 0C7.01 14 5 11.99 5 9.5S7.01 5 9.5 5 14 7.01 14 9.5 11.99 14 9.5 14z",
    )

    val KeyboardArrowDown: ImageVector = materialIcon(
        "KeyboardArrowDown",
        "M7.41 8.59L12 13.17l4.59-4.58L18 10l-6 6-6-6 1.41-1.41z",
    )

    val KeyboardArrowUp: ImageVector = materialIcon(
        "KeyboardArrowUp",
        "M7.41 15.41L12 10.83l4.59 4.58L18 14l-6-6-6 6z",
    )

    val Delete: ImageVector = materialIcon(
        "Delete",
        "M6 19c0 1.1.9 2 2 2h8c1.1 0 2-.9 2-2V7H6v12zM19 4h-3.5l-1-1h-5l-1 1H5v2h14V4z",
    )

    private fun materialIcon(name: String, pathData: String): ImageVector {
        val nodes = PathParser().parsePathString(pathData).toNodes()
        return ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).path(fill = SolidColor(Color(0xFF000000))) {
            applyNodes(nodes)
        }.build()
    }

    /** 把解析出的 [PathNode] 逐个映射为 [PathBuilder] 图元。 */
    private fun PathBuilder.applyNodes(nodes: List<PathNode>) {
        nodes.forEach { node ->
            when (node) {
                PathNode.Close -> close()
                is PathNode.MoveTo -> moveTo(node.x, node.y)
                is PathNode.RelativeMoveTo -> moveToRelative(node.dx, node.dy)
                is PathNode.LineTo -> lineTo(node.x, node.y)
                is PathNode.RelativeLineTo -> lineToRelative(node.dx, node.dy)
                is PathNode.HorizontalTo -> horizontalLineTo(node.x)
                is PathNode.RelativeHorizontalTo -> horizontalLineToRelative(node.dx)
                is PathNode.VerticalTo -> verticalLineTo(node.y)
                is PathNode.RelativeVerticalTo -> verticalLineToRelative(node.dy)
                is PathNode.CurveTo -> curveTo(node.x1, node.y1, node.x2, node.y2, node.x3, node.y3)
                is PathNode.RelativeCurveTo -> curveToRelative(node.dx1, node.dy1, node.dx2, node.dy2, node.dx3, node.dy3)
                is PathNode.ReflectiveCurveTo -> reflectiveCurveTo(node.x1, node.y1, node.x2, node.y2)
                is PathNode.RelativeReflectiveCurveTo -> reflectiveCurveToRelative(node.dx1, node.dy1, node.dx2, node.dy2)
                is PathNode.QuadTo -> quadTo(node.x1, node.y1, node.x2, node.y2)
                is PathNode.RelativeQuadTo -> quadToRelative(node.dx1, node.dy1, node.dx2, node.dy2)
                is PathNode.ReflectiveQuadTo -> reflectiveQuadTo(node.x, node.y)
                is PathNode.RelativeReflectiveQuadTo -> reflectiveQuadToRelative(node.dx, node.dy)
                is PathNode.ArcTo -> arcTo(
                    node.horizontalEllipseRadius,
                    node.verticalEllipseRadius,
                    node.theta,
                    node.isMoreThanHalf,
                    node.isPositiveArc,
                    node.arcStartX,
                    node.arcStartY,
                )
                is PathNode.RelativeArcTo -> arcToRelative(
                    node.horizontalEllipseRadius,
                    node.verticalEllipseRadius,
                    node.theta,
                    node.isMoreThanHalf,
                    node.isPositiveArc,
                    node.arcStartDx,
                    node.arcStartDy,
                )
            }
        }
    }
}
