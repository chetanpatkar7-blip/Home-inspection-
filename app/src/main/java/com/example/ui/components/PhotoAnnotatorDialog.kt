package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.PhotoStorageManager
import kotlinx.coroutines.launch

private data class MarkupStroke(
    val color: Color,
    val points: List<Offset>, // normalized 0..1 coordinates
)

@Composable
fun PhotoAnnotatorDialog(
    fileName: String,
    photoStorage: PhotoStorageManager,
    onDismiss: () -> Unit,
    onSaved: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var baseBitmap by remember(fileName) { mutableStateOf<Bitmap?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    var activeColor by remember { mutableStateOf(Color(0xFFEF4444)) }
    val strokes = remember { mutableStateListOf<MarkupStroke>() }
    var activePoints by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var canvasSize by remember { mutableStateOf(IntSize(1, 1)) }

    val palette = listOf(
        Color(0xFFEF4444), // Safety Red
        Color(0xFFF59E0B), // Warning Amber
        Color(0xFF38BDF8), // Blueprint Cyan
        Color(0xFFFFFFFF), // White
    )

    LaunchedEffect(fileName) {
        baseBitmap = photoStorage.loadBitmapForDisplay(fileName, maxEdgePx = 1400)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0A0F14)),
            color = Color(0xFF0A0F14),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Cancel markup",
                            tint = Color.White,
                        )
                    }
                    Text(
                        text = "Mark Defect on Photo",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                    )
                    Row {
                        IconButton(
                            onClick = { if (strokes.isNotEmpty()) strokes.removeAt(strokes.lastIndex) },
                            enabled = strokes.isNotEmpty(),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Undo,
                                contentDescription = "Undo stroke",
                                tint = if (strokes.isNotEmpty()) Color.White else Color.Gray,
                            )
                        }
                        IconButton(
                            onClick = { strokes.clear() },
                            enabled = strokes.isNotEmpty(),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteSweep,
                                contentDescription = "Clear markup",
                                tint = if (strokes.isNotEmpty()) Color.White else Color.Gray,
                            )
                        }
                    }
                }

                // Drawing Canvas
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    val bmp = baseBitmap
                    if (bmp == null) {
                        CircularProgressIndicator(color = Color.White)
                    } else {
                        val ratio = bmp.width.toFloat() / bmp.height.toFloat().coerceAtLeast(1f)
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(ratio)
                                .clip(RoundedCornerShape(12.dp))
                                .onSizeChanged { canvasSize = it }
                                .pointerInput(activeColor) {
                                    detectDragGestures(
                                        onDragStart = { start ->
                                            val nx = (start.x / canvasSize.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                            val ny = (start.y / canvasSize.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                            activePoints = listOf(Offset(nx, ny))
                                        },
                                        onDrag = { change, _ ->
                                            change.consume()
                                            val nx = (change.position.x / canvasSize.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                            val ny = (change.position.y / canvasSize.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                            activePoints = activePoints + Offset(nx, ny)
                                        },
                                        onDragEnd = {
                                            if (activePoints.size > 1) {
                                                strokes.add(MarkupStroke(activeColor, activePoints))
                                            }
                                            activePoints = emptyList()
                                        },
                                        onDragCancel = {
                                            activePoints = emptyList()
                                        },
                                    )
                                },
                        ) {
                            drawImage(
                                image = bmp.asImageBitmap(),
                                dstSize = IntSize(size.width.toInt(), size.height.toInt()),
                                dstOffset = IntOffset.Zero,
                            )
                            val allStrokes = if (activePoints.size > 1) {
                                strokes + MarkupStroke(activeColor, activePoints)
                            } else {
                                strokes
                            }
                            allStrokes.forEach { stroke ->
                                val path = Path().apply {
                                    stroke.points.forEachIndexed { i, pt ->
                                        val px = pt.x * size.width
                                        val py = pt.y * size.height
                                        if (i == 0) moveTo(px, py) else lineTo(px, py)
                                    }
                                }
                                drawPath(
                                    path = path,
                                    color = stroke.color,
                                    style = Stroke(
                                        width = 6.dp.toPx(),
                                        cap = StrokeCap.Round,
                                        join = StrokeJoin.Round,
                                    ),
                                )
                            }
                        }
                    }
                }

                // Bottom Palette & Save
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "Draw directly on the photo to highlight issues for the PDF report.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.LightGray,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            palette.forEach { swatch ->
                                val isSelected = swatch == activeColor
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(swatch)
                                        .border(
                                            width = if (isSelected) 3.dp else 1.dp,
                                            color = if (isSelected) Color.White else Color.Gray,
                                            shape = CircleShape,
                                        )
                                        .clickable { activeColor = swatch },
                                )
                            }
                        }
                        Button(
                            onClick = {
                                val src = baseBitmap ?: return@Button
                                if (strokes.isEmpty()) {
                                    onDismiss()
                                    return@Button
                                }
                                isSaving = true
                                scope.launch {
                                    val flattened = src.copy(Bitmap.Config.ARGB_8888, true)
                                    val canvas = android.graphics.Canvas(flattened)
                                    val strokeWidthPx = (flattened.width / 110f).coerceAtLeast(6f)
                                    strokes.forEach { s ->
                                        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                            color = s.color.toArgb()
                                            style = Paint.Style.STROKE
                                            strokeWidth = strokeWidthPx
                                            strokeCap = Paint.Cap.ROUND
                                            strokeJoin = Paint.Join.ROUND
                                        }
                                        val path = AndroidPath()
                                        s.points.forEachIndexed { idx, pt ->
                                            val x = pt.x * flattened.width
                                            val y = pt.y * flattened.height
                                            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                                        }
                                        canvas.drawPath(path, paint)
                                    }
                                    photoStorage.saveAnnotatedBitmap(fileName, flattened)
                                    flattened.recycle()
                                    isSaving = false
                                    onSaved()
                                }
                            },
                            enabled = !isSaving && baseBitmap != null,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("save_markup_button"),
                        ) {
                            if (isSaving) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp,
                                )
                            } else {
                                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Apply")
                            }
                        }
                    }
                }
            }
        }
    }
}
