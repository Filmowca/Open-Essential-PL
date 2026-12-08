@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.craft.capturespace.ui

import android.content.Context
import android.content.Intent
import android.text.format.DateFormat
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.craft.capturespace.App
import com.craft.capturespace.ai.Limits
import com.craft.capturespace.ai.Pipeline
import com.craft.capturespace.ai.Similarity
import com.craft.capturespace.capture.CaptureActivity
import com.craft.capturespace.data.Card
import com.craft.capturespace.data.PlanItem
import com.craft.capturespace.data.Reminders
import com.craft.capturespace.data.TYPE_IMAGE
import com.craft.capturespace.data.TYPE_NOTE
import com.craft.capturespace.data.TYPE_VOICE
import com.craft.capturespace.shortcuts.Haptics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.Date

@Composable
fun HomeScreen(nav: Nav) {
    val cs = MaterialTheme.colorScheme
    val ctx = LocalContext.current
    androidx.activity.compose.BackHandler(enabled = nav.homeTab != 0) { nav.homeTab = 0 }

    Scaffold(
        containerColor = cs.background,
        topBar = {
            GoogleSearchTopBar(
                onSearch = { Haptics.tap(ctx); nav.push(Screen.Search) },
                onSettings = { Haptics.tap(ctx); nav.push(Screen.Settings) },
            )
        },
        bottomBar = {
            NavigationBar(
                containerColor = cs.surfaceContainer,
                tonalElevation = 3.dp,
            ) {
                val tabs = listOf(
                    Triple(0, "Notatki", Ico.Note),
                    Triple(1, "Przegląd", Ico.Sparkle),
                    Triple(2, "Kolekcje", Ico.Folder),
                    Triple(3, "Zadania", Ico.Check),
                )
                tabs.forEach { (idx, label, ico) ->
                    val selected = nav.homeTab == idx
                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            if (nav.homeTab != idx) Haptics.tap(ctx)
                            nav.homeTab = idx
                        },
                        icon = {
                            Icon(
                                ico,
                                tint = if (selected) cs.onSecondaryContainer else cs.onSurfaceVariant,
                                size = 22.dp,
                            )
                        },
                        label = { Text(label, maxLines = 1) },
                    )
                }
            }
        },
        floatingActionButton = {
            if (nav.homeTab == 0 || nav.homeTab == 1) {
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Dodatkowy przycisk szybkiego dodawania (notatka tekstowa, zdjęcie, zrzut ekranu)
                    SmallFloatingActionButton(
                        onClick = {
                            Haptics.tap(ctx)
                            ctx.startActivity(
                                Intent(ctx, CaptureActivity::class.java)
                                    .setAction(CaptureActivity.ACTION)
                                    .putExtra("mode", "menu")
                            )
                        },
                        shape = RoundedCornerShape(14.dp),
                        containerColor = cs.secondaryContainer,
                        contentColor = cs.onSecondaryContainer,
                    ) {
                        Icon(Ico.Plus, cs.onSecondaryContainer, 20.dp)
                    }
                    // Główny przycisk nagrywania w stylu Dyktafonu Google / Google Keep
                    ExtendedFloatingActionButton(
                        onClick = {
                            Haptics.tap(ctx)
                            ctx.startActivity(
                                Intent(ctx, CaptureActivity::class.java)
                                    .setAction(CaptureActivity.ACTION)
                                    .putExtra("mode", "voice")
                            )
                        },
                        shape = RoundedCornerShape(20.dp),
                        containerColor = cs.primary,
                        contentColor = cs.onPrimary,
                        icon = { Icon(Ico.Mic, cs.onPrimary, 22.dp) },
                        text = { Text("Nagraj", style = MaterialTheme.typography.labelLarge) },
                    )
                }
            }
        },
    ) { innerPadding ->
        Box(Modifier.fillMaxSize().padding(innerPadding)) {
            when (nav.homeTab) {
                0 -> Centered(760) { NotesStreamTab(nav) }
                1 -> Centered(920) { ForYouTab(nav) }
                2 -> Centered(920) { CollectionsTab(nav) }
                else -> Centered(760) { TasksTab() }
            }
        }
    }
}

