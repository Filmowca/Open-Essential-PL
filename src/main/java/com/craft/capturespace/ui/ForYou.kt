package com.craft.capturespace.ui

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.craft.capturespace.App
import com.craft.capturespace.data.PlanItem
import com.craft.capturespace.data.Reminders
import com.craft.capturespace.data.TYPE_IMAGE
import com.craft.capturespace.shortcuts.Haptics

/**
 * Zakładka „Przegląd” w stylu Google Material Design 3:
 * podsumowanie planu dnia, szybka lista zadań do odhaczenia lub usunięcia,
 * proponowane kolekcje oraz najnowsze notatki w układzie chronologicznym.
 */
@Composable
fun ForYouTab(nav: Nav) {
    val cs = MaterialTheme.colorScheme
    val ctx = LocalContext.current
    val repo = App.instance.repo
    val cards by repoState { it.cards() }
    val items by repoState { it.items() }
    val suggestedItems by repoState { it.suggestedItems() }
    val cols by repoState { it.collections() }
    val all = cards ?: return
    val plan = items ?: return

    val today = startOfToday()
    val todayEnd = today + 86_400_000L
    val events = plan.filter { it.kind == "event" && !it.done && (it.end ?: it.start ?: today) >= today }
        .sortedBy { it.start ?: Long.MAX_VALUE }
    val tasks = (plan.filter { it.kind == "task" && !it.done } + suggestedItems.orEmpty().filter { it.kind == "task" && !it.done })
        .distinctBy { it.id }
        .sortedBy { it.start ?: Long.MAX_VALUE }
    val dueToday = tasks.count { it.start != null && it.start < todayEnd }
    val eventsToday = events.count { (it.start ?: Long.MAX_VALUE) < todayEnd }
    val suggested = all.firstOrNull { it.suggestion != null }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 120.dp),
    ) {
        Text(
            buildAnnotatedString {
                val bold = SpanStyle(fontWeight = FontWeight.SemiBold, color = cs.primary)
                if (dueToday == 0 && eventsToday == 0) {
                    append("Brak zaplanowanych terminów na dziś.")
                } else {
                    append("Na dziś masz ")
                    if (eventsToday > 0) withStyle(bold) { append(plEventsCount(eventsToday)) }
                    if (eventsToday > 0 && dueToday > 0) append(" oraz ")
                    if (dueToday > 0) withStyle(bold) { append(plTasksCount(dueToday)) }
                    append(".")
                }
            },
            style = MaterialTheme.typography.headlineMedium,
            color = cs.onSurface,
            modifier = Modifier.padding(start = 20.dp, end = 24.dp, top = 12.dp, bottom = 8.dp),
        )

        suggested?.let { card ->
            val s = card.suggestion!!
            Header("Proponowana kolekcja") { nav.homeTab = 0 }
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = cs.secondaryContainer.copy(alpha = 0.55f),
                modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
            ) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            buildAnnotatedString {
                                if (s.kind == "add") {
                                    append("Ta notatka pasuje do kolekcji ")
                                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(s.name) }
                                    append(". Dodać ją?")
                                } else {
                                    append("Masz już kilka notatek na temat ")
                                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(s.name) }
                                    append(". Utworzyć nową kolekcję?")
                                }
                            },
                            color = cs.onSurface,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f),
                        )
                        card.file?.takeIf { card.type == TYPE_IMAGE }?.let {
                            Spacer(Modifier.width(12.dp))
                            CaptureImage(it, 300, Modifier.size(84.dp).clip(RoundedCornerShape(16.dp)))
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Pill("Odrzuć", { repo.setSuggestion(card.id, null) }, Modifier.weight(1f), filled = false)
                        Pill("Sprawdź", { nav.push(Screen.Detail(card.id)) }, Modifier.weight(1f))
                    }
                }
            }
        }

        if (events.isNotEmpty()) {
            Header("Najbliższe wydarzenie") { nav.homeTab = 3 }
            val e = events.first()
            val img = e.cardId?.let { id -> all.firstOrNull { it.id == id } }?.takeIf { it.type == TYPE_IMAGE }?.file
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = LocalTones.current.card,
                border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.45f)),
                tonalElevation = 1.dp,
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .clickable { e.cardId?.let { nav.push(Screen.Detail(it)) } ?: run { nav.homeTab = 3 } },
            ) {
                Row(Modifier.padding(16.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            e.title,
                            color = cs.onSurface,
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                        InfoChip(Ico.Calendar, whenLabel(ctx, e))
                        if (e.location.isNotBlank()) InfoChip(Ico.Flag, e.location)
                    }
                    img?.let {
                        Spacer(Modifier.width(12.dp))
                        CaptureImage(it, 500, Modifier.width(120.dp).heightIn(min = 140.dp).clip(RoundedCornerShape(16.dp)))
                    }
                }
            }
        }

        Header("Zadania i przypomnienia") { nav.homeTab = 3 }
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = LocalTones.current.card,
            border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.45f)),
            tonalElevation = 1.dp,
            modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
        ) {
            Column(Modifier.padding(vertical = 8.dp)) {
                if (tasks.isEmpty()) {
                    Text(
                        "Brak zadań do wykonania.",
                        color = cs.outline,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    )
                }
                tasks.take(5).forEach { TaskLine(it) }
            }
        }

        val list = cols.orEmpty()
        if (list.isNotEmpty()) {
            Header("Kolekcje") { nav.homeTab = 2 }
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                list.forEach { c ->
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = LocalTones.current.card,
                        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.45f)),
                        tonalElevation = 1.dp,
                        modifier = Modifier
                            .width(230.dp)
                            .height(136.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .clickable { nav.push(Screen.Collection(c.id)) },
                    ) {
                        Row(Modifier.padding(14.dp)) {
                            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                                Text(plCapturesCount(c.count), color = cs.primary, style = MaterialTheme.typography.labelMedium)
                                Text(
                                    c.name,
                                    color = cs.onSurface,
                                    style = MaterialTheme.typography.titleLarge,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            c.coverFile?.let {
                                Spacer(Modifier.width(8.dp))
                                CaptureImage(it, 300, Modifier.width(80.dp).fillMaxHeight().clip(RoundedCornerShape(14.dp)))
                            }
                        }
                    }
                }
            }
        }

        if (all.isNotEmpty()) {
            Header("Ostatnie notatki") { nav.homeTab = 0 }
            Column(
                Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                all.take(6).forEach { c ->
                    CaptureCard(
                        card = c,
                        selected = false,
                        onClick = { nav.push(Screen.Detail(c.id)) },
                        onLongClick = { nav.homeTab = 0 },
                        onDelete = {
                            repo.moveToTrash(c.id)
                            Toast.makeText(ctx, "Przeniesiono do kosza", Toast.LENGTH_SHORT).show()
                        },
                    )
                }
            }
        } else {
            EmptyState(
                title = "Twoja przestrzeń jest pusta",
                message = "Użyj przycisku „Nagraj”, skrótu klawisza głośności lub kafelka w Szybkich ustawieniach, aby zapisać pierwszą notatkę.",
                icon = Ico.Sparkle,
                modifier = Modifier.padding(top = 36.dp),
            )
        }
    }
}

