package ir.lifeplus.gamenethelper.view.utils

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.edit

// مدیریت تم روز/شب: پیروی از سیستم یا انتخاب دستی توسط کاربر
object ThemeHelper {
    private const val PREFS = "app_prefs"
    private const val KEY_THEME_MODE = "theme_mode"

    const val MODE_DAY = "day"
    const val MODE_NIGHT = "night"
    const val MODE_SYSTEM = "system"

    // اعمال حالت ذخیره‌شده؛ باید قبل از ساخت هر اکتیویتی صدا زده شود
    fun applySavedMode(context: Context) {
        setNightMode(getMode(context))
    }

    fun getMode(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_THEME_MODE, MODE_SYSTEM) ?: MODE_SYSTEM

    fun setMode(context: Context, mode: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit { putString(KEY_THEME_MODE, mode) }
        setNightMode(mode)
    }

    private fun setNightMode(mode: String) {
        AppCompatDelegate.setDefaultNightMode(
            when (mode) {
                MODE_DAY -> AppCompatDelegate.MODE_NIGHT_NO
                MODE_NIGHT -> AppCompatDelegate.MODE_NIGHT_YES
                else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            }
        )
    }
}
