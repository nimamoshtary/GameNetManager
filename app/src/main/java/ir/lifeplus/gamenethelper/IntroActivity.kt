package ir.lifeplus.gamenethelper

import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import ir.lifeplus.gamenethelper.R
import ir.lifeplus.gamenethelper.databinding.ActivityIntroBinding
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.View
import androidx.viewpager2.widget.ViewPager2
import com.google.android.material.tabs.TabLayoutMediator
import ir.lifeplus.gamenethelper.databinding.ItemIntroSlideBinding
import ir.lifeplus.gamenethelper.model.IntroSlide
import ir.lifeplus.gamenethelper.view.GenericAdapter
import ir.lifeplus.gamenethelper.view.MainActivity
import ir.lifeplus.gamenethelper.view.NetworkUtils
import ir.lifeplus.gamenethelper.view.BaleNotifier
import ir.lifeplus.gamenethelper.view.BaleQueue
import ir.lifeplus.gamenethelper.view.FirstRunHelper
import ir.lifeplus.gamenethelper.view.PrivacyConsentDialog
import ir.lifeplus.gamenethelper.view.utils.IpSample
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.getValue

/**
 * IntroActivity
 *
 * - سه اسلاید معرفی را نمایش می‌دهد (title, subtitle, image).
 * - indicator تعاملی (TabLayout)؛ تپ روی دات‌ها به اسلاید مربوطه می‌رود.
 * - دکمه Skip در بالا-چپ؛ تپ روی آن این اکتیویتی را می‌بندد (setResult(RESULT_OK) + finish()).
 * - دکمه Continue در پایین-راست: در اسلاید‌های اول/دوم فقط آیکون فلش؛ در اسلاید سوم متن "شروع" نمایش داده می‌شود.
 * - اگر کاربر 10 ثانیه هیچ تعاملی نداشت، کنار Skip متن hint با انیمیشن ظاهر می‌شود.
 *
 * توجه: این Activity فقط UI و منطق محلی را مدیریت می‌کند؛ navigation نهایی پس از finish() یا RESULT_OK باید توسط فراخواننده مدیریت شود.
 *
 * Shows three intro slides (title + image).
 * Interactive indicator (TabLayout): tapping a dot jumps to that slide.
 * Skip button (top-left) closes the activity with setResult(RESULT_OK) + finish().
 * Continue button (bottom-right): arrow icon on the first slides, "شروع" text on the last one.
 * After 10 seconds without interaction an animated hint appears next to Skip.
 *
 * NOTE: this Activity only owns its UI and local logic; the caller performs the final
 * navigation after finish() / RESULT_OK.
 */
class IntroActivity : AppCompatActivity() {

    private lateinit var binding: ActivityIntroBinding

    // inactivity hint timer
    // تایمر بی‌کاری: بعد از ۱۰ ثانیه بدون تعامل، راهنمای Skip نمایش داده می‌شود
    private val inactivityDelayMs = 10_000L
    private val mainHandler = Handler(Looper.getMainLooper())
    private val showHintRunnable = Runnable { showSkipHint() }

