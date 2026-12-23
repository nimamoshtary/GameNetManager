package ir.lifeplus.gamenethelper.view.utils

import android.util.Log
import okhttp3.OkHttpClient
import okhttp3.Request
import okio.IOException
import java.util.concurrent.TimeUnit

//Fetches the device's public IP address with a short timeout, trying several services
//in priority order (some are filtered in Iran). Used by ErrorReporter for crash reports.
//آدرس IP عمومی دستگاه را با timeout کوتاه و از چند سرویس (به ترتیب اولویت، بعضی فیلتر‌اند)
//می‌گیرد. توسط ErrorReporter برای گزارش خطا استفاده می‌شود.
object IpSample {

    private const val TAG = "IpSample"

    //Shared client; 8s timeouts so a dead endpoint cannot hang the report.
    //کلاینت مشترک؛ timeout هشت ثانیه‌ای تا سرویس مرده گزارش را معطل نکند.
    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    // سرویس‌های جایگزین به ترتیب اولویت؛ بعضی از آن‌ها در ایران فیلتر هستند
    // Fallback services in priority order; some of them are filtered in Iran.
    // سرویس‌های جایگزین به ترتیب اولویت؛ بعضی از آن‌ها در ایران فیلتر هستند
    private val ENDPOINTS = listOf(
        Endpoint("https://checkip.amazonaws.com", plain = true),
        Endpoint("https://icanhazip.com", plain = true),
        Endpoint("https://www.cloudflare.com/cdn-cgi/trace", plain = false, prefix = "ip="),
        Endpoint("https://api.ipify.org", plain = true),
    )

    //plain = the body IS the ip; otherwise the ip sits on a line starting with "prefix".
    //plain = خودِ بدنٔ پاسخ IP است؛ در غیر این صورت IP روی خطی با پیشوند "prefix" است.
    private class Endpoint(
        val url: String,
        val plain: Boolean,
        val prefix: String? = null,
    )

    //تلاش برای گرفتن آی پی عمومی از اولین سرویسی که جواب بدهد
    //Try each endpoint in order and return the first valid IP; null if all fail.
    //هر سرویس را به نوبت امتحان می‌کند و اولین IP معتبر را برمی‌گرداند؛ اگر همه شکست بخورند null.
    fun fetchPublicIpBlocking(): String? {

        //Each endpoint failure is swallowed so the loop can try the next one.
        //خطای هر سرویس نادیده گرفته می‌شود تا حلقه سراغ بعدی برود.
        for (endpoint in ENDPOINTS) {
            try {
                val req = Request.Builder()
                    .url(endpoint.url)
                    .header("User-Agent", "Mozilla/5.0")
                    .get()
                    .build()

                client.newCall(req).execute().use { response ->

                    if (!response.isSuccessful) {
                        Log.w(TAG, "fetchPublicIp ${endpoint.url} code=${response.code}")
                        return@use
                    }

                    val body = response.body?.string()?.trim() ?: return@use
                    val ip = if (endpoint.plain) body else {
                        body.lineSequence()
                            .firstOrNull { it.startsWith(endpoint.prefix ?: "") }
                            ?.removePrefix(endpoint.prefix ?: "")
                            ?.trim()
                    }

                    if (!ip.isNullOrEmpty()) {
                        Log.d(TAG, "fetchPublicIp ok from ${endpoint.url}: $ip")
                        return ip
                    }

                }

            } catch (e: IOException) {
                Log.w(TAG, "fetchPublicIp ${endpoint.url} io ${e.localizedMessage}")
            } catch (e: Exception) {
                Log.w(TAG, "fetchPublicIp ${endpoint.url} ${e.localizedMessage}")
            }
        }

        //Nothing worked -> the caller reports "unknown" instead of failing.
        //هیچ سرویسی جواب نداد → صداکننده «unknown» را ثبت می‌کند و خطا نمی‌گیرد.
        Log.w(TAG, "fetchPublicIp: all endpoints failed")
        return null

    }

}
