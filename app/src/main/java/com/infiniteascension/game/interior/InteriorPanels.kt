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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.infiniteascension.core.domain.base.Room
import com.infiniteascension.core.domain.base.RoomType
import com.infiniteascension.core.domain.hero.Hero
import com.infiniteascension.core.domain.resource.ResourceType
import com.infiniteascension.core.domain.resource.ResourceWallet
import com.infiniteascension.core.domain.hero.HeroActivityState
import com.infiniteascension.core.domain.hero.HeroLifeState
import com.infiniteascension.core.domain.training.TrainingProgram
import com.infiniteascension.core.domain.training.trainingBlock
import com.infiniteascension.core.domain.training.trainingExperience
import com.infiniteascension.core.domain.training.trainingFatigue
import com.infiniteascension.game.ui.Accent
import com.infiniteascension.game.ui.Gold
import com.infiniteascension.game.ui.Health
import com.infiniteascension.game.ui.HeroActions
import com.infiniteascension.game.ui.HeroGear
import com.infiniteascension.game.ui.Muted
import com.infiniteascension.game.ui.Panel
import com.infiniteascension.game.ui.PanelRaised
import com.infiniteascension.game.ui.PrimaryText
import com.infiniteascension.game.ui.StatBar
import com.infiniteascension.game.ui.blockText
import com.infiniteascension.game.ui.countdownClock
import com.infiniteascension.game.ui.locationLabel
import com.infiniteascension.game.ui.secondsLeft
import java.util.Locale

/** What one object really knows. Systems that do not exist yet offer no controls. */
@Composable
internal fun InteractionPanel(
    kind: HotspotKind,
    room: Room?,
    heroes: List<Hero>?,
    wallet: ResourceWallet,
    gear: HeroGear,
    actions: HeroActions,
    modifier: Modifier,
    onSelectHero: (String) -> Unit,
    onClose: () -> Unit
) {
    SidePanel(kind.title, kind.name, modifier, onClose) {
        when (kind) {
            // The desk opens the mission screens instead of a panel.
            HotspotKind.RECEPTION -> FacilityFacts(room)
            HotspotKind.ROSTER_BOARD -> HeroList(heroes, "No heroes in your roster yet.", onSelectHero)
            HotspotKind.TRAINING_DUMMY -> {
                FacilityFacts(room)
                TrainingList(heroes, gear, actions)
            }
            HotspotKind.TRAINING_AREA -> HeroList(
                heroes?.let { heroesInside(RoomType.TRAINING, it) }, "No hero is here.", onSelectHero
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
                if (gear.inventory.isEmpty()) Note("You own no equipment yet.")
                gear.inventory.forEach { item ->
                    val wearer = heroes?.firstOrNull { it.id == item.equippedBy }?.identity?.name
                    Fact(item.template.name, wearer ?: "in storage")
                }
                Note("Equipment is changed from the Hero roster. Forging is not available yet.")
            }
            HotspotKind.RESTING_AREA -> HeroList(
                heroes?.let { heroesInside(RoomType.RECREATION, it) }, "No hero is here.", onSelectHero
            )
            HotspotKind.LOUNGE -> {
                FacilityFacts(room)
                Fact(
                    "Heroes here",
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
                Text("Location: ${locationLabel(hero.location)}", color = Muted, fontSize = 10.sp)
                Text(
                    "HP ${hero.condition.currentHp}/${hero.condition.maxHp}, fatigue ${hero.condition.fatigue}",
                    color = Muted, fontSize = 10.sp
                )
            }
        }
    }
}

/** Starts and stops training. The rules are checked again by the use case when tapped. */
@Composable
private fun TrainingList(heroes: List<Hero>?, gear: HeroGear, actions: HeroActions) {
    val now = countdownClock(gear.training.isNotEmpty())
    if (heroes == null) {
        Note("Loading heroes…")
        return
    }
    gear.trainingNotice?.let { Text(it, color = Health, fontSize = 11.sp) }
    val living = heroes.filter { it.lifeState != HeroLifeState.DEAD }
    if (living.isEmpty()) Note("No hero can train.")
    living.forEach { hero ->
        Surface(Modifier.fillMaxWidth(), color = PanelRaised, shape = RoundedCornerShape(7.dp)) {
            Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "${hero.identity.name}, Lv ${hero.progression.level}",
                    color = PrimaryText, fontSize = 12.sp, fontWeight = FontWeight.Bold
                )
                Text(
                    "Fatigue ${hero.condition.fatigue}  Stress ${hero.condition.stress}",
                    color = Muted, fontSize = 10.sp
                )
                val session = gear.training[hero.id]
                if (session != null && hero.activityState == HeroActivityState.TRAINING) {
                    Text(
                        "${session.program.title}: ${secondsLeft(session.endsAtEpochMs, now)} s left",
                        color = Gold, fontSize = 11.sp
                    )
                    StatBar(session.progress(now), Gold, Modifier.fillMaxWidth())
                    GameButton("STOP (no EXP)", Modifier.fillMaxWidth()) { actions.stopTraining(hero.id.value) }
                } else {
                    val blocks = TrainingProgram.entries.associateWith { hero.trainingBlock(it) }
                    TrainingProgram.entries.filter { blocks[it] == null }.forEach { program ->
                        val traits = hero.identity.personalityTraits
                        val experience = trainingExperience(program, traits, hero.condition.stress)
                        GameButton(
                            "${program.title.uppercase(Locale.US)}, ${program.durationMs / 60_000L} MIN\n" +
                                "+$experience EXP, +${trainingFatigue(program, traits)} FATIGUE",
                            Modifier.fillMaxWidth()
                        ) { actions.startTraining(hero.id.value, program) }
                    }
                    blocks.values.filterNotNull().distinct().forEach { Note(blockText(it)) }
                }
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
