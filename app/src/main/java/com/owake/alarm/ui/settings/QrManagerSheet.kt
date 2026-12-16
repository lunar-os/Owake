package com.owake.alarm.ui.settings

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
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
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.itos.coui.button.Button as CouiButton
import com.itos.coui.button.CouiButtonStyle
import com.itos.coui.icons.CouiIcons
import com.itos.coui.layout.CouiPageDefaults
import com.itos.coui.layout.Divider
import com.itos.coui.layout.Item
import com.itos.coui.shape.CouiShape
import com.itos.coui.sheet.BottomSheet
import com.itos.coui.sheet.CouiSheetButton
import com.itos.coui.text.CouiTextKind
import com.itos.coui.text.Text as CouiText
import com.itos.coui.textfield.TextField as CouiTextField
import com.itos.coui.theme.CouiTheme
import com.owake.alarm.data.QrCodeEntry
import com.owake.alarm.ui.components.OwakeGroup
import com.owake.alarm.ui.components.OwakeIcons
import com.owake.alarm.ui.components.OwakeShapes
import com.owake.alarm.vision.QrAnalyzer
import java.util.concurrent.Executors

@Composable
fun QrManagerSheet(
    visible: MutableState<Boolean>,
    qrCodes: List<QrCodeEntry>,
    onAddQr: (label: String, rawValue: String) -> Unit,
    onDeleteQr: (id: String) -> Unit,
) {
    val context = LocalContext.current
    val dark = CouiTheme.isDark
    val pageColors = CouiPageDefaults.themeColors().copy(
        card = if (dark) Color(0xFF242424) else Color.White,
    )

    var scanning by remember { mutableStateOf(false) }
    var pendingCode by remember { mutableStateOf<String?>(null) }
    var pendingLabel by remember { mutableStateOf("") }
    var hasCameraPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED,
        )
    }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasCameraPerm = granted
        if (granted) scanning = true
    }

    BottomSheet(
        visible = visible,
        titleContent = { CouiText(text = "QR & Barcodes", kind = CouiTextKind.SheetTitle) },
        leadingButton = CouiSheetButton(
            onClick = {
                scanning = false
                pendingCode = null
                visible.value = false
            },
            label = "Close",
            enabled = visible.value,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 28.dp),
        ) {
            if (scanning && hasCameraPerm) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .height(240.dp)
                        .clip(OwakeShapes.Card)
                        .background(Color.Black),
                ) {
                    InlineQrScannerPreview(
                        onCodeScanned = { code ->
                            pendingCode = code
                            scanning = false
                        },
                    )
                    Text(
                        text = "Point at any QR code or barcode",
                        color = Color.White,
                        fontSize = 12.5.sp,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(12.dp)
                            .clip(CouiShape(12.dp, 3f))
                            .background(Color(0x99000000))
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
                Spacer(Modifier.height(12.dp))
                Box(Modifier.padding(horizontal = 16.dp)) {
                    CouiButton(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { scanning = false },
                        style = CouiButtonStyle.Secondary,
                    ) { Text("Stop camera") }
                }
            } else if (pendingCode != null) {
                OwakeGroup(title = "Save scanned code", colors = pageColors) {
                    CouiTextField(
                        modifier = Modifier.padding(vertical = 2.dp),
                        value = pendingLabel,
                        onValueChange = { pendingLabel = it },
                        placeholder = "Label (e.g. Bathroom toothpaste)",
                    )
                    Divider()
                    Item(
                        title = { CouiText(text = "Code value", kind = CouiTextKind.ItemTitle, color = pageColors.title) },
                        summary = { CouiText(text = pendingCode.orEmpty().take(64), kind = CouiTextKind.ItemSummary, color = pageColors.summary) },
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CouiButton(
                        modifier = Modifier.weight(1f),
                        onClick = {
                            pendingCode = null
                            pendingLabel = ""
                        },
                        style = CouiButtonStyle.Secondary,
                    ) { Text("Discard") }
                    CouiButton(
                        modifier = Modifier.weight(1f),
                        onClick = {
                            onAddQr(pendingLabel.ifBlank { "My QR Code" }, pendingCode!!)
                            pendingCode = null
                            pendingLabel = ""
                        },
                        style = CouiButtonStyle.Primary,
                    ) { Text("Save") }
                }
            } else {
                Box(Modifier.padding(horizontal = 16.dp)) {
                    CouiButton(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            if (hasCameraPerm) scanning = true
                            else permLauncher.launch(Manifest.permission.CAMERA)
                        },
                        style = CouiButtonStyle.Primary,
                    ) {
                        Icon(
                            imageVector = OwakeIcons.QrCode,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Scan new QR or barcode")
                    }
                }
            }

            if (qrCodes.isNotEmpty()) {
                OwakeGroup(title = "Saved codes", colors = pageColors) {
                    qrCodes.forEachIndexed { idx, entry ->
                        if (idx > 0) Divider()
                        Item(
                            title = { CouiText(text = entry.label, kind = CouiTextKind.ItemTitle, color = pageColors.title) },
                            summary = { CouiText(text = entry.rawValue.take(48), kind = CouiTextKind.ItemSummary, color = pageColors.summary) },
                            trailing = {
                                IconButton(onClick = { onDeleteQr(entry.id) }) {
                                    Icon(
                                        imageVector = CouiIcons.Outlined.Delete,
                                        contentDescription = "Delete ${entry.label}",
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                }
                            },
                        )
                    }
                }
            } else if (!scanning && pendingCode == null) {
                Text(
                    text = "Save a QR code or barcode (like toothpaste in another room) to scan when your alarm rings.",
                    fontSize = 13.sp,
                    color = pageColors.summary,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 18.dp),
                )
            }
        }
    }
}

@Composable
private fun InlineQrScannerPreview(
    onCodeScanned: (String) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val executor = remember { Executors.newSingleThreadExecutor() }
    val analyzer = remember { QrAnalyzer(onCodeDetected = onCodeScanned) }

    DisposableEffect(Unit) {
        onDispose {
            analyzer.close()
            executor.shutdown()
        }
    }

    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
            val previewView = PreviewView(ctx)
            val future = ProcessCameraProvider.getInstance(ctx)
            future.addListener(
                {
                    runCatching {
                        val provider = future.get()
                        val preview = Preview.Builder().build().also {
                            it.surfaceProvider = previewView.surfaceProvider
                        }
                        val analysis = ImageAnalysis.Builder()
                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                            .build()
                            .also { it.setAnalyzer(executor, analyzer) }
                        provider.unbindAll()
                        provider.bindToLifecycle(
                            lifecycleOwner,
                            CameraSelector.DEFAULT_BACK_CAMERA,
                            preview,
                            analysis,
                        )
                    }
                },
                ContextCompat.getMainExecutor(ctx),
            )
            previewView
        },
    )
}
