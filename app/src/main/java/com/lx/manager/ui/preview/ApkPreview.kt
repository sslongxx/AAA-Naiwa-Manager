package com.lx.manager.ui.preview

import com.lx.manager.core.i18n.tr

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.text.format.Formatter
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.lx.manager.core.storage.Entry
import com.lx.manager.core.storage.LocalNode
import com.lx.manager.core.storage.RemoteNode
import com.lx.manager.core.storage.StorageNode
import com.lx.manager.core.storage.contentUri
import com.lx.manager.ui.theme.Arke
import com.lx.manager.ui.theme.ArkeCard
import com.lx.manager.ui.theme.ArkeCardHeading
import com.lx.manager.ui.theme.ArkePrimaryButton
import com.lx.manager.ui.theme.ArkeSecondaryButton
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.lx.manager.core.i18n.trF

/** APK 解析结果：预览页展示的基本信息、签名、权限与组件。 */
private data class ApkDetails(
    val file: File,
    val label: String,
    val packageName: String,
    val versionName: String,
    val versionCode: Long,
    val minSdk: Int,
    val targetSdk: Int,
    val sizeBytes: Long,
    val icon: Bitmap?,
    val signatureSha256: String?,
    val signerCount: Int,
    val permissions: List<String>,
    val activities: List<String>,
    val services: List<String>,
    val receivers: List<String>,
    val providers: List<String>,
)

/** 把非本机条目（SAF / 远程）落到本机缓存，供 PackageManager 解析与安装器读取。 */
private suspend fun resolveApkFile(context: Context, entry: Entry): File? = withContext(Dispatchers.IO) {
    when (val node: StorageNode = entry.node) {
        is LocalNode -> node.file
        is RemoteNode -> runCatching { node.cachedFile() }.getOrNull()
        else -> {
            val dir = File(context.cacheDir, "apkcheck").apply { mkdirs() }
            val name = entry.node.key.hashCode().toUInt().toString(16) + "-" + (entry.sizeBytes ?: 0L)
            val dest = File(dir, "$name.apk")
            if (dest.isFile && dest.length() > 0) return@withContext dest
            val input = runCatching { node.openInput() }.getOrNull() ?: return@withContext null
            input.use { src -> dest.outputStream().use { dst -> src.copyTo(dst) } }
            dest
        }
    }
}

private fun parseApk(context: Context, file: File): ApkDetails? {
    val pm = context.packageManager
    var flags = PackageManager.GET_PERMISSIONS or PackageManager.GET_ACTIVITIES or
        PackageManager.GET_SERVICES or PackageManager.GET_RECEIVERS or PackageManager.GET_PROVIDERS
    flags = flags or if (Build.VERSION.SDK_INT >= 28) {
        PackageManager.GET_SIGNING_CERTIFICATES
    } else {
        @Suppress("DEPRECATION")
        PackageManager.GET_SIGNATURES
    }
    val info: PackageInfo = pm.getPackageArchiveInfo(file.absolutePath, flags) ?: return null
    val app = info.applicationInfo
    app?.sourceDir = file.absolutePath
    app?.publicSourceDir = file.absolutePath
    val label = app?.let { runCatching { pm.getApplicationLabel(it).toString() }.getOrNull() } ?: info.packageName
    val icon: Bitmap? = app?.let {
        runCatching {
            val drawable = pm.getApplicationIcon(it)
            if (drawable is BitmapDrawable) {
                drawable.bitmap
            } else {
                val w = drawable.intrinsicWidth.coerceAtLeast(48)
                val h = drawable.intrinsicHeight.coerceAtLeast(48)
                Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { bitmap ->
                    drawable.setBounds(0, 0, w, h)
                    drawable.draw(android.graphics.Canvas(bitmap))
                }
            }
        }.getOrNull()
    }
    val signers = if (Build.VERSION.SDK_INT >= 28) {
        info.signingInfo?.apkContentsSigners
    } else {
        @Suppress("DEPRECATION")
        info.signatures
    }
    val sha256 = signers?.firstOrNull()?.let { sig ->
        MessageDigest.getInstance("SHA-256").digest(sig.toByteArray())
            .joinToString(":") { "%02X".format(it) }
    }
    var versionCode = 0L
    if (Build.VERSION.SDK_INT >= 28) versionCode = info.longVersionCode else {
        @Suppress("DEPRECATION")
        versionCode = info.versionCode.toLong()
    }
    val minSdk = app?.minSdkVersion ?: 0
    val targetSdk = app?.targetSdkVersion ?: 0
    return ApkDetails(
        file = file,
        label = label,
        packageName = info.packageName,
        versionName = info.versionName.orEmpty().ifBlank { "—" },
        versionCode = versionCode,
        minSdk = minSdk,
        targetSdk = targetSdk,
        sizeBytes = file.length(),
        icon = icon,
        signatureSha256 = sha256,
        signerCount = signers?.size ?: 0,
        permissions = info.requestedPermissions?.filterNotNull().orEmpty(),
        activities = info.activities?.mapNotNull { it?.name }.orEmpty(),
        services = info.services?.mapNotNull { it?.name }.orEmpty(),
        receivers = info.receivers?.mapNotNull { it?.name }.orEmpty(),
        providers = info.providers?.mapNotNull { it?.name }.orEmpty(),
    )
}

