package com.brusk.ehliyet.guide

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.brusk.ehliyet.notify.Notifications
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.brusk.ehliyet.data.Sign
import com.brusk.ehliyet.data.SignBook
import com.brusk.ehliyet.data.SignsRepo
import com.brusk.ehliyet.ui.Palet
import kotlinx.coroutines.launch

private sealed interface Page {
    data object Menu : Page
    data object SignCats : Page
    data class SignGrid(val category: String) : Page
    data object Speed : Page
    data object Police : Page
    data object About : Page
}

private const val PKG = "com.brusk.ehliyet"
private const val RESULT_URL = "https://www.turkiye.gov.tr/meb-sinav-sonuc-sorgulama"

private fun openUrl(ctx: Context, url: String) {
    runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
}

private fun shareApp(ctx: Context) {
    val i = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "Ehliyet Sınav Uygulaması")
        putExtra(Intent.EXTRA_TEXT,
            "Ehliyet sınavına hazırlan! Çıkmış sorular, gerçek sınav modu ve trafik işaretleri:\n" +
                "https://play.google.com/store/apps/details?id=$PKG")
    }
    runCatching { ctx.startActivity(Intent.createChooser(i, "Paylaş")) }
}

private fun rateApp(ctx: Context) {
    try {
        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$PKG")))
    } catch (e: ActivityNotFoundException) {
        openUrl(ctx, "https://play.google.com/store/apps/details?id=$PKG")
    }
}

@Composable
fun GuideScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    var page by remember { mutableStateOf<Page>(Page.Menu) }
    var book by remember { mutableStateOf(SignBook()) }
    LaunchedEffect(Unit) { book = SignsRepo.load(ctx) }

    BackHandler { if (page == Page.Menu) onBack() else page = Page.Menu }

    when (val p = page) {
        is Page.Menu -> MenuPage(
            onBack = onBack,
            onSigns = { page = Page.SignCats },
            onSpeed = { page = Page.Speed },
            onPolice = { page = Page.Police },
            onResult = { openUrl(ctx, RESULT_URL) },
            onShare = { shareApp(ctx) },
            onRate = { rateApp(ctx) },
            onAbout = { page = Page.About }
        )
        is Page.SignCats -> SignCatsPage(book, onBack = { page = Page.Menu },
            onCat = { page = Page.SignGrid(it) })
        is Page.SignGrid -> SignGridPage(book, p.category, onBack = { page = Page.SignCats })
        is Page.Speed -> InfoPage("🚗 Hız Kuralları", onBack = { page = Page.Menu }) { SpeedContent() }
        is Page.Police -> InfoPage("👮 Polis İşaretleri", onBack = { page = Page.Menu }) { PoliceContent() }
        is Page.About -> InfoPage("ℹ️ Uygulama Hakkında", onBack = { page = Page.Menu }) { AboutContent() }
    }
}

@Composable
private fun TopBar(title: String, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Surface(onClick = onBack, color = Palet.Kart, shape = CircleShape, modifier = Modifier.size(44.dp)) {
            Box(contentAlignment = Alignment.Center) { Text("‹", fontSize = 26.sp, fontWeight = FontWeight.Black) }
        }
        Spacer(Modifier.width(12.dp))
        Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black)
    }
}

@Composable
private fun RehberCard(emoji: String, title: String, subtitle: String, tint: Color, onClick: () -> Unit) {
    Surface(onClick = onClick, color = Palet.Kart, shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).background(tint.copy(alpha = 0.18f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center) { Text(emoji, fontSize = 22.sp) }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (subtitle.isNotBlank())
                    Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = Palet.MetinSoluk)
            }
            Text("›", fontSize = 24.sp, color = Palet.MetinSoluk)
        }
    }
}