/** Górny pasek wyszukiwania i ustawień w stylu Google Keep / Dyktafonu Google. */
@Composable
private fun GoogleSearchTopBar(onSearch: () -> Unit, onSettings: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Box(
        Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = cs.surfaceContainerHigh,
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxWidth()
                .height(54.dp)
                .clip(RoundedCornerShape(28.dp))
                .clickable(onClick = onSearch),
        ) {
            Row(
                Modifier.fillMaxSize().padding(start = 16.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Ico.Search, cs.onSurfaceVariant, 20.dp)
                Spacer(Modifier.width(12.dp))
                Text(
                    text = "Przeszukaj notatki i nagrania…",
                    style = MaterialTheme.typography.bodyLarge,
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                AvatarCircle(
                    size = 38.dp,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClickLabel = "Profil i ustawienia", onClick = onSettings)
                        .semantics {
                            contentDescription = "Profil i ustawienia" +
                                (Avatars.find(Avatars.current.value)?.let { ", awatar: ${it.description}" } ?: "")
                        },
                )
            }
        }
    }
}

/** Chronologiczny strumień notatek i nagrań z datą/godziną, odhaczaniem zadań i szybkim usuwaniem. */
@Composable
private fun NotesStreamTab(nav: Nav) {
    val cs = MaterialTheme.colorScheme
    val ctx = LocalContext.current
    val repo = App.instance.repo
    val settings = App.instance.settings
    var filter by rememberSaveable { mutableStateOf("all") }
    val cards by repoState { it.cards() }
    val activeTasks by repoState { it.items("task") }
    val suggestedTasks by repoState { it.suggestedItems().filter { item -> item.kind == "task" } }
    val selected = remember { mutableStateListOf<Long>() }
    var addTo by remember { mutableStateOf<List<Long>?>(null) }

    val list = cards ?: return
    val tasksByCard = remember(activeTasks, suggestedTasks) {
        (activeTasks.orEmpty() + suggestedTasks.orEmpty())
            .filter { it.cardId != null }
            .distinctBy { it.id }
            .groupBy { it.cardId!! }
    }
    val shown = when (filter) {
        "voice" -> list.filter { it.type == TYPE_VOICE }
        "note" -> list.filter { it.type == TYPE_NOTE }
        "image" -> list.filter { it.type == TYPE_IMAGE }
        else -> list
    }
    val suggestion = list.firstOrNull { it.suggestion != null }

    Column(Modifier.fillMaxSize()) {
        if (selected.isNotEmpty()) {
            Surface(
                color = cs.secondaryContainer,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(Ico.Close, { selected.clear() }, tint = cs.onSecondaryContainer, description = "Anuluj zaznaczenie")
                    Text(
                        "Zaznaczono: ${selected.size}",
                        color = cs.onSecondaryContainer,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(Ico.Folder, { addTo = selected.toList() }, tint = cs.onSecondaryContainer, description = "Dodaj do kolekcji")
                    IconButton(
                        Ico.Trash,
                        {
                            selected.forEach { repo.moveToTrash(it) }
                            Toast.makeText(ctx, "Przeniesiono do kosza", Toast.LENGTH_SHORT).show()
                            selected.clear()
                        },
                        tint = cs.error,
                        description = "Usuń",
                    )
                }
            }
        } else if (settings.showFilters && list.isNotEmpty()) {
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Chip("Wszystkie", filter == "all") { filter = "all" }
                Chip("Głosowe", filter == "voice") { filter = "voice" }
                Chip("Notatki", filter == "note") { filter = "note" }
                Chip("Obrazy", filter == "image") { filter = "image" }
            }
        }

        if (list.isEmpty()) {
            EmptyState(
                title = "Brak zapisanych notatek",
                message = "Dotknij przycisku „Nagraj”, aby utworzyć notatkę głosową z automatycznym podsumowaniem po polsku, albo użyj przycisku „+”, aby dodać tekst, zdjęcie lub zrzut ekranu.",
                icon = Ico.Mic,
                modifier = Modifier.padding(top = 56.dp),
            )
            return@Column
        }

        if (shown.isEmpty()) {
            EmptyState(
                title = "Brak elementów w tym filtrze",
                message = "Wybierz inną kategorię powyżej lub dodaj nowe nagranie.",
                icon = Ico.Note,
                modifier = Modifier.padding(top = 48.dp),
            )
            return@Column
        }

        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            if (suggestion != null && filter == "all") {
                item(key = "suggestion") { SuggestionBanner(suggestion, nav) }
            }
            items(shown, key = { it.id }) { c ->
                CaptureCard(
                    card = c,
                    selected = c.id in selected,
                    onClick = {
                        if (selected.isNotEmpty()) {
                            if (c.id in selected) selected.remove(c.id) else selected.add(c.id)
                        } else {
                            nav.push(Screen.Detail(c.id))
                        }
                    },
                    onLongClick = {
                        if (c.id in selected) selected.remove(c.id) else selected.add(c.id)
                    },
                    tasks = tasksByCard[c.id].orEmpty(),
                    onToggleTask = { task ->
                        val nextDone = !task.done
                        val updated = task.copy(done = nextDone, suggested = false)
                        repo.updateItem(updated)
                        if (nextDone) Reminders.cancel(ctx, updated.id) else Reminders.schedule(ctx, updated)
                    },
                    onDelete = {
                        repo.moveToTrash(c.id)
                        Toast.makeText(ctx, "Przeniesiono do kosza", Toast.LENGTH_SHORT).show()
                    },
                )
            }
        }
    }

    addTo?.let { ids ->
        AddToCollectionDialog(ids, onDone = { addTo = null; selected.clear() })
    }
}