private fun shortComponent(full: String): String {
    val dot = full.lastIndexOf('.')
    return if (dot > 0) full.substring(dot + 1) else full
}

private fun platformLabel(code: Int): String {
    if (code <= 0) return "—"
    val name = when {
        code >= 36 -> "16"
        code >= 35 -> "15"
        code >= 34 -> "14"
        code >= 33 -> "13"
        code >= 31 -> "12"
        code >= 30 -> "11"
        code >= 29 -> "10"
        code >= 28 -> "9"
        code >= 27 -> "8.1"
        code >= 26 -> "8.0"
        else -> "$code"
    }
    return "API $code (Android $name)"
}

private fun launchInstaller(context: Context, file: File): Boolean = runCatching {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, "application/vnd.android.package-archive")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        clipData = ClipData.newRawUri("apk", uri)
    }
    context.startActivity(intent)
    true
}.getOrDefault(false)

private fun openUnknownSourcesSettings(context: Context) = runCatching {
    val intent = Intent(
        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
        Uri.parse("package:${context.packageName}"),
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(intent)
}.getOrElse {
    runCatching {
        context.startActivity(
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:${context.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
}

@Composable
internal fun ApkPreview(entry: Entry, onSubtitle: (String) -> Unit) {
    val context = LocalContext.current
    val c = Arke.colors
    var details by remember(entry.node.key) { mutableStateOf<ApkDetails?>(null) }
    var error by remember(entry.node.key) { mutableStateOf<String?>(null) }
    var loading by remember(entry.node.key) { mutableStateOf(true) }
    var canInstall by remember {
        mutableStateOf(runCatching { context.packageManager.canRequestPackageInstalls() }.getOrDefault(false))
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                canInstall = runCatching { context.packageManager.canRequestPackageInstalls() }.getOrDefault(false)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(entry.node.key) {
        loading = true
        runCatching {
            withContext(Dispatchers.IO) {
                val file = resolveApkFile(context, entry)
                    ?: error(tr("无法读取 APK 文件"))
                parseApk(context, file) ?: error(tr("不是有效的 APK 安装包"))
            }
        }.onSuccess {
            details = it
            onSubtitle("APK · ${it.versionName} (${it.versionCode})")
        }.onFailure {
            error = it.message ?: it.javaClass.simpleName
        }
        loading = false
    }

    when {
        loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = c.signal)
        }
        error != null -> MessageState(trF("无法解析 APK：%1\$s", error))
        details != null -> ApkDetailsView(
            details = details!!,
            canInstall = canInstall,
            onRequestInstallPermission = { openUnknownSourcesSettings(context) },
            onInstall = {
                if (!canInstall) {
                    openUnknownSourcesSettings(context)
                } else if (!launchInstaller(context, details!!.file)) {
                    Toast.makeText(context, tr("无法启动系统安装器"), Toast.LENGTH_SHORT).show()
                }
            },
            onOpenWithOther = {
                val uri = runCatching { entry.node.contentUri(context) }.getOrNull()
                if (uri == null) {
                    Toast.makeText(context, tr("无法生成文件地址"), Toast.LENGTH_SHORT).show()
                } else {
                    runCatching {
                        val intent = Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(uri, "application/vnd.android.package-archive")
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(Intent.createChooser(intent, tr("用其他应用打开")))
                    }.onFailure {
                        Toast.makeText(context, tr("没有可用的安装器"), Toast.LENGTH_SHORT).show()
                    }
                }
            },
        )
    }
}

@Composable
private fun ApkDetailsView(
    details: ApkDetails,
    canInstall: Boolean,
    onRequestInstallPermission: () -> Unit,
    onInstall: () -> Unit,
    onOpenWithOther: () -> Unit,
) {
    val c = Arke.colors
    val context = LocalContext.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            ArkeCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(c.wash),
                            contentAlignment = Alignment.Center,
                        ) {
                            val icon = details.icon
                            if (icon != null) {
                                Image(
                                    bitmap = icon.asImageBitmap(),
                                    contentDescription = null,
                                    modifier = Modifier.size(48.dp),
                                )
                            } else {
                                Text(details.label.take(2), style = MaterialTheme.typography.titleMedium, color = c.signal)
                            }
                        }
                        Spacer(Modifier.size(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = details.label,
                                style = MaterialTheme.typography.titleMedium,
                                color = c.ink,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = details.packageName,
                                style = MaterialTheme.typography.bodySmall,
                                color = c.muted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = trF("版本 %1\$s（%2\$s）", details.versionName, details.versionCode),
                                style = MaterialTheme.typography.bodySmall,
                                color = c.muted,
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ArkePrimaryButton(
                            text = if (canInstall) tr("安装") else tr("允许安装未知应用"),
                            onClick = if (canInstall) onInstall else onRequestInstallPermission,
                        )
                        ArkeSecondaryButton(text = tr("其他应用打开"), onClick = onOpenWithOther)
                    }
                    if (!canInstall) {
                        Text(
                            text = tr("首次安装需要允许本应用「安装未知应用」；授权后返回本页再点安装。"),
                            style = MaterialTheme.typography.bodySmall,
                            color = c.muted,
                        )
                    }
                }
            }
        }
        item {
            ApkSection(tr("基本信息")) {
                ApkInfoRow(tr("应用名称"), details.label)
                ApkInfoRow(tr("包名"), details.packageName)
                ApkInfoRow(tr("版本名"), details.versionName)
                ApkInfoRow(tr("版本号"), details.versionCode.toString())
                ApkInfoRow(tr("最低系统"), platformLabel(details.minSdk))
                ApkInfoRow(tr("目标系统"), platformLabel(details.targetSdk))
                ApkInfoRow(tr("安装包大小"), Formatter.formatShortFileSize(context, details.sizeBytes))
            }
        }
        item {
            ApkSection(tr("签名")) {
                ApkInfoRow(tr("签名者"), if (details.signerCount > 0) trF("%1\$s 个", details.signerCount) else tr("未找到签名"))
                Text(
                    text = details.signatureSha256 ?: "—",
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    color = c.ink,
                )
                Text(tr("证书 SHA-256（与安装器显示的应用签名一致）"), style = MaterialTheme.typography.labelSmall, color = c.muted)
            }
        }
        item {
            ApkSection(trF("权限（%1\$s）", details.permissions.size)) {
                if (details.permissions.isEmpty()) {
                    Text(tr("未声明额外权限"), style = MaterialTheme.typography.bodySmall, color = c.muted)
                } else {
                    details.permissions.take(120).forEach { permission ->
                        Text(
                            text = permission,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            color = c.ink,
                        )
                    }
                    if (details.permissions.size > 120) {
                        Text(trF("… 其余 %1\$s 项已省略", details.permissions.size - 120), style = MaterialTheme.typography.bodySmall, color = c.muted)
                    }
                }
            }
        }
        item {
            ApkSection(tr("组件")) {
                ApkComponentGroup("Activity", details.activities)
                ApkComponentGroup("Service", details.services)
                ApkComponentGroup("Receiver", details.receivers)
                ApkComponentGroup("Provider", details.providers)
            }
        }
    }
}

@Composable
private fun ApkSection(title: String, content: @Composable () -> Unit) {
    ArkeCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            ArkeCardHeading(title)
            content()
        }
    }
}

@Composable
private fun ApkInfoRow(label: String, value: String) {
    val c = Arke.colors
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = c.muted,
            modifier = Modifier.padding(end = 12.dp),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = c.ink,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun ApkComponentGroup(label: String, names: List<String>) {
    val c = Arke.colors
    if (names.isEmpty()) return
    Text("$label（${names.size}）", style = MaterialTheme.typography.labelLarge, color = c.ink)
    names.take(120).forEach { name ->
        Text(
            text = shortComponent(name),
            style = MaterialTheme.typography.bodySmall,
            color = c.muted,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
    if (names.size > 120) {
        Text(trF("… 其余 %1\$s 项已省略", names.size - 120), style = MaterialTheme.typography.bodySmall, color = c.muted)
    }
}