@Composable
private fun Header(title: String, onOpen: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            color = cs.primary,
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.weight(1f),
        )
        Text("Zobacz wszystko ›", color = cs.primary, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun InfoChip(icon: Ico, text: String) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(50),
        color = cs.secondaryContainer.copy(alpha = 0.55f),
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, cs.primary, 16.dp)
            Spacer(Modifier.width(8.dp))
            Text(text, color = cs.onSecondaryContainer, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun TaskLine(item: PlanItem) {
    val cs = MaterialTheme.colorScheme
    val ctx = LocalContext.current
    val repo = App.instance.repo
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = item.done,
            onCheckedChange = { checked ->
                Haptics.tap(ctx)
                val updated = item.copy(done = checked, suggested = false)
                repo.updateItem(updated)
                if (checked) Reminders.cancel(ctx, item.id) else Reminders.schedule(ctx, updated)
            },
        )
        Column(Modifier.weight(1f)) {
            Text(item.title, color = cs.onSurface, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (item.start != null) {
                Text(whenLabel(ctx, item), color = cs.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
        }
        IconButton(
            Ico.Trash,
            {
                Reminders.cancel(ctx, item.id)
                repo.deleteItem(item.id)
            },
            tint = cs.outline,
            description = "Usuń zadanie",
        )
    }
}
