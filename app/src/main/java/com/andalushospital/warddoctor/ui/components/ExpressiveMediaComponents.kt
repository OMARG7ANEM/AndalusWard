package com.andalushospital.warddoctor.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.andalushospital.warddoctor.ui.i18n.L10n
import com.andalushospital.warddoctor.ui.i18n.Text
import com.andalushospital.warddoctor.ui.theme.ClinicalPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.sin

/**
 * PixelPlayer-inspired Expressive Wavy Loading Bar:
 * Draws a fluid animated sinusoidal progress wave while AI models think & stream results.
 */
@Composable
fun ExpressiveWavyLoadingBar(
    modifier: Modifier = Modifier,
    waveColor: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
) {
    val infinite = rememberInfiniteTransition(label = "expressive_wavy")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(14.dp)
    ) {
        val midY = size.height / 2f
        val amp = size.height * 0.28f
        val wavelength = 36.dp.toPx().coerceAtLeast(24f)

        // Subtle base track
        drawLine(
            color = trackColor,
            start = Offset(0f, midY),
            end = Offset(size.width, midY),
            strokeWidth = 3.dp.toPx(),
            cap = StrokeCap.Round
        )

        val path = Path()
        val stepPx = 3f
        var x = 0f
        var first = true
        while (x <= size.width) {
            val y = midY + sin((x / wavelength) * (2f * PI).toFloat() - phase) * amp
            if (first) {
                path.moveTo(x, y)
                first = false
            } else {
                path.lineTo(x, y)
            }
            x += stepPx
        }
        drawPath(
            path = path,
            color = waveColor,
            style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

/**
 * PixelPlayer-Grade Material 3 Expressive Voice Studio Card:
 * - 26-bar Canvas spring-reactive symmetric audio equalizer waveform
 * - Concentric pulsing recording halo + morphing Record Circle <-> Stop Squircle button
 * - Live MM:SS badge + 1-tap Voice Mode Switcher (General Ward Command vs WhatsApp Consult Request!)
 */
@Composable
fun ExpressiveVoiceStudioCard(
    isRecording: Boolean,
    recordSeconds: Int,
    waveBars: List<Float>,
    consultFocusMode: Boolean,
    onConsultFocusChange: (Boolean) -> Unit,
    onToggleRecord: () -> Unit,
    onCancelRecord: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ar = L10n.isArabic
    val infinite = rememberInfiniteTransition(label = "voice_studio")
    val breathPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "breath_phase"
    )
    val haloScale by infinite.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.28f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "halo_scale"
    )
    val haloAlpha by infinite.animateFloat(
        initialValue = 0.34f,
        targetValue = 0.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "halo_alpha"
    )

    val btnCorner by animateDpAsState(
        targetValue = if (isRecording) 24.dp else 46.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "mic_morph_corner"
    )
    val btnColor by animateColorAsState(
        targetValue = if (isRecording) ClinicalPalette.criticalFg else MaterialTheme.colorScheme.primary,
        animationSpec = tween(240),
        label = "mic_color"
    )
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessHigh),
        label = "mic_press_scale"
    )

    val cardBg by animateColorAsState(
        targetValue = if (isRecording) {
            ClinicalPalette.criticalBg.copy(alpha = 0.22f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        animationSpec = tween(280),
        label = "studio_card_bg"
    )

    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.tertiary
    val criticalColor = ClinicalPalette.criticalFg
    val idleBarColor = MaterialTheme.colorScheme.outlineVariant

    Card(
        colors = CardDefaults.cardColors(containerColor = cardBg),
        shape = RoundedCornerShape(28.dp),
        border = BorderStroke(
            width = if (isRecording) 1.5.dp else 1.dp,
            color = if (isRecording) criticalColor.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        ),
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1-Tap Voice Mode Pill Selector: General Ward Command vs WhatsApp Consult + Monthly Call Ladder!
            ExpressiveConnectedToggleRow(
                labels = listOf(
                    if (ar) "أوامر ومتابعة الحالات" else "Ward Command",
                    if (ar) "طلب عرض واتساب" else "WhatsApp Consult"
                ),
                selectedIndex = if (consultFocusMode) 1 else 0,
                onSelect = { idx -> if (!isRecording) onConsultFocusChange(idx == 1) }
            )

            // Studio Title & Contextual Hint
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    if (consultFocusMode) Icons.Rounded.SupportAgent else Icons.Rounded.GraphicEq,
                    contentDescription = null,
                    tint = if (isRecording) criticalColor else primaryColor,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = if (consultFocusMode) {
                        if (ar) "تسجيل طلب عرض بصيغة جروب الأندلس + جدول الاستشاريين"
                        else "Voice Consult Request + Ordered Call Ladder"
                    } else {
                        if (ar) "أوامر صوتية ذكية (عربي مصري + مصطلحات طبية)"
                        else "Arabic + English Ward Voice Studio"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Text(
                text = if (consultFocusMode) {
                    if (ar) "قل مثلاً: \"محتاج عرض باطنة لغرفة 612\" — هيظهرلك استشاريي اليوم بالترتيب بأرقامهم وتتواصل معاهم واحد ورا التاني وبعدين يجهزلك رسالة الواتساب فوراً!"
                    else "Say e.g. \"Need Internal Medicine consult for Room 612\" — shows today's ordered consultants with phones & generates the exact WhatsApp message!"
                } else {
                    if (ar) "تكلّم بطبيعتك واذكر رقم الغرفة أو اسم المريض — الذكاء الاصطناعي يضيف كل التفاصيل والتاسكات بالعربي ويعرضلك بوكس تأكيد مرتب."
                    else "Speak naturally with room number or patient name — extracts vitals, meds, orders & Arabic tasks into a neat confirmation box."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // PixelPlayer 26-bar Symmetric Expressive Canvas Waveform!
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.85f),
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(74.dp)
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    val barCount = 26
                    val gap = 4.dp.toPx()
                    val barWidth = ((size.width - gap * (barCount - 1)) / barCount).coerceAtLeast(3.dp.toPx())
                    val centerY = size.height / 2f
                    val maxHalfH = size.height * 0.46f

                    for (i in 0 until barCount) {
                        val normPos = (i.toFloat() / (barCount - 1)) // 0..1
                        val envelope = sin(normPos * PI).toFloat().coerceIn(0.28f, 1f)
                        val level = if (isRecording) {
                            val srcIdx = if (waveBars.isEmpty()) 0 else (i * waveBars.size / barCount).coerceIn(0, waveBars.lastIndex)
                            val micAmp = waveBars.getOrElse(srcIdx) { 0.35f }
                            val ripple = 0.14f * sin(breathPhase * 2.2f + i * 0.55f).toFloat()
                            ((micAmp * 0.86f + 0.16f + ripple) * envelope).coerceIn(0.14f, 1f)
                        } else {
                            val idleWave = 0.16f + 0.08f * sin(breathPhase + i * 0.42f).toFloat()
                            (idleWave * envelope).coerceIn(0.08f, 0.28f)
                        }
                        val halfH = (maxHalfH * level).coerceAtLeast(3.dp.toPx())
                        val left = i * (barWidth + gap)
                        val barBrush = if (isRecording) {
                            Brush.verticalGradient(
                                colors = listOf(criticalColor, primaryColor, secondaryColor),
                                startY = centerY - halfH,
                                endY = centerY + halfH
                            )
                        } else {
                            Brush.verticalGradient(
                                colors = listOf(
                                    primaryColor.copy(alpha = 0.36f),
                                    idleBarColor.copy(alpha = 0.65f)
                                ),
                                startY = centerY - halfH,
                                endY = centerY + halfH
                            )
                        }
                        drawRoundRect(
                            brush = barBrush,
                            topLeft = Offset(left, centerY - halfH),
                            size = Size(barWidth, halfH * 2f),
                            cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                        )
                    }
                }
            }

            // Live Recording Timer Pill
            AnimatedVisibility(
                visible = isRecording,
                enter = fadeIn() + scaleIn(initialScale = 0.9f),
                exit = fadeOut() + scaleOut(targetScale = 0.9f)
            ) {
                val mins = recordSeconds / 60
                val secs = recordSeconds % 60
                Surface(
                    color = ClinicalPalette.criticalBg,
                    contentColor = ClinicalPalette.criticalFg,
                    shape = CircleShape
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .scale(0.85f + haloAlpha)
                                .clip(CircleShape)
                                .background(ClinicalPalette.criticalFg)
                        )
                        Text(
                            text = if (ar) "جاري التسجيل  %02d:%02d  • اضغط إيقاف للتحليل".format(mins, secs)
                            else "Recording  %02d:%02d  • Tap Stop to Analyze".format(mins, secs),
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = FontFamily.Monospace),
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }

            // Expressive Morphing Mic / Stop Button with Concentric Halo
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(116.dp)
            ) {
                if (isRecording) {
                    Box(
                        modifier = Modifier
                            .size(92.dp)
                            .scale(haloScale)
                            .clip(CircleShape)
                            .background(criticalColor.copy(alpha = haloAlpha))
                    )
                    Box(
                        modifier = Modifier
                            .size(92.dp)
                            .scale(1.06f + (haloScale - 1f) * 0.45f)
                            .clip(CircleShape)
                            .background(criticalColor.copy(alpha = haloAlpha * 1.4f))
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(98.dp)
                            .clip(CircleShape)
                            .background(primaryColor.copy(alpha = 0.12f))
                    )
                }

                Surface(
                    onClick = onToggleRecord,
                    interactionSource = interactionSource,
                    shape = RoundedCornerShape(btnCorner),
                    color = btnColor,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shadowElevation = if (isRecording) 10.dp else 6.dp,
                    modifier = Modifier
                        .size(84.dp)
                        .scale(pressScale)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        AnimatedContent(
                            targetState = isRecording,
                            transitionSpec = {
                                (fadeIn(tween(160)) + scaleIn(initialScale = 0.7f)) togetherWith
                                    (fadeOut(tween(120)) + scaleOut(targetScale = 0.7f))
                            },
                            label = "mic_icon_morph"
                        ) { rec ->
                            Icon(
                                if (rec) Icons.Rounded.Stop else Icons.Rounded.Mic,
                                contentDescription = if (rec) "Stop Recording" else "Start Recording",
                                modifier = Modifier.size(38.dp)
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(visible = isRecording) {
                TextButton(onClick = onCancelRecord) {
                    Text(
                        if (ar) "إلغاء التسجيل" else "Cancel Recording",
                        fontWeight = FontWeight.Bold,
                        color = ClinicalPalette.criticalFg
                    )
                }
            }
        }
    }
}

/**
 * Loads a clean memory-safe thumbnail (Image OR PDF Page 1) on Dispatchers.IO so doctors see
 * REAL paper previews instead of ugly filenames!
 */
private suspend fun loadUriThumbnailBitmap(context: Context, uri: Uri, maxEdge: Int = 360): Pair<ImageBitmap?, Boolean> =
    withContext(Dispatchers.IO) {
        val mime = runCatching { context.contentResolver.getType(uri).orEmpty() }.getOrDefault("")
        val isPdf = mime.contains("pdf", ignoreCase = true) || uri.toString().lowercase().endsWith(".pdf")
        if (isPdf) {
            val bmp = runCatching {
                context.contentResolver.openFileDescriptor(uri, "r")?.use { fd ->
                    android.graphics.pdf.PdfRenderer(fd).use { renderer ->
                        if (renderer.pageCount <= 0) return@use null
                        renderer.openPage(0).use { page ->
                            val scale = (maxEdge.toFloat() / maxOf(page.width, page.height).coerceAtLeast(1)).coerceIn(0.4f, 2f)
                            val out = Bitmap.createBitmap(
                                (page.width * scale).toInt().coerceAtLeast(1),
                                (page.height * scale).toInt().coerceAtLeast(1),
                                Bitmap.Config.ARGB_8888
                            )
                            out.eraseColor(android.graphics.Color.WHITE)
                            page.render(out, null, null, android.graphics.pdf.PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            out.asImageBitmap()
                        }
                    }
                }
            }.getOrNull()
            return@withContext bmp to true
        }

        val bmp = runCatching {
            val rotation = runCatching {
                context.contentResolver.openInputStream(uri)?.use { st ->
                    when (ExifInterface(st).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                        ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                        ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                        ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                        else -> 0f
                    }
                } ?: 0f
            }.getOrDefault(0f)

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            val maxDim = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
            var sample = 1
            while (maxDim / sample > maxEdge * 2) sample *= 2

            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val decoded = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            } ?: return@runCatching null

            val rotated = if (rotation != 0f) {
                val m = Matrix().apply { postRotate(rotation) }
                Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, m, true)
                    .also { if (it !== decoded) decoded.recycle() }
            } else decoded
            rotated.asImageBitmap()
        }.getOrNull()
        bmp to false
    }

/**
 * Horizontal Real-Thumbnail Preview Gallery for attached hospital sheets / PDFs with 1-tap Remove
 * AND Full-Screen Pinch-to-Zoom Lightbox Preview!
 */
@Composable
fun ImageThumbnailPreviewRow(
    uris: List<Uri>,
    onRemoveAt: ((Int) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (uris.isEmpty()) return
    val ar = L10n.isArabic
    val context = LocalContext.current
    var zoomUri by remember { mutableStateOf<Uri?>(null) }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (ar) "معاينة الصور المرفقة (${uris.size}) — اضغط على أي صورة للتكبير"
                else "Attached Previews (${uris.size}) — Tap to zoom",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(vertical = 2.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            itemsIndexed(uris, key = { idx, u -> "${u}_$idx" }) { idx, uri ->
                val thumbState by produceState<Pair<ImageBitmap?, Boolean>>(initialValue = null to false, key1 = uri) {
                    value = loadUriThumbnailBitmap(context, uri, maxEdge = 380)
                }
                val (thumbBmp, isPdf) = thumbState

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .size(width = 104.dp, height = 136.dp)
                        .clickable { zoomUri = uri }
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        if (thumbBmp != null) {
                            Image(
                                bitmap = thumbBmp,
                                contentDescription = "Page ${idx + 1}",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                Icon(
                                    if (isPdf) Icons.Rounded.PictureAsPdf else Icons.Rounded.Description,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                        }

                        // Page number / PDF badge top-start
                        Surface(
                            color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.72f),
                            contentColor = Color.White,
                            shape = CircleShape,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(6.dp)
                        ) {
                            Text(
                                text = if (isPdf) "PDF #${idx + 1}" else "#${idx + 1}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }

                        // Remove pill top-end
                        if (onRemoveAt != null) {
                            Surface(
                                onClick = { onRemoveAt(idx) },
                                color = ClinicalPalette.criticalFg.copy(alpha = 0.9f),
                                contentColor = Color.White,
                                shape = CircleShape,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(5.dp)
                                    .size(28.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = if (ar) "حذف" else "Remove",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }

                        // Bottom zoom pill
                        Surface(
                            color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.62f),
                            contentColor = Color.White,
                            shape = CircleShape,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Icon(Icons.Rounded.ZoomIn, contentDescription = null, modifier = Modifier.size(12.dp))
                                Text(
                                    text = if (ar) "تكبير" else "Zoom",
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    zoomUri?.let { target ->
        ZoomableImagePreviewDialog(
            uri = target,
            onDismiss = { zoomUri = null }
        )
    }
}

/**
 * Full-Screen Pinch-to-Zoom Lightbox so the doctor can inspect handwritten papers up close!
 */
@Composable
fun ZoomableImagePreviewDialog(
    uri: Uri,
    onDismiss: () -> Unit
) {
    val ar = L10n.isArabic
    val context = LocalContext.current
    val fullBmpState by produceState<Pair<ImageBitmap?, Boolean>>(initialValue = null to false, key1 = uri) {
        value = loadUriThumbnailBitmap(context, uri, maxEdge = 1600)
    }
    var scale by remember(uri) { mutableFloatStateOf(1f) }
    var offsetX by remember(uri) { mutableFloatStateOf(0f) }
    var offsetY by remember(uri) { mutableFloatStateOf(0f) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.94f))
                .pointerInput(uri) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val nextScale = (scale * zoom).coerceIn(1f, 4.5f)
                        scale = nextScale
                        if (nextScale > 1.05f) {
                            offsetX += pan.x
                            offsetY += pan.y
                        } else {
                            offsetX = 0f
                            offsetY = 0f
                        }
                    }
                }
        ) {
            val bmp = fullBmpState.first
            if (bmp != null) {
                Image(
                    bitmap = bmp,
                    contentDescription = "Full Preview",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                        .graphicsLayer(
                            scaleX = scale,
                            scaleY = scale,
                            translationX = offsetX,
                            translationY = offsetY
                        )
                )
            }
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 28.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = Color.White.copy(alpha = 0.16f),
                    contentColor = Color.White,
                    shape = CircleShape
                ) {
                    Text(
                        text = if (ar) "اسحب بإصبعين للتكبير (${String.format("%.1f", scale)}×)"
                        else "Pinch to zoom (${String.format("%.1f", scale)}×)",
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.2f))
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
                }
            }
        }
    }
}
