package com.brusk.ehliyet
import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.core.content.ContextCompat
import com.brusk.ehliyet.notify.Notifications
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.brusk.ehliyet.data.Category
import com.brusk.ehliyet.data.Exam
import com.brusk.ehliyet.data.Question
import com.brusk.ehliyet.data.QuestionBank
import com.brusk.ehliyet.data.QuestionRepo
import com.brusk.ehliyet.data.Sections
import com.brusk.ehliyet.data.Stats
import com.brusk.ehliyet.ui.EhliyetTheme
import com.brusk.ehliyet.ui.Palet
import com.brusk.ehliyet.ads.Ads
import com.brusk.ehliyet.ads.AdBanner
import com.brusk.ehliyet.report.Reports
import com.brusk.ehliyet.guide.GuideScreen
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Ads.init(this)   // AdMob SDK (şimdilik test reklamları)
        // Kayıtlı tema tercihini yükle (koyu varsayılan)
        Palet.dark = getSharedPreferences("ehliyet", MODE_PRIVATE).getBoolean("dark", true)
        val t = android.graphics.Color.TRANSPARENT
        val bar = if (Palet.dark) SystemBarStyle.dark(t) else SystemBarStyle.light(t, t)
        enableEdgeToEdge(statusBarStyle = bar, navigationBarStyle = bar)
        setContent {
            EhliyetTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    // İçerik durum çubuğu ve kamera deliğinin altında başlar, kayarken de oraya girmez.
                    Box(Modifier.fillMaxSize().safeDrawingPadding()) { Root() }
                }
            }
        }
    }
}

private sealed interface Screen {
    data object Home : Screen
    data object ExamList : Screen   // çıkmış sınavların tarih tarih listesi
    data object Guide : Screen      // rehber: işaretler, hız, polis, paylaş, hakkında
    data object Topics : Screen     // konu testleri (4 konu) ayrı ekran
    data class Quiz(
        val questions: List<Question>,
        val title: String,
        val timerMinutes: Int? = null,   // gerçek sınavda 45 dk
        val passCount: Int? = null,      // gerçek sınavda 35 doğru; yoksa %70
        val practice: Boolean = true     // hazırlık: anında cevap; gerçek: sonuç en sonda
    ) : Screen
}

@Composable
private fun Root() {
    val context = LocalContext.current
    var result by remember { mutableStateOf<QuestionRepo.Result?>(null) }
    var wrongIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var favoriteIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var solvedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var reload by remember { mutableIntStateOf(0) }
    var screen by remember { mutableStateOf<Screen>(Screen.Home) }

    LaunchedEffect(Unit) { result = QuestionRepo.load(context) }
    LaunchedEffect(reload, result) {
        if (result != null) {
            wrongIds = Stats.wrongIds(context)
            favoriteIds = Stats.favoriteIds(context)
            solvedIds = Stats.solvedIds(context)
        }
    }

    val r = result
    if (r == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator()
                Spacer(Modifier.height(16.dp))
                Text("Güncel sorular yükleniyor…")
            }
        }
        return
    }

    when (val s = screen) {
        is Screen.Home -> HomeScreen(r, wrongIds, favoriteIds, solvedIds) { next -> screen = next }
        is Screen.ExamList -> ExamListScreen(r.bank, solvedIds,
            onBack = { screen = Screen.Home },
            onStart = { quiz -> screen = quiz })
        is Screen.Guide -> GuideScreen(onBack = { screen = Screen.Home })
        is Screen.Topics -> TopicsScreen(r.bank, solvedIds,
            onBack = { screen = Screen.Home },
            onStart = { quiz -> screen = quiz })
        // key(s): yeni bir teste (ör. 'yanlışlarını çöz') geçince QuizScreen sıfırdan başlar
        is Screen.Quiz -> key(s) {
            QuizScreen(s, onStart = { quiz -> reload++; screen = quiz }) {
                reload++                // dönüşte yanlış/favori/çözüldü sayıları tazelensin
                screen = Screen.Home
            }
        }
    }
}

