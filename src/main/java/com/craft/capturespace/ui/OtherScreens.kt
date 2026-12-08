package com.craft.capturespace.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.craft.capturespace.App
import com.craft.capturespace.ai.Pipeline
import com.craft.capturespace.ai.TextSearch
import com.craft.capturespace.data.PlanItem
import com.craft.capturespace.data.Reminders
import com.craft.capturespace.data.TRASH_DAYS
import com.craft.capturespace.shortcuts.Haptics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
fun TopBar(title: String, nav: Nav, actions: @Composable RowScope.() -> Unit = {}) {
    val cs = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(Ico.Back, { nav.pop() }, tint = cs.onSurface, description = "Wróć")
        Spacer(Modifier.width(4.dp))
        Text(
            title,
            color = cs.onSurface,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        actions()
    }
}

// ---------- Wyszukiwarka i pytania AI ----------

@Composable
fun SearchScreen(nav: Nav) {
    val cs = MaterialTheme.colorScheme
    val repo = App.instance.repo
    var query by rememberSaveable { mutableStateOf("") }
    var submitted by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<Pipeline.SearchResult?>(null) }
    var busy by remember { mutableStateOf(false) }
    var tasks by remember { mutableStateOf<List<PlanItem>>(emptyList()) }
    val ctx = LocalContext.current
    val fr = remember { FocusRequester() }
    val kb = LocalSoftwareKeyboardController.current

    LaunchedEffect(Unit) { delay(150); fr.requestFocus() }
    LaunchedEffect(submitted) {
        if (submitted.isBlank()) return@LaunchedEffect
        busy = true
        result = withContext(Dispatchers.IO) { Pipeline.search(submitted) }
        tasks = withContext(Dispatchers.IO) {
            (repo.items() + repo.suggestedItems()).distinctBy { it.id }.filter {
                !it.done && TextSearch.match(submitted, listOf(TextSearch.Field("Zadanie", it.title, 1))) != null
            }.take(6)
        }
        busy = false
    }

    Column(Modifier.fillMaxSize().background(cs.background).statusBarsPadding()) {
        // Górny pasek wyszukiwania w stylu Google Material 3
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = cs.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(Ico.Back, { nav.pop() }, tint = cs.onSurface, description = "Wróć")
                TextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.weight(1f).focusRequester(fr),
                    placeholder = { Text("Szukaj lub zadaj pytanie po polsku…") },
                    singleLine = true,
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { submitted = query.trim(); kb?.hide() }),
                )
                if (query.isNotEmpty()) {
                    IconButton(Ico.Close, { query = ""; submitted = ""; result = null }, description = "Wyczyść")
                }
            }
        }

        val r = result
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth().imePadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (busy) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Pulse(); Spacer(Modifier.width(10.dp))
                        Text("Przeszukiwanie Twoich notatek…", color = cs.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            } else if (r == null) {
                item {
                    Text(
                        "Wpisz słowo kluczowe lub zadaj pytanie (np. „Co mam kupić?”, „Kiedy spotkanie?”), aby wyszukać odpowiedź w zapisanych notatkach i nagraniach.",
                        color = cs.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            } else {
                r.answer?.let { a ->
                    item {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = cs.secondaryContainer.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(Modifier.padding(16.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Ico.Sparkle, cs.primary, 18.dp)
                                    Spacer(Modifier.width(8.dp))
                                    SectionLabel("Odpowiedź AI")
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(a, color = cs.onSurface, style = MaterialTheme.typography.bodyLarge)
                                Spacer(Modifier.height(10.dp))
                                AiHint()
                            }
                        }
                    }
                }
                r.note?.let { item { Text(it, color = cs.outline, style = MaterialTheme.typography.bodySmall) } }
                if (tasks.isNotEmpty()) {
                    item {
                        SectionLabel("Pasujące zadania")
                        Spacer(Modifier.height(8.dp))
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = LocalTones.current.card,
                            border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(Modifier.padding(vertical = 6.dp)) {
                                tasks.forEach { task ->
                                    Row(
                                        Modifier
                                            .fillMaxWidth()
                                            .clickable { task.cardId?.let { id -> nav.push(Screen.Detail(id)) } }
                                            .padding(horizontal = 10.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Checkbox(
                                            checked = task.done,
                                            onCheckedChange = { checked ->
                                                Haptics.tap(ctx)
                                                val updated = task.copy(done = checked, suggested = false)
                                                repo.updateItem(updated)
                                                if (checked) Reminders.cancel(ctx, updated.id) else Reminders.schedule(ctx, updated)
                                            },
                                        )
                                        Column {
                                            Text(task.title, color = cs.onSurface, style = MaterialTheme.typography.bodyLarge)
                                            if (task.start != null) {
                                                Text(whenLabel(ctx, task), color = cs.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                if (r.cards.isEmpty() && tasks.isEmpty()) {
                    item {
                        EmptyState(
                            title = "Brak wyników",
                            message = "Nie znaleziono notatek ani zadań pasujących do wpisanej frazy.",
                            icon = Ico.Search,
                            modifier = Modifier.padding(top = 32.dp),
                        )
                    }
                }
                if (r.cards.isNotEmpty()) {
                    item { SectionLabel(if (r.answer != null) "Źródła odpowiedzi" else "Znalezione notatki") }
                    items(r.cards, key = { it.id }) { c ->
                        Column {
                            CaptureCard(
                                card = c,
                                selected = false,
                                onClick = { nav.push(Screen.Detail(c.id)) },
                                onLongClick = {},
                            )
                            r.hits[c.id]?.let { h ->
                                val s = h.start.coerceIn(0, h.snippet.length)
                                val e = h.end.coerceIn(s, h.snippet.length)
                                Text(
                                    buildAnnotatedString {
                                        withStyle(SpanStyle(color = cs.primary, fontWeight = FontWeight.Medium)) { append(h.field + " · ") }
                                        append(h.snippet.substring(0, s))
                                        withStyle(SpanStyle(color = cs.onSurface, fontWeight = FontWeight.SemiBold)) {
                                            append(h.snippet.substring(s, e))
                                        }
                                        append(h.snippet.substring(e))
                                    },
                                    color = cs.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 6.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------- Widok pojedynczej kolekcji ----------

@Composable
fun CollectionScreen(nav: Nav, id: Long) {
    val cs = MaterialTheme.colorScheme
    val repo = App.instance.repo
    val col by repoState(id) { it.collection(id) }
    val cards by repoState(id) { it.collectionCards(id) }
    var rename by remember { mutableStateOf(false) }
    var remove by remember { mutableStateOf(false) }
    var removeCard by remember { mutableStateOf<Long?>(null) }
    val c = col

    Column(Modifier.fillMaxSize().background(cs.background)) {
        TopBar(c?.name ?: "", nav) {
            IconButton(Ico.Edit, { rename = true }, description = "Zmień nazwę")
            IconButton(Ico.Trash, { remove = true }, description = "Usuń kolekcję")
        }
        val list = cards ?: return@Column
        if (list.isEmpty()) {
            EmptyState(
                title = "Pusta kolekcja",
                message = "Brak notatek w tej kolekcji. Otwórz dowolną notatkę i wybierz „Dodaj do kolekcji”.",
                icon = Ico.Folder,
                modifier = Modifier.padding(top = 56.dp),
            )
        }
        LazyVerticalStaggeredGrid(
            columns = StaggeredGridCells.Fixed(gridColumns()),
            contentPadding = PaddingValues(16.dp),
            verticalItemSpacing = 12.dp,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(list, key = { it.id }) { card ->
                CaptureCard(
                    card = card,
                    selected = false,
                    onClick = { nav.push(Screen.Detail(card.id)) },
                    onLongClick = { removeCard = card.id },
                )
            }
        }
    }

    if (rename && c != null) {
        var v by remember { mutableStateOf(c.name) }
        var err by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { rename = false },
            shape = RoundedCornerShape(24.dp),
            title = { Text("Zmień nazwę kolekcji") },
            text = {
                Column {
                    OutlinedTextField(
                        value = v,
                        onValueChange = { v = it; err = false },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                    )
                    if (err) Text("Kolekcja o tej nazwie już istnieje", color = cs.error, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                TextButton(onClick = { if (repo.renameCollection(id, v)) rename = false else err = true }) { Text("Zapisz") }
            },
            dismissButton = { TextButton(onClick = { rename = false }) { Text("Anuluj") } },
        )
    }
    if (remove) {
        AlertDialog(
            onDismissRequest = { remove = false },
            shape = RoundedCornerShape(24.dp),
            title = { Text("Usunąć kolekcję?") },
            text = { Text("Notatki znajdujące się w tej kolekcji pozostaną na liście Twoich notatek.") },
            confirmButton = {
                TextButton(onClick = { remove = false; repo.deleteCollection(id); nav.pop() }) {
                    Text("Usuń", color = cs.error)
                }
            },
            dismissButton = { TextButton(onClick = { remove = false }) { Text("Anuluj") } },
        )
    }
    removeCard?.let { cid ->
        AlertDialog(
            onDismissRequest = { removeCard = null },
            shape = RoundedCornerShape(24.dp),
            title = { Text("Usunąć z kolekcji?") },
            text = { Text("Usunięcie notatki z tej kolekcji nie skasuje samej notatki.") },
            confirmButton = {
                TextButton(onClick = { repo.removeFromCollection(cid, id); removeCard = null }) {
                    Text("Usuń z kolekcji", color = cs.error)
                }
            },
            dismissButton = { TextButton(onClick = { removeCard = null }) { Text("Anuluj") } },
        )
    }
}

// ---------- Kosz ----------

@Composable
fun TrashScreen(nav: Nav) {
    val cs = MaterialTheme.colorScheme
    val repo = App.instance.repo
    val cards by repoState { it.trash() }
    var emptyAll by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(cs.background)) {
        TopBar("Kosz", nav) {
            if (!cards.isNullOrEmpty()) {
                IconButton(Ico.Trash, { emptyAll = true }, tint = cs.error, description = "Opróżnij kosz")
            }
        }
        Text(
            "Notatki w Koszu są trwale usuwane po upływie $TRASH_DAYS dni.",
            color = cs.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
        )
        val list = cards ?: return@Column
        if (list.isEmpty()) {
            EmptyState(
                title = "Kosz jest pusty",
                message = "Usunięte notatki będą przechowywane tutaj przez 30 dni.",
                icon = Ico.Trash,
                modifier = Modifier.padding(top = 56.dp),
            )
        }
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(list, key = { it.id }) { c ->
                val left = (TRASH_DAYS - ((System.currentTimeMillis() - (c.deletedAt ?: 0)) / 86_400_000L).toInt()).coerceAtLeast(0)
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = LocalTones.current.card,
                    border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(c.displayTitle, color = cs.onSurface, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("Pozostało dni: $left", color = cs.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                        }
                        IconButton(Ico.Restore, { repo.restore(c.id) }, tint = cs.primary, description = "Przywróć")
                        IconButton(Ico.Trash, { repo.deleteForever(c.id) }, tint = cs.error, description = "Usuń na zawsze")
                    }
                }
            }
        }
    }

    if (emptyAll) {
        AlertDialog(
            onDismissRequest = { emptyAll = false },
            shape = RoundedCornerShape(24.dp),
            title = { Text("Opróżnić kosz?") },
            text = { Text("Wszystkie elementy w Koszu zostaną trwale usunięte bez możliwości przywrócenia.") },
            confirmButton = {
                TextButton(onClick = { emptyAll = false; cards?.forEach { repo.deleteForever(it.id) } }) {
                    Text("Usuń trwale", color = cs.error)
                }
            },
            dismissButton = { TextButton(onClick = { emptyAll = false }) { Text("Anuluj") } },
        )
    }
}

// ---------- Ekran powitalny (Material Design 3) ----------

@Composable
fun OnboardingScreen(onDone: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxSize()
            .background(cs.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
    ) {
        Spacer(Modifier.height(28.dp))
        Box(
            Modifier.size(64.dp).clip(RoundedCornerShape(20.dp)).background(cs.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Ico.Mic, cs.onPrimaryContainer, 30.dp)
        }
        Spacer(Modifier.height(20.dp))
        Text(
            "Witaj w Open Essential",
            style = MaterialTheme.typography.headlineMedium,
            color = cs.onSurface,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Twoja osobista przestrzeń na notatki głosowe, myśli, dokumenty i zrzuty ekranu — z lokalnym AI po polsku.",
            style = MaterialTheme.typography.bodyLarge,
            color = cs.onSurfaceVariant,
        )
        Spacer(Modifier.height(24.dp))
        Tip(
            Ico.Mic,
            "Nagrywaj i podsumowuj po polsku",
            "Whisper zamienia mowę na tekst, a lokalny model Qwen wyciąga krótki tytuł, 3–4 najważniejsze konkrety i zadania do zrobienia.",
        )
        Tip(
            Ico.Image,
            "Analizuj zdjęcia i zrzuty ekranu",
            "Zapisuj ważne ekrany oraz dokumenty PDF/Office i błyskawicznie wyciągaj z nich kluczowe informacje.",
        )
        Tip(
            Ico.Check,
            "Wygodne zadania i przypomnienia",
            "Odhaczaj zadania jednym dotknięciem prosto z listy notatek lub zakładki Zadania.",
        )
        Tip(
            Ico.Screen,
            "Szybkie skróty bez dedykowanego przycisku",
            "Używaj przycisku głośności, kafelka w Szybkich ustawieniach lub pływającego przycisku nagrywania.",
        )
        Spacer(Modifier.height(20.dp))
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = cs.secondaryContainer.copy(alpha = 0.5f),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                "100% prywatności offline: modele AI działają wyłącznie na procesorze telefonu. Nie potrzebujesz konta ani klucza API.",
                color = cs.onSecondaryContainer,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(14.dp),
            )
        }
        Spacer(Modifier.height(24.dp))
        Pill("Rozpocznij", onDone, Modifier.fillMaxWidth())
    }
}

@Composable
private fun Tip(icon: Ico, title: String, body: String) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = LocalTones.current.card,
        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
            Box(
                Modifier.size(38.dp).clip(CircleShape).background(cs.primaryContainer.copy(alpha = 0.7f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, cs.onPrimaryContainer, 18.dp)
            }
            Spacer(Modifier.width(14.dp))
            Column {
                Text(title, color = cs.onSurface, style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(2.dp))
                Text(body, color = cs.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
