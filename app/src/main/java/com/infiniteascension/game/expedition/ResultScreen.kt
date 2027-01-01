package com.infiniteascension.game.expedition

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.infiniteascension.core.domain.dungeon.FloorDefinition
import com.infiniteascension.core.domain.equipment.EquipmentCatalog
import com.infiniteascension.core.domain.expedition.Expedition
import com.infiniteascension.core.domain.expedition.ExpeditionStatus
import com.infiniteascension.core.domain.hero.ClassProfile
import com.infiniteascension.core.domain.hero.Hero
import com.infiniteascension.core.domain.hero.HeroLifeState
import com.infiniteascension.core.domain.hero.LevelCurve
import com.infiniteascension.core.domain.progression.FacilityUnlocks
import com.infiniteascension.game.interior.GameButton
import com.infiniteascension.game.ui.Accent
import com.infiniteascension.game.ui.Background
import com.infiniteascension.game.ui.GameCard
import com.infiniteascension.game.ui.Gold
import com.infiniteascension.game.ui.Good
import com.infiniteascension.game.ui.Health
import com.infiniteascension.game.ui.MissionArt
import com.infiniteascension.game.ui.Muted
import com.infiniteascension.game.ui.PixelIcon
import com.infiniteascension.game.ui.PrimaryText
import com.infiniteascension.game.ui.StatBar
import com.infiniteascension.game.ui.StatLine
import com.infiniteascension.game.ui.bonusText
import com.infiniteascension.game.ui.iconFor
import com.infiniteascension.core.common.EquipmentId
import com.infiniteascension.core.domain.equipment.OwnedEquipment
import com.infiniteascension.game.world.WorldAssets
import kotlinx.coroutines.delay

/**
 * What the expedition brought back, read from the stored record. The rewards were granted
 * when the fight ended; showing this screen again grants nothing.
 */
@Composable
internal fun ResultScreen(
    assets: WorldAssets,
    floor: FloorDefinition,
    run: Expedition,
    hero: Hero?,
    busy: Boolean,
    message: String?,
    onDone: () -> Unit
) {
    val won = run.status == ExpeditionStatus.VICTORY
    Surface(Modifier.fillMaxSize(), color = Background) {
        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.displayCutout)
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PixelIcon(assets, if (won) "victory" else "defeat", 44.dp)
                Column {
                    Text(
                        when (run.status) {
                            ExpeditionStatus.VICTORY -> "VICTORY"
                            ExpeditionStatus.RETREATED -> "RETREATED"
                            else -> "DEFEAT"
                        },
                        color = if (won) Gold else Health,
                        fontSize = 26.sp, fontWeight = FontWeight.Black, letterSpacing = 3.sp
                    )
                    Text("Floor %02d  ·  ${floor.name}".format(floor.number), color = Muted, fontSize = 11.sp)
                }
                GameButton("RETURN TO LOBBY", Modifier.width(170.dp), height = 52, enabled = !busy, onClick = onDone)
            }
            if (message != null) Text(message, color = Health, fontSize = 11.sp)
            if (won) {
                Rewards(assets, run, hero)
            } else {
                Setback(run, hero)
            }
        }
    }
}