@Composable
private fun HomeScreen(
    r: QuestionRepo.Result,
    wrongIds: Set<String>,
    favoriteIds: Set<String>,
    solvedIds: Set<String>,
    onStart: (Screen) -> Unit
) {
    val bank = r.bank
    val wrongCount = bank.questions.count { it.id in wrongIds }
    val favCount = bank.questions.count { it.id in favoriteIds }
    // "x soru · y çözüldü" alt metni üretir.
    fun subtitle(qs: List<Question>): String {
        if (qs.isEmpty()) return "Henüz soru yok"
        val solved = qs.count { it.id in solvedIds }
        return "${qs.size} soru · $solved çözüldü"
    }
    // Test seçilince önce mod sorulur (hazırlık / gerçek).
    var modePick by remember { mutableStateOf<Pair<List<Question>, String>?>(null) }
    val pick = { qs: List<Question>, title: String -> modePick = qs to title }
    modePick?.let { (qs, title) ->
        ModePickDialog(
            title = title,
            onDismiss = { modePick = null },
            onPractice = { modePick = null; onStart(Screen.Quiz(qs, title, practice = true)) },
            onExam = { modePick = null; onStart(Screen.Quiz(qs, title, practice = false)) }
        )
    }
    val ctx = LocalContext.current
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var aboutOpen by remember { mutableStateOf(false) }
    if (aboutOpen) AboutDialog(bank.questions.size) { aboutOpen = false }
    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            AppDrawer(
                onShare = { scope.launch { drawerState.close() }; shareApp(ctx) },
                onRate = { scope.launch { drawerState.close() }; rateApp(ctx) },
                onAbout = { scope.launch { drawerState.close() }; aboutOpen = true }
            )
        }
    ) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Surface(onClick = { scope.launch { drawerState.open() } }, color = Palet.Kart,
                shape = CircleShape, modifier = Modifier.size(44.dp)) {
                Box(contentAlignment = Alignment.Center) { Text("☰", fontSize = 20.sp) }
            }
            Spacer(Modifier.width(10.dp))
            Text("Ehliyet Sınav", fontSize = 28.sp, lineHeight = 34.sp,
                fontWeight = FontWeight.Black, modifier = Modifier.weight(1f))
            ThemeToggle()
        }
        val (dot, srcText) = when (r.source) {
            QuestionRepo.Source.REMOTE -> Palet.Dogru to "Sorular güncel"
            QuestionRepo.Source.CACHE -> Palet.SeritSari to "Çevrimdışı, son indirilen sorular"
            QuestionRepo.Source.SEED -> Palet.MetinSoluk to "Yerleşik sorular"
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).background(dot, CircleShape))
            Spacer(Modifier.width(8.dp))
            Text("$srcText, toplam ${bank.questions.size} soru",
                style = MaterialTheme.typography.bodyMedium, color = Palet.MetinSoluk)
        }

        // GERÇEK SINAV — resmi MEB dağılımı (50 soru, 45 dk, 35 doğru geçer)
        Spacer(Modifier.height(4.dp))
        ExamHero(enabled = bank.questions.size >= 10) {
            onStart(Screen.Quiz(QuestionRepo.exam(bank), "Gerçek Sınav",
                timerMinutes = Exam.MINUTES, passCount = Exam.PASS, practice = false))
        }
        DistributionCard()

        // ÇALIŞMA — 2x2 ızgara: Konu Testleri / Rastgele (üst) · Çıkmış / Rehber (alt)
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            GridTile(Modifier.weight(1f), "🧭", "Konu Testleri", "4 konu ayrı ayrı",
                Color(0xFF4FA3FF), enabled = bank.questions.isNotEmpty()) { onStart(Screen.Topics) }
            GridTile(Modifier.weight(1f), "🎲", "Rastgele", "Karışık 20 soru",
                Color(0xFF8E7BFF), enabled = bank.questions.isNotEmpty()) {
                pick(QuestionRepo.random(bank, count = 20), "Rastgele")
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            GridTile(Modifier.weight(1f), "📅", "Çıkmış Sınavlar",
                if (bank.exams.isNotEmpty()) "${bank.exams.size} sınav" else "Yakında",
                Color(0xFFFFA63D), enabled = bank.exams.isNotEmpty()) { onStart(Screen.ExamList) }
            GridTile(Modifier.weight(1f), "📖", "Rehber", "İşaretler • hız • polis",
                Color(0xFF3ED6B5), enabled = true) { onStart(Screen.Guide) }
        }

        // KATEGORİLER — 3'lü kompakt satır (soru kaynağı filtreleri)
        Spacer(Modifier.height(8.dp))
        Text("Kategoriler", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        val allQs = bank.questions.filter { Category.ALL.matches(it) }
        val cikmisQs = bank.questions.filter { Category.CIKMIS.matches(it) }
        val aiQs = bank.questions.filter { Category.AI.matches(it) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CompactTile(Modifier.weight(1f), "📚", "Tümü", allQs.size, Color(0xFF4FA3FF),
                enabled = allQs.isNotEmpty()) {
                pick(QuestionRepo.quiz(bank, Category.ALL, count = 20), Category.ALL.label)
            }
            CompactTile(Modifier.weight(1f), "📋", "Çıkmış", cikmisQs.size, Color(0xFFFFA63D),
                enabled = cikmisQs.isNotEmpty()) {
                pick(QuestionRepo.quiz(bank, Category.CIKMIS, count = 20), Category.CIKMIS.label)
            }
            CompactTile(Modifier.weight(1f), "🤖", "Yapay Zeka", aiQs.size, Color(0xFF3ED6B5),
                enabled = aiQs.isNotEmpty()) {
                pick(QuestionRepo.quiz(bank, Category.AI, count = 20), Category.AI.label)
            }
        }

        // İLERLEMEM — Favorilerim / Yanlışlarım ızgara
        Spacer(Modifier.height(8.dp))
        Text("İlerlemem", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            GridTile(Modifier.weight(1f), "⭐", "Favorilerim",
                if (favCount > 0) "$favCount soru kayıtlı" else "⭐ ile ekle",
                Palet.SeritSari, enabled = favCount > 0) {
                pick(QuestionRepo.quizFromIds(bank, favoriteIds, count = 50), "Favorilerim")
            }
            GridTile(Modifier.weight(1f), "🎯", "Yanlışlarım",
                if (wrongCount > 0) "$wrongCount tekrar bekliyor" else "Burada birikir",
                Palet.Yanlis, enabled = wrongCount > 0) {
                pick(QuestionRepo.quizFromIds(bank, wrongIds, count = 50), "Yanlışlarım")
            }
        }

        // Reklam (şimdilik test reklamı; gerçek birim yayından önce eklenir)
        Spacer(Modifier.height(4.dp))
        AdBanner()
    }
    }   // ModalNavigationDrawer içeriği
}

// --- Sol çekmece (drawer): paylaş, puanla, hakkında, günlük bildirim ---
private const val PLAY_PKG = "com.brusk.ehliyet"

private fun shareApp(ctx: Context) {
    val i = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "Ehliyet Sınav Uygulaması")
        putExtra(Intent.EXTRA_TEXT,
            "Ehliyet sınavına hazırlan! Çıkmış sorular, gerçek sınav modu ve trafik işaretleri:\n" +
                "https://play.google.com/store/apps/details?id=$PLAY_PKG")
    }
    runCatching { ctx.startActivity(Intent.createChooser(i, "Paylaş")) }
}