@Composable
private fun SuggestionBanner(card: Card, nav: Nav) {
    val cs = MaterialTheme.colorScheme
    val s = card.suggestion ?: return
    val repo = App.instance.repo
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = cs.secondaryContainer.copy(alpha = 0.55f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Ico.Sparkle, cs.primary, 18.dp)
                Spacer(Modifier.width(8.dp))
                SectionLabel("Propozycja kolekcji")
            }
            Spacer(Modifier.height(6.dp))
            Text(
                if (s.kind == "add") "Dodać „${card.displayTitle}” do kolekcji „${s.name}”?"
                else "Utworzyć nową kolekcję „${s.name}”?",
                color = cs.onSurface,
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill("Potwierdź", {
                    if (s.kind == "add") repo.addToCollection(card.id, s.collectionId)
                    else {
                        val id = repo.createCollection(s.name)
                        if (id > 0) {
                            repo.addToCollection(card.id, id)
                            card.embedding?.let { e ->
                                repo.embeddings()
                                    .filter { it.first != card.id && Similarity.cosine(e, it.second) >= Limits.SUGGEST_CREATE_MIN }
                                    .forEach { repo.addToCollection(it.first, id) }
                            }
                        }
                    }
                    repo.setSuggestion(card.id, null)
                })
                Pill("Sprawdź", { nav.push(Screen.Detail(card.id)) }, filled = false)
                Pill("Odrzuć", { repo.setSuggestion(card.id, null) }, filled = false)
            }
        }
    }
}

@Composable
fun AddToCollectionDialog(cardIds: List<Long>, onDone: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val repo = App.instance.repo
    val cols by repoState { it.collections() }
    var newName by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDone,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Dodaj do kolekcji") },
        text = {
            Column {
                (cols ?: emptyList()).forEach { c ->
                    Text(
                        c.name,
                        color = cs.onSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                cardIds.forEach { repo.addToCollection(it, c.id) }
                                cardIds.forEach { repo.setSuggestion(it, null) }
                                onDone()
                            }
                            .padding(vertical = 12.dp, horizontal = 8.dp),
                    )
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it; error = null },
                    placeholder = { Text("Nowa kolekcja") },
                    singleLine = true,
                    isError = error != null,
                    shape = RoundedCornerShape(14.dp),
                )
                error?.let { Text(it, color = cs.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val id = repo.createCollection(newName)
                    if (id < 0) {
                        error = "Kolekcja o tej nazwie już istnieje"
                        return@TextButton
                    }
                    cardIds.forEach { repo.addToCollection(it, id) }
                    onDone()
                },
                enabled = newName.isNotBlank(),
            ) { Text("Utwórz") }
        },
        dismissButton = {
            TextButton(onClick = onDone) { Text("Anuluj") }
        },
    )
}

