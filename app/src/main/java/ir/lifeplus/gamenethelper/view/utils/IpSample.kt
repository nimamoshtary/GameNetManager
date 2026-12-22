package ir.lifeplus.gamenethelper.view.utils

import android.util.Log
import okhttp3.OkHttpClient
import okhttp3.Request
import okio.IOException
import java.util.concurrent.TimeUnit

object IpSample {

    private const val TAG = "IpSample"

    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    // سرویس‌های جایگزین به ترتیب اولویت؛ بعضی از آن‌ها در ایران فیلتر هستند
    private val ENDPOINTS = listOf(
        Endpoint("https://checkip.amazonaws.com", plain = true),
        Endpoint("https://icanhazip.com", plain = true),
        Endpoint("https://www.cloudflare.com/cdn-cgi/trace", plain = false, prefix = "ip="),
        Endpoint("https://api.ipify.org", plain = true),
    )

    private class Endpoint(
        val url: String,
        val plain: Boolean,
        val prefix: String? = null,
    )

    //تلاش برای گرفتن آی پی عمومی از اولین سرویسی که جواب بدهد
    fun fetchPublicIpBlocking(): String? {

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

        Log.w(TAG, "fetchPublicIp: all endpoints failed")
        return null

    }

}