private fun rateApp(ctx: Context) {
    try {
        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$PLAY_PKG")))
    } catch (e: ActivityNotFoundException) {
        runCatching {
            ctx.startActivity(Intent(Intent.ACTION_VIEW,
                Uri.parse("https://play.google.com/store/apps/details?id=$PLAY_PKG")))
        }
    }
}

@Composable
private fun AppDrawer(onShare: () -> Unit, onRate: () -> Unit, onAbout: () -> Unit) {
    ModalDrawerSheet(drawerContainerColor = Palet.Asfalt) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Ehliyet Sınav", style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Black, color = Palet.Metin,
                modifier = Modifier.padding(vertical = 12.dp))
            NotifDrawerSwitch()
            DrawerRow("📤", "Uygulamayı Paylaş", onShare)
            DrawerRow("⭐", "Uygulamayı Puanla", onRate)
            DrawerRow("ℹ️", "Uygulama Hakkında", onAbout)
        }
    }
}

@Composable
private fun DrawerRow(emoji: String, title: String, onClick: () -> Unit) {
    Surface(onClick = onClick, color = Palet.Kart, shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(emoji, fontSize = 20.sp)
            Spacer(Modifier.width(14.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, color = Palet.Metin)
        }
    }
}

@Composable
private fun NotifDrawerSwitch() {
    val ctx = LocalContext.current
    var on by remember { mutableStateOf(Notifications.isEnabled(ctx)) }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> if (granted) { Notifications.setEnabled(ctx, true); on = true } }
    Surface(color = Palet.Kart, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("🔔", fontSize = 20.sp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("Günlük Soru Bildirimi", style = MaterialTheme.typography.titleMedium, color = Palet.Metin)
                Text("Her gün rastgele bir soru", style = MaterialTheme.typography.bodySmall,
                    color = Palet.MetinSoluk)
            }
            Switch(checked = on, onCheckedChange = { want ->
                if (want) {
                    val need = Build.VERSION.SDK_INT >= 33 &&
                        ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) !=
                        PackageManager.PERMISSION_GRANTED
                    if (need) launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    else { Notifications.setEnabled(ctx, true); on = true }
                } else { Notifications.setEnabled(ctx, false); on = false }
            })
        }
    }
}

@Composable
private fun AboutDialog(total: Int, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("Kapat") } },
        title = { Text("Ehliyet Sınav", fontWeight = FontWeight.Black) },
        text = {
            Text("Ehliyet (MTSK) e-sınavına hazırlık uygulaması. Çıkmış sorular, gerçek sınav modu, " +
                "konu testleri, trafik işaretleri ve daha fazlası. Tamamen çevrimdışı çalışır.\n\n" +
                "Toplam $total soru · Sürüm 1.0.0\n\n" +
                "Sorular kamuya açık çıkmış sınav verilerinden derlenmiştir. Hatalı gördüğün soruları " +
                "soru ekranındaki 🚩 ile bildirebilirsin.")
        }
    )
}

/** Konu testleri — 4 konu ayrı ayrı, ayrı ekran. Basınca hazırlık/gerçek mod sorar. */
@Composable
private fun TopicsScreen(
    bank: QuestionBank,
    solvedIds: Set<String>,
    onBack: () -> Unit,
    onStart: (Screen.Quiz) -> Unit
) {
    BackHandler(onBack = onBack)
    var modePick by remember { mutableStateOf<Pair<List<Question>, String>?>(null) }
    modePick?.let { (qs, title) ->
        ModePickDialog(
            title = title,
            onDismiss = { modePick = null },
            onPractice = { modePick = null; onStart(Screen.Quiz(qs, title, practice = true)) },
            onExam = { modePick = null; onStart(Screen.Quiz(qs, title, practice = false)) }
        )
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(onClick = onBack, color = Palet.Kart, shape = CircleShape, modifier = Modifier.size(44.dp)) {
                Box(contentAlignment = Alignment.Center) { Text("‹", fontSize = 26.sp, fontWeight = FontWeight.Black) }
            }
            Spacer(Modifier.width(12.dp))
            Text("🧭 Konu Testleri", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black)
        }
        for (key in Exam.DISTRIBUTION.keys) {
            val qs = bank.questions.filter { it.section == key }
            val solved = qs.count { it.id in solvedIds }
            val sub = if (qs.isEmpty()) "Henüz soru yok" else "${qs.size} soru · $solved çözüldü"
            StudyCard(sectionEmoji(key), Sections.label(key), sub, Palet.konu(key),
                enabled = qs.isNotEmpty()) {
                modePick = QuestionRepo.bySection(bank, key, count = 20) to Sections.label(key)
            }
        }
    }
}

