package app.montjoie.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.unit.Constraints
import app.montjoie.sky.SkyMath
import kotlin.math.abs
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.State
import app.montjoie.sky.Camera
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.snapshotFlow
import app.montjoie.compass.rememberOrientation
import app.montjoie.sky.Pointing
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.offset
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.montjoie.R
import app.montjoie.format.Format
import app.montjoie.sky.Horizontal
import app.montjoie.sky.Planet
import app.montjoie.sky.SkyObject
import app.montjoie.sky.SkySnapshot
import app.montjoie.sky.SkyView
import java.util.Locale
import kotlin.math.cos
import kotlin.math.exp
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import app.montjoie.sky.MilkyWayCloud
import kotlin.math.log2
import kotlin.math.sin

internal val SkyBackground = Color(0xFF0B1026)
internal val SkyGrid = Color(0x33A0B4FF)
internal val SkyLine = Color(0x9980A0E0)
/** The Milky Way's colour; each cloud's strength sets how much of it shows. */
private val MilkyWayGlow = Color(0xFFE8EDFF)
internal val SkyLabel = Color(0xCCA8BCEA)
internal val SkyCardinal = Color(0xFFE0E6FF)
internal val SelectedRing = Color(0xFFFFC107)
private val DOME_MARGIN = 30.dp

/**
 * Where the phone points, and whether it's raised towards the sky. Raised above −15°, the night
 * sky becomes the pointing view; it goes back to the map only once nearly flat (below −60°), so
 * looking at the horizon or just under it keeps the pointing view.
 */
class SkyPointer(val camera: State<Camera?>) {
    var pointing by mutableStateOf(false)
    var fov by mutableFloatStateOf(POINTING_FOV)

    /** Quarter turns clockwise that keep the controls upright, from the camera's roll. */
    var quarterTurns by mutableIntStateOf(0)
}

@Composable
fun rememberSkyPointer(declination: Double?): SkyPointer {
    val orientation = rememberOrientation()
    val camera = remember(declination) { derivedStateOf { orientation.value?.let { Pointing.camera(it, declination ?: 0.0) } } }
    val pointer = remember(camera) { SkyPointer(camera) }
    LaunchedEffect(pointer) {
        snapshotFlow { camera.value?.aim?.altitude }.collect { alt ->
            if (alt == null) return@collect
            if (alt > POINTING_ENTER_DEG) pointer.pointing = true else if (alt < POINTING_LEAVE_DEG) pointer.pointing = false
        }
    }
    LaunchedEffect(pointer) {
        snapshotFlow { camera.value?.roll }.collect { roll ->
            if (roll == null) return@collect
            // Turn only once well past the half-way angle, so it doesn't flicker around 45°.
            val off = SkyMath.norm(roll - pointer.quarterTurns * 90.0).let { if (it > 180) it - 360 else it }
            if (abs(off) > 60) pointer.quarterTurns = Math.floorMod(Math.round(roll / 90).toInt(), 4)
        }
    }
    return pointer
}

/**
 * The pointing view, over the whole screen: the sky behind the phone, with a Details switch.
 * When [details] is on, a cross in the middle aims at objects and a small box describes them.
 */
@Composable
fun SkyPointingScreen(sky: SkySnapshot, pointer: SkyPointer, southern: Boolean, details: Boolean, onDetails: (Boolean) -> Unit) {
    val targetKey by remember(sky, pointer, details) {
        derivedStateOf {
            if (!details) null else pointer.camera.value?.let { Pointing.target(sky, it, targetReach(pointer.fov))?.key }
        }
    }
    val target = sky.tappable.firstOrNull { it.key == targetKey }
    Box(Modifier.fillMaxSize().background(SkyBackground)) {
        SkyPointingView(sky, pointer.camera, target, details, pointer.fov, onFov = { pointer.fov = it }, southern, Modifier.fillMaxSize())
        // The controls turn with the phone, a quarter at a time, so they stay readable even when
        // the screen doesn't rotate; they sit along whichever edge is at the bottom.
        Box(Modifier.fillMaxSize().systemBarsPadding().quarterTurns(pointer.quarterTurns)) {
            Row(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                FilterChip(
                    selected = details,
                    onClick = { onDetails(!details) },
                    label = { Text(stringResource(R.string.sky_details)) },
                    leadingIcon = if (details) {
                        { Icon(Icons.Filled.Check, contentDescription = null, Modifier.size(FilterChipDefaults.IconSize)) }
                    } else {
                        null
                    },
                    colors = FilterChipDefaults.filterChipColors(containerColor = SkyBackground.copy(alpha = 0.7f)),
                )
                Spacer(Modifier.weight(1f))
                if (target != null) CompactDetails(target, Modifier.widthIn(max = 220.dp))
            }
        }
    }
}

