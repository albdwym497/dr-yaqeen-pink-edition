package com.dryaqeen.app.presentation.theme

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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.dryaqeen.app.R
import com.dryaqeen.app.domain.model.MotionQuality

/**
 * Provides the active [MotionQuality] across the entire Compose tree so 3D tilts,
 * floating bobbing, parallax, and specular sweeps scale down cleanly in BALANCED
 * or REDUCED modes (and never impair PDF reading or stylus writing precision).
 */
val LocalMotionQuality = staticCompositionLocalOf { MotionQuality.FULL_3D }

enum class Button3DState { IDLE, LOADING, SUCCESS, ERROR }

/**
 * Tactile layered 3D card with subtle perspective touch response, specular top highlight rim,
 * soft multi-depth rose shadow, and optional glassmorphism translucency.
 */
@Composable
fun Pink3DCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    glassmorphic: Boolean = false,
    accentColor: Color = DustyRose,
    elevationDp: Dp = 8.dp,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val motion = LocalMotionQuality.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.3f
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val effectiveElevation = when (motion) {
        MotionQuality.FULL_3D -> elevationDp
        MotionQuality.BALANCED -> elevationDp * 0.65f
        MotionQuality.REDUCED -> 2.dp
    }
    val animElevation by animateDpAsState(
        targetValue = if (pressed) (effectiveElevation * 0.35f) else effectiveElevation,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "card3d_elev",
    )
    val scale by animateFloatAsState(
        targetValue = when {
            motion == MotionQuality.REDUCED -> 1f
            pressed -> 0.972f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMedium),
        label = "card3d_scale",
    )
    val tiltX by animateFloatAsState(
        targetValue = when {
            motion != MotionQuality.FULL_3D -> 0f
            pressed -> 2.4f
            else -> 0f
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "card3d_tiltX",
    )
    val tiltY by animateFloatAsState(
        targetValue = when {
            motion != MotionQuality.FULL_3D -> 0f
            pressed -> -1.4f
            else -> 0f
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "card3d_tiltY",
    )

    val bgBrush = if (isDark) {
        Brush.linearGradient(
            colors = if (glassmorphic) {
                listOf(GlassTintDark, Color(0xBF331F2C))
            } else {
                listOf(Color(0xFF432C3A), Color(0xFF34212D))
            },
            start = Offset.Zero,
            end = Offset(600f, 600f),
        )
    } else {
        Brush.linearGradient(
            colors = if (glassmorphic) {
                listOf(GlassTintLight, Color(0xCCFBE5EE))
            } else {
                listOf(Color(0xFFFFFCFD), Color(0xFFFDEBF2), Color(0xFFF9DFEA))
            },
            start = Offset.Zero,
            end = Offset(600f, 650f),
        )
    }

    val borderBrush = Brush.linearGradient(
        colors = listOf(
            if (isDark) accentColor.copy(alpha = 0.45f) else SpecularHighlight,
            if (isDark) DarkPinkBorder else accentColor.copy(alpha = 0.28f),
        ),
    )

    val shadowTint = if (isDark) Color(0x880D0409) else DepthShadowPink

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                rotationX = tiltX
                rotationY = tiltY
                cameraDistance = 14f * density
            }
            .shadow(
                elevation = animElevation,
                shape = shape,
                ambientColor = shadowTint,
                spotColor = if (isDark) accentColor.copy(alpha = 0.25f) else shadowTint,
            )
            .clip(shape)
            .background(bgBrush)
            .border(BorderStroke(1.2.dp, borderBrush), shape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onClick,
                    )
                } else Modifier,
            )
            .padding(contentPadding),
        content = content,
    )
}

/**
 * Tactile extruded 3D pill button with bottom bevel lip, press-down animation, active state glow,
 * and integrated IDLE / LOADING / SUCCESS / ERROR feedback states.
 */
