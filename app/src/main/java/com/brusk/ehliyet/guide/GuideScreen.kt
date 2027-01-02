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
import com.brusk.ehliyet.data.QuestionRepo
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
    data object Lights : Page
    data object Priority : Page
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
            onLights = { page = Page.Lights },
            onPriority = { page = Page.Priority },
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
        is Page.Lights -> InfoPage("🚦 Işıklı İşaretler", onBack = { page = Page.Menu }) { LightsContent() }
        is Page.Priority -> InfoPage("🔀 Geçiş Hakkı", onBack = { page = Page.Menu }) { PriorityContent() }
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
    onLights: () -> Unit, onPriority: () -> Unit,
    onResult: () -> Unit, onShare: () -> Unit, onRate: () -> Unit, onAbout: () -> Unit
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TopBar("📖 Rehber", onBack)
        NotifSwitch()
        RehberCard("🚸", "Trafik İşaretleri", "Tehlike, tanzim, bilgi işaretleri", Color(0xFFFFA63D), onSigns)
        RehberCard("🚦", "Işıklı İşaretler", "Trafik ışıklarının anlamları", Color(0xFFFF7A85), onLights)
        RehberCard("🔀", "Geçiş Hakkı", "Kim önce geçer? Kavşak kuralları", Color(0xFFFFC043), onPriority)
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

private data class SpeedRow(val emoji: String, val name: String,
    val ici: String, val disi: String, val bol: String, val oto: String)

private val SPEED_ROWS = listOf(
    SpeedRow("🚗", "Otomobil", "50", "90", "110", "120"),
    SpeedRow("🚐", "Minibüs", "50", "80", "90", "100"),
    SpeedRow("🚌", "Otobüs", "50", "80", "90", "100"),
    SpeedRow("🚛", "Kamyon", "50", "80", "85", "90"),
    SpeedRow("🏍️", "Motosiklet", "50", "80", "90", "100"),
)

@Composable
private fun SpeedContent() {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        InfoBlock("Genel kural",
            "Yerleşim yeri içinde genel azami hız 50 km/saattir. Hız yola ve araç cinsine göre " +
                "değişir; trafik işaretiyle farklı hız belirtilmişse o geçerlidir. (Değerler km/saat)")
        Surface(color = Palet.Kart, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(vertical = 6.dp)) {
                // Başlık satırı
                Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp)) {
                    Text("Araç", Modifier.weight(1.5f), fontWeight = FontWeight.Bold,
                        color = Palet.MetinSoluk, fontSize = 13.sp)
                    listOf("İçi", "Dışı", "Böl.", "Oto").forEach {
                        Text(it, Modifier.weight(1f), fontWeight = FontWeight.Bold,
                            color = Palet.MetinSoluk, fontSize = 13.sp,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    }
                }
                SPEED_ROWS.forEachIndexed { i, r ->
                    val bg = if (i % 2 == 0) Palet.KartUst.copy(alpha = 0.35f) else Color.Transparent
                    Row(Modifier.fillMaxWidth().background(bg)
                        .padding(horizontal = 10.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Row(Modifier.weight(1.5f), verticalAlignment = Alignment.CenterVertically) {
                            Text(r.emoji, fontSize = 22.sp)
                            Spacer(Modifier.width(8.dp))
                            Text(r.name, fontWeight = FontWeight.Bold, color = Palet.Metin, fontSize = 14.sp)
                        }
                        listOf(r.ici, r.disi, r.bol, r.oto).forEach {
                            Text(it, Modifier.weight(1f), color = Palet.Metin, fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                        }
                    }
                }
            }
        }
        Text("İçi: yerleşim içi · Dışı: yerleşim dışı · Böl.: bölünmüş yol · Oto: otoyol",
            style = MaterialTheme.typography.bodySmall, color = Palet.MetinSoluk)
        InfoBlock("Unutma",
            "Okul, hastane ve yerleşim bölgelerinde, kötü hava/yol koşullarında hız daha da düşürülür. " +
                "Öndeki araçla güvenli takip mesafesi korunmalıdır.")
    }
}

