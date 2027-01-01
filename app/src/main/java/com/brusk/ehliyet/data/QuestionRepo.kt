package com.brusk.ehliyet.data

import android.content.Context
import kotlinx.serialization.json.Json

/**
 * Soru bankasını assets/questions.json'dan yükler (offline). İleride Room/yerel
 * veritabanına taşınabilir; şimdilik paketle birlikte gelen JSON yeterli.
 */
object QuestionRepo {

    private val json = Json { ignoreUnknownKeys = true }
    private var cache: List<Question>? = null

    fun load(context: Context): List<Question> {
        cache?.let { return it }
        val text = context.assets.open("questions.json")
            .bufferedReader().use { it.readText() }
        val list = json.decodeFromString<List<Question>>(text)
        cache = list
        return list
    }

    /** Karışık sırada, istenirse konuya göre filtreli, en çok [count] soruluk sınav. */
    fun quiz(context: Context, section: String? = null, count: Int = 20): List<Question> {
        var pool = load(context)
        if (section != null) pool = pool.filter { it.section == section }
        return pool.shuffled().take(count)
    }
}
