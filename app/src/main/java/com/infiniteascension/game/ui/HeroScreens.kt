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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.infiniteascension.core.application.usecase.RecoverHeroesUseCase
import com.infiniteascension.core.common.HeroId
import com.infiniteascension.core.domain.equipment.EquipmentSlot
import com.infiniteascension.core.domain.equipment.OwnedEquipment
import com.infiniteascension.core.domain.equipment.effectiveStats
import com.infiniteascension.core.domain.hero.Hero
import com.infiniteascension.core.domain.hero.HeroActivityState
import com.infiniteascension.core.domain.hero.HeroLifeState
import com.infiniteascension.core.domain.hero.HeroLocation
import com.infiniteascension.core.domain.hero.HeroStatus
import com.infiniteascension.core.domain.hero.LevelCurve
import com.infiniteascension.core.domain.hero.status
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
    val destinations: List<HeroLocation> = emptyList()
) {
    fun statusOf(hero: Hero): HeroStatus = hero.status(hero.id in recoveries)
}

/**
 * The current time, refreshed while somebody is resting; [onTick] lets finished rests be
 * applied. Does nothing otherwise.
 */
@Composable
internal fun recoveryClock(resting: Boolean, onTick: () -> Unit): Long {
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    val tick by rememberUpdatedState(onTick)
    LaunchedEffect(resting) {
        while (resting) {
            now = System.currentTimeMillis()
            tick()
            delay(500)
        }
    }
    return now
}

/** Every Hero with its attributes, equipment and status. [heroes] is null while loading. */
@Composable
fun HeroRosterScreen(
    assets: WorldAssets,
    heroes: List<Hero>?,
    gear: HeroGear,
    onSelect: (String) -> Unit,
    onTick: () -> Unit,
    onBack: () -> Unit
) {
    recoveryClock(gear.recoveries.isNotEmpty(), onTick)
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
    val stats = effectiveStats(hero.stats, hero.id, gear.inventory)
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
    gear: HeroGear,
    onEquip: (itemId: String, heroId: String) -> Unit,
    onUnequip: (itemId: String) -> Unit,
    onRest: (heroId: String) -> Unit,
    onTick: () -> Unit,
    onMove: (heroId: String, destination: HeroLocation) -> Unit,
    onBack: () -> Unit
) {
    val now = recoveryClock(hero != null && hero.id in gear.recoveries, onTick)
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
                Attributes(assets, hero, gear, now, onRest)
                Whereabouts(hero, gear.destinations, onMove)
                Biography(hero)
            }
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Equipment(assets, hero, gear, onEquip, onUnequip)
            }
        }
    }
}

@Composable
private fun Attributes(
    assets: WorldAssets,
    hero: Hero,
    gear: HeroGear,
    now: Long,
    onRest: (String) -> Unit
) {
    val status = gear.statusOf(hero)
    val stats = effectiveStats(hero.stats, hero.id, gear.inventory)
    val bonus = stats - hero.stats
    fun withBonus(total: Int, extra: Int) = if (extra == 0) "$total" else "$total (+$extra)"

    GameCard(Modifier.fillMaxWidth()) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            HeroPortrait(assets, 72.dp)
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(hero.identity.name, color = PrimaryText, fontSize = 18.sp, fontWeight = FontWeight.Black)
                Text("${hero.identity.rarity} ${hero.identity.classType}", color = Accent, fontSize = 11.sp)
                Text("Level ${hero.progression.level}", color = PrimaryText, fontSize = 12.sp)
                StatusChip(status)
            }
        }
        StatLine(assets, "hp", "HP", "${hero.condition.currentHp} / ${hero.condition.maxHp}")
        StatBar(hero.condition.currentHp / hero.condition.maxHp.toFloat(), Health, Modifier.fillMaxWidth())
        StatLine(assets, "exp", "EXP", experienceText(hero))
        val next = LevelCurve.experienceToNext(hero.progression.level)
        StatBar(
            if (next == 0L) 1f else hero.progression.experience / next.toFloat(),
            Accent, Modifier.fillMaxWidth()
        )
        StatLine(assets, "attack", "Attack", withBonus(stats.attack, bonus.attack))
        StatLine(assets, "defense", "Defense", withBonus(stats.defense, bonus.defense))
        StatLine(assets, "speed", "Speed", withBonus(stats.speed, bonus.speed))

        if (status == HeroStatus.INJURED) {
            Text("Injured heroes cannot join an expedition until they have rested.", color = Muted, fontSize = 10.sp)
            GameButton(
                "REST (${RecoverHeroesUseCase.REST_MILLIS / 1000}s)",
                Modifier.fillMaxWidth()
            ) { onRest(hero.id.value) }
        }
        val readyAt = gear.recoveries[hero.id]
        if (readyAt != null) {
            val left = ((readyAt - now).coerceAtLeast(0) + 999) / 1000
            Text("Recovering: $left s left", color = Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            StatBar(
                1f - (readyAt - now) / RecoverHeroesUseCase.REST_MILLIS.toFloat(),
                Gold, Modifier.fillMaxWidth()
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

/** Where the Hero is, and where an idle Hero can be sent. */
@Composable
private fun Whereabouts(
    hero: Hero,
    destinations: List<HeroLocation>,
    onMove: (heroId: String, destination: HeroLocation) -> Unit
) {
    GameCard(Modifier.fillMaxWidth()) {
        Text("LOCATION", color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Black)
        Text(locationLabel(hero.location), color = PrimaryText, fontSize = 12.sp)
        if (hero.activityState == HeroActivityState.AVAILABLE) {
            destinations.filter { it != hero.location }.forEach { destination ->
                GameButton(
                    "MOVE TO ${locationLabel(destination).uppercase(Locale.US)}",
                    Modifier.fillMaxWidth()
                ) { onMove(hero.id.value, destination) }
            }
        }
    }
}

@Composable
private fun Biography(hero: Hero) {
    val skills = hero.progression.skillLevels.entries.joinToString { "${it.key.value} Lv ${it.value}" }
    GameCard(Modifier.fillMaxWidth()) {
        listOf(
            "Fatigue / Stress" to "${hero.condition.fatigue} / ${hero.condition.stress}",
            "Loyalty" to "${hero.condition.loyalty}",
            "Personality" to hero.identity.personalityTraits.joinToString().ifEmpty { "None" },
            "Skills" to skills.ifEmpty { "Power Strike, Guard (battle commands)" }
        ).forEach { (label, value) ->
            Text(label, color = Muted, fontSize = 10.sp)
            Text(value, color = PrimaryText, fontSize = 12.sp)
        }
    }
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
    val tick: () -> Unit,
    val move: (heroId: String, destination: HeroLocation) -> Unit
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
            HeroRosterScreen(assets, heroes, gear, onSelect, actions.tick, onClose)
        }
    } else {
        FadeIn(selectedId) {
            HeroDetailScreen(
                assets, detail?.takeIf { it.id.value == selectedId }, gear,
                actions.equip, actions.unequip, actions.rest, actions.tick, actions.move, onCloseDetail
            )
        }
    }
}