@Composable
private fun Rewards(assets: WorldAssets, run: Expedition, hero: Hero?) {
    val rewards = run.rewards
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            GameCard(Modifier.fillMaxWidth()) {
                if (rewards.firstClear) {
                    Text("FIRST CLEAR", color = Good, fontSize = 11.sp, fontWeight = FontWeight.Black)
                }
                StatLine(assets, "exp", "EXP", "+${rewards.experience}")
                ExperienceBar(run)
                StatLine(assets, "gold", "Gold", "+${rewards.gold}")
                StatLine(assets, "material", "Material", "+${rewards.material}")
                rewards.equipment.mapNotNull(EquipmentCatalog::find).forEach { template ->
                    val item = OwnedEquipment(EquipmentId("item-${template.id}"), template)
                    StatLine(assets, iconFor(template.slot), template.name, bonusText(item))
                }
                if (rewards.equipment.isNotEmpty()) {
                    Text("Equip it from the Hero roster.", color = Muted, fontSize = 10.sp)
                }
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (rewards.levelAfter > rewards.levelBefore && hero != null) {
                LevelUp(assets, hero, rewards.levelBefore, rewards.levelAfter)
            }
            rewards.unlockedRooms.forEach { room ->
                GameCard(Modifier.fillMaxWidth()) {
                    Text(
                        "${FacilityUnlocks.title(room).uppercase()} UNLOCKED",
                        color = Gold, fontSize = 13.sp, fontWeight = FontWeight.Black
                    )
                    MissionArt(assets, "training_open", Modifier.width(180.dp))
                    Text("Enter it from the base.", color = Muted, fontSize = 10.sp)
                }
            }
        }
    }
}

@Composable
private fun LevelUp(assets: WorldAssets, hero: Hero, before: Int, after: Int) {
    val profile = ClassProfile.of(hero.identity.classType)
    val gain = profile.statsAt(after) - profile.statsAt(before)
    GameCard(Modifier.fillMaxWidth()) {
        Text("LEVEL UP!  $before → $after", color = Accent, fontSize = 14.sp, fontWeight = FontWeight.Black)
        StatLine(assets, "hp", "HP", "+${profile.maxHpAt(after) - profile.maxHpAt(before)}")
        StatLine(assets, "attack", "Attack", "+${gain.attack}")
        StatLine(assets, "defense", "Defense", "+${gain.defense}")
        StatLine(assets, "speed", "Speed", "+${gain.speed}")
    }
}

private fun fraction(level: Int, experience: Long): Float {
    val next = LevelCurve.experienceToNext(level)
    return if (next == 0L) 1f else experience / next.toFloat()
}

/** Fills from where the Hero was to where it is now, running over once per level gained. */
@Composable
private fun ExperienceBar(run: Expedition) {
    val rewards = run.rewards
    var level by remember(run.id) { mutableStateOf(rewards.levelBefore) }
    var shown by remember(run.id) { mutableStateOf(fraction(rewards.levelBefore, rewards.experienceBefore)) }
    LaunchedEffect(run.id) {
        delay(300)
        if (rewards.levelAfter > rewards.levelBefore) {
            shown = 1f
            delay(500)
            shown = 0f
            level = rewards.levelAfter
            delay(50)
        }
        shown = fraction(rewards.levelAfter, rewards.experienceAfter)
    }
    // A new bar per level, so it restarts from empty instead of sliding backwards.
    key(level) {
        StatBar(shown, Accent, Modifier.fillMaxWidth(), height = 9.dp)
    }
    val next = LevelCurve.experienceToNext(rewards.levelAfter)
    Text(
        "Level ${rewards.levelAfter}  ·  " +
            if (next == 0L) "MAX" else "${rewards.experienceAfter}/$next EXP",
        color = Muted, fontSize = 10.sp
    )
}

@Composable
private fun Setback(run: Expedition, hero: Hero?) {
    val name = hero?.identity?.name ?: run.battle.party.first().name
    val injured = hero?.lifeState == HeroLifeState.INJURED
    GameCard(Modifier.width(420.dp)) {
        Text(
            when {
                run.status == ExpeditionStatus.RETREATED && !injured -> "$name pulled back in time. No reward."
                run.status == ExpeditionStatus.RETREATED -> "$name escaped, but is injured. No reward."
                else -> "$name was carried home injured. No reward."
            },
            color = PrimaryText, fontSize = 13.sp, fontWeight = FontWeight.Bold
        )
        if (injured) {
            Text("Open the Hero roster and let them rest before the next expedition.", color = Muted, fontSize = 11.sp)
        }
        if (run.status == ExpeditionStatus.DEFEAT) {
            Text("Tip: guard when the monster gathers for a heavy blow.", color = Color(0xFF9FDCE0), fontSize = 11.sp)
        }
    }
}
