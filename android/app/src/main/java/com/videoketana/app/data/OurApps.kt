package com.videoketana.app.data

import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject

/**
 * "Iba pang apps namin": listahan sa site (frontend/store/apps.json) para madagdagan nang walang bagong app.
 * Ang download ay hinahanap sa GitHub Releases ng bawat repo (unang release na may tamang file).
 */
object OurApps {
    data class Dl(val label: String, val asset: String, val suffix: String)
    data class App(val id: String, val name: String, val desc: String, val logo: String, val repo: String,
                   val downloads: List<Dl>, val web: String, val soon: Boolean)

    private var cache: List<App>? = null
    private val logos = HashMap<String, ImageBitmap>()

    suspend fun list(): List<App> = cache ?: withContext(Dispatchers.IO) {
        val req = Request.Builder().url(Config.SITE + "store/apps.json?t=" + System.currentTimeMillis() / 3_600_000).build()
        val j = Supa.http.newCall(req).execute().use { r -> if (!r.isSuccessful) throw RuntimeException("HTTP ${r.code}"); JSONObject(r.body!!.string()) }
        val a = j.optJSONArray("apps") ?: JSONArray()
        val en = Prefs.lang == "en"
        (0 until a.length()).map { i ->
            val o = a.getJSONObject(i)
            val d = o.optJSONArray("downloads") ?: JSONArray()
            App(o.optString("id"), if (en) o.optString("name_en").ifEmpty { o.optString("name") } else o.optString("name"),
                if (en) o.optString("desc_en").ifEmpty { o.optString("desc") } else o.optString("desc"),
                o.optString("logo"), o.optString("repo"),
                (0 until d.length()).map { k -> val x = d.getJSONObject(k); Dl(x.optString("label"), x.optString("asset"), x.optString("suffix")) },
                o.optString("web"), o.optBoolean("soon"))
        }.also { cache = it }
    }

    suspend fun logo(file: String): ImageBitmap? = logos[file] ?: withContext(Dispatchers.IO) {
        try {
            Supa.http.newCall(Request.Builder().url(Config.SITE + "store/" + file).build()).execute().use { r ->
                if (!r.isSuccessful) null else BitmapFactory.decodeStream(r.body!!.byteStream())?.asImageBitmap()?.also { logos[file] = it }
            }
        } catch (e: Exception) { null }
    }

    /** Direktang link ng file sa pinakabagong release na mayroon nito; kung wala, ang pahina ng Releases. */
    suspend fun downloadUrl(app: App, dl: Dl): String = withContext(Dispatchers.IO) {
        val fallback = "https://github.com/${app.repo}/releases/latest"
        try {
            val req = Request.Builder().url("https://api.github.com/repos/${app.repo}/releases?per_page=20")
                .header("Accept", "application/vnd.github+json").build()
            val rels = Supa.http.newCall(req).execute().use { r -> if (!r.isSuccessful) return@withContext fallback; JSONArray(r.body!!.string()) }
            for (i in 0 until rels.length()) {
                val rel = rels.getJSONObject(i)
                if (rel.optBoolean("draft")) continue
                val assets = rel.optJSONArray("assets") ?: continue
                for (k in 0 until assets.length()) {
                    val a = assets.getJSONObject(k); val n = a.optString("name")
                    if ((dl.asset.isNotEmpty() && n == dl.asset) || (dl.suffix.isNotEmpty() && n.endsWith(dl.suffix)))
                        return@withContext a.optString("browser_download_url").ifEmpty { fallback }
                }
            }
            fallback
        } catch (e: Exception) { fallback }
    }
}