/**
 * Turns the content by [turns] quarter turns clockwise, laid out as if the screen were turned:
 * width and height swap for odd turns.
 */
private fun Modifier.quarterTurns(turns: Int): Modifier = layout { measurable, constraints ->
    val swap = turns % 2 != 0
    val placeable = measurable.measure(
        if (swap) Constraints(constraints.minHeight, constraints.maxHeight, constraints.minWidth, constraints.maxWidth) else constraints,
    )
    val w = if (swap) placeable.height else placeable.width
    val h = if (swap) placeable.width else placeable.height
    layout(w, h) {
        placeable.placeWithLayer((w - placeable.width) / 2, (h - placeable.height) / 2) { rotationZ = turns * 90f }
    }
}

/**
 * The night sky map over the current position: a round map with the zenith in the centre and the
 * horizon on the edge, turned so the direction faced ([heading], north when null) is at the top.
 * It runs a little into the screen's side margins, to be as large as possible.
 */
@Composable
fun SkySection(
    sky: SkySnapshot?,
    heading: Double?,
    southern: Boolean,
    red: Boolean,
    onRed: (Boolean) -> Unit,
) {
    if (sky == null) {
        Text(stringResource(R.string.sky_needs_position), style = MaterialTheme.typography.bodyMedium)
        return
    }
    var selectedKey by rememberSaveable { mutableStateOf<String?>(null) }
    val selected = sky.tappable.firstOrNull { it.key == selectedKey }
    Box(Modifier.bleed(12.dp)) {
        SkyDome(sky, heading ?: 0.0, selected, southern, onTap = { selectedKey = it?.key })
    }
    Text(
        stringResource(if (heading == null) R.string.sky_north_up else R.string.sky_tap_hint),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        FilterChip(
            selected = red,
            onClick = { onRed(!red) },
            label = { Text(stringResource(R.string.red_light)) },
            leadingIcon = if (red) {
                { Icon(Icons.Filled.Check, contentDescription = null, Modifier.size(FilterChipDefaults.IconSize)) }
            } else {
                null
            },
        )
    }
    selected?.let { SkyDetails(it) }
}

private const val POINTING_ENTER_DEG = -15.0
private const val POINTING_LEAVE_DEG = -60.0

/** Lets content spread [amount] beyond its parent's padding on both sides. */
private fun Modifier.bleed(amount: Dp) = layout { measurable, constraints ->
    val extra = amount.roundToPx()
    val placeable = measurable.measure(constraints.offset(horizontal = 2 * extra))
    layout(placeable.width - 2 * extra, placeable.height) { placeable.place(-extra, 0) }
}

/** When it's fully dark tonight, the Moon, and the planets up now. */
@Composable
fun TonightCard(sky: SkySnapshot) {
    val time = rememberTimeFormatter()
    InfoCard(stringResource(R.string.tonight)) {
        val d = sky.darkness
        val darkness = when {
            d.darkNow && d.end != null -> stringResource(R.string.dark_until, d.end.format(time))
            d.darkNow -> stringResource(R.string.dark_all_night)
            d.start != null && d.end != null -> stringResource(R.string.time_range, d.start.format(time), d.end.format(time))
            d.start != null -> stringResource(R.string.dark_from, d.start.format(time))
            else -> stringResource(R.string.no_darkness)
        }
        LabeledRow(stringResource(R.string.full_darkness), darkness)
        val moon = sky.moonInfo
        LabeledRow(
            stringResource(R.string.moon),
            stringResource(moon.phase.label()) + " · " + String.format(Locale.getDefault(), "%.0f %%", moon.illumination * 100),
        )
        // In time order, next first.
        listOfNotNull(
            sky.nextMoonrise?.let { R.string.moonrise to it },
            sky.nextMoonset?.let { R.string.moonset to it },
        ).sortedBy { it.second }.forEach { (label, at) ->
            val where = if (label == R.string.moonrise) sky.nextMoonriseAzimuth?.let { " · " + Format.heading(it) } else null
            LabeledRow(stringResource(label), at.format(time) + (where ?: ""))
        }
        val up = sky.planets.filter { it.position.altitude > 0 }.sortedBy { it.magnitude }
        LabeledRow(
            stringResource(R.string.planets_up),
            if (up.isEmpty()) stringResource(R.string.none) else up.map { stringResource(it.planet.planet.label()) }.joinToString(", "),
        )
    }
}

