package com.infiniteascension.game.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.infiniteascension.core.application.usecase.RecoverHeroesUseCase
import com.infiniteascension.core.common.HeroId
import com.infiniteascension.core.domain.condition.ConditionEvent
import com.infiniteascension.core.domain.condition.ConditionRules
import com.infiniteascension.core.domain.condition.canStartRest
import com.infiniteascension.core.domain.condition.conditionChange
import com.infiniteascension.core.domain.equipment.EquipmentSlot
import com.infiniteascension.core.domain.equipment.OwnedEquipment
import com.infiniteascension.core.domain.equipment.effectiveStats
import com.infiniteascension.core.domain.hero.Hero
import com.infiniteascension.core.domain.hero.HeroActivityState
import com.infiniteascension.core.domain.hero.HeroLifeState
import com.infiniteascension.core.domain.hero.HeroLocation
import com.infiniteascension.core.domain.hero.HeroStatus
import com.infiniteascension.core.domain.hero.LevelCurve
import com.infiniteascension.core.domain.hero.PersonalityTrait
import com.infiniteascension.core.domain.hero.status
import com.infiniteascension.core.domain.relationship.Relationship
import com.infiniteascension.core.domain.training.TrainingBlock
import com.infiniteascension.core.domain.training.TrainingProgram
import com.infiniteascension.core.domain.training.TrainingSession
import com.infiniteascension.game.interior.GameButton
import com.infiniteascension.game.world.WorldAssets
import kotlinx.coroutines.delay
import java.util.Locale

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

/** What the Hero screens need besides the Heroes themselves. */
data class HeroGear(
    val inventory: List<OwnedEquipment> = emptyList(),
    /** Hero to the moment its rest ends. */
    val recoveries: Map<HeroId, Long> = emptyMap(),
    /** Places in the base an idle Hero can be sent to: the yard and every open room. */
    val destinations: List<HeroLocation> = emptyList(),
    val training: Map<HeroId, TrainingSession> = emptyMap(),
    val relationships: List<Relationship> = emptyList(),
    /** Why the last training order was refused. */
    val trainingNotice: String? = null
) {
    fun statusOf(hero: Hero): HeroStatus = hero.status(hero.id in recoveries)
}

/**
 * The current time for countdowns, refreshed only while something is being timed. Display
 * only: rests and training are finished by the application, never from here.
 */
@Composable
internal fun countdownClock(active: Boolean): Long {
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(active) {
        while (active) {
            now = System.currentTimeMillis()
            delay(500)
        }
    }
    return now
}

internal fun secondsLeft(until: Long, now: Long): Long = ((until - now).coerceAtLeast(0L) + 999) / 1000

/** A Hero's fighting stats: equipment first, then what fatigue and stress leave of them. */
internal fun fightingStats(hero: Hero, gear: HeroGear) =
    ConditionRules.fightingStats(effectiveStats(hero.stats, hero.id, gear.inventory), hero.condition)

internal fun readable(name: String): String =
    name.lowercase(Locale.US).replace('_', ' ').replaceFirstChar { it.uppercase() }

/** One line per trait; the numbers behind them live in the domain rules. */
internal fun traitSummary(trait: PersonalityTrait): String = when (trait) {
    PersonalityTrait.BRAVE -> "Half the stress from expeditions. Wanders out into the yard."
    PersonalityTrait.CAUTIOUS ->
        "Shaken more by expeditions, but calms better when resting. Trains carefully and lingers."
    PersonalityTrait.DISCIPLINED -> "+15% training EXP with less fatigue. Drawn to the Training Room."
    PersonalityTrait.IMPULSIVE -> "Tires faster in training and bounces back faster. Never stays long."
    PersonalityTrait.LOYAL -> "Loses half as much loyalty and builds trust. Seeks company."
    PersonalityTrait.AMBITIOUS -> "+25% training EXP but tires more and takes defeat hard. Breeds rivalry."
}

