package com.brusk.ehliyet.ads

import android.content.Context
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.MobileAds

/**
 * Reklam altyapısı (AdMob). ŞU AN GOOGLE TEST BİRİMLERİ kullanılır — gerçek
 * gelir için yayından önce [bannerUnitId] ve [interstitialUnitId] değerlerini
 * kendi AdMob birim kimliklerinle değiştir. App ID de AndroidManifest.xml'de.
 *
 * Not: Test dışı (gerçek) reklamları yalnızca yayınlanmış uygulamada göster;
 * geliştirme sırasında kendi reklamlarına tıklamak hesabı askıya aldırır.
 */
object Ads {
    // --- Google resmi TEST birimleri (güvenli, her zaman dolar) ---
    const val BANNER_TEST = "ca-app-pub-3940256099942544/6300978111"
    const val INTERSTITIAL_TEST = "ca-app-pub-3940256099942544/1033173712"
    const val REWARDED_TEST = "ca-app-pub-3940256099942544/5224354917"

    // TODO(yayın): aşağıdakileri gerçek AdMob birim kimliklerinle değiştir.
    val bannerUnitId: String = BANNER_TEST
    val interstitialUnitId: String = INTERSTITIAL_TEST

    @Volatile private var initialized = false

    /** SDK'yı bir kez başlatır (MainActivity.onCreate'te çağrılır). */
    fun init(context: Context) {
        if (initialized) return
        initialized = true
        MobileAds.initialize(context.applicationContext) {}
    }
}

/** Ekrana gömülebilen standart banner reklam. */
@Composable
fun AdBanner(modifier: Modifier = Modifier) {
    AndroidView(
        modifier = modifier.fillMaxWidth(),
        factory = { ctx ->
            AdView(ctx).apply {
                setAdSize(AdSize.BANNER)
                adUnitId = Ads.bannerUnitId
                loadAd(AdRequest.Builder().build())
            }
        }
    )
}