/** Identifies an object across sky refreshes, so the selection survives them. */
internal val SkyObject.key: String
    get() = when (this) {
        is SkyObject.StarObject -> "star:${star.hr}"
        is SkyObject.PlanetObject -> "planet:${planet.planet}"
        is SkyObject.MoonObject -> "moon"
        is SkyObject.SunObject -> "sun"
    }

internal val french get() = Locale.getDefault().language == "fr"

@Composable
internal fun SkyObject.title(): String = when (this) {
    is SkyObject.StarObject -> star.name(french).ifEmpty { stringResource(R.string.sky_star_number, star.hr) }
    is SkyObject.PlanetObject -> stringResource(planet.planet.label())
    is SkyObject.MoonObject -> stringResource(R.string.moon)
    is SkyObject.SunObject -> stringResource(R.string.sun)
}

internal fun Planet.label(): Int = when (this) {
    Planet.MERCURY -> R.string.planet_mercury
    Planet.VENUS -> R.string.planet_venus
    Planet.MARS -> R.string.planet_mars
    Planet.JUPITER -> R.string.planet_jupiter
    Planet.SATURN -> R.string.planet_saturn
}

internal fun Planet.color(): Color = when (this) {
    Planet.MERCURY -> Color(0xFFD8D0C0)
    Planet.VENUS -> Color(0xFFFFF6D8)
    Planet.MARS -> Color(0xFFFF8A65)
    Planet.JUPITER -> Color(0xFFFFE0B2)
    Planet.SATURN -> Color(0xFFFFE082)
}

/** Star colour from its B–V index: blue-white for hot stars, orange to red for cool ones. */
internal fun starColor(bv: Double?): Color = when {
    bv == null -> Color.White
    bv < 0.0 -> Color(0xFFCCDAFF)
    bv < 0.3 -> Color(0xFFF4F6FF)
    bv < 0.8 -> Color(0xFFFFF8EC)
    bv < 1.3 -> Color(0xFFFFE8C8)
    else -> Color(0xFFFFD2A8)
}

/** Stars fainter than this are left out: a typical rural sky, and a readable map. */
internal const val FAINTEST_MAGNITUDE = 5.0

/** Dot radius in dp for a [magnitude]: Sirius about 4.5 dp, the faintest stars shown 0.7 dp. */
internal fun starRadius(magnitude: Double): Float = (0.6 * (6.2 - magnitude)).coerceIn(0.7, 4.5).toFloat()

/** A soft round glow, white, fading to nothing at its edge: one cloud of the Milky Way. */
internal fun softDot(size: Int = 64): ImageBitmap {
    val pixels = IntArray(size * size) { i ->
        val x = (i % size + 0.5) / size * 2 - 1
        val y = (i / size + 0.5) / size * 2 - 1
        val r2 = (x * x + y * y).coerceAtMost(1.0)
        val alpha = (255 * exp(-3.5 * r2) * (1 - r2)).toInt()
        (alpha shl 24) or 0xFFFFFF
    }
    return android.graphics.Bitmap.createBitmap(pixels, size, size, android.graphics.Bitmap.Config.ARGB_8888).asImageBitmap()
}

private val MilkyWayTint = ColorFilter.tint(MilkyWayGlow, BlendMode.Modulate)

/**
 * The Milky Way: each cloud a [dot] of [radius] pixels at [at] (null when it can't be shown), so
 * the overlapping clouds make one soft glow.
 */
internal fun DrawScope.drawMilkyWay(
    sky: SkySnapshot,
    dot: ImageBitmap,
    radius: (MilkyWayCloud<Horizontal>) -> Float,
    at: (index: Int) -> Offset?,
) {
    val src = IntSize(dot.width, dot.height)
    sky.milkyWay.forEachIndexed { i, cloud ->
        val o = at(i) ?: return@forEachIndexed
        val r = radius(cloud)
        if (o.x < -r || o.y < -r || o.x > size.width + r || o.y > size.height + r) return@forEachIndexed
        val d = (2 * r).toInt().coerceAtLeast(1)
        drawImage(
            dot, IntOffset.Zero, src, IntOffset((o.x - r).toInt(), (o.y - r).toInt()), IntSize(d, d),
            alpha = cloud.alpha, colorFilter = MilkyWayTint,
        )
    }
}