// ---------- Kolekcje ----------

@Composable
private fun CollectionsTab(nav: Nav) {
    val cs = MaterialTheme.colorScheme
    val cols by repoState { it.collections() }
    var creating by remember { mutableStateOf(false) }
    val list = cols ?: return
    LazyVerticalStaggeredGrid(
        columns = StaggeredGridCells.Fixed(gridColumns()),
        contentPadding = PaddingValues(16.dp),
        verticalItemSpacing = 12.dp,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(key = "new") {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = cs.surfaceContainerLow,
                border = BorderStroke(1.dp, cs.outlineVariant),
                modifier = Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(20.dp)).clickable { creating = true },
            ) {
                Column(
                    Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(Ico.Plus, cs.primary, 26.dp)
                    Spacer(Modifier.height(8.dp))
                    Text("Utwórz kolekcję", color = cs.primary, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        items(list, key = { it.id }) { c ->
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = LocalTones.current.card,
                border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.45f)),
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).clickable { nav.push(Screen.Collection(c.id)) },
            ) {
                Column {
                    if (c.coverFile != null) {
                        CaptureImage(c.coverFile, 400, Modifier.fillMaxWidth().height(110.dp))
                    } else {
                        Box(
                            Modifier.fillMaxWidth().height(110.dp).background(cs.surfaceContainerHigh),
                            contentAlignment = Alignment.Center,
                        ) { Icon(Ico.Folder, cs.primary, 30.dp) }
                    }
                    Column(Modifier.padding(14.dp)) {
                        Text(c.name, color = cs.onSurface, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(plCapturesCount(c.count), color = cs.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        if (list.isEmpty()) {
            item(span = StaggeredGridItemSpan.FullLine, key = "empty") {
                EmptyState(
                    title = "Brak kolekcji",
                    message = "Grupuj powiązane notatki i nagrania w wygodne tematyczne kolekcje.",
                    icon = Ico.Folder,
                )
            }
        }
    }
    if (creating) CreateCollectionDialog(onDone = { id -> creating = false; if (id != null) nav.push(Screen.Collection(id)) })
}

internal fun plCapturesCount(n: Int): String {
    val mod10 = n % 10
    val mod100 = n % 100
    val word = when {
        n == 1 -> "notatka"
        mod10 in 2..4 && mod100 !in 12..14 -> "notatki"
        else -> "notatek"
    }
    return "$n $word"
}

@Composable
fun CreateCollectionDialog(onDone: (Long?) -> Unit) {
    val cs = MaterialTheme.colorScheme
    val repo = App.instance.repo
    var name by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var candidates by remember { mutableStateOf<List<Card>?>(null) }
    var searching by remember { mutableStateOf(false) }
    val picked = remember { mutableStateListOf<Long>() }
    LaunchedEffect(searching) {
        if (!searching) return@LaunchedEffect
        try {
            val r = withContext(Dispatchers.IO) { Pipeline.smartCollection(name) }
            candidates = r; picked.clear(); picked.addAll(r.map { it.id })
            if (r.isEmpty()) error = "Nie znaleziono pasujących notatek — nadal możesz utworzyć pustą kolekcję."
        } catch (e: com.craft.capturespace.ai.AiException) {
            error = e.userMessage; candidates = emptyList()
        }
        searching = false
    }
    AlertDialog(
        onDismissRequest = { onDone(null) },
        shape = RoundedCornerShape(24.dp),
        title = { Text("Nowa kolekcja") },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; error = null; candidates = null },
                    placeholder = { Text("Nazwa kolekcji") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                )
                Spacer(Modifier.height(8.dp))
                if (searching) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Pulse(); Spacer(Modifier.width(8.dp))
                        Text("Szukanie powiązanych notatek…", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    }
                }
                error?.let { Text(it, color = cs.onSurfaceVariant, style = MaterialTheme.typography.bodySmall) }
                candidates?.takeIf { it.isNotEmpty() }?.let { list ->
                    Spacer(Modifier.height(6.dp))
                    SectionLabel("Powiązane notatki")
                    LazyColumn(Modifier.heightIn(max = 240.dp)) {
                        items(list, key = { it.id }) { c ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable { if (c.id in picked) picked.remove(c.id) else picked.add(c.id) }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(c.id in picked, { if (it) picked.add(c.id) else picked.remove(c.id) })
                                Text(c.displayTitle, color = cs.onSurface, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Row {
                if (candidates == null) {
                    TextButton(onClick = { searching = true }, enabled = name.isNotBlank() && !searching) {
                        Text("Znajdź pasujące")
                    }
                }
                TextButton(
                    onClick = {
                        val id = repo.createCollection(name)
                        if (id < 0) {
                            error = "Kolekcja o tej nazwie już istnieje"
                            return@TextButton
                        }
                        picked.forEach { repo.addToCollection(it, id) }
                        onDone(id)
                    },
                    enabled = name.isNotBlank(),
                ) { Text("Utwórz") }
            }
        },
        dismissButton = { TextButton(onClick = { onDone(null) }) { Text("Anuluj") } },
    )
}

// ---------- Zadania, przypomnienia i wydarzenia ----------

@Composable
private fun TasksTab() {
    val cs = MaterialTheme.colorScheme
    val ctx = LocalContext.current
    val repo = App.instance.repo
    val items by repoState { it.items() }
    val suggested by repoState { it.suggestedItems() }
    var editing by remember { mutableStateOf<PlanItem?>(null) }
    var showDone by rememberSaveable { mutableStateOf(false) }

    val all = items ?: return
    val proposed = suggested.orEmpty()
    val now = System.currentTimeMillis()
    val events = all.filter { it.kind == "event" && !it.done && (it.end ?: it.start ?: now) >= startOfToday() }
    val tasks = all.filter { it.kind == "task" && !it.done }
    val doneOrPast = all.filter { it.done || (it.kind == "event" && (it.end ?: it.start ?: now) < startOfToday()) }
    val todayEnd = startOfToday() + 86_400_000L
    val eToday = events.count { (it.start ?: 0) < todayEnd }
    val tToday = tasks.count { it.start != null && it.start < todayEnd }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            val e = plEventsCount(eToday); val k = plTasksCount(tToday)
            Text(
                when {
                    eToday > 0 && tToday > 0 -> "Na dziś masz $e oraz $k."
                    eToday > 0 -> "Na dziś masz $e."
                    tToday > 0 -> "Na dziś masz $k."
                    else -> "Brak terminów na dzisiaj."
                },
                style = MaterialTheme.typography.headlineSmall,
                color = cs.onSurface,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "Zadania i przypomnienia wyciągnięte z Twoich nagrań oraz dodane ręcznie.",
                style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Pill("Dodaj zadanie", { editing = PlanItem(0, null, "task", "", null, null, false, "", false, now) })
                Pill("Dodaj wydarzenie", { editing = PlanItem(0, null, "event", "", roundUpHour(), null, false, "", false, now) }, filled = false)
            }
        }

        if (proposed.isNotEmpty()) {
            item {
                Spacer(Modifier.height(6.dp))
                SectionLabel("Proponowane z notatek (${proposed.size})")
            }
            items(proposed, key = { "s${it.id}" }) { item ->
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = cs.secondaryContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.25f)),
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (item.kind == "task") {
                            Checkbox(
                                checked = item.done,
                                onCheckedChange = { checked ->
                                    Haptics.tap(ctx)
                                    val updated = item.copy(done = checked, suggested = false)
                                    repo.updateItem(updated)
                                    if (checked) Reminders.cancel(ctx, updated.id) else Reminders.schedule(ctx, updated)
                                },
                            )
                        } else {
                            Box(Modifier.padding(12.dp).size(10.dp).clip(CircleShape).background(cs.primary))
                        }
                        Column(Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(item.title, color = cs.onSurface, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(
                                (if (item.kind == "event") "Wydarzenie · " else "Przypomnienie · ") + whenLabel(ctx, item),
                                color = cs.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        Pill("Dodaj", {
                            repo.confirmItem(item.id)?.let { confirmed -> Reminders.schedule(ctx, confirmed) }
                        }, filled = false)
                        IconButton(Ico.Trash, { repo.deleteItem(item.id) }, tint = cs.outline, description = "Odrzuć propozycję")
                    }
                }
            }
        }

        item { Spacer(Modifier.height(6.dp)); SectionLabel("Do zrobienia") }
        if (tasks.isEmpty()) {
            item {
                Text("Brak aktywnych zadań.", color = cs.outline, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 6.dp))
            }
        }
        items(tasks, key = { "t${it.id}" }) { ItemRow(it, onEdit = { editing = it }) }

        item { Spacer(Modifier.height(6.dp)); SectionLabel("Wydarzenia") }
        if (events.isEmpty()) {
            item {
                Text("Brak nadchodzących wydarzeń.", color = cs.outline, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 6.dp))
            }
        }
        items(events, key = { "e${it.id}" }) { ItemRow(it, onEdit = { editing = it }) }

        if (doneOrPast.isNotEmpty()) {
            item {
                Spacer(Modifier.height(6.dp))
                Text(
                    if (showDone) "Ukryj ukończone i minione" else "Ukończone i minione (${doneOrPast.size})",
                    color = cs.primary,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { showDone = !showDone }.padding(vertical = 8.dp, horizontal = 4.dp),
                )
            }
            if (showDone) items(doneOrPast, key = { "d${it.id}" }) { ItemRow(it, onEdit = { editing = it }) }
        }
    }
    editing?.let { ItemEditor(it, onDone = { editing = null }) }
}

