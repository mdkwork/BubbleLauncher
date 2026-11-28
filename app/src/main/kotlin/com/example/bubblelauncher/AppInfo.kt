package com.example.bubblelauncher

import android.graphics.drawable.Drawable

data class AppInfo(
    val packageName: String,
    val label: String,
    val icon: Drawable?,
    val selected: Boolean,
)
