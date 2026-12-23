package org.aquamarine5.brainspark.chaoxingsignfaker.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.aquamarine5.brainspark.chaoxingsignfaker.R
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.CampusLocationTransferHelper
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.LocalSnackbarHostState
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.displaySnackbar
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.snackbarReport

@Composable
fun CampusLocationTransferDialog(
    onDismiss: () -> Unit,
    onImported: () -> Unit = {},
    isDefaultImportTab: Boolean = false
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHost = LocalSnackbarHostState.current
    val hapticFeedback = LocalHapticFeedback.current

    var isImportTab by remember(isDefaultImportTab) { mutableStateOf(isDefaultImportTab) }
    var isExportBundleMode by remember { mutableStateOf(true) }
    var isReplaceExistingLessons by remember { mutableStateOf(false) }
    var exportedJson by remember { mutableStateOf("") }
    var importInput by remember { mutableStateOf("") }
    var isWorking by remember { mutableStateOf(false) }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        coroutineScope.launch(Dispatchers.Main) {
            CampusLocationTransferHelper.readTextFromUri(context, uri)
                .onSuccess { content ->
                    importInput = content
                    val preview = CampusLocationTransferHelper.previewTransferJson(content).getOrNull()
                    if (preview != null) {
                        snackbarHost.displaySnackbar(
                            "已加载文件：${preview.lessonCount} 门课程、${preview.locationCount} 个教室坐标",
                            coroutineScope
                        )
                    } else {
                        snackbarHost.displaySnackbar("已读取文件内容，请确认 JSON 格式", coroutineScope)
                    }
                }
                .onFailure { throwable ->
                    if (throwable is CancellationException) throw throwable
                    throwable.snackbarReport(
                        snackbarHost,
                        coroutineScope,
                        "读取文件失败",
                        hapticFeedback
                    )
                }
        }
    }

    LaunchedEffect(isExportBundleMode) {
        exportedJson = runCatching {
            if (isExportBundleMode) {
                CampusLocationTransferHelper.exportCampusBundleJson(context)
            } else {
                CampusLocationTransferHelper.exportLocationsJson(context)
            }
        }.getOrElse { throwable ->
            if (throwable is CancellationException) throw throwable
            ""
        }
    }

    val importPreview = remember(importInput) {
        if (importInput.isBlank()) {
            null
        } else {
            CampusLocationTransferHelper.previewTransferJson(importInput).getOrNull()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("课表 / 坐标 JSON 互通") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = !isImportTab,
                        onClick = { isImportTab = false },
                        label = { Text("导出 JSON") },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = isImportTab,
                        onClick = { isImportTab = true },
                        label = { Text("智能导入") },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (!isImportTab) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = isExportBundleMode,
                            onClick = { isExportBundleMode = true },
                            label = { Text("完整联包（课表+坐标）", fontSize = 12.sp) },
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = !isExportBundleMode,
                            onClick = { isExportBundleMode = false },
                            label = { Text("仅坐标 JSON", fontSize = 12.sp) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Text(
                        if (isExportBundleMode) {
                            "导出 campus_bundle_v1 完整联包（含课表、首周日期与 WGS-84 教室坐标）。"
                        } else {
                            "导出 campus_locations_v1 坐标库（已转为通用 WGS-84，可导入 tronclass）。"
                        },
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = exportedJson,
                        onValueChange = {},
                        readOnly = true,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            val label = if (isExportBundleMode) {
                                CampusLocationTransferHelper.FORMAT_CAMPUS_BUNDLE_V1
                            } else {
                                CampusLocationTransferHelper.FORMAT_CAMPUS_LOCATIONS_V1
                            }
                            copyPlainTextToClipboard(context, label, exportedJson)
                            snackbarHost.displaySnackbar(
                                if (isExportBundleMode) {
                                    "已复制完整联包 JSON 到剪贴板"
                                } else {
                                    "已复制坐标 JSON 到剪贴板"
                                },
                                coroutineScope
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            painterResource(R.drawable.ic_clipboard_copy),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("复制全部 JSON")
                    }
                } else {
                    Text(
                        "自动识别 campus_bundle_v1 联包、课表 JSON 或坐标 JSON（支持 WGS-84 / GCJ-02 / BD-09 自动换算并去重）。",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = {
                            filePickerLauncher.launch(
                                arrayOf("application/json", "text/plain", "*/*")
                            )
                        },
                        enabled = !isWorking,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            painterResource(R.drawable.ic_package_open),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("选择 .json 文件导入", fontSize = 13.sp)
                    }
                    OutlinedTextField(
                        value = importInput,
                        onValueChange = { importInput = it },
                        placeholder = { Text("在此粘贴 JSON 或通过上方选择文件...") },
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (importPreview != null) {
                        Text(
                            "识别结果：${importPreview.lessonCount} 门课程、${importPreview.locationCount} 个教室坐标",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("导入课表时覆盖旧课表", fontSize = 13.sp)
                        Switch(
                            checked = isReplaceExistingLessons,
                            onCheckedChange = { isReplaceExistingLessons = it },
                            enabled = !isWorking
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val pasted = readPlainTextFromClipboard(context)
                                if (pasted.isNullOrBlank()) {
                                    snackbarHost.displaySnackbar("剪贴板为空", coroutineScope)
                                } else {
                                    importInput = pasted
                                }
                            },
                            enabled = !isWorking,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("粘贴剪贴板", fontSize = 12.sp)
                        }
                        Button(
                            onClick = {
                                if (isWorking) return@Button
                                isWorking = true
                                coroutineScope.launch(Dispatchers.Main) {
                                    CampusLocationTransferHelper.importAnyJson(
                                        context = context,
                                        rawJson = importInput,
                                        isReplaceExistingLessons = isReplaceExistingLessons
                                    ).onSuccess { result ->
                                        snackbarHost.displaySnackbar(
                                            CampusLocationTransferHelper.formatImportSummary(result),
                                            coroutineScope
                                        )
                                        onImported()
                                        onDismiss()
                                    }.onFailure { throwable ->
                                        if (throwable is CancellationException) throw throwable
                                        throwable.snackbarReport(
                                            snackbarHost,
                                            coroutineScope,
                                            "导入失败",
                                            hapticFeedback
                                        )
                                    }
                                    isWorking = false
                                }
                            },
                            enabled = !isWorking && importInput.isNotBlank(),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("导入并保存", fontSize = 12.sp)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("关闭")
            }
        }
    )
}

fun copyPlainTextToClipboard(context: Context, label: String, text: String) {
    runCatching {
        val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        manager?.setPrimaryClip(ClipData.newPlainText(label, text))
    }.onFailure { throwable ->
        if (throwable is CancellationException) throw throwable
    }
}

fun readPlainTextFromClipboard(context: Context): String? =
    runCatching {
        val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val clip = manager?.primaryClip ?: return@runCatching null
        if (clip.itemCount <= 0) return@runCatching null
        clip.getItemAt(0)?.coerceToText(context)?.toString()
    }.getOrElse { throwable ->
        if (throwable is CancellationException) throw throwable
        null
    }
