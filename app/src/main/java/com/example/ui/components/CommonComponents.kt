package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ElectricBolt
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.Foundation
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.HomeWork
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Kitchen
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Plumbing
import androidx.compose.material.icons.rounded.Roofing
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.DefectSeverity
import com.example.data.InspectionStatus
import com.example.data.SystemCategory
import com.example.ui.theme.HazardCrimson
import com.example.ui.theme.HazardCrimsonBg
import com.example.ui.theme.InfoBlue
import com.example.ui.theme.InfoBlueBg
import com.example.ui.theme.MajorOrange
import com.example.ui.theme.MajorOrangeBg
import com.example.ui.theme.MinorAmber
import com.example.ui.theme.MinorAmberBg
import com.example.ui.theme.PassTeal
import com.example.ui.theme.PassTealBg
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SeverityVisuals(
    val color: Color,
    val containerColor: Color,
    val icon: ImageVector,
)

fun DefectSeverity.visuals(): SeverityVisuals = when (this) {
    DefectSeverity.CRITICAL -> SeverityVisuals(HazardCrimson, HazardCrimsonBg, Icons.Rounded.Error)
    DefectSeverity.MAJOR -> SeverityVisuals(MajorOrange, MajorOrangeBg, Icons.Rounded.Warning)
    DefectSeverity.MINOR -> SeverityVisuals(MinorAmber, MinorAmberBg, Icons.Rounded.Warning)
    DefectSeverity.INFO -> SeverityVisuals(InfoBlue, InfoBlueBg, Icons.Rounded.Info)
    DefectSeverity.SATISFACTORY -> SeverityVisuals(PassTeal, PassTealBg, Icons.Rounded.CheckCircle)
}

fun SystemCategory.icon(): ImageVector = when (this) {
    SystemCategory.ROOFING -> Icons.Rounded.Roofing
    SystemCategory.EXTERIOR -> Icons.Rounded.HomeWork
    SystemCategory.STRUCTURAL -> Icons.Rounded.Foundation
    SystemCategory.ELECTRICAL -> Icons.Rounded.ElectricBolt
    SystemCategory.PLUMBING -> Icons.Rounded.Plumbing
    SystemCategory.HVAC -> Icons.Rounded.AcUnit
    SystemCategory.INTERIOR -> Icons.Rounded.Home
    SystemCategory.INSULATION -> Icons.Rounded.Layers
    SystemCategory.APPLIANCES -> Icons.Rounded.Kitchen
    SystemCategory.SAFETY -> Icons.Rounded.LocalFireDepartment
}

@Composable
fun SeverityBadge(
    severity: DefectSeverity,
    resolved: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val (color, bg, label) = if (resolved) {
        Triple(PassTeal, PassTealBg, "RESOLVED")
    } else {
        val v = severity.visuals()
        Triple(v.color, v.containerColor, severity.pdfTag)
    }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = color,
        )
    }
}

@Composable
fun StatusPill(
    status: InspectionStatus,
    modifier: Modifier = Modifier,
) {
    val isDone = status == InspectionStatus.COMPLETED
    val fg = if (isDone) PassTeal else MaterialTheme.colorScheme.secondary
    val bg = if (isDone) PassTealBg else MaterialTheme.colorScheme.secondaryContainer
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = bg,
        modifier = modifier,
    ) {
        Text(
            text = status.label.uppercase(Locale.US),
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = fg,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@Composable
fun MetricCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = modifier
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp)),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(20.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(accent),
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun EmptyStatePanel(
    title: String,
    body: String,
    illustrationRes: Int? = null,
    illustrationDesc: String? = null,
    icon: ImageVector? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (illustrationRes != null) {
            val previewPainter = if (LocalInspectionMode.current) {
                painterResource(illustrationRes)
            } else {
                null
            }
            AsyncImage(
                model = illustrationRes,
                contentDescription = illustrationDesc,
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth(0.85f)
                    .height(180.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant,
                        RoundedCornerShape(20.dp),
                    ),
            )
        } else if (icon != null) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(30.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (actionLabel != null && onAction != null) {
            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = onAction,
                shape = RoundedCornerShape(12.dp),
            ) {
                Text(actionLabel)
            }
        }
    }
}

fun formatShortDate(date: Date): String =
    SimpleDateFormat("MMM d, yyyy", Locale.US).format(date)

fun formatFileSize(bytes: Long): String = when {
    bytes >= 1_048_576 -> String.format(Locale.US, "%.1f MB", bytes / 1_048_576f)
    bytes >= 1_024 -> "${bytes / 1_024} KB"
    else -> "$bytes B"
}