/** A position on a unit dome, north up; turned to the heading at draw time. */
private fun unit(h: Horizontal): Offset {
    val (x, y) = SkyView.project(h, 0.0, 1f)
    return Offset(x, y)
}

/** How far the map zooms in, and how the view follows: see [SkyDome]. */
private const val MAX_ZOOM = 6f

@Composable
private fun SkyDome(
    sky: SkySnapshot,
    heading: Double,
    selected: SkyObject?,
    southern: Boolean,
    onTap: (SkyObject?) -> Unit,
) {
    val measurer = rememberTextMeasurer()
    // A dark halo keeps labels readable over lines and stars.
    val halo = Shadow(SkyBackground, blurRadius = 6f)
    val labelStyle = TextStyle(color = SkyLabel, fontSize = 12.sp, letterSpacing = 1.sp, shadow = halo)
    val nameStyle = TextStyle(color = SkyCardinal, fontSize = 14.sp, shadow = halo)
    val cardinalStyle = TextStyle(color = SkyCardinal, fontSize = 16.sp, fontWeight = FontWeight.Bold, shadow = halo)
    val planetNames = sky.planets.associate { it.planet.planet to stringResource(it.planet.planet.label()) }
    // Projections depend on the snapshot only; the heading just turns them.
    val stars = remember(sky) { sky.stars.map { unit(it.position) to it } }
    val lines = remember(sky) { sky.lines.map { line -> line.map { unit(it) to (it.altitude > 0) } } }
    val milkyWay = remember(sky) { sky.milkyWay.map { unit(it.position) } }
    val dot = remember { softDot() }

    // The view: zoom factor, and the point of the north-up unit dome shown in the middle. Keeping
    // the centre in sky coordinates means the patch you zoomed on stays put as you turn.
    var zoom by rememberSaveable { mutableFloatStateOf(1f) }
    var centreX by rememberSaveable { mutableFloatStateOf(0f) }
    var centreY by rememberSaveable { mutableFloatStateOf(0f) }
    val currentSky by rememberUpdatedState(sky)
    val currentHeading by rememberUpdatedState(heading)

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clipToBounds()
            .pointerInput(Unit) {
                detectTransformGestures { centroid, pan, zoomChange, _ ->
                    val radius = size.width / 2f - DOME_MARGIN.toPx()
                    val c = Offset(size.width / 2f, size.height / 2f)
                    val turn = DomeTurn(currentHeading)
                    // The sky point under the fingers stays under them while zooming.
                    val under = Offset(centreX, centreY) + turn.back(centroid - c) / (zoom * radius)
                    val newZoom = (zoom * zoomChange).coerceIn(1f, MAX_ZOOM)
                    val centre = clampCentre(under - turn.back(centroid + pan - c) / (newZoom * radius), newZoom)
                    zoom = newZoom
                    centreX = centre.x
                    centreY = centre.y
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = {
                        zoom = 1f
                        centreX = 0f
                        centreY = 0f
                    },
                    onTap = { tap ->
                        val radius = size.width / 2f - DOME_MARGIN.toPx()
                        val c = Offset(size.width / 2f, size.height / 2f)
                        val u = Offset(centreX, centreY) + DomeTurn(currentHeading).back(tap - c) / (zoom * radius)
                        val reach = 32.dp.toPx() / (zoom * radius)
                        onTap(SkyView.objectAt(currentSky, u.x, u.y, 0.0, 1f, reach))
                    },
                )
            },
    ) {
        val margin = DOME_MARGIN.toPx()
        val radius = size.minDimension / 2f - margin
        val scale = zoom * radius
        val c = center
        val turn = DomeTurn(heading)
        val centre = Offset(centreX, centreY)
        fun place(u: Offset) = c + turn.to(u - centre) * scale
        fun place(p: Horizontal) = place(unit(p))

        // Zooming in shows fainter stars, more names and the smaller constellations.
        val steps = log2(zoom)
        val faintest = (FAINTEST_MAGNITUDE + 0.5 * steps).coerceAtMost(6.0)
        val namedUpTo = 1.6 + 1.3 * steps
        val maxRank = if (zoom < 1.8f) 1 else if (zoom < 3f) 2 else 3
        val sizeBoost = 1f + 0.2f * steps

        val domeCentre = place(Offset.Zero)
        drawCircle(SkyBackground, scale, domeCentre)
        val dome = Path().apply { addOval(Rect(domeCentre, scale)) }
        clipPath(dome) {
            drawMilkyWay(sky, dot, { (it.radius / 90 * scale).toFloat() }) { place(milkyWay[it]) }
            for (alt in listOf(30f, 60f)) drawCircle(SkyGrid, scale * (90 - alt) / 90, domeCentre, style = Stroke(1f))
            for (line in lines) {
                for (i in 1 until line.size) {
                    val (a, aUp) = line[i - 1]
                    val (b, bUp) = line[i]
                    if (aUp || bUp) drawLine(SkyLine, place(a), place(b), strokeWidth = 1.dp.toPx())
                }
            }
            for ((u, st) in stars) {
                if (st.magnitude > faintest) continue
                val at = place(u)
                if (at.x < -10 || at.y < -10 || at.x > size.width + 10 || at.y > size.height + 10) continue
                val r = starRadius(st.magnitude).dp.toPx() * sizeBoost
                val alpha = if (st.magnitude > faintest - 1) 0.7f else 1f
                drawCircle(starColor(st.star.colorIndex).copy(alpha = alpha), r, at)
            }
        }
        drawCircle(SkyGrid.copy(alpha = 0.6f), scale, domeCentre, style = Stroke(1.5f))

        val visiblePlanets = sky.planets.filter { it.position.altitude >= 0 }
        for (p in visiblePlanets) drawCircle(p.planet.planet.color(), 4.5.dp.toPx() * sizeBoost, place(p.position))
        if (sky.moon.position.altitude > -0.5) {
            drawMoonPhase(
                place(sky.moon.position), 7.dp.toPx() * sizeBoost, sky.moon.illumination, sky.moon.waxing != southern,
                darkColor = Color(0xFF3A3F55), litColor = Color(0xFFF4EBC8), outline = Color(0x66F4EBC8),
            )
        } else {
            // Down: a dimmer moon just outside the horizon, where it will rise.
            sky.nextMoonriseAzimuth?.let { az ->
                val dir = place(Horizontal(az, 0.0)) - domeCentre
                val at = domeCentre + dir * ((scale + 7.5.dp.toPx()) / scale)
                val m = 8.dp.toPx()
                drawMoonPhase(
                    Offset(at.x.coerceIn(m, size.width - m), at.y.coerceIn(m, size.height - m)),
                    5.5.dp.toPx(), sky.moon.illumination, sky.moon.waxing != southern,
                    darkColor = Color(0xFF2A2E40), litColor = Color(0xB3F4EBC8), outline = Color(0x55F4EBC8),
                )
            }
        }
        if (sky.sun.position.altitude > -0.5) drawCircle(Color(0xFFFFD54F), 8.dp.toPx() * sizeBoost, place(sky.sun.position))

        selected?.let { drawCircle(SelectedRing, 12.dp.toPx() * sizeBoost, place(it.position), style = Stroke(2.dp.toPx())) }

        // Labels by priority; one that would overlap a label already placed is left out.
        val taken = mutableListOf<Rect>()
        val gap = 6.dp.toPx() * sizeBoost
        for (p in visiblePlanets) {
            val color = p.planet.planet.color()
            drawLabel(measurer, planetNames.getValue(p.planet.planet), place(p.position) + Offset(gap + 2.dp.toPx(), 0f), nameStyle.copy(color = color), taken)
        }
        for ((u, st) in stars) {
            if (st.star.name.isEmpty() || st.magnitude > namedUpTo || st.magnitude > faintest || st.position.altitude <= 0) continue
            drawLabel(measurer, st.star.name(french), place(u) + Offset(gap, 0f), nameStyle, taken)
        }
        for (label in sky.constellationLabels.sortedBy { it.constellation.rank }) {
            if (label.constellation.rank > maxRank || label.position.altitude < 5) continue
            drawLabel(measurer, label.constellation.name(french).uppercase(), place(label.position), labelStyle, taken, centered = true)
        }

        // Cardinal points just outside the horizon; zoomed in, they wait at the edge of the view.
        for (az in listOf(0.0, 90.0, 180.0, 270.0)) {
            val onHorizon = place(Horizontal(az, 0.0))
            val out = (onHorizon - domeCentre) * ((scale + margin * 0.7f) / scale)
            val at = domeCentre + out
            val m = margin * 0.6f
            drawLabel(
                measurer, Format.compass(az),
                Offset(at.x.coerceIn(m, size.width - m), at.y.coerceIn(m, size.height - m)),
                cardinalStyle, null, centered = true,
            )
        }
        if (heading != 0.0) {
            val tick = Path().apply {
                moveTo(c.x, 2.dp.toPx())
                lineTo(c.x - 6.dp.toPx(), 2.dp.toPx())
                lineTo(c.x, 12.dp.toPx())
                lineTo(c.x + 6.dp.toPx(), 2.dp.toPx())
                close()
            }
            drawPath(tick, SelectedRing)
        }
    }
}

