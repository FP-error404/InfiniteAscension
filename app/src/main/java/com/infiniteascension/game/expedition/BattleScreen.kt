package com.infiniteascension.game.expedition

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.infiniteascension.core.domain.combat.BattleAction
import com.infiniteascension.core.domain.combat.BattleEngine
import com.infiniteascension.core.domain.combat.BattleOutcome
import com.infiniteascension.core.domain.dungeon.FloorDefinition
import com.infiniteascension.core.domain.expedition.Expedition
import com.infiniteascension.game.battle.BattleScene
import com.infiniteascension.game.battle.BattleView
import com.infiniteascension.game.battle.Playback
import com.infiniteascension.game.interior.GameButton
import com.infiniteascension.game.ui.Accent
import com.infiniteascension.game.ui.GameCard
import com.infiniteascension.game.ui.Gold
import com.infiniteascension.game.ui.Health
import com.infiniteascension.game.ui.Muted
import com.infiniteascension.game.ui.Panel
import com.infiniteascension.game.ui.PixelIcon
import com.infiniteascension.game.ui.PrimaryText
import com.infiniteascension.game.ui.StatBar
import com.infiniteascension.game.world.WorldAssets

/**
 * The fight: the native arena fills the screen, with both HP bars on top and the commands
 * at the bottom. Commands are disabled while a round is playing.
 */
@Composable
internal fun BattleScreen(
    assets: WorldAssets,
    floor: FloorDefinition,
    run: Expedition,
    playback: Playback?,
    busy: Boolean,
    message: String?,
    heroLevel: Int?,
    onAct: (BattleAction) -> Unit,
    onPlaybackFinished: (Int) -> Unit,
    onRetreat: () -> Unit
) {
    val state = run.battle
    // One Hero is shown; the battle model already allows a party.
    val member = state.party.first()
    var heroShown by remember(run.id) { mutableStateOf(playback?.heroHpBefore ?: member.hp) }
    var enemyShown by remember(run.id) { mutableStateOf(playback?.enemyHpBefore ?: state.enemyHp) }
    var confirmRetreat by remember(run.id) { mutableStateOf(false) }
    val over = state.outcome != BattleOutcome.ONGOING
    val ready = !over && playback == null && !busy

    // Back never abandons a fight by accident.
    BackHandler { confirmRetreat = !confirmRetreat && ready }

    Box(Modifier.fillMaxSize()) {
        AndroidView(
            factory = { context -> BattleView(context, assets) },
            update = { view ->
                view.onHealthChanged = { hero, enemy ->
                    heroShown = hero
                    enemyShown = enemy
                }
                view.onPlaybackFinished = onPlaybackFinished
                view.show(
                    BattleScene(
                        floorId = floor.id.value,
                        monsterId = floor.enemy.id,
                        heroHp = member.hp,
                        enemyHp = state.enemyHp,
                        charging = state.enemyCharging,
                        outcome = state.outcome,
                        playback = playback
                    )
                )
            },
            modifier = Modifier.fillMaxSize()
        )
        Column(
            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.displayCutout).padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                FighterPanel(
                    assets,
                    if (heroLevel == null) member.name else "${member.name}  Lv $heroLevel",
                    heroShown, member.maxHp
                )
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("FLOOR %02d".format(floor.number), color = PrimaryText, fontSize = 13.sp, fontWeight = FontWeight.Black)
                    Text(floor.name, color = Muted, fontSize = 10.sp)
                    Text("Round ${state.round}", color = Accent, fontSize = 10.sp)
                }
                FighterPanel(assets, floor.enemy.name, enemyShown, floor.enemy.maxHp)
            }
            if (state.enemyCharging && playback == null) {
                Notice("${floor.enemy.name} is gathering for ${floor.enemy.heavyName}. Guard!", Gold)
            }
            if (message != null) Notice(message, Health)
            Spacer(Modifier.weight(1f))
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GameButton("RETREAT", Modifier, enabled = ready) { confirmRetreat = true }
                Spacer(Modifier.weight(1f))
                GameButton("ATTACK", Modifier.width(104.dp), height = 56, enabled = ready) {
                    onAct(BattleAction.ATTACK)
                }
                val cooldown = member.skillCooldown
                GameButton(
                    if (cooldown == 0) "POWER STRIKE" else "POWER STRIKE ($cooldown)",
                    Modifier.width(140.dp), height = 56,
                    enabled = ready && BattleEngine.canUse(state, BattleAction.POWER_STRIKE)
                ) { onAct(BattleAction.POWER_STRIKE) }
                GameButton("GUARD", Modifier.width(104.dp), height = 56, enabled = ready) {
                    onAct(BattleAction.GUARD)
                }
            }
        }
        if (confirmRetreat && ready) {
            // The scrim also swallows touches on the commands underneath.
            Surface(Modifier.fillMaxSize(), color = Color(0xB0000000)) {
                Box(contentAlignment = Alignment.Center) {
                    GameCard(Modifier.width(300.dp)) {
                        Text("Retreat?", color = PrimaryText, fontSize = 14.sp, fontWeight = FontWeight.Black)
                        Text(
                            "No reward. A hero below half HP comes home injured.",
                            color = Muted, fontSize = 11.sp
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GameButton("KEEP FIGHTING", Modifier.weight(1f)) { confirmRetreat = false }
                            GameButton("RETREAT", Modifier.weight(1f)) {
                                confirmRetreat = false
                                onRetreat()
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FighterPanel(assets: WorldAssets, name: String, hp: Int, maxHp: Int) {
    Surface(Modifier.width(196.dp), color = Panel.copy(alpha = 0.88f), shape = RoundedCornerShape(8.dp)) {
        Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(name, color = PrimaryText, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                PixelIcon(assets, "hp", 12.dp)
                StatBar(hp / maxHp.toFloat(), Health, Modifier.weight(1f))
                Text("$hp/$maxHp", color = PrimaryText, fontSize = 10.sp)
            }
        }
    }
}

@Composable
private fun Notice(text: String, color: Color) {
    Surface(color = Panel.copy(alpha = 0.9f), shape = RoundedCornerShape(6.dp)) {
        Text(
            text, Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            color = color, fontSize = 11.sp, fontWeight = FontWeight.Bold
        )
    }
}
