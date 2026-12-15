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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Tune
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

private val AppBg = Color(0xFF101116)
private val Panel = Color(0xFF1B1D25)
private val Panel2 = Color(0xFF242732)
private val Accent = Color(0xFF9B83FF)
private val Mint = Color(0xFF4BD6B2)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showPreviousCrashReport()
        setContent { StudioScreen() }
    }

    private fun showPreviousCrashReport() {
        val reportFile = java.io.File(applicationContext.filesDir, "last_startup_crash.txt")
        if (!reportFile.exists()) return
        val report = try { reportFile.readText().take(12000) } catch (_: Exception) { "تعذر قراءة تقرير العطل." }
        val details = android.widget.TextView(this).apply {
            text = report
            textSize = 12f
            setTextIsSelectable(true)
            setPadding(28, 20, 28, 20)
        }
        val scroll = android.widget.ScrollView(this).apply { addView(details) }
        android.app.AlertDialog.Builder(this)
            .setTitle("تم رصد سبب إغلاق التطبيق")
            .setMessage("انسخ تقرير الخطأ وأرسله لي حتى أحدد السطر المسبب للمشكلة.")
            .setView(scroll)
            .setPositiveButton("نسخ التقرير") { _, _ ->
                val clipboard = getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager
                clipboard.setPrimaryClip(android.content.ClipData.newPlainText("AI Video Studio crash report", report))
                reportFile.delete()
                android.widget.Toast.makeText(this, "تم نسخ التقرير. أرسله هنا في المحادثة.", android.widget.Toast.LENGTH_LONG).show()
            }
            .setNegativeButton("متابعة", null)
            .show()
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
    var status by remember { mutableStateOf("ابدأ باستيراد فيديو إلى مساحة العمل") }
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
            status = "تمت إضافة الفيديو إلى المشروع"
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
            status = "تم التقاط الفيديو وإضافته"
        } else {
            status = "يمكنك اختيار الفيديو من المعرض إذا لم تُرجع الكاميرا ملفًا."
        }
    }

    fun exportClip() {
        val source = uri ?: return
        if (duration <= 100L || end <= start) {
            status = "حدد بداية ونهاية صحيحتين للمقطع أولًا"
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
        status = "جارٍ قص الفيديو وتصدير MP4…"
        try {
            Transformer.Builder(context).addListener(object : Transformer.Listener {
                override fun onCompleted(composition: androidx.media3.transformer.Composition, exportResult: ExportResult) {
                    exporting = false
                    resultPath = output.absolutePath
                    status = "اكتمل التصدير بنجاح"
                }
                override fun onError(composition: androidx.media3.transformer.Composition, exportResult: ExportResult, exportException: ExportException) {
                    exporting = false
                    status = "تعذر التصدير: ${exportException.localizedMessage ?: "خطأ غير معروف"}"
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
        primary = Accent, secondary = Mint, background = AppBg, surface = Panel,
        onBackground = Color.White, onSurface = Color.White
    )) {
        Scaffold(
            containerColor = AppBg,
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text("AI VIDEO STUDIO", fontSize = 17.sp)
                            Text("مساحة تحرير الفيديو", fontSize = 11.sp, color = Color(0xFFB8BBC8))
                        }
                    },
                    actions = {
                        TextButton(onClick = { picker.launch(arrayOf("video/*")) }) {
                            Icon(Icons.Default.Add, null); Spacer(Modifier.width(5.dp)); Text("إضافة")
                        }
                        Spacer(Modifier.width(6.dp))
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFF171820), titleContentColor = Color.White)
                )
            }
        ) { padding ->
            BoxWithConstraints(Modifier.fillMaxSize().padding(padding)) {
                val wide = maxWidth >= 700.dp
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(if (wide) 14.dp else 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (wide) {
                        Row(Modifier.fillMaxWidth().height(330.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            PreviewPanel(uri, { d ->
                                if (d > 0L && d != duration) {
                                    duration = d
                                    if (end == 0L || end > d) end = d
                                    if (start >= end) start = 0L
                                }
                            }, Modifier.weight(1.65f).fillMaxHeight())
                            EditPanel(
                                uri != null, duration, start, end, exporting,
                                onStart = { start = it.coerceIn(0L, (end - 100L).coerceAtLeast(0L)) },
                                onEnd = { end = it.coerceIn(start + 100L, duration.coerceAtLeast(start + 100L)) },
                                onCamera = { camera.launch(Intent(android.provider.MediaStore.ACTION_VIDEO_CAPTURE)) },
                                onExport = { exportClip() },
                                modifier = Modifier.weight(1f).fillMaxHeight()
                            )
                        }
                    } else {
                        PreviewPanel(uri, { d ->
                            if (d > 0L && d != duration) {
                                duration = d
                                if (end == 0L || end > d) end = d
                                if (start >= end) start = 0L
                            }
                        }, Modifier.fillMaxWidth().height(230.dp))
                        EditPanel(
                            uri != null, duration, start, end, exporting,
                            onStart = { start = it.coerceIn(0L, (end - 100L).coerceAtLeast(0L)) },
                            onEnd = { end = it.coerceIn(start + 100L, duration.coerceAtLeast(start + 100L)) },
                            onCamera = { camera.launch(Intent(android.provider.MediaStore.ACTION_VIDEO_CAPTURE)) },
                            onExport = { exportClip() },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    LocalAssistantPanel(duration, start, end, onApply = { newStart, newEnd ->
                        start = newStart
                        end = newEnd
                        status = "طبّق مساعد التحرير اقتراح القص محليًا"
                    })
                    TimelinePanel(uri != null, duration, start, end)
                    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(12.dp)) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(8.dp).background(if (exporting) Accent else Mint, RoundedCornerShape(50)))
                            Spacer(Modifier.width(9.dp))
                            Text(status, color = Color(0xFFD7D9E2), fontSize = 12.sp, modifier = Modifier.weight(1f))
                            if (resultPath != null) {
                                Text("تم حفظ MP4", color = Mint, fontSize = 10.sp)
                            }
                        }
                    }
                    Text("واجهة مبسطة مستوحاة من برامج المونتاج الاحترافية — أدوات القص والتصدير تعمل محليًا على الجهاز.", color = Color(0xFF858A9B), fontSize = 10.sp)
                }
            }
        }
    }
}

