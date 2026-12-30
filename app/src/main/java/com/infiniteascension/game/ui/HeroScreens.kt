package com.infiniteascension.game.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.infiniteascension.core.domain.hero.Hero
import com.infiniteascension.core.domain.hero.HeroActivityState
import com.infiniteascension.core.domain.hero.HeroLifeState

data class HeroSummary(
    val total: Int, val living: Int, val available: Int, val training: Int, val resting: Int,
    val expedition: Int, val injured: Int, val critical: Int, val dead: Int
)

/** [HeroSummary.total] includes DEAD Heroes; every activity count excludes them. */
fun summarize(heroes: List<Hero>): HeroSummary {
    val living = heroes.filter { it.lifeState != HeroLifeState.DEAD }
    fun doing(activity: HeroActivityState) = living.count { it.activityState == activity }
    return HeroSummary(
        total = heroes.size,
        living = living.size,
        available = doing(HeroActivityState.AVAILABLE),
        training = doing(HeroActivityState.TRAINING),
        resting = doing(HeroActivityState.RESTING),
        expedition = doing(HeroActivityState.EXPEDITION),
        injured = living.count { it.lifeState == HeroLifeState.INJURED },
        critical = living.count { it.lifeState == HeroLifeState.CRITICAL },
        dead = heroes.size - living.size
    )
}

/** [heroes] is null while Room is still loading. */
@Composable
fun HeroScreen(heroes: List<Hero>?, selectedId: String?, onSelect: (String) -> Unit) {
    val sorted = heroes.orEmpty().sortedWith(
        compareBy<Hero> { it.lifeState == HeroLifeState.DEAD }.thenBy { it.identity.name }
    )
    val selected = sorted.firstOrNull { it.id.value == selectedId }
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (heroes == null) item { Text("Loading heroes…", color = Muted) }
            else if (sorted.isEmpty()) item { Text("No heroes in your roster yet.", color = Muted) }
            items(sorted, key = { it.id.value }) { hero ->
                Surface(
                    color = if (hero == selected) PanelRaised else Panel,
                    modifier = Modifier.fillMaxWidth().clickable { onSelect(hero.id.value) }
                ) {
                    Column(Modifier.padding(8.dp)) {
                        val id = hero.identity
                        val c = hero.condition
                        Text("${id.name}  ·  Lv ${hero.progression.level}", color = PrimaryText, fontSize = 14.sp)
                        Text("${id.rarity} ${id.classType}", color = Accent, fontSize = 11.sp)
                        Text("HP ${c.currentHp}/${c.maxHp} · Fatigue ${c.fatigue} · Stress ${c.stress}", color = Muted, fontSize = 11.sp)
                        Text("${hero.lifeState} · ${hero.activityState}", color = Muted, fontSize = 11.sp)
                    }
                }
            }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            if (selected == null) Text("Select a hero to view details.", color = Muted)
            else HeroDetail(selected)
        }
    }
}

@Composable
private fun HeroDetail(hero: Hero) {
    val p = hero.progression
    val skills = p.skillLevels.entries.joinToString { "${it.key.value} Lv ${it.value}" }
    listOf(
        "Name" to hero.identity.name,
        "Rarity / Class" to "${hero.identity.rarity} ${hero.identity.classType}",
        "Life / Activity" to "${hero.lifeState} / ${hero.activityState}",
        "Level / EXP" to "${p.level} / ${p.experience}",
        "HP" to "${hero.condition.currentHp}/${hero.condition.maxHp}",
        "Fatigue / Stress" to "${hero.condition.fatigue} / ${hero.condition.stress}",
        "Loyalty" to "${hero.condition.loyalty}",
        "Personality" to hero.identity.personalityTraits.joinToString().ifEmpty { "None" },
        "Skills" to skills.ifEmpty { "None" },
        "Combat stats" to "Not available yet",
        "Equipment" to "Not available yet"
    ).forEach { (label, value) ->
        Text(label, color = Muted, fontSize = 10.sp)
        Text(value, color = PrimaryText, fontSize = 13.sp)
    }
}