@Composable
fun Pink3DButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    state: Button3DState = Button3DState.IDLE,
    containerColor: Color = DeepRose,
    lipColor: Color = Color(0xFF96305E),
    shape: Shape = RoundedCornerShape(18.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val motion = LocalMotionQuality.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val lipHeight = if (motion == MotionQuality.REDUCED) 1.dp else 4.dp
    val pressOffsetY by animateDpAsState(
        targetValue = if (pressed || !enabled) lipHeight else 0.dp,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "btn3d_press",
    )
    val scale by animateFloatAsState(
        targetValue = if (pressed && motion != MotionQuality.REDUCED) 0.98f else 1f,
        label = "btn3d_scale",
    )

    val effectiveTop = when (state) {
        Button3DState.SUCCESS -> RoseSuccess
        Button3DState.ERROR -> BerryError
        else -> if (enabled) containerColor else containerColor.copy(alpha = 0.45f)
    }
    val effectiveLip = when (state) {
        Button3DState.SUCCESS -> Color(0xFF285748)
        Button3DState.ERROR -> Color(0xFF812440)
        else -> if (enabled) lipColor else lipColor.copy(alpha = 0.35f)
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .padding(bottom = lipHeight)
            .drawBehind {
                val radiusPx = 18.dp.toPx()
                drawRoundRect(
                    color = effectiveLip,
                    topLeft = Offset(0f, lipHeight.toPx()),
                    size = size,
                    cornerRadius = CornerRadius(radiusPx, radiusPx),
                )
            }
            .graphicsLayer {
                translationY = pressOffsetY.toPx()
            }
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        effectiveTop.copy(alpha = 0.96f),
                        effectiveTop,
                        effectiveLip.copy(alpha = 0.88f),
                    ),
                ),
            )
            .border(BorderStroke(1.dp, SpecularSoft), shape)
            .clickable(
                enabled = enabled && state != Button3DState.LOADING,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 18.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides Color.White) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                when (state) {
                    Button3DState.LOADING -> CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = Color.White,
                    )
                    Button3DState.SUCCESS -> Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Button3DState.ERROR -> Icon(Icons.Rounded.ErrorOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Button3DState.IDLE -> Unit
                }
                content()
            }
        }
    }
}

/**
 * Floating luminous orb backing medical 3D illustrations or key stat icons.
 * Gently bobs vertically in FULL_3D mode; remains still in REDUCED motion.
 */
@Composable
fun Floating3DOrb(
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    accent: Color = DustyRose,
    bobAmplitudePx: Float = 6f,
    content: @Composable BoxScope.() -> Unit,
) {
    val motion = LocalMotionQuality.current
    val bobY = if (motion == MotionQuality.FULL_3D) {
        val inf = rememberInfiniteTransition(label = "orb_bob")
        inf.animateFloat(
            initialValue = -bobAmplitudePx,
            targetValue = bobAmplitudePx,
            animationSpec = infiniteRepeatable(
                animation = tween(2600, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "orb_y",
        ).value
    } else 0f

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer { translationY = bobY }
            .shadow(8.dp, CircleShape, ambientColor = accent.copy(alpha = 0.4f), spotColor = accent.copy(alpha = 0.45f))
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    colors = listOf(Color.White, accent.copy(alpha = 0.22f), accent.copy(alpha = 0.45f)),
                    center = Offset(size.value * 0.35f, size.value * 0.3f),
                ),
            )
            .border(1.dp, SpecularHighlight, CircleShape),
        contentAlignment = Alignment.Center,
        content = content,
    )
}

/**
 * Animated layered 3D progress bar with glossy specular top highlight.
 */
@Composable
fun Pink3DProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    height: Dp = 10.dp,
    accent: Color = DustyRose,
) {
    val clamped = progress.coerceIn(0f, 1f)
    val motion = LocalMotionQuality.current
    val animatedFill by animateFloatAsState(
        targetValue = clamped,
        animationSpec = if (motion == MotionQuality.REDUCED) tween(0) else spring(stiffness = Spring.StiffnessLow),
        label = "prog3d_fill",
    )
    val shape = RoundedCornerShape(height)
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.3f

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(shape)
            .background(if (isDark) Color(0xFF4F3443) else SoftPink.copy(alpha = 0.55f))
            .border(0.6.dp, if (isDark) DarkPinkBorder else PaleRose, shape),
    ) {
        if (animatedFill > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedFill)
                    .height(height)
                    .clip(shape)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(DeepRose, accent, RosePink, RoseGold),
                        ),
                    )
                    .drawBehind {
                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.35f),
                            topLeft = Offset(2f, 1.5f),
                            size = size.copy(height = size.height * 0.38f),
                            cornerRadius = CornerRadius(size.height, size.height),
                        )
                    },
            )
        }
    }
}

/**
 * Returns the illustrative 3D medical artwork drawable matching a subject name or badge.
 * NOTE: These assets are stylized decorative illustrations — never clinical reference plates.
 */
