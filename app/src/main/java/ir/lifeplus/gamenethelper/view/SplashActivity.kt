package ir.lifeplus.gamenethelper.view

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkRequest
import android.os.Bundle
import android.view.animation.AnimationUtils
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import ir.lifeplus.gamenethelper.IntroActivity
import ir.lifeplus.gamenethelper.R
import ir.lifeplus.gamenethelper.databinding.ActivitySplashBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.time.Duration.Companion.milliseconds

//Launcher activity: shows the animated splash, waits for the minimum time, flushes the
//offline message queue when the network comes up, then routes to IntroActivity (first run)
//or MainActivity (every later run).
//Activity آغازین: اسپلش متحرک را نشان می‌دهد، حداقل زمان را رعایت می‌کند، با برقرار شدن
//شبکه صف پیام‌ها را خالی می‌کند و بعد به IntroActivity (اولین اجرا) یا MainActivity (بقیهٔ اجراها) می‌رود.
class SplashActivity : AppCompatActivity() {

    // View binding for the splash activity layout
    // View binding لیوت اسپلش
    lateinit var _binding : ActivitySplashBinding

    // Minimum splash screen display time in milliseconds
    // حداقل زمان نمایش اسپلش بر حسب میلی‌ثانیه
    private val SPLASH_MIN_MS = 1500L
    // Maximum splash screen display time in milliseconds
    // حداکثر زمان نمایش اسپلش بر حسب میلی‌ثانیه
    private val SPLASH_MAX_MS = 4100L

    // Tag used for logging (if needed)
    // برچسب لاگ (در صورت نیاز)
    private val TAG = "SplashActivity"


    // Connectivity manager and callback for network state changes
    // ConnectivityManager و callback برای تغییرات وضعیت شبکه
    lateinit var cm : ConnectivityManager
    lateinit var callback : ConnectivityManager.NetworkCallback
    // Job reference for the loading animation / message coroutine so it can be cancelled
    // مرجع Job کوروتین انیمیشن/پیام بارگذاری تا قابل لغو باشد
    private var loadingJob: Job? = null

    @SuppressLint("MissingInflatedId")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Inflate the layout using view binding
        // ساخت لیوت با view binding
        _binding = ActivitySplashBinding.inflate(layoutInflater)
        setContentView(_binding.root)


        // Start the Lottie animation defined in the layout (LottieAnimationView)
        // شروع انیمیشن Lottie تعریف‌شده در لیوت (LottieAnimationView)
        _binding.lottieLoader.playAnimation()

        // رنگ انیمیشن لوتی از رنگ محتوای سطح تم پیروی می‌کند (روز: تیره، شب: روشن)
        // Lottie colour follows the theme's on-surface colour (dark in day, light at night),
        // so the loader stays visible in both modes.
        val ta = theme.obtainStyledAttributes(intArrayOf(com.google.android.material.R.attr.colorOnSurface))
        val contentColor = try { ta.getColor(0, android.graphics.Color.BLACK) } finally { ta.recycle() }
        _binding.lottieLoader.addValueCallback(
            com.airbnb.lottie.model.KeyPath("**"),
            com.airbnb.lottie.LottieProperty.COLOR_FILTER,
            com.airbnb.lottie.value.LottieValueCallback(
                android.graphics.PorterDuffColorFilter(contentColor, android.graphics.PorterDuff.Mode.SRC_IN)
            )
        )

        // Initialize ConnectivityManager to listen for network availability
        // راه‌اندازی ConnectivityManager برای شنیدن وضعیت شبکه
        cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val request = NetworkRequest.Builder().build()
        callback = object : ConnectivityManager.NetworkCallback() {

            override fun onAvailable(network: Network) {

                super.onAvailable(network)
                // When network becomes available, attempt to drain and send any queued Bale messages
                // وقتی شبکه در دسترس شد، پیام‌های ذخیره‌شدهٔ Bale ارسال می‌شوند
                BaleQueue.drainAndSend(this@SplashActivity)

            }

        }

        // Register the network callback to receive connectivity updates
        // ثبت callback شبکه برای دریافت تغییرات اتصال
        cm.registerNetworkCallback(request, callback)

// کد غیرفعال‌شده: انیمیشن چرخش لوگو (در نسخهٔ فعلی استفاده نمی‌شود)
// Disabled code: logo rotation animation (not used in the current version).
//        val rotate = AnimationUtils.loadAnimation(this,R.anim.rotate_logo)
//        _binding.logo.startAnimation(rotate)

        // Prepare a list of loading messages to show on the splash screen
        // فهرست پیام‌های بارگذاری که روی اسپلش چرخشی نمایش داده می‌شوند
        val messages = listOf<String>(
            getString(R.string.loading_msg1),
            getString(R.string.loading_msg2),
            getString(R.string.loading_msg3),
            getString(R.string.loading_msg4),
        )

