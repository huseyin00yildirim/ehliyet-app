package com.brusk.ehliyet.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Tek bir trafik işareti. */
@Serializable
data class Sign(
    val name: String,
    val code: String = "",
    val category: String = "diger",   // tehlike | tanzim | bilgi | diger
    val image: String = ""
)

/** İşaret kitabı: kategori etiketleri + işaretler. */
@Serializable
data class SignBook(
    val categories: Map<String, String> = emptyMap(),
    val signs: List<Sign> = emptyList()
)

object SignsRepo {
    // İşaret görselleri GitHub raw'dan (Coil önbellekler).
    private const val IMAGE_BASE =
        "https://raw.githubusercontent.com/huseyin00yildirim/ehliyet-app/master/content/signs/"
    private val json = Json { ignoreUnknownKeys = true }

    fun imageUrl(sign: Sign): String? =
        if (sign.image.isBlank()) null else IMAGE_BASE + sign.image

    /** Pakete gömülü signs.json'u okur. */
    suspend fun load(context: Context): SignBook = withContext(Dispatchers.IO) {
        runCatching {
            val text = context.assets.open("signs.json").bufferedReader().use { it.readText() }
            json.decodeFromString<SignBook>(text)
        }.getOrElse { SignBook() }
    }
}