fun medical3DDrawableForSubject(nameEn: String, nameAr: String = ""): Int {
    val key = "$nameEn $nameAr".lowercase()
    return when {
        "cardio" in key || "heart" in key || "anatomy" in key || "تشريح" in key || "قلب" in key -> R.drawable.med3d_heart
        "neuro" in key || "brain" in key || "physio" in key || "فسيولوجي" in key || "مخ" in key || "أعصاب" in key -> R.drawable.med3d_brain
        "histo" in key || "micro" in key || "immuno" in key || "patho" in key || "أنسجة" in key || "أحياء" in key || "مناعة" in key || "باثو" in key -> R.drawable.med3d_microscope
        "bio" in key || "pharma" in key || "chem" in key || "lab" in key || "كيمياء" in key || "أدوية" in key || "مختبر" in key -> R.drawable.med3d_lab
        "surg" in key || "ortho" in key || "skel" in key || "bone" in key || "جراحة" in key || "عظام" in key -> R.drawable.med3d_skeleton
        else -> R.drawable.med3d_stethoscope
    }
}

/**
 * Framed glossy 3D medical illustration tile with gentle parallax bob in FULL_3D mode.
 */
@Composable
fun Medical3DIllustrationTile(
    drawableRes: Int,
    contentDescription: String,
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
    accent: Color = DustyRose,
    animateFloat: Boolean = false,
) {
    val motion = LocalMotionQuality.current
    val bob = if (animateFloat && motion == MotionQuality.FULL_3D) {
        val inf = rememberInfiniteTransition(label = "illu_bob")
        inf.animateFloat(
            initialValue = -4f,
            targetValue = 4f,
            animationSpec = infiniteRepeatable(tween(2900, easing = LinearEasing), RepeatMode.Reverse),
            label = "illu_y",
        ).value
    } else 0f

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer { translationY = bob }
            .shadow(6.dp, RoundedCornerShape(size * 0.28f), ambientColor = accent.copy(alpha = 0.35f), spotColor = accent.copy(alpha = 0.4f))
            .clip(RoundedCornerShape(size * 0.28f))
            .background(BlushWhite)
            .border(1.2.dp, Brush.linearGradient(listOf(Color.White, accent.copy(alpha = 0.35f))), RoundedCornerShape(size * 0.28f)),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(id = drawableRes),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

/**
 * Compact header banner badge with 3D sparkle emblem for highlighting AI / Cloud / Ultimate features.
 */
@Composable
fun UltimateBadgePill(
    text: String,
    modifier: Modifier = Modifier,
    accent: Color = DeepRose,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(Brush.horizontalGradient(listOf(accent.copy(alpha = 0.16f), RoseGold.copy(alpha = 0.22f))))
            .border(0.8.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = accent, modifier = Modifier.size(13.dp))
        Text(text, style = MaterialTheme.typography.labelSmall, color = accent, fontWeight = FontWeight.Bold)
    }
}

/**
 * Soft blush radial layered backdrop used behind key screens (Dashboard, Welcome, Cloud Sign-In).
 * Stays completely off document reading surfaces so medical text remains razor sharp.
 */
@Composable
fun Pink3DBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.3f
    val motion = LocalMotionQuality.current
    val drift = if (motion == MotionQuality.FULL_3D) {
        val inf = rememberInfiniteTransition(label = "bg_drift")
        inf.animateFloat(
            initialValue = 0f,
            targetValue = 36f,
            animationSpec = infiniteRepeatable(tween(7000, easing = LinearEasing), RepeatMode.Reverse),
            label = "bg_shift",
        ).value
    } else 0f

    val bgBrush = if (isDark) {
        Brush.verticalGradient(listOf(Color(0xFF281722), Color(0xFF21131C), Color(0xFF2A1824)))
    } else {
        Brush.verticalGradient(listOf(UltimateBg, BlushWhite, Color(0xFFFDE6F0)))
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgBrush)
            .drawBehind {
                drawCircle(
                    color = if (isDark) DustyRose.copy(alpha = 0.14f) else SoftPink.copy(alpha = 0.45f),
                    radius = size.minDimension * 0.48f,
                    center = Offset(size.width * 0.18f + drift, size.height * 0.12f),
                )
                drawCircle(
                    color = if (isDark) RoseGold.copy(alpha = 0.10f) else RoseGold.copy(alpha = 0.22f),
                    radius = size.minDimension * 0.42f,
                    center = Offset(size.width * 0.88f - drift, size.height * 0.72f),
                )
            },
        content = content,
    )
}