private data class PoliceSign(val img: String, val label: String, val desc: String)

// Görseller soru bankasındaki gerçek görevli el-işareti çizimleri (anlamı soru anahtarından kesin).
private val POLICE_SIGNS = listOf(
    PoliceSign("da79edd2c90e.gif", "DUR", "Kolun yukarı kaldırılması o yöndeki sürücüler için 'dur' demektir."),
    PoliceSign("49568e9a7e23.png", "Yavaşlat", "Kolun öne/aşağı, avuç içi yere bakacak şekilde indirilmesi 'yavaşla' işaretidir."),
    PoliceSign("5f2673e8e7d5.gif", "Sağa yanaş ve dur", "Sürücüye sağa yanaşıp durması için verilen işaret."),
    PoliceSign("699320eacf56.jpg", "Gece: DUR", "Geceleyin ışıklı çubukla daire çizilmesi / kırmızı ışığın gösterilmesi 'dur' demektir."),
    PoliceSign("76663ec20a82.jpg", "Gece: GEÇ", "Geceleyin ışıklı çubuğun yana doğru hareketi 'geç' işaretidir."),
    PoliceSign("8a1e41e7da41.jpg", "Gece: Dönüş", "Geceleyin ışıklı çubukla yapılan 'dönüş' işareti."),
)

@Composable
private fun PoliceContent() {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        InfoBlock("En önemli kural",
            "Trafiği düzenleyen görevlinin (polis) işaretleri, ışıklı ve ışıksız tüm trafik " +
                "işaretlerinden ÖNCELİKLİDİR. Çelişki olursa görevlinin işaretine uyulur.")
        POLICE_SIGNS.forEach { p ->
            Surface(color = Palet.Kart, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(color = Color.White, shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.size(84.dp)) {
                        AsyncImage(model = QuestionRepo.IMAGE_BASE + p.img, contentDescription = p.label,
                            modifier = Modifier.fillMaxSize().padding(6.dp))
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(p.label, style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold, color = Palet.SeritSari)
                        Spacer(Modifier.height(2.dp))
                        Text(p.desc, style = MaterialTheme.typography.bodyMedium, color = Palet.Metin)
                    }
                }
            }
        }
    }
}

// ---- Işıklı işaretler (çizim) ----
@Composable
private fun Dot(c: Color) { Box(Modifier.size(18.dp).background(c, CircleShape)) }

@Composable
private fun SignalLight(red: Boolean, yellow: Boolean, green: Boolean) {
    Column(Modifier.background(Color(0xFF15171C), RoundedCornerShape(8.dp)).padding(5.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Dot(if (red) Color(0xFFFF4136) else Color(0xFF3A1D1D))
        Dot(if (yellow) Color(0xFFFFC400) else Color(0xFF3A341A))
        Dot(if (green) Color(0xFF2ECC40) else Color(0xFF16361F))
    }
}

private data class LightItem(val r: Boolean, val y: Boolean, val g: Boolean,
    val label: String, val desc: String)

private val LIGHTS = listOf(
    LightItem(true, false, false, "Kırmızı — DUR", "Yol kapalıdır; dur çizgisinde durulur."),
    LightItem(true, true, false, "Kırmızı + Sarı — Hazırlan",
        "Yol birazdan açılacak (yeşile dönecek). Harekete hazırlan ama henüz geçme."),
    LightItem(false, false, true, "Yeşil — GEÇ", "Yol açıktır; dikkatli biçimde geçilir."),
    LightItem(false, true, false, "Sarı — Dur / Hazırlan",
        "Yeşilden sonra yanar; dur çizgisinde durulur. Kavşağa girmişsen geçişini tamamla."),
    LightItem(false, false, true, "Yeşil Ok", "Yalnızca okun gösterdiği yöne (ör. sağa) dönülebilir."),
    LightItem(false, true, false, "Yanıp sönen sarı", "Kontrolsüz kavşak uyarısı; yavaşla ve dikkatli geç."),
    LightItem(true, false, false, "Yanıp sönen kırmızı", "DUR levhası ile aynı; dur, yol açıksa geç."),
)

@Composable
private fun LightsContent() {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        InfoBlock("Işıklı trafik işaretleri",
            "Işıklı işaretler sürücüye yolun açık/kapalı olduğunu bildirir. Trafik görevlisi varsa " +
                "onun işareti ışıktan önceliklidir.")
        LIGHTS.forEach { l ->
            Surface(color = Palet.Kart, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    SignalLight(l.r, l.y, l.g)
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text(l.label, style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold, color = Palet.Metin)
                        Spacer(Modifier.height(2.dp))
                        Text(l.desc, style = MaterialTheme.typography.bodyMedium, color = Palet.MetinSoluk)
                    }
                }
            }
        }
    }
}

