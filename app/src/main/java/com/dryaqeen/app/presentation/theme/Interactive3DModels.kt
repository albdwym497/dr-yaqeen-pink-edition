package com.dryaqeen.app.presentation.theme

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioManager
import android.media.ToneGenerator
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.dryaqeen.app.R
import com.dryaqeen.app.domain.model.MotionQuality
import kotlinx.coroutines.delay
import java.time.LocalTime
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

private data class Vec3(val x: Float, val y: Float, val z: Float)
private data class ProjPt(val x: Float, val y: Float, val z: Float, val scale: Float)

private fun rotateAndProject(v: Vec3, rotX: Float, rotY: Float, cx: Float, cy: Float, radius: Float, dist: Float = 3.2f): ProjPt {
    val cy0 = cos(rotY)
    val sy0 = sin(rotY)
    val x1 = v.x * cy0 - v.z * sy0
    val z1 = v.x * sy0 + v.z * cy0

    val cx0 = cos(rotX)
    val sx0 = sin(rotX)
    val y2 = v.y * cx0 - z1 * sx0
    val z2 = v.y * sx0 + z1 * cx0

    val scale = dist / (dist + z2).coerceAtLeast(0.6f)
    return ProjPt(cx + x1 * radius * scale, cy + y2 * radius * scale, z2, scale)
}

/**
 * Real hardware accelerometer tilt parallax (returns smooth Offset.Zero if unavailable or reduced motion).
 */
@Composable
fun rememberDeviceParallaxOffset(): State<Offset> {
    val context = LocalContext.current
    val motion = LocalMotionQuality.current
    val state = remember { mutableStateOf(Offset.Zero) }
    if (motion == MotionQuality.REDUCED) return state

    DisposableEffect(context, motion) {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val accel = sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (sm == null || accel == null) return@DisposableEffect onDispose {}

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val tx = (-event.values[0] * 2.2f).coerceIn(-22f, 22f)
                val ty = ((event.values[1] - 4f) * 1.8f).coerceIn(-18f, 18f)
                val prev = state.value
                state.value = Offset(prev.x * 0.85f + tx * 0.15f, prev.y * 0.85f + ty * 0.15f)
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        sm.registerListener(listener, accel, SensorManager.SENSOR_DELAY_UI)
        onDispose { sm.unregisterListener(listener) }
    }
    return state
}

/**
 * True real-time 3D parametric Double Helix DNA model with z-sorted glowing base-pairs,
 * continuous rotation, and interactive touch drag-to-orbit.
 */
