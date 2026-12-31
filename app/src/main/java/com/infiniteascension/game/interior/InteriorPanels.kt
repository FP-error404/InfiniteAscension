package com.infiniteascension.game.interior

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.infiniteascension.core.domain.base.Room
import com.infiniteascension.core.domain.base.RoomType
import com.infiniteascension.core.domain.hero.Hero
import com.infiniteascension.core.domain.resource.ResourceType
import com.infiniteascension.core.domain.resource.ResourceWallet
import com.infiniteascension.game.ui.Accent
import com.infiniteascension.game.ui.HeroDetail
import com.infiniteascension.game.ui.Muted
import com.infiniteascension.game.ui.Panel
import com.infiniteascension.game.ui.PanelRaised
import com.infiniteascension.game.ui.PrimaryText
import com.infiniteascension.game.ui.summarize
import java.util.Locale

/** The whole roster, in every room. */
@Composable
internal fun RosterPanel(
    heroes: List<Hero>?,
    modifier: Modifier,
    onSelectHero: (String) -> Unit,
    onClose: () -> Unit
) {
    SidePanel("Hero roster", "roster", modifier, onClose) {
        HeroList(heroes, "No heroes in your roster yet.", onSelectHero)
    }
}

@Composable
internal fun HeroPanel(
    heroId: String,
    detail: Hero?,
    modifier: Modifier,
    onBack: () -> Unit,
    onClose: () -> Unit
) {
    SidePanel("Hero detail", heroId, modifier, onClose) {
        GameButton("BACK", Modifier, onClick = onBack)
        // The selection arrives from the database a moment after the tap.
        if (detail?.id?.value == heroId) HeroDetail(detail) else Note("Loading hero…")
    }
}

/** What one object really knows. Systems that do not exist yet offer no controls. */
@Composable
internal fun InteractionPanel(
    kind: HotspotKind,
    room: Room?,
    heroes: List<Hero>?,
    wallet: ResourceWallet,
    modifier: Modifier,
    onSelectHero: (String) -> Unit,
    onClose: () -> Unit
) {
    SidePanel(kind.title, kind.name, modifier, onClose) {
        when (kind) {
            HotspotKind.RECEPTION -> {
                FacilityFacts(room)
                val summary = heroes?.let(::summarize)
                Fact("Heroes in roster", summary?.total?.toString() ?: "…")
                Fact("Living", summary?.living?.toString() ?: "…")
                Fact("Available", summary?.available?.toString() ?: "…")
            }
            HotspotKind.ROSTER_BOARD -> HeroList(heroes, "No heroes in your roster yet.", onSelectHero)
            HotspotKind.TRAINING_DUMMY -> {
                FacilityFacts(room)
                Note("Practice dummies. Training sessions have no rules yet, so none can be started.")
            }
            HotspotKind.TRAINING_AREA -> HeroList(
                heroes?.let { heroesInside(RoomType.TRAINING, it) }, "No hero is training.", onSelectHero
            )
            HotspotKind.SYNTHESIS_ALTAR -> {
                FacilityFacts(room)
                Note("Synthesis is not available yet.")
            }
            HotspotKind.MATERIAL_TABLE -> {
                Fact("Material", wallet.balanceOf(ResourceType.MATERIAL).toString())
                Fact("Essence", wallet.balanceOf(ResourceType.ESSENCE).toString())
            }
            HotspotKind.FORGE -> {
                FacilityFacts(room)
                Note("Forging is not available yet.")
            }
            HotspotKind.EQUIPMENT_WORKBENCH -> {
                repeat(4) { EmptySlot() }
                Note("The game has no equipment yet, so there is nothing to equip.")
            }
            HotspotKind.RESTING_AREA -> HeroList(
                heroes?.let { heroesInside(RoomType.RECREATION, it) }, "No hero is resting.", onSelectHero
            )
            HotspotKind.LOUNGE -> {
                FacilityFacts(room)
                Fact(
                    "Heroes resting",
                    heroes?.let { heroesInside(RoomType.RECREATION, it).size.toString() } ?: "…"
                )
            }
            HotspotKind.SUMMONING_CIRCLE -> {
                FacilityFacts(room)
                Fact("Summon tickets", wallet.balanceOf(ResourceType.SUMMON_TICKET).toString())
            }
            HotspotKind.SUMMONING_ALTAR -> {
                Fact("Summon tickets", wallet.balanceOf(ResourceType.SUMMON_TICKET).toString())
                Note("Summoning is not open yet. No ticket is spent here.")
            }
        }
    }
}

@Composable
private fun SidePanel(
    title: String,
    scrollKey: String,
    modifier: Modifier,
    onClose: () -> Unit,
    content: @Composable () -> Unit
) {
    Surface(modifier = modifier, color = Panel.copy(alpha = 0.95f), shape = RoundedCornerShape(10.dp)) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title,
                    Modifier.weight(1f),
                    color = PrimaryText, fontSize = 13.sp, fontWeight = FontWeight.Black
                )
                GameButton("CLOSE", Modifier, onClick = onClose)
            }
            // A fresh scroll position for every page.
            key(scrollKey) {
                Column(
                    Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    content()
                }
            }
        }
    }
}

@Composable
private fun HeroList(heroes: List<Hero>?, emptyText: String, onSelectHero: (String) -> Unit) {
    if (heroes == null) {
        Note("Loading heroes…")
        return
    }
    if (heroes.isEmpty()) Note(emptyText)
    heroes.forEach { hero ->
        Surface(
            modifier = Modifier.fillMaxWidth().clickable { onSelectHero(hero.id.value) },
            color = PanelRaised,
            shape = RoundedCornerShape(7.dp)
        ) {
            Column(Modifier.padding(8.dp)) {
                Text(
                    "${hero.identity.name}, Lv ${hero.progression.level}",
                    color = PrimaryText, fontSize = 12.sp, fontWeight = FontWeight.Bold
                )
                Text("${hero.identity.rarity} ${hero.identity.classType}", color = Accent, fontSize = 10.sp)
                Text("${hero.lifeState}, ${hero.activityState}", color = Muted, fontSize = 10.sp)
                Text(
                    "HP ${hero.condition.currentHp}/${hero.condition.maxHp}, fatigue ${hero.condition.fatigue}",
                    color = Muted, fontSize = 10.sp
                )
            }
        }
    }
}

@Composable
private fun FacilityFacts(room: Room?) {
    if (room == null) {
        Note("Loading room…")
        return
    }
    Fact("Facility level", room.level.toString())
    Fact("Status", room.status.name.lowercase(Locale.US))
    if (room.capacity > 0) Fact("Capacity", room.capacity.toString())
}

@Composable
private fun Fact(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = Muted, fontSize = 11.sp)
        Text(value, color = PrimaryText, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun Note(text: String) {
    Text(text, color = Muted, fontSize = 11.sp)
}

/** A place for future equipment. Deliberately not clickable. */
@Composable
private fun EmptySlot() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = Color(0xFF151622),
        shape = RoundedCornerShape(7.dp)
    ) {
        Text("Empty slot", Modifier.padding(10.dp), color = Muted, fontSize = 10.sp)
    }
}
