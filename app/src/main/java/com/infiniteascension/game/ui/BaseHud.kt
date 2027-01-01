package com.infiniteascension.game.ui

import com.infiniteascension.core.domain.hero.Hero
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.infiniteascension.core.domain.base.Room
import com.infiniteascension.core.domain.base.RoomStatus
import com.infiniteascension.core.domain.base.RoomType
import com.infiniteascension.core.domain.progression.FacilityUnlocks
import com.infiniteascension.core.domain.progression.ProgressSnapshot
import com.infiniteascension.core.domain.progression.UnlockRequirement
import com.infiniteascension.core.domain.resource.ResourceType
import com.infiniteascension.core.domain.resource.ResourceWallet
import com.infiniteascension.game.world.HudRegions
import com.infiniteascension.game.world.WorldAssets
import java.text.NumberFormat
import java.util.Locale

internal val Background = Color(0xFF101018)
internal val Panel = Color(0xFF1A1B28)
internal val Accent = Color(0xFFA78BFA)
internal val PrimaryText = Color(0xFFF4F1FF)
private val HudPanel = Color(0xE01A1B28)
internal val PanelRaised = Color(0xFF242637)
internal val Muted = Color(0xFFAAA8BC)
private val Active = Color(0xFF8BD8BF)

/**
 * HUD, navigation and information panels only; the world itself is a native view, which
 * also owns the joystick in the bottom-left corner. Edge sizes are kept small so they stay
 * outside the buildings in the safe area, and every widget reports itself to [regions].
 */
@Composable
fun BaseHud(
    wallet: ResourceWallet,
    rooms: List<Room>,
    selected: RoomType?,
    panelOnLeft: Boolean,
    masterOpen: Boolean,
    heroes: List<Hero>?,
    regions: HudRegions,
    onNavigate: (String) -> Unit,
    onToggleMaster: () -> Unit,
    onClosePanels: () -> Unit,
    assets: WorldAssets?,
    progress: ProgressSnapshot,
    activeExpeditions: Int,
    devRoomsOpen: Boolean? = null,
    onToggleDevRooms: () -> Unit = {}
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.displayCutout)
            .padding(4.dp)
    ) {
        // The rail sits under the title so that it stays above the joystick.
        Column(
            modifier = Modifier.align(Alignment.TopStart),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            TitleBlock(Modifier.hudRegion(regions, "title"))
            NavigationRail(
                "BASE", onNavigate,
                Modifier.width(56.dp).hudRegion(regions, "rail"),
                itemHeight = 40.dp
            )
        }
        Row(
            modifier = Modifier.align(Alignment.TopEnd).hudRegion(regions, "resources"),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            ResourcePill("GOLD", wallet.balanceOf(ResourceType.GOLD), Color(0xFFF0C979))
            ResourcePill("CRYSTAL", wallet.balanceOf(ResourceType.CRYSTAL), Accent)
            ResourcePill("TICKET", wallet.balanceOf(ResourceType.SUMMON_TICKET), Color(0xFF85D7C1))
            ResourcePill("MATERIAL", wallet.balanceOf(ResourceType.MATERIAL), Color(0xFFC4A0FF))
        }
        HudButton(
            "MASTER", masterOpen,
            Modifier.align(Alignment.BottomEnd).hudRegion(regions, "master"), onToggleMaster
        )

        if (selected != null) {
            val side = if (panelOnLeft) {
                // Beside the rail and above the joystick.
                Modifier.align(Alignment.TopStart).padding(start = 62.dp, top = 34.dp)
            } else {
                Modifier.align(Alignment.CenterEnd)
            }
            InfoPanel(side.hudRegion(regions, "room")) {
                RoomInfo(selected, rooms.firstOrNull { it.type == selected }, assets, progress)
                val capacity = rooms.firstOrNull { it.type == selected }?.capacity ?: 0
                OverviewValue("CAPACITY", if (capacity > 0) "$capacity" else "Capacity not configured")
                HudButton("CLOSE", false, Modifier, onClosePanels)
            }
        } else if (masterOpen) {
            InfoPanel(Modifier.align(Alignment.CenterEnd).hudRegion(regions, "overview")) {
                MasterOverview(heroes, progress, activeExpeditions)
                if (devRoomsOpen != null) {
                    HudButton(
                        if (devRoomsOpen) "DEV: ALL ROOMS OPEN" else "DEV: OPEN ALL ROOMS",
                        devRoomsOpen, Modifier, onToggleDevRooms
                    )
                }
                HudButton("CLOSE", false, Modifier, onClosePanels)
            }
        }
    }
}

