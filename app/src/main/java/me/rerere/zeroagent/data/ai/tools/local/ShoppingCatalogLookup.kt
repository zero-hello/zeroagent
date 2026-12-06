package me.rerere.zeroagent.data.ai.tools.local

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import java.io.IOException
import java.util.Locale
import java.util.concurrent.TimeUnit

/** Resolves uncertain labels against the public catalog. Only an exact package is queried. */
internal class ShoppingCatalogLookup(context: Context) {
    private val preferences = context.getSharedPreferences("shopping_app_categories", Context.MODE_PRIVATE)

    fun cached(packageName: String, firstInstallTime: Long): ShoppingRelevance? {
        val value = preferences.getString(cacheKey(packageName, firstInstallTime), null) ?: return null
        return ShoppingRelevance.entries.firstOrNull { it.wireValue == value }
    }

    suspend fun lookup(packageName: String, firstInstallTime: Long): ShoppingRelevance = withContext(Dispatchers.IO) {
        val url = HttpUrl.Builder().scheme("https").host("play.google.com")
            .addPathSegments("store/apps/details").addQueryParameter("id", packageName)
            .addQueryParameter("hl", "en").build()
        val result = try {
            client.newCall(Request.Builder().url(url).build()).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val html = response.peekBody(MAX_CATALOG_BYTES).string()
                catalogShoppingRelevance(html)
            }
        } catch (_: IOException) {
            null
        }
        if (result != null) {
            // Keep one category per currently installed package instead of adding a row for every upgrade.
            preferences.edit().putString(cacheKey(packageName, firstInstallTime), result.wireValue).apply()
        }
        result ?: ShoppingRelevance.POSSIBLE
    }

    private fun cacheKey(packageName: String, firstInstallTime: Long) = "$firstInstallTime:$packageName"

    private companion object {
        const val MAX_CATALOG_BYTES = 256L * 1024L
        val client = OkHttpClient.Builder()
            .callTimeout(750, TimeUnit.MILLISECONDS)
            .followRedirects(false)
            .followSslRedirects(false)
            .build()
    }
}

internal fun catalogShoppingRelevance(html: String): ShoppingRelevance? {
    val document = Jsoup.parse(html)
    val genre = document.selectFirst("[itemprop=genre]")?.let { it.attr("content").ifBlank(it::text) }
    val categoryPath = document.selectFirst("a[href^=/store/apps/category/]")?.attr("href")
        ?.substringBefore('?')?.substringAfterLast('/')
    val category = genre?.takeIf(String::isNotBlank) ?: categoryPath ?: return null
    return if (category.lowercase(Locale.ROOT) == "shopping") ShoppingRelevance.RELEVANT else ShoppingRelevance.UNRELATED
}
