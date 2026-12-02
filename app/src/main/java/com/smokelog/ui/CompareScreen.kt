package com.smokelog.ui

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smokelog.SmokeLogApp
import com.smokelog.data.Cook
import com.smokelog.data.CookCompare
import com.smokelog.data.Fmt
import com.smokelog.data.TempReading
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max

class CompareViewModel(private val cookId: Long) : ViewModel() {
    private val app get() = SmokeLogApp.instance
    private val dao get() = app.db.cookDao()

    val cooks: StateFlow<List<Cook>?> = dao.observeCooks().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val settings = app.settings.state

    var allCuts by mutableStateOf(false)
    /** Cooks the person picked; null until they change the default selection. */
    var picked by mutableStateOf<Set<Long>?>(null)
    val readings = mutableStateMapOf<Long, List<TempReading>>()

    fun loadReadings(ids: Collection<Long>) = viewModelScope.launch {
        ids.filter { it !in readings }.forEach { readings[it] = dao.getReadings(it) }
    }

    private val _ai = MutableStateFlow(AiState())
    val ai: StateFlow<AiState> = _ai.asStateFlow()

    private fun withReadings(cooks: List<Cook>) = cooks.map { it to readings[it.id].orEmpty() }

    fun compare(cooks: List<Cook>, question: String?) = viewModelScope.launch {
        _ai.value = AiState(busy = true)
        _ai.value = try {
            AiState(result = app.ai.compare(withReadings(cooks), question))
        } catch (e: Exception) {
            AiState(error = e.message ?: "AI request failed")
        }
    }

    fun openInClaudeApp(context: Context, cooks: List<Cook>, question: String?) {
        _ai.value = if (com.smokelog.ai.ClaudeApp.open(context, app.ai.compareRequestForClaudeApp(withReadings(cooks), question)))
            AiState(awaitingPaste = true)
        else AiState(error = "The Claude app isn't installed. Install it from the Play Store, or use an API key in Settings.")
    }

    fun pasted(text: String?) {
        _ai.value = if (text.isNullOrBlank()) _ai.value.copy(error = "Clipboard is empty – copy Claude's reply first")
        else AiState(result = text.trim())
    }

    fun clearAi() { _ai.value = AiState() }
}

/** One color per compared cook: the chart palette's categorical slots. */
@Composable
private fun cookColors(): List<Color> = if (isSystemInDarkTheme())
    listOf(Color(0xFFD95926), Color(0xFF3987E5), Color(0xFF199E70), Color(0xFFC98500), Color(0xFFD55181))
