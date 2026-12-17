package dev.freovensh0.liman.platform

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.ContentResolver
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.webkit.WebView
import androidx.activity.compose.BackHandler
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.ReaderException
import com.google.zxing.common.HybridBinarizer
import dev.freovensh0.liman.R
import dev.freovensh0.liman.core.model.PickedFile
import dev.freovensh0.liman.ui.components.LimanButton
import dev.freovensh0.liman.ui.components.LimanButtonStyle
import dev.freovensh0.liman.ui.components.MonoLabel
import dev.freovensh0.liman.ui.components.StatusLine
import dev.freovensh0.liman.ui.theme.LimanColors
import dev.freovensh0.liman.ui.theme.LimanSpacing
import dev.freovensh0.liman.ui.theme.LimanType
import okio.Source
import okio.source
import java.io.IOException
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

@Composable
actual fun rememberFilePicker(onPicked: (List<PickedFile>) -> Unit): () -> Unit {
    val context = LocalContext.current.applicationContext
    val resolver = context.contentResolver
    val onPickedState = rememberUpdatedState(onPicked)
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        val picked = uris.mapNotNull { uri ->
            runCatching { resolvePickedFile(resolver, uri) }.getOrNull()
        }
        if (picked.isNotEmpty()) onPickedState.value(picked)
    }
    return remember(launcher) {
        { launcher.launch(arrayOf("*/*")) }
    }
}

private fun resolvePickedFile(resolver: ContentResolver, uri: Uri): PickedFile {
    var displayName: String? = null
    var sizeBytes: Long? = null
    runCatching {
        resolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
            null,
            null,
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIndex >= 0 && !cursor.isNull(nameIndex)) {
                    displayName = cursor.getString(nameIndex)
                }
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) {
                    sizeBytes = cursor.getLong(sizeIndex)
                }
            }
        }
    }
    val fallbackName = uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
    val name = displayName?.takeIf { it.isNotBlank() } ?: fallbackName ?: "dosya"
    return AndroidPickedFile(resolver, uri, name, sizeBytes)
}

private class AndroidPickedFile(
    private val resolver: ContentResolver,
    private val uri: Uri,
    override val name: String,
    override val sizeBytes: Long?,
) : PickedFile {
    override fun openSource(): Source =
        resolver.openInputStream(uri)?.source() ?: throw IOException("Dosya acilamadi: $uri")
}

@Composable
actual fun PlatformWebView(url: String, modifier: Modifier) {
    val webViewState = remember { mutableStateOf<WebView?>(null) }
    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView(context).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.loadWithOverviewMode = true
                settings.useWideViewPort = true
                setBackgroundColor(0xFF0A0A0A.toInt())
                webViewState.value = this
            }
        },
        update = { view ->
            if (view.tag != url) {
                view.tag = url
                view.loadUrl(url)
            }
        },
    )
    BackHandler(enabled = webViewState.value?.canGoBack() == true) {
        webViewState.value?.goBack()
    }
    DisposableEffect(Unit) {
        onDispose {
            webViewState.value?.apply {
                stopLoading()
                destroy()
            }
        }
    }
}

actual fun openInBrowser(url: String) {
    if (url.isBlank()) return
    val context = AndroidContextHolder.appContext ?: return
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}

actual fun encodeQrMatrix(text: String): List<BooleanArray> = encodeQr(text)

private enum class CameraPermissionState { Requesting, Granted, Denied }

private const val LIMAN_PAIR_PREFIX = "liman://pair"
private const val QR_DECODE_INTERVAL_MS = 200L

private val QrDecodeHints: Map<DecodeHintType, Any> = mapOf(
    DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
    DecodeHintType.TRY_HARDER to true,
)

