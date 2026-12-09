package com.mskaraoglu.passwordvault.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.mskaraoglu.passwordvault.domain.model.PasswordStrength
import com.mskaraoglu.passwordvault.domain.model.Platform
import com.mskaraoglu.passwordvault.ui.theme.*
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Sade, okunabilir ve tek dokunuşla kopyalama destekli Platform Kartı.
 */
@Composable
fun PlatformCard(
    platform: Platform,
    onCardClick: () -> Unit,
    onQuickCopyPassword: () -> Unit,
    onQuickCopyUsername: () -> Unit,
    onFavoriteClick: () -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showMenu by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    Card(
        onClick = onCardClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp, pressedElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PlatformLogo(
                platform = platform,
                modifier = Modifier.size(50.dp)
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = platform.platformName,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                val subtitle = platform.username.ifBlank { platform.email }
                if (subtitle.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CategoryChip(platform = platform)

                    if (platform.oldPasswordCount > 0) {
                        PasswordCountBadge(count = platform.oldPasswordCount)
                    }

                    if (platform.totpSecret.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                        ) {
                            Text(
                                text = "2FA",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                ),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    StrengthIndicator(
                        strength = platform.passwordStrength,
                        compact = true
                    )
                }
            }

            Spacer(modifier = Modifier.width(6.dp))

            // Tek dokunuşla şifre kopyala (en sık kullanılan aksiyon)
            FilledTonalIconButton(
                onClick = onQuickCopyPassword,
                modifier = Modifier.size(40.dp),
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    contentColor = MaterialTheme.colorScheme.primary
                )
            ) {
                Icon(
                    imageVector = Icons.Outlined.ContentCopy,
                    contentDescription = "Şifreyi Kopyala",
                    modifier = Modifier.size(18.dp)
                )
            }

            // Favori + Ek aksiyon menüsü
            Box {
                IconButton(
                    onClick = { showMenu = true },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = "Seçenekler",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }

                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false }
                ) {
                    DropdownMenuItem(
                        text = { Text(if (platform.isFavorite) "Favoriden Çıkar" else "Favorilere Ekle") },
                        leadingIcon = {
                            Icon(
                                if (platform.isFavorite) Icons.Filled.Star else Icons.Outlined.StarOutline,
                                null,
                                tint = if (platform.isFavorite) GoldAccent else MaterialTheme.colorScheme.onSurface
                            )
                        },
                        onClick = {
                            showMenu = false
                            onFavoriteClick()
                        }
                    )
                    if (platform.username.isNotBlank() || platform.email.isNotBlank()) {
                        DropdownMenuItem(
                            text = { Text("Kullanıcı Adını Kopyala") },
                            leadingIcon = { Icon(Icons.Outlined.Person, null) },
                            onClick = {
                                showMenu = false
                                onQuickCopyUsername()
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Düzenle") },
                        leadingIcon = { Icon(Icons.Outlined.Edit, null) },
                        onClick = {
                            showMenu = false
                            onEditClick()
                        }
                    )
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text("Çöp Kutusuna Taşı", color = MaterialTheme.colorScheme.error) },
                        leadingIcon = {
                            Icon(
                                Icons.Outlined.DeleteOutline,
                                null,
                                tint = MaterialTheme.colorScheme.error
                            )
                        },
                        onClick = {
                            showMenu = false
                            showDeleteDialog = true
                        }
                    )
                }
            }
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            icon = { Icon(Icons.Filled.DeleteOutline, null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Çöp Kutusuna Taşı") },
            text = { Text("\"${platform.platformName}\" kaydı çöp kutusuna taşınacak ve 30 gün boyunca geri yüklenebilir.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        onDeleteClick()
                    }
                ) {
                    Text("Taşı", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("İptal") }
            }
        )
    }
}

@Composable
fun PlatformLogo(
    platform: Platform,
    modifier: Modifier = Modifier
) {
    val categoryColor = remember(platform.categoryColorHex) {
        runCatching { Color(android.graphics.Color.parseColor(platform.categoryColorHex)) }
            .getOrNull()
    }
    val tint = categoryColor ?: MaterialTheme.colorScheme.primary

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(
                        tint.copy(alpha = 0.18f),
                        tint.copy(alpha = 0.08f)
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        if (!platform.logoPath.isNullOrBlank()) {
            AsyncImage(
                model = File(platform.logoPath),
                contentDescription = platform.platformName,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            val icon = VaultIconCatalog.resolveIcon(platform.iconName)
            if (icon != null && platform.iconName != "lock") {
                Icon(
                    imageVector = icon,
                    contentDescription = platform.platformName,
                    tint = tint,
                    modifier = Modifier.size(24.dp)
                )
            } else {
                Text(
                    text = platform.platformName.take(1).uppercase(),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.ExtraBold,
                        color = tint,
                        fontSize = 20.sp
                    )
                )
            }
        }
    }
}

@Composable
fun CategoryChip(
    platform: Platform,
    modifier: Modifier = Modifier
) {
    val categoryColor = try {
        Color(android.graphics.Color.parseColor(platform.categoryColorHex))
    } catch (e: Exception) {
        MaterialTheme.colorScheme.primary
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        color = categoryColor.copy(alpha = 0.14f)
    ) {
        Text(
            text = platform.categoryName,
            style = MaterialTheme.typography.labelSmall.copy(
                color = categoryColor,
                fontWeight = FontWeight.SemiBold
            ),
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun PasswordCountBadge(count: Int, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.History,
                contentDescription = null,
                modifier = Modifier.size(11.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "$count geçmiş",
                style = MaterialTheme.typography.labelSmall.copy(
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
        }
    }
}

@Composable
fun StrengthIndicator(
    strength: PasswordStrength,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val color = when (strength) {
        PasswordStrength.VERY_WEAK -> StrengthVeryWeak
        PasswordStrength.WEAK -> StrengthWeak
        PasswordStrength.MEDIUM -> StrengthMedium
        PasswordStrength.STRONG -> StrengthStrong
        PasswordStrength.VERY_STRONG -> StrengthVeryStrong
    }

    if (compact) {
        Row(
            modifier = modifier,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(5) { index ->
                val filled = index < when (strength) {
                    PasswordStrength.VERY_WEAK -> 1
                    PasswordStrength.WEAK -> 2
                    PasswordStrength.MEDIUM -> 3
                    PasswordStrength.STRONG -> 4
                    PasswordStrength.VERY_STRONG -> 5
                }
                Box(
                    modifier = Modifier
                        .size(width = 6.dp, height = 4.dp)
                        .clip(CircleShape)
                        .background(if (filled) color else color.copy(alpha = 0.2f))
                )
            }
        }
    } else {
        Row(
            modifier = modifier,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LinearProgressIndicator(
                progress = { strength.score / 100f },
                modifier = Modifier
                    .weight(1f)
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = color,
                trackColor = color.copy(alpha = 0.2f)
            )
            Text(
                text = strength.label,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = color,
                    fontWeight = FontWeight.SemiBold
                )
            )
        }
    }
}

fun formatShortDate(timestamp: Long): String {
    val sdf = SimpleDateFormat("dd MMM yyyy", Locale("tr", "TR"))
    return sdf.format(Date(timestamp))
}
