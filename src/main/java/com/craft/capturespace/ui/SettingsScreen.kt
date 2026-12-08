package com.craft.capturespace.ui

import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon as AndroidIcon
import android.net.Uri
import android.os.Build
import android.provider.Settings as SysSettings
import android.widget.Toast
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.craft.capturespace.App
import com.craft.capturespace.R
import com.craft.capturespace.ai.LocalAi
import com.craft.capturespace.capture.CaptureActivity
import com.craft.capturespace.data.Notifications
import com.craft.capturespace.data.Reminders
import com.craft.capturespace.shortcuts.CaptureTile
import com.craft.capturespace.shortcuts.Haptics
import com.craft.capturespace.shortcuts.KeyService

@Composable
fun SettingsScreen(
    nav: Nav,
    onTheme: (Int) -> Unit,
    onDynamicColors: (Boolean) -> Unit = {},
) {
    val cs = MaterialTheme.colorScheme
    val ctx = LocalContext.current
    val s = App.instance.settings

    var tick by remember { mutableIntStateOf(0) }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val o = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) tick++ }
        owner.lifecycle.addObserver(o)
        onDispose { owner.lifecycle.removeObserver(o) }
    }
    val serviceOn = remember(tick) { keyServiceEnabled(ctx) }
    val assistantOn = remember(tick) { isDefaultAssistant(ctx) }

    var linkPreviews by remember { mutableStateOf(s.linkPreviews == "on") }
    var auto by remember { mutableStateOf(s.autoAnalyze) }
    var speechLang by remember { mutableStateOf(s.speechLanguage) }
    var theme by remember { mutableIntStateOf(s.theme) }
    var dynamicCol by remember { mutableStateOf(s.dynamicColors) }
    var filters by remember { mutableStateOf(s.showFilters) }
    var haptics by remember { mutableStateOf(s.haptics) }
    var volume by remember { mutableStateOf(s.volumeShortcut) }
    var dbl by remember { mutableStateOf(s.doublePressAction) }
    var hold by remember { mutableStateOf(s.holdAction) }
    var floating by remember { mutableStateOf(s.floatingButton) }
    var disclose by remember { mutableStateOf(false) }
    var notif by remember { mutableStateOf(s.notificationShortcut) }
    var assist by remember { mutableStateOf(s.assistAction) }
    var reminders by remember { mutableStateOf(s.reminders) }
    var lead by remember { mutableIntStateOf(s.reminderLeadMinutes) }

    Column(Modifier.fillMaxSize().background(cs.background)) {
        TopBar("Ustawienia", nav)
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        ) {
            // ---------------- Profil ----------------
            Group("Awatar profilu") {
                AvatarPicker()
            }

            // ---------------- AI i język ----------------
            Group("Lokalna analiza AI i język") {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = cs.secondaryContainer.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Text(
                            when {
                                LocalAi.ready && LocalAi.proven -> "Lokalne AI: gotowe do pracy"
                                LocalAi.ready -> "Lokalne AI: zainstalowane, nieprzetestowane"
                                else -> "Lokalne AI: nieskonfigurowane"
                            },
                            color = cs.onSecondaryContainer,
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(LocalAi.statusLine, color = cs.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Pill("Zarządzaj modelami AI na urządzeniu", { nav.push(Screen.Models) }, Modifier.fillMaxWidth(), filled = false)
                Spacer(Modifier.height(8.dp))
                Choice(
                    title = "Język transkrypcji mowy",
                    value = speechLang,
                    options = listOf(
                        "pl" to "Polski",
                        "en" to "Angielski",
                        "auto" to "Automatyczny (Auto)",
                    ),
                ) {
                    speechLang = it
                    s.speechLanguage = it
                }
                Toggle(
                    "Analizuj nowe notatki automatycznie",
                    "Działa w 100% offline na telefonie. Podsumowania są zawsze tworzone po polsku.",
                    auto,
                ) { auto = it; s.autoAnalyze = it }
            }

            // ---------------- Wygląd (Material You) ----------------
            Group("Wygląd (Material Design 3)") {
                Choice(
                    "Motyw aplikacji",
                    theme.toString(),
                    listOf("0" to "Zgodnie z systemem", "1" to "Jasny", "2" to "Ciemny"),
                ) {
                    theme = it.toInt(); s.theme = theme; onTheme(theme)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Toggle(
                        "Dynamiczne kolory (Material You)",
                        "Dopasuj kolory aplikacji do tapety systemu Android 12+.",
                        dynamicCol,
                    ) {
                        dynamicCol = it; s.dynamicColors = it; onDynamicColors(it)
                    }
                }
                Toggle(
                    "Pokaż filtry kategorii",
                    "Przyciski filtrowania (Głosowe, Notatki, Obrazy) nad listą notatek.",
                    filters,
                ) { filters = it; s.showFilters = it }
            }

            // ---------------- Skróty przechwytywania ----------------
            Group("Skróty nagrywania i przechwytywania") {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = cs.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Usługa skrótów klawiszy", color = cs.onSurface, style = MaterialTheme.typography.titleSmall)
                            Text(
                                if (serviceOn) "Włączona"
                                else "Wymagana dla przycisku głośności, pływającego przycisku i zrzutu ekranu",
                                color = cs.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Pill(
                            if (serviceOn) "Zarządzaj" else "Włącz",
                            {
                                if (serviceOn) open(ctx, Intent(SysSettings.ACTION_ACCESSIBILITY_SETTINGS)) else disclose = true
                            },
                            filled = !serviceOn,
                        )
                    }
                }
                if (!serviceOn && Build.VERSION.SDK_INT >= 33) {
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = cs.tertiaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(Modifier.padding(14.dp)) {
                            Text(
                                "Widzisz komunikat „Ustawienie ograniczone”?",
                                color = cs.onTertiaryContainer,
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                RESTRICTED_STEPS,
                                color = cs.onTertiaryContainer,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                            Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Pill("Informacje o aplikacji", {
                                    open(ctx, Intent(SysSettings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + ctx.packageName)))
                                })
                                Pill("Ułatwienia dostępu", { open(ctx, Intent(SysSettings.ACTION_ACCESSIBILITY_SETTINGS)) }, filled = false)
                            }
                        }
                    }
                }
                if (disclose) {
                    A11yDisclosureDialog(
                        onAccept = { disclose = false; open(ctx, Intent(SysSettings.ACTION_ACCESSIBILITY_SETTINGS)) },
                        onDismiss = { disclose = false },
                    )
                }
                Spacer(Modifier.height(8.dp))
                Toggle(
                    "Skrót przycisku ściszania",
                    "Naciśnij dwukrotnie przycisk ściszania lub przytrzymaj go.",
                    volume,
                ) { volume = it; s.volumeShortcut = it }
                if (volume) {
                    Choice(
                        "Dwukrotne naciśnięcie",
                        dbl,
                        listOf("screenshot" to "Zrób zrzut ekranu", "open" to "Otwórz menu przechwytywania"),
                    ) { dbl = it; s.doublePressAction = it }
                    Choice(
                        "Przytrzymanie",
                        hold,
                        listOf("voice" to "Rozpocznij nagrywanie głosu", "none" to "Brak (zwykłe ściszanie)"),
                    ) { hold = it; s.holdAction = it }
                }
                Toggle(
                    "Pływający przycisk na ekranie",
                    "Dotknij, aby otworzyć menu, przytrzymaj dla zrzutu ekranu, przeciągnij, aby przesunąć.",
                    floating,
                ) { floating = it; s.floatingButton = it }
                Toggle(
                    "Skrót w powiadomieniu",
                    "Ciche powiadomienie z przyciskami Ekran, Głos i Notatka.",
                    notif,
                ) {
                    notif = it; s.notificationShortcut = it
                    if (it) Notifications.showShortcut(ctx) else Notifications.hideShortcut(ctx)
                }
                Spacer(Modifier.height(4.dp))
                ActionRow("Kafelek Szybkich ustawień", "Dodaj kafelek „Nowa notatka” do panelu szybkich ustawień.", "Dodaj") { requestTile(ctx) }
                ActionRow("Skrót na ekranie głównym", "Przypnij ikonę szybkiego zapisu na pulpicie.", "Przypnij") { pinShortcut(ctx) }
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = cs.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Przycisk zasilania / Asystent", color = cs.onSurface, style = MaterialTheme.typography.titleSmall)
                            Text(
                                if (assistantOn) "Włączony. Przytrzymaj przycisk zasilania, aby nagrać lub zapisać."
                                else "Ustaw jako domyślnego asystenta cyfrowego telefonu.",
                                color = cs.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Pill(if (assistantOn) "Zarządzaj" else "Skonfiguruj", { openAssistantSettings(ctx) }, filled = !assistantOn)
                    }
                }
                Choice(
                    "Akcja asystenta",
                    assist,
                    listOf(
                        "menu" to "Menu szybkiego zapisu",
                        "screenshot" to "Zrzut ekranu",
                        "voice" to "Nagrywanie głosu",
                        "note" to "Nowa notatka tekstowa",
                    ),
                ) { assist = it; s.assistAction = it }
                Toggle("Wibracje dotykowe", "Delikatne potwierdzenie dotknięcia przycisków i skrótów.", haptics) { haptics = it; s.haptics = it }
            }

            // ---------------- Zdjęcia i linki ----------------
            Group("Zdjęcia i linki") {
                var mediaLoc by remember(tick) {
                    mutableStateOf(
                        Build.VERSION.SDK_INT < 29 ||
                            ctx.checkSelfPermission(android.Manifest.permission.ACCESS_MEDIA_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED
                    )
                }
                val ask = androidx.activity.compose.rememberLauncherForActivityResult(
                    androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
                ) { mediaLoc = it }
                ActionRow(
                    "Lokalizacja zdjęć (EXIF)",
                    if (mediaLoc) "Włączona — zachowuje współrzędne GPS udostępnianych zdjęć."
                    else "Zachowuj miejsce wykonania zdjęcia (wymaga zgody systemowej).",
                    if (mediaLoc) "Zarządzaj" else "Zezwól",
                ) {
                    if (mediaLoc) open(ctx, Intent(SysSettings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + ctx.packageName)))
                    else ask.launch(android.Manifest.permission.ACCESS_MEDIA_LOCATION)
                }
                Toggle(
                    "Pobieraj podglądy udostępnianych linków",
                    "Odczytuje wyłącznie publiczne metadane strony. Prywatne treści są pomijane.",
                    linkPreviews,
                ) { linkPreviews = it; s.linkPreviews = if (it) "on" else "off" }
            }

            // ---------------- Zadania i przypomnienia ----------------
            Group("Zadania i przypomnienia") {
                Toggle("Powiadomienia o terminach", "Przypominaj o zaplanowanych zadaniach i wydarzeniach.", reminders) {
                    reminders = it; s.reminders = it
                    if (it && Build.VERSION.SDK_INT >= 31) {
                        val am = ctx.getSystemService(android.app.AlarmManager::class.java)
                        if (!am.canScheduleExactAlarms()) {
                            open(ctx, Intent(SysSettings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + ctx.packageName)))
                        }
                    }
                    Reminders.rescheduleAll(ctx)
                }
                if (reminders) {
                    Choice(
                        "Czas przypomnienia",
                        lead.toString(),
                        listOf(
                            "0" to "Dokładnie o wyznaczonej porze",
                            "5" to "5 minut wcześniej",
                            "10" to "10 minut wcześniej",
                            "30" to "30 minut wcześniej",
                            "60" to "1 godzinę wcześniej",
                        ),
                    ) {
                        lead = it.toInt(); s.reminderLeadMinutes = lead; Reminders.rescheduleAll(ctx)
                    }
                }
            }

            // ---------------- Pamięć ----------------
            Group("Pamięć i dane") {
                Text("Wszystkie nagrania i notatki są przechowywane lokalnie w pamięci prywatnej telefonu.", color = cs.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(8.dp))
                ActionRow("Kosz", "Usunięte notatki czekają tu przez 30 dni przed trwałym skasowaniem.", "Otwórz") { nav.push(Screen.Trash) }
            }

            // ---------------- O aplikacji ----------------
            Group("O aplikacji") {
                Text("Open Essential PL " + versionName(ctx), color = cs.onSurface, style = MaterialTheme.typography.titleSmall)
                Text("Niezależna aplikacja open-source działająca lokalnie w stylu Material Design 3.", color = cs.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.height(40.dp))
        }
    }
}