/** Çıkmış sınavların tarih tarih (alt alta) listesi — ayrı ekran, kaydırmalı. */
@Composable
private fun ExamListScreen(
    bank: QuestionBank,
    solvedIds: Set<String>,
    onBack: () -> Unit,
    onStart: (Screen.Quiz) -> Unit
) {
    BackHandler(onBack = onBack)
    // Sınava basınca önce mod sorulur (hazırlık / gerçek).
    var modePick by remember { mutableStateOf<Pair<List<Question>, String>?>(null) }
    modePick?.let { (qs, title) ->
        ModePickDialog(
            title = title,
            onDismiss = { modePick = null },
            onPractice = { modePick = null; onStart(Screen.Quiz(qs, title, practice = true)) },
            onExam = { modePick = null; onStart(Screen.Quiz(qs, title, practice = false)) }
        )
    }
    // Yıl filtresi: "Hepsi" + veride gerçekten olan yıllar (yeni→eski)
    fun yearOf(date: String) = date.trim().substringAfterLast(' ')
    val years = remember(bank) {
        listOf("Hepsi") + bank.exams.map { yearOf(it.date) }.distinct().sortedDescending()
    }
    var selectedYear by remember { mutableStateOf("Hepsi") }
    val shown = if (selectedYear == "Hepsi") bank.exams
                else bank.exams.filter { yearOf(it.date) == selectedYear }

    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BackButton(onBack)
            Spacer(Modifier.width(12.dp))
            Text("📅 Çıkmış Sınavlar", style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Black)
        }
        // Yıl sekmeleri (yatay kaydırmalı)
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 10.dp)
        ) {
            items(years) { y ->
                FilterChip(
                    selected = selectedYear == y,
                    onClick = { selectedYear = y },
                    label = { Text(y, fontWeight = FontWeight.Bold) }
                )
            }
        }
        Text("${shown.size} sınav • en yeni üstte",
            Modifier.padding(bottom = 10.dp),
            style = MaterialTheme.typography.bodyMedium, color = Palet.MetinSoluk)
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            items(shown) { ex ->
                val qs = QuestionRepo.examByDate(bank, ex)
                val solved = qs.count { it.id in solvedIds }
                val done = solved >= qs.size && qs.isNotEmpty()
                val sub = when {
                    done -> "✓ Tamamlandı • ${qs.size} soru"
                    solved > 0 -> "${qs.size} soru • $solved çözüldü"
                    else -> "${qs.size} soru • çözülmedi"
                }
                StudyCard("📋", "${ex.date} Çıkmış Soruları", sub,
                    if (done) Palet.Dogru else Color(0xFFFFA63D), enabled = qs.isNotEmpty()) {
                    modePick = qs to ex.date
                }
            }
        }
    }
}

/** Sağ üstte koyu/açık tema düğmesi; tercih kaydedilir. */
@Composable
private fun ThemeToggle() {
    val ctx = LocalContext.current
    Surface(
        onClick = {
            Palet.dark = !Palet.dark
            ctx.getSharedPreferences("ehliyet", Context.MODE_PRIVATE).edit()
                .putBoolean("dark", Palet.dark).apply()
        },
        color = Palet.Kart, shape = CircleShape,
        modifier = Modifier.size(48.dp).semantics { contentDescription = "Tema değiştir" }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(if (Palet.dark) "🌙" else "☀️", fontSize = 22.sp)
        }
    }
}

private fun sectionEmoji(key: String): String = when (key) {
    "trafik_ve_cevre" -> "🚦"
    "ilk_yardim" -> "🚑"
    "arac_teknigi" -> "🔧"
    "trafik_adabi" -> "🤝"
    else -> "📗"
}

/** Test başlamadan önce mod seçimi: açıklama kartının kendisi butondur. */
@Composable
private fun ModePickDialog(
    title: String, onDismiss: () -> Unit, onPractice: () -> Unit, onExam: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ModeOption("📖", "Hazırlık Modu",
                    "Her sorudan sonra doğru cevap ve açıklama gösterilir.",
                    Palet.Dogru, onPractice)
                ModeOption("📝", "Gerçek Sınav Modu",
                    "Cevaplar gösterilmez; sonuç sınav bitince açıklanır.",
                    Palet.SeritSari, onExam)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Vazgeç", color = Palet.MetinSoluk) }
        }
    )
}

/** Mod seçim kartı — tüm metin tıklanabilir buton. */
@Composable
private fun ModeOption(emoji: String, title: String, desc: String, tint: Color, onClick: () -> Unit) {
    Surface(onClick = onClick, color = Palet.KartUst, shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.5.dp, tint.copy(alpha = 0.6f)), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(emoji, fontSize = 24.sp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold, color = tint)
                Text(desc, style = MaterialTheme.typography.bodyMedium, color = Palet.Metin)
            }
        }
    }
}

/** Ana ekranın vitrini: ufka uzanan yol ve sınavı başlatan düğme. */
@Composable
private fun ExamHero(enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
            .background(Brush.verticalGradient(listOf(Palet.LevhaMavi, Palet.LevhaKoyu)))
    ) {
        RoadArt(Modifier.matchParentSize())
        Column(Modifier.padding(22.dp)) {
            Text("Gerçek Sınav", fontSize = 28.sp, lineHeight = 34.sp,
                fontWeight = FontWeight.Black, color = Color.White)
            Spacer(Modifier.height(4.dp))
            Text("${Exam.TOTAL} soru, ${Exam.MINUTES} dakika\nGeçmek için ${Exam.PASS} doğru",
                style = MaterialTheme.typography.bodyLarge, color = Color.White)
            Spacer(Modifier.height(68.dp))
            Button(onClick = onClick, enabled = enabled, shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(54.dp)) {
                Text("Sınava Başla", style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold)
            }
        }
    }
}

