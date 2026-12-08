package com.craft.capturespace.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.craft.capturespace.App
import com.craft.capturespace.R

/**
 * Profile pictures the person can pick in Settings (artwork supplied by the app's owner).
 * Only the id is saved, in the app's settings, so the choice survives restarts and updates.
 */
object Avatars {
    data class Avatar(val id: String, val res: Int, val description: String)

    val ALL = listOf(
        Avatar("cat", R.drawable.avatar_cat, "Pomarańczowy kot w słuchawkach"),
        Avatar("husky", R.drawable.avatar_husky, "Husky w czerwonym szaliku"),
        Avatar("panda", R.drawable.avatar_panda, "Panda w zielonej bluzie i czapce"),
        Avatar("fox", R.drawable.avatar_fox, "Lis w goglach"),
        Avatar("penguin", R.drawable.avatar_penguin, "Pingwin w żółtej czapce"),
    )

    /** The chosen id, shared by the bottom bar and Settings so a change shows at once. */
    val current = mutableStateOf(App.instance.settings.avatar)

    fun set(id: String) { App.instance.settings.avatar = id; current.value = id }

    fun find(id: String): Avatar? = ALL.firstOrNull { it.id == id }
}

/** Avatar circle in Material 3 style. */
@Composable
fun AvatarCircle(size: Dp, modifier: Modifier = Modifier) {
    val cs = androidx.compose.material3.MaterialTheme.colorScheme
    val a = Avatars.find(Avatars.current.value)
    Box(modifier.size(size).clip(CircleShape).background(cs.primaryContainer), contentAlignment = Alignment.Center) {
        if (a != null) {
            Image(painterResource(a.res), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            val fg = cs.onPrimaryContainer
            androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                val w = this.size.width
                drawCircle(fg.copy(alpha = 0.85f), radius = w * 0.17f, center = Offset(w / 2, w * 0.40f))
                drawCircle(fg.copy(alpha = 0.85f), radius = w * 0.34f, center = Offset(w / 2, w * 1.02f))
            }
        }
    }
}

/** Wybór awatara w Ustawieniach w stylu Material 3. */
@Composable
fun AvatarPicker() {
    val cs = androidx.compose.material3.MaterialTheme.colorScheme
    val chosen = Avatars.current.value
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        val ring = { on: Boolean -> if (on) Modifier.border(3.dp, cs.primary, CircleShape) else Modifier.border(1.dp, cs.outlineVariant, CircleShape) }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.size(56.dp).then(ring(chosen == "none")).padding(4.dp).clip(CircleShape).background(cs.surfaceContainerHigh)
                    .clickable(role = Role.RadioButton) { Avatars.set("none") }
                    .semantics { contentDescription = "Brak zdjęcia profilowego"; selected = chosen == "none" },
                contentAlignment = Alignment.Center
            ) { Text("Brak", color = cs.onSurfaceVariant, fontSize = 12.sp) }
        }
        Avatars.ALL.forEach { a ->
            Box(
                Modifier.size(56.dp).then(ring(chosen == a.id)).padding(4.dp).clip(CircleShape).background(Color.White)
                    .clickable(role = Role.RadioButton) { Avatars.set(a.id) }
                    .semantics { contentDescription = a.description; selected = chosen == a.id }
            ) {
                Image(painterResource(a.res), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            }
        }
    }
}
