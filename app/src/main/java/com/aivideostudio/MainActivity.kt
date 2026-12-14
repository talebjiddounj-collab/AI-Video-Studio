package com.aivideostudio

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { StudioScreen() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StudioScreen() {
    val context = androidx.compose.ui.platform.LocalContext.current
    var videoUri by remember { mutableStateOf<Uri?>(null) }
    var status by remember { mutableStateOf("ابدأ مشروعك باستيراد فيديو أو تصوير مقطع جديد") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            videoUri = uri
            status = "تم اختيار الفيديو — يمكنك معاينته الآن"
        }
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val uri = result.data?.data
        if (result.resultCode == android.app.Activity.RESULT_OK && uri != null) {
            videoUri = uri
            status = "تم التقاط الفيديو بنجاح"
        } else if (result.resultCode == android.app.Activity.RESULT_OK) {
            status = "اكتمل التصوير. إذا لم يظهر الفيديو، اختره من المعرض."
        }
    }

    MaterialTheme(colorScheme = darkColorScheme(
        primary = Color(0xFF8B7CFF), secondary = Color(0xFF37D6C0),
        background = Color(0xFF0B0D14), surface = Color(0xFF171A25)
    )) {
        Scaffold(containerColor = Color(0xFF0B0D14), topBar = {
            TopAppBar(
                title = { Column { Text("AI VIDEO STUDIO", fontSize = 18.sp); Text("استوديو المونتاج الذكي", fontSize = 12.sp, color = Color.LightGray) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFF111420), titleContentColor = Color.White)
            )
        }) { padding ->
            Column(Modifier.fillMaxSize().padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = { picker.launch(arrayOf("video/*")) }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Add, null); Spacer(Modifier.width(6.dp)); Text("استيراد فيديو")
                    }
                    OutlinedButton(onClick = {
                        val intent = Intent(android.provider.MediaStore.ACTION_VIDEO_CAPTURE)
                        camera.launch(intent)
                    }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.CameraAlt, null); Spacer(Modifier.width(6.dp)); Text("تصوير")
                    }
                }
                Box(Modifier.fillMaxWidth().weight(1f).background(Color(0xFF171A25), RoundedCornerShape(18.dp)), contentAlignment = Alignment.Center) {
                    if (videoUri == null) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.Movie, null, tint = Color(0xFF8B7CFF), modifier = Modifier.size(56.dp))
                            Spacer(Modifier.height(12.dp))
                            Text("معاينة الفيديو", color = Color.White, style = MaterialTheme.typography.titleLarge)
                            Text("استورد مقطعًا لبدء العمل", color = Color.LightGray)
                        }
                    } else {
                        VideoPreview(videoUri!!)
                    }
                }
                Text(status, color = Color.LightGray, style = MaterialTheme.typography.bodyMedium)
                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF171A25)), shape = RoundedCornerShape(16.dp)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("مساحة العمل", color = Color.White, style = MaterialTheme.typography.titleMedium)
                        Text("هذه نسخة تأسيسية: استيراد الفيديو ومعاينته والتقاط مقطع عبر كاميرا الجهاز. أدوات القص والخط الزمني والتصدير والذكاء الاصطناعي ستضاف في المراحل التالية.", color = Color.LightGray)
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoPreview(uri: Uri) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val player = remember(uri) { ExoPlayer.Builder(context).build().apply { setMediaItem(MediaItem.fromUri(uri)); prepare() } }
    DisposableEffect(player) { onDispose { player.release() } }
    AndroidView(factory = { ctx -> PlayerView(ctx).apply { this.player = player; useController = true } }, modifier = Modifier.fillMaxSize())
}