@Composable
private fun MenuPage(
    onBack: () -> Unit, onSigns: () -> Unit, onSpeed: () -> Unit, onPolice: () -> Unit,
    onResult: () -> Unit, onShare: () -> Unit, onRate: () -> Unit, onAbout: () -> Unit
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TopBar("📖 Rehber", onBack)
        NotifSwitch()
        RehberCard("🚸", "Trafik İşaretleri", "Tehlike, tanzim, bilgi işaretleri", Color(0xFFFFA63D), onSigns)
        RehberCard("🚗", "Hız Kuralları", "Yola ve araca göre azami hızlar", Color(0xFF4FA3FF), onSpeed)
        RehberCard("👮", "Polis İşaretleri", "Trafik polisinin el işaretleri", Color(0xFF3ED6B5), onPolice)
        RehberCard("📄", "Sınav Sonucu Öğren", "e-Devlet sonuç sorgulama", Color(0xFF8E7BFF), onResult)
        RehberCard("📤", "Uygulamayı Paylaş", "Arkadaşlarına öner", Color(0xFF4FA3FF), onShare)
        RehberCard("⭐", "Uygulamayı Puanla", "Play Store'da değerlendir", Palet.SeritSari, onRate)
        RehberCard("ℹ️", "Uygulama Hakkında", "Sürüm ve bilgi", Palet.MetinSoluk, onAbout)
    }
}

@Composable
private fun NotifSwitch() {
    val ctx = LocalContext.current
    var on by remember { mutableStateOf(Notifications.isEnabled(ctx)) }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) { Notifications.setEnabled(ctx, true); on = true }
    }
    fun toggle(want: Boolean) {
        if (want) {
            val need33 = Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
            if (need33) launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
            else { Notifications.setEnabled(ctx, true); on = true }
        } else { Notifications.setEnabled(ctx, false); on = false }
    }
    Surface(color = Palet.Kart, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).background(Color(0xFFFFC043).copy(alpha = 0.18f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center) { Text("🔔", fontSize = 22.sp) }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("Günlük Soru Bildirimi", style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold)
                Text("Her gün rastgele bir soru hatırlatması", style = MaterialTheme.typography.bodyMedium,
                    color = Palet.MetinSoluk)
            }
            Switch(checked = on, onCheckedChange = { toggle(it) })
        }
    }
}

@Composable
private fun SignCatsPage(book: SignBook, onBack: () -> Unit, onCat: (String) -> Unit) {
    val order = listOf("tehlike", "tanzim", "bilgi", "diger")
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 12.dp)) {
        TopBar("🚸 Trafik İşaretleri", onBack)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 16.dp)) {
            items(order.filter { it in book.categories }) { cat ->
                val count = book.signs.count { it.category == cat }
                val emoji = when (cat) { "tehlike" -> "⚠️"; "tanzim" -> "⛔"; "bilgi" -> "ℹ️"; else -> "🚧" }
                val tint = when (cat) { "tehlike" -> Color(0xFFFFC043); "tanzim" -> Palet.Yanlis
                    "bilgi" -> Color(0xFF4FA3FF); else -> Palet.MetinSoluk }
                RehberCard(emoji, book.categories[cat] ?: cat, "$count işaret", tint) { onCat(cat) }
            }
        }
    }
}

@Composable
private fun SignGridPage(book: SignBook, category: String, onBack: () -> Unit) {
    val signs = book.signs.filter { it.category == category }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp)) {
        TopBar(book.categories[category] ?: "İşaretler", onBack)
        LazyVerticalGrid(columns = GridCells.Fixed(2),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 16.dp)) {
            gridItems(signs) { s -> SignCard(s) }
        }
    }
}

@Composable
private fun SignCard(s: Sign) {
    Surface(color = Palet.Kart, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Surface(color = Color.White, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                AsyncImage(model = SignsRepo.imageUrl(s), contentDescription = s.name,
                    modifier = Modifier.fillMaxWidth().height(110.dp).padding(8.dp))
            }
            Spacer(Modifier.height(8.dp))
            Text(s.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold,
                color = Palet.Metin)
            if (s.code.isNotBlank())
                Text(s.code, style = MaterialTheme.typography.labelSmall, color = Palet.MetinSoluk)
        }
    }
}

