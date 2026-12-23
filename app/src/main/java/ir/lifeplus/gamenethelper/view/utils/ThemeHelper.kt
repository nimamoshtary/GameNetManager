package ir.lifeplus.gamenethelper.view.utils

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.edit

// مدیریت تم روز/شب: پیروی از سیستم یا انتخاب دستی توسط کاربر
// Day/night theme helper: follow the system or keep the user's manual choice.
// The choice is stored in SharedPreferences ("app_prefs" / "theme_mode") and applied
// through AppCompatDelegate. Called by GameNetApp at startup and by the app-bar switch.
// مدیریت تم روز/شب: انتخاب کاربر در SharedPreferences ذخیره و از طریق
// AppCompatDelegate اعمال می‌شود. در شروع توسط GameNetApp و با سوییچ اپ‌بار صدا زده می‌شود.
object ThemeHelper {
    //Same SharedPreferences file as FirstRunHelper ("app_prefs").
    //همان فایل SharedPreferences مربوط به FirstRunHelper («app_prefs»).
    private const val PREFS = "app_prefs"
    private const val KEY_THEME_MODE = "theme_mode"

    //Stored values for the mode: day / night / follow system (default).
    //مقدارهای ذخیره‌شدهٔ حالت: روز / شب / پیروی از سیستم (پیش‌فرض).
    const val MODE_DAY = "day"
    const val MODE_NIGHT = "night"
    const val MODE_SYSTEM = "system"

    // اعمال حالت ذخیره‌شده؛ باید قبل از ساخت هر اکتیویتی صدا زده شود
    // Apply the saved mode; must be called BEFORE any Activity is created
    // (otherwise the screen flashes the wrong theme for a moment).
    fun applySavedMode(context: Context) {
        setNightMode(getMode(context))
    }

    //Read the stored mode; missing/unknown value falls back to MODE_SYSTEM.
    //خواندن حالت ذخیره‌شده؛ اگر مقداری نبود، حالت سیستم.
    fun getMode(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_THEME_MODE, MODE_SYSTEM) ?: MODE_SYSTEM

    //Persist the new mode and apply it immediately (used by the app-bar switch).
    //ذخیرهٔ حالت جدید و اعمال فوری آن (توسط سوییچ اپ‌بار).
    fun setMode(context: Context, mode: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit { putString(KEY_THEME_MODE, mode) }
        setNightMode(mode)
    }

    //Map our stored strings to AppCompatDelegate constants; anything unknown -> system.
    //تبدیل رشته‌های ذخیره‌شده به ثابت‌های AppCompatDelegate؛ هر مقدار ناشناخته → سیستم.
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