@Composable
fun Interactive3DDnaHelix(
    modifier: Modifier = Modifier,
    size: Dp = 180.dp,
) {
    val motion = LocalMotionQuality.current
    var dragYaw by remember { mutableFloatStateOf(0f) }
    var dragPitch by remember { mutableFloatStateOf(0.22f) }

    val autoYaw = if (motion == MotionQuality.REDUCED) 0f else {
        val inf = rememberInfiniteTransition(label = "dna_rot")
        inf.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing)),
            label = "dna_yaw",
        ).value
    }

    val yaw = autoYaw + dragYaw
    val rungs = 16

    Canvas(
        modifier = modifier
            .size(size)
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    dragYaw += dragAmount.x * 0.012f
                    dragPitch = (dragPitch + dragAmount.y * 0.01f).coerceIn(-0.9f, 0.9f)
                }
            },
    ) {
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val radius = this.size.minDimension * 0.34f

        data class DrawCmd(val z: Float, val draw: () -> Unit)
        val cmds = mutableListOf<DrawCmd>()

        for (i in 0 until rungs) {
            val t = (i.toFloat() / (rungs - 1)) * 2f - 1f
            val angle = t * PI.toFloat() * 1.9f
            val y = t * 1.05f
            val p1 = rotateAndProject(Vec3(cos(angle) * 0.65f, y, sin(angle) * 0.65f), dragPitch, yaw, cx, cy, radius)
            val p2 = rotateAndProject(Vec3(-cos(angle) * 0.65f, y, -sin(angle) * 0.65f), dragPitch, yaw, cx, cy, radius)
            val midZ = (p1.z + p2.z) / 2f
            val depthAlpha = (1f - (midZ + 1f) * 0.32f).coerceIn(0.28f, 1f)

            cmds += DrawCmd(midZ) {
                drawLine(
                    color = RoseGold.copy(alpha = depthAlpha * 0.85f),
                    start = Offset(p1.x, p1.y),
                    end = Offset(p2.x, p2.y),
                    strokeWidth = 3f * ((p1.scale + p2.scale) * 0.5f),
                    cap = StrokeCap.Round,
                )
            }
            cmds += DrawCmd(p1.z) {
                val r = 7.5f * p1.scale
                drawCircle(DeepRose.copy(alpha = depthAlpha), radius = r, center = Offset(p1.x, p1.y))
                drawCircle(Color.White.copy(alpha = depthAlpha * 0.7f), radius = r * 0.38f, center = Offset(p1.x - r * 0.25f, p1.y - r * 0.25f))
            }
            cmds += DrawCmd(p2.z) {
                val r = 7.5f * p2.scale
                drawCircle(RosePink.copy(alpha = depthAlpha), radius = r, center = Offset(p2.x, p2.y))
                drawCircle(Color.White.copy(alpha = depthAlpha * 0.7f), radius = r * 0.38f, center = Offset(p2.x - r * 0.25f, p2.y - r * 0.25f))
            }
        }
        cmds.sortedByDescending { it.z }.forEach { it.draw() }
    }
}

/**
 * True real-time 3D parametric Beating Heart mesh with physiological lub-dub double beat,
 * depth shading, tap-to-pulse burst, and drag-to-orbit touch rotation.
 */
@Composable
fun Interactive3DBeatingHeart(
    modifier: Modifier = Modifier,
    size: Dp = 170.dp,
) {
    val motion = LocalMotionQuality.current
    var dragYaw by remember { mutableFloatStateOf(0f) }
    var dragPitch by remember { mutableFloatStateOf(0.15f) }
    val pulseBoost = remember { Animatable(1f) }

    val beatTime = if (motion == MotionQuality.REDUCED) 0f else {
        val inf = rememberInfiniteTransition(label = "heart_beat")
        inf.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(920, easing = LinearEasing)),
            label = "beat_t",
        ).value
    }
    val autoYaw = if (motion == MotionQuality.REDUCED) 0.25f else {
        val inf = rememberInfiniteTransition(label = "heart_yaw")
        inf.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(tween(13000, easing = LinearEasing)),
            label = "h_yaw",
        ).value
    }

    // Physiological lub-dub double-peak waveform
    val beatScale = when {
        beatTime < 0.14f -> 1f + sin(beatTime / 0.14f * PI.toFloat()) * 0.11f
        beatTime in 0.20f..0.34f -> 1f + sin((beatTime - 0.20f) / 0.14f * PI.toFloat()) * 0.065f
        else -> 1f
    } * pulseBoost.value

    var launchBurst by remember { mutableStateOf(0) }
    LaunchedEffect(launchBurst) {
        if (launchBurst > 0) {
            pulseBoost.animateTo(1.22f, spring(stiffness = Spring.StiffnessHigh))
            pulseBoost.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium))
        }
    }

    val vertices = remember {
        val list = mutableListOf<Vec3>()
        for (layer in listOf(-0.42f, -0.22f, 0f, 0.22f, 0.42f)) {
            val layerScale = sqrt((1f - (layer / 0.5f).pow(2)).coerceAtLeast(0.08f))
            for (i in 0 until 26) {
                val t = (i.toFloat() / 26f) * (2f * PI.toFloat())
                val hx = (16f * sin(t).pow(3)) / 18f * layerScale
                val hy = -((13f * cos(t) - 5f * cos(2f * t) - 2f * cos(3f * t) - cos(4f * t)) / 18f) * layerScale
                list += Vec3(hx, hy, layer)
            }
        }
        list
    }

    Canvas(
        modifier = modifier
            .size(size)
            .pointerInput(Unit) {
                detectTapGestures { launchBurst++ }
            }
            .pointerInput(Unit) {
                detectDragGestures { change, drag ->
                    change.consume()
                    dragYaw += drag.x * 0.012f
                    dragPitch = (dragPitch + drag.y * 0.01f).coerceIn(-0.9f, 0.9f)
                }
            },
    ) {
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val radius = this.size.minDimension * 0.36f * beatScale

        // Soft glowing aura reacting to heartbeat
        drawCircle(
            brush = Brush.radialGradient(
                listOf(RosePink.copy(alpha = 0.38f * beatScale), Color.Transparent),
                center = Offset(cx, cy),
                radius = radius * 1.45f,
            ),
            radius = radius * 1.45f,
            center = Offset(cx, cy),
        )

        val projected = vertices.map { rotateAndProject(it, dragPitch, autoYaw + dragYaw, cx, cy, radius) }
            .sortedByDescending { it.z }

        projected.forEach { pt ->
            val depth = ((1f - pt.z) * 0.5f).coerceIn(0.18f, 1f)
            val color = if (depth > 0.65f) DeepRose else DustyRose
            val r = (4.2f + depth * 3.8f) * pt.scale
            drawCircle(color = color.copy(alpha = 0.32f + depth * 0.65f), radius = r, center = Offset(pt.x, pt.y))
            if (depth > 0.72f) {
                drawCircle(color = Color.White.copy(alpha = 0.45f), radius = r * 0.34f, center = Offset(pt.x - r * 0.25f, pt.y - r * 0.25f))
            }
        }
    }
}

