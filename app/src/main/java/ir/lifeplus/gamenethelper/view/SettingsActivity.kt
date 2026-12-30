package ir.lifeplus.gamenethelper.view

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import ir.lifeplus.gamenethelper.BuildConfig
import ir.lifeplus.gamenethelper.R
import ir.lifeplus.gamenethelper.databinding.ActivitySettingsBinding
import ir.lifeplus.gamenethelper.view.bottomsheet.BackupModel
import ir.lifeplus.gamenethelper.view.utils.ThemeHelper

//Settings screen: theme (light/dark/system), backup, error-report opt-out, the full
//privacy policy, channel links, the developers block and the app version.
//The backup sheet used to live in ToolBar2; it is opened from here now (owner's decision).
//صفحهٔ تنظیمات: تم (روشن/تیره/سیستم)، پشتیبان‌گیری، opt-out گزارش خطا، متن کامل
//سیاست حریم خصوصی، لینک کانال‌ها، بخش توسعه‌دهندگان و نسخهٔ اپ.
//ورقهٔ بکاپ قبلاً در ToolBar2 بود؛ حالا از همین‌جا باز می‌شود (تصمیم کارفرما).
class SettingsActivity : AppCompatActivity() {

    // View binding for the settings layout
    // View binding لیوت تنظیمات
    private lateinit var binding: ActivitySettingsBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.apply {

            // Back arrow closes the screen.
            // فلش برگشت صفحه را می‌بندد.
            btnBack.setOnClickListener { finish() }

            // ---- Theme: light / dark / follow system ----
            // ---- تم: روشن / تیره / پیروی از سیستم ----
            // The checked box is set BEFORE the listener is attached, so restoring the
            // saved mode never triggers a save of its own.
            // تیک اولیه قبل از ثبت listener گذاشته می‌شود تا بازخوانی حالت ذخیره‌شده
            // باعث ذخیرهٔ دوباره نشود.
            when (ThemeHelper.getMode(this@SettingsActivity)) {
                ThemeHelper.MODE_DAY -> rbThemeDay.isChecked = true
                ThemeHelper.MODE_NIGHT -> rbThemeNight.isChecked = true
                else -> rbThemeSystem.isChecked = true
            }
            rgTheme.setOnCheckedChangeListener { _, checkedId ->
                val mode = when (checkedId) {
                    R.id.rb_theme_day -> ThemeHelper.MODE_DAY
                    R.id.rb_theme_night -> ThemeHelper.MODE_NIGHT
                    else -> ThemeHelper.MODE_SYSTEM
                }
                //ThemeHelper persists the choice and applies it (the Activity recreates
                //itself with the new theme; the saved mode is read again in onCreate).
                //ThemeHelper انتخاب را ذخیره و اعمال می‌کند (اکتیویتی با تم جدید recreate
                //می‌شود و در onCreate دوباره همان حالت خوانده می‌شود).
                ThemeHelper.setMode(this@SettingsActivity, mode)
            }

            // ---- Backup sheet (moved here from ToolBar2) ----
            // ---- ورقهٔ بکاپ (جابه‌جا شده از ToolBar2 به این‌جا) ----
            cardBackup.setOnClickListener {
                val sheet = BackupModel()
                sheet.show(supportFragmentManager, sheet.tag)
            }

            // ---- Error-report opt-out (policy section 9) ----
            // ---- opt-out گزارش خطا (بخش ۹ سیاست) ----
            switchErrorReport.isChecked = FirstRunHelper.isErrorReportEnabled(this@SettingsActivity)
            switchErrorReport.setOnCheckedChangeListener { _, isChecked ->
                FirstRunHelper.setErrorReportEnabled(this@SettingsActivity, isChecked)
            }

            // ---- Full privacy policy (read-only reader) ----
            // ---- متن کامل سیاست حریم خصوصی (فقط خواندنی) ----
            cardPrivacyPolicy.setOnClickListener { showPrivacyPolicy() }

            // ---- Channel links ----
            // ---- لینک کانال‌ها ----
            cardBalePublic.setOnClickListener { openUrl(getString(R.string.settings_channel_bale_public_full)) }
            cardTelegram.setOnClickListener { openUrl(getString(R.string.settings_channel_telegram_full)) }
            cardBaleTeam.setOnClickListener { openUrl(getString(R.string.settings_channel_bale_team_full)) }

            // ---- Developer social links ----
            // ---- لینک‌های اجتماعی توسعه‌دهنده ----
            btnInstagram.setOnClickListener { openUrl(getString(R.string.settings_instagram_full)) }
            btnLinkedin.setOnClickListener { openUrl(getString(R.string.settings_linkedin_full)) }

            // ---- "نظر و ثبت امتیاز" -> Cafe Bazaar page ----
            // ---- «نظر و ثبت امتیاز» → صفحهٔ اپ در کافه بازار ----
            btnRate.setOnClickListener { openMarket() }

            // ---- Version ----
            // ---- نسخه ----
            txtVersion.text = getString(R.string.settings_version, BuildConfig.VERSION_NAME)
        }
    }

    //Show the full policy text in a scrollable dialog. Window size is clamped the same
    //way as the consent dialog so it works on phones and tablets.
    //نمایش متن کامل سیاست در دیالوگ اسکرول‌دار. اندازهٔ پنجره مثل دیالوگ موافقت
    //محدود می‌شود تا در گوشی و تبلت درست باشد.
    private fun showPrivacyPolicy() {
        val view = layoutInflater.inflate(R.layout.dialog_privacy_policy, null)

        val dialog = MaterialAlertDialogBuilder(this)
            .setView(view)
            .setPositiveButton(R.string.settings_privacy_close, null)
            .create()

        dialog.show()

        // Responsive sizing (same rule as PrivacyConsentDialog): ~80% of the screen on a
        // phone, capped at 900dp so a tablet dialog does not become enormous.
        // اندازهٔ ریسپانسیو (همان قاعدهٔ PrivacyConsentDialog): ~۸۰٪ صفحه در گوشی،
        // با سقف ۹۰۰dp تا دیالوگ تبلت غول‌پیکر نشود.
        val metrics = resources.displayMetrics
        val maxWidth = minOf((metrics.widthPixels * 0.95).toInt(), (640 * metrics.density).toInt())
        val maxHeight = minOf((metrics.heightPixels * 0.8).toInt(), (900 * metrics.density).toInt())
        dialog.window?.setLayout(maxWidth, maxHeight)
    }

    //Open the app's Cafe Bazaar page: the Bazaar app first (deep link), then the web
    //page as a fallback when the store is not installed.
    //باز کردن صفحهٔ اپ در کافه بازار: اول اپ بازار (لینک داخلی)، و اگر نصب نبود
    //صفحهٔ وب به‌عنوان جایگزین.
    private fun openMarket() {
        try {
            startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(getString(R.string.settings_market_app)))
                    .setPackage("com.farsitel.bazaar")
            )
        } catch (e: ActivityNotFoundException) {
            try {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(getString(R.string.settings_market_web))))
            } catch (e2: ActivityNotFoundException) {
                Toast.makeText(this, R.string.settings_link_open_error, Toast.LENGTH_SHORT).show()
            }
        }
    }

    //Open a URL in the browser / matching app; a friendly toast if nothing can handle it.
    //باز کردن لینک در مرورگر یا اپ مربوطه؛ اگر چیزی نتوانست باز کند، پیام صمیمانه.
    private fun openUrl(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(this, R.string.settings_link_open_error, Toast.LENGTH_SHORT).show()
        }
    }
}