@Composable
private fun PreviewPanel(uri: Uri?, onDuration: (Long) -> Unit, modifier: Modifier = Modifier) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = Color(0xFF08090D)), shape = RoundedCornerShape(12.dp)) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().background(Panel).padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Movie, null, tint = Accent, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(7.dp))
                Text("المُعاينة", fontSize = 12.sp, color = Color.White)
                Spacer(Modifier.weight(1f))
                Text("PROGRAM", fontSize = 9.sp, color = Color(0xFF8E93A4))
            }
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (uri == null) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.Movie, null, tint = Color(0xFF777C8E), modifier = Modifier.size(42.dp))
                        Spacer(Modifier.height(8.dp))
                        Text("لا يوجد مقطع بعد", color = Color.White, fontSize = 14.sp)
                        Text("اضغط «إضافة» لاختيار فيديو", color = Color(0xFF9A9EAC), fontSize = 11.sp)
                    }
                } else {
                    VideoPreview(uri, onDuration)
                }
            }
        }
    }
}

@Composable
private fun EditPanel(
    hasVideo: Boolean, duration: Long, start: Long, end: Long, exporting: Boolean,
    onStart: (Long) -> Unit, onEnd: (Long) -> Unit,
    onCamera: () -> Unit, onExport: () -> Unit, modifier: Modifier = Modifier
) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(12.dp)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text("الأدوات", fontSize = 14.sp, color = Color.White)
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                ToolChip(Icons.Default.ContentCut, "قص", true, Modifier.weight(1f))
                ToolChip(Icons.Default.Tune, "ضبط", false, Modifier.weight(1f))
                ToolChip(Icons.Default.MusicNote, "صوت", false, Modifier.weight(1f))
                ToolChip(Icons.Default.TextFields, "نص", false, Modifier.weight(1f))
            }
            HorizontalDivider(color = Color(0xFF353946))
            Text("خصائص المقطع", color = Color(0xFFB8BBC8), fontSize = 11.sp)
            Text("نقطة البداية  •  ${timeLabel(start)}", fontSize = 11.sp, color = Color.White)
            Slider(
                value = start.toFloat().coerceIn(0f, (duration - 100L).coerceAtLeast(0L).toFloat()),
                onValueChange = { onStart(it.toLong()) },
                valueRange = 0f..(duration - 100L).coerceAtLeast(1L).toFloat(),
                enabled = hasVideo && duration > 100L
            )
            Text("نقطة النهاية  •  ${timeLabel(end)}", fontSize = 11.sp, color = Color.White)
            val minimumEnd = start + 100L
            val maximumEnd = duration.coerceAtLeast(minimumEnd + 1L)
            Slider(
                value = end.toFloat().coerceIn(minimumEnd.toFloat(), maximumEnd.toFloat()),
                onValueChange = { onEnd(it.toLong()) },
                valueRange = minimumEnd.toFloat()..maximumEnd.toFloat(),
                enabled = hasVideo && duration > 100L
            )
            Text("المدة المحددة: ${timeLabel((end - start).coerceAtLeast(0L))}", color = Mint, fontSize = 11.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onCamera, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.CameraAlt, null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("تصوير", fontSize = 11.sp)
                }
                Button(onClick = onExport, enabled = hasVideo && duration > 100L && end > start && !exporting, modifier = Modifier.weight(1.35f)) {
                    if (exporting) CircularProgressIndicator(Modifier.size(15.dp), strokeWidth = 2.dp)
                    else Icon(Icons.Default.FileDownload, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp)); Text(if (exporting) "تصدير…" else "تصدير MP4", fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
private fun ToolChip(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, selected: Boolean, modifier: Modifier = Modifier) {
    Surface(modifier, color = if (selected) Color(0xFF393052) else Panel2, shape = RoundedCornerShape(8.dp)) {
        Column(Modifier.padding(vertical = 7.dp, horizontal = 3.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, null, tint = if (selected) Accent else Color(0xFFB8BBC8), modifier = Modifier.size(17.dp))
            Spacer(Modifier.height(3.dp))
            Text(label, color = if (selected) Color.White else Color(0xFFB8BBC8), fontSize = 9.sp)
        }
    }
}


@Composable
private fun LocalAssistantPanel(
    duration: Long,
    currentStart: Long,
    currentEnd: Long,
    onApply: (Long, Long) -> Unit
) {
    var request by remember { mutableStateOf("") }
    var answer by remember { mutableStateOf("اكتب أمرًا مثل: اجعل الفيديو 15 ثانية، أو احتفظ بآخر 10 ثوانٍ.") }
    var hasSuggestion by remember { mutableStateOf(false) }
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(12.dp)) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("مساعد التحرير المحلي", color = Color.White, fontSize = 14.sp)
                Spacer(Modifier.weight(1f))
                Text("BETA · دون إنترنت", color = Mint, fontSize = 9.sp)
            }
            Text("يمكنه تنفيذ أوامر القص الأساسية على الفيديو الموجود على جهازك.", color = Color(0xFF9DA2B2), fontSize = 10.sp)
            OutlinedTextField(
                value = request,
                onValueChange = { request = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("مثال: اجعل المقطع 20 ثانية") },
                singleLine = true,
                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = Accent,
                    unfocusedBorderColor = Color(0xFF454957)
                )
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        if (duration <= 100L) {
                            answer = "أضف فيديو أولًا حتى أستطيع تطبيق القص."
                            hasSuggestion = false
                        } else {
                            val lower = request.lowercase(Locale.ROOT)
                            val number = Regex("\\d+").find(lower)?.value?.toLongOrNull()
                            val seconds = (number ?: (duration / 3000L).coerceAtLeast(5L)).coerceAtLeast(1L)
                            val span = (seconds * 1000L).coerceAtMost(duration).coerceAtLeast(100L)
                            val fromEnd = listOf("آخر", "الاخير", "الأخير", "last", "end").any { lower.contains(it) }
                            val newStart = if (fromEnd) (duration - span).coerceAtLeast(0L) else 0L
                            val newEnd = if (fromEnd) duration else span
                            onApply(newStart, newEnd)
                            answer = if (fromEnd) "اقتراحي: الاحتفاظ بآخر ${timeLabel(span)} من الفيديو." else "اقتراحي: استخدام أول ${timeLabel(span)} من الفيديو."
                            hasSuggestion = true
                        }
                    },
                    enabled = request.isNotBlank(),
                    modifier = Modifier.weight(1f)
                ) { Text("حلّل وطبّق الأمر", fontSize = 11.sp) }
                OutlinedButton(
                    onClick = {
                        if (duration > 100L) {
                            onApply(0L, duration)
                            answer = "أعدت حدود القص إلى الفيديو كاملًا."
                            hasSuggestion = true
                        }
                    },
                    enabled = duration > 100L
                ) { Text("إلغاء القص", fontSize = 11.sp) }
            }
            Text(answer, color = if (hasSuggestion) Mint else Color(0xFFB8BBC8), fontSize = 11.sp)
        }
    }
}