/**
 * Real-time rotating 3D neural network / brain sphere with glowing synaptic connections.
 */
@Composable
fun Interactive3DBrainNetwork(
    modifier: Modifier = Modifier,
    size: Dp = 168.dp,
) {
    val motion = LocalMotionQuality.current
    var dragYaw by remember { mutableFloatStateOf(0f) }
    var dragPitch by remember { mutableFloatStateOf(0.25f) }
    val autoYaw = if (motion == MotionQuality.REDUCED) 0.4f else {
        val inf = rememberInfiniteTransition(label = "brain_rot")
        inf.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(tween(15000, easing = LinearEasing)),
            label = "b_yaw",
        ).value
    }

    val nodes = remember {
        val golden = PI.toFloat() * (3f - sqrt(5f))
        (0 until 32).map { i ->
            val y = 1f - (i / 31f) * 2f
            val r = sqrt((1f - y * y).coerceAtLeast(0f))
            val theta = golden * i
            // Slight ellipsoid resembling two brain hemispheres
            Vec3(cos(theta) * r * 1.08f, y * 0.78f, sin(theta) * r * 0.88f)
        }
    }

    Canvas(
        modifier = modifier
            .size(size)
            .pointerInput(Unit) {
                detectDragGestures { change, drag ->
                    change.consume()
                    dragYaw += drag.x * 0.012f
                    dragPitch = (dragPitch + drag.y * 0.01f).coerceIn(-0.9f, 0.9f)
                }
            },
    ) {
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val rad = this.size.minDimension * 0.34f
        val proj = nodes.map { rotateAndProject(it, dragPitch, autoYaw + dragYaw, cx, cy, rad) }

        for (i in proj.indices) {
            for (j in i + 1 until proj.size) {
                val dx = nodes[i].x - nodes[j].x
                val dy = nodes[i].y - nodes[j].y
                val dz = nodes[i].z - nodes[j].z
                if (dx * dx + dy * dy + dz * dz < 0.78f) {
                    val alpha = (1f - (proj[i].z + proj[j].z + 2f) * 0.22f).coerceIn(0.12f, 0.65f)
                    drawLine(
                        color = RoseGold.copy(alpha = alpha),
                        start = Offset(proj[i].x, proj[i].y),
                        end = Offset(proj[j].x, proj[j].y),
                        strokeWidth = 1.8f,
                    )
                }
            }
        }
        proj.sortedByDescending { it.z }.forEachIndexed { idx, pt ->
            val depth = ((1f - pt.z) * 0.5f).coerceIn(0.2f, 1f)
            drawCircle(
                color = (if (idx % 3 == 0) DeepRose else RosePink).copy(alpha = 0.35f + depth * 0.65f),
                radius = 4f * pt.scale + depth * 3.5f,
                center = Offset(pt.x, pt.y),
            )
        }
    }
}