@Composable
private fun TitleBlock(modifier: Modifier) {
    Surface(modifier = modifier, color = HudPanel, shape = RoundedCornerShape(7.dp)) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)) {
            Text(
                "INFINITE ASCENSION",
                color = PrimaryText,
                fontSize = 11.sp,
                lineHeight = 13.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.sp
            )
            Text("HEADQUARTERS  ·  LV. 01", color = Accent, fontSize = 7.sp, lineHeight = 9.sp)
        }
    }
}

@Composable
private fun ResourcePill(label: String, amount: Long, amountColor: Color) {
    Surface(color = HudPanel, shape = RoundedCornerShape(7.dp)) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(label, color = Muted, fontSize = 8.sp)
            Text(
                NumberFormat.getIntegerInstance(Locale.US).format(amount),
                color = amountColor,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun NavigationRail(
    current: String,
    onNavigate: (String) -> Unit,
    modifier: Modifier,
    itemHeight: Dp = 48.dp
) {
    Surface(modifier = modifier, color = HudPanel, shape = RoundedCornerShape(10.dp)) {
        Column(
            modifier = Modifier.padding(4.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            listOf("BASE", "HERO", "DUNGEON", "GACHA").forEach { tab ->
                NavigationItem(tab, tab == current, itemHeight) { onNavigate(tab) }
            }
        }
    }
}

@Composable
private fun NavigationItem(code: String, active: Boolean, height: Dp, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .clickable(onClick = onClick),
        color = if (active) Color(0xFF39304F) else PanelRaised,
        shape = RoundedCornerShape(7.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                code,
                color = if (active) Accent else Muted,
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

@Composable
internal fun HudButton(label: String, highlighted: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        color = if (highlighted) Color(0xFF39304F) else HudPanel,
        shape = RoundedCornerShape(7.dp)
    ) {
        Text(
            label,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            color = Accent,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun InfoPanel(modifier: Modifier, content: @Composable () -> Unit) {
    Surface(modifier = modifier.width(168.dp), color = HudPanel, shape = RoundedCornerShape(10.dp)) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            content()
        }
    }
}

/** Shown for a building that cannot be entered; open buildings lead to their interior. */
@Composable
private fun RoomInfo(type: RoomType, room: Room?, assets: WorldAssets?, progress: ProgressSnapshot) {
    val subtitle = when (type) {
        RoomType.LOBBY -> "Hero gathering"
        RoomType.TRAINING -> "Improve stats"
        RoomType.SYNTHESIS -> "Combine materials"
        RoomType.BLACKSMITH -> "Equipment"
        RoomType.RECREATION -> "Recovery"
        RoomType.SUMMONING -> "Recruit heroes"
    }
    val status = room?.status
    val locked = status == RoomStatus.LOCKED
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        if (locked && assets != null) PixelIcon(assets, "lock", 14.dp)
        Text(
            when {
                status == null -> "LOADING"
                status == RoomStatus.ACTIVE && type != RoomType.LOBBY -> "UNLOCKED"
                else -> status.name
            },
            color = when {
                locked -> Health
                status == RoomStatus.ACTIVE -> Active
                else -> Muted
            },
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold
        )
    }
    Text(
        FacilityUnlocks.title(type).uppercase(Locale.US),
        color = PrimaryText, fontSize = 13.sp, fontWeight = FontWeight.Black
    )
    Text(subtitle, color = Muted, fontSize = 9.sp)
    if (room != null) {
        Text("LEVEL %02d".format(Locale.US, room.level), color = Accent, fontSize = 9.sp)
    }
    if (locked) UnlockProgress(type, assets, progress)
    Spacer(Modifier.height(2.dp))
    Text(
        when (status) {
            RoomStatus.LOCKED -> "Locked facilities cannot be entered."
            RoomStatus.BUILDING -> "Construction is in progress."
            RoomStatus.DISABLED -> "This building is disabled."
            RoomStatus.ACTIVE, RoomStatus.UPGRADING -> "Tap the building again to enter."
            null -> "Room data is still loading."
        },
        color = Muted,
        fontSize = 8.sp
    )
}

/** What opens a locked facility and how far the player is. */
@Composable
private fun UnlockProgress(type: RoomType, assets: WorldAssets?, progress: ProgressSnapshot) {
    val requirement = FacilityUnlocks.rules[type] ?: return
    val state = FacilityUnlocks.progress(requirement, progress)
    if (assets != null && type == RoomType.TRAINING) {
        MissionArt(assets, "training_locked", Modifier.fillMaxWidth())
    }
    Text("REQUIRES", color = Muted, fontSize = 7.sp)
    Text(
        FacilityUnlocks.describe(requirement),
        color = PrimaryText, fontSize = 10.sp, fontWeight = FontWeight.Bold
    )
    if (requirement != UnlockRequirement.Unannounced) {
        Text("PROGRESS  ${state.current} / ${state.target}", color = Accent, fontSize = 9.sp)
        StatBar(state.current / state.target.toFloat(), Accent, Modifier.fillMaxWidth())
        if (!state.reachable) {
            Text("Arrives in a later update.", color = Muted, fontSize = 8.sp)
        }
    }
}

@Composable
private fun MasterOverview(heroes: List<Hero>?, progress: ProgressSnapshot, activeExpeditions: Int) {
    val summary = heroes?.let(::summarize)
    Text("MASTER", color = Muted, fontSize = 8.sp)
    Text("ASCENDANT", color = PrimaryText, fontSize = 13.sp, fontWeight = FontWeight.Black)
    Text("LEVEL: not available", color = Accent, fontSize = 9.sp, fontWeight = FontWeight.Bold)
    listOf(
        "ROSTER" to summary?.total, "LIVING" to summary?.living, "AVAILABLE" to summary?.available,
        "TRAINING" to summary?.training, "RESTING" to summary?.resting, "INJURED" to summary?.injured,
        "CRITICAL" to summary?.critical, "ON EXPEDITION" to summary?.expedition, "DEAD" to summary?.dead
    ).forEach { (label, count) -> OverviewValue(label, count?.toString() ?: "…") }
    OverviewValue("ACTIVE EXPEDITIONS", "$activeExpeditions")
    OverviewValue("FLOORS CLEARED", "${progress.clearedFloors.size}")
    OverviewValue("BASE RATING", "UNRANKED")
    Text("NEXT OBJECTIVE", color = Accent, fontSize = 8.sp, fontWeight = FontWeight.Bold)
    Text(
        if (1 in progress.clearedFloors) "Visit the Training Room you opened."
        else "Enter the Lobby and take Floor 01 at the reception desk.",
        color = PrimaryText, fontSize = 9.sp
    )
    Text("PROJECT FOUNDATION  ·  GAMEPLAY SYSTEMS UNDER CONSTRUCTION", color = Muted, fontSize = 7.sp)
}

@Composable
private fun OverviewValue(label: String, value: String) {
    Column {
        Text(label, color = Muted, fontSize = 7.sp)
        Text(value, color = PrimaryText, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
    }
}