internal fun plTasksCount(n: Int): String {
    val mod10 = n % 10; val mod100 = n % 100
    val w = when {
        n == 1 -> "zadanie"
        mod10 in 2..4 && mod100 !in 12..14 -> "zadania"
        else -> "zadań"
    }
    return "$n $w"
}

internal fun plEventsCount(n: Int): String {
    val mod10 = n % 10; val mod100 = n % 100
    val w = when {
        n == 1 -> "wydarzenie"
        mod10 in 2..4 && mod100 !in 12..14 -> "wydarzenia"
        else -> "wydarzeń"
    }
    return "$n $w"
}

fun startOfToday(): Long = Calendar.getInstance().apply {
    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
}.timeInMillis

private fun roundUpHour(): Long = Calendar.getInstance().apply {
    add(Calendar.HOUR_OF_DAY, 1); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
}.timeInMillis

/** Polskie oznaczenie terminu: „Za 12 min”, „Zaległe o 5 min”, „Dzisiaj, 14:00”, „Jutro, 10:00”… */
fun whenLabel(ctx: Context, item: PlanItem): String {
    val s = item.start ?: return "Bez terminu"
    val now = System.currentTimeMillis()
    val diff = s - now
    val time = DateFormat.getTimeFormat(ctx).format(Date(s))
    val day = startOfToday()
    return when {
        !item.allDay && diff in 0 until 3_600_000L -> "Za ${diff / 60_000 + 1} min"
        !item.allDay && diff in -3_600_000L until 0 && !item.done -> "Zaległe o ${-diff / 60_000} min"
        s in day until day + 86_400_000L -> if (item.allDay) "Dzisiaj · Cały dzień" else "Dzisiaj, $time"
        s in day + 86_400_000L until day + 2 * 86_400_000L -> if (item.allDay) "Jutro · Cały dzień" else "Jutro, $time"
        s in day - 86_400_000L until day -> if (item.allDay) "Wczoraj" else "Wczoraj, $time"
        else -> DateFormat.getMediumDateFormat(ctx).format(Date(s)) + if (item.allDay) "" else ", $time"
    }
}

