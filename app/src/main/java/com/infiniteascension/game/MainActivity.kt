package com.infiniteascension.game

import android.os.Bundle
import android.os.Build
import android.view.WindowManager
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.infiniteascension.core.application.repository.BaseRepository
import com.infiniteascension.core.application.repository.ResourceRepository
import com.infiniteascension.core.domain.base.Room
import com.infiniteascension.core.domain.base.RoomId
import com.infiniteascension.core.domain.base.RoomStatus
import com.infiniteascension.core.domain.base.RoomType
import com.infiniteascension.core.domain.resource.ResourceType
import com.infiniteascension.core.domain.resource.ResourceWallet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.NumberFormat
import java.util.Locale

private val Background = Color(0xFF101018)
private val Panel = Color(0xFF1A1B28)
private val PanelRaised = Color(0xFF242637)
private val Accent = Color(0xFFA78BFA)
private val Muted = Color(0xFFAAA8BC)
private val PrimaryText = Color(0xFFF4F1FF)

class MainActivity : ComponentActivity() {
    private fun applyImmersiveFullscreen() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        WindowInsetsControllerCompat(window, window.decorView).apply {
            systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyImmersiveFullscreen()
        val game = application as InfiniteAscensionApplication
        setContent {
            InfiniteAscensionTheme {
                InfiniteAscensionApp(
                    resourceRepository = game.resourceRepository,
                    baseRepository = game.baseRepository
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        applyImmersiveFullscreen()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) applyImmersiveFullscreen()
    }
}

@Composable
private fun InfiniteAscensionTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Accent,
            background = Background,
            surface = Panel,
            onBackground = PrimaryText,
            onSurface = PrimaryText
        ),
        content = content
    )
}

@Composable
private fun InfiniteAscensionApp(
    resourceRepository: ResourceRepository,
    baseRepository: BaseRepository
) {
    val wallet by resourceRepository.observeWallet().collectAsState(initial = ResourceWallet.EMPTY)
    val rooms by baseRepository.observeRooms().collectAsState(initial = emptyList())

    // Development starter save. The economy values remain provisional until game balancing is approved.
    LaunchedEffect(resourceRepository, baseRepository) {
        withContext(Dispatchers.IO) {
            if (resourceRepository.isEmpty()) {
                resourceRepository.save(
                    ResourceWallet.of(
                        mapOf(
                            ResourceType.GOLD to 12_500L,
                            ResourceType.CRYSTAL to 250L,
                            ResourceType.SUMMON_TICKET to 3L
                        )
                    )
                )
            }
            if (baseRepository.count() == 0) {
                baseRepository.saveAll(
                    RoomType.entries.map { type ->
                        Room(
                            id = RoomId("room-${type.name.lowercase(Locale.ROOT)}"),
                            type = type,
                            level = 1,
                            capacity = 0,
                            status = if (type == RoomType.LOBBY) RoomStatus.ACTIVE else RoomStatus.LOCKED,
                            occupantCount = 0
                        )
                    }
                )
            }
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.displayCutout)
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            TopStatusBar(wallet)
            Spacer(modifier = Modifier.height(9.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                NavigationRail(
                    modifier = Modifier
                        .width(66.dp)
                        .fillMaxHeight()
                )
                BaseWorldPanel(
                    rooms = rooms,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
                MasterOverviewPanel(
                    modifier = Modifier
                        .widthIn(min = 158.dp, max = 190.dp)
                        .fillMaxHeight()
                )
            }
        }
    }
}

@Composable
private fun TopStatusBar(wallet: ResourceWallet) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(38.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(verticalArrangement = Arrangement.Center) {
            Text(
                text = "INFINITE ASCENSION",
                color = PrimaryText,
                fontSize = 15.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.3.sp
            )
            Text(
                text = "THE ASCENSION BEGINS",
                color = Muted,
                fontSize = 8.sp,
                letterSpacing = 1.8.sp
            )
        }
        Spacer(modifier = Modifier.weight(1f))
        ResourcePill(label = "GOLD", amount = formatResource(wallet.balanceOf(ResourceType.GOLD)), amountColor = Color(0xFFF0C979))
        Spacer(modifier = Modifier.width(7.dp))
        ResourcePill(label = "CRYSTAL", amount = formatResource(wallet.balanceOf(ResourceType.CRYSTAL)), amountColor = Accent)
        Spacer(modifier = Modifier.width(7.dp))
        ResourcePill(label = "TICKET", amount = formatResource(wallet.balanceOf(ResourceType.SUMMON_TICKET)), amountColor = Color(0xFF85D7C1))
    }
}

@Composable
private fun ResourcePill(
    label: String,
    amount: String,
    amountColor: Color
) {
    Surface(
        color = Panel,
        shape = RoundedCornerShape(8.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = label,
                color = Muted,
                fontSize = 8.sp,
                letterSpacing = 0.8.sp
            )
            Text(
                text = amount,
                color = amountColor,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun NavigationRail(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = Panel,
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            NavigationItem(code = "BASE", selected = true)
            NavigationItem(code = "HERO")
            NavigationItem(code = "DNG")
            NavigationItem(code = "GACHA")
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = "M01",
                color = Muted,
                fontSize = 9.sp,
                letterSpacing = 1.sp
            )
        }
    }
}

