package com.brusk.ehliyet.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Tek bir ehliyet sınavı sorusu. Uzaktan (GitHub) güncellenen JSON'dan okunur;
 * internet yoksa yerel cache / pakete gömülü tohum kullanılır.
 */
@Serializable
data class Question(
    val id: String,
    val section: String,          // ilk_yardim | trafik_ve_cevre | arac_teknigi | trafik_adabi
    val stem: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String = "",
    val category: String = "cikmis",  // "ai" (yapay zeka) | "cikmis" (çıkmış)
    val examDate: String = "",  // çıkmış sorunun gerçek sınav tarihi, ör. "8 Ocak 2027"
    val image: String = "",     // soru görseli dosya adı (content/images/); boşsa metin soru
    val optionImages: List<String> = emptyList()  // şık görselleri (paralel); boş/"" = metin şık
) {
    val correctLetter: Char get() = ('A' + correctIndex)
}

/** Belirli bir tarihte çıkmış sınav: o günün soru id'lerine referans (içerik havuzda bir kez tutulur). */
@Serializable
data class ExamSet(
    val date: String,
    val ids: List<String> = emptyList()
)

/** Sürümlü soru bankası: uzaktan güncelleme için updatedAt/version taşır. */
@Serializable
data class QuestionBank(
    val version: Int = 1,
    @SerialName("updated_at") val updatedAt: String = "",
    val questions: List<Question> = emptyList(),
    val exams: List<ExamSet> = emptyList()  // tarih tarih çıkmış sınavlar (yeni->eski)
)

object Sections {
    val TR = mapOf(
        "ilk_yardim" to "İlk Yardım",
        "trafik_ve_cevre" to "Trafik ve Çevre",
        "arac_teknigi" to "Araç Tekniği",
        "trafik_adabi" to "Trafik Adabı"
    )

    fun label(key: String): String = TR[key] ?: key
}

/** Resmi MEB ehliyet e-sınavı yapısı: 50 soru, 45 dk, geçmek için 35 doğru (70 puan). */
object Exam {
    // Konu bazında resmi soru dağılımı (toplam 50).
    val DISTRIBUTION: Map<String, Int> = linkedMapOf(
        "trafik_ve_cevre" to 23,
        "ilk_yardim" to 12,
        "arac_teknigi" to 9,
        "trafik_adabi" to 6
    )
    const val TOTAL = 50
    const val PASS = 35      // 35 doğru = 70 puan (her soru 2 puan)
    const val MINUTES = 45
}

/** Soru kategorileri (kullanıcıya gösterilen sekmeler). */
enum class Category(val key: String, val label: String) {
    ALL("all", "Tümü"),
    CIKMIS("cikmis", "📋 Çıkmış Sorular"),
    AI("ai", "🤖 Yapay Zeka");

    fun matches(q: Question): Boolean = this == ALL || q.category == key
}
