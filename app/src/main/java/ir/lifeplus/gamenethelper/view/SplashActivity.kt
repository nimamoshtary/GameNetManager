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

class SplashActivity : AppCompatActivity() {

    // View binding for the splash activity layout
    lateinit var _binding : ActivitySplashBinding

    // Minimum splash screen display time in milliseconds
    private val SPLASH_MIN_MS = 1500L
    // Maximum splash screen display time in milliseconds
    private val SPLASH_MAX_MS = 4100L

    // Tag used for logging (if needed)
    private val TAG = "SplashActivity"


    // Connectivity manager and callback for network state changes
    lateinit var cm : ConnectivityManager
    lateinit var callback : ConnectivityManager.NetworkCallback
    // Job reference for the loading animation / message coroutine so it can be cancelled
    private var loadingJob: Job? = null

    @SuppressLint("MissingInflatedId")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Inflate the layout using view binding
        _binding = ActivitySplashBinding.inflate(layoutInflater)
        setContentView(_binding.root)


        // Start the Lottie animation defined in the layout (LottieAnimationView)
        _binding.lottieLoader.playAnimation()

        // رنگ انیمیشن لوتی از رنگ محتوای سطح تم پیروی می‌کند (روز: تیره، شب: روشن)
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
        cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val request = NetworkRequest.Builder().build()
        callback = object : ConnectivityManager.NetworkCallback() {

            override fun onAvailable(network: Network) {

                super.onAvailable(network)
                // When network becomes available, attempt to drain and send any queued Bale messages
                BaleQueue.drainAndSend(this@SplashActivity)

            }

        }

        // Register the network callback to receive connectivity updates
        cm.registerNetworkCallback(request, callback)

//        val rotate = AnimationUtils.loadAnimation(this,R.anim.rotate_logo)
//        _binding.logo.startAnimation(rotate)

        // Prepare a list of loading messages to show on the splash screen
        val messages = listOf<String>(
            getString(R.string.loading_msg1),
            getString(R.string.loading_msg2),
            getString(R.string.loading_msg3),
            getString(R.string.loading_msg4),
        )

        // Record start time to ensure minimum splash duration
        val start = System.currentTimeMillis()
        lifecycleScope.launch {
            // Load theme and data on IO dispatcher if needed (placeholder for IO work)
            withContext(Dispatchers.IO) {
                // loadThemeAndData() -> read theme from DB or SharedPreferences
                // Example: Thread.sleep(200) // simulation

                // Launch a coroutine to animate the loading text and cycle helper messages
                loadingJob = lifecycleScope.launch {

                    val startTime = System.currentTimeMillis()
                    var idx = 0

                    // Loop until coroutine is cancelled or maximum splash time is reached
                    while (isActive && System.currentTimeMillis() - startTime < SPLASH_MAX_MS) {

                        // Play fade-out animation on the loading message on the main thread
                        withContext(Dispatchers.Main){

                            _binding.loadingMessage.startAnimation(AnimationUtils.loadAnimation(this@SplashActivity,R.anim.fade_out))

                        }
                        // Wait for the fade-out animation duration before changing text
                        delay(AnimationUtils.loadAnimation(this@SplashActivity,R.anim.fade_out).duration.milliseconds)

                        // Update the loading message text and play fade-in animation on the main thread
                        withContext(Dispatchers.Main){

                            _binding.loadingMessage.text = messages[idx % messages.size]
                            _binding.loadingMessage.startAnimation(AnimationUtils.loadAnimation(this@SplashActivity,R.anim.fade_in))

                        }

                        idx++
                        // Pause between message changes
                        delay(800L.milliseconds)

                        // Ensure we show the splash for at least the minimum time and at least two message cycles
                        if (System.currentTimeMillis() - startTime >= SPLASH_MIN_MS && idx >= 2) break

                    }

                    // Clear animations and add a short delay before finishing the splash sequence
                    withContext(Dispatchers.Main){

                        _binding.loadingMessage.clearAnimation()

//                        _binding.logo.clearAnimation()
                        delay(250L.milliseconds)

                    }

                }

            }

            // Ensure the splash screen is visible for at least SPLASH_MIN_MS
            val elapsed = System.currentTimeMillis() - start
            val wait = if (elapsed < SPLASH_MIN_MS) SPLASH_MIN_MS - elapsed else 0L
            delay(wait.milliseconds)

            // Check whether this is the first run after installation
            if (FirstRunHelper.isFirstRun(this@SplashActivity)) {

                if (FirstRunHelper.shouldShowIntro(this@SplashActivity)) {

                    // If intro should be shown on first run, navigate to IntroActivity
                    showIntro()

                } else {

                    // Mark as not first run and navigate to main activity
                    FirstRunHelper.setNotFirstRun(this@SplashActivity)
                    navigateToMain()

                }

            } else {

                // Not first run: go directly to main activity
                navigateToMain()

            }

        }

    }

    // Start MainActivity and finish the splash activity
    fun navigateToMain() {

        startActivity(Intent(this, MainActivity::class.java))
        finish()

    }

    // Start IntroActivity (used for first-run onboarding) and finish splash
    private fun showIntro() {

        startActivity(Intent(this, IntroActivity::class.java))
        finish()

    }

    override fun onDestroy() {
        super.onDestroy()

        // Cancel the loading coroutine if it's still running to avoid leaks
        try {
            loadingJob?.cancel()
        } catch (e: Exception) { }
        // Unregister the network callback to avoid leaking the ConnectivityManager listener
        try {
            cm.unregisterNetworkCallback(callback)
        } catch (e: Exception) { }

    }

}
