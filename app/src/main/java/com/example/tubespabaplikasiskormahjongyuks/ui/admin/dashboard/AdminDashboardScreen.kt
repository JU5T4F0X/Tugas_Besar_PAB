package com.example.tubespabaplikasiskormahjongyuks.ui.admin.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.tubespabaplikasiskormahjongyuks.ui.theme.Gold
import com.example.tubespabaplikasiskormahjongyuks.ui.theme.GoldDeep
import com.example.tubespabaplikasiskormahjongyuks.ui.theme.GoldMist
import com.example.tubespabaplikasiskormahjongyuks.ui.theme.InkDark
import com.example.tubespabaplikasiskormahjongyuks.ui.theme.InkMuted
import com.example.tubespabaplikasiskormahjongyuks.ui.theme.Jade
import com.example.tubespabaplikasiskormahjongyuks.ui.theme.JadeDeep
import com.example.tubespabaplikasiskormahjongyuks.ui.theme.JadeLight
import com.example.tubespabaplikasiskormahjongyuks.ui.theme.JadeMist
import com.example.tubespabaplikasiskormahjongyuks.ui.theme.LineSoft
import com.example.tubespabaplikasiskormahjongyuks.ui.theme.PureWhite
import com.example.tubespabaplikasiskormahjongyuks.ui.theme.TubesPABAplikasiSkorMahjongyuksTheme

// Data contoh untuk tampilan saja. Nanti diganti data dari REST API.
private data class StatItem(val label: String, val value: String, val hint: String)
private data class EventItem(
    val title: String,
    val date: String,
    val location: String,
    val status: String,
    val players: Int,
)
private data class ScoreItem(val winner: String, val detail: String, val points: String)

private val stats = listOf(
    StatItem("Event aktif", "3", "1 berlangsung"),
    StatItem("Total pemain", "48", "12 meja"),
    StatItem("Ronde hari ini", "27", "+6 dari kemarin"),
)

private val events = listOf(
    EventItem("Turnamen Akhir Tahun", "14 Des 2026", "Mahjongyuks Lounge", "Berlangsung", 16),
    EventItem("Friendly Match Malam Minggu", "19 Des 2026", "Cafe Jade, Bandung", "Akan datang", 12),
    EventItem("Liga Bulanan Januari", "9 Jan 2027", "Mahjongyuks Lounge", "Akan datang", 20),
)

private val recentScores = listOf(
    ScoreItem("Budi Santoso", "Zimo · 5 Fan · Meja 2", "+96"),
    ScoreItem("Lina Wijaya", "Discard · 3 Fan · Meja 1", "+16"),
    ScoreItem("Rendra Putra", "Zimo · 8 Fan · Meja 4", "+256"),
    ScoreItem("Maya Kusuma", "Discard · 4 Fan · Meja 3", "+32"),
)

private data class NavEntry(val label: String, val icon: ImageVector)

private val navEntries = listOf(
    NavEntry("Beranda", Icons.Filled.Home),
    NavEntry("Event", Icons.Filled.DateRange),
    NavEntry("Pemain", Icons.Filled.Person),
    NavEntry("Skor", Icons.Filled.Star),
    NavEntry("Profil", Icons.Filled.AccountCircle),
)