/** Turns the north-up dome so [heading] is at the top, and back. */
private class DomeTurn(heading: Double) {
    private val cosH = cos(Math.toRadians(heading)).toFloat()
    private val sinH = sin(Math.toRadians(heading)).toFloat()
    fun to(v: Offset) = Offset(v.x * cosH + v.y * sinH, v.y * cosH - v.x * sinH)
    fun back(v: Offset) = Offset(v.x * cosH - v.y * sinH, v.y * cosH + v.x * sinH)
}

/** Keeps the view on the dome: the further in, the further the centre may move from the zenith. */
private fun clampCentre(centre: Offset, zoom: Float): Offset {
    val limit = 1f - 1f / zoom
    val d = centre.getDistance()
    return if (d <= limit) centre else centre * (limit / d)
}

/** Draws [text] at [at] unless it would overlap one of the [taken] areas, which it then joins. */
internal fun DrawScope.drawLabel(
    measurer: TextMeasurer,
    text: String,
    at: Offset,
    style: TextStyle,
    taken: MutableList<Rect>?,
    centered: Boolean = false,
) {
    val layout = measurer.measure(text, style)
    val topLeft = if (centered) {
        Offset(at.x - layout.size.width / 2f, at.y - layout.size.height / 2f)
    } else {
        Offset(at.x, at.y - layout.size.height / 2f)
    }
    if (taken != null) {
        val area = Rect(topLeft, Size(layout.size.width.toFloat(), layout.size.height.toFloat())).inflate(2f)
        if (taken.any { it.overlaps(area) }) return
        taken += area
    }
    drawText(layout, topLeft = topLeft)
}

/** A few lines on [o] for the pointing view: name, then what kind of object and where. */
@Composable
private fun CompactDetails(o: SkyObject, modifier: Modifier = Modifier) {
    val locale = Locale.getDefault()
    val about = when (o) {
        is SkyObject.StarObject -> listOfNotNull(
            o.constellation?.name(french),
            stringResource(R.string.sky_magnitude) + " " + String.format(locale, "%.1f", o.magnitude),
        ).joinToString(" · ")
        is SkyObject.PlanetObject -> stringResource(R.string.sky_magnitude) + " " + String.format(locale, "%.1f", o.magnitude) +
            " · " + stringResource(R.string.sky_distance_au, String.format(locale, "%.2f", o.planet.distanceAu))
        is SkyObject.MoonObject -> stringResource(R.string.illumination) + " " + String.format(locale, "%.0f %%", o.illumination * 100)
        is SkyObject.SunObject -> null
    }
    Column(
        modifier
            .background(SkyBackground.copy(alpha = 0.8f), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Text(o.title(), style = MaterialTheme.typography.titleMedium, color = SkyCardinal)
        about?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = SkyLabel) }
        Text(
            Format.heading(o.position.azimuth) + " · " + Format.degrees(o.position.altitude),
            style = MaterialTheme.typography.bodySmall,
            color = SkyLabel,
        )
    }
}

@Composable
internal fun SkyDetails(o: SkyObject) {
    InfoCard(o.title()) {
        if (o is SkyObject.StarObject) {
            o.constellation?.let { LabeledRow(stringResource(R.string.sky_constellation), it.name(french)) }
        }
        if (o !is SkyObject.SunObject && o !is SkyObject.MoonObject) {
            LabeledRow(stringResource(R.string.sky_magnitude), String.format(Locale.getDefault(), "%.1f", o.magnitude))
        }
        if (o is SkyObject.MoonObject) {
            LabeledRow(stringResource(R.string.illumination), String.format(Locale.getDefault(), "%.0f %%", o.illumination * 100))
        }
        if (o is SkyObject.PlanetObject) {
            LabeledRow(
                stringResource(R.string.sky_distance),
                stringResource(R.string.sky_distance_au, String.format(Locale.getDefault(), "%.2f", o.planet.distanceAu)),
            )
        }
        LabeledRow(stringResource(R.string.position_now), skyPosition(o.position.azimuth, o.position.altitude))
    }
}