/** Perspektifli yol; şerit çizgileri izleyiciye doğru akar. */
@Composable
private fun RoadArt(modifier: Modifier) {
    val flow = rememberInfiniteTransition(label = "yol")
    val phase by flow.animateFloat(0f, 1f,
        infiniteRepeatable(tween(1600, easing = LinearEasing)), label = "serit")
    Canvas(modifier) {
        val horizon = size.height * 0.46f
        val depth = size.height - horizon
        val cx = size.width * 0.66f
        // t: 0 = ufuk, 1 = kartın altı
        fun quad(half: Float, t0: Float, t1: Float) = Path().apply {
            val w0 = half * (0.05f + 0.95f * t0); val w1 = half * (0.05f + 0.95f * t1)
            val y0 = horizon + depth * t0; val y1 = horizon + depth * t1
            moveTo(cx - w0, y0); lineTo(cx + w0, y0); lineTo(cx + w1, y1); lineTo(cx - w1, y1); close()
        }
        drawRect(Color(0xFF0D2F86), Offset(0f, horizon), Size(size.width, depth))
        drawPath(quad(size.width * 0.50f, 0f, 1f), Color.White)
        drawPath(quad(size.width * 0.47f, 0f, 1f), Color(0xFF202B42))
        for (k in 0..4) {
            val a = (k + phase) / 5f
            val b = (a + 0.1f).coerceAtMost(1f)
            drawPath(quad(size.width * 0.022f, a * a, b * b), Palet.SeritSari)
        }
    }
}

/** 50 sorunun konulara dağılımı, oranlı renk şeridi olarak. */
@Composable
private fun DistributionCard() {
    Surface(color = Palet.Kart, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth().height(12.dp).clip(CircleShape),
                horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                Exam.DISTRIBUTION.forEach { (key, n) ->
                    Box(Modifier.weight(n.toFloat()).fillMaxHeight().background(Palet.konu(key)))
                }
            }
            Spacer(Modifier.height(2.dp))
            Exam.DISTRIBUTION.forEach { (key, n) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp).background(Palet.konu(key), CircleShape))
                    Spacer(Modifier.width(10.dp))
                    Text(Sections.label(key), Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium)
                    Text("$n soru", style = MaterialTheme.typography.bodyMedium, color = Palet.MetinSoluk)
                }
            }
        }
    }
}

/** Açılır-kapanır bölüm başlığı (akordeon). */
@Composable
private fun ExpandHeader(
    emoji: String, title: String, subtitle: String, tint: Color,
    open: Boolean, onClick: () -> Unit
) {
    val rot by animateFloatAsState(if (open) 90f else 0f, label = "ok")
    Surface(onClick = onClick, color = Palet.Kart, shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(52.dp).background(tint, RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center) { Text(emoji, fontSize = 26.sp) }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = Palet.MetinSoluk)
            }
            Text("›", fontSize = 28.sp, color = tint,
                modifier = Modifier.padding(horizontal = 6.dp).rotate(rot))
        }
    }
}

/** 2x2 ızgara karesi: büyük ikon üstte, başlık+alt metin altta. */
@Composable
private fun GridTile(
    modifier: Modifier, emoji: String, title: String, subtitle: String, tint: Color,
    enabled: Boolean, onClick: () -> Unit
) {
    Surface(
        onClick = onClick, enabled = enabled, color = Palet.Kart,
        shape = RoundedCornerShape(20.dp), modifier = modifier.height(140.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            Box(
                Modifier.size(48.dp).background(
                    if (enabled) tint else Palet.KartUst, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) { Text(emoji, fontSize = 26.sp) }
            Spacer(Modifier.weight(1f))
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                color = if (enabled) Palet.Metin else Palet.MetinSoluk, maxLines = 1)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Palet.MetinSoluk, maxLines = 1)
        }
    }
}

/** 3'lü satır için kompakt kare (kategori filtreleri). */
@Composable
private fun CompactTile(
    modifier: Modifier, emoji: String, title: String, count: Int, tint: Color,
    enabled: Boolean, onClick: () -> Unit
) {
    Surface(
        onClick = onClick, enabled = enabled, color = Palet.Kart,
        shape = RoundedCornerShape(18.dp), modifier = modifier.height(108.dp)
    ) {
        Column(
            Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                Modifier.size(38.dp).background(
                    if (enabled) tint else Palet.KartUst, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) { Text(emoji, fontSize = 20.sp) }
            Spacer(Modifier.weight(1f))
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold,
                color = if (enabled) Palet.Metin else Palet.MetinSoluk, maxLines = 1)
            Text("$count soru", style = MaterialTheme.typography.labelSmall,
                color = Palet.MetinSoluk, maxLines = 1)
        }
    }
}

@Composable
private fun StudyCard(
    emoji: String, title: String, subtitle: String, tint: Color,
    enabled: Boolean, onClick: () -> Unit
) {
    Surface(
        onClick = onClick, enabled = enabled, color = Palet.Kart,
        shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(52.dp).background(
                    if (enabled) tint else Palet.KartUst, RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center
            ) { Text(emoji, fontSize = 26.sp) }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                    color = if (enabled) Palet.Metin else Palet.MetinSoluk)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = Palet.MetinSoluk)
            }
            if (enabled) Text("›", fontSize = 28.sp, color = tint, modifier = Modifier.padding(horizontal = 6.dp))
        }
    }
}

