package ir.lifeplus.gamenethelper.view

import android.content.Context
import android.util.Log
import ir.lifeplus.gamenethelper.BuildConfig
import org.json.JSONArray
import org.json.JSONException

//Offline outbox for bot messages: messages are stored as a JSON array in SharedPreferences
//and flushed one by one when the network is back (see drainAndSend).
//صندوق خروجی پیام‌ها برای حالت آفلاین: پیام‌ها به‌صورت آرایهٔ JSON در SharedPreferences
//ذخیره می‌شوند و وقتی شبکه برگشت تک‌تک ارسال می‌شوند (drainAndSend را ببین).
object BaleQueue {

    //SharedPreferences file and key holding the JSON array of pending messages.
    //نام فایل و کلید SharedPreferences که آرایهٔ JSON پیام‌های در انتظار را نگه می‌دارد.
    private const val PREFS = "telegram_queue_prefs"
    private const val KEY_QUEUE = "telegram_queue"
    private const val TAG = "TelegramQueue"

    //افزودن ژیام به انتهای صف
    //Append a message to the end of the queue (never throws; errors are only logged).
    //افزودن پیام به انتهای صف (هرگز exception نمی‌دهد؛ خطا فقط لاگ می‌شود).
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
    // Read the whole queue as a list of strings (empty list if the stored JSON is broken).
    // خواندن کل صف به‌صورت لیست رشته (اگر JSON خراب باشد، لیست خالی).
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
    // Drop every queued message (used when the user declines the privacy policy:
    // those messages were collected before any consent and must never be sent).
    // حذف همهٔ پیام‌های صف (وقتی کاربر از سیاست حریم خصوصی انصراف می‌دهد:
    // این پیام‌ها قبل از هر موافقتی جمع شده‌اند و نباید هرگز ارسال شوند).
    fun clearAll(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.edit().remove(KEY_QUEUE).apply()
        Log.d(TAG, "Cleared queue")
    }

    // تلاش برای ارسال همه پیام‌ها در صف
    // این تابع پیام‌ها را یکی‌یکی ارسال می‌کند؛ در صورت موفقیت حذف می‌شوند؛ در غیر این صورت نگه داشته می‌شوند.
    // Try to send every queued message: each one is sent one by one; on success it is
    // dropped, on failure it is kept for the next attempt.
    // ارسال تک‌تک پیام‌ها؛ موفق → حذف، ناموفق → نگه داشته می‌شود.
    fun drainAndSend(context: Context) {
        //No privacy consent (first run before the dialog, or the user declined)
        //-> nothing may leave the device, not even a message already in the queue.
        //هنوز موافقت حریم خصوصی داده نشده (اولین اجرا قبل از دیالوگ، یا انصراف کاربر)
        //→ هیچ‌چیز نباید از دستگاه خارج شود، حتی پیامی که از قبل در صف است.
        if (!FirstRunHelper.isPrivacyAccepted(context)) {
            Log.d(TAG, "drainAndSend: privacy consent missing; queue kept, nothing sent")
            return
        }

        val list = readAll(context)
        if (list.isEmpty()) {
            Log.d(TAG, "drainAndSend: queue empty")
            return
        }

        //No credentials in BuildConfig -> nothing can be sent; leave the queue untouched.
        //در BuildConfig اطلاعاتی نیست → چیزی قابل ارسال نیست؛ صف دست نخورده می‌ماند.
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
                    // Keep the message for the next attempt.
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
        // Rewrite the queue with only the messages that still failed; clear it when empty.
        // بازنویسی صف فقط با پیام‌های ناموفق؛ اگر خالی شد، کلید پاک می‌شود.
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