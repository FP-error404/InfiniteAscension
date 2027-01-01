package com.infiniteascension.game.expedition

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.infiniteascension.core.domain.dungeon.FloorCatalog
import com.infiniteascension.core.domain.dungeon.FloorDefinition
import com.infiniteascension.core.domain.dungeon.MissionStatus
import com.infiniteascension.core.domain.dungeon.Reward
import com.infiniteascension.core.domain.dungeon.missionStatus
import com.infiniteascension.core.domain.equipment.EquipmentCatalog
import com.infiniteascension.core.domain.expedition.Expedition
import com.infiniteascension.core.domain.expedition.ExpeditionStatus
import com.infiniteascension.core.domain.hero.Hero
import com.infiniteascension.core.domain.progression.FacilityUnlocks
import com.infiniteascension.core.domain.progression.UnlockRequirement
import com.infiniteascension.game.interior.GameButton
import com.infiniteascension.game.ui.Accent
import com.infiniteascension.game.ui.Chip
import com.infiniteascension.game.ui.GameCard
import com.infiniteascension.game.ui.GameScreen
import com.infiniteascension.game.ui.Gold
import com.infiniteascension.game.ui.Good
import com.infiniteascension.game.ui.Health
import com.infiniteascension.game.ui.MissionArt
import com.infiniteascension.game.ui.Muted
import com.infiniteascension.game.ui.Panel
import com.infiniteascension.game.ui.PanelRaised
import com.infiniteascension.game.ui.PrimaryText
import com.infiniteascension.game.ui.StatLine
import com.infiniteascension.game.ui.summarize
import com.infiniteascension.game.world.WorldAssets

private val MissionStatus.label get() = name.lowercase().replaceFirstChar { it.uppercase() }

@Composable
private fun MissionChip(status: MissionStatus) {
    Chip(
        status.label,
        when (status) {
            MissionStatus.LOCKED -> Health
            MissionStatus.AVAILABLE -> Gold
            MissionStatus.CLEARED -> Good
        }
    )
}

/** Only floors that can really be played are listed. */
@Composable
internal fun MissionSelectScreen(
    assets: WorldAssets,
    clearedFloors: Set<Int>,
    heroes: List<Hero>?,
    run: Expedition?,
    message: String?,
    onChoose: (String) -> Unit,
    onResume: () -> Unit,
    onBack: () -> Unit
) {
    var selectedId by rememberSaveable { mutableStateOf(FloorCatalog.all.first().id.value) }
    val selected = FloorCatalog.all.firstOrNull { it.id.value == selectedId } ?: FloorCatalog.all.first()
    val running = run?.status == ExpeditionStatus.IN_PROGRESS
    val summary = heroes?.let(::summarize)

    GameScreen(
        "RECEPTION DESK  ·  MISSIONS", onBack,
        trailing = {
            Text(
                "Heroes ready ${summary?.available ?: "…"} / ${summary?.living ?: "…"}",
                color = Accent, fontSize = 11.sp
            )
        }
    ) {
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(
                Modifier.weight(0.9f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (running) {
                    GameCard(Modifier.fillMaxWidth(), color = PanelRaised) {
                        Text("An expedition is under way.", color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        GameButton("RESUME EXPEDITION", Modifier.fillMaxWidth(), onClick = onResume)
                    }
                }
                FloorCatalog.all.forEach { floor ->
                    val status = missionStatus(floor, clearedFloors)
                    GameCard(
                        Modifier.fillMaxWidth().clickable { selectedId = floor.id.value },
                        color = if (floor == selected) PanelRaised else Panel
                    ) {
                        MissionArt(assets, "floor01", Modifier.fillMaxWidth())
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("FLOOR %02d".format(floor.number), color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Black)
                            MissionChip(status)
                        }
                        Text(floor.name, color = PrimaryText, fontSize = 14.sp, fontWeight = FontWeight.Black)
                        Text(
                            "${floor.difficulty}  ·  Recommended level ${floor.recommendedLevel}",
                            color = Muted, fontSize = 10.sp
                        )
                    }
                }
            }
            Column(
                Modifier.weight(1.1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val status = missionStatus(selected, clearedFloors)
                // The action comes first so that it is reachable without scrolling.
                GameButton(
                    if (status == MissionStatus.LOCKED) "LOCKED" else "START EXPEDITION",
                    Modifier.fillMaxWidth(),
                    enabled = status != MissionStatus.LOCKED && !running
                ) { onChoose(selected.id.value) }
                if (message != null) Text(message, color = Health, fontSize = 11.sp)
                Text(selected.summary, color = Muted, fontSize = 11.sp)
                EnemyCard(assets, selected)
                RewardCard(assets, selected, status == MissionStatus.CLEARED)
            }
        }
    }
}

@Composable
internal fun EnemyCard(assets: WorldAssets, floor: FloorDefinition) {
    val enemy = floor.enemy
    GameCard(Modifier.fillMaxWidth()) {
        Text("MONSTER", color = Accent, fontSize = 10.sp, fontWeight = FontWeight.Black)
        Text(enemy.name, color = PrimaryText, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatLine(assets, "hp", "HP", "${enemy.maxHp}")
            StatLine(assets, "attack", "ATK", "${enemy.stats.attack}")
            StatLine(assets, "defense", "DEF", "${enemy.stats.defense}")
            StatLine(assets, "speed", "SPD", "${enemy.stats.speed}")
        }
        Text(floor.enemyDescription, color = Muted, fontSize = 10.sp)
    }
}

@Composable
private fun RewardCard(assets: WorldAssets, floor: FloorDefinition, cleared: Boolean) {
    GameCard(Modifier.fillMaxWidth()) {
        Text("REWARDS", color = Accent, fontSize = 10.sp, fontWeight = FontWeight.Black)
        val reward = if (cleared) floor.repeatReward else floor.firstClearReward
        Text(if (cleared) "Repeat clear" else "First clear", color = Muted, fontSize = 10.sp)
        RewardLine(assets, reward)
        val drop = floor.repeatDrop?.let(EquipmentCatalog::find)
        if (cleared && drop != null) {
            Text("${floor.repeatDropPercent}% chance: ${drop.name}, if not yet owned", color = Muted, fontSize = 10.sp)
        }
        if (!cleared) {
            FacilityUnlocks.rules
                .filterValues { it == UnlockRequirement.ClearFloor(floor.number) }
                .keys.forEach {
                    Text("Opens the ${FacilityUnlocks.title(it)}", color = Good, fontSize = 10.sp)
                }
        }
    }
}

@Composable
private fun RewardLine(assets: WorldAssets, reward: Reward) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        StatLine(assets, "exp", "EXP", "${reward.experience}")
        StatLine(assets, "gold", "Gold", "${reward.gold}")
        StatLine(assets, "material", "Material", "${reward.material}")
    }
    reward.equipment.mapNotNull(EquipmentCatalog::find).forEach {
        StatLine(assets, "blade", "Equipment", it.name)
    }
}