@Composable
private fun ItemRow(item: PlanItem, onEdit: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val ctx = LocalContext.current
    val repo = App.instance.repo
    var menu by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = LocalTones.current.card,
        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.45f)),
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable(onClick = onEdit),
    ) {
        Row(
            Modifier.padding(start = 6.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (item.kind == "task") {
                Checkbox(
                    checked = item.done,
                    onCheckedChange = {
                        Haptics.tap(ctx)
                        val updated = item.copy(done = it, suggested = false)
                        repo.updateItem(updated)
                        if (it) Reminders.cancel(ctx, item.id) else Reminders.schedule(ctx, updated)
                    },
                )
            } else {
                Box(
                    Modifier
                        .padding(14.dp)
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(if (item.done) cs.outline else cs.primary)
                )
            }
            Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
                Text(
                    item.title,
                    color = if (item.done) cs.outline else cs.onSurface,
                    style = MaterialTheme.typography.bodyLarge,
                    textDecoration = if (item.done) TextDecoration.LineThrough else null,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    listOf(whenLabel(ctx, item), item.location).filter { it.isNotBlank() }.joinToString(" · "),
                    color = cs.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            IconButton(
                Ico.Trash,
                {
                    Reminders.cancel(ctx, item.id)
                    repo.deleteItem(item.id)
                },
                tint = cs.outline,
                description = "Usuń",
            )
            Box {
                IconButton(Ico.More, { menu = true }, description = "Więcej opcji")
                DropdownMenu(menu, { menu = false }) {
                    DropdownMenuItem(
                        text = { Text(if (item.kind == "task") "Zamień na wydarzenie" else "Zamień na zadanie") },
                        onClick = {
                            menu = false
                            val conv = item.copy(
                                kind = if (item.kind == "task") "event" else "task",
                                start = item.start ?: if (item.kind == "task") roundUpHour() else null,
                            )
                            repo.updateItem(conv); Reminders.schedule(ctx, conv)
                        },
                    )
                    if (item.kind == "task") {
                        DropdownMenuItem(
                            text = { Text(if (item.done) "Oznacz jako niewykonane" else "Oznacz jako wykonane") },
                            onClick = {
                                menu = false
                                val next = item.copy(done = !item.done, suggested = false)
                                repo.updateItem(next)
                                if (next.done) Reminders.cancel(ctx, item.id) else Reminders.schedule(ctx, next)
                            },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Dodaj do kalendarza") },
                        onClick = { menu = false; addToCalendar(ctx, item) },
                    )
                    item.cardId?.let { cid ->
                        DropdownMenuItem(
                            text = { Text("Otwórz źródłową notatkę") },
                            onClick = {
                                menu = false
                                ctx.startActivity(Intent(ctx, MainActivity::class.java).putExtra("card", cid).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Usuń", color = cs.error) },
                        onClick = {
                            menu = false; Reminders.cancel(ctx, item.id); repo.deleteItem(item.id)
                        },
                    )
                }
            }
        }
    }
}

fun addToCalendar(ctx: Context, item: PlanItem) {
    val i = Intent(Intent.ACTION_INSERT).setData(android.provider.CalendarContract.Events.CONTENT_URI)
        .putExtra(android.provider.CalendarContract.Events.TITLE, item.title)
        .putExtra(android.provider.CalendarContract.Events.EVENT_LOCATION, item.location)
        .putExtra(android.provider.CalendarContract.EXTRA_EVENT_ALL_DAY, item.allDay)
    item.start?.let { i.putExtra(android.provider.CalendarContract.EXTRA_EVENT_BEGIN_TIME, it) }
    (item.end ?: item.start?.plus(3_600_000L))?.let { i.putExtra(android.provider.CalendarContract.EXTRA_EVENT_END_TIME, it) }
    try {
        ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: Exception) {
        Toast.makeText(ctx, "Nie znaleziono aplikacji kalendarza", Toast.LENGTH_SHORT).show()
    }
}

@Composable
fun ItemEditor(item: PlanItem, onDone: () -> Unit) {
    ItemEditorBody(item, onDone)
}

private fun dayWord(ms: Long): String? {
    val d = (ms - startOfToday()).let { if (it < 0) -1 else it / 86_400_000L }
    return when (d) { 0L -> "Dzisiaj"; 1L -> "Jutro"; else -> null }
}

@Composable
private fun TimeDateRow(label: String, value: String, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = cs.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick),
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, color = cs.onSurface, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Text(value, color = cs.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.width(6.dp))
            Text("›", color = cs.onSurfaceVariant, fontSize = 18.sp)
        }
    }
}

@Composable
private fun ItemEditorBody(item: PlanItem, onDone: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val ctx = LocalContext.current
    val repo = App.instance.repo
    var title by remember { mutableStateOf(item.title) }
    var start by remember { mutableStateOf(item.start) }
    var end by remember { mutableStateOf(item.end) }
    var allDay by remember { mutableStateOf(item.allDay) }
    var location by remember { mutableStateOf(item.location) }
    var error by remember { mutableStateOf<String?>(null) }

    fun pick(initial: Long?, set: (Long?) -> Unit) {
        val c = Calendar.getInstance().apply { timeInMillis = initial ?: roundUpHour() }
        android.app.DatePickerDialog(ctx, { _, y, m, d ->
            c.set(y, m, d)
            if (allDay) { c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0); set(c.timeInMillis) }
            else android.app.TimePickerDialog(ctx, { _, h, min ->
                c.set(Calendar.HOUR_OF_DAY, h); c.set(Calendar.MINUTE, min); c.set(Calendar.SECOND, 0); set(c.timeInMillis)
            }, c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), DateFormat.is24HourFormat(ctx)).show()
        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show()
    }

    fun fmt(ms: Long?) = ms?.let {
        DateFormat.getMediumDateFormat(ctx).format(Date(it)) + if (allDay) "" else " " + DateFormat.getTimeFormat(ctx).format(Date(it))
    } ?: "Wybierz czas"

    AlertDialog(
        onDismissRequest = onDone,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                if (item.id == 0L) (if (item.kind == "task") "Dodaj zadanie" else "Dodaj wydarzenie")
                else "Edytuj"
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    placeholder = { Text("Nazwa") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (item.kind == "task") "Termin wykonania" else "Czas wydarzenia",
                        color = cs.onSurface,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.weight(1f),
                    )
                    if (start != null) {
                        Text(
                            "Wyczyść",
                            color = cs.primary,
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.clickable { start = null; end = null }.padding(6.dp),
                        )
                    }
                }
                val base = Calendar.getInstance().apply { timeInMillis = start ?: roundUpHour() }
                if (!allDay) {
                    TimeDateRow("Godzina", start?.let { DateFormat.getTimeFormat(ctx).format(Date(it)) } ?: "Nie ustawiono") {
                        android.app.TimePickerDialog(ctx, { _, h, min ->
                            base.set(Calendar.HOUR_OF_DAY, h); base.set(Calendar.MINUTE, min); base.set(Calendar.SECOND, 0); start = base.timeInMillis
                        }, base.get(Calendar.HOUR_OF_DAY), base.get(Calendar.MINUTE), DateFormat.is24HourFormat(ctx)).show()
                    }
                }
                TimeDateRow("Data", start?.let { dayWord(it) ?: DateFormat.getMediumDateFormat(ctx).format(Date(it)) } ?: "Nie ustawiono") {
                    android.app.DatePickerDialog(ctx, { _, y, m, d -> base.set(y, m, d); start = base.timeInMillis },
                        base.get(Calendar.YEAR), base.get(Calendar.MONTH), base.get(Calendar.DAY_OF_MONTH)).show()
                }
                if (item.kind == "event") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Koniec", color = cs.onSurfaceVariant, modifier = Modifier.width(64.dp))
                        Text(
                            if (end == null) "Nie określono" else fmt(end),
                            color = cs.primary,
                            modifier = Modifier.clickable { pick(end ?: start) { end = it } }.padding(8.dp),
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Cały dzień", color = cs.onSurface, modifier = Modifier.weight(1f))
                        Switch(allDay, { allDay = it })
                    }
                    OutlinedTextField(
                        value = location,
                        onValueChange = { location = it },
                        placeholder = { Text("Lokalizacja") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                    )
                }
                error?.let { Text(it, color = cs.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (title.isBlank()) { error = "Wpisz nazwę"; return@TextButton }
                val s = start; val e = end
                if (s != null && e != null && e <= s) { error = "Czas zakończenia musi być późniejszy niż rozpoczęcia"; return@TextButton }
                val saved = if (item.id == 0L) {
                    val id = repo.addItem(item.kind, title, s, e, allDay, location)
                    repo.item(id)
                } else {
                    item.copy(title = title.trim(), start = s, end = e, allDay = allDay, location = location.trim()).also { repo.updateItem(it) }
                }
                saved?.let { Reminders.schedule(ctx, it) }
                onDone()
            }) { Text("Zapisz") }
        },
        dismissButton = { TextButton(onClick = onDone) { Text("Anuluj") } },
    )
}