@Composable
private fun QuizScreen(quiz: Screen.Quiz, onStart: (Screen.Quiz) -> Unit, onHome: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val questions = quiz.questions
    BackHandler(onBack = onHome)   // boş liste ve sonuç ekranında doğrudan ana ekrana

    if (questions.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Bu türde soru yok.")
                Spacer(Modifier.height(12.dp)); Button(onClick = onHome) { Text("Geri") }
            }
        }
        return
    }

    var index by remember { mutableIntStateOf(0) }
    var score by remember { mutableIntStateOf(0) }
    // Soru sırası -> seçilen şık. Geçiş animasyonunda çıkan soru kendi cevabını korur.
    val answers = remember { mutableStateMapOf<Int, Int>() }
    var finished by remember { mutableStateOf(false) }
    // Favoriler: soru id -> favori mi. Başlangıçta Room'dan yüklenir.
    val favorites = remember { mutableStateMapOf<String, Boolean>() }
    LaunchedEffect(Unit) { Stats.favoriteIds(context).forEach { favorites[it] = true } }
    // Hata bildirimi: açık olan soru (null = kapalı)
    var reportTarget by remember { mutableStateOf<Question?>(null) }
    reportTarget?.let { q ->
        ReportDialog(
            onDismiss = { reportTarget = null },
            onSend = { reason, note ->
                reportTarget = null
                scope.launch { Reports.submit(context, q, reason, note) }
            }
        )
    }

    // Gerçek sınav: 45 dk geri sayım; süre dolunca sınav biter.
    var remaining by remember { mutableIntStateOf((quiz.timerMinutes ?: 0) * 60) }
    if (quiz.timerMinutes != null) {
        LaunchedEffect(Unit) {
            while (remaining > 0 && !finished) {
                kotlinx.coroutines.delay(1000); remaining--
            }
            if (remaining <= 0) finished = true
        }
    }

    if (finished) {
        // Skor her zaman son cevaplardan hesaplanır (gerçek sınavda cevap değişebildiği için)
        val finalScore = questions.indices.count { answers[it] == questions[it].correctIndex }
        // Bu testte yanlış yapılan VEYA boş bırakılan sorular
        val wrongQuestions = questions.filterIndexed { i, q -> answers[i] != q.correctIndex }
        // Gerçek sınavda ilerleme kaydı bitişte yapılır (cevaplar değiştirilebildiği için)
        if (!quiz.practice) {
            LaunchedEffect(Unit) {
                questions.forEachIndexed { i, q ->
                    if (i in answers) Stats.record(context, q.id, answers[i] == q.correctIndex)
                }
            }
        }
        ResultScreen(
            title = quiz.title, score = finalScore, total = questions.size, passCount = quiz.passCount,
            wrongCount = wrongQuestions.size,
            onRetryWrong = {
                onStart(Screen.Quiz(wrongQuestions, "${quiz.title} — Yanlışların", practice = true))
            },
            onHome = onHome
        )
        return
    }

    // Süreli sınav yarıda kalırsa kaybolur, önce sor; konu çalışmasında cevaplar zaten kayıtlı.
    var askExit by remember { mutableStateOf(false) }
    val goBack = { if (quiz.timerMinutes != null) askExit = true else onHome() }
    BackHandler(onBack = goBack)
    if (askExit) {
        AlertDialog(
            onDismissRequest = { askExit = false },
            title = { Text("Sınavdan çıkılsın mı?") },
            text = { Text("Sınav yarıda kalır ve sonucun hesaplanmaz.") },
            confirmButton = { TextButton(onClick = onHome) { Text("Çık", color = Palet.Yanlis) } },
            dismissButton = { TextButton(onClick = { askExit = false }) { Text("Devam Et") } }
        )
    }

    val accent by animateColorAsState(Palet.konu(questions[index].section), label = "konu")
    val progress by animateFloatAsState((index + 1f) / questions.size, label = "ilerleme")
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            BackButton(goBack)
            Spacer(Modifier.width(12.dp))
            Text("Soru ${index + 1}/${questions.size}", Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (quiz.timerMinutes != null) {
                val total = quiz.timerMinutes * 60
                val frac = if (total > 0) remaining.toFloat() / total else 0f
                val (zemin, renk) = when {
                    remaining <= 60 -> Palet.YanlisZemin to Palet.Yanlis      // son 1 dk: kırmızı
                    frac <= 0.25f -> Palet.SariUstu to Palet.SeritSari         // son %25: sarı
                    else -> Palet.DogruZemin to Palet.Dogru                    // bol süre: yeşil
                }
                Pill("⏱ %02d:%02d".format(remaining / 60, remaining % 60), zemin, renk)
                Spacer(Modifier.width(8.dp))
            }
            // Hazırlıkta canlı puan; gerçek modda sadece işaretlenen sayısı (cevap sızdırılmaz).
            if (quiz.practice) Pill("✓ $score", Palet.DogruZemin, Palet.Dogru)
            else Pill("${answers.size}/${questions.size}", Palet.Kart, Palet.Metin)
        }
        Spacer(Modifier.height(12.dp))
        Box(Modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(Palet.KartUst)) {
            Box(Modifier.fillMaxWidth(progress).fillMaxHeight().background(accent, CircleShape))
        }

        AnimatedContent(
            targetState = index, modifier = Modifier.weight(1f).fillMaxWidth(), label = "soru",
            transitionSpec = {
                (slideInHorizontally { it / 3 } + fadeIn()) togetherWith
                    (slideOutHorizontally { -it / 3 } + fadeOut())
            }
        ) { i ->
            val q = questions[i]
            QuestionContent(
                q = q,
                selected = answers[i],
                reveal = quiz.practice,
                isFavorite = favorites[q.id] == true,
                onToggleFavorite = {
                    scope.launch { favorites[q.id] = Stats.toggleFavorite(context, q.id) }
                },
                onReport = { reportTarget = q }
            ) { choice ->
                if (i != index) return@QuestionContent
                if (quiz.practice) {
                    // Hazırlık: cevap bir kez işaretlenir, kilitlenir (anında doğru/yanlış gösterilir)
                    if (i !in answers) {
                        answers[i] = choice
                        val correct = choice == q.correctIndex
                        if (correct) score++
                        scope.launch { Stats.record(context, q.id, correct) }  // ilerleme kaydı
                    }
                } else {
                    // Gerçek sınav: cevap serbestçe değiştirilebilir (kayıt bitişte)
                    answers[i] = choice
                }
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            // Önceki — soruya geri dönüp (gerçek sınavda) cevabı değiştirmek için
            if (index > 0) {
                OutlinedButton(
                    onClick = { index-- }, shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f).height(54.dp)
                ) {
                    Text("‹ Önceki", style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold)
                }
            }
            // Hazırlıkta ilerlemek için cevap şart; gerçek sınavda soru atlanabilir/gezilebilir.
            val canNext = if (quiz.practice) index in answers else true
            Button(
                onClick = { if (index + 1 < questions.size) index++ else finished = true },
                enabled = canNext, shape = RoundedCornerShape(16.dp),
                modifier = Modifier.weight(1f).height(54.dp)
            ) {
                Text(if (index + 1 < questions.size) "Sonraki" else "Bitir",
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun BackButton(onClick: () -> Unit) {
    Surface(onClick = onClick, color = Palet.Kart, shape = CircleShape,
        modifier = Modifier.size(48.dp).semantics { contentDescription = "Geri" }) {
        Canvas(Modifier.padding(15.dp)) {
            val w = 2.5.dp.toPx()
            val tip = Offset(0f, center.y)
            drawLine(Palet.Metin, tip, Offset(size.width, center.y), w, StrokeCap.Round)
            drawLine(Palet.Metin, tip, Offset(size.width * 0.45f, size.height * 0.05f), w, StrokeCap.Round)
            drawLine(Palet.Metin, tip, Offset(size.width * 0.45f, size.height * 0.95f), w, StrokeCap.Round)
        }
    }
}

@Composable
private fun FavoriteButton(isFavorite: Boolean, onToggle: () -> Unit) {
    val label = if (isFavorite) "Favoriden çıkar" else "Favoriye ekle"
    Surface(
        onClick = onToggle, color = if (isFavorite) Palet.SeritSari.copy(alpha = 0.18f) else Palet.Kart,
        shape = CircleShape, modifier = Modifier.size(44.dp).semantics { contentDescription = label }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(if (isFavorite) "★" else "☆", fontSize = 22.sp, fontWeight = FontWeight.Black,
                color = if (isFavorite) Palet.SeritSari else Palet.MetinSoluk)
        }
    }
}

@Composable
private fun ReportButton(onClick: () -> Unit) {
    Surface(
        onClick = onClick, color = Palet.Kart, shape = CircleShape,
        modifier = Modifier.size(44.dp).semantics { contentDescription = "Soruyu bildir" }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text("🚩", fontSize = 18.sp)
        }
    }
}

@Composable
private fun ReportDialog(onDismiss: () -> Unit, onSend: (String, String) -> Unit) {
    var reason by remember { mutableStateOf(Reports.REASONS.first()) }
    var note by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Soruyu bildir", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Bu soruda ne hatalı?", style = MaterialTheme.typography.bodyMedium,
                    color = Palet.MetinSoluk)
                Reports.REASONS.forEach { r ->
                    Surface(onClick = { reason = r }, color = Color.Transparent,
                        shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = reason == r, onClick = { reason = r })
                            Text(r, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
                OutlinedTextField(
                    value = note, onValueChange = { note = it },
                    placeholder = { Text("Açıklama (isteğe bağlı)") },
                    modifier = Modifier.fillMaxWidth(), minLines = 2, maxLines = 4
                )
            }
        },
        confirmButton = { TextButton(onClick = { onSend(reason, note.trim()) }) { Text("Gönder") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Vazgeç") } }
    )
}

@Composable
private fun Pill(text: String, container: Color, content: Color) {
    Text(text, Modifier.background(container, CircleShape).padding(horizontal = 12.dp, vertical = 6.dp),
        style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = content)
}

@Composable
private fun QuestionContent(
    q: Question,
    selected: Int?,
    reveal: Boolean,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onReport: () -> Unit,
    onSelect: (Int) -> Unit
) {
    val tint = Palet.konu(q.section)
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Pill(Sections.label(q.section), tint, Palet.Asfalt)
            // Çıkmış sorunun gerçek sınav tarihi (veride varsa gösterilir)
            if (q.category == "cikmis" && q.examDate.isNotBlank()) {
                Spacer(Modifier.width(8.dp))
                Pill("📅 ${q.examDate}", Palet.Kart, Palet.MetinSoluk)
            }
            Spacer(Modifier.weight(1f))
            ReportButton(onReport)
            Spacer(Modifier.width(4.dp))
            FavoriteButton(isFavorite, onToggleFavorite)
        }
        if (q.stem.isNotBlank()) {
            Text(q.stem, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        // Soru görseli (trafik işareti / şekil) — varsa. Coil indirip önbelleğe alır.
        QuestionRepo.imageUrl(q)?.let { url ->
            Surface(color = Color.White, shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()) {
                AsyncImage(
                    model = url, contentDescription = "Soru görseli",
                    modifier = Modifier.fillMaxWidth().heightIn(max = 240.dp).padding(10.dp),
                    contentScale = ContentScale.Fit
                )
            }
        }
        Spacer(Modifier.height(4.dp))

        q.options.forEachIndexed { i, opt ->
            // Hazırlıkta (reveal) cevap kilitlenir; gerçek sınavda şıklar açık kalır (değiştirilebilir).
            OptionButton(i, opt, QuestionRepo.optionImageUrl(q, i),
                optionState(i, selected, q.correctIndex, reveal), enabled = selected == null || !reveal) {
                onSelect(i)
            }
        }

        // Açıklama yalnızca hazırlık modunda gösterilir.
        AnimatedVisibility(reveal && selected != null && q.explanation.isNotBlank(),
            enter = fadeIn() + expandVertically()) {
            Surface(color = Palet.LevhaKoyu, shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()) {
                Text("💡 ${q.explanation}", Modifier.padding(16.dp),
                    style = MaterialTheme.typography.bodyLarge, color = Color.White)
            }
        }
    }
}

private enum class OptState { NEUTRAL, CORRECT, WRONG, MUTED, SELECTED }

private fun optionState(i: Int, selected: Int?, correct: Int, reveal: Boolean): OptState = when {
    selected == null -> OptState.NEUTRAL
    !reveal -> if (i == selected) OptState.SELECTED else OptState.MUTED  // gerçek mod: doğru gizli
    i == correct -> OptState.CORRECT
    i == selected -> OptState.WRONG
    else -> OptState.MUTED
}

// Şıklar veride "A) …" diye gelir; harf ayrı rozette gösterildiği için ayıklanır.
private val optionPrefix = Regex("""^[A-Ea-e]\)\s*""")

@Composable
private fun OptionButton(
    index: Int, text: String, imageUrl: String?, state: OptState, enabled: Boolean, onClick: () -> Unit
) {
    val container by animateColorAsState(when (state) {
        OptState.CORRECT -> Palet.DogruZemin
        OptState.WRONG -> Palet.YanlisZemin
        OptState.SELECTED -> Palet.KartUst
        else -> Palet.Kart
    }, label = "zemin")
    val edge by animateColorAsState(when (state) {
        OptState.CORRECT -> Palet.Dogru
        OptState.WRONG -> Palet.Yanlis
        OptState.SELECTED -> Palet.Metin
        OptState.NEUTRAL -> Palet.KartUst
        OptState.MUTED -> Palet.Kart
    }, label = "kenar")
    val marked = state == OptState.CORRECT || state == OptState.WRONG
    val filled = marked || state == OptState.SELECTED
    val badge = when (state) {
        OptState.CORRECT -> "✓"
        OptState.WRONG -> "✗"
        else -> ('A' + index).toString()
    }
    Surface(
        onClick = onClick, enabled = enabled, color = container, border = BorderStroke(2.dp, edge),
        shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(36.dp).background(if (filled) edge else Palet.KartUst, CircleShape),
                contentAlignment = Alignment.Center) {
                Text(badge, fontWeight = FontWeight.Black,
                    color = if (filled) Palet.Asfalt else Palet.Metin)
            }
            Spacer(Modifier.width(12.dp))
            if (imageUrl != null) {                     // resimli şık (doğru levhayı seç)
                Surface(color = Color.White, shape = RoundedCornerShape(10.dp)) {
                    AsyncImage(model = imageUrl, contentDescription = "Şık görseli",
                        modifier = Modifier.heightIn(max = 90.dp).padding(6.dp),
                        contentScale = ContentScale.Fit)
                }
            } else {
                Text(text.replace(optionPrefix, ""), style = MaterialTheme.typography.bodyLarge,
                    color = if (state == OptState.MUTED) Palet.MetinSoluk else Palet.Metin)
            }
        }
    }
}