@Composable
actual fun QrScannerPanel(
    onScanned: (String) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier,
) {
    val context = LocalContext.current
    var permission by remember {
        mutableStateOf(
            if (hasCameraPermission(context)) {
                CameraPermissionState.Granted
            } else {
                CameraPermissionState.Requesting
            }
        )
    }
    var scannerHint by remember { mutableStateOf<String?>(null) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        permission = if (granted) CameraPermissionState.Granted else CameraPermissionState.Denied
    }
    LaunchedEffect(permission) {
        if (permission == CameraPermissionState.Requesting) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }
    BackHandler(onBack = onCancel)
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color.Black)
            .border(1.dp, LimanColors.Hairline, RoundedCornerShape(8.dp)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = LimanSpacing.x4, vertical = LimanSpacing.x3),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MonoLabel(text = "QR tarama", color = LimanColors.TextPrimary)
            LimanButton(
                text = "Vazgec",
                onClick = onCancel,
                style = LimanButtonStyle.Idle,
                horizontalPadding = 16.dp,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(Color.Black),
            contentAlignment = Alignment.Center,
        ) {
            val error = cameraError
            when {
                error != null -> ScannerMessage(message = error, onCancel = onCancel)
                permission == CameraPermissionState.Granted -> {
                    QrCameraPreview(
                        onScanned = onScanned,
                        onForeignQr = { scannerHint = "Liman QR kodu degil." },
                        onCameraError = {
                            cameraError = "Kamera baslatilamadi. Adresi ve kodu elle girin."
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                    QrViewfinder(Modifier.fillMaxSize())
                }
                permission == CameraPermissionState.Denied -> ScannerMessage(
                    message = "Kamera izni verilmedi. Adresi ve kodu elle girin.",
                    onCancel = onCancel,
                )
                else -> Text(
                    text = "Kamera izni isteniyor",
                    style = LimanType.Body,
                    color = LimanColors.TextSecondary,
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(LimanSpacing.x4),
        ) {
            val hint = scannerHint
            if (hint != null) {
                StatusLine(text = hint, mono = false)
            } else {
                Text(
                    text = "Diger cihazdaki Liman > Cihaz ekle > Eslestir ekranindaki QR kodu taratin.",
                    style = LimanType.Body,
                    color = LimanColors.TextSecondary,
                )
            }
        }
    }
}

@Composable
private fun ScannerMessage(message: String, onCancel: () -> Unit) {
    Column(
        modifier = Modifier.padding(LimanSpacing.x6),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(LimanSpacing.x4),
    ) {
        Text(text = message, style = LimanType.Body, color = LimanColors.Signal)
        LimanButton(
            text = "Geri",
            onClick = onCancel,
            style = LimanButtonStyle.Idle,
        )
    }
}

@Composable
private fun QrViewfinder(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val side = minOf(size.width, size.height) * 0.62f
        val left = (size.width - side) / 2f
        val top = (size.height - side) / 2f
        val right = left + side
        val bottom = top + side
        val arm = side * 0.16f
        val strokeWidth = 2.dp.toPx()
        fun bracket(x1: Float, y1: Float, x2: Float, y2: Float) {
            drawLine(
                color = Color.White,
                start = Offset(x1, y1),
                end = Offset(x2, y2),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round,
            )
        }
        bracket(left, top, left + arm, top)
        bracket(left, top, left, top + arm)
        bracket(right, top, right - arm, top)
        bracket(right, top, right, top + arm)
        bracket(left, bottom, left + arm, bottom)
        bracket(left, bottom, left, bottom - arm)
        bracket(right, bottom, right - arm, bottom)
        bracket(right, bottom, right, bottom - arm)
    }
}

@Composable
private fun QrCameraPreview(
    onScanned: (String) -> Unit,
    onForeignQr: () -> Unit,
    onCameraError: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val onScannedState = rememberUpdatedState(onScanned)
    val onForeignQrState = rememberUpdatedState(onForeignQr)
    val onCameraErrorState = rememberUpdatedState(onCameraError)
    val scanned = remember { AtomicBoolean(false) }
    val disposed = remember { AtomicBoolean(false) }
    val providerRef = remember { mutableStateOf<ProcessCameraProvider?>(null) }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    val reader = remember { MultiFormatReader().apply { setHints(QrDecodeHints) } }
    val throttle = remember { DecodeThrottle() }

    AndroidView(
        modifier = modifier,
        factory = { viewContext ->
            val previewView = PreviewView(viewContext).apply {
                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                scaleType = PreviewView.ScaleType.FILL_CENTER
            }
            val mainExecutor = ContextCompat.getMainExecutor(viewContext)
            val providerFuture = ProcessCameraProvider.getInstance(viewContext)
            providerFuture.addListener({
                if (disposed.get()) return@addListener
                val provider = runCatching { providerFuture.get() }.getOrNull()
                if (provider == null) {
                    mainExecutor.execute { onCameraErrorState.value() }
                    return@addListener
                }
                val preview = Preview.Builder().build().also { useCase ->
                    useCase.setSurfaceProvider(previewView.surfaceProvider)
                }
                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                analysis.setAnalyzer(analysisExecutor) { image ->
                    if (scanned.get()) {
                        image.close()
                        return@setAnalyzer
                    }
                    val text = runCatching { decodeQrFrame(image, reader, throttle) }.getOrNull()
                    when {
                        text == null -> Unit
                        text.contains(LIMAN_PAIR_PREFIX) -> {
                            if (scanned.compareAndSet(false, true)) {
                                mainExecutor.execute { onScannedState.value(text) }
                            }
                        }
                        else -> mainExecutor.execute { onForeignQrState.value() }
                    }
                }
                runCatching {
                    provider.unbindAll()
                    provider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        analysis,
                    )
                }.onFailure {
                    mainExecutor.execute { onCameraErrorState.value() }
                }
                providerRef.value = provider
            }, mainExecutor)
            previewView
        },
    )
    DisposableEffect(Unit) {
        onDispose {
            disposed.set(true)
            providerRef.value?.unbindAll()
            analysisExecutor.shutdown()
        }
    }
}

private fun hasCameraPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
        PackageManager.PERMISSION_GRANTED

private class DecodeThrottle {
    private var lastDecodeAtMs = 0L

    fun shouldDecode(nowMs: Long): Boolean {
        if (nowMs - lastDecodeAtMs < QR_DECODE_INTERVAL_MS) return false
        lastDecodeAtMs = nowMs
        return true
    }
}