@Composable
private fun TimelinePanel(hasVideo: Boolean, duration: Long, start: Long, end: Long) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(12.dp)) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("الخط الزمني", color = Color.White, fontSize = 14.sp)
                Spacer(Modifier.weight(1f))
                Text(if (hasVideo) "مسار التحرير" else "مشروع جديد", color = Color(0xFF9DA2B2), fontSize = 10.sp)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                for (tick in listOf("00:00", "00:05", "00:10", "00:15", "00:20", "00:25")) {
                    Text(tick, color = Color(0xFF858A9A), fontSize = 9.sp)
                }
            }
            TimelineLane("V1  فيديو", if (hasVideo) "المقطع الأساسي  •  ${timeLabel((end - start).coerceAtLeast(0L))}" else "أضف فيديو لبدء المسار", hasVideo, Color(0xFF5C4B91))
            TimelineLane("A1  صوت", "مسار الصوت — أضف الموسيقى لاحقًا", false, Color(0xFF245F5B))
            TimelineLane("T1  نص", "مسار العناوين والترجمة", false, Color(0xFF77542F))
            Text("المقطع الأصلي محفوظ؛ التحديد الحالي يحدد الجزء الذي سيُصدّر.", color = Color(0xFF858A9A), fontSize = 10.sp)
        }
    }
}

@Composable
private fun TimelineLane(label: String, clipText: String, active: Boolean, tint: Color) {
    Row(Modifier.fillMaxWidth().height(42.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Color(0xFFB8BBC8), fontSize = 10.sp, modifier = Modifier.width(76.dp))
        Box(Modifier.weight(1f).fillMaxHeight().padding(vertical = 3.dp).background(Color(0xFF11131A), RoundedCornerShape(5.dp))) {
            if (active) {
                Box(Modifier.fillMaxWidth(0.72f).fillMaxHeight().padding(2.dp).background(tint, RoundedCornerShape(4.dp)), contentAlignment = Alignment.CenterStart) {
                    Text(clipText, color = Color.White, fontSize = 9.sp, maxLines = 1, modifier = Modifier.padding(horizontal = 7.dp))
                }
            } else {
                Text(clipText, color = Color(0xFF686D7B), fontSize = 9.sp, modifier = Modifier.align(Alignment.CenterStart).padding(start = 8.dp))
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
    AndroidView(
        factory = { ctx -> PlayerView(ctx).apply { this.player = player; useController = true } },
        modifier = Modifier.fillMaxSize()
    )
}
