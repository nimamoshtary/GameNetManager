package ir.lifeplus.gamenethelper.view

import android.content.Context
import android.util.Log
import ir.lifeplus.gamenethelper.view.utils.ErrorReporter
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

//Sends one message to the Bale/Telegram bot API with OkHttp, blocking the calling thread.
//یک پیام را با OkHttp به API ربات Bale/Telegram می‌فرستد و thread صداکننده را معطل می‌کند.
object BaleNotifier {
    private const val TAG = "TelegramNotifier"
    private const val TELEGRAM_API_BASE = "https://tapi.bale.ai/bot"

    // تابع بلوکینگ که نتیجه ارسال را برمی‌گرداند
    // این تابع باید در IO thread یا از Coroutine با Dispatchers.IO فراخوانی شود
    // Blocking function that returns whether the send succeeded.
    // MUST be called from an IO thread or a coroutine with Dispatchers.IO,
    // otherwise it freezes the UI thread.
    // تابع بلوکینگ؛ باید در thread جدا یا coroutine با Dispatchers.IO صدا زده شود.
    fun sendMessageBlocking(token: String, chatId: String, message: String, context: Context): Boolean {

        //Blank credentials -> nothing to send; log and give up (no exception).
        //اطلاعات خالی بود → چیزی برای فرستادن نیست؛ فقط لاگ و بازگشت (بدون exception).
        if (token.isBlank() || chatId.isBlank()) {

            Log.w(TAG, "sendMessageBlocking: token or chatId blank")
            return false

        }

        val client = OkHttpClient()
        val url = "$TELEGRAM_API_BASE$token/sendMessage"
        val formBody = FormBody.Builder()
            .add("chat_id", chatId)
            .add("text", message)
            .build()

        val request = Request.Builder()
            .url(url)
            .post(formBody)
            .build()

        //POST form with chat_id + text; .use{} closes the response body automatically.
        //POST با فرم chat_id + text؛ متد .use{} بدنٔ پاسخ را خودکار می‌بندد.
        return try {
            client.newCall(request).execute().use { response ->
                val body = response.body?.string()
                if (!response.isSuccessful) {
                    Log.w(TAG, "sendMessageBlocking failed: code=${response.code} body=$body")
                    false
                } else {
                    Log.d(TAG, "sendMessageBlocking success body=$body")
                    true
                }
            }
        } catch (e: IOException) {
            //Network problem: report it (fire-and-forget) and keep the caller alive.
            //مشکل شبکه: گزارش داده می‌شود (بدون انتظار پاسخ) و فراخواننده از بین نمی‌رود.
            Log.w(TAG, "sendMessageBlocking io exception: ${e.localizedMessage}")
            ErrorReporter.reportError(context,e,"sendMessageBlocking io exception")
            false
        } catch (e: Exception) {
            //Any other failure is swallowed so a bad message can never crash the app.
            //هر خطای دیگری نادیده گرفته می‌شود تا یک پیام خراب هرگز اپ را نیندازد.
            Log.w(TAG, "sendMessageBlocking exception: ${e.localizedMessage}")
            false
        }
    }

    // نگه داشتن تابع async قبلی برای مواردی که می‌خواهی بدون صف ارسال کنی
    // Keeps the old async helper for sends that must bypass the queue.
    fun notifyInstallAsync(token: String, chatId: String, message: String, context: Context) {
        // همان پیاده‌سازی قبلی یا می‌توانی از CoroutineScope(Dispatchers.IO).launch { sendMessageBlocking(...) }
        // Same implementation as before, or a CoroutineScope(Dispatchers.IO).launch { ... }.
        // A raw thread is used so it works without a coroutine scope here.
        // اینجا از thread خام استفاده شده تا بدون scope کار کند.
        Thread {
            sendMessageBlocking(token, chatId, message, context)
        }.start()
    }
}