private fun decodeQrFrame(
    image: ImageProxy,
    reader: MultiFormatReader,
    throttle: DecodeThrottle,
): String? {
    try {
        if (!throttle.shouldDecode(System.nanoTime() / 1_000_000L)) return null
        val width = image.width
        val height = image.height
        if (width <= 0 || height <= 0) return null
        val luminance = image.luminancePlane(width, height) ?: return null
        val source = PlanarYUVLuminanceSource(luminance, width, height, 0, 0, width, height, false)
        val bitmap = BinaryBitmap(HybridBinarizer(source))
        return try {
            reader.decodeWithState(bitmap).text
        } catch (e: ReaderException) {
            null
        }
    } catch (e: RuntimeException) {
        return null
    } finally {
        image.close()
    }
}

private fun ImageProxy.luminancePlane(width: Int, height: Int): ByteArray? {
    val plane = planes.firstOrNull() ?: return null
    val buffer = plane.buffer
    val rowStride = plane.rowStride
    val pixelStride = plane.pixelStride
    if (rowStride <= 0 || pixelStride <= 0) return null
    val data = ByteArray(width * height)
    if (pixelStride == 1 && rowStride == width) {
        val length = minOf(buffer.remaining(), data.size)
        buffer.get(data, 0, length)
        return if (length == data.size) data else null
    }
    buffer.rewind()
    val row = ByteArray(rowStride)
    var written = 0
    for (y in 0 until height) {
        val remaining = buffer.remaining()
        if (remaining <= 0) break
        val read = minOf(rowStride, remaining)
        buffer.get(row, 0, read)
        var column = 0
        for (x in 0 until width) {
            if (column >= read) break
            data[written++] = row[column]
            column += pixelStride
        }
    }
    return if (written == data.size) data else null
}


@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) {
    BackHandler(enabled = enabled, onBack = onBack)
}

actual fun currentTailscaleStatus(): TailscaleStatus =
    if (tailscaleIpv4Addresses().isNotEmpty()) TailscaleStatus.Connected else TailscaleStatus.Disconnected

actual fun openTailscaleApp(): Boolean {
    val context = AndroidContextHolder.appContext ?: return false
    val intent = Intent(Intent.ACTION_MAIN).apply {
        addCategory(Intent.CATEGORY_LAUNCHER)
        component = ComponentName("com.tailscale.ipn", "com.tailscale.ipn.MainActivity")
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    return runCatching {
        context.startActivity(intent)
        true
    }.getOrDefault(false)
}

@Composable
actual fun rememberBiometricUnlock(
    onSuccess: () -> Unit,
    onFailure: (String) -> Unit,
): BiometricUnlock {
    val context = LocalContext.current
    val activity = remember(context) { context.findFragmentActivity() }
    val successState = rememberUpdatedState(onSuccess)
    val failureState = rememberUpdatedState(onFailure)
    val available = remember(activity) {
        if (activity == null) {
            false
        } else {
            runCatching {
                BiometricManager.from(activity)
                    .canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) ==
                    BiometricManager.BIOMETRIC_SUCCESS
            }.getOrDefault(false)
        }
    }
    val prompt = remember(activity) {
        if (activity == null) {
            null
        } else {
            BiometricPrompt(
                activity,
                ContextCompat.getMainExecutor(activity),
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                        successState.value()
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                        failureState.value(errString.toString())
                    }
                },
            )
        }
    }
    return BiometricUnlock(
        available = available && prompt != null,
        request = {
            val active = prompt ?: return@BiometricUnlock
            val info = BiometricPrompt.PromptInfo.Builder()
                .setTitle("Liman kilidi")
                .setSubtitle("Uygulamayi acmak icin dogrulan")
                .setNegativeButtonText("Iptal")
                .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK)
                .build()
            runCatching { active.authenticate(info) }.onFailure { error ->
                failureState.value(error.message ?: "Biyometrik dogrulama baslatilamadi.")
            }
        },
    )
}

private tailrec fun Context.findFragmentActivity(): FragmentActivity? = when (this) {
    is FragmentActivity -> this
    is ContextWrapper -> baseContext.findFragmentActivity()
    else -> null
}

actual fun hashSecret(value: String): String = sha256Hex(value)

private const val EVENT_CHANNEL_ID = "liman_events"
private val EventNotificationIds = AtomicInteger(2000)

actual fun showLocalNotification(title: String, body: String) {
    val context = AndroidContextHolder.appContext ?: return
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
        PackageManager.PERMISSION_GRANTED
    ) {
        return
    }
    runCatching {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return
        manager.createNotificationChannel(
            NotificationChannel(
                EVENT_CHANNEL_ID,
                "Liman olaylari",
                NotificationManager.IMPORTANCE_DEFAULT,
            ),
        )
        val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)
            ?: return
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            launchIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = Notification.Builder(context, EVENT_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_liman_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()
        manager.notify(EventNotificationIds.incrementAndGet(), notification)
    }
}

actual fun currentAutostartState(): AutostartState = AutostartState(supported = false, enabled = false)

actual fun setAutostartEnabled(enabled: Boolean): Boolean = false