        // Record start time to ensure minimum splash duration
        // ثبت زمان شروع برای رعایت حداقل زمان اسپلش
        val start = System.currentTimeMillis()
        lifecycleScope.launch {
            // Load theme and data on IO dispatcher if needed (placeholder for IO work)
            // در صورت نیاز، خواندن تم و داده روی dispatcher مربوط به IO (فعلاً جای‌نگهدار)
            withContext(Dispatchers.IO) {
                // loadThemeAndData() -> read theme from DB or SharedPreferences
                // loadThemeAndData() -> خواندن تم از دیتابیس یا SharedPreferences
                // Example: Thread.sleep(200) // simulation
                // مثال: Thread.sleep(200) // شبیه‌سازی

                // Launch a coroutine to animate the loading text and cycle helper messages
                // اجرای کوروتین برای انیمیشن متن بارگذاری و چرخش پیام‌ها
                loadingJob = lifecycleScope.launch {

                    val startTime = System.currentTimeMillis()
                    var idx = 0

                    // Loop until coroutine is cancelled or maximum splash time is reached
                    // حلقه تا وقتی کوروتین لغو شود یا حداکثر زمان اسپلش برسد
                    while (isActive && System.currentTimeMillis() - startTime < SPLASH_MAX_MS) {

                        // Play fade-out animation on the loading message on the main thread
                        // اجرای انیمیشن محو شدن روی متن بارگذاری در thread اصلی
                        withContext(Dispatchers.Main){

                            _binding.loadingMessage.startAnimation(AnimationUtils.loadAnimation(this@SplashActivity,R.anim.fade_out))

                        }
                        // Wait for the fade-out animation duration before changing text
                        // صبر به اندازهٔ مدت انیمیشن محو شدن قبل از عوض کردن متن
                        delay(AnimationUtils.loadAnimation(this@SplashActivity,R.anim.fade_out).duration.milliseconds)

                        // Update the loading message text and play fade-in animation on the main thread
                        // عوض کردن متن و اجرای انیمیشن ظاهر شدن در thread اصلی
                        withContext(Dispatchers.Main){

                            _binding.loadingMessage.text = messages[idx % messages.size]
                            _binding.loadingMessage.startAnimation(AnimationUtils.loadAnimation(this@SplashActivity,R.anim.fade_in))

                        }

                        idx++
                        // Pause between message changes
                        // مکث بین تغییر پیام‌ها
                        delay(800L.milliseconds)

                        // Ensure we show the splash for at least the minimum time and at least two message cycles
                        // مطمئن شو اسپلش حداقل به حداقل زمان و حداقل دو چرخهٔ پیام نمایش داده شود
                        if (System.currentTimeMillis() - startTime >= SPLASH_MIN_MS && idx >= 2) break

                    }

                    // Clear animations and add a short delay before finishing the splash sequence
                    // پاک کردن انیمیشن‌ها و یک مکث کوتاه قبل از پایان اسپلش
                    withContext(Dispatchers.Main){

                        _binding.loadingMessage.clearAnimation()

//                        _binding.logo.clearAnimation() // کد غیرفعال‌شده: پاک کردن انیمیشن لوگو / disabled: clear logo animation
                        delay(250L.milliseconds)

                    }

                }

            }

            // Ensure the splash screen is visible for at least SPLASH_MIN_MS
            // رعایت حداقل زمان دیده شدن اسپلش
            val elapsed = System.currentTimeMillis() - start
            val wait = if (elapsed < SPLASH_MIN_MS) SPLASH_MIN_MS - elapsed else 0L
            delay(wait.milliseconds)

            // Check whether this is the first run after installation
            // بررسی اینکه آیا اولین اجرا بعد از نصب است
            if (FirstRunHelper.isFirstRun(this@SplashActivity)) {

                if (FirstRunHelper.shouldShowIntro(this@SplashActivity)) {

                    // If intro should be shown on first run, navigate to IntroActivity
                    // اگر اینترو باید در اولین اجرا نمایش داده شود، رفتن به IntroActivity
                    showIntro()

                } else {

                    // Mark as not first run and navigate to main activity
                    // علامت‌گذاری پایان اولین اجرا و رفتن به صفحهٔ اصلی
                    FirstRunHelper.setNotFirstRun(this@SplashActivity)
                    navigateToMain()

                }

            } else {

                // Not first run: go directly to main activity
                // غیر از اولین اجرا: مستقیم به صفحهٔ اصلی
                navigateToMain()

            }

        }

    }

    // Start MainActivity and finish the splash activity
    // باز کردن MainActivity و بستن اسپلش
    fun navigateToMain() {

        //Privacy gate: the app must not open before the policy is accepted. This also
        //covers users who installed before this dialog existed (they come through here
        //on their next launch); new users see it after "شروع" in IntroActivity.
        //دروازهٔ حریم خصوصی: اپ نباید قبل از پذیرش سیاست باز شود. این مورد کاربرانی
        //را هم پوشش می‌دهد که قبل از وجود این دیالوگ نصب کرده‌اند (در اجرای بعدی از
        //همین‌جا رد می‌شوند)؛ کاربران جدید آن را بعد از «شروع» در IntroActivity می‌بینند.
        if (FirstRunHelper.isPrivacyAccepted(this)) {
            startActivity(Intent(this, MainActivity::class.java))
            finish()
        } else {
            PrivacyConsentDialog.show(this) {
                startActivity(Intent(this, MainActivity::class.java))
                finish()
            }
        }

    }

    // Start IntroActivity (used for first-run onboarding) and finish splash
    // باز کردن IntroActivity (تور اولین اجرا) و بستن اسپلش
    private fun showIntro() {

        startActivity(Intent(this, IntroActivity::class.java))
        finish()

    }

    override fun onDestroy() {
        super.onDestroy()

        // Cancel the loading coroutine if it's still running to avoid leaks
        // لغو کوروتین بارگذاری اگر هنوز در حال اجراست تا نشتی پیش نیاید
        try {
            loadingJob?.cancel()
        } catch (e: Exception) { }
        // Unregister the network callback to avoid leaking the ConnectivityManager listener
        // حذف callback شبکه تا شنوندهٔ ConnectivityManager نشتی ندهد
        try {
            cm.unregisterNetworkCallback(callback)
        } catch (e: Exception) { }

    }

}
