package com.mogada.pos.core.settings

import android.content.Context
import androidx.core.content.edit

class AppearancePreferences(context: Context) {
    private val preferences = context.getSharedPreferences("pos_appearance", Context.MODE_PRIVATE)

    var darkTheme: Boolean
        get() = preferences.getBoolean("dark_theme", false)
        set(value) {
            preferences.edit { putBoolean("dark_theme", value) }
        }
}
