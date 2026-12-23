package ir.lifeplus.gamenethelper.view

import android.content.Context
import androidx.core.content.edit

//Remembers whether the app has been opened before, so the intro / welcome dialog runs only once.
//به یاد می‌ماند که آیا اپ قبلاً باز شده است تا اینترو/دیالوگ خوش‌آمد فقط یک بار نمایش داده شود.
//Everything is stored in SharedPreferences under the file name "app_prefs".
//همه چیز در SharedPreferences با نام فایل "app_prefs" ذخیره می‌شود.
object FirstRunHelper {

    //SharedPreferences file name.
    //نام فایل SharedPreferences.
    private const val PREFS = "app_prefs"

    //true until the first successful start is marked as done (default is true on a fresh install).
    //تا وقتی اولین اجرای موفق علامت‌گذاری نشده true است (در نصب تازه پیش‌فرض true است).
    private const val KEY_FIRST_RUN = "is_first_run"

    //false when the user unticks "do not show again" on the welcome dialog.
    //وقتی کاربر گزینهٔ «دیگر نشان نده» را در دیالوگ خوش‌آمد بردارد false می‌شود.
    private const val KEY_SHOW_INTRO = "show_intro"

    //Has this install ever completed a first run? Used to decide intro vs. main screen.
    //آیا این نصب تا حالا یک اجرای اولیه را تمام کرده؟ برای انتخاب بین اینترو و صفحهٔ اصلی.
    fun isFirstRun(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_FIRST_RUN, true)
    }

    //Mark the first run as finished; called from the intro / welcome dialog buttons.
    //علامت‌گذاری پایان اجرای اولیه؛ از دکمه‌های دیالوگ اینترو صدا زده می‌شود.
    fun setNotFirstRun(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.edit { putBoolean(KEY_FIRST_RUN, false) }
    }

    //Should the welcome dialog be shown on this start? Respects the "do not show again" choice.
    //آیا دیالوگ خوش‌آمد در این اجرا نمایش داده شود؟ به انتخاب «دیگر نشان نده» احترام می‌گذارد.
    fun shouldShowIntro(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_SHOW_INTRO, true)
    }

    //Store or clear the "show welcome dialog" preference.
    //ذخیره یا پاک کردن ترجیح «نمایش دیالوگ خوش‌آمد».
    fun setShowIntro(context: Context, show: Boolean) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.edit { putBoolean(KEY_SHOW_INTRO, show) }
    }

}