else
    listOf(Color(0xFFEB6834), Color(0xFF2A78D6), Color(0xFF1BAF7A), Color(0xFFEDA100), Color(0xFFE87BA4))

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CompareScreen(cookId: Long, vm: CompareViewModel, onBack: () -> Unit) {
    val all by vm.cooks.collectAsState()
    val ai by vm.ai.collectAsState()
    val aiSettings by vm.settings.collectAsState()
    val context = LocalContext.current
    val withConsent = rememberAiConsent()
    val base = all?.firstOrNull { it.id == cookId }
    val colors = cookColors()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Compare cooks")
                        base?.let { b ->
                            Text(listOf(b.meat, b.cut.takeUnless { vm.allCuts }.orEmpty()).filter { it.isNotBlank() }.joinToString(" – "),
                                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            )
        },
    ) { pad ->
        if (base == null) return@Scaffold
        val matches = CookCompare.matches(all.orEmpty(), base, vm.allCuts)
        val selectedIds = (vm.picked ?: CookCompare.defaultSelection(matches, base)).filter { id -> matches.any { it.id == id } }.toSet()
        // Oldest first, so the table and chart read like a timeline.
        val shown = matches.filter { it.id in selectedIds }.reversed()
        LaunchedEffect(shown.map { it.id }) { vm.loadReadings(shown.map { it.id }) }
        val colorOf = shown.withIndex().associate { (i, c) -> c.id to colors[i % colors.size] }

        Column(
            Modifier.fillMaxSize().padding(pad).consumeWindowInsets(pad).imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (matches.size < 2) {
                Text(
                    "This is your only ${base.displayTitle.lowercase()} cook so far. Log another one to compare them." +
                        if (base.cut.isNotBlank() && !vm.allCuts) " Or include every ${base.meat.lowercase()} cut below." else "",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Section("Cooks") {
                Text("Pick up to ${CookCompare.MAX}.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    matches.forEach { c ->
                        val on = c.id in selectedIds
                        FilterChip(
                            selected = on,
                            onClick = {
                                val next = if (on) selectedIds - c.id else selectedIds + c.id
                                if (next.size <= CookCompare.MAX) vm.picked = next
                            },
                            enabled = on || selectedIds.size < CookCompare.MAX,
                            leadingIcon = colorOf[c.id]?.let { col -> { Box(Modifier.size(10.dp).background(col, CircleShape)) } },
                            label = { Text(listOfNotNull(Fmt.date(c.startTime ?: c.createdAt), c.weightLb?.let { "${Fmt.num(it)} lb" }, c.cut.takeIf { vm.allCuts && it.isNotBlank() }).joinToString(" · ")) },
                        )
                    }
                }
                if (base.cut.isNotBlank()) FilterChip(
                    selected = vm.allCuts, onClick = { vm.allCuts = !vm.allCuts },
                    label = { Text("Include every ${base.meat.lowercase()} cut") },
                )
            }

            if (shown.size >= 2) {
                Section("Internal temperature") {
                    val curves = shown.map { c -> Triple(c, colorOf.getValue(c.id), CookCompare.curve(c, vm.readings[c.id].orEmpty())) }
                    if (curves.all { it.third.size < 2 }) {
                        Text("None of these cooks has probe readings to chart.", style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        OverlayChart(curves.map { it.second to it.third })
                        Text("Main probe, hours since the meat went on.", style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Section("Side by side") { CompareTable(shown, colorOf, CookCompare.table(shown, vm.readings)) }
                AiCompareCard(
                    ai, aiSettings.hasAi, aiSettings.usesClaudeApp,
                    onAsk = { q -> withConsent { if (aiSettings.usesClaudeApp) vm.openInClaudeApp(context, shown, q) else vm.compare(shown, q) } },
                    onPaste = vm::pasted, onDismiss = vm::clearAi,
                )
            } else if (matches.size >= 2) {
                Text("Pick at least two cooks.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun CompareTable(cooks: List<Cook>, colorOf: Map<Long, Color>, rows: List<CookCompare.Row>) {
    val labelW = 104.dp
    val colW = 150.dp
    Column(Modifier.horizontalScroll(rememberScrollState())) {
        Row {
            Box(Modifier.width(labelW))
            cooks.forEach { c ->
                Box(Modifier.width(colW).padding(end = 8.dp, bottom = 6.dp)) {
                    Box(Modifier.fillMaxWidth().height(4.dp).background(colorOf[c.id] ?: Color.Gray, CircleShape))
                }
            }
        }
        rows.forEachIndexed { i, r ->
            if (i > 0) HorizontalDivider(Modifier.width(labelW + colW * cooks.size))
            Row(Modifier.padding(vertical = 6.dp)) {
                Text(r.label, Modifier.width(labelW).padding(end = 8.dp), style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                r.values.forEach { v ->
                    Text(v.ifBlank { "–" }, Modifier.width(colW).padding(end = 8.dp),
                        style = if (r.label == "Date") MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                        else MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

/** Probe curves of several cooks on one set of axes: hours since start vs °F. */
@Composable
private fun OverlayChart(series: List<Pair<Color, List<Pair<Double, Double>>>>) {
    val measurer = rememberTextMeasurer()
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val grid = MaterialTheme.colorScheme.outlineVariant
    val pts = series.flatMap { it.second }
    if (pts.isEmpty()) return
    val maxH = max(1.0, ceil(pts.maxOf { it.first }))
    val lo = floor(pts.minOf { it.second } / 25) * 25
    val hi = max(lo + 50, ceil(pts.maxOf { it.second } / 25) * 25)
    val stepF = if (hi - lo > 150) 50.0 else 25.0
    val stepH = when { maxH <= 6 -> 1.0; maxH <= 14 -> 2.0; maxH <= 28 -> 4.0; else -> 8.0 }
    val label = TextStyle(fontSize = 11.sp, color = muted)

    Canvas(Modifier.fillMaxWidth().height(220.dp)) {
        val left = 40.dp.toPx(); val bottom = 20.dp.toPx(); val top = 6.dp.toPx()
        val w = size.width - left; val h = size.height - bottom - top
        fun x(hours: Double) = left + (hours / maxH * w).toFloat()
        fun y(f: Double) = top + ((hi - f) / (hi - lo) * h).toFloat()
        var f = lo
        while (f <= hi + 0.1) {
            drawLine(grid, Offset(left, y(f)), Offset(size.width, y(f)), 1f)
            val t = measurer.measure("${f.toInt()}°", label)
            drawText(t, topLeft = Offset(left - t.size.width - 6.dp.toPx(), y(f) - t.size.height / 2))
            f += stepF
        }
        var hr = 0.0
        while (hr <= maxH + 0.01) {
            val t = measurer.measure("${hr.toInt()}h", label)
            drawText(t, topLeft = Offset((x(hr) - t.size.width / 2).coerceIn(0f, size.width - t.size.width), size.height - t.size.height))
            hr += stepH
        }
        series.forEach { (color, curve) ->
            if (curve.size < 2) return@forEach
            val path = Path()
            curve.forEachIndexed { i, (hh, ff) ->
                if (i == 0 || hh - curve[i - 1].first > CookCompare.GAP_HOURS) path.moveTo(x(hh), y(ff)) else path.lineTo(x(hh), y(ff))
            }
            drawPath(path, color, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

@Composable
private fun AiCompareCard(
    ai: AiState, enabled: Boolean, useClaudeApp: Boolean,
    onAsk: (String?) -> Unit, onPaste: (String?) -> Unit, onDismiss: () -> Unit,
) {
    var question by remember { mutableStateOf("") }
    val clipboard = LocalClipboardManager.current
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
        Column(Modifier.padding(16.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.AutoAwesome, null)
                Text("  AI comparison", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
            if (!enabled) {
                Text("Add an Anthropic API key in Settings, or switch the AI assistant to the Claude app, to have Claude compare these cooks.",
                    style = MaterialTheme.typography.bodyMedium)
                return@Column
            }
            Text("Claude looks at what changed between these cooks and what to try next time.", style = MaterialTheme.typography.bodySmall)
            ai.result?.let { SelectionContainer { Text(it, style = MaterialTheme.typography.bodyMedium) } }
            ai.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            OutlinedTextField(
                value = question, onValueChange = { question = it }, modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Ask something specific (optional)… e.g. “Which wrap worked better?”") },
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(onClick = { onAsk(question.ifBlank { null }) }, enabled = !ai.busy) {
                    Text(if (useClaudeApp) "Compare in Claude" else if (question.isBlank()) "Compare with AI" else "Ask")
                }
                if (ai.result != null) TextButton(onClick = { question = ""; onDismiss() }) { Text("Clear") }
                if (ai.busy) CircularProgressIndicator()
            }
            if (useClaudeApp && ai.awaitingPaste) {
                Text("In Claude, send the message. Then copy the reply (long-press → Copy) and paste it here.", style = MaterialTheme.typography.bodySmall)
                OutlinedButton(onClick = { onPaste(clipboard.getText()?.text) }) {
                    Icon(Icons.Default.ContentPaste, null); Text(" Paste Claude's reply")
                }
            }
        }
    }
}
