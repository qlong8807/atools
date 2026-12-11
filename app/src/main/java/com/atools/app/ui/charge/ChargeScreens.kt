package com.atools.app.ui.charge

import android.Manifest
import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.atools.app.data.ChargeDevice
import com.atools.app.data.DevicePhotoStore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ChargeFeature(modifier: Modifier = Modifier, viewModel: ChargeViewModel) {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = "list", modifier = modifier) {
        composable("list") {
            DeviceListScreen(
                viewModel = viewModel,
                onAdd = { navController.navigate("add") },
                onOpen = { id -> navController.navigate("detail/$id") },
            )
        }
        composable("add") {
            DeviceEditScreen(
                viewModel = viewModel,
                deviceId = null,
                onDone = { navController.popBackStack() },
            )
        }
        composable(
            route = "detail/{id}",
            arguments = listOf(navArgument("id") { type = NavType.LongType }),
        ) { entry ->
            DeviceDetailScreen(
                viewModel = viewModel,
                deviceId = entry.arguments?.getLong("id") ?: 0L,
                onBack = { navController.popBackStack() },
                onEdit = { id -> navController.navigate("edit/$id") },
            )
        }
        composable(
            route = "edit/{id}",
            arguments = listOf(navArgument("id") { type = NavType.LongType }),
        ) { entry ->
            DeviceEditScreen(
                viewModel = viewModel,
                deviceId = entry.arguments?.getLong("id") ?: 0L,
                onDone = { navController.popBackStack() },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DeviceListScreen(
    viewModel: ChargeViewModel,
    onAdd: () -> Unit,
    onOpen: (Long) -> Unit,
) {
    val devices by viewModel.devices.collectAsStateWithLifecycle()
    val sort by viewModel.sort.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(message) {
        if (message != null) {
            snackbarHostState.showSnackbar(message!!)
            viewModel.messageShown()
        }
    }

    val sorted = remember(devices, sort) {
        when (sort) {
            DeviceSort.MOST_RECENT -> devices.sortedByDescending { it.lastChargedAt ?: 0L }
            DeviceSort.LEAST_RECENT -> devices.sortedBy { it.lastChargedAt ?: 0L }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("充电设备") },
                actions = {
                    TextButton(onClick = viewModel::toggleSort) {
                        Text(if (sort == DeviceSort.MOST_RECENT) "最近充电↑" else "最久没充↑")
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onAdd) {
                Icon(Icons.Filled.Add, contentDescription = "添加设备")
            }
        },
    ) { padding ->
        if (sorted.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Filled.BatteryChargingFull,
                        contentDescription = null,
                        modifier = Modifier.size(56.dp),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.height(12.dp))
                    Text("还没有设备，点右下角 + 添加", style = MaterialTheme.typography.bodyMedium)
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(sorted, key = { it.id }) { device ->
                    DeviceCard(
                        device = device,
                        photoStore = viewModel.photoStore(),
                        onOpen = { onOpen(device.id) },
                        onCharge = { viewModel.charge(device.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun DeviceCard(
    device: ChargeDevice,
    photoStore: DevicePhotoStore,
    onOpen: () -> Unit,
    onCharge: () -> Unit,
) {
    val bitmap = remember(device.photoPath) { photoStore.load(device.photoPath) }
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().clickable(onClick = onOpen).padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DeviceIcon(bitmap = bitmap, size = 52.dp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = device.name.ifBlank { "未命名设备" },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "上次充电：" + formatChargeTime(device.lastChargedAt),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(8.dp))
            val chargedToday = isChargedToday(device.lastChargedAt)
            Button(onClick = onCharge, enabled = !chargedToday) {
                Text(if (chargedToday) "今日已充电" else "充电")
            }
        }
    }
}

@Composable
private fun DeviceIcon(bitmap: Bitmap?, size: androidx.compose.ui.unit.Dp) {
    if (bitmap != null) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(size).clip(CircleShape),
        )
    } else {
        Box(
            modifier = Modifier.size(size).clip(CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Filled.BatteryChargingFull,
                contentDescription = null,
                modifier = Modifier.size(size * 0.6f),
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DeviceEditScreen(
    viewModel: ChargeViewModel,
    deviceId: Long?,
    onDone: () -> Unit,
) {
    val context = LocalContext.current
    var name by remember { mutableStateOf("") }
    var photoPath by remember { mutableStateOf<String?>(null) }
    var oldPhotoPath by remember { mutableStateOf<String?>(null) }
    var loaded by remember { mutableStateOf(deviceId == null) }
    var captureFile by remember { mutableStateOf<java.io.File?>(null) }

    LaunchedEffect(deviceId) {
        if (deviceId != null) {
            val device = viewModel.getDevice(deviceId)
            if (device != null) {
                name = device.name
                photoPath = device.photoPath
                oldPhotoPath = device.photoPath
            }
            loaded = true
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        val file = captureFile
        try {
            if (success && file != null) {
                val saved = viewModel.photoStore().saveAsIcon(file)
                if (saved != null) photoPath = saved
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

    val takePhoto = {
        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (deviceId == null) "添加设备" else "编辑设备") },
                navigationIcon = {
                    IconButton(onClick = onDone) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
            )
        },
    ) { padding ->
        if (!loaded) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text("加载中…")
            }
            return@Scaffold
        }
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                modifier = Modifier.size(120.dp).clip(CircleShape).clickable(onClick = takePhoto),
                contentAlignment = Alignment.Center,
            ) {
                val bitmap = remember(photoPath) { viewModel.photoStore().load(photoPath) }
                DeviceIcon(bitmap = bitmap, size = 120.dp)
                Icon(
                    Icons.Filled.CameraAlt,
                    contentDescription = "拍照",
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(32.dp)
                        .clip(CircleShape),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            Text("点图标拍照（可不填名称）", style = MaterialTheme.typography.bodySmall)

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("设备名称（可不填，有照片即可）") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.weight(1f))

            Button(
                onClick = {
                    if (deviceId == null) {
                        viewModel.addDevice(name, photoPath)
                    } else {
                        viewModel.updateDevice(deviceId, name, photoPath, oldPhotoPath)
                    }
                    onDone()
                },
                enabled = name.isNotBlank() || photoPath != null,
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) {
                Text("保存")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DeviceDetailScreen(
    viewModel: ChargeViewModel,
    deviceId: Long,
    onBack: () -> Unit,
    onEdit: (Long) -> Unit,
) {
    val context = LocalContext.current
    val devices by viewModel.devices.collectAsStateWithLifecycle()
    val device = devices.find { it.id == deviceId }
    val history by viewModel.history.collectAsStateWithLifecycle()
    var confirmDelete by remember { mutableStateOf(false) }

    LaunchedEffect(deviceId) {
        viewModel.loadHistory(deviceId)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(device?.name?.ifBlank { "未命名设备" } ?: "设备详情") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    IconButton(onClick = { onEdit(deviceId) }) {
                        Icon(Icons.Filled.Edit, contentDescription = "编辑")
                    }
                    IconButton(onClick = { confirmDelete = true }) {
                        Icon(Icons.Filled.Delete, contentDescription = "删除")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                DeviceIcon(
                    bitmap = remember(device?.photoPath) { viewModel.photoStore().load(device?.photoPath) },
                    size = 64.dp,
                )
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        device?.name?.ifBlank { "未命名设备" } ?: "",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        "上次充电：" + formatChargeTime(device?.lastChargedAt),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }

            val chargedToday = isChargedToday(device?.lastChargedAt)
            Button(
                onClick = {
                    viewModel.charge(deviceId)
                    Toast.makeText(context, "已记录充电", Toast.LENGTH_SHORT).show()
                },
                enabled = !chargedToday,
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) {
                Icon(Icons.Filled.BatteryChargingFull, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(if (chargedToday) "今日已充电" else "充电")
            }

            Text("充电历史（${history.size}）", style = MaterialTheme.typography.titleMedium)

            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items(history, key = { it.id }) { record ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        ),
                    ) {
                        Text(
                            formatFullTime(record.chargedAt),
                            modifier = Modifier.padding(12.dp),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("删除设备") },
            text = { Text("会一起删除该设备的所有充电记录，确定吗？") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteDevice(deviceId)
                    confirmDelete = false
                    onBack()
                }) { Text("删除") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("取消") }
            },
        )
    }
}

private val timeFormat = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
private val dayFormat = SimpleDateFormat("yyyyMMdd", Locale.getDefault())

private fun formatFullTime(timeMillis: Long): String = timeFormat.format(Date(timeMillis))

private fun isChargedToday(timeMillis: Long?): Boolean {
    if (timeMillis == null) return false
    val now = System.currentTimeMillis()
    return dayFormat.format(Date(timeMillis)) == dayFormat.format(Date(now))
}

private fun formatChargeTime(timeMillis: Long?): String {
    if (timeMillis == null) return "从未充电"
    val days = (System.currentTimeMillis() - timeMillis) / (24 * 60 * 60 * 1000L)
    val relative = when {
        days <= 0 -> "今天"
        days == 1L -> "昨天"
        days < 30 -> "$days 天前"
        else -> "${days / 30} 个月前"
    }
    return "${formatFullTime(timeMillis)}（$relative）"
}
