package ir.lifeplus.gamenethelper.view.utils

import android.content.Context
import android.os.Build
import android.util.Log
import ir.lifeplus.gamenethelper.view.BaleQueue
import ir.lifeplus.gamenethelper.view.FirstRunHelper
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

//App-wide crash/error reporter: formats the error with device info and puts it in the
//offline queue (BaleQueue) to be sent to the bot later. Nothing here is allowed to throw,
//so reporting an error can never cause a second crash.
//گزارش‌گر خطای سراسری اپ: خطا را همراه اطلاعات دستگاه قالب‌بندی و در صف آفلاین
//(BaleQueue) می‌گذارد تا بعداً برای ربات فرستاده شود. هیچ بخشی نباید exception بدهد،
//پس گزارش خطا هرگز باعث کرش دوم نمی‌شود.
object ErrorReporter {
    private const val TAG = "ErrorReporter"

    /**
     * لاگ خطا را قالب‌بندی و enqueue می‌کند.
     * throwable می‌تواند null باشد و فقط message ارسال شود.
     * stacktrace تا حد معقولی کوتاه می‌شود.
     *
     * Formats the error and enqueues it. throwable may be null and only the
     * message is sent. The stack trace is trimmed to a reasonable length.
     * Runs on Dispatchers.IO so the caller is never blocked.
     */
    fun reportError(context: Context, throwable: Throwable?, extraMessage: String? = null) {
        //User opt-out (Settings -> "ارسال گزارش خطا"): drop the report before any work
        //starts, so nothing is fetched and nothing is queued
        //opt-out کاربر (تنظیمات ← «ارسال گزارش خطا»): گزارش قبل از شروع هر کاری
        //انداخته می‌شود، پس نه چیزی دریافت می‌شود نه در صف می‌رود
        if (!FirstRunHelper.isErrorReportEnabled(context)) {
            Log.d(TAG, "error reporting is off; report dropped")
            return
        }
        //No privacy consent yet (first run before the dialog, or the user declined)
        //-> not a single byte may leave the device.
        //هنوز موافقت حریم خصوصی داده نشده (اولین اجرا قبل از دیالوگ، یا انصراف کاربر)
        //→ حتی یک بایت هم نباید از دستگاه خارج شود.
        if (!FirstRunHelper.isPrivacyAccepted(context)) {
            Log.d(TAG, "privacy consent missing; report dropped")
            return
        }

        //All work (network lookup + queue write) happens off the main thread.
        //همهٔ کارها (جستجوی IP + نوشتن در صف) خارج از thread اصلی انجام می‌شود.
        CoroutineScope(Dispatchers.IO).launch {
            try {
                //Timestamp of the report; readable format, not the yyyy-MM-dd data key.
                //زمان گزارش؛ قالب خوانا است، نه کلید دادهٔ yyyy-MM-dd.
                val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
                val time = sdf.format(Date())

                //Device/app facts added to every report so bugs can be reproduced.
                //اطلاعات دستگاه/اپ که به هر گزارش اضافه می‌شود تا باگ قابل بازتولید باشد.
                val deviceModel = Build.MODEL ?: "unknown"
                val deviceBrand = Build.MANUFACTURER ?: "unknown"
                val androidVer = Build.VERSION.RELEASE ?: "unknown"
                val lang = Locale.getDefault().language ?: "unknown"
                val appVer = try {
                    val pi = context.packageManager.getPackageInfo(context.packageName, 0)
                    pi.versionName ?: "unknown"
                } catch (e: Exception) { "unknown" }

                // stacktrace محدود شده
                // Trimmed stack trace: long traces are cut so the message stays sendable.
                // stacktrace محدود شده تا پیام قابل ارسال بماند.
                val sw = StringWriter()
                if (throwable != null) {
                    throwable.printStackTrace(PrintWriter(sw))
                }
                val stack = sw.toString().take(2000) // حداکثر 2000 کاراکتر

                // IP (سعی می‌کنیم public IP بگیریم؛ اگر نشد "unknown")
                // Best-effort public IP; failure only means "unknown" in the report.
                // IP (سعی می‌کنیم public IP بگیریم؛ اگر نشد "unknown")
                val ip = IpSample.fetchPublicIpBlocking() ?: "unknown"

                // Report body. The Persian labels below are part of the payload sent to
                // the bot — the user never sees them, so they are NOT moved to strings.xml.
                // متن گزارش؛ برچسب‌های فارسی زیر بخشی از payload ارسالی به ربات‌اند —
                // کاربر آن‌ها را نمی‌بیند، پس به strings.xml منتقل نمی‌شوند.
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

                //Hand the report to the outbox; sending happens when the network is up.
                //سپردن گزارش به صندوق خروجی؛ ارسال وقتی شبکه برقرار شود.
                BaleQueue.enqueue(context, text)
                Log.d(TAG, "reportError enqueued")

            } catch (e: Exception) {

                //Last line of defence: log and drop the failure, never rethrow.
                //آخرین خط دفاع: فقط لاگ و رد کردن خطا؛ هرگز دوباره throw نشود.
                Log.w(TAG, "reportError failed: ${e.localizedMessage}")

            }
        }
    }
}