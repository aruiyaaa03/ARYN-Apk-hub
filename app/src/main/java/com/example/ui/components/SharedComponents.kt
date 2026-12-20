package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.LaptopMac
import androidx.compose.material.icons.filled.PhoneIphone
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.MarketplaceLogic
import com.example.ui.theme.ArynAmberDark
import com.example.ui.theme.ArynCobaltDark
import com.example.ui.theme.ArynCyan
import com.example.ui.theme.ArynCrimsonDark
import com.example.ui.theme.ArynEmeraldDark
import com.example.ui.theme.PlatformAndroid
import com.example.ui.theme.PlatformIos
import com.example.ui.theme.PlatformLinux
import com.example.ui.theme.PlatformMacOs
import com.example.ui.theme.PlatformWindows

@Composable
fun ArynLogoMark(size: Dp = 32.dp, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.24f))
            .background(Color(0xFF0A0D14)),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.aryn_brand_logo),
            contentDescription = stringResource(R.string.cd_brand_logo),
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(size * 0.9f)
        )
    }
}

@Composable
fun AppArtworkTile(
    iconKey: String?,
    appName: String,
    size: Dp = 56.dp,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(size * 0.24f)
    val customBitmap = remember(iconKey) {
        if (iconKey != null && iconKey.startsWith("data:image/")) {
            val commaIdx = iconKey.indexOf(',')
            if (commaIdx > 0 && commaIdx < iconKey.length - 1) {
                runCatching {
                    val bytes = Base64.decode(iconKey.substring(commaIdx + 1), Base64.DEFAULT)
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                }.getOrNull()
            } else null
        } else null
    }
    if (customBitmap != null) {
        Image(
            bitmap = customBitmap,
            contentDescription = "$appName logo",
            contentScale = ContentScale.Crop,
            modifier = modifier.size(size).clip(shape)
        )
        return
    }
    when (iconKey) {
        "photo_editor" -> Image(
            painter = painterResource(id = R.drawable.img_app_photo_editor_1797669001212),
            contentDescription = "$appName icon",
            contentScale = ContentScale.Crop,
            modifier = modifier.size(size).clip(shape)
        )
        "code_studio" -> Image(
            painter = painterResource(id = R.drawable.img_app_code_studio_1797669001910),
            contentDescription = "$appName icon",
            contentScale = ContentScale.Crop,
            modifier = modifier.size(size).clip(shape)
        )
        else -> {
            val (icon, colors) = when (iconKey) {
                "vault" -> Icons.Filled.Security to listOf(Color(0xFF065F46), ArynEmeraldDark)
                "bridge" -> Icons.Filled.SwapHoriz to listOf(Color(0xFF1E3A8A), ArynCyan)
                "dev" -> Icons.Filled.Code to listOf(Color(0xFF312E81), ArynCobaltDark)
                else -> {
                    val palette = listOf(
                        listOf(Color(0xFF312E81), ArynCobaltDark),
                        listOf(Color(0xFF065F46), ArynEmeraldDark),
                        listOf(Color(0xFF78350F), ArynAmberDark),
                        listOf(Color(0xFF0C4A6E), ArynCyan)
                    )
                    Icons.Filled.Apps to palette[kotlin.math.abs(appName.hashCode()) % palette.size]
                }
            }
            Box(
                modifier = modifier
                    .size(size)
                    .clip(shape)
                    .background(Brush.linearGradient(colors)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = "$appName icon",
                    tint = Color.White,
                    modifier = Modifier.size(size * 0.52f)
                )
            }
        }
    }
}

fun platformColorAndIcon(platform: String): Pair<Color, ImageVector> =
    when (platform.lowercase()) {
        "android" -> PlatformAndroid to Icons.Filled.Android
        "windows" -> PlatformWindows to Icons.Filled.DesktopWindows
        "macos" -> PlatformMacOs to Icons.Filled.LaptopMac
        "linux" -> PlatformLinux to Icons.Filled.Terminal
        "ios" -> PlatformIos to Icons.Filled.PhoneIphone
        else -> ArynCobaltDark to Icons.Filled.Apps
    }

@Composable
fun PlatformBadge(platform: String, compact: Boolean = true) {
    val (color, icon) = platformColorAndIcon(platform)
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = if (compact) 6.dp else 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = MarketplaceLogic.formatPlatformLabel(platform),
                tint = color,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = if (compact) {
                    MarketplaceLogic.formatPlatformLabel(platform).take(7)
                } else {
                    MarketplaceLogic.formatPlatformLabel(platform)
                },
                style = MaterialTheme.typography.labelSmall,
                color = color,
                maxLines = 1
            )
        }
    }
}

@Composable
fun VerifiedBadge(modifier: Modifier = Modifier) {
    Icon(
        imageVector = Icons.Filled.Verified,
        contentDescription = "Verified application",
        tint = MaterialTheme.colorScheme.secondary,
        modifier = modifier.size(16.dp)
    )
}

@Composable
fun StatusPill(status: String, modifier: Modifier = Modifier) {
    val color = when (status.lowercase()) {
        "published", "approved", "verified", "active", "paid" -> ArynEmeraldDark
        "pending", "pending_review", "changes_requested" -> ArynAmberDark
        "rejected", "suspended", "expired" -> ArynCrimsonDark
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.4f)),
        modifier = modifier
    ) {
        Text(
            text = MarketplaceLogic.formatStatusLabel(status),
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            maxLines = 1
        )
    }
}

@Composable
fun BdtPriceChip(pricingType: String, priceBdt: Double) {
    val isPaid = pricingType == "paid" && priceBdt > 0.0
    val color = if (isPaid) ArynAmberDark else ArynEmeraldDark
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = color.copy(alpha = 0.15f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.4f))
    ) {
        Text(
            text = if (isPaid) MarketplaceLogic.formatBdt(priceBdt) else "FREE",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            maxLines = 1
        )
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    action: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        action?.invoke()
    }
}

@Composable
fun StatCard(
    label: String,
    value: String,
    accent: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = accent,
                maxLines = 1
            )
        }
    }
}

@Composable
fun EmptyStateView(
    icon: ImageVector,
    title: String,
    subtitle: String,
    action: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Column(
            modifier = Modifier.padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (action != null) {
                Spacer(modifier = Modifier.height(4.dp))
                action()
            }
        }
    }
}

@Composable
fun CopyablePaymentRow(
    label: String,
    number: String,
    enabled: Boolean,
    onCopied: (String) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    Surface(
        shape = MaterialTheme.shapes.small,
        color = if (enabled) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = if (enabled && number.isNotBlank()) number else "Currently unavailable",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (enabled) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (enabled && number.isNotBlank()) {
                IconButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(number))
                        onCopied("$label number copied")
                    }
                ) {
                    Icon(
                        imageVector = Icons.Filled.ContentCopy,
                        contentDescription = stringResource(R.string.action_copy),
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            } else {
                Spacer(modifier = Modifier.width(12.dp))
                StatusPill(status = "disabled")
                Spacer(modifier = Modifier.width(8.dp))
            }
        }
    }
}
