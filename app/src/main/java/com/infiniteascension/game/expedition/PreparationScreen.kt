package com.infiniteascension.game.expedition

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.infiniteascension.core.application.usecase.RecoverHeroesUseCase
import com.infiniteascension.core.domain.condition.ConditionRules
import com.infiniteascension.core.domain.condition.canStartRest
import com.infiniteascension.core.domain.dungeon.FloorDefinition
import com.infiniteascension.core.domain.hero.Hero
import com.infiniteascension.core.domain.hero.HeroLifeState
import com.infiniteascension.core.domain.hero.HeroStatus
import com.infiniteascension.game.interior.GameButton
import com.infiniteascension.game.ui.Accent
import com.infiniteascension.game.ui.GameScreen
import com.infiniteascension.game.ui.HeroActions
import com.infiniteascension.game.ui.HeroCard
import com.infiniteascension.game.ui.HeroDetailScreen
import com.infiniteascension.game.ui.HeroGear
import com.infiniteascension.game.ui.Health
import com.infiniteascension.game.ui.MissionArt
import com.infiniteascension.game.ui.Muted
import com.infiniteascension.game.ui.countdownClock
import com.infiniteascension.game.ui.secondsLeft
import com.infiniteascension.game.world.WorldAssets

/**
 * Who goes, what they wear and what waits for them. The list is a party picker with room
 * for [FloorDefinition.partySize] members; Floor 01 takes one.
 */
@Composable
internal fun PreparationScreen(
    assets: WorldAssets,
    floor: FloorDefinition,
    heroes: List<Hero>?,
    gear: HeroGear,
    actions: HeroActions,
    busy: Boolean,
    message: String?,
    onStart: (heroId: String) -> Unit,
    onBack: () -> Unit
) {
    var chosenId by rememberSaveable { mutableStateOf<String?>(null) }
    var detailId by rememberSaveable { mutableStateOf<String?>(null) }
    val living = heroes.orEmpty().filter { it.lifeState != HeroLifeState.DEAD }
    val chosen = living.firstOrNull { it.id.value == chosenId }
        ?: living.firstOrNull { gear.statusOf(it) == HeroStatus.IDLE }
        ?: living.firstOrNull()
    val now = countdownClock(gear.recoveries.isNotEmpty())

    if (detailId != null) {
        BackHandler { detailId = null }
        HeroDetailScreen(
            assets, living.firstOrNull { it.id.value == detailId }, living, gear, actions
        ) { detailId = null }
        return
    }

    GameScreen("EXPEDITION PREPARATION  ·  FLOOR %02d".format(floor.number), onBack) {
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(
                Modifier.weight(1.2f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    "PARTY ${if (chosen == null) 0 else 1} / ${floor.partySize}",
                    color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Black
                )
                if (heroes == null) Text("Loading heroes…", color = Muted, fontSize = 11.sp)
                living.forEach { hero ->
                    HeroCard(assets, hero, gear, highlighted = hero.id == chosen?.id) {
                        chosenId = hero.id.value
                    }
                }
                if (chosen != null) {
                    GameButton("HERO DETAIL AND EQUIPMENT", Modifier.fillMaxWidth()) {
                        detailId = chosen.id.value
                    }
                }
            }
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val status = chosen?.let(gear::statusOf)
                val spent = chosen != null && chosen.condition.fatigue >= ConditionRules.SPENT_FATIGUE
                GameButton(
                    "START EXPEDITION",
                    Modifier.fillMaxWidth(),
                    height = 56,
                    enabled = status == HeroStatus.IDLE && !spent && !busy
                ) { chosen?.let { onStart(it.id.value) } }
                val blocker = when {
                    chosen == null -> "No hero can go."
                    status == HeroStatus.INJURED -> "${chosen.identity.name} is injured and must rest first."
                    status == HeroStatus.RECOVERING -> {
                        val left = secondsLeft(gear.recoveries[chosen.id] ?: now, now)
                        "${chosen.identity.name} is recovering: $left s left."
                    }
                    status == HeroStatus.TRAINING -> "${chosen.identity.name} is training."
                    status != HeroStatus.IDLE -> "${chosen.identity.name} is busy."
                    spent -> "${chosen.identity.name} is too tired and must rest first."
                    else -> null
                }
                if (blocker != null) Text(blocker, color = Health, fontSize = 11.sp)
                if (chosen != null && chosen.canStartRest && chosen.id !in gear.recoveries) {
                    GameButton("REST (${RecoverHeroesUseCase.REST_MILLIS / 1000}s)", Modifier.fillMaxWidth()) {
                        actions.rest(chosen.id.value)
                    }
                }
                if (message != null) Text(message, color = Health, fontSize = 11.sp)
                MissionArt(assets, "expedition", Modifier.fillMaxWidth())
                EnemyCard(assets, floor)
            }
        }
    }
}
