package com.brusk.ehliyet.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

/**
 * Trafik dünyasından gelen palet: gece asfaltı, levha mavisi, şerit sarısı.
 * Koyu/açık tema tek düğmeyle değişir. Renkler [dark] durumuna göre döner; bir
 * @Composable içinde okunduğunda tema değişince otomatik recompose olur.
 */
object Palet {
    // Tema durumu (State → okuyan composable'lar değişince yenilenir).
    var dark by mutableStateOf(true)

    private fun c(koyu: Long, acik: Long) = if (dark) Color(koyu) else Color(acik)

    val Asfalt: Color get() = c(0xFF0E1525, 0xFFEFF3FA)
    val Kart: Color get() = c(0xFF1A2438, 0xFFFFFFFF)
    val KartUst: Color get() = c(0xFF27344E, 0xFFE4EAF4)
    val Metin: Color get() = c(0xFFF3F6FC, 0xFF14203A)
    val MetinSoluk: Color get() = c(0xFFA9B6CE, 0xFF5E6E88)

    val LevhaMavi: Color get() = c(0xFF1F6BFF, 0xFF1F6BFF)
    val LevhaKoyu: Color get() = c(0xFF123FAE, 0xFF1F6BFF)
    val SeritSari: Color get() = c(0xFFFFC629, 0xFFF5B400)
    val SariUstu: Color get() = c(0xFF241A00, 0xFF241A00)

    val Dogru: Color get() = c(0xFF2FD07F, 0xFF1AA862)
    val DogruZemin: Color get() = c(0xFF123F2F, 0xFFD6F3E4)
    val Yanlis: Color get() = c(0xFFFF6B6B, 0xFFE23B3B)
    val YanlisZemin: Color get() = c(0xFF4A1D2A, 0xFFFBE0E0)

    /** Her sınav konusunun kendi rengi: ana ekranda ve soruda aynı (iki temada da okunur). */
    fun konu(section: String): Color = when (section) {
        "trafik_ve_cevre" -> Color(0xFF3B8EFF)
        "ilk_yardim" -> Color(0xFFF2545B)
        "arac_teknigi" -> Color(0xFFE8902B)
        "trafik_adabi" -> Color(0xFF1FB89A)
        else -> MetinSoluk
    }
}

private val KoyuRenkler
    get() = darkColorScheme(
        primary = Palet.SeritSari, onPrimary = Palet.SariUstu,
        secondary = Palet.LevhaMavi, onSecondary = Color.White,
        background = Palet.Asfalt, onBackground = Palet.Metin,
        surface = Palet.Kart, onSurface = Palet.Metin,
        surfaceVariant = Palet.KartUst, onSurfaceVariant = Palet.MetinSoluk,
        error = Palet.Yanlis
    )

private val AcikRenkler
    get() = lightColorScheme(
        primary = Palet.LevhaMavi, onPrimary = Color.White,
        secondary = Palet.LevhaMavi, onSecondary = Color.White,
        background = Palet.Asfalt, onBackground = Palet.Metin,
        surface = Palet.Kart, onSurface = Palet.Metin,
        surfaceVariant = Palet.KartUst, onSurfaceVariant = Palet.MetinSoluk,
        error = Palet.Yanlis
    )

@Composable
fun EhliyetTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (Palet.dark) KoyuRenkler else AcikRenkler, content = content)
}
