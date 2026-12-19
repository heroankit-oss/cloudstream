package com.lagradost.cloudstream3.network

import android.content.Context
import androidx.preference.PreferenceManager
import com.lagradost.cloudstream3.R
import com.lagradost.cloudstream3.USER_AGENT
import com.lagradost.cloudstream3.mvvm.safe
import com.lagradost.nicehttp.Requests
import com.lagradost.nicehttp.ignoreAllSSLErrors
import okhttp3.Cache
import okhttp3.Headers
import okhttp3.Headers.Companion.toHeaders
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import org.conscrypt.Conscrypt
import java.io.File
import java.io.IOException
import java.security.Security

// Backwards compatible constructor, mark as deprecated later
fun Requests.initClient(context: Context) {
    this.initClient(context, false)
}

private data class ClientConfig(val ignoreSSL: Boolean, val dns: Int, val customDns: String?)

private val builtConfigs = java.util.WeakHashMap<Requests, ClientConfig>()

/** One OkHttp [Cache] per directory, shared by every client rebuilt for that directory.
 * OkHttp requires that only one Cache instance ever owns a directory: creating a second
 * one (for the insecure client, or on every Activity recreation) corrupts the journal
 * and causes intermittent "cache is closed" network failures. */
private val sharedCaches = mutableMapOf<String, Cache>()

private fun sharedHttpCache(context: Context, name: String): Cache =
    synchronized(sharedCaches) {
        sharedCaches.getOrPut(name) {
            Cache(
                directory = File(context.cacheDir, name),
                maxSize = 50L * 1024L * 1024L // 50 MiB
            )
        }
    }

/** Only use ignoreSSL if you know what you are doing*/
fun Requests.initClient(context: Context, ignoreSSL: Boolean = false) {
    val settingsManager = PreferenceManager.getDefaultSharedPreferences(context)
    val dns = settingsManager.getInt(context.getString(R.string.dns_key), 0)
    val customDns = settingsManager.getString("custom_dns_over_https_url", null)
    synchronized(builtConfigs) {
        // Rebuilding the client on every Activity recreation (theme/language change)
        // leaks the old client's threads and dispatcher and rebuilds identical settings.
        // Only rebuild when the network settings actually changed.
        if (builtConfigs[this] == ClientConfig(ignoreSSL, dns, customDns)) return
        this.baseClient = buildDefaultClient(context, ignoreSSL)
        builtConfigs[this] = ClientConfig(ignoreSSL, dns, customDns)
    }
}


// Backwards compatible constructor, mark as deprecated later
fun buildDefaultClient(context: Context): OkHttpClient {
    return buildDefaultClient(context, false)
}

/** Only use ignoreSSL if you know what you are doing*/
fun buildDefaultClient(context: Context, ignoreSSL: Boolean = false): OkHttpClient {
    safe { Security.insertProviderAt(Conscrypt.newProvider(), 1) }
    
    val settingsManager = PreferenceManager.getDefaultSharedPreferences(context)
    val dns = settingsManager.getInt(context.getString(R.string.dns_key), 0)
    val baseClient = OkHttpClient.Builder()
        // Has to be the first interceptor, to see what the ones added after it throw, like an
        // extension's own. OkHttp passes an IOException on to the caller, but throws anything
        // else again on its own thread, where nothing can catch it and the app crashes.
        .addInterceptor { chain ->
            try {
                chain.proceed(chain.request())
            } catch (e: IOException) {
                throw e
            } catch (t: Throwable) {
                throw IOException(t)
            }
        }
        .followRedirects(true)
        .followSslRedirects(true)
        .apply {
            if (ignoreSSL) {
                ignoreAllSSLErrors()
            }
        }
        .cache(
            // Note that you need to add a ResponseInterceptor to make this 100% active.
            // The server response dictates if and when stuff should be cached.
            // Each logical client (normal / insecure) gets its own directory, and the
            // Cache instance itself is shared across rebuilt clients, see sharedHttpCache.
            sharedHttpCache(
                context,
                if (ignoreSSL) "http_cache_insecure" else "http_cache"
            )
        ).apply {
            when (dns) {
                1 -> addGoogleDns()
                2 -> addCloudFlareDns()
//                3 -> addOpenDns()
                4 -> addAdGuardDns()
                5 -> addDNSWatchDns()
                6 -> addQuad9Dns()
                7 -> addDnsSbDns()
                8 -> addCanadianShieldDns()
                9 -> {
                    val customUrl = settingsManager.getString("custom_dns_over_https_url", null)
                    // The value is validated when it is saved, but an old or restored install
                    // may still hold something unparsable: skip (and clear) it instead of
                    // throwing here and crashing on every app launch.
                    val parsed = customUrl?.trim()?.toHttpUrlOrNull()
                    if (parsed != null) {
                        addCustomDns(parsed.toString())
                    } else if (!customUrl.isNullOrBlank()) {
                        settingsManager.edit().remove("custom_dns_over_https_url").apply()
                    }
                }
            }
        }
        // Needs to be build as otherwise the other builders will change this object
        .build()
    return baseClient
}

private val DEFAULT_HEADERS = mapOf("user-agent" to USER_AGENT)

/**
 * Set headers > Set cookies > Default headers > Default Cookies
 * TODO REMOVE AND REPLACE WITH NICEHTTP
 */
fun getHeaders(
    headers: Map<String, String>,
    cookie: Map<String, String>
): Headers {
    val cookieMap =
        if (cookie.isNotEmpty()) mapOf(
            "Cookie" to cookie.entries.joinToString(" ") {
                "${it.key}=${it.value};"
            }) else mapOf()
    val tempHeaders = (DEFAULT_HEADERS + headers + cookieMap)
    return tempHeaders.toHeaders()
}