@Composable
private fun InfoPage(title: String, onBack: () -> Unit, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 12.dp)) {
        TopBar(title, onBack)
        content()
    }
}

@Composable
private fun InfoBlock(title: String, body: String) {
    Surface(color = Palet.Kart, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(body, style = MaterialTheme.typography.bodyLarge, color = Palet.Metin, lineHeight = 22.sp)
        }
    }
}

@Composable
private fun SpeedContent() {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        InfoBlock("Genel kural",
            "Yerleşim yeri içinde tüm araçlar için genel azami hız 50 km/saattir. " +
                "Hız, yola ve araç cinsine göre değişir. Trafik işaretiyle farklı hız belirtilmişse o geçerlidir.")
        InfoBlock("Otomobil (km/s)",
            "• Yerleşim içi: 50\n• Yerleşim dışı: 90\n• Bölünmüş yol: 110\n• Otoyol: 120")
        InfoBlock("Minibüs / Otobüs (km/s)",
            "• Yerleşim içi: 50\n• Yerleşim dışı: 80\n• Bölünmüş yol: 90\n• Otoyol: 100")
        InfoBlock("Kamyon / Çekici (km/s)",
            "• Yerleşim içi: 50\n• Yerleşim dışı: 80\n• Bölünmüş yol: 85\n• Otoyol: 90")
        InfoBlock("Motosiklet (km/s)",
            "• Yerleşim içi: 50\n• Yerleşim dışı: 80\n• Bölünmüş yol: 90\n• Otoyol: 100")
        InfoBlock("Unutma",
            "Okul, hastane, yerleşim bölgelerinde ve kötü hava/yol koşullarında hız daha da düşürülür. " +
                "Öndeki araçla güvenli takip mesafesi korunmalıdır.")
    }
}

@Composable
private fun PoliceContent() {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        InfoBlock("En önemli kural",
            "Trafiği düzenleyen görevlinin (polis) işaretleri, ışıklı ve ışıksız tüm trafik " +
                "işaretlerinden ÖNCELİKLİDİR. Çelişki olursa görevlinin işaretine uyulur.")
        InfoBlock("Kol yukarı kaldırılmış",
            "Bütün yönlerdeki sürücüler için 'dikkat, dur' anlamındadır (sarı ışık gibi). " +
                "Kavşağa girmek üzere olanlar geçişini tamamlar, diğerleri durur.")
        InfoBlock("Kollar iki yana açık (veya bir kol yana)",
            "Kolların ön ve arka yönündeki araçlar için 'DUR'. Kolların uzandığı yöne dik olan " +
                "(görevlinin yanından geçen) akış devam edebilir.")
        InfoBlock("Bir kol öne uzatılmış",
            "Görevlinin arka tarafındaki araçlar için 'DUR' anlamına gelir.")
        InfoBlock("Gece / ışıklı çubuk",
            "Kırmızı ışıklı çubuğun gösterilmesi ya da çubukla daire çizilmesi 'DUR' demektir.")
    }
}

@Composable
private fun AboutContent() {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        InfoBlock("Ehliyet Sınav",
            "Ehliyet (MTSK) e-sınavına hazırlık uygulaması. Çıkmış sorular, gerçek sınav modu, " +
                "konu testleri, trafik işaretleri ve daha fazlası. Tamamen çevrimdışı çalışır; " +
                "sorular internet varken otomatik güncellenir.")
        InfoBlock("Sürüm", "1.0.0")
        InfoBlock("Not",
            "Sorular kamuya açık çıkmış sınav verilerinden derlenmiştir. Hata gördüğün soruları " +
                "soru ekranındaki 🚩 ile bildirebilirsin.")
    }
}
