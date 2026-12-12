package app.tochka

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.*
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*

class MainActivity : ComponentActivity() {
    private val player by viewModels<Player>()

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        enableEdgeToEdge(
            SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        val permission = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO
        else Manifest.permission.READ_EXTERNAL_STORAGE
        setContent {
            MaterialTheme(darkColorScheme(background = Color.Black, onBackground = Color.White)) {
                var open by remember { mutableStateOf(false) }
                val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
                    if (it) player.load()
                }
                LaunchedEffect(Unit) { ask.launch(permission) }
                LaunchedEffect(Unit) { while (true) { withFrameNanos { }; player.tick() } }
                Surface(color = Color.Black, contentColor = Color.White) {
                    Box(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 24.dp)) {
                        if (open) {
                            BackHandler { open = false }
                            Now(player) { open = false }
                        } else Library(player, { ask.launch(permission) }) { open = true }
                    }
                }
            }
        }
    }
}

@Composable
private fun Round(icon: ImageVector, label: String, big: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier.size(if (big) 80.dp else 56.dp).clip(CircleShape)
            .background(if (big) Color.White else Color(0xFF151515)).clickable(onClick = onClick),
        Alignment.Center
    ) { Icon(icon, label, Modifier.size(if (big) 40.dp else 28.dp), if (big) Color.Black else Color.White) }
}

@Composable
private fun Names(t: Track, modifier: Modifier = Modifier, size: Int = 17) {
    Column(modifier) {
        Text(t.title, fontSize = size.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(t.artist, fontSize = 14.sp, color = Color(0xFF8A8A8A), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun Library(p: Player, retry: () -> Unit, open: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Text("Музыка", Modifier.padding(top = 24.dp, bottom = 16.dp), fontSize = 40.sp, fontWeight = FontWeight.Bold)
        if (p.tracks.isEmpty()) {
            Text("Здесь появятся треки из\u00a0памяти телефона.", color = Color(0xFF8A8A8A))
            TextButton(retry) { Text("Разрешить доступ", color = Color.White) }
        }
        LazyColumn(Modifier.weight(1f)) {
            itemsIndexed(p.tracks) { i, t ->
                Row(
                    Modifier.fillMaxWidth().clickable { p.play(i); open() }.padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Names(t, Modifier.weight(1f))
                    if (i == p.index) Box(Modifier.size(8.dp).background(Color.White, CircleShape))
                }
            }
        }
        p.current?.let { t ->
            Row(
                Modifier.padding(vertical = 12.dp).clip(RoundedCornerShape(28.dp)).background(Color(0xFF151515))
                    .clickable(onClick = open).padding(start = 20.dp, top = 8.dp, end = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Names(t, Modifier.weight(1f), 15)
                Round(if (p.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Пауза или пуск") { p.toggle() }
            }
        }
    }
}

@Composable
private fun Now(p: Player, close: () -> Unit) {
    val t = p.current ?: return
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().padding(top = 8.dp)) { Round(Icons.Rounded.KeyboardArrowDown, "К\u00a0списку", onClick = close) }
        Spacer(Modifier.weight(1f))
        DotDisc(p, Modifier.fillMaxWidth())
        Spacer(Modifier.weight(1f))
        DotTime(p.position)
        Spacer(Modifier.height(24.dp))
        Text(t.title, fontSize = 24.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 2)
        Text(t.artist, color = Color(0xFF8A8A8A), textAlign = TextAlign.Center, maxLines = 1)
        Row(
            Modifier.padding(vertical = 32.dp),
            horizontalArrangement = Arrangement.spacedBy(28.dp), verticalAlignment = Alignment.CenterVertically
        ) {
            Round(Icons.Rounded.SkipPrevious, "Предыдущий") { p.play(p.index - 1) }
            Round(if (p.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Пауза или пуск", true) { p.toggle() }
            Round(Icons.Rounded.SkipNext, "Следующий") { p.play(p.index + 1) }
        }
    }
}
