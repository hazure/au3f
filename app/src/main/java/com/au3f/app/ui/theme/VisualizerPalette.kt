package com.au3f.app.ui.theme

import androidx.compose.ui.graphics.Color

class VisualizerPalette(dark: Boolean) {
    val ink = if (dark) Color(0xFFB8BDC4) else Color(0xFF3A3E44)
    val main = if (dark) .13f else .10f
    val sub = if (dark) .09f else .07f
    val wave = if (dark) .065f else .055f
    val shadow = if (dark) .032f else .026f
}
