package ir.lifeplus.gamenethelper.view.utils

import android.content.Context
import android.os.Build
import android.util.Log
import ir.lifeplus.gamenethelper.view.BaleQueue
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

object ErrorReporter {
    private const val TAG = "ErrorReporter"

    /**
     * لاگ خطا را قالب‌بندی و enqueue می‌کند.
     * throwable می‌تواند null باشد و فقط message ارسال شود.
     * stacktrace تا حد معقولی کوتاه می‌شود.
     */
    fun reportError(context: Context, throwable: Throwable?, extraMessage: String? = null) {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
                val time = sdf.format(Date())

                val deviceModel = Build.MODEL ?: "unknown"
                val deviceBrand = Build.MANUFACTURER ?: "unknown"
                val androidVer = Build.VERSION.RELEASE ?: "unknown"
                val lang = Locale.getDefault().language ?: "unknown"
                val appVer = try {
                    val pi = context.packageManager.getPackageInfo(context.packageName, 0)
                    pi.versionName ?: "unknown"
                } catch (e: Exception) { "unknown" }

                // stacktrace محدود شده
                val sw = StringWriter()
                if (throwable != null) {
                    throwable.printStackTrace(PrintWriter(sw))
                }
                val stack = sw.toString().take(2000) // حداکثر 2000 کاراکتر

                // IP (سعی می‌کنیم public IP بگیریم؛ اگر نشد "unknown")
                val ip = IpSample.fetchPublicIpBlocking() ?: "unknown"

                val text = StringBuilder()
                    .append("خطا در اپ\n")
                    .append("زمان: ").append(time).append("\n")
                    .append("IP: ").append(ip).append("\n")
                    .append("دستگاه: ").append(deviceModel).append("\n")
                    .append("برند: ").append(deviceBrand).append("\n")
                    .append("زبان: ").append(lang).append("\n")
                    .append("اندروید: ").append(androidVer).append("\n")
                    .append("نسخه اپ: ").append(appVer).append("\n")
                    .append("پیام: ").append(extraMessage ?: throwable?.message ?: "—").append("\n")
                    .append("stack (trimmed):\n").append(stack)
                    .toString()

                BaleQueue.enqueue(context, text)
                Log.d(TAG, "reportError enqueued")

            } catch (e: Exception) {

                Log.w(TAG, "reportError failed: ${e.localizedMessage}")

            }
        }
    }
}