internal fun blockText(block: TrainingBlock): String = when (block) {
    TrainingBlock.DEAD -> "Fallen."
    TrainingBlock.CRITICAL -> "In critical condition."
    TrainingBlock.ON_EXPEDITION -> "Away on an expedition."
    TrainingBlock.INJURED -> "Injured. Must rest first."
    TrainingBlock.ALREADY_TRAINING -> "Already training."
    TrainingBlock.RESTING -> "Resting."
    TrainingBlock.TOO_STRESSED -> "Too stressed to train. Rest first."
    TrainingBlock.TOO_TIRED -> "Too tired for this. Rest first."
    TrainingBlock.MAX_LEVEL -> "Already at the highest level."
}

/** Every Hero with its attributes, equipment and status. [heroes] is null while loading. */
@Composable
fun HeroRosterScreen(
    assets: WorldAssets,
    heroes: List<Hero>?,
    gear: HeroGear,
    onSelect: (String) -> Unit,
    onBack: () -> Unit
) {
    GameScreen("HERO ROSTER", onBack) {
        when {
            heroes == null -> Text("Loading heroes…", color = Muted, fontSize = 12.sp)
            heroes.isEmpty() -> Text("No heroes in your roster yet.", color = Muted, fontSize = 12.sp)
            else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(heroes, key = { it.id.value }) { hero ->
                    HeroCard(assets, hero, gear) { onSelect(hero.id.value) }
                }
            }
        }
    }
}

/** One Hero at a glance. */
@Composable
internal fun HeroCard(
    assets: WorldAssets,
    hero: Hero,
    gear: HeroGear,
    highlighted: Boolean = false,
    onClick: () -> Unit
) {
    val stats = fightingStats(hero, gear)
    val worn = gear.inventory.filter { it.equippedBy == hero.id }.joinToString { it.template.name }
    GameCard(
        Modifier.fillMaxWidth().clickable(onClick = onClick),
        color = if (highlighted) PanelRaised else Panel
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            HeroPortrait(assets, 52.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(hero.identity.name, color = PrimaryText, fontSize = 14.sp, fontWeight = FontWeight.Black)
                    Text("Lv ${hero.progression.level}  ${hero.identity.classType}", color = Accent, fontSize = 11.sp)
                    StatusChip(gear.statusOf(hero))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatLine(assets, "hp", "HP", "${hero.condition.currentHp}/${hero.condition.maxHp}")
                    StatLine(assets, "attack", "ATK", "${stats.attack}")
                    StatLine(assets, "defense", "DEF", "${stats.defense}")
                    StatLine(assets, "speed", "SPD", "${stats.speed}")
                    StatLine(assets, "exp", "EXP", experienceText(hero))
                }
                StatLine(assets, "equipment", "Equipment", worn.ifEmpty { "None" })
                val traits = hero.identity.personalityTraits.joinToString { readable(it.name) }
                Text(
                    "Fatigue ${hero.condition.fatigue}  Stress ${hero.condition.stress}  ${traits}".trim(),
                    color = Muted, fontSize = 10.sp
                )
                Text("Location: ${locationLabel(hero.location)}", color = Muted, fontSize = 10.sp)
            }
        }
    }
}

private fun experienceText(hero: Hero): String {
    val next = LevelCurve.experienceToNext(hero.progression.level)
    return if (next == 0L) "MAX" else "${hero.progression.experience}/$next"
}

/** [hero] is null for the moment between the tap and the database answering. */
@Composable
fun HeroDetailScreen(
    assets: WorldAssets,
    hero: Hero?,
    roster: List<Hero>,
    gear: HeroGear,
    actions: HeroActions,
    onBack: () -> Unit
) {
    val now = countdownClock(hero != null && (hero.id in gear.recoveries || hero.id in gear.training))
    GameScreen("HERO DETAIL", onBack) {
        if (hero == null) {
            Text("Loading hero…", color = Muted, fontSize = 12.sp)
            return@GameScreen
        }
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Identity(assets, hero, gear)
                Condition(assets, hero)
                Activity(hero, gear, now, actions)
            }
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Personality(hero)
                Relationships(hero, roster, gear.relationships)
                Equipment(assets, hero, gear, actions.equip, actions.unequip)
            }
        }
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(title, color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Black)
}