@Composable
fun AdminDashboardScreen(
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedTab by remember { mutableIntStateOf(0) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(containerColor = PureWhite) {
                navEntries.forEachIndexed { index, entry ->
                    NavigationBarItem(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        icon = { Icon(entry.icon, contentDescription = entry.label) },
                        label = { Text(entry.label, style = MaterialTheme.typography.labelSmall) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = JadeDeep,
                            selectedTextColor = JadeDeep,
                            indicatorColor = GoldMist,
                            unselectedIconColor = InkMuted,
                            unselectedTextColor = InkMuted,
                        ),
                    )
                }
            }
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            item { DashboardHeader(onLogout = onLogout) }
            item { StatsRow() }
            item { QuickActions() }
            item {
                SectionTitle("Event terdekat", action = "Lihat semua")
                Spacer(Modifier.height(12.dp))
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    events.forEach { EventCard(it) }
                }
            }
            item {
                SectionTitle("Skor terbaru", action = "Riwayat")
                Spacer(Modifier.height(12.dp))
                Card(
                    modifier = Modifier
                        .padding(horizontal = 20.dp)
                        .fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.dp, LineSoft),
                ) {
                    recentScores.forEachIndexed { index, item ->
                        ScoreRow(item)
                        if (index != recentScores.lastIndex) {
                            Box(
                                Modifier
                                    .padding(horizontal = 16.dp)
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(LineSoft)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardHeader(onLogout: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.linearGradient(listOf(JadeDeep, Jade, JadeLight)),
                RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp),
            )
    ) {
        Column(
            modifier = Modifier
                .padding(start = 20.dp, end = 8.dp, top = 56.dp, bottom = 28.dp)
                .fillMaxWidth()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Selamat datang kembali",
                        style = MaterialTheme.typography.bodyMedium,
                        color = PureWhite.copy(alpha = 0.8f),
                    )
                    Text(
                        text = "Admin Mahjongyuks",
                        style = MaterialTheme.typography.headlineMedium,
                        color = PureWhite,
                    )
                }
                IconButton(onClick = onLogout) {
                    Icon(
                        Icons.Filled.ExitToApp,
                        contentDescription = "Keluar",
                        tint = PureWhite,
                    )
                }
            }
            Spacer(Modifier.height(18.dp))
            Surface(
                shape = RoundedCornerShape(50),
                color = Gold.copy(alpha = 0.18f),
                border = BorderStroke(1.dp, Gold),
            ) {
                Text(
                    text = "Event berlangsung: Turnamen Akhir Tahun",
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.labelLarge,
                    color = GoldMist,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun StatsRow() {
    Row(
        modifier = Modifier
            .padding(horizontal = 20.dp)
            .fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        stats.forEachIndexed { index, stat ->
            val accent = if (index == 0) Gold else Jade
            Card(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = PureWhite),
                border = BorderStroke(1.dp, LineSoft),
            ) {
                Column(Modifier.padding(14.dp)) {
                    Box(
                        Modifier
                            .width(24.dp)
                            .height(3.dp)
                            .background(accent, CircleShape)
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = stat.value,
                        style = MaterialTheme.typography.headlineMedium,
                        color = InkDark,
                    )
                    Text(
                        text = stat.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = InkDark,
                    )
                    Text(
                        text = stat.hint,
                        style = MaterialTheme.typography.labelSmall,
                        color = InkMuted,
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickActions() {
    Column {
        SectionTitle("Aksi cepat")
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier
                .padding(horizontal = 20.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ActionButton(
                label = "Buat event",
                icon = Icons.Filled.Add,
                container = Jade,
                content = PureWhite,
                modifier = Modifier.weight(1f),
            )
            ActionButton(
                label = "Tambah pemain",
                icon = Icons.Filled.Person,
                container = GoldMist,
                content = GoldDeep,
                modifier = Modifier.weight(1f),
            )
            ActionButton(
                label = "Input skor",
                icon = Icons.Filled.Star,
                container = JadeMist,
                content = JadeDeep,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun ActionButton(
    label: String,
    icon: ImageVector,
    container: Color,
    content: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.clickable { /* TODO: navigasi saat fitur dibuat */ },
        shape = RoundedCornerShape(18.dp),
        color = container,
    ) {
        Column(
            modifier = Modifier
                .padding(vertical = 16.dp, horizontal = 8.dp)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(26.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = content,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SectionTitle(title: String, action: String? = null) {
    Row(
        modifier = Modifier
            .padding(horizontal = 20.dp)
            .fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = InkDark,
            modifier = Modifier.weight(1f),
        )
        if (action != null) {
            Text(
                text = action,
                style = MaterialTheme.typography.labelLarge,
                color = Jade,
            )
        }
    }
}

@Composable
private fun EventCard(event: EventItem) {
    val live = event.status == "Berlangsung"
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        border = BorderStroke(1.dp, if (live) Gold else LineSoft),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = event.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = InkDark,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.DateRange, null, tint = InkMuted, modifier = Modifier.size(15.dp))
                    Text(
                        text = "  ${event.date}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkMuted,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.LocationOn, null, tint = InkMuted, modifier = Modifier.size(15.dp))
                    Text(
                        text = "  ${event.location}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (live) GoldMist else JadeMist,
                ) {
                    Text(
                        text = event.status,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (live) GoldDeep else JadeDeep,
                    )
                }
                Text(
                    text = "${event.players} pemain",
                    style = MaterialTheme.typography.labelSmall,
                    color = InkMuted,
                )
            }
        }
    }
}

@Composable
private fun ScoreRow(item: ScoreItem) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .background(JadeMist, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = item.winner.first().toString(),
                style = MaterialTheme.typography.titleMedium,
                color = JadeDeep,
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(item.winner, style = MaterialTheme.typography.titleMedium, color = InkDark)
            Text(item.detail, style = MaterialTheme.typography.bodyMedium, color = InkMuted)
        }
        Text(
            text = item.points,
            style = MaterialTheme.typography.titleLarge,
            color = GoldDeep,
        )
    }
}

@Preview(showSystemUi = true)
@Composable
private fun AdminDashboardPreview() {
    TubesPABAplikasiSkorMahjongyuksTheme {
        AdminDashboardScreen(onLogout = {})
    }
}
