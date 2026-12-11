package com.atools.app.ui.thought

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.atools.app.data.LocationHelper
import com.atools.app.data.SpeechHelper
import com.atools.app.data.Thought
import com.atools.app.util.TimeFormatter
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun ThoughtFeature(modifier: Modifier = Modifier, viewModel: ThoughtViewModel) {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = "list", modifier = modifier) {
        composable("list") {
            ThoughtListScreen(
                viewModel = viewModel,
                onEdit = { id -> navController.navigate("edit/$id") },
            )
        }
        composable(
            route = "edit/{id}",
            arguments = listOf(navArgument("id") { type = NavType.LongType }),
        ) { entry ->
            ThoughtEditScreen(
                viewModel = viewModel,
                thoughtId = entry.arguments?.getLong("id") ?: 0L,
                onBack = { navController.popBackStack() },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ThoughtListScreen(viewModel: ThoughtViewModel, onEdit: (Long) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val thoughts by viewModel.thoughts.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()

    var inputText by remember { mutableStateOf("") }
    var pendingPhoto by remember { mutableStateOf<String?>(null) }
    var captureFile by remember { mutableStateOf<File?>(null) }
    var selected by remember { mutableStateOf(setOf<Long>()) }
    var confirmDelete by remember { mutableStateOf(false) }
    var viewingPhoto by remember { mutableStateOf<String?>(null) }

    // ----- permission launchers -----
    val fineLocationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { /* granted or not; capture proceeds without location when denied */ }

    val voiceLauncher: ActivityResultLauncher<Intent> = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val text = SpeechHelper.extractText(result.data)
        if (text != null) {
            inputText = if (inputText.isBlank()) text else "$inputText $text"
        }
    }

    val recordAudioLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            val intent = SpeechHelper.createIntent(context)
            if (intent != null) voiceLauncher.launch(intent)
            else Toast.makeText(context, "设备不支持语音输入", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(context, "需要录音权限才能语音输入", Toast.LENGTH_SHORT).show()
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        val file = captureFile
        try {
            if (success && file != null) {
                val saved = viewModel.photoStore().savePhoto(file)
                if (saved != null) pendingPhoto = saved
                else Toast.makeText(context, "照片处理失败", Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            Toast.makeText(context, "照片处理失败：${e.message ?: "未知错误"}", Toast.LENGTH_SHORT).show()
        } finally {
            file?.delete()
            captureFile = null
        }
    }

    fun launchCamera() {
        try {
            val file = viewModel.photoStore().newCaptureFile()
            captureFile = file
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            cameraLauncher.launch(uri)
        } catch (e: Exception) {
            captureFile = null
            Toast.makeText(context, "无法打开相机：${e.message ?: "未知错误"}", Toast.LENGTH_SHORT).show()
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) launchCamera()
        else Toast.makeText(context, "需要相机权限才能拍照", Toast.LENGTH_SHORT).show()
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val text = viewModel.exportText()
                val ok = viewModel.writeExport(uri, text)
                val count = text.count { it == '\n' }
                Toast.makeText(context, if (ok) "已导出 $count 条" else "导出失败", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val text = viewModel.readImport(uri)
                if (text != null) {
                    viewModel.setQuery("")
                    viewModel.importText(text)
                } else {
                    Toast.makeText(context, "读取文件失败", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    LaunchedEffect(message) {
        if (message != null) {
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            viewModel.messageShown()
        }
    }

    fun takePhoto() {
        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
    }

    fun startVoice() {
        recordAudioLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    fun captureLocation(onDone: (Double?, Double?, String?) -> Unit) {
        if (!LocationHelper.hasPermission(context)) {
            fineLocationLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
            onDone(null, null, null)
            return
        }
        scope.launch {
            val loc = LocationHelper.current(context)
            if (loc == null) {
                onDone(null, null, null)
            } else {
                val name = LocationHelper.reverseName(context, loc.latitude, loc.longitude)
                onDone(loc.latitude, loc.longitude, name)
            }
        }
    }

    fun saveThought() {
        val content = inputText.trim()
        // captureLocation may call back asynchronously; snapshot the photo now
        // so the later reset of pendingPhoto cannot erase it.
        val photo = pendingPhoto
        if (content.isEmpty() && photo == null) {
            Toast.makeText(context, "请输入内容或拍照", Toast.LENGTH_SHORT).show()
            return
        }
        captureLocation { lat, lon, name ->
            viewModel.add(
                Thought(
                    content = content,
                    photoPath = photo,
                    latitude = lat,
                    longitude = lon,
                    locationName = name,
                    createdAt = System.currentTimeMillis(),
                ),
            )
        }
        inputText = ""
        pendingPhoto = null
    }

    fun copyItems(items: List<Thought>) {
        val text = viewModel.formatForCopy(items)
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("想法", text))
        Toast.makeText(context, "已复制 ${items.size} 条", Toast.LENGTH_SHORT).show()
    }

    fun shareItems(items: List<Thought>) {
        val text = viewModel.formatForCopy(items)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        // Prefer WeChat when installed, otherwise fall back to the share sheet.
        val wechat = Intent(intent).apply { setPackage("com.tencent.mm") }
        val target = if (wechat.resolveActivity(context.packageManager) != null) wechat
        else Intent.createChooser(intent, "分享到")
        try {
            context.startActivity(target)
        } catch (_: Exception) {
            context.startActivity(Intent.createChooser(intent, "分享到"))
        }
        selected = emptySet()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (selected.isEmpty()) "想法"
                        else "已选 ${selected.size} 条",
                    )
                },
                navigationIcon = {
                    if (selected.isNotEmpty()) {
                        IconButton(onClick = { selected = emptySet() }) {
                            Icon(Icons.Default.Close, contentDescription = "取消选择")
                        }
                    }
                },
                actions = {
                    if (selected.isEmpty()) {
                        IconButton(onClick = { exportLauncher.launch("thoughts_${System.currentTimeMillis()}.txt") }) {
                            Icon(Icons.Default.Download, contentDescription = "导出")
                        }
                        IconButton(onClick = { importLauncher.launch(arrayOf("text/plain", "text/*")) }) {
                            Icon(Icons.Default.Upload, contentDescription = "导入")
                        }
                    } else {
                        IconButton(onClick = { copyItems(thoughts.filter { it.id in selected }) }) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "复制")
                        }
                        IconButton(onClick = { shareItems(thoughts.filter { it.id in selected }) }) {
                            Icon(Icons.Default.Share, contentDescription = "分享")
                        }
                        IconButton(onClick = { confirmDelete = true }) {
                            Icon(Icons.Default.Delete, contentDescription = "删除")
                        }
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 12.dp),
        ) {
            // ---- search ----
            OutlinedTextField(
                value = query,
                onValueChange = { viewModel.setQuery(it) },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("搜索想法…") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
            )

            Spacer(Modifier.height(8.dp))

            // ---- quick input ----
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                ),
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("此刻的想法…") },
                        maxLines = 4,
                    )
                    if (pendingPhoto != null) {
                        Spacer(Modifier.height(6.dp))
                        Box {
                            PhotoThumb(path = pendingPhoto, modifier = Modifier.size(72.dp))
                            IconButton(
                                onClick = { pendingPhoto = null },
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(12.dp)
                                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.8f), RoundedCornerShape(6.dp)),
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "移除照片", modifier = Modifier.size(8.dp))
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { startVoice() }) {
                            Icon(Icons.Default.Mic, contentDescription = "语音输入")
                        }
                        IconButton(onClick = { takePhoto() }) {
                            Icon(Icons.Default.CameraAlt, contentDescription = "拍照")
                        }
                        Spacer(Modifier.weight(1f))
                        Button(onClick = { saveThought() }) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("保存")
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(
                "${thoughts.size} 条想法",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            // ---- list ----
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(thoughts, key = { it.id }) { thought ->
                    ThoughtRow(
                        thought = thought,
                        selected = thought.id in selected,
                        onToggleSelect = {
                            selected = if (thought.id in selected) selected - thought.id else selected + thought.id
                        },
                        onClick = {
                            if (selected.isNotEmpty()) {
                                selected = if (thought.id in selected) selected - thought.id else selected + thought.id
                            } else {
                                onEdit(thought.id)
                            }
                        },
                        onLongClick = {
                            selected = selected + thought.id
                        },
                        onViewPhoto = { path -> viewingPhoto = path },
                    )
                }
            }
        }
    }

    viewingPhoto?.let { path ->
        PhotoViewerDialog(path = path, onDismiss = { viewingPhoto = null })
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("删除 ${selected.size} 条想法？") },
            text = { Text("删除后无法恢复") },
            confirmButton = {
                TextButton(onClick = {
                    val ids = selected.toList()
                    scope.launch {
                        val all = viewModel.thoughts.value
                        ids.forEach { id -> all.find { it.id == id }?.let { viewModel.delete(it) } }
                    }
                    selected = emptySet()
                    confirmDelete = false
                }) { Text("删除") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("取消") } },
        )
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun ThoughtRow(
    thought: Thought,
    selected: Boolean,
    onToggleSelect: () -> Unit,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onViewPhoto: (String) -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) MaterialTheme.colorScheme.secondaryContainer
            else MaterialTheme.colorScheme.surfaceVariant,
        ),
    ) {
        Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.Top) {
            if (selected) {
                Checkbox(checked = true, onCheckedChange = { onToggleSelect() })
            }
            val photo = thought.photoPath
            if (!photo.isNullOrBlank()) {
                PhotoThumb(
                    path = photo,
                    modifier = Modifier.size(64.dp),
                    onClick = { onViewPhoto(photo) },
                )
                Spacer(Modifier.width(8.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    thought.content.ifBlank { "（照片）" },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                val meta = buildString {
                    append(TimeFormatter.short(thought.createdAt))
                    if (!thought.locationName.isNullOrBlank()) {
                        append("  ·  ").append(thought.locationName)
                    } else if (thought.latitude != null && thought.longitude != null) {
                        append("  ·  ").append(String.format("%.4f,%.4f", thought.latitude, thought.longitude))
                    }
                }
                Text(
                    meta,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun PhotoThumb(
    path: String?,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val store = remember(context) { com.atools.app.data.ThoughtPhotoStore(context) }
    val bitmap: Bitmap? = remember(path, store) { store.load(path, maxSide = 240) }
    val clickable = if (onClick != null) modifier.clickable(onClick = onClick) else modifier
    if (bitmap != null) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = "照片",
            modifier = clickable.clip(RoundedCornerShape(6.dp)),
            contentScale = ContentScale.Crop,
        )
    } else {
        Box(
            modifier = clickable
                .clip(RoundedCornerShape(6.dp))
                .background(MaterialTheme.colorScheme.outlineVariant),
        )
    }
}

/** Full-screen, pinch-to-zoom photo viewer. */
@Composable
private fun PhotoViewerDialog(path: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val store = remember(context) { com.atools.app.data.ThoughtPhotoStore(context) }
    val bitmap: Bitmap? = remember(path, store) { store.load(path, maxSide = 2400) }
    var scale by remember { mutableStateOf(1f) }
    var offsetX by remember { mutableStateOf(0f) }
    var offsetY by remember { mutableStateOf(0f) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = "照片大图",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offsetX
                            translationY = offsetY
                        }
                        .pointerInput(Unit) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                scale = (scale * zoom).coerceIn(1f, 8f)
                                if (scale > 1f) {
                                    offsetX += pan.x
                                    offsetY += pan.y
                                } else {
                                    offsetX = 0f
                                    offsetY = 0f
                                }
                            }
                        },
                )
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp)
                    .size(40.dp)
                    .background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(20.dp)),
            ) {
                Icon(Icons.Default.Close, contentDescription = "关闭", tint = Color.White)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ThoughtEditScreen(
    viewModel: ThoughtViewModel,
    thoughtId: Long,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var thought by remember { mutableStateOf<Thought?>(null) }
    var text by remember { mutableStateOf("") }
    var photoPath by remember { mutableStateOf<String?>(null) }
    var captureFile by remember { mutableStateOf<File?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var viewingPhoto by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(thoughtId) {
        val loaded = viewModel.get(thoughtId)
        thought = loaded
        text = loaded?.content ?: ""
        photoPath = loaded?.photoPath
    }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        val file = captureFile
        try {
            if (success && file != null) {
                val saved = viewModel.photoStore().savePhoto(file)
                if (saved != null) {
                    viewModel.photoStore().delete(photoPath)
                    photoPath = saved
                } else Toast.makeText(context, "照片处理失败", Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            Toast.makeText(context, "照片处理失败：${e.message ?: "未知错误"}", Toast.LENGTH_SHORT).show()
        } finally {
            file?.delete()
            captureFile = null
        }
    }

    fun launchCamera() {
        try {
            val file = viewModel.photoStore().newCaptureFile()
            captureFile = file
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            cameraLauncher.launch(uri)
        } catch (e: Exception) {
            captureFile = null
            Toast.makeText(context, "无法打开相机：${e.message ?: "未知错误"}", Toast.LENGTH_SHORT).show()
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) launchCamera()
        else Toast.makeText(context, "需要相机权限才能拍照", Toast.LENGTH_SHORT).show()
    }

    fun takePhoto() {
        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("编辑想法") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    IconButton(onClick = { confirmDelete = true }) {
                        Icon(Icons.Default.Delete, contentDescription = "删除")
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = {
                val current = thought ?: return@FloatingActionButton
                scope.launch {
                    viewModel.update(current.copy(content = text.trim(), photoPath = photoPath))
                    onBack()
                }
            }) {
                Icon(Icons.Default.Check, contentDescription = "保存")
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
        ) {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("想法内容") },
                maxLines = 10,
            )
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Button(onClick = { takePhoto() }) {
                    Icon(Icons.Default.CameraAlt, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(if (photoPath == null) "拍照" else "重拍")
                }
            }
            if (photoPath != null) {
                Spacer(Modifier.height(12.dp))
                PhotoThumb(
                    path = photoPath,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp),
                    onClick = { viewingPhoto = photoPath },
                )
            }
            Spacer(Modifier.height(16.dp))
            thought?.let {
                Text(
                    "记录时间：${TimeFormatter.full(it.createdAt)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val loc = when {
                    !it.locationName.isNullOrBlank() -> it.locationName
                    it.latitude != null && it.longitude != null -> String.format("%.4f,%.4f", it.latitude, it.longitude)
                    else -> "无位置信息"
                }
                Text("位置：$loc", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }

    viewingPhoto?.let { path ->
        PhotoViewerDialog(path = path, onDismiss = { viewingPhoto = null })
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("删除这条想法？") },
            text = { Text("删除后无法恢复") },
            confirmButton = {
                TextButton(onClick = {
                    thought?.let { viewModel.delete(it) }
                    onBack()
                }) { Text("删除") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("取消") } },
        )
    }
}
