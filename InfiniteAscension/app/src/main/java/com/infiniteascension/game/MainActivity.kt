package com.infiniteascension.game

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            InfiniteAscensionTheme {
                InfiniteAscensionApp()
            }
        }
    }
}

@Composable
private fun InfiniteAscensionTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Color(0xFFA78BFA),
            background = Color(0xFF101018),
            surface = Color(0xFF1A1A27),
            onBackground = Color(0xFFF4F1FF),
            onSurface = Color(0xFFF4F1FF)
        ),
        content = content
    )
}

@Composable
private fun InfiniteAscensionApp() {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "INFINITE",
                color = Color(0xFFA78BFA),
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 5.sp
            )
            Text(
                text = "ASCENSION",
                color = Color(0xFFF4F1FF),
                fontSize = 34.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 2.sp,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(28.dp))
            Box(
                modifier = Modifier
                    .width(72.dp)
                    .height(3.dp)
                    .background(Color(0xFFA78BFA), RoundedCornerShape(50))
            )
            Spacer(Modifier.height(28.dp))
            Text(
                text = "THE ASCENSION BEGINS",
                color = Color(0xFFC7C2D8),
                fontSize = 13.sp,
                letterSpacing = 2.sp
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = "M01 · PROJECT FOUNDATION",
                color = Color(0xFF858096),
                fontSize = 11.sp,
                letterSpacing = 1.5.sp
            )
        }
    }
}
