package com.app.keyboard.home

import androidx.compose.runtime.Composable

@Composable
actual fun platformHomeColors(dynamicColor: Boolean, darkTheme: Boolean): HomeColors {
    return if (darkTheme) HomeColors.Default else HomeColors.Light
}

@Composable
actual fun HomeSystemBarStyle(darkTheme: Boolean) = Unit
