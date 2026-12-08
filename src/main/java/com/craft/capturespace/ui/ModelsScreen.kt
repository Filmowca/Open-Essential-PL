package com.craft.capturespace.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.craft.capturespace.App
import com.craft.capturespace.ai.AiException
import com.craft.capturespace.ai.LocalAi
import com.craft.capturespace.ai.ModelFile
import com.craft.capturespace.ai.ModelState
import com.craft.capturespace.ai.Models
import com.craft.capturespace.capture.Documents
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.NumberFormat

/** Pobieranie, import, weryfikacja SHA-256 i usuwanie lokalnych modeli AI. */
@Composable
fun ModelsScreen(nav: Nav) {
    val cs = MaterialTheme.colorScheme
    val ctx = LocalContext.current
    val s = App.instance.settings
    var wifiOnly by remember { mutableStateOf(s.modelsWifiOnly) }
    var importMsg by remember { mutableStateOf<String?>(null) }
    var tick by remember { mutableIntStateOf(0) }
    var testing by remember { mutableStateOf(false) }
    var testMsg by remember { mutableStateOf<String?>(null) }
    var showNotices by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { Models.refresh(ctx) }
    val picker = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            importMsg = "Kopiowanie i weryfikacja sumy SHA-256 pliku…"
            Models.import(ctx, uri) { importMsg = it; tick++ }
        }
    }
    val used = remember(tick, Models.state.toMap()) { Models.diskUsed(ctx) }
    val retired = remember(tick) { Models.retiredPresent(ctx) }

    Column(Modifier.fillMaxSize().background(cs.background)) {
        TopBar("Modele AI na urządzeniu", nav)
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        ) {
            Text(
                "Modele AI działają w całości offline na procesorze tego telefonu. Twoje nagrania i notatki nigdy nie opuszczają urządzenia.",
                color = cs.onSurface,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(vertical = 8.dp),
            )
            Text(
                "Łączny rozmiar pakietu: ${bytes(Models.TOTAL_BYTES)} (${NumberFormat.getInstance().format(Models.TOTAL_BYTES)} B). " +
                    "Każdy pobrany lub zaimportowany plik jest weryfikowany pod kątem dokładnego rozmiaru oraz sumy kontrolnej SHA-256.",
                color = cs.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
            Spacer(Modifier.height(14.dp))
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = LocalTones.current.card,
                border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .clickable { wifiOnly = !wifiOnly; s.modelsWifiOnly = wifiOnly },
            ) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Pobieraj tylko przez Wi-Fi", color = cs.onSurface, style = MaterialTheme.typography.bodyLarge)
                        Text("Wyłącz, aby zezwolić na pobieranie przez dane komórkowe.", color = cs.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(checked = wifiOnly, onCheckedChange = { wifiOnly = it; s.modelsWifiOnly = it })
                }
            }
            Spacer(Modifier.height(12.dp))
            Models.ALL.forEach {
                ModelRow(it)
                Spacer(Modifier.height(10.dp))
            }
            Pill(
                "Pobierz wszystkie modele",
                { Models.ALL.forEach { Models.download(ctx, it) } },
                Modifier.fillMaxWidth(),
                enabled = Models.ALL.any { Models.state[it.name] !is ModelState.Ready && Models.state[it.name] !is ModelState.Downloading },
            )
            Spacer(Modifier.height(8.dp))
            Pill("Importuj plik z pamięci telefonu", { picker.launch(arrayOf("*/*")) }, Modifier.fillMaxWidth(), filled = false)
            importMsg?.let {
                Text(it, color = cs.primary, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
            }
            Spacer(Modifier.height(14.dp))
            Text(
                "Zajęte miejsce przez modele: ${bytes(used)} (${NumberFormat.getInstance().format(used)} B)." +
                    if (retired.isNotEmpty()) " Obejmuje to ${retired.size} plik(i) ze starszego zestawu modeli, które można usunąć po przetestowaniu nowych." else "",
                color = cs.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
            Spacer(Modifier.height(8.dp))
            Text("Stan silnika: ${LocalAi.statusLine}", color = cs.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(10.dp))
            Pill(
                if (testing) "Sprawdzanie… (może potrwać około minuty)" else "Sprawdź silnik AI",
                {
                    testing = true; testMsg = null
                    App.instance.scope.launch {
                        val r = try {
                            LocalAi.selfTest(ctx)
                        } catch (e: AiException) {
                            "Test niezaliczony: ${e.userMessage}"
                        } catch (e: Throwable) {
                            "Test niezaliczony: ${e.message ?: e.javaClass.simpleName}"
                        }
                        withContext(Dispatchers.Main) { testMsg = r; testing = false; tick++ }
                    }
                },
                Modifier.fillMaxWidth(),
                filled = false,
                enabled = LocalAi.ready && !testing,
            )
            testMsg?.let {
                Text(it, color = cs.onSurface, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
            }
            Text(
                "Test wykonuje krótkie zadanie tekstowe oraz odczyt tekstu z wygenerowanego obrazu bezpośrednio na telefonie, podając czas odpowiedzi i zużycie pamięci RAM.",
                color = cs.outline,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 4.dp),
            )
            if (retired.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Pill(
                    "Usuń starsze pliki modeli (${bytes(retired.sumOf { it.length() })})",
                    {
                        val gone = Models.deleteRetired(ctx)
                        importMsg = if (gone.isEmpty()) "Nic nie usunięto." else "Usunięto: " + gone.joinToString()
                        tick++
                    },
                    Modifier.fillMaxWidth(),
                    filled = false,
                    danger = true,
                    enabled = LocalAi.proven,
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                "Obsługiwane formaty dokumentów: " + Documents.SUPPORTED.joinToString() + ". " +
                    "Zdjęcia są odczytywane przez model wizyjny, a mowa transkrybowana lokalnie przez Whisper.",
                color = cs.outline,
                style = MaterialTheme.typography.bodySmall,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Licencje: Qwen3.5-0.8B (zespół Qwen, Apache 2.0, kwantyzacja GGUF: Unsloth). Whisper small (OpenAI, MIT). " +
                    "Silniki natywne: llama.cpp oraz whisper.cpp (MIT).",
                color = cs.outline,
                style = MaterialTheme.typography.bodySmall,
            )
            Spacer(Modifier.height(10.dp))
            Pill(
                if (showNotices) "Ukryj treść licencji" else "Pokaż treść licencji open-source",
                { showNotices = !showNotices },
                Modifier.fillMaxWidth(),
                filled = false,
            )
            if (showNotices) {
                val notices = remember {
                    try { ctx.assets.open("NOTICES.txt").bufferedReader().readText() } catch (_: Exception) { "Brak pliku NOTICES.txt." }
                }
                Text(notices, color = cs.outline, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 8.dp))
            }
            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun ModelRow(m: ModelFile) {
    val cs = MaterialTheme.colorScheme
    val ctx = LocalContext.current
    val st = Models.state[m.name] ?: ModelState.Missing
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = LocalTones.current.card,
        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.45f)),
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(m.name, color = cs.onSurface, style = MaterialTheme.typography.titleSmall)
            Text("${m.purpose} · ${bytes(m.bytes)}", color = cs.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(10.dp))
            when (st) {
                is ModelState.Downloading -> {
                    LinearProgressIndicator(
                        progress = { st.done.toFloat() / st.total },
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(50)),
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${bytes(st.done)} z ${bytes(st.total)}", color = cs.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        Pill("Anuluj", { Models.cancel(m) }, filled = false)
                    }
                }
                ModelState.Verifying -> Text("Weryfikacja sumy SHA-256…", color = cs.primary, style = MaterialTheme.typography.bodySmall)
                ModelState.Ready -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Pobrany i zweryfikowany", color = cs.primary, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                    Pill("Usuń", { Models.delete(ctx, m) }, filled = false, danger = true)
                }
                ModelState.Missing -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Niepobrany", color = cs.outline, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    Pill("Pobierz", { Models.download(ctx, m) })
                }
                is ModelState.Failed -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(st.message, color = cs.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(8.dp))
                    Pill("Ponów", { Models.download(ctx, m) })
                    Spacer(Modifier.width(6.dp))
                    Pill("Usuń", { Models.delete(ctx, m) }, filled = false, danger = true)
                }
            }
        }
    }
}

private fun bytes(n: Long): String = if (n >= 1_000_000) "%.0f MB".format(n / 1_000_000.0) else "%.0f KB".format(n / 1_000.0)
