package com.aivideostudio

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import androidx.media3.ui.PlayerView
import java.io.File
import java.util.Locale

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
    var uri by remember { mutableStateOf<Uri?>(null) }
    var duration by remember { mutableLongStateOf(0L) }
    var start by remember { mutableLongStateOf(0L) }
    var end by remember { mutableLongStateOf(0L) }
    var status by remember { mutableStateOf("استورد فيديو لبدء المونتاج") }
    var exporting by remember { mutableStateOf(false) }
    var resultPath by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { selected ->
        if (selected != null) {
            try { context.contentResolver.takePersistableUriPermission(selected, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: SecurityException) { }
            uri = selected
            duration = 0L
            start = 0L
            end = 0L
            resultPath = null
            status = "تم اختيار الفيديو — جارٍ تجهيز المعاينة"
        }
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { response ->
        val captured = response.data?.data
        if (response.resultCode == android.app.Activity.RESULT_OK && captured != null) {
            uri = captured
            duration = 0L
            start = 0L
            end = 0L
            resultPath = null
            status = "تم التقاط الفيديو — جارٍ تجهيز المعاينة"
        } else {
            status = "إذا لم يظهر الفيديو، اختره من المعرض."
        }
    }

    fun exportClip() {
        val source = uri ?: return
        if (duration <= 0L || end <= start) {
            status = "حدد بداية ونهاية صحيحتين للمقطع"
            return
        }
        val folder = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: context.filesDir
        if (!folder.exists()) folder.mkdirs()
        val output = File(folder, "AI_Studio_${System.currentTimeMillis()}.mp4")
        val clipped = MediaItem.Builder().setUri(source)
            .setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(start)
                    .setEndPositionMs(end)
                    .build()
            ).build()
        exporting = true
        resultPath = null
        status = "جارٍ تنفيذ القص وتصدير MP4…"
        try {
            Transformer.Builder(context).addListener(object : Transformer.Listener {
                override fun onCompleted(composition: androidx.media3.transformer.Composition, exportResult: ExportResult) {
                    exporting = false
                    resultPath = output.absolutePath
                    status = "اكتمل التصدير! حُفظ الفيديو في مجلد Movies الخاص بالتطبيق."
                }
                override fun onError(composition: androidx.media3.transformer.Composition, exportResult: ExportResult, exportException: ExportException) {
                    exporting = false
                    status = "فشل التصدير: ${exportException.localizedMessage ?: "خطأ غير معروف"}"
                    if (output.exists()) output.delete()
                }
            }).build().start(EditedMediaItem.Builder(clipped).build(), output.absolutePath)
        } catch (e: Exception) {
            exporting = false
            status = "تعذر بدء التصدير: ${e.localizedMessage ?: "خطأ"}"
            if (output.exists()) output.delete()
        }
    }

    MaterialTheme(colorScheme = darkColorScheme(
        primary = Color(0xFF8B7CFF), secondary = Color(0xFF37D6C0),
        background = Color(0xFF0B0D14), surface = Color(0xFF171A25)
    )) {
        Scaffold(containerColor = Color(0xFF0B0D14), topBar = {
            TopAppBar(title = {
                Column {
                    Text("AI VIDEO STUDIO", fontSize = 18.sp)
                    Text("استوديو المونتاج الذكي", fontSize = 12.sp, color = Color.LightGray)
                }
            }, colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFF111420), titleContentColor = Color.White))
        }) { padding ->
            Column(
                Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = { picker.launch(arrayOf("video/*")) }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Add, null); Spacer(Modifier.width(6.dp)); Text("استيراد فيديو")
                    }
                    OutlinedButton(onClick = {
                        camera.launch(Intent(android.provider.MediaStore.ACTION_VIDEO_CAPTURE))
                    }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.CameraAlt, null); Spacer(Modifier.width(6.dp)); Text("تصوير")
                    }
                }
                Card(Modifier.fillMaxWidth().height(250.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFF171A25)), shape = RoundedCornerShape(18.dp)) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        if (uri == null) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Default.Movie, null, tint = Color(0xFF8B7CFF), modifier = Modifier.size(54.dp))
                                Spacer(Modifier.height(10.dp))
                                Text("معاينة الفيديو", color = Color.White, style = MaterialTheme.typography.titleLarge)
                                Text("استورد مقطعًا لبدء العمل", color = Color.LightGray)
                            }
                        } else {
                            VideoPreview(uri!!, onDuration = { d ->
                                if (d > 0L && d != duration) {
                                    duration = d
                                    if (end == 0L || end > d) end = d
                                    if (start >= end) start = 0L
                                }
                            })
                        }
                    }
                }
                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF171A25)), shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.ContentCut, null, tint = Color(0xFF37D6C0))
                            Spacer(Modifier.width(8.dp))
                            Text("قص الفيديو وتحديد الجزء المطلوب", color = Color.White, style = MaterialTheme.typography.titleMedium)
                        }
                        Text("البداية: ${timeLabel(start)}", color = Color.LightGray)
                        Slider(
                            value = start.toFloat().coerceIn(0f, (duration - 100L).coerceAtLeast(0L).toFloat()),
                            onValueChange = { start = it.toLong().coerceIn(0L, (end - 100L).coerceAtLeast(0L)) },
                            valueRange = 0f..(duration - 100L).coerceAtLeast(1L).toFloat(),
                            enabled = uri != null && duration > 100L
                        )
                        Text("النهاية: ${timeLabel(end)}", color = Color.LightGray)
                        Slider(
                            value = end.toFloat().coerceIn((start + 100L).toFloat(), duration.coerceAtLeast(start + 100L).toFloat()),
                            onValueChange = { end = it.toLong().coerceIn(start + 100L, duration.coerceAtLeast(start + 100L)) },
                            valueRange = (start + 100L).toFloat()..duration.coerceAtLeast(start + 100L).toFloat(),
                            enabled = uri != null && duration > 100L
                        )
                        Text("المدة الناتجة: ${timeLabel((end - start).coerceAtLeast(0L))}", color = Color(0xFF37D6C0))
                        Button(onClick = { exportClip() }, enabled = uri != null && duration > 100L && end > start && !exporting, modifier = Modifier.fillMaxWidth()) {
                            if (exporting) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                            else Icon(Icons.Default.FileDownload, null)
                            Spacer(Modifier.width(8.dp))
                            Text(if (exporting) "جارٍ التصدير…" else "قص وتصدير MP4")
                        }
                        if (resultPath != null) {
                            Text("مسار الملف: ${resultPath}", color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                Text(status, color = Color.LightGray, style = MaterialTheme.typography.bodyMedium)
                Text("القص والتصدير يعملان على الجهاز. هذه مرحلة أولى؛ سنضيف الخط الزمني متعدد المقاطع والصوت والنصوص والمؤثرات تباعًا.", color = Color(0xFF9AA0B5), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

private fun timeLabel(ms: Long): String {
    val seconds = (ms / 1000L).coerceAtLeast(0L)
    return String.format(Locale.US, "%02d:%02d", seconds / 60L, seconds % 60L)
}

@Composable
private fun VideoPreview(uri: Uri, onDuration: (Long) -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val player = remember(uri) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(uri))
            addListener(object : Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) {
                    val d = duration
                    if (d != C.TIME_UNSET && d > 0L) onDuration(d)
                }
            })
            prepare()
        }
    }
    DisposableEffect(player) { onDispose { player.release() } }
    AndroidView(factory = { ctx -> PlayerView(ctx).apply { player = this@apply.player; useController = true } }, modifier = Modifier.fillMaxSize())
}
