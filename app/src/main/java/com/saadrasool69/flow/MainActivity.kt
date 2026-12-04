package com.saadrasool69.flow

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Screen = Color(0xFF101010)
private val SurfaceDark = Color(0xFF202020)
private val Accent = Color(0xFFFF334F)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { FlowApp() }
    }
}

@Composable
private fun FlowApp() {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Home", "Subs", "Music", "Live")
    MaterialTheme {
        Surface(modifier = Modifier.fillMaxSize(), color = Screen, contentColor = Color.White) {
            Column(Modifier.fillMaxSize()) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("FLOW", fontSize = 23.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.6).sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                        Icon(Icons.Default.NotificationsNone, contentDescription = "Notifications")
                        Icon(Icons.Default.Search, contentDescription = "Search")
                    }
                }
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    tabs.forEachIndexed { index, tab ->
                        val active = selectedTab == index
                        Text(
                            tab,
                            modifier = Modifier
                                .background(if (active) Color(0xFF493238) else Color.Transparent, RoundedCornerShape(50))
                                .clickable { selectedTab = index }
                                .padding(horizontal = 16.dp, vertical = 9.dp),
                            color = if (active) Color.White else Color.LightGray,
                            fontSize = 14.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                when (selectedTab) {
                    0 -> HomePrototype()
                    1 -> EmptySection("Your subscriptions will appear here")
                    2 -> EmptySection("Your music mixes will appear here")
                    else -> EmptySection("Live streams will appear here")
                }
            }
        }
    }
}

@Composable
private fun HomePrototype() {
    val shorts = listOf(
        "How we're cleaning up space",
        "The house that broke architecture",
        "A new map of the Milky Way",
        "A look at the future"
    )
    Column(Modifier.fillMaxSize()) {
        Text("Shorts", modifier = Modifier.fillMaxWidth().background(SurfaceDark).padding(16.dp), fontSize = 20.sp, fontWeight = FontWeight.Bold)
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(2.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            items(shorts) { title ->
                Column(
                    Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .background(Color(0xFF292929), RoundedCornerShape(4.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.Bottom
                ) {
                    Text("DEMO PREVIEW", color = Accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text(title, fontWeight = FontWeight.Medium, fontSize = 14.sp)
                }
            }
        }
    }
}

@Composable
private fun EmptySection(message: String) {
    Column(
        Modifier.fillMaxSize().padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(message, color = Color.LightGray)
    }
}
