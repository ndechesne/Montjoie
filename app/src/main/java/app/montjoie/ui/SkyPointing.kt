package app.montjoie.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.montjoie.format.Format
import app.montjoie.sky.Camera
import app.montjoie.sky.Horizontal
import app.montjoie.sky.Pointing
import app.montjoie.sky.SkyObject
import app.montjoie.sky.SkySnapshot
import kotlin.math.log2
import kotlin.math.tan

/** Field of view across the screen's width, in degrees: default and pinch limits. */
internal const val POINTING_FOV = 60f
private const val MIN_FOV = 15f
private const val MAX_FOV = 100f

/** Within this angle of the aim, an object is named (scaled with the field of view). */
internal fun targetReach(fov: Float) = fov / 15.0

/**
 * The sky behind the phone, as through a window, with [target] the object picked near the middle. The
 * camera is read in the draw phase only, so following the sensor doesn't recompose.
 */
@Composable
fun SkyPointingView(
    sky: SkySnapshot,
    camera: State<Camera?>,
    target: SkyObject?,
    /** Draw the aiming cross and ring the [target]. */
    aiming: Boolean,
    fov: Float,
    onFov: (Float) -> Unit,
    southern: Boolean,
    modifier: Modifier = Modifier,
) {
    val measurer = rememberTextMeasurer()
    val halo = Shadow(SkyBackground, blurRadius = 6f)
    val labelStyle = TextStyle(color = SkyLabel, fontSize = 12.sp, letterSpacing = 1.sp, shadow = halo)
    val nameStyle = TextStyle(color = SkyCardinal, fontSize = 14.sp, shadow = halo)
    val horizonStyle = TextStyle(color = SkyCardinal, fontSize = 15.sp, fontWeight = FontWeight.Bold, shadow = halo)
    val planetNames = sky.planets.associate { it.planet.planet to stringResource(it.planet.planet.label()) }
    val currentFov by androidx.compose.runtime.rememberUpdatedState(fov)
    val dot = androidx.compose.runtime.remember { softDot() }
    // The last roll known, kept while aiming near the zenith where it isn't defined.
    val lastRoll = androidx.compose.runtime.remember { FloatArray(1) }

    Canvas(
        modifier = modifier
            .clipToBounds()
            .pointerInput(Unit) {
                detectTransformGestures { _, _, zoom, _ -> onFov((currentFov / zoom).coerceIn(MIN_FOV, MAX_FOV)) }
            },
    ) {
        drawRect(SkyBackground)
        val cam = camera.value ?: return@Canvas
        val focal = (size.width / 2 / tan(Math.toRadians(fov / 2.0))).toFloat()
        val c = center
        fun at(h: Horizontal): Offset? = Pointing.project(h, cam, focal)?.let { (x, y) -> Offset(c.x + x, c.y + y) }
        fun onScreen(o: Offset) = o.x > -40 && o.y > -40 && o.x < size.width + 40 && o.y < size.height + 40

        // Zooming in (a narrower view) shows fainter stars and more names.
        val steps = log2(POINTING_FOV / fov).coerceAtLeast(0f)
        val faintest = (FAINTEST_MAGNITUDE + 0.5 * steps).coerceAtMost(6.0)
        val namedUpTo = 1.6 + 1.3 * steps
        val sizeBoost = 1.3f + 0.2f * steps

        drawMilkyWay(sky, dot, { focal * Math.toRadians(it.radius).toFloat() }) { at(sky.milkyWay[it].position) }
        // The horizon, every 2°, broken where it goes behind the camera.
        val horizon = (0..180).map { at(Horizontal(it * 2.0, 0.0)) }
        for (i in 1 until horizon.size) {
            val a = horizon[i - 1]
            val b = horizon[i]
            if (a != null && b != null) drawLine(SkyCardinal.copy(alpha = 0.5f), a, b, strokeWidth = 1.5.dp.toPx())
        }
        for (line in sky.lines) {
            for (i in 1 until line.size) {
                if (line[i - 1].altitude < 0 && line[i].altitude < 0) continue
                val a = at(line[i - 1]) ?: continue
                val b = at(line[i]) ?: continue
                drawLine(SkyLine, a, b, strokeWidth = 1.dp.toPx())
            }
        }
        val shownStars = sky.stars.mapNotNull { s ->
            if (s.magnitude > faintest) return@mapNotNull null
            val o = at(s.position)?.takeIf(::onScreen) ?: return@mapNotNull null
            // Below the horizon, dimmed: the ground hides them.
            val alpha = if (s.position.altitude < 0) 0.3f else if (s.magnitude > faintest - 1) 0.7f else 1f
            drawCircle(starColor(s.star.colorIndex).copy(alpha = alpha), starRadius(s.magnitude).dp.toPx() * sizeBoost, o)
            s to o
        }
        val shownPlanets = sky.planets.mapNotNull { p ->
            val o = at(p.position)?.takeIf(::onScreen) ?: return@mapNotNull null
            drawCircle(p.planet.planet.color(), 5.dp.toPx() * sizeBoost, o)
            p to o
        }
        at(sky.moon.position)?.takeIf(::onScreen)?.let { o ->
            drawMoonPhase(
                o, 9.dp.toPx() * sizeBoost, sky.moon.illumination, sky.moon.waxing != southern,
                darkColor = Color(0xFF3A3F55), litColor = Color(0xFFF4EBC8), outline = Color(0x66F4EBC8),
            )
        }
        at(sky.sun.position)?.takeIf(::onScreen)?.let { drawCircle(Color(0xFFFFD54F), 10.dp.toPx() * sizeBoost, it) }

        // The aim: a small cross in the middle; the object picked near it gets a ring.
        if (aiming) {
            val arm = 7.dp.toPx()
            val hole = 2.5.dp.toPx()
            val cross = SelectedRing.copy(alpha = 0.8f)
            val w = 1.5.dp.toPx()
            drawLine(cross, Offset(c.x - arm, c.y), Offset(c.x - hole, c.y), strokeWidth = w)
            drawLine(cross, Offset(c.x + hole, c.y), Offset(c.x + arm, c.y), strokeWidth = w)
            drawLine(cross, Offset(c.x, c.y - arm), Offset(c.x, c.y - hole), strokeWidth = w)
            drawLine(cross, Offset(c.x, c.y + hole), Offset(c.x, c.y + arm), strokeWidth = w)
        }
        if (aiming) target?.let { t -> at(t.position)?.let { drawCircle(SelectedRing, 12.dp.toPx() * sizeBoost, it, style = Stroke(2.dp.toPx())) } }

        // Labels stay level with the horizon however the phone is turned, even when the screen
        // doesn't rotate: they're laid out in a frame turned by the roll, around the centre.
        val roll = cam.roll?.toFloat()?.also { lastRoll[0] = it } ?: lastRoll[0]
        val r = Math.toRadians(roll.toDouble())
        val cosR = kotlin.math.cos(r).toFloat()
        val sinR = kotlin.math.sin(r).toFloat()
        fun level(o: Offset): Offset {
            val d = o - c
            return Offset(c.x + d.x * cosR + d.y * sinR, c.y - d.x * sinR + d.y * cosR)
        }
        rotate(roll, c) {
            val taken = mutableListOf<Rect>()
            val gap = 7.dp.toPx() * sizeBoost
            for ((az, label) in (0 until 8).map { it * 45.0 to Format.compass(it * 45.0) }) {
                at(Horizontal(az, 0.0))?.takeIf(::onScreen)?.let {
                    drawLabel(measurer, label, level(it) + Offset(0f, 12.dp.toPx()), horizonStyle, taken, centered = true)
                }
            }
            for ((p, o) in shownPlanets) {
                val color = p.planet.planet.color()
                drawLabel(measurer, planetNames.getValue(p.planet.planet), level(o) + Offset(gap + 2.dp.toPx(), 0f), nameStyle.copy(color = color), taken)
            }
            for ((s, o) in shownStars) {
                if (s.star.name.isEmpty() || s.magnitude > namedUpTo) continue
                drawLabel(measurer, s.star.name(french), level(o) + Offset(gap, 0f), nameStyle, taken)
            }
            val maxRank = if (fov > 70f) 1 else if (fov > 35f) 2 else 3
            for (label in sky.constellationLabels.sortedBy { it.constellation.rank }) {
                if (label.constellation.rank > maxRank) continue
                val o = at(label.position)?.takeIf(::onScreen) ?: continue
                drawLabel(measurer, label.constellation.name(french).uppercase(), level(o), labelStyle, taken, centered = true)
            }
        }
    }
}