/**
 * Live sculpted 3D perspective Study Clock displaying real device time.
 */
@Composable
fun Interactive3DStudyClock(
    modifier: Modifier = Modifier,
    size: Dp = 108.dp,
) {
    var now by remember { mutableStateOf(LocalTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalTime.now()
            delay(1000L)
        }
    }
    val motion = LocalMotionQuality.current
    val tilt = if (motion == MotionQuality.FULL_3D) 8f else 0f

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                rotationX = tilt
                cameraDistance = 12f * density
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(this.size.width / 2f, this.size.height / 2f)
            val r = this.size.minDimension * 0.44f
            // Extruded rim shadow
            drawCircle(color = DepthShadowPink, radius = r, center = Offset(c.x, c.y + 6f))
            drawCircle(
                brush = Brush.linearGradient(listOf(Color.White, LightPink, SoftPink)),
                radius = r,
                center = c,
            )
            drawCircle(
                brush = Brush.linearGradient(listOf(SpecularHighlight, RoseGold, DeepRose)),
                radius = r,
                center = c,
                style = Stroke(width = 7f),
            )
            // Hour ticks
            for (h in 0 until 12) {
                val a = (h * 30f - 90f) * (PI / 180.0)
                drawLine(
                    color = DarkPlum.copy(alpha = if (h % 3 == 0) 0.9f else 0.4f),
                    start = Offset(c.x + (r * 0.78f * cos(a)).toFloat(), c.y + (r * 0.78f * sin(a)).toFloat()),
                    end = Offset(c.x + (r * 0.88f * cos(a)).toFloat(), c.y + (r * 0.88f * sin(a)).toFloat()),
                    strokeWidth = if (h % 3 == 0) 3.5f else 1.8f,
                    cap = StrokeCap.Round,
                )
            }
            val hrAngle = (((now.hour % 12) + now.minute / 60f) * 30f - 90f) * (PI / 180.0)
            val minAngle = ((now.minute + now.second / 60f) * 6f - 90f) * (PI / 180.0)
            val secAngle = (now.second * 6f - 90f) * (PI / 180.0)
            drawLine(DarkPlum, c, Offset(c.x + (r * 0.45f * cos(hrAngle)).toFloat(), c.y + (r * 0.45f * sin(hrAngle)).toFloat()), 5f, StrokeCap.Round)
            drawLine(DeepRose, c, Offset(c.x + (r * 0.68f * cos(minAngle)).toFloat(), c.y + (r * 0.68f * sin(minAngle)).toFloat()), 3.5f, StrokeCap.Round)
            drawLine(RoseGold, c, Offset(c.x + (r * 0.76f * cos(secAngle)).toFloat(), c.y + (r * 0.76f * sin(secAngle)).toFloat()), 2f, StrokeCap.Round)
            drawCircle(DeepRose, radius = 5f, center = c)
        }
    }
}

/**
 * True 3D Card Flip container (`rotationY` 0° <-> 180° with perspective cameraDistance).
 */
@Composable
fun Flip3DCard(
    flipped: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    front: @Composable () -> Unit,
    back: @Composable () -> Unit,
) {
    val motion = LocalMotionQuality.current
    val rotation by animateFloatAsState(
        targetValue = if (flipped) 180f else 0f,
        animationSpec = if (motion == MotionQuality.REDUCED) tween(0) else spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMediumLow),
        label = "card_flip",
    )
    Box(
        modifier = modifier
            .graphicsLayer {
                rotationY = rotation
                cameraDistance = 14f * density
            }
            .clickable(onClick = onToggle),
    ) {
        if (rotation <= 90f) {
            front()
        } else {
            Box(modifier = Modifier.graphicsLayer { rotationY = 180f }) {
                back()
            }
        }
    }
}

/**
 * Extruded layered 3D Circular Progress Ring with glowing tip and specular rim.
 */
@Composable
fun Progress3DRing(
    progress: Float,
    label: String,
    modifier: Modifier = Modifier,
    size: Dp = 96.dp,
    accent: Color = DeepRose,
) {
    val motion = LocalMotionQuality.current
    val animProg by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = if (motion == MotionQuality.REDUCED) tween(0) else spring(stiffness = Spring.StiffnessLow),
        label = "ring3d",
    )
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize().padding(8.dp)) {
            val strokeW = 14f
            // Depth track shadow
            drawArc(
                color = DepthShadowPink,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(strokeW + 4f, cap = StrokeCap.Round),
            )
            drawArc(
                color = SoftPink.copy(alpha = 0.55f),
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(strokeW, cap = StrokeCap.Round),
            )
            if (animProg > 0.005f) {
                drawArc(
                    brush = Brush.sweepGradient(listOf(accent, RosePink, RoseGold, accent)),
                    startAngle = -90f,
                    sweepAngle = animProg * 360f,
                    useCenter = false,
                    style = Stroke(strokeW, cap = StrokeCap.Round),
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = accent,
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * Joyful 3D Celebration Overlay triggered upon completing a lecture or major study milestone.
 * Features rotating 3D trophy badge, pink radiant burst, drifting rose-gold confetti particles,
 * personalized Arabic message, and optional gentle sound chime.
 */
@Composable
fun LectureCelebration3DOverlay(
    visible: Boolean,
    message: String,
    soundEnabled: Boolean,
    onDismiss: () -> Unit,
) {
    if (!visible) return
    val burst = remember { Animatable(0f) }
    val spinY = remember { Animatable(-180f) }

    LaunchedEffect(visible) {
        if (soundEnabled) {
            runCatching {
                val tone = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 28)
                tone.startTone(ToneGenerator.TONE_PROP_ACK, 180)
                delay(240L)
                tone.release()
            }
        }
        burst.animateTo(1f, tween(900, easing = FastOutSlowInEasing))
        spinY.animateTo(0f, spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessLow))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xAA2B1421))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        // Confetti particle burst
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2f, size.height / 2f)
            val colors = listOf(SoftPink, RosePink, DeepRose, RoseGold, Color.White)
            for (i in 0 until 36) {
                val angle = (i * 10f) * (PI / 180.0)
                val dist = (80f + (i % 5) * 48f) * burst.value * (size.minDimension / 540f)
                val px = c.x + (cos(angle) * dist).toFloat()
                val py = c.y + (sin(angle) * dist).toFloat() + burst.value * 40f
                drawCircle(
                    color = colors[i % colors.size].copy(alpha = (1f - burst.value * 0.45f).coerceIn(0f, 1f)),
                    radius = 6f + (i % 4) * 3f,
                    center = Offset(px, py),
                )
            }
        }

        Pink3DCard(
            glassmorphic = false,
            elevationDp = 16.dp,
            contentPadding = PaddingValues(26.dp),
            modifier = Modifier
                .fillMaxWidth(0.86f)
                .graphicsLayer {
                    rotationY = spinY.value
                    scaleX = 0.85f + burst.value * 0.15f
                    scaleY = 0.85f + burst.value * 0.15f
                    cameraDistance = 14f * density
                },
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Medical3DIllustrationTile(
                    drawableRes = R.drawable.med3d_trophy,
                    contentDescription = "إنجاز رائع",
                    size = 96.dp,
                    animateFloat = true,
                )
                UltimateBadgePill("إنجاز جديد لدكتورة يقين")
                Text(
                    text = message,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                Pink3DButton(onClick = onDismiss) {
                    Text("استكمال الرحلة")
                }
            }
        }
    }
}
