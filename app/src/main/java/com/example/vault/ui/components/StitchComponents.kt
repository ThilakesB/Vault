package com.example.vault.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import com.example.vault.domain.MoneyFormatter
import com.example.vault.domain.PartnerShareSlice
import com.example.vault.ui.theme.StatusAmber
import com.example.vault.ui.theme.StatusGreen
import com.example.vault.ui.theme.StitchInk
import com.example.vault.ui.theme.StitchMist
import com.example.vault.ui.theme.StitchSlate
import com.example.vault.ui.theme.StitchVermilion
import java.util.Locale

fun openPhoneDialer(context: Context, phoneNumber: String) {
    val clean = phoneNumber.trim()
    if (clean.isBlank()) return
    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean"))
    context.startActivity(intent)
}

/**
 * Exact Stitch chamfered top-right cut:
 * polygon(0 0, calc(100% - 24px) 0, 100% 24px, 100% 100%, 0 100%)
 */
class ChamferShape(private val cutSize: Dp = 24.dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val cutPx = with(density) { cutSize.toPx() }.coerceAtMost(minOf(size.width, size.height) / 2f)
        val path = Path().apply {
            moveTo(0f, 0f)
            lineTo(size.width - cutPx, 0f)
            lineTo(size.width, cutPx)
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
        }
        return Outline.Generic(path)
    }
}

@Composable
fun StitchTopBar(
    onLockClick: () -> Unit,
    metaText: String = "OWNER / 09 DEC · P1"
) {
    Column(modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "vault.",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp,
                color = MaterialTheme.colorScheme.onBackground
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = metaText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.4.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                IconButton(onClick = onLockClick, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Default.Lock, contentDescription = "Lock app", tint = MaterialTheme.colorScheme.onBackground)
                }
            }
        }
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outline)
    }
}

@Composable
fun StitchSubHeader(
    backLabel: String,
    metaText: String,
    onBack: () -> Unit,
    trailingAction: (@Composable () -> Unit)? = null
) {
    Column(modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.clickable(onClick = onBack).padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.onBackground)
                Text(backLabel.uppercase(), fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
            }
            if (trailingAction != null) {
                trailingAction()
            } else {
                Text(
                    text = metaText,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 8.dp)
                )
            }
        }
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outline)
    }
}

@Composable
fun StitchPageHeader(
    eyebrow: String,
    title: String,
    actionLabel: String? = null,
    actionIcon: ImageVector = Icons.Default.Add,
    onActionClick: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                modifier = Modifier
                    .padding(top = 6.dp)
                    .width(4.dp)
                    .height(22.dp)
                    .background(StitchVermilion)
            )
            Column {
                Text(
                    text = eyebrow.uppercase(),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = title,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Medium,
                    lineHeight = 32.sp,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
        }
        if (actionLabel != null && onActionClick != null) {
            Button(
                onClick = onActionClick,
                shape = RectangleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Text(actionLabel.uppercase(), fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
                Spacer(Modifier.width(6.dp))
                Icon(actionIcon, contentDescription = null, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
fun StitchCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    hasBorder: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier,
        shape = RectangleShape,
        color = containerColor,
        border = if (hasBorder) BorderStroke(1.dp, MaterialTheme.colorScheme.outline) else null
    ) {
        Column(content = content)
    }
}

@Composable
fun ChamferedHeroCard(
    eyebrow: String,
    bigValue: String,
    subtitle: String? = null,
    progressFraction: Float? = null,
    progressFooterLeft: String? = null,
    progressFooterRight: String? = null,
    onClick: (() -> Unit)? = null
) {
    val modifier = Modifier
        .fillMaxWidth()
        .clip(ChamferShape(24.dp))
        .background(StitchVermilion)
        .let { if (onClick != null) it.clickable(onClick = onClick) else it }
        .padding(20.dp)

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(eyebrow.uppercase(), fontSize = 11.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.5.sp, color = StitchInk)
            Icon(Icons.Default.NorthEast, contentDescription = null, tint = StitchInk, modifier = Modifier.size(18.dp))
        }
        Text(bigValue, fontSize = 32.sp, fontWeight = FontWeight.Medium, letterSpacing = (-0.6).sp, color = StitchInk)
        if (progressFraction != null) {
            Box(Modifier.fillMaxWidth().height(8.dp).background(StitchInk.copy(alpha = 0.18f))) {
                Box(Modifier.fillMaxWidth(progressFraction.coerceIn(0f, 1f)).fillMaxHeight().background(StitchInk))
            }
        }
        if (progressFooterLeft != null || progressFooterRight != null) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(progressFooterLeft ?: "", fontSize = 11.sp, fontWeight = FontWeight.Medium, color = StitchInk)
                Text(progressFooterRight ?: "", fontSize = 11.sp, fontWeight = FontWeight.Medium, color = StitchInk)
            }
        }
        if (subtitle != null) {
            Text(subtitle, fontSize = 15.sp, color = StitchInk)
        }
    }
}

private val PieSlicePalette = listOf(
    StitchVermilion,
    StitchInk,
    StatusGreen,
    StatusAmber,
    Color(0xFF2563EB),
    Color(0xFF7C3AED),
    Color(0xFF0D9488),
    StitchSlate
)

@Composable
fun PartnerSharePieChart(
    slices: List<PartnerShareSlice>,
    totalPoolPaise: Long,
    onPartnerClick: (String) -> Unit = {}
) {
    val separatorColor = MaterialTheme.colorScheme.surface
    StitchCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("OVERALL PARTNER SHARE · PIE CHART", fontSize = 11.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("${slices.size} PARTNERS", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            }

            if (slices.isEmpty() || totalPoolPaise <= 0L) {
                Text("Add partner contributions to display the share pie chart.", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.size(200.dp)) {
                        var startAngle = -90f
                        slices.forEachIndexed { index, slice ->
                            val color = PieSlicePalette[index % PieSlicePalette.size]
                            drawArc(
                                color = color,
                                startAngle = startAngle,
                                sweepAngle = slice.sweepAngleDegrees,
                                useCenter = true
                            )
                            drawArc(
                                color = separatorColor,
                                startAngle = startAngle,
                                sweepAngle = slice.sweepAngleDegrees,
                                useCenter = true,
                                style = Stroke(width = 2.dp.toPx())
                            )
                            startAngle += slice.sweepAngleDegrees
                        }
                        // Inner cutout for clean editorial donut center
                        drawCircle(
                            color = separatorColor,
                            radius = size.minDimension * 0.28f
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("POOL", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            MoneyFormatter.formatPaise(totalPoolPaise, alwaysShowPaise = false),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outline)

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    slices.forEachIndexed { index, slice ->
                        val color = PieSlicePalette[index % PieSlicePalette.size]
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onPartnerClick(slice.partnerId) }
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                                Box(Modifier.size(12.dp).background(color))
                                Text(slice.partnerName, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    MoneyFormatter.formatPaise(slice.holdingPaise, alwaysShowPaise = true),
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    String.format(Locale.US, "%.2f%%", slice.sharePercent),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StitchBottomBar(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit
) {
    val tabs = listOf(
        Triple("DASHBOARD", Icons.Default.Dashboard, 0),
        Triple("PARTNERS", Icons.Default.Groups, 1),
        Triple("CUSTOMERS", Icons.Default.Person, 2),
        Triple("MORE", Icons.Default.Menu, 3)
    )
    Surface(
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().navigationBarsPadding(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            tabs.forEach { (label, icon, idx) ->
                val isSelected = selectedTab == idx
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onSelectTab(idx) },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp)
                            .background(if (isSelected) StitchVermilion else Color.Transparent)
                    )
                    Column(
                        modifier = Modifier.padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            modifier = Modifier.size(20.dp),
                            tint = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = label,
                            fontSize = 10.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PhoneClickRow(
    label: String,
    phoneNumber: String,
    modifier: Modifier = Modifier
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    Row(
        modifier = modifier
            .clickable(enabled = phoneNumber.isNotBlank()) { openPhoneDialer(context, phoneNumber) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(Icons.Default.Call, contentDescription = "Call $label", modifier = Modifier.size(16.dp), tint = StitchVermilion)
        Text(
            text = if (phoneNumber.isNotBlank()) phoneNumber else "No phone",
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = if (phoneNumber.isNotBlank()) StitchVermilion else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun savePickedPhotoToInternalStorage(context: Context, uri: Uri): String? {
    return runCatching {
        val photosDir = File(context.filesDir, "photos").apply { mkdirs() }
        val outFile = File(photosDir, "${UUID.randomUUID()}.jpg")
        val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream)
        } ?: return null
        val maxSide = 512
        val scale = minOf(maxSide.toFloat() / decoded.width, maxSide.toFloat() / decoded.height, 1f)
        val scaled = if (scale < 1f) {
            Bitmap.createScaledBitmap(decoded, (decoded.width * scale).toInt().coerceAtLeast(1), (decoded.height * scale).toInt().coerceAtLeast(1), true)
        } else {
            decoded
        }
        FileOutputStream(outFile).use { out ->
            scaled.compress(Bitmap.CompressFormat.JPEG, 85, out)
        }
        outFile.absolutePath
    }.getOrNull()
}

@Composable
fun ProfileAvatar(
    name: String,
    photoUri: String,
    size: Dp = 44.dp
) {
    val context = LocalContext.current
    val imageBitmap by produceState<ImageBitmap?>(initialValue = null, key1 = photoUri) {
        value = if (photoUri.isBlank()) null else withContext(Dispatchers.IO) {
            runCatching {
                val file = File(photoUri)
                if (file.exists()) {
                    BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
                } else {
                    context.contentResolver.openInputStream(Uri.parse(photoUri))?.use {
                        BitmapFactory.decodeStream(it)?.asImageBitmap()
                    }
                }
            }.getOrNull()
        }
    }

    val initials = name.split(" ")
        .mapNotNull { it.firstOrNull()?.uppercaseChar() }
        .take(2)
        .joinToString("")
        .ifBlank { "?" }

    val loaded = imageBitmap
    if (loaded != null) {
        Image(
            bitmap = loaded,
            contentDescription = "$name photo",
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(size)
        )
    } else {
        Box(
            modifier = Modifier.size(size).background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = initials,
                color = MaterialTheme.colorScheme.onPrimary,
                fontSize = (size.value * 0.4f).sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
fun PhotoPickerRow(
    label: String,
    photoUri: String,
    onPhotoPicked: (String) -> Unit
) {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val savedPath = savePickedPhotoToInternalStorage(context, uri)
            if (savedPath != null) {
                onPhotoPicked(savedPath)
            }
        }
    }

    StitchCard(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (photoUri.isNotBlank()) {
                    ProfileAvatar(name = label, photoUri = photoUri, size = 48.dp)
                } else {
                    Box(
                        modifier = Modifier.size(48.dp).background(StitchMist),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.PhotoCamera, contentDescription = null, tint = StitchInk)
                    }
                }
                Column {
                    Text(label, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    Text(
                        if (photoUri.isNotBlank()) "Photo selected" else "Tap Upload to choose",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (photoUri.isNotBlank()) {
                    TextButton(onClick = { onPhotoPicked("") }) {
                        Text("REMOVE", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Button(
                    onClick = {
                        launcher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    shape = RectangleShape
                ) {
                    Text(if (photoUri.isNotBlank()) "CHANGE" else "UPLOAD", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