@Composable
private fun ResultScreen(
    title: String, score: Int, total: Int, passCount: Int?,
    wrongCount: Int, onRetryWrong: () -> Unit, onHome: () -> Unit
) {
    val pct = if (total == 0) 0 else score * 100 / total
    val pass = if (passCount != null) score >= passCount else pct >= 70
    val baraj = if (passCount != null) "Baraj: $passCount doğru." else "Baraj %70."
    val tint = if (pass) Palet.Dogru else Palet.SeritSari
    val sweep = remember { Animatable(0f) }
    LaunchedEffect(Unit) { sweep.animateTo(pct / 100f, tween(900, easing = FastOutSlowInEasing)) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = Palet.MetinSoluk)
        Spacer(Modifier.height(24.dp))
        Box(Modifier.size(210.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize().padding(10.dp)) {
                val stroke = Stroke(18.dp.toPx(), cap = StrokeCap.Round)
                drawArc(Palet.KartUst, 0f, 360f, false, style = stroke)
                if (sweep.value > 0f) drawArc(tint, -90f, 360f * sweep.value, false, style = stroke)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("%$pct", fontSize = 48.sp, lineHeight = 54.sp, fontWeight = FontWeight.Black)
                Text("$score / $total doğru", style = MaterialTheme.typography.bodyLarge,
                    color = Palet.MetinSoluk)
            }
        }
        Spacer(Modifier.height(28.dp))
        Text(if (pass) "🎉 Geçtin!" else "Biraz daha çalış", fontSize = 30.sp, lineHeight = 36.sp,
            fontWeight = FontWeight.Black, color = tint, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(if (pass) "$baraj Tebrikler!" else "$baraj Yanlışlarını tekrar çöz!",
            style = MaterialTheme.typography.bodyLarge, color = Palet.MetinSoluk, textAlign = TextAlign.Center)
        Spacer(Modifier.height(32.dp))
        // Yanlışları (ve boş bırakılanları) hemen tekrar çöz — sadece bu testtekiler
        if (wrongCount > 0) {
            Button(onClick = onRetryWrong, shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Palet.Yanlis),
                modifier = Modifier.fillMaxWidth().height(54.dp)) {
                Text("🎯 Yanlışlarını Çöz ($wrongCount)",
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(12.dp))
        }
        Button(onClick = onHome, shape = RoundedCornerShape(16.dp),
            colors = if (wrongCount > 0)
                ButtonDefaults.buttonColors(containerColor = Palet.Kart, contentColor = Palet.Metin)
            else ButtonDefaults.buttonColors(),
            modifier = Modifier.fillMaxWidth().height(54.dp)) {
            Text("Ana Ekran", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
    }
}
