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

    //Has the privacy policy been accepted on this install? Default false on a fresh
    //install, so the consent dialog is shown once before the app can be used.
    //آیا سیاست حریم خصوصی در این نصب پذیرفته شده؟ در نصب تازه پیش‌فرض false است تا
    //دیالوگ موافقت یک بار، پیش از قابل استفاده شدن اپ، نمایش داده شود.
    private const val KEY_PRIVACY_ACCEPTED = "privacy_accepted"

    //true only after the user ticks the consent box and presses "موافقم و تأیید".
    //فقط بعد از زدن چک‌باکس و فشردن «موافقم و تأیید» true می‌شود.
    fun isPrivacyAccepted(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_PRIVACY_ACCEPTED, false)
    }

    //Remember the consent so the dialog never appears again on this device.
    //ثبت موافقت تا دیالوگ روی این دستگاه دیگر هرگز نمایش داده نشود.
    fun setPrivacyAccepted(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.edit { putBoolean(KEY_PRIVACY_ACCEPTED, true) }
    }

    //Does the user allow error reports to be sent? Default true, so nothing changes for
    //users who never open Settings; section 9 of the policy promises an opt-out switch.
    //آیا کاربر اجازهٔ ارسال گزارش خطا را می‌دهد؟ پیش‌فرض true است تا برای کاربرانی که
    //هرگز تنظیمات را باز نمی‌کنند چیزی عوض نشود؛ بخش ۹ سیاست وعدهٔ سوییچ opt-out را داده.
    private const val KEY_ERROR_REPORT_ENABLED = "error_report_enabled"

    //true until the user switches "ارسال گزارش خطا" off in Settings.
    //تا وقتی کاربر «ارسال گزارش خطا» را در تنظیمات خاموش نکرده true است.
    fun isErrorReportEnabled(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_ERROR_REPORT_ENABLED, true)
    }

    //Store the opt-out choice; ErrorReporter checks it before every enqueue.
    //ذخیرهٔ انتخاب opt-out؛ ErrorReporter قبل از هر enqueue آن را چک می‌کند.
    fun setErrorReportEnabled(context: Context, enabled: Boolean) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.edit { putBoolean(KEY_ERROR_REPORT_ENABLED, enabled) }
    }

}
