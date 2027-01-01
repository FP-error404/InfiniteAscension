package com.infiniteascension.game.expedition

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.infiniteascension.core.common.DungeonId
import com.infiniteascension.core.domain.dungeon.FloorCatalog
import com.infiniteascension.core.domain.hero.Hero
import com.infiniteascension.game.ui.FadeIn
import com.infiniteascension.game.ui.HeroActions
import com.infiniteascension.game.ui.HeroGear
import com.infiniteascension.game.world.WorldAssets

/** The screens between the reception desk and the return to the Lobby. */
@Composable
internal fun ExpeditionFlow(
    assets: WorldAssets,
    model: ExpeditionViewModel,
    heroes: List<Hero>?,
    gear: HeroGear,
    actions: HeroActions
) {
    val ui by model.state.collectAsState()
    val records by model.floorRecords.collectAsState()
    val run = ui.run
    val runFloor = run?.let { FloorCatalog.find(it.floorId) }
    val runHero = run?.battle?.party?.firstOrNull()?.let { member ->
        heroes?.firstOrNull { it.id.value == member.id }
    }

    // A running battle has its own Back handling.
    BackHandler(enabled = ui.step != ExpeditionStep.CLOSED && ui.step != ExpeditionStep.BATTLE, onBack = model::back)

    FadeIn(ui.step) {
        when (ui.step) {
            ExpeditionStep.CLOSED -> Unit
            ExpeditionStep.MISSIONS -> MissionSelectScreen(
                assets, records.map { it.floorNumber }.toSet(), heroes, run, ui.message,
                onChoose = model::chooseFloor, onResume = model::resume, onBack = model::back
            )
            ExpeditionStep.PREPARATION -> {
                val floor = ui.floorId?.let { FloorCatalog.find(DungeonId(it)) } ?: FloorCatalog.all.first()
                PreparationScreen(
                    assets, floor, heroes, gear, actions, ui.busy, ui.message,
                    onStart = model::start, onBack = model::back
                )
            }
            ExpeditionStep.BATTLE -> if (run != null && runFloor != null) {
                BattleScreen(
                    assets, runFloor, run, ui.playback, ui.busy, ui.message,
                    heroLevel = runHero?.progression?.level,
                    onAct = model::act,
                    onPlaybackFinished = model::playbackFinished,
                    onRetreat = model::retreat
                )
            }
            ExpeditionStep.RESULT -> if (run != null && runFloor != null) {
                ResultScreen(assets, runFloor, run, runHero, ui.busy, ui.message, onDone = model::finish)
            }
        }
    }
}
