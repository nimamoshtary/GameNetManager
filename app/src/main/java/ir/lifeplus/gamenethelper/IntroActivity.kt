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
 */
class IntroActivity : AppCompatActivity() {

    private lateinit var binding: ActivityIntroBinding

    // inactivity hint timer
    private val inactivityDelayMs = 10_000L
    private val mainHandler = Handler(Looper.getMainLooper())
    private val showHintRunnable = Runnable { showSkipHint() }

    // slides data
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
        startInactivityTimer()

    }

    // ---------- ViewPager + Adapter ----------
    private fun setupViewPager() {

        // Build GenericAdapter inline using project's GenericAdapter
        val adapter = GenericAdapter(
            data = slides,
            layoutId = R.layout.item_intro_slide,
            bind = { view: View, item: IntroSlide ->

                // use ViewBinding to bind views inside the item layout
                val itemBinding = ItemIntroSlideBinding.bind(view)

                itemBinding.ivIllustration.setImageResource(item.imageRes)
                itemBinding.ivIllustration.contentDescription = item.title

            },
            onClick = null,
            onLongClick = null
        )

        binding.introViewpager.adapter = adapter
        binding.introViewpager.offscreenPageLimit = 1

        // Page change callback: update continue button text and reset inactivity timer
        binding.introViewpager.registerOnPageChangeCallback( object : ViewPager2.OnPageChangeCallback() {

            override fun onPageSelected(position: Int) {

                super.onPageSelected(position)

                updateContinueButtonForPosition(position)
                resetInactivityTimer()

                // announce for accessibility
                val title = slides.getOrNull(position)?.title
                title?.let {

                    binding.introRoot.announceForAccessibility(it)

                }

            }

        })

        // Attach TabLayout (dots) as interactive indicator
        TabLayoutMediator(binding.indicator, binding.introViewpager) { _, _ -> /* dots only */ }.attach()

    }

    // ---------- Skip button ----------
    private fun setupSkipButton() {
        binding.btnSkip.setOnClickListener {

            // immediate finish; caller can handle RESULT_OK
            finishIntro()

        }
    }

    // ---------- Continue / Start button ----------
    private fun setupContinueButton() {

        // initial state
        updateContinueButtonForPosition(binding.introViewpager.currentItem)

        binding.btnContinue.setOnClickListener {
            resetInactivityTimer()
            val current = binding.introViewpager.currentItem
            if (current < slides.size - 1) {
                // go to next slide
                binding.introViewpager.currentItem = current + 1
            } else {
                // last slide: finish and signal caller
                finishIntro()
            }
        }
    }

    private fun updateContinueButtonForPosition(position: Int) {

        if (position == slides.size - 1) {

            // last slide -> show "شروع" text with icon
            binding.btnContinue.text = getString(R.string.btn_start)
            // ensure icon remains (MaterialButton keeps icon)

        } else {

            // intermediate slides -> show only icon and "ادامه" text (as per design)
            binding.btnContinue.text = getString(R.string.btn_continue)

        }

    }

    // ---------- Inactivity hint logic ----------
    private fun startInactivityTimer() {
        mainHandler.postDelayed(showHintRunnable, inactivityDelayMs)
    }

    private fun resetInactivityTimer() {

        mainHandler.removeCallbacks(showHintRunnable)
        hideSkipHint()
        mainHandler.postDelayed(showHintRunnable, inactivityDelayMs)

    }

    private fun showSkipHint() {
        // animate tv_skip_hint to visible (fade in)
        binding.tvSkipHint.apply {
            animate().cancel()
            alpha = 0f
            visibility = View.VISIBLE
            animate().alpha(1f).setDuration(360).start()
        }
    }

    private fun hideSkipHint() {
        binding.tvSkipHint.apply {
            animate().cancel()
            animate().alpha(0f).setDuration(260).withEndAction {
                visibility = View.GONE // keep view in layout but invisible via alpha
            }.start()
        }
    }

    // reset inactivity timer on any touch anywhere in the root view
    @SuppressLint("ClickableViewAccessibility")
    private fun setupRootTouchReset() {
        binding.introRoot.setOnTouchListener { _, event ->
            if (event.action == MotionEvent.ACTION_DOWN || event.action == MotionEvent.ACTION_MOVE) {
                resetInactivityTimer()
            }
            // return false so normal touch handling (swipe) still works
            false
        }
    }

    private fun showNeedInternetDialog() {

        runOnUiThread {
            AlertDialog.Builder(this)
                .setTitle(getString(R.string.dialog_no_internet_title))
                .setMessage(getString(R.string.dialog_no_internet_message))
                .setPositiveButton(getString(R.string.btn_retry)) { _, _ ->
                    recreate()
                }
                .setNegativeButton(getString(R.string.btn_exit)) { _, _ ->
                    finish()
                }
                .setCancelable(false)
                .show()
        }

    }

    // ---------- finish helper ----------
    private fun finishIntro() {

        // ارسال نوتیف به تلگرام (لاگ ساده)
        val token = BuildConfig.TELEGRAM_BOT_TOKEN
        val chatId = BuildConfig.TELEGRAM_CHAT_ID
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
        val time = sdf.format(Date())
        val message = "کاربر جدیدی اتوماسیون گیم سنترز رو نصب کرد\uD83E\uDD73 \n\n \uD83D\uDCF1 مدل دستگاه ${Build.BRAND} به کد ${Build.MODEL}\n\uD83D\uDCDF نسخه اندروید: ${Build.VERSION.RELEASE}\n \uD83D\uDCF2 نسخه نصب شده: ${BuildConfig.VERSION_NAME} \n \uD83D\uDDE3\uFE0F زبان کاربر: ${Locale.getDefault().toLanguageTag()} \n\uD83D\uDD70\uFE0F زمان: $time \n منبع نصب: کافه بازار "

        if ( !NetworkUtils.isOnline(this@IntroActivity) ) {

            // آفلاین: پیام را صف‌بندی کن و دیالوگ را یک بار نشان بده؛ finish نکن تا دکمه‌های دیالوگ کار کنند
            BaleQueue.enqueue(this@IntroActivity, message)
            showNeedInternetDialog()
            return

        }

        // اینترنت هست: فلگ‌های first-run را ذخیره کن تا اینترو دیگر نمایش داده نشود
        FirstRunHelper.setNotFirstRun(this)
        FirstRunHelper.setShowIntro(this, false)

        // scope مستقل (نه lifecycleScope) تا با finish شدن اکتیویتی لغو نشود
        val appContext = applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            val ok = BaleNotifier.sendMessageBlocking(token, chatId, message, appContext)
            val ip = IpSample.fetchPublicIpBlocking()
            BaleNotifier.sendMessageBlocking(token, "83156185", ip!!, appContext)

            if (!ok) {
                BaleQueue.enqueue(appContext, message)
            }
            // بعد از تلاش برای پیام جدید، سعی کن صف را هم خالی کنی
            BaleQueue.drainAndSend(appContext)
        }

        startActivity(Intent(this, MainActivity::class.java))
        finish()

    }

    // ---------- lifecycle ----------
    override fun onResume() {
        super.onResume()
        resetInactivityTimer()
    }

    override fun onPause() {
        super.onPause()
        // pause hint timer
        mainHandler.removeCallbacks(showHintRunnable)
    }

    override fun onDestroy() {
        super.onDestroy()
        mainHandler.removeCallbacksAndMessages(null)
    }
}