// ---- Geçiş hakkı ----
private data class PriorityRule(val emoji: String, val title: String, val desc: String)

private val PRIORITY_RULES = listOf(
    PriorityRule("🚨", "Geçiş üstünlüğü olan araçlar",
        "Görev hâlindeki itfaiye, ambulans, polis gibi araçlara herkes yol verir."),
    PriorityRule("🧭", "Öncelik sırası",
        "Çelişki olursa: trafik görevlisi > ışıklı işaret > işaret levhası > yer işaretlemeleri."),
    PriorityRule("🚋", "Raylı taşıtlar",
        "Tramvay gibi raylı taşıtlar her zaman önceliklidir."),
    PriorityRule("🛣️", "Ana yol – tali yol",
        "Ana yoldaki araç, tali yoldan gelen araca göre önceliklidir."),
    PriorityRule("➡️", "Sağdaki araç",
        "Kontrolsüz kavşakta durum eşitse sağdaki araç önce geçer. İş makinesi ve lastik tekerlekli " +
            "traktörün önceliği en düşüktür."),
    PriorityRule("🔄", "Dönel (ada) kavşak",
        "Ada etrafında dönmekte olan araç önceliklidir; kavşağa girecek olan ona yol verir."),
    PriorityRule("↩️", "Dönüş yapan araç",
        "Dönüş yapan araç, karşıdan gelip düz devam eden araca yol verir."),
)

@Composable
private fun DiagramCard(img: String, caption: String) {
    Surface(color = Palet.Kart, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Surface(color = Color.White, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                AsyncImage(model = QuestionRepo.IMAGE_BASE + img, contentDescription = caption,
                    modifier = Modifier.fillMaxWidth().heightIn(max = 200.dp).padding(8.dp))
            }
            Spacer(Modifier.height(8.dp))
            Text(caption, style = MaterialTheme.typography.bodyMedium, color = Palet.Metin)
        }
    }
}

@Composable
private fun PriorityContent() {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        InfoBlock("Geçiş hakkı nedir?",
            "Geçiş hakkı, bir aracın diğerlerinden önce geçme hakkıdır. Aşağıdaki sıra, kimin önce " +
                "geçeceğini belirler.")
        PRIORITY_RULES.forEach { r ->
            Surface(color = Palet.Kart, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(14.dp)) {
                    Text(r.emoji, fontSize = 24.sp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(r.title, style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold, color = Palet.Metin)
                        Spacer(Modifier.height(2.dp))
                        Text(r.desc, style = MaterialTheme.typography.bodyMedium, color = Palet.MetinSoluk)
                    }
                }
            }
        }
        Text("Örnekler", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
            color = Palet.Metin)
        DiagramCard("d1e5495bbdda.png",
            "DUR / yol ver levhası olan koldaki 1 numaralı araç, durmadan kavşağa giremez; diğerlerine yol verir.")
        DiagramCard("626b4f8b550e.png",
            "Kontrolsüz kavşak: iş makinesi ve lastik tekerlekli traktörün önceliği en düşüktür; burada ilk geçiş hakkı otomobilindir.")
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
