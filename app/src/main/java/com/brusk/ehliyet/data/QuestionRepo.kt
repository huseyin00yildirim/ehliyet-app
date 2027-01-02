package com.brusk.ehliyet.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Soru bankası kaynağı (hibrit):
 *   1) UZAKTAN — GitHub'daki güncel questions.json (çevrimiçiyse, hep güncel)
 *   2) CACHE   — son başarılı indirme (çevrimdışıyken)
 *   3) SEED    — pakete gömülü assets/questions.json (ilk açılış / hiç internet yok)
 * Böylece hem güncel hem çevrimdışı-dayanıklı. Dış servise/ücrete gerek yok.
 */
object QuestionRepo {

    // Güncel banka burada; push'ladıkça tüm uygulamalar en günceli çeker.
    private const val REMOTE_URL =
        "https://raw.githubusercontent.com/huseyin00yildirim/ehliyet-app/master/content/questions.json"
    private const val CACHE_FILE = "questions_cache.json"
    private const val TIMEOUT_MS = 6000

    // Soru görsellerinin barındığı yer (GitHub raw). Coil indirip önbelleğe alır.
    private const val IMAGE_BASE =
        "https://raw.githubusercontent.com/huseyin00yildirim/ehliyet-app/master/content/images/"

    /** Soru görselinin tam URL'i (yoksa null). */
    fun imageUrl(q: Question): String? =
        if (q.image.isBlank()) null else IMAGE_BASE + q.image

    /** Bir şıkkın görsel URL'i (o şık resimliyse; değilse null). */
    fun optionImageUrl(q: Question, index: Int): String? {
        val name = q.optionImages.getOrNull(index)
        return if (name.isNullOrBlank()) null else IMAGE_BASE + name
    }

    private val json = Json { ignoreUnknownKeys = true }

    enum class Source { REMOTE, CACHE, SEED }
    data class Result(val bank: QuestionBank, val source: Source)

    /** Bankayı en güncel erişilebilir kaynaktan yükler (IO iş parçacığında). */
    suspend fun load(context: Context): Result = withContext(Dispatchers.IO) {
        // 1) Uzaktan dene
        fetchRemote()?.let { text ->
            runCatching { json.decodeFromString<QuestionBank>(text) }.getOrNull()?.let { bank ->
                if (bank.questions.isNotEmpty()) {
                    cacheFile(context).writeText(text)   // sonraki çevrimdışı için sakla
                    return@withContext Result(bank, Source.REMOTE)
                }
            }
        }
        // 2) Cache
        val cf = cacheFile(context)
        if (cf.exists()) {
            runCatching { json.decodeFromString<QuestionBank>(cf.readText()) }.getOrNull()?.let {
                if (it.questions.isNotEmpty()) return@withContext Result(it, Source.CACHE)
            }
        }
        // 3) Gömülü seed
        val seed = context.assets.open("questions.json").bufferedReader().use { it.readText() }
        Result(json.decodeFromString(seed), Source.SEED)
    }

    private fun fetchRemote(): String? = runCatching {
        val conn = (URL(REMOTE_URL).openConnection() as HttpURLConnection).apply {
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            requestMethod = "GET"
        }
        try {
            if (conn.responseCode == 200)
                conn.inputStream.bufferedReader().use { it.readText() } else null
        } finally {
            conn.disconnect()
        }
    }.getOrNull()

    private fun cacheFile(context: Context) = File(context.filesDir, CACHE_FILE)

    /** Karışık sırada, kategoriye göre filtreli, en çok [count] soruluk sınav. */
    fun quiz(bank: QuestionBank, category: Category, count: Int = 20): List<Question> =
        bank.questions.filter { category.matches(it) }.shuffled().take(count)

    /** Sadece verilen id'lerdeki (ör. yanlış yapılan / favori) sorulardan sınav. */
    fun quizFromIds(bank: QuestionBank, ids: Set<String>, count: Int = 20): List<Question> =
        bank.questions.filter { it.id in ids }.shuffled().take(count)

    /** Tek bir konunun (bölümün) sorularından test. */
    fun bySection(bank: QuestionBank, section: String, count: Int = 20): List<Question> =
        bank.questions.filter { it.section == section }.shuffled().take(count)

    /** Tüm bankadan rastgele karışık [count] soru. */
    fun random(bank: QuestionBank, count: Int = 20): List<Question> =
        bank.questions.shuffled().take(count)

    /** Belirli bir çıkmış sınavın (tarih) sorularını, o günün sırasıyla getirir. */
    fun examByDate(bank: QuestionBank, exam: ExamSet): List<Question> {
        val byId = bank.questions.associateBy { it.id }
        return exam.ids.mapNotNull { byId[it] }
    }

    /**
     * GERÇEK SINAV: resmi MEB dağılımına göre (trafik 23 / ilk yardım 12 / motor 9 /
     * adap 6) 50 soru seçer. Bir konuda soru yetmezse kalan havuzdan tamamlar.
     */
    fun exam(bank: QuestionBank): List<Question> {
        val picked = mutableListOf<Question>()
        val used = mutableSetOf<String>()
        for ((section, n) in Exam.DISTRIBUTION) {
            val take = bank.questions.filter { it.section == section }.shuffled().take(n)
            picked += take
            used += take.map { it.id }
        }
        if (picked.size < Exam.TOTAL) {
            picked += bank.questions.filter { it.id !in used }.shuffled()
                .take(Exam.TOTAL - picked.size)
        }
        return picked.shuffled()
    }
}