private const val RESTRICTED_STEPS = """Android blokuje ułatwienia dostępu dla aplikacji zainstalowanych z pliku APK, dopóki ręcznie na to nie zezwolisz:
1. Wejdź w Ułatwienia dostępu, spróbuj włączyć „Skróty przycisków Open Essential” i zamknij komunikat blokady.
2. Dotknij „Informacje o aplikacji”, otwórz menu ⋮ w prawym górnym rogu, wybierz „Zezwól na ustawienia ograniczone” i potwierdź kodem PIN lub odciskiem palca.
3. Wróć do Ułatwień dostępu i włącz „Skróty przycisków Open Essential”."""

@Composable
private fun Group(title: String, content: @Composable ColumnScope.() -> Unit) {
    val cs = MaterialTheme.colorScheme
    Spacer(Modifier.height(18.dp))
    SectionLabel(title, Modifier.padding(start = 6.dp, bottom = 8.dp))
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = LocalTones.current.card,
        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.45f)),
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), content = content)
    }
}

@Composable
private fun Toggle(title: String, sub: String?, value: Boolean, onChange: (Boolean) -> Unit) {
    val cs = MaterialTheme.colorScheme
    val ctx = LocalContext.current
    val change: (Boolean) -> Unit = { Haptics.tap(ctx); onChange(it) }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { change(!value) }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = cs.onSurface, style = MaterialTheme.typography.bodyLarge)
            sub?.let { Text(it, color = cs.onSurfaceVariant, style = MaterialTheme.typography.bodySmall) }
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = value, onCheckedChange = change)
    }
}

@Composable
private fun Choice(title: String, value: String, options: List<Pair<String, String>>, onPick: (String) -> Unit) {
    val cs = MaterialTheme.colorScheme
    var open by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable { open = true }
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, color = cs.onSurface, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Text(
                options.firstOrNull { it.first == value }?.second ?: value,
                color = cs.primary,
                style = MaterialTheme.typography.labelLarge,
            )
        }
        DropdownMenu(open, { open = false }) {
            options.forEach { (k, label) ->
                DropdownMenuItem(
                    text = {
                        Text(
                            label,
                            fontWeight = if (k == value) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (k == value) cs.primary else cs.onSurface,
                        )
                    },
                    onClick = { open = false; if (k != value) onPick(k) },
                )
            }
        }
    }
}

@Composable
private fun ActionRow(title: String, sub: String, button: String, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = cs.onSurface, style = MaterialTheme.typography.bodyLarge)
            Text(sub, color = cs.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.width(10.dp))
        Pill(button, onClick, filled = false)
    }
}

private fun open(ctx: Context, i: Intent) {
    try {
        ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: Exception) {
        Toast.makeText(ctx, "To ustawienie nie jest dostępne w tym telefonie.", Toast.LENGTH_SHORT).show()
    }
}

fun keyServiceEnabled(ctx: Context): Boolean {
    if (KeyService.instance != null) return true
    val enabled = SysSettings.Secure.getString(ctx.contentResolver, SysSettings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
    val me = ComponentName(ctx, KeyService::class.java).flattenToString()
    return enabled.split(':').any { it.equals(me, ignoreCase = true) }
}

private fun isDefaultAssistant(ctx: Context): Boolean {
    val v = SysSettings.Secure.getString(ctx.contentResolver, "voice_interaction_service") ?: return false
    return v.startsWith(ctx.packageName + "/")
}

private fun openAssistantSettings(ctx: Context) {
    val tries = listOf(
        Intent(SysSettings.ACTION_VOICE_INPUT_SETTINGS),
        Intent(SysSettings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS),
        Intent(SysSettings.ACTION_SETTINGS),
    )
    for (i in tries) {
        try { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return } catch (_: Exception) {}
    }
}

private fun requestTile(ctx: Context) {
    if (Build.VERSION.SDK_INT >= 33) {
        val sbm = ctx.getSystemService(StatusBarManager::class.java)
        sbm.requestAddTileService(
            ComponentName(ctx, CaptureTile::class.java),
            ctx.getString(R.string.tile_label),
            AndroidIcon.createWithResource(ctx, R.drawable.ic_tile),
            ctx.mainExecutor,
        ) { code ->
            val msg = when (code) {
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED -> "Dodano kafelek do Szybkich ustawień."
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> "Kafelek znajduje się już w Szybkich ustawieniach."
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_NOT_ADDED -> "Nie dodano kafelka."
                else -> "Otwórz Szybkie ustawienia, dotknij ikony edycji (ołówek) i przeciągnij kafelek „Nowa notatka”."
            }
            Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
        }
    } else {
        Toast.makeText(ctx, "Otwórz Szybkie ustawienia, dotknij ikony edycji (ołówek) i przeciągnij kafelek „Nowa notatka”.", Toast.LENGTH_LONG).show()
    }
}

private fun pinShortcut(ctx: Context) {
    val sm = ctx.getSystemService(ShortcutManager::class.java)
    if (sm == null || !sm.isRequestPinShortcutSupported) {
        Toast.makeText(ctx, "Twój ekran główny nie obsługuje przypinania skrótów. Przytrzymaj ikonę aplikacji na pulpicie.", Toast.LENGTH_LONG).show()
        return
    }
    val intent = Intent(CaptureActivity.ACTION).setClass(ctx, CaptureActivity::class.java).putExtra("mode", "menu")
    val info = ShortcutInfo.Builder(ctx, "pin_capture")
        .setShortLabel("Nowa notatka")
        .setLongLabel("Zapisz w Open Essential")
        .setIcon(AndroidIcon.createWithResource(ctx, R.mipmap.ic_launcher))
        .setIntent(intent)
        .build()
    sm.requestPinShortcut(info, null)
}

private fun versionName(ctx: Context): String = try {
    ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: ""
} catch (_: Exception) { "" }
