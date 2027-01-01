package com.brusk.ehliyet.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Trafik dünyasından gelen palet: gece asfaltı, levha mavisi, şerit sarısı. */
object Palet {
    val Asfalt = Color(0xFF0E1525)
    val Kart = Color(0xFF1A2438)
    val KartUst = Color(0xFF27344E)
    val Metin = Color(0xFFF3F6FC)
    val MetinSoluk = Color(0xFFA9B6CE)

    val LevhaMavi = Color(0xFF1F6BFF)
    val LevhaKoyu = Color(0xFF123FAE)
    val SeritSari = Color(0xFFFFC629)
    val SariUstu = Color(0xFF241A00)

    val Dogru = Color(0xFF2FD07F)
    val DogruZemin = Color(0xFF123F2F)
    val Yanlis = Color(0xFFFF6B6B)
    val YanlisZemin = Color(0xFF4A1D2A)

    /** Her sınav konusunun kendi rengi: ana ekranda ve soruda aynı. */
    fun konu(section: String): Color = when (section) {
        "trafik_ve_cevre" -> Color(0xFF4FA3FF)
        "ilk_yardim" -> Color(0xFFFF7A85)
        "arac_teknigi" -> Color(0xFFFFA63D)
        "trafik_adabi" -> Color(0xFF3ED6B5)
        else -> MetinSoluk
    }
}

private val Renkler = darkColorScheme(
    primary = Palet.SeritSari,
    onPrimary = Palet.SariUstu,
    secondary = Palet.LevhaMavi,
    onSecondary = Color.White,
    background = Palet.Asfalt,
    onBackground = Palet.Metin,
    surface = Palet.Kart,
    onSurface = Palet.Metin,
    surfaceVariant = Palet.KartUst,
    onSurfaceVariant = Palet.MetinSoluk,
    error = Palet.Yanlis
)

@Composable
fun EhliyetTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Renkler, content = content)
}
