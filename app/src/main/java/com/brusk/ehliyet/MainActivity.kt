package com.brusk.ehliyet

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.brusk.ehliyet.data.Question
import com.brusk.ehliyet.data.QuestionRepo
import com.brusk.ehliyet.data.Sections

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    QuizApp()
                }
            }
        }
    }
}

@Composable
fun QuizApp() {
    val context = LocalContext.current
    // Sınavı bir kez kur (karışık 20 soru).
    val questions = remember { QuestionRepo.quiz(context, section = null, count = 20) }

    if (questions.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Soru bankası boş.")
        }
        return
    }

    var index by remember { mutableIntStateOf(0) }
    var score by remember { mutableIntStateOf(0) }
    var selected by remember { mutableStateOf<Int?>(null) }
    var finished by remember { mutableStateOf(false) }

    if (finished) {
        ResultScreen(score, questions.size) {
            index = 0; score = 0; selected = null; finished = false
        }
        return
    }

    val q = questions[index]
    Column(
        Modifier
            .fillMaxSize()
            .padding(20.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Spacer(Modifier.height(24.dp))
        LinearProgressIndicator(
            progress = { (index + 1f) / questions.size },
            modifier = Modifier.fillMaxWidth()
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(Sections.label(q.section), style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary)
            Text("Soru ${index + 1}/${questions.size}   •   Puan: $score",
                style = MaterialTheme.typography.labelLarge)
        }

        Text(q.stem, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)

        q.options.forEachIndexed { i, opt ->
            OptionButton(
                text = opt,
                state = optionState(i, selected, q.correctIndex),
                enabled = selected == null
            ) {
                if (selected == null) {
                    selected = i
                    if (i == q.correctIndex) score++
                }
            }
        }

        if (selected != null && q.explanation.isNotBlank()) {
            Card(Modifier.fillMaxWidth()) {
                Text(
                    "💡 ${q.explanation}",
                    Modifier.padding(14.dp),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }

        Spacer(Modifier.height(4.dp))
        Button(
            onClick = {
                if (index + 1 < questions.size) { index++; selected = null } else finished = true
            },
            enabled = selected != null,
            modifier = Modifier.fillMaxWidth().height(52.dp)
        ) {
            Text(if (index + 1 < questions.size) "Sonraki" else "Bitir", style = MaterialTheme.typography.titleMedium)
        }
        Spacer(Modifier.height(24.dp))
    }
}

private enum class OptState { NEUTRAL, CORRECT, WRONG, MUTED }

private fun optionState(i: Int, selected: Int?, correct: Int): OptState = when {
    selected == null -> OptState.NEUTRAL
    i == correct -> OptState.CORRECT
    i == selected -> OptState.WRONG
    else -> OptState.MUTED
}

@Composable
private fun OptionButton(text: String, state: OptState, enabled: Boolean, onClick: () -> Unit) {
    val container = when (state) {
        OptState.CORRECT -> Color(0xFF1B5E20)
        OptState.WRONG -> Color(0xFFB71C1C)
        OptState.MUTED -> MaterialTheme.colorScheme.surfaceVariant
        OptState.NEUTRAL -> MaterialTheme.colorScheme.secondaryContainer
    }
    val mark = when (state) {
        OptState.CORRECT -> "  ✓"
        OptState.WRONG -> "  ✗"
        else -> ""
    }
    Surface(
        onClick = onClick,
        enabled = enabled,
        color = container,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text + mark,
            Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            style = MaterialTheme.typography.bodyLarge,
            color = Color.White
        )
    }
}

@Composable
private fun ResultScreen(score: Int, total: Int, onRestart: () -> Unit) {
    val pct = if (total == 0) 0 else score * 100 / total
    val pass = pct >= 70  // ehliyet yazılıda genelde 70 baraj
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(if (pass) "🎉 Geçtin!" else "📚 Biraz daha çalış",
            style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        Text("$score / $total doğru  (%$pct)", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(6.dp))
        Text(if (pass) "70 barajını geçtin." else "Baraj %70. Tekrar dene!",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(28.dp))
        Button(onClick = onRestart, modifier = Modifier.height(52.dp)) {
            Text("Yeni Sınav", style = MaterialTheme.typography.titleMedium)
        }
    }
}
