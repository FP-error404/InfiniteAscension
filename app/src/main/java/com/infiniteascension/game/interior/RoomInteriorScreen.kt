package com.infiniteascension.game.interior

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.infiniteascension.core.domain.base.Room
import com.infiniteascension.core.domain.base.RoomType
import com.infiniteascension.core.domain.hero.Hero
import com.infiniteascension.game.ui.Accent
import com.infiniteascension.game.ui.HeroDetail
import com.infiniteascension.game.ui.HudButton
import com.infiniteascension.game.ui.Muted
import com.infiniteascension.game.ui.Panel
import com.infiniteascension.game.ui.PanelRaised
import com.infiniteascension.game.ui.PrimaryText
import com.infiniteascension.game.world.WorldAssets
import java.util.Locale

private val PANEL_WIDTH = 196.dp

/**
 * The inside of one building: pixel-art room on the whole screen, a Back button, and a
 * side panel with what the room really knows. Rooms whose systems do not exist yet say so
 * and offer no controls.
 *
 * [heroes] is null while loading. [detail] is the Hero currently selected for details.
 */
@Composable
fun RoomInteriorScreen(
    assets: WorldAssets,
    type: RoomType,
    room: Room?,
    heroes: List<Hero>?,
    detail: Hero?,
    summonTickets: Long,
    onSelectHero: (String) -> Unit,
    onBack: () -> Unit
) {
    var detailId by rememberSaveable(type) { mutableStateOf<String?>(null) }
    val openHero: (String) -> Unit = {
        detailId = it
        onSelectHero(it)
    }
    val actors = remember(assets, type, heroes) {
        placeInside(type, heroes.orEmpty(), assets.manifest.interiors.getValue(type))
    }

    BackHandler {
        if (detailId != null) detailId = null else onBack()
    }

    Box(Modifier.fillMaxSize()) {
        AndroidView(
            factory = { context -> RoomInteriorView(context, assets) },
            update = { view ->
                view.onHeroTapped = openHero
                view.show(type, actors)
            },
            modifier = Modifier.fillMaxSize()
        )
        Box(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.displayCutout)
                .padding(4.dp)
        ) {
            TitleBar(type, room, onBack, Modifier.align(Alignment.TopStart))
            Surface(
                modifier = Modifier.align(Alignment.CenterEnd).width(PANEL_WIDTH).fillMaxHeight(),
                color = Panel.copy(alpha = 0.92f),
                shape = RoundedCornerShape(10.dp)
            ) {
                // A fresh scroll position for the list and for each detail page.
                key(type, detailId) {
                    Column(
                        Modifier.verticalScroll(rememberScrollState()).padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val wanted = detailId
                        if (wanted != null) {
                            HudButton("BACK TO LIST", false, Modifier) { detailId = null }
                            if (detail?.id?.value == wanted) HeroDetail(detail)
                            else Text("Loading hero…", color = Muted, fontSize = 10.sp)
                        } else {
                            RoomPanel(type, heroes, summonTickets, openHero)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TitleBar(type: RoomType, room: Room?, onBack: () -> Unit, modifier: Modifier) {
    Surface(modifier = modifier, color = Panel.copy(alpha = 0.92f), shape = RoundedCornerShape(8.dp)) {
        Row(
            modifier = Modifier.padding(4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                modifier = Modifier.size(width = 64.dp, height = 40.dp).clickable(onClick = onBack),
                color = PanelRaised,
                shape = RoundedCornerShape(7.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("BACK", color = Accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
            Column(Modifier.padding(end = 8.dp)) {
                Text(type.name, color = PrimaryText, fontSize = 13.sp, fontWeight = FontWeight.Black)
                Text(
                    if (room == null) "Loading room…"
                    else "LEVEL %02d  ·  %s".format(Locale.US, room.level, room.status.name),
                    color = Accent,
                    fontSize = 8.sp
                )
                if (room != null && room.capacity > 0) {
                    Text("CAPACITY ${room.capacity}", color = Muted, fontSize = 8.sp)
                }
            }
        }
    }
}

@Composable
private fun RoomPanel(
    type: RoomType,
    heroes: List<Hero>?,
    summonTickets: Long,
    onSelectHero: (String) -> Unit
) {
    when (type) {
        RoomType.LOBBY -> HeroList("HERO ROSTER", type, heroes, "No heroes in your roster yet.", onSelectHero)
        RoomType.TRAINING -> HeroList("NOW TRAINING", type, heroes, "No hero is training.", onSelectHero)
        RoomType.RECREATION -> HeroList("NOW RESTING", type, heroes, "No hero is resting.", onSelectHero)
        RoomType.SYNTHESIS -> {
            Heading("SYNTHESIS TABLE")
            Note("Synthesis is not available yet.")
        }
        RoomType.BLACKSMITH -> {
            Heading("EQUIPMENT")
            repeat(4) { EmptySlot() }
            Note("Forging and equipment are not available yet.")
        }
        RoomType.SUMMONING -> {
            Heading("SUMMONING CIRCLE")
            Note("Summoning is not open yet.")
            Text("SUMMON TICKETS: $summonTickets", color = Color(0xFF85D7C1), fontSize = 11.sp)
        }
    }
}

@Composable
private fun HeroList(
    title: String,
    type: RoomType,
    heroes: List<Hero>?,
    emptyText: String,
    onSelectHero: (String) -> Unit
) {
    if (heroes == null) {
        Heading(title)
        Note("Loading heroes…")
        return
    }
    val listed = rosterFor(type, heroes)
    Heading("$title (${listed.size})")
    if (listed.isEmpty()) Note(emptyText)
    listed.forEach { hero ->
        Surface(
            modifier = Modifier.fillMaxWidth().clickable { onSelectHero(hero.id.value) },
            color = PanelRaised,
            shape = RoundedCornerShape(7.dp)
        ) {
            Column(Modifier.padding(8.dp)) {
                Text(
                    "${hero.identity.name}  ·  Lv ${hero.progression.level}",
                    color = PrimaryText, fontSize = 11.sp, fontWeight = FontWeight.Bold
                )
                Text("${hero.identity.rarity} ${hero.identity.classType}", color = Accent, fontSize = 9.sp)
                Text("${hero.lifeState} · ${hero.activityState}", color = Muted, fontSize = 9.sp)
                Text(
                    "HP ${hero.condition.currentHp}/${hero.condition.maxHp} · " +
                        "Fatigue ${hero.condition.fatigue}",
                    color = Muted, fontSize = 9.sp
                )
            }
        }
    }
}

@Composable
private fun Heading(text: String) {
    Text(text, color = PrimaryText, fontSize = 11.sp, fontWeight = FontWeight.Black)
}

@Composable
private fun Note(text: String) {
    Text(text, color = Muted, fontSize = 10.sp)
}

/** A placeholder for future equipment. Deliberately not clickable. */
@Composable
private fun EmptySlot() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = Color(0xFF151622),
        shape = RoundedCornerShape(7.dp)
    ) {
        Text("EMPTY SLOT", Modifier.padding(10.dp), color = Muted, fontSize = 9.sp)
    }
}
