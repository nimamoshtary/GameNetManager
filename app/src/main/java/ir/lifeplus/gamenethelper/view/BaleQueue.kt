package ir.lifeplus.gamenethelper.view

import android.content.Context
import android.util.Log
import ir.lifeplus.gamenethelper.BuildConfig
import org.json.JSONArray
import org.json.JSONException

object BaleQueue {

    private const val PREFS = "telegram_queue_prefs"
    private const val KEY_QUEUE = "telegram_queue"
    private const val TAG = "TelegramQueue"

    //افزودن ژیام به انتهای صف
    fun enqueue(context: Context ,message: String) {
        try {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val current = prefs.getString(KEY_QUEUE, null)
            val arr = if ( current.isNullOrBlank() ) JSONArray() else JSONArray(current)
            arr.put(message)
            prefs.edit().putString(KEY_QUEUE, arr.toString()).apply()
            Log.d(TAG, "Enqueue message. queueSize=${arr.length()}")
        } catch (e: JSONException){
            Log.w(TAG, "enqueue json error: ${e.localizedMessage}")
        } catch (e: Exception){
            Log.w(TAG, "enqueue error: ${e.localizedMessage}")
        }
    }

    // خواندن صف به صورت لیست رشته‌ای
    private fun readAll(context: Context): MutableList<String> {
        val list = mutableListOf<String>()
        try {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val current = prefs.getString(KEY_QUEUE, null) ?: return list
            val arr = JSONArray(current)
            for (i in 0 until arr.length()) {
                list.add(arr.optString(i))
            }
        } catch (e: Exception) {
            Log.w(TAG, "readAll error: ${e.localizedMessage}")
        }
        return list
    }

    // پاک کردن کل صف
    private fun clearAll(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.edit().remove(KEY_QUEUE).apply()
        Log.d(TAG, "Cleared queue")
    }

    // تلاش برای ارسال همه پیام‌ها در صف
    // این تابع پیام‌ها را یکی‌یکی ارسال می‌کند؛ در صورت موفقیت حذف می‌شوند؛ در غیر این صورت نگه داشته می‌شوند.
    fun drainAndSend(context: Context) {
        val list = readAll(context)
        if (list.isEmpty()) {
            Log.d(TAG, "drainAndSend: queue empty")
            return
        }

        val token = BuildConfig.TELEGRAM_BOT_TOKEN
        val chatId = BuildConfig.TELEGRAM_CHAT_ID
        if (token.isBlank() || chatId.isBlank()) {
            Log.w(TAG, "drainAndSend: BuildConfig token/chatId blank; aborting")
            return
        }

        val remaining = mutableListOf<String>()
        for (msg in list) {
            try {
                val ok = BaleNotifier.sendMessageBlocking(token, chatId, msg, context)
                if (!ok) {
                    // نگه داشتن پیام برای تلاش بعدی
                    remaining.add(msg)
                } else {
                    Log.d(TAG, "drainAndSend: message sent")
                }
            } catch (e: Exception) {
                Log.w(TAG, "drainAndSend exception: ${e.localizedMessage}")
                remaining.add(msg)
            }
        }
        // نوشتن مجدد پیام‌های باقی‌مانده
        try {
            val arr = JSONArray()
            for (m in remaining) arr.put(m)
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            if (remaining.isEmpty()) prefs.edit().remove(KEY_QUEUE).apply()
            else prefs.edit().putString(KEY_QUEUE, arr.toString()).apply()
            Log.d(TAG, "drainAndSend finished. remaining=${remaining.size}")
        } catch (e: Exception) {
            Log.w(TAG, "drainAndSend save error: ${e.localizedMessage}")
        }
    }
}