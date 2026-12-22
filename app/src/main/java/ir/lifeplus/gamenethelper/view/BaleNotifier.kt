package ir.lifeplus.gamenethelper.view

import android.content.Context
import android.util.Log
import ir.lifeplus.gamenethelper.view.utils.ErrorReporter
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

object BaleNotifier {
    private const val TAG = "TelegramNotifier"
    private const val TELEGRAM_API_BASE = "https://tapi.bale.ai/bot"

    // تابع بلوکینگ که نتیجه ارسال را برمی‌گرداند
    // این تابع باید در IO thread یا از Coroutine با Dispatchers.IO فراخوانی شود
    fun sendMessageBlocking(token: String, chatId: String, message: String, context: Context): Boolean {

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
            Log.w(TAG, "sendMessageBlocking io exception: ${e.localizedMessage}")
            ErrorReporter.reportError(context,e,"sendMessageBlocking io exception")
            false
        } catch (e: Exception) {
            Log.w(TAG, "sendMessageBlocking exception: ${e.localizedMessage}")
            false
        }
    }

    // نگه داشتن تابع async قبلی برای مواردی که می‌خواهی بدون صف ارسال کنی
    fun notifyInstallAsync(token: String, chatId: String, message: String, context: Context) {
        // همان پیاده‌سازی قبلی یا می‌توانی از CoroutineScope(Dispatchers.IO).launch { sendMessageBlocking(...) }
        Thread {
            sendMessageBlocking(token, chatId, message, context)
        }.start()
    }
}