/** Name, rank and progression. */
@Composable
private fun Identity(assets: WorldAssets, hero: Hero, gear: HeroGear) {
    val stats = fightingStats(hero, gear)
    val bonus = effectiveStats(hero.stats, hero.id, gear.inventory) - hero.stats
    fun withBonus(total: Int, extra: Int) = if (extra == 0) "$total" else "$total (gear +$extra)"
    val skills = hero.progression.skillLevels.entries.joinToString { "${it.key.value} Lv ${it.value}" }

    GameCard(Modifier.fillMaxWidth()) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            HeroPortrait(assets, 72.dp)
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(hero.identity.name, color = PrimaryText, fontSize = 18.sp, fontWeight = FontWeight.Black)
                Text("${hero.identity.rarity} ${hero.identity.classType}", color = Accent, fontSize = 11.sp)
                Text(
                    "Level ${hero.progression.level}  Advancement rank ${hero.progression.advancementRank}",
                    color = PrimaryText, fontSize = 12.sp
                )
                StatusChip(gear.statusOf(hero))
            }
        }
        StatLine(assets, "exp", "EXP", experienceText(hero))
        val next = LevelCurve.experienceToNext(hero.progression.level)
        StatBar(
            if (next == 0L) 1f else hero.progression.experience / next.toFloat(),
            Accent, Modifier.fillMaxWidth()
        )
        StatLine(assets, "attack", "Attack", withBonus(stats.attack, bonus.attack))
        StatLine(assets, "defense", "Defense", withBonus(stats.defense, bonus.defense))
        StatLine(assets, "speed", "Speed", withBonus(stats.speed, bonus.speed))
        val percent = ConditionRules.performancePercent(hero.condition)
        if (percent < 100) {
            Text("Fights at $percent% because of fatigue or stress.", color = Health, fontSize = 10.sp)
        }
        Text("Skills", color = Muted, fontSize = 10.sp)
        Text(skills.ifEmpty { "Power Strike, Guard (battle commands)" }, color = PrimaryText, fontSize = 11.sp)
    }
}

/** High fatigue and stress are bad, so the bar turns from calm to alarming as they rise. */
private fun strainColor(value: Int): Color = when {
    value >= ConditionRules.EXHAUSTED_FATIGUE -> Health
    value >= ConditionRules.TIRED_FATIGUE -> Gold
    else -> Good
}

@Composable
private fun Gauge(label: String, value: Int, color: Color) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = Muted, fontSize = 10.sp)
        Text("$value / 100", color = PrimaryText, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
    StatBar(value / 100f, color, Modifier.fillMaxWidth())
}

@Composable
private fun Condition(assets: WorldAssets, hero: Hero) {
    val condition = hero.condition
    val injury = when (hero.lifeState) {
        HeroLifeState.ALIVE -> "No injury"
        HeroLifeState.INJURED -> "Injured: cannot fight or train until rested"
        HeroLifeState.CRITICAL -> "Critical: needs rescue"
        HeroLifeState.DEAD -> "Fallen"
    }
    GameCard(Modifier.fillMaxWidth()) {
        SectionTitle("CONDITION")
        StatLine(assets, "hp", "HP", "${condition.currentHp} / ${condition.maxHp}")
        StatBar(condition.currentHp / condition.maxHp.toFloat(), Health, Modifier.fillMaxWidth())
        Text(
            injury,
            color = if (hero.lifeState == HeroLifeState.ALIVE) Muted else Health,
            fontSize = 10.sp
        )
        Gauge("Fatigue", condition.fatigue, strainColor(condition.fatigue))
        Gauge("Stress", condition.stress, strainColor(condition.stress))
        Gauge("Loyalty", condition.loyalty, Accent)
        val notes = listOfNotNull(
            when {
                condition.fatigue >= ConditionRules.SPENT_FATIGUE -> "Spent: cannot fight or train until rested."
                condition.fatigue >= ConditionRules.EXHAUSTED_FATIGUE -> "Exhausted: stops wandering."
                condition.fatigue >= ConditionRules.TIRED_FATIGUE -> "Tired: walks slowly."
                else -> null
            },
            when {
                condition.stress >= ConditionRules.BREAKING_STRESS -> "Breaking: refuses to train."
                condition.stress >= ConditionRules.HIGH_STRESS ->
                    "Stressed: seeks quiet and learns less from training."
                else -> null
            }
        )
        notes.forEach { Text(it, color = Gold, fontSize = 10.sp) }
    }
}

/** What the Hero is doing, where, and what can be ordered. */
@Composable
private fun Activity(hero: Hero, gear: HeroGear, now: Long, actions: HeroActions) {
    val session = gear.training[hero.id]
    val readyAt = gear.recoveries[hero.id]
    GameCard(Modifier.fillMaxWidth()) {
        SectionTitle("ACTIVITY")
        Text(
            if (session != null) "Training: ${session.program.title}" else gear.statusOf(hero).label,
            color = PrimaryText, fontSize = 12.sp, fontWeight = FontWeight.Bold
        )
        Text("Location: ${locationLabel(hero.location)}", color = Muted, fontSize = 10.sp)
        if (session != null) {
            Text("${secondsLeft(session.endsAtEpochMs, now)} s left", color = Gold, fontSize = 11.sp)
            StatBar(session.progress(now), Gold, Modifier.fillMaxWidth())
            Text("Stopping early costs fatigue and gives no EXP.", color = Muted, fontSize = 10.sp)
            GameButton("STOP TRAINING", Modifier.fillMaxWidth()) { actions.stopTraining(hero.id.value) }
        }
        if (readyAt != null) {
            Text("Recovering: ${secondsLeft(readyAt, now)} s left", color = Gold, fontSize = 11.sp)
            StatBar(
                1f - (readyAt - now) / RecoverHeroesUseCase.REST_MILLIS.toFloat(),
                Gold, Modifier.fillMaxWidth()
            )
        } else if (hero.canStartRest) {
            val relief = conditionChange(ConditionEvent.Rested, hero.identity.personalityTraits)
            Text(
                "Rest removes up to ${-relief.fatigue} fatigue and ${-relief.stress} stress" +
                    if (hero.lifeState == HeroLifeState.INJURED) ", and heals all HP." else ".",
                color = Muted, fontSize = 10.sp
            )
            GameButton(
                "REST (${RecoverHeroesUseCase.REST_MILLIS / 1000}s)",
                Modifier.fillMaxWidth()
            ) { actions.rest(hero.id.value) }
        }
        if (hero.activityState == HeroActivityState.AVAILABLE) {
            gear.destinations.filter { it != hero.location }.forEach { destination ->
                GameButton(
                    "MOVE TO ${locationLabel(destination).uppercase(Locale.US)}",
                    Modifier.fillMaxWidth()
                ) { actions.move(hero.id.value, destination) }
            }
        }
    }
}

@Composable
private fun Personality(hero: Hero) {
    GameCard(Modifier.fillMaxWidth()) {
        SectionTitle("PERSONALITY")
        if (hero.identity.personalityTraits.isEmpty()) Text("None", color = Muted, fontSize = 11.sp)
        hero.identity.personalityTraits.sorted().forEach { trait ->
            Text(readable(trait.name), color = PrimaryText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text(traitSummary(trait), color = Muted, fontSize = 10.sp)
        }
    }
}

/** Shown only once there is someone to have a relationship with. */
@Composable
private fun Relationships(hero: Hero, roster: List<Hero>, relationships: List<Relationship>) {
    val known = relationships.mapNotNull { bond ->
        val other = bond.pair.other(hero.id)
        roster.firstOrNull { it.id == other }?.let { it to bond }
    }
    if (known.isEmpty()) return
    GameCard(Modifier.fillMaxWidth()) {
        SectionTitle("RELATIONSHIPS")
        known.forEach { (other, bond) ->
            Text(other.identity.name, color = PrimaryText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text(
                "Friendship ${bond.friendship}  Trust ${bond.trust}  " +
                    "Respect ${bond.respect}  Rivalry ${bond.rivalry}",
                color = Muted, fontSize = 10.sp
            )
        }
    }
}

internal fun locationLabel(location: HeroLocation): String = when (location) {
    HeroLocation.BASE_WORLD -> "Base yard"
    HeroLocation.LOBBY -> "Lobby"
    HeroLocation.TRAINING_ROOM -> "Training Room"
    HeroLocation.RECREATION_ROOM -> "Recreation Room"
    HeroLocation.SYNTHESIS_ROOM -> "Synthesis Room"
    HeroLocation.BLACKSMITH_ROOM -> "Blacksmith"
    HeroLocation.SUMMONING_ROOM -> "Summoning Room"
    HeroLocation.EXPEDITION -> "On expedition"
    HeroLocation.NONE -> "Gone"
}

@Composable
private fun Equipment(
    assets: WorldAssets,
    hero: Hero,
    gear: HeroGear,
    onEquip: (String, String) -> Unit,
    onUnequip: (String) -> Unit
) {
    val deployed = hero.activityState == HeroActivityState.EXPEDITION
    GameCard(Modifier.fillMaxWidth()) {
        Text("EQUIPMENT", color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Black)
        EquipmentSlot.entries.forEach { slot ->
            val item = gear.inventory.firstOrNull { it.equippedBy == hero.id && it.template.slot == slot }
            val title = slot.name.lowercase(Locale.US).replaceFirstChar { it.uppercase() }
            if (item == null) {
                Surface(Modifier.fillMaxWidth(), color = Background, shape = RoundedCornerShape(7.dp)) {
                    Text("$title: empty", Modifier.padding(10.dp), color = Muted, fontSize = 11.sp)
                }
            } else {
                ItemRow(assets, item, "REMOVE", !deployed) { onUnequip(item.id.value) }
            }
        }
    }
    GameCard(Modifier.fillMaxWidth()) {
        Text("STORAGE", color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Black)
        val spare = gear.inventory.filter { it.equippedBy == null }
        if (spare.isEmpty()) {
            Text("Nothing in storage. Expeditions bring back equipment.", color = Muted, fontSize = 11.sp)
        }
        spare.forEach { item ->
            ItemRow(assets, item, "EQUIP", !deployed) { onEquip(item.id.value, hero.id.value) }
        }
        if (deployed) Text("Equipment cannot change during an expedition.", color = Muted, fontSize = 10.sp)
    }
}

@Composable
private fun ItemRow(
    assets: WorldAssets,
    item: OwnedEquipment,
    action: String,
    enabled: Boolean,
    onAction: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        PixelIcon(assets, iconFor(item.template.slot), 32.dp)
        Column(Modifier.weight(1f)) {
            Text(item.template.name, color = PrimaryText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text(bonusText(item), color = Good, fontSize = 10.sp)
            Text(item.template.description, color = Muted, fontSize = 9.sp)
        }
        GameButton(action, Modifier.width(96.dp), enabled = enabled, onClick = onAction)
    }
}

internal fun iconFor(slot: EquipmentSlot): String = when (slot) {
    EquipmentSlot.WEAPON -> "blade"
    EquipmentSlot.ARMOR -> "equipment"
    EquipmentSlot.TRINKET -> "charm"
}

internal fun bonusText(item: OwnedEquipment): String = item.template.bonus.let { bonus ->
    listOf("ATK" to bonus.attack, "DEF" to bonus.defense, "SPD" to bonus.speed)
        .filter { it.second != 0 }
        .joinToString("  ") { "${it.first} +${it.second}" }
}

/** What the Hero screens can change. */
data class HeroActions(
    val equip: (itemId: String, heroId: String) -> Unit,
    val unequip: (itemId: String) -> Unit,
    val rest: (heroId: String) -> Unit,
    val move: (heroId: String, destination: HeroLocation) -> Unit,
    val startTraining: (heroId: String, program: TrainingProgram) -> Unit,
    val stopTraining: (heroId: String) -> Unit
)

/** The roster, or the detail of [selectedId]: the same two screens wherever they are opened. */
@Composable
fun HeroBook(
    assets: WorldAssets,
    heroes: List<Hero>?,
    selectedId: String?,
    detail: Hero?,
    gear: HeroGear,
    actions: HeroActions,
    onSelect: (String) -> Unit,
    onCloseDetail: () -> Unit,
    onClose: () -> Unit
) {
    if (selectedId == null) {
        FadeIn("roster") {
            HeroRosterScreen(assets, heroes, gear, onSelect, onClose)
        }
    } else {
        FadeIn(selectedId) {
            HeroDetailScreen(
                assets, detail?.takeIf { it.id.value == selectedId }, heroes.orEmpty(), gear,
                actions, onCloseDetail
            )
        }
    }
}
