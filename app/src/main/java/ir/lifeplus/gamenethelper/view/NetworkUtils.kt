package ir.lifeplus.gamenethelper.view

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities

//Small helper to answer one question: is the device online right now?
//کمک‌کوچک برای پاسخ به یک پرسش: آیا دستگاه الان به اینترنت وصل است؟
object NetworkUtils {

    //True when the active network reports the INTERNET capability (Wi-Fi or mobile data).
    //درست است وقتی شبکهٔ فعال قابلیت INTERNET را گزارش کند (وای‌فای یا دیتا).
    //Used before sending anything over the network so we never fire a request into the void.
    //قبل از هر ارسال شبکه‌ای استفاده می‌شود تا درخواست بی‌جهت ساخته نشود.
    fun isOnline(context: Context): Boolean {
        //Missing service or no active network -> treat as offline instead of crashing.
        //سرویس نبود یا شبکهٔ فعالی نبود → بدون کرش، آفلاین حساب می‌شود.
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}