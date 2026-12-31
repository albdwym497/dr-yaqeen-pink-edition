package com.dryaqeen.app.presentation.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dryaqeen.app.core.ai.SvgCanvasRenderer
import com.dryaqeen.app.core.ai.SvgSanitizer
import com.dryaqeen.app.core.common.BidiTextUtils
import com.dryaqeen.app.domain.model.AiExplanation
import com.dryaqeen.app.presentation.theme.DeepRose
import com.dryaqeen.app.presentation.theme.DustyRose
import com.dryaqeen.app.presentation.theme.RoseGold
import com.dryaqeen.app.presentation.theme.SoftPink
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * Refined feminine medical emblem: soft Dusty Rose gradient tile containing a crisp
 * Blush White heart silhouette with a Deep Rose ECG pulse and Rose Gold sparkle dot.
 */
@Composable
fun DrYaqeenEmblem(
    size: Dp = 44.dp,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.28f))
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFFE484AC), DustyRose, DeepRose),
                ),
            )
            .border(1.dp, RoseGold.copy(alpha = 0.55f), RoundedCornerShape(size * 0.28f)),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(size * 0.66f)) {
            val w = this.size.width
            val h = this.size.height
            val heart = Path().apply {
                moveTo(w * 0.50f, h * 0.86f)
                cubicTo(w * 0.50f, h * 0.86f, w * 0.08f, h * 0.59f, w * 0.08f, h * 0.30f)
                cubicTo(w * 0.08f, h * 0.14f, w * 0.21f, h * 0.06f, w * 0.34f, h * 0.06f)
                cubicTo(w * 0.42f, h * 0.06f, w * 0.47f, h * 0.12f, w * 0.50f, h * 0.19f)
                cubicTo(w * 0.53f, h * 0.12f, w * 0.58f, h * 0.06f, w * 0.66f, h * 0.06f)
                cubicTo(w * 0.79f, h * 0.06f, w * 0.92f, h * 0.14f, w * 0.92f, h * 0.30f)
                cubicTo(w * 0.92f, h * 0.59f, w * 0.50f, h * 0.86f, w * 0.50f, h * 0.86f)
                close()
            }
            drawPath(path = heart, color = Color(0xFFFFF5F8))

            val pulse = Path().apply {
                moveTo(w * 0.18f, h * 0.44f)
                lineTo(w * 0.34f, h * 0.44f)
                lineTo(w * 0.41f, h * 0.28f)
                lineTo(w * 0.49f, h * 0.61f)
                lineTo(w * 0.58f, h * 0.34f)
                lineTo(w * 0.64f, h * 0.44f)
                lineTo(w * 0.82f, h * 0.44f)
            }
            drawPath(
                path = pulse,
                color = DeepRose,
                style = Stroke(width = w * 0.07f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            drawCircle(color = RoseGold, radius = w * 0.055f, center = Offset(w * 0.50f, h * 0.06f))
        }
    }
}

/**
 * Elegant typographic logo pairing Arabic "د. يقين" and English "Dr. Yaqeen"
 * with the signature Pink Edition heart-pulse emblem.
 */
@Composable
fun DrYaqeenLogo(
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        DrYaqeenEmblem(size = if (compact) 38.dp else 48.dp)
        Column {
            Text(
                text = "د. يقين",
                style = if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (!compact) {
                Text(
                    text = BidiTextUtils.isolateLtr("Dr. Yaqeen · Pink 3D Ultimate"),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    letterSpacing = 0.4.sp,
                )
            }
        }
    }
}

/**
 * Premium 3D animated Welcome Splash Screen featuring a perspective-rotating Dr. Yaqeen emblem,
 * floating 3D medical illustration orbs, layered blush gradients, gradual name reveal, and
 * a rotating personalized encouragement message for Dr. Yaqeen.
 */
@Composable
fun PinkSplashScreen(
    greetingText: String = "أهلين بيك يا أميرة، مكانك اليوم بين الإنجاز والنجاح.",
    onFinished: () -> Unit,
) {
    val motion = com.dryaqeen.app.presentation.theme.LocalMotionQuality.current
    val scale = remember { Animatable(0.76f) }
    val alpha = remember { Animatable(0f) }
    val rotY = remember { Animatable(if (motion == com.dryaqeen.app.domain.model.MotionQuality.REDUCED) 0f else -28f) }
    val greetingAlpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        alpha.animateTo(1f, animationSpec = tween(420, easing = FastOutSlowInEasing))
        scale.animateTo(1f, animationSpec = tween(620, easing = FastOutSlowInEasing))
        rotY.animateTo(0f, animationSpec = tween(720, easing = FastOutSlowInEasing))
        greetingAlpha.animateTo(1f, animationSpec = tween(480, easing = FastOutSlowInEasing))
        delay(900)
        onFinished()
    }

    com.dryaqeen.app.presentation.theme.Pink3DBackdrop {
        // Subtle floating 3D medical accents (decorative study illustrations)
        if (motion != com.dryaqeen.app.domain.model.MotionQuality.REDUCED) {
            com.dryaqeen.app.presentation.theme.Medical3DIllustrationTile(
                drawableRes = com.dryaqeen.app.R.drawable.med3d_heart,
                contentDescription = "رسم توضيحي ثلاثي الأبعاد للقلب",
                size = 58.dp,
                animateFloat = true,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 28.dp, top = 76.dp)
                    .alpha(alpha.value * 0.9f),
            )
            com.dryaqeen.app.presentation.theme.Medical3DIllustrationTile(
                drawableRes = com.dryaqeen.app.R.drawable.med3d_brain,
                contentDescription = "رسم توضيحي ثلاثي الأبعاد للدماغ",
                size = 54.dp,
                animateFloat = true,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 30.dp, top = 96.dp)
                    .alpha(alpha.value * 0.9f),
            )
            com.dryaqeen.app.presentation.theme.Medical3DIllustrationTile(
                drawableRes = com.dryaqeen.app.R.drawable.med3d_stethoscope,
                contentDescription = "سماعة طبية ثلاثية الأبعاد",
                size = 60.dp,
                animateFloat = true,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 32.dp, bottom = 84.dp)
                    .alpha(alpha.value * 0.9f),
            )
            com.dryaqeen.app.presentation.theme.Medical3DIllustrationTile(
                drawableRes = com.dryaqeen.app.R.drawable.med3d_microscope,
                contentDescription = "مجهر طبي ثلاثي الأبعاد",
                size = 52.dp,
                animateFloat = true,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 30.dp, bottom = 94.dp)
                    .alpha(alpha.value * 0.9f),
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 28.dp)
                .graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                    rotationY = rotY.value
                    cameraDistance = 14f * density
                }
                .alpha(alpha.value),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            com.dryaqeen.app.presentation.theme.Floating3DOrb(size = 112.dp, accent = DustyRose, bobAmplitudePx = 7f) {
                DrYaqeenEmblem(size = 86.dp)
            }
            Text(
                text = "د. يقين",
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = BidiTextUtils.isolateLtr("Dr. Yaqeen"),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
                letterSpacing = 1.2.sp,
            )
            com.dryaqeen.app.presentation.theme.UltimateBadgePill(
                text = BidiTextUtils.isolateLtr("Pink 3D Ultimate Edition"),
            )
            Spacer(Modifier.height(6.dp))
            com.dryaqeen.app.presentation.theme.Pink3DCard(
                glassmorphic = true,
                elevationDp = 6.dp,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                modifier = Modifier.alpha(greetingAlpha.value),
            ) {
                Text(
                    text = greetingText,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

/**
 * Tactile 3D device display mode selector allowing live switching between Phone Mode,
 * Tablet Mode, and Auto without losing reader state, strokes, or audio playback.
 */
@Composable
fun DeviceModeSelector(
    selectedMode: com.dryaqeen.app.domain.model.DisplayMode,
    onSelect: (com.dryaqeen.app.domain.model.DisplayMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        listOf(
            Triple(com.dryaqeen.app.domain.model.DisplayMode.AUTO, "تلقائي", "auto"),
            Triple(com.dryaqeen.app.domain.model.DisplayMode.PHONE, "الهاتف", "phone"),
            Triple(com.dryaqeen.app.domain.model.DisplayMode.TABLET, "التابلت", "tablet"),
        ).forEach { (mode, label, iconKind) ->
            val active = selectedMode == mode
            com.dryaqeen.app.presentation.theme.Pink3DCard(
                modifier = Modifier.weight(1f),
                glassmorphic = !active,
                accentColor = if (active) com.dryaqeen.app.presentation.theme.DeepRose else RoseGold,
                elevationDp = if (active) 9.dp else 3.dp,
                shape = RoundedCornerShape(16.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 10.dp, horizontal = 6.dp),
                onClick = { onSelect(mode) },
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Canvas(modifier = Modifier.size(width = if (iconKind == "tablet") 28.dp else 20.dp, height = 22.dp)) {
                        val c = if (active) com.dryaqeen.app.presentation.theme.DeepRose else RoseGold
                        drawRoundRect(
                            color = c.copy(alpha = if (active) 0.25f else 0.12f),
                            size = size,
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(5f, 5f),
                        )
                        drawRoundRect(
                            color = c,
                            size = size,
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(5f, 5f),
                            style = Stroke(width = if (active) 3f else 2f),
                        )
                        if (iconKind == "auto") {
                            drawLine(
                                color = c,
                                start = Offset(size.width * 0.5f, 4f),
                                end = Offset(size.width * 0.5f, size.height - 4f),
                                strokeWidth = 2f,
                            )
                        }
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        color = if (active) com.dryaqeen.app.presentation.theme.DeepRose else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/**
 * Safely renders mixed Arabic (RTL) and English medical terminology / equations (LTR)
 * using Unicode directional isolates.
 */
@Composable
fun BidiMedicalText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    maxLines: Int = Int.MAX_VALUE,
) {
    val formatted = remember(text) { BidiTextUtils.formatMixedMedicalText(text) }
    Text(
        text = formatted,
        modifier = modifier,
        style = style,
        color = color,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}

/**
 * Renders an AI-generated or saved SVG diagram safely via Android Canvas (zero WebView).
 */
@Composable
fun SafeSvgDiagramView(
    rawSvg: String,
    modifier: Modifier = Modifier,
) {
    val sanitized = remember(rawSvg) { SvgSanitizer.sanitize(rawSvg) }
    if (sanitized.svg != null) {
        Surface(
            modifier = modifier
                .fillMaxWidth()
                .height(210.dp)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp)),
            shape = RoundedCornerShape(12.dp),
            color = Color.White,
        ) {
            Canvas(modifier = Modifier.fillMaxWidth().padding(8.dp)) {
                SvgCanvasRenderer.draw(
                    canvas = drawContext.canvas.nativeCanvas,
                    sanitizedSvg = sanitized.svg,
                    width = size.width,
                    height = size.height,
                )
            }
        }
    } else {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
        ) {
            Text(
                text = "تعذر عرض الرسم التخطيطي بأمان: ${sanitized.rejectedReason ?: "بنية غير صالحة"}",
                modifier = Modifier.padding(12.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * Explicit consent gate shown BEFORE any excerpt or cropped snippet image leaves the device
 * for Gemini API processing.
 */
@Composable
fun AiConsentDialog(
    selectedTextPreview: String,
    hasImageSnippet: Boolean,
    ocrNoteAr: String?,
    modelName: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.PrivacyTip, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text("تأكيد الإرسال إلى الذكاء الاصطناعي") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "سيُرسل المحتوى المحدد فقط (وليس المستند كاملاً) إلى النموذج ${BidiTextUtils.isolateLtr(modelName)}:",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (selectedTextPreview.isNotBlank()) {
                            BidiMedicalText(
                                text = selectedTextPreview.take(260) + if (selectedTextPreview.length > 260) "…" else "",
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 5,
                            )
                        }
                        if (hasImageSnippet) {
                            Text(
                                "• تتضمن القصاصة صورة الجزء المحدد فقط (PNG).",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        if (!ocrNoteAr.isNullOrBlank()) {
                            Text(
                                ocrNoteAr,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                Text(
                    "تحذير خصوصية: لا ترسلي أي بيانات شخصية أو معلومات تعريفية لمرضى حقيقيين.",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        },
        confirmButton = {
            Button(onClick = onConfirm) {
                Text("موافقة وإرسال")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء")
            }
        },
    )
}

/**
 * Draggable, resizable Floating Explanation Panel with:
 * 1) Medical Explanation (Arabic + preserved English medical terms)
 * 2) Clinical Correlation
 * 3) Visual Medical Explanation (sanitized SVG)
 * 4) Four real action buttons: Insert on Page, Pin to Margin, Save to Summaries, Close.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FloatingExplanationPanel(
    explanation: AiExplanation,
    onInsertOnPage: () -> Unit,
    onPinToSideMargin: () -> Unit,
    onSaveToSummaries: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    var panelWidthDp by remember { mutableFloatStateOf(430f) }

    Card(
        modifier = modifier
            .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
            .width(panelWidthDp.dp)
            .heightIn(max = 580.dp),
        shape = RoundedCornerShape(20.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 10.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column {
            // Drag Handle Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f))
                    .pointerInput(Unit) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            offsetX += dragAmount.x
                            offsetY += dragAmount.y
                        }
                    }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.DragIndicator, contentDescription = "سحب النافذة", tint = MaterialTheme.colorScheme.onPrimaryContainer)
                Spacer(Modifier.width(6.dp))
                Icon(Icons.Rounded.MedicalServices, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    "الشرح الطبي الذكي — د. يقين",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.weight(1f),
                )
                // Quick resize toggle
                TextButton(onClick = { panelWidthDp = if (panelWidthDp < 500f) 560f else 420f }) {
                    Text(if (panelWidthDp < 500f) "توسيع" else "تصغير", style = MaterialTheme.typography.labelMedium)
                }
                IconButton(onClick = onClose, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "إغلاق")
                }
            }

            // Scrollable explanation body
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (explanation.selectedText.isNotBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        BidiMedicalText(
                            text = "المحدد: ${explanation.selectedText.take(180)}",
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(10.dp),
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                    }
                }

                // Section 1: Medical Explanation
                Text(
                    "أولاً: الشرح الطبي (Medical Explanation)",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                BidiMedicalText(
                    text = explanation.medicalExplanationAr,
                    style = MaterialTheme.typography.bodyMedium,
                )

                // Section 2: Clinical Correlation
                if (explanation.clinicalCorrelationAr.isNotBlank()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    Text(
                        "ثانياً: الربط السريري (Clinical Correlation)",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        BidiMedicalText(
                            text = explanation.clinicalCorrelationAr,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                }

                // Section 3: Visual Medical Explanation
                explanation.diagram?.let { diag ->
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    Text(
                        "ثالثاً: الرسم التخطيطي — ${diag.title}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    if (!diag.svgContent.isNullOrBlank()) {
                        SafeSvgDiagramView(rawSvg = diag.svgContent)
                    }
                    Text(
                        diag.disclaimer,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                // Certainty & References
                if (explanation.certaintyNoteAr.isNotBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(18.dp),
                        )
                        BidiMedicalText(
                            text = explanation.certaintyNoteAr,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                if (explanation.references.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("المصادر المذكورة:", style = MaterialTheme.typography.labelLarge)
                        explanation.references.forEach { ref ->
                            BidiMedicalText(
                                text = "• $ref",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            // Four required action buttons
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Button(onClick = onInsertOnPage, contentPadding = ButtonDefaults.ButtonWithIconContentPadding) {
                    Icon(Icons.Rounded.NoteAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("إدراج داخل الصفحة", style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(onClick = onPinToSideMargin) {
                    Icon(Icons.Rounded.PushPin, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("تثبيت بالهامش", style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(onClick = onSaveToSummaries) {
                    Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("حفظ بالملخصات", style = MaterialTheme.typography.labelMedium)
                }
                TextButton(onClick = onClose) {
                    Text("إغلاق", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}