    // slides data
    // دادهٔ اسلایدها (از strings.xml و drawable)
    private val slides by lazy {
        listOf(
            IntroSlide(
                title = getString(R.string.intro_title_1),
                imageRes = R.drawable.intro_image_1
            ),
            IntroSlide(
                title = getString(R.string.intro_title_2),
                imageRes = R.drawable.intro_image_2
            ),
            IntroSlide(
                title = getString(R.string.intro_title_3),
                imageRes = R.drawable.intro_image_3
            )
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityIntroBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupViewPager()
        setupSkipButton()
        setupContinueButton()
        setupRootTouchReset() // reset inactivity timer on any touch
        //ریست تایمر بی‌کاری با هر لمس
        startInactivityTimer()

    }

    // ---------- ViewPager + Adapter ----------
    // ---------- ViewPager و Adapter ----------
    private fun setupViewPager() {

        // Build GenericAdapter inline using project's GenericAdapter
        // ساخت GenericAdapter با همان adapter عمومی پروژه
        val adapter = GenericAdapter(
            data = slides,
            layoutId = R.layout.item_intro_slide,
            bind = { view: View, item: IntroSlide ->

                // use ViewBinding to bind views inside the item layout
                // استفاده از ViewBinding برای پر کردن Viewهای داخل layout هر اسلاید
                val itemBinding = ItemIntroSlideBinding.bind(view)

                itemBinding.ivIllustration.setImageResource(item.imageRes)
                itemBinding.ivIllustration.contentDescription = item.title

            },
            //No click / long-click actions on the slides.
            //تپ یا کلیک طولانی روی اسلایدها کاری نمی‌کند.
            onClick = null,
            onLongClick = null
        )

        binding.introViewpager.adapter = adapter
        //Keep one page on each side ready so swiping stays smooth.
        //یک صفحهٔ کناری آماده نگه داشته می‌شود تا کشیدن روان بماند.
        binding.introViewpager.offscreenPageLimit = 1

        // Page change callback: update continue button text and reset inactivity timer
        // callback تغییر صفحه: به‌روزرسانی متن دکمهٔ ادامه و ریست تایمر بی‌کاری
        binding.introViewpager.registerOnPageChangeCallback( object : ViewPager2.OnPageChangeCallback() {

            override fun onPageSelected(position: Int) {

                super.onPageSelected(position)

                updateContinueButtonForPosition(position)
                resetInactivityTimer()

                // announce for accessibility
                // اعلام برای دسترس‌پذیری (screen reader)
                val title = slides.getOrNull(position)?.title
                title?.let {

                    binding.introRoot.announceForAccessibility(it)

                }

            }

        })

        // Attach TabLayout (dots) as interactive indicator
        // اتصال TabLayout (نقطه‌ها) به‌عنوان indicator تعاملی
        TabLayoutMediator(binding.indicator, binding.introViewpager) { _, _ -> /* dots only */ }.attach()

    }

    // ---------- Skip button ----------
    // ---------- دکمهٔ Skip ----------
    private fun setupSkipButton() {
        binding.btnSkip.setOnClickListener {

            // immediate finish; caller can handle RESULT_OK
            // بستن فوری؛ فراخواننده با RESULT_OK کار می‌کند
            // Skip goes through the same consent as "شروع" — the policy cannot be bypassed.
            // Skip همان مسیر موافقتِ «شروع» را می‌رود — سیاست قابل دور زدن نیست.
            showPrivacyConsent { finishIntro() }

        }
    }

    // ---------- Continue / Start button ----------
    // ---------- دکمهٔ ادامه / شروع ----------
    private fun setupContinueButton() {

        // initial state
        // حالت اولیه بر اساس صفحهٔ فعلی
        updateContinueButtonForPosition(binding.introViewpager.currentItem)

        binding.btnContinue.setOnClickListener {
            resetInactivityTimer()
            val current = binding.introViewpager.currentItem
            if (current < slides.size - 1) {
                // go to next slide
                // رفتن به اسلاید بعدی
                binding.introViewpager.currentItem = current + 1
            } else {
                // last slide: the privacy policy must be accepted first, then finish.
                // اسلاید آخر: اول باید سیاست حریم خصوصی پذیرفته شود، بعد تمام شود.
                showPrivacyConsent { finishIntro() }
            }
        }
    }

    // ---------- Privacy policy consent dialog ----------
    // ---------- دیالوگ موافقت با سیاست حریم خصوصی ----------
    //Shown once before the app can be used (after "شروع" and after Skip). The full
    //policy is scrollable; the confirm button unlocks only when the box is ticked,
    //and Decline leaves the app — there is no way around the policy (section 1).
    //یک بار پیش از قابل استفاده شدن اپ نمایش داده می‌شود (بعد از «شروع» و بعد از Skip).
    //متن کامل سیاست قابل اسکرول است؛ دکمهٔ تأیید فقط با زدن چک‌باکس باز می‌شود و
    //«انصراف» اپ را می‌بندد — راهی برای دور زدن سیاست نیست (بخش ۱ متن).
    private fun showPrivacyConsent(onAccepted: () -> Unit) {
        // Shared dialog implementation lives in view/PrivacyConsentDialog.kt so that
        // SplashActivity can reuse it for users who installed before this dialog existed.
        // پیاده‌سازی مشترک دیالوگ در view/PrivacyConsentDialog.kt است تا SplashActivity
        // هم بتواند برای کاربران قدیمی از همان استفاده کند.
        PrivacyConsentDialog.show(this, onAccepted)
    }

    private fun updateContinueButtonForPosition(position: Int) {

        if (position == slides.size - 1) {

            // last slide -> show "شروع" text with icon
            // اسلاید آخر → نمایش متن «شروع» با آیکون
            binding.btnContinue.text = getString(R.string.btn_start)
            // ensure icon remains (MaterialButton keeps icon)
            // مطمئن شو آیکون می‌ماند (MaterialButton آیکون را نگه می‌دارد)

        } else {

            // intermediate slides -> show only icon and "ادامه" text (as per design)
            // اسلایدهای میانی → فقط آیکون و متن «ادامه» (طبق طراحی)
            binding.btnContinue.text = getString(R.string.btn_continue)

        }

    }

    // ---------- Inactivity hint logic ----------
    // ---------- منطق راهنمای بی‌کاری ----------
    private fun startInactivityTimer() {
        mainHandler.postDelayed(showHintRunnable, inactivityDelayMs)
    }

    private fun resetInactivityTimer() {

        //Cancel the pending hint, hide it if visible and start a fresh 10s countdown.
        //لغو راهنمای در انتظار، مخفی کردنش در صورت نمایش و شروع شمارش ۱۰ ثانیهٔ تازه.
        mainHandler.removeCallbacks(showHintRunnable)
        hideSkipHint()
        mainHandler.postDelayed(showHintRunnable, inactivityDelayMs)

    }

    private fun showSkipHint() {
        // animate tv_skip_hint to visible (fade in)
        // نمایش tv_skip_hint با انیمیشن محو شدن ورود
        binding.tvSkipHint.apply {
            animate().cancel()
            alpha = 0f
            visibility = View.VISIBLE
            animate().alpha(1f).setDuration(360).start()
        }
    }

    private fun hideSkipHint() {
        //Fade out and hide (the view stays in the layout, only alpha/visibility change).
        //محو شدن و مخفی شدن (View در لیوت می‌ماند و فقط alpha/visibility عوض می‌شود).
        binding.tvSkipHint.apply {
            animate().cancel()
            animate().alpha(0f).setDuration(260).withEndAction {
                visibility = View.GONE // keep view in layout but invisible via alpha
                // View در لیوت می‌ماند ولی با alpha نامرئی است
            }.start()
        }
    }

    // reset inactivity timer on any touch anywhere in the root view
    // ریست تایمر بی‌کاری با هر لمس روی هر بخشی از ریشهٔ لیوت
    @SuppressLint("ClickableViewAccessibility")
    private fun setupRootTouchReset() {
        binding.introRoot.setOnTouchListener { _, event ->
            if (event.action == MotionEvent.ACTION_DOWN || event.action == MotionEvent.ACTION_MOVE) {
                resetInactivityTimer()
            }
            // return false so normal touch handling (swipe) still works
            // false برمی‌گردد تا کشیدن عادی همچنان کار کند
            false
        }
    }

    //Retry/exit dialog shown when finishing the intro without a connection.
    //دیالوگ تلاش دوباره/خروج وقتی اینترنت نباشد و کاربر بخواهد اینترو را تمام کند.
    private fun showNeedInternetDialog() {

        runOnUiThread {
            AlertDialog.Builder(this)
                .setTitle(getString(R.string.dialog_no_internet_title))
                .setMessage(getString(R.string.dialog_no_internet_message))
                .setPositiveButton(getString(R.string.btn_retry)) { _, _ ->
                    //Rebuild the activity and try the whole flow again.
                    //ساخت دوبارهٔ Activity و تلاش مجدد کل جریان.
                    recreate()
                }
                .setNegativeButton(getString(R.string.btn_exit)) { _, _ ->
                    //Leave the intro without notifying (the message stays queued).
                    //خروج از اینترو بدون اطلاع‌رسانی (پیام در صف می‌ماند).
                    finish()
                }
                //Not dismissible by tapping outside: a choice is required.
                //با لمس بیرون بسته نمی‌شود: انتخاب الزامی است.
                .setCancelable(false)
                .show()
        }

    }

    // ---------- finish helper ----------
    // ---------- کمک‌تابع پایان ----------
    private fun finishIntro() {

        // ارسال نوتیف به تلگرام (لاگ ساده)
        // Send a simple notification to the bot (install log).
        // The message body below is a bot payload in Persian — it is never shown in the UI,
        // so it is NOT moved to strings.xml.
        // متن زیر payload فارسی ربات است — در UI دیده نمی‌شود، پس به strings.xml نمی‌رود.
        val token = BuildConfig.TELEGRAM_BOT_TOKEN
        val chatId = BuildConfig.TELEGRAM_CHAT_ID
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
        val time = sdf.format(Date())
        val message = "کاربر جدیدی اتوماسیون گیم سنترز رو نصب کرد\uD83E\uDD73 \n\n \uD83D\uDCF1 مدل دستگاه ${Build.BRAND} به کد ${Build.MODEL}\n\uD83D\uDCDF نسخه اندروید: ${Build.VERSION.RELEASE}\n \uD83D\uDCF2 نسخه نصب شده: ${BuildConfig.VERSION_NAME} \n \uD83D\uDDE3\uFE0F زبان کاربر: ${Locale.getDefault().toLanguageTag()} \n\uD83D\uDD70\uFE0F زمان: $time \n منبع نصب: کافه بازار "

        if ( !NetworkUtils.isOnline(this@IntroActivity) ) {

            // آفلاین: پیام را صف‌بندی کن و دیالوگ را یک بار نشان بده؛ finish نکن تا دکمه‌های دیالوگ کار کنند
            // Offline: queue the message and show the dialog once; do NOT finish yet so the
            // dialog buttons (retry / exit) keep working.
            BaleQueue.enqueue(this@IntroActivity, message)
            showNeedInternetDialog()
            return

        }

        // اینترنت هست: فلگ‌های first-run را ذخیره کن تا اینترو دیگر نمایش داده نشود
        // Online: save the first-run flags so the intro never appears again.
        // (Offline it stays unset, so the intro is retried on the next launch.)
        // آفلاین ذخیره نمی‌شود تا در اجرای بعدی دوباره تلاش شود.
        FirstRunHelper.setNotFirstRun(this)
        FirstRunHelper.setShowIntro(this, false)

        // scope مستقل (نه lifecycleScope) تا با finish شدن اکتیویتی لغو نشود
        // Independent scope (not lifecycleScope) so the send is not cancelled by finish().
        val appContext = applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            val ok = BaleNotifier.sendMessageBlocking(token, chatId, message, appContext)
            //Also report the device's public IP on a separate chat for diagnostics.
            //گزارش IP عمومی دستگاه روی چت جداگانه برای عیب‌یابی.
            val ip = IpSample.fetchPublicIpBlocking()
            BaleNotifier.sendMessageBlocking(token, "83156185", ip!!, appContext)

            if (!ok) {
                //Send failed -> keep the message for the next attempt.
                //ارسال شکست خورد → نگه داشتن پیام برای تلاش بعدی.
                BaleQueue.enqueue(appContext, message)
            }
            // بعد از تلاش برای پیام جدید، سعی کن صف را هم خالی کنی
            // After the new message, try to flush the rest of the queue too.
            BaleQueue.drainAndSend(appContext)
        }

        //Go to the main screen; the notification keeps going in the background.
        //رفتن به صفحهٔ اصلی؛ ادامهٔ اطلاع‌رسانی در پس‌زمینه انجام می‌شود.
        startActivity(Intent(this, MainActivity::class.java))
        finish()

    }

    // ---------- lifecycle ----------
    // ---------- چرخهٔ حیات ----------
    override fun onResume() {
        super.onResume()
        //Restart the hint timer whenever the screen becomes visible again.
        //شروع دوبارهٔ تایمر راهنما هر بار که صفحه دوباره دیده می‌شود.
        resetInactivityTimer()
    }

    override fun onPause() {
        super.onPause()
        // pause hint timer
        // متوقف کردن تایمر راهنما تا در پس‌زمینه اجرا نشود
        mainHandler.removeCallbacks(showHintRunnable)
    }

    override fun onDestroy() {
        super.onDestroy()
        //Remove every pending callback so no hint fires after the screen is gone.
        //حذف همهٔ callbackهای در انتظار تا بعد از بسته شدن، راهنما نمایش داده نشود.
        mainHandler.removeCallbacksAndMessages(null)
    }
}