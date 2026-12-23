package org.aquamarine5.brainspark.chaoxingsignfaker.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
    onImported: () -> Unit = {}
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHost = LocalSnackbarHostState.current
    val hapticFeedback = LocalHapticFeedback.current

    var isImportTab by remember { mutableStateOf(false) }
    var exportedJson by remember { mutableStateOf("") }
    var importInput by remember { mutableStateOf("") }
    var isWorking by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        exportedJson = runCatching {
            CampusLocationTransferHelper.exportLocationsJson(context)
        }.getOrElse { throwable ->
            if (throwable is CancellationException) throw throwable
            ""
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("坐标 JSON 互通（campus_locations_v1）") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = !isImportTab,
                        onClick = { isImportTab = false },
                        label = { Text("导出坐标") },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = isImportTab,
                        onClick = { isImportTab = true },
                        label = { Text("导入坐标") },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (!isImportTab) {
                    Text(
                        "已自动将百度坐标转换为通用 WGS-84 格式，可直接复制到 TronClass Plus 导入。",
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
                            copyPlainTextToClipboard(context, "campus_locations_v1", exportedJson)
                            snackbarHost.displaySnackbar("已复制坐标 JSON 到剪贴板", coroutineScope)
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
                        "粘贴 campus_locations_v1 或坐标数组 JSON（支持 WGS-84 / GCJ-02 / BD-09 自动换算并去重）。",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = importInput,
                        onValueChange = { importInput = it },
                        placeholder = { Text("在此粘贴 JSON 内容...") },
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth()
                    )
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
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("粘贴剪贴板", fontSize = 12.sp)
                        }
                        Button(
                            onClick = {
                                if (isWorking) return@Button
                                isWorking = true
                                coroutineScope.launch(Dispatchers.Main) {
                                    CampusLocationTransferHelper.importLocationsJson(
                                        context,
                                        importInput
                                    ).onSuccess { result ->
                                        snackbarHost.displaySnackbar(
                                            "导入完成：新增 ${result.importedCount} 条，跳过 ${result.skippedCount} 条",
                                            coroutineScope
                                        )
                                        onImported()
                                        onDismiss()
                                    }.onFailure { throwable ->
                                        if (throwable is CancellationException) throw throwable
                                        throwable.snackbarReport(
                                            snackbarHost,
                                            coroutineScope,
                                            "导入坐标失败",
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
