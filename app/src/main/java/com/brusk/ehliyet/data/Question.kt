package com.brusk.ehliyet.data

import kotlinx.serialization.Serializable

/**
 * Tek bir ehliyet sınavı sorusu. assets/questions.json'dan kotlinx.serialization ile
 * okunur. Offline çalışır — dış API yok.
 */
@Serializable
data class Question(
    val id: String,
    val section: String,          // ilk_yardim | trafik_ve_cevre | arac_teknigi | trafik_adabi
    val stem: String,             // soru metni
    val options: List<String>,    // 4 şık (A..D)
    val correctIndex: Int,        // doğru şıkkın indeksi (0..3)
    val explanation: String = ""  // kısa açıklama
) {
    val correctLetter: Char get() = ('A' + correctIndex)
}

/** Konu anahtarlarının kullanıcıya gösterilen Türkçe adları. */
object Sections {
    val TR = mapOf(
        "ilk_yardim" to "İlk Yardım",
        "trafik_ve_cevre" to "Trafik ve Çevre",
        "arac_teknigi" to "Araç Tekniği",
        "trafik_adabi" to "Trafik Adabı"
    )

    fun label(key: String): String = TR[key] ?: key
}