@Composable
private fun NavigationItem(
    code: String,
    selected: Boolean = false
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(43.dp),
        color = if (selected) Color(0xFF39304F) else PanelRaised,
        shape = RoundedCornerShape(8.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = code,
                color = if (selected) Accent else Muted,
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.4.sp,
                maxLines = 1,
                overflow = TextOverflow.Clip
            )
        }
    }
}

@Composable
private fun BaseWorldPanel(rooms: List<Room>, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = Panel,
        shape = RoundedCornerShape(12.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            BaseGridBackground(modifier = Modifier.fillMaxSize())
            val roomStatus = rooms.associate { it.type to it.status.name }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "BASE OVERVIEW",
                        color = PrimaryText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = "HEADQUARTERS  ·  LV. 01",
                        color = Accent,
                        fontSize = 8.sp,
                        letterSpacing = 0.7.sp
                    )
                }
                Spacer(modifier = Modifier.height(9.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RoomTile("LOBBY", "Hero gathering", roomStatus[RoomType.LOBBY] ?: "LOADING", Modifier.weight(1f))
                        RoomTile("TRAINING", "Improve stats", roomStatus[RoomType.TRAINING] ?: "LOADING", Modifier.weight(1f))
                        RoomTile("SYNTHESIS", "Combine materials", roomStatus[RoomType.SYNTHESIS] ?: "LOADING", Modifier.weight(1f))
                    }
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RoomTile("BLACKSMITH", "Equipment", roomStatus[RoomType.BLACKSMITH] ?: "LOADING", Modifier.weight(1f))
                        RoomTile("RECREATION", "Recovery", roomStatus[RoomType.RECREATION] ?: "LOADING", Modifier.weight(1f))
                        RoomTile("SUMMONING", "Recruit heroes", roomStatus[RoomType.SUMMONING] ?: "LOADING", Modifier.weight(1f))
                    }
                }
                Spacer(modifier = Modifier.height(7.dp))
                Text(
                    text = "PROJECT FOUNDATION  ·  GAMEPLAY SYSTEMS UNDER CONSTRUCTION",
                    color = Color(0xFF77758B),
                    fontSize = 7.sp,
                    letterSpacing = 0.8.sp
                )
            }
        }
    }
}

@Composable
private fun BaseGridBackground(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        drawRect(color = Color(0xFF202332))
        val step = 28.dp.toPx()
        var x = 0f
        while (x <= size.width) {
            drawLine(
                color = Color(0x142E3450),
                start = Offset(x, 0f),
                end = Offset(x, size.height),
                strokeWidth = 1.dp.toPx()
            )
            x += step
        }
        var y = 0f
        while (y <= size.height) {
            drawLine(
                color = Color(0x142E3450),
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 1.dp.toPx()
            )
            y += step
        }
        drawRoundRect(
            color = Color(0x1FA78BFA),
            topLeft = Offset(size.width * 0.34f, size.height * 0.28f),
            size = Size(size.width * 0.32f, size.height * 0.44f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(16.dp.toPx()),
            style = Stroke(width = 1.2.dp.toPx())
        )
        drawCircle(
            color = Color(0x55A78BFA),
            radius = 4.dp.toPx(),
            center = Offset(size.width * 0.5f, size.height * 0.5f)
        )
    }
}

@Composable
private fun RoomTile(
    title: String,
    subtitle: String,
    status: String,
    modifier: Modifier = Modifier
) {
    val isActive = status == "ACTIVE"
    Surface(
        modifier = modifier.fillMaxHeight(),
        color = if (isActive) Color(0xE52D2940) else Color(0xD91D202D),
        shape = RoundedCornerShape(9.dp),
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 9.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = status,
                color = if (isActive) Color(0xFF8BD8BF) else Color(0xFF858397),
                fontSize = 7.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = title,
                color = PrimaryText,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                color = Muted,
                fontSize = 8.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MasterOverviewPanel(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = Panel,
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(11.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Text(
                text = "MASTER",
                color = Muted,
                fontSize = 8.sp,
                letterSpacing = 1.3.sp
            )
            Text(
                text = "ASCENDANT",
                color = PrimaryText,
                fontSize = 13.sp,
                fontWeight = FontWeight.Black
            )
            Text(
                text = "LEVEL 01",
                color = Accent,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(1.dp))
            OverviewValue(label = "HEROES", value = "0 / 20")
            OverviewValue(label = "EXPEDITIONS", value = "0 ACTIVE")
            OverviewValue(label = "BASE RATING", value = "UNRANKED")
            Spacer(modifier = Modifier.weight(1f))
            Surface(
                color = Color(0xFF302942),
                shape = RoundedCornerShape(8.dp)
            ) {
                Column(modifier = Modifier.padding(9.dp)) {
                    Text(
                        text = "NEXT OBJECTIVE",
                        color = Accent,
                        fontSize = 7.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Establish your guild base.",
                        color = PrimaryText,
                        fontSize = 9.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun OverviewValue(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            color = Muted,
            fontSize = 7.sp,
            letterSpacing = 0.5.sp
        )
        Text(
            text = value,
            color = PrimaryText,
            fontSize = 9.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}


private fun formatResource(amount: Long): String =
    NumberFormat.getIntegerInstance(Locale.US).format(amount)
