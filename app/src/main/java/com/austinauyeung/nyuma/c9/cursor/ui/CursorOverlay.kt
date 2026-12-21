package com.austinauyeung.nyuma.c9.cursor.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.graphics.toColorInt
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.austinauyeung.nyuma.c9.core.constants.CursorConstants
import com.austinauyeung.nyuma.c9.core.domain.ScreenDimensions
import com.austinauyeung.nyuma.c9.cursor.domain.CursorShape
import com.austinauyeung.nyuma.c9.cursor.domain.CursorState
import com.austinauyeung.nyuma.c9.cursor.domain.IconAlignment
import com.austinauyeung.nyuma.c9.settings.domain.OverlaySettings
import kotlinx.coroutines.delay
import java.io.File
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Renders the standard cursor overlay.
 */
@Composable
fun CursorOverlay(
    cursorState: CursorState,
    settings: OverlaySettings? = null,
    modifier: Modifier = Modifier,
    dimensions: ScreenDimensions
) {
    var cursorSize = settings?.cursorSize?.toFloat() ?: CursorConstants.DEFAULT_SIZE.toFloat()
    cursorSize *= CursorConstants.SIZE_MULTIPLIER * dimensions.getScreenScaleFactor()
    val opacity = CursorConstants.OPACITY
    val cursorColor = settings?.standardCursorHex?.let {
        try {
            Color("#$it".toColorInt())
        } catch (e: Exception) {
            Color.White
        }
    } ?: Color.White
    val matchBorder = settings?.standardCursorMatchBorder ?: false

    val iconImageUri = settings?.cursorImagePath?.takeIf {
        it.isNotEmpty() && File(it).exists()
    }
    val clickableImageUri = settings?.clickableImagePath?.takeIf {
        it.isNotEmpty() && File(it).exists()
    }
    val scrollToggleIconImageUri = settings?.scrollToggleImagePath?.takeIf {
        it.isNotEmpty() && File(it).exists()
    }

//    var customImageLoaded by remember { mutableStateOf(false) }
    val position = cursorState.position
    val density = LocalDensity.current
    val cursorDp = with(density) { cursorSize.toDp() }
    val halfCursorDp = with(density) { (cursorSize / 2f).toDp() }
    val context = LocalContext.current

    val isClickable = cursorState.clickable && settings?.checkClickable == true

    // ---- PonyDroidOS extras: idle hide, highlight ring, click flash, shapes
    val shape = settings?.cursorShape ?: CursorShape.ARROW
    val idleHideMs = (settings?.cursorIdleHide ?: 0) * 1000L
    var idleHidden by remember { mutableStateOf(false) }
    LaunchedEffect(cursorState.lastMoveTime, idleHideMs) {
        idleHidden = false
        if (idleHideMs > 0) {
            delay(idleHideMs)
            idleHidden = true
        }
    }
    var recentlyMoved by remember { mutableStateOf(true) }
    LaunchedEffect(cursorState.lastMoveTime) {
        recentlyMoved = true
        delay(700)
        recentlyMoved = false
    }
    val flash = remember { Animatable(1f) }
    LaunchedEffect(cursorState.clickTime) {
        if (cursorState.clickTime > 0L && settings?.clickFlash != false) {
            flash.snapTo(0f)
            flash.animateTo(1f, tween(durationMillis = 350))
        }
    }
    if (idleHidden && !cursorState.inScrollMode && !cursorState.isHoldActive) return
    val ringColor = settings?.highlightHex?.let {
        try {
            Color("#$it".toColorInt())
        } catch (e: Exception) {
            Color(0xFFFFD400)
        }
    } ?: Color(0xFFFFD400)
    val skin = remember(settings?.cursorSkin) { PointerSkins.find(context, settings?.cursorSkin.orEmpty())?.let { PointerSkins.load(context, it) } }
    val showRing = settings?.highlightRing == true &&
        (settings?.highlightOnlyMoving != true || recentlyMoved)

    Box(modifier = modifier
        .fillMaxSize()
        .border(
            width = if (cursorState.inScrollMode) 2.dp else 0.dp,
            color = cursorColor.copy(alpha = if (cursorState.inScrollMode && (settings?.useCustomCursorIcon != true || scrollToggleIconImageUri == null)) 1f else 0f),
        )
    ) {
        if (showRing) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    color = ringColor.copy(alpha = (settings?.highlightOpacity ?: 40) / 100f),
                    radius = cursorSize * (0.4f + (settings?.highlightSize ?: 5) * 0.15f),
                    center = position
                )
            }
        }

        val showScrollToggleIcon = (settings?.useCustomCursorIcon == true) && (cursorState.inScrollMode) && (scrollToggleIconImageUri != null)
        val showClickableIcon = !showScrollToggleIcon && (settings?.useCustomCursorIcon == true) && (isClickable) && (clickableImageUri != null)
        val showBaseCustomIcon = !showScrollToggleIcon && !showClickableIcon && (settings?.useCustomCursorIcon == true) && (iconImageUri != null)

        when {
            showScrollToggleIcon -> {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(scrollToggleIconImageUri)
                        .build(),
                    contentDescription = "Custom Scroll Toggle Cursor Icon",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(cursorDp)
                        .offset(
                            x = with(density) { position.x.toDp() } - if (settings?.scrollToggleImageAlignment == IconAlignment.CENTER) halfCursorDp else 0.dp,
                            y = with(density) { position.y.toDp() } - if (settings?.scrollToggleImageAlignment == IconAlignment.CENTER) halfCursorDp else 0.dp
                        )
                )
            }
            showClickableIcon -> {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(clickableImageUri)
                        .build(),
                    contentDescription = "Custom Clickable Cursor Icon",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(cursorDp)
                        .offset(
                            x = with(density) { position.x.toDp() } - if (settings?.clickableImageAlignment == IconAlignment.CENTER) halfCursorDp else 0.dp,
                            y = with(density) { position.y.toDp() } - if (settings?.clickableImageAlignment == IconAlignment.CENTER) halfCursorDp else 0.dp
                        )
                )
            }
            showBaseCustomIcon -> {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(iconImageUri)
                        .build(),
                    contentDescription = "Custom Cursor Icon",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(cursorDp)
                        .offset(
                            x = with(density) { position.x.toDp() } - if (settings?.cursorImageAlignment == IconAlignment.CENTER) halfCursorDp else 0.dp,
                            y = with(density) { position.y.toDp() } - if (settings?.cursorImageAlignment == IconAlignment.CENTER) halfCursorDp else 0.dp
                        )
//                        .border(1.dp, Color.Black)
//                onSuccess = {
//                    Logger.d("Successfully loaded custom cursor image")
//                    customImageLoaded = true
//                },
//                onError = {
//                    Logger.e("Failed to load custom cursor image")
//                    customImageLoaded = false
//                }
                )
            }
            skin != null -> {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val hand = skin.hand.takeIf { isClickable }
                    val i = hand ?: skin.arrow
                    // as tall as the drawn arrow; a held click presses it in a little
                    val fit = cursorSize / i.image.height
                    // pixel art only grows in whole steps, or its pixels come out uneven
                    val k = if (skin.pixel) maxOf(1, fit.roundToInt()).toFloat() else fit * if (cursorState.isHoldActive) 0.85f else 1f
                    drawImage(
                        image = i.image,
                        dstOffset = IntOffset((position.x - i.x * k).roundToInt(), (position.y - i.y * k).roundToInt()),
                        dstSize = IntSize(maxOf(1, (i.image.width * k).roundToInt()), maxOf(1, (i.image.height * k).roundToInt())),
                        filterQuality = if (skin.pixel) FilterQuality.None else FilterQuality.High
                    )
                    if (isClickable && hand == null) drawCircle(Color.Black, cursorSize * 0.25f, position, style = Stroke(width = cursorSize * 0.06f))
                }
            }
            else -> {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    if (shape != CursorShape.ARROW) {
                        drawShapeCursor(
                            shape = shape,
                            position = position,
                            cursorSize = cursorSize,
                            opacity = opacity,
                            cursorColor = cursorColor,
                            matchBorder = matchBorder,
                            isClickable = isClickable
                        )
                    } else drawDefaultCursor(
                        position = position,
                        cursorSize = cursorSize,
                        opacity = opacity,
                        cursorColor = cursorColor,
                        matchBorder = matchBorder,
                        roundedCorners = settings?.roundedCursorCorners ?: false,
                        isHoldActive = cursorState.isHoldActive,
                        isClickable = isClickable
                    )
                }
            }
        }

        if (flash.value < 1f) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    color = cursorColor.copy(alpha = (1f - flash.value) * 0.8f),
                    radius = cursorSize * (0.3f + 0.9f * flash.value),
                    center = position,
                    style = Stroke(width = cursorSize * 0.08f)
                )
            }
        }
    }
}

/** PonyDroidOS: simple built-in shapes; all of them click at their centre. */
private fun DrawScope.drawShapeCursor(
    shape: CursorShape,
    position: Offset,
    cursorSize: Float,
    opacity: Float,
    cursorColor: Color,
    matchBorder: Boolean,
    isClickable: Boolean
) {
    val border = if (matchBorder) cursorColor else Color.Black
    val w = cursorSize * 0.1f
    when (shape) {
        CursorShape.CROSSHAIR -> {
            val r = cursorSize * 0.5f
            val gap = cursorSize * 0.12f
            for ((dx, dy) in listOf(1f to 0f, -1f to 0f, 0f to 1f, 0f to -1f)) {
                val start = Offset(position.x + dx * gap, position.y + dy * gap)
                val end = Offset(position.x + dx * r, position.y + dy * r)
                drawLine(border, start, end, strokeWidth = w * 2.2f, cap = StrokeCap.Round)
                drawLine(cursorColor.copy(alpha = opacity), start, end, strokeWidth = w, cap = StrokeCap.Round)
            }
        }
        CursorShape.DOT -> {
            drawCircle(cursorColor.copy(alpha = opacity), cursorSize * 0.2f, position)
            drawCircle(border, cursorSize * 0.2f, position, style = Stroke(width = w))
        }
        CursorShape.RING -> {
            drawCircle(border, cursorSize * 0.3f, position, style = Stroke(width = w * 2.2f))
            drawCircle(cursorColor.copy(alpha = opacity), cursorSize * 0.3f, position, style = Stroke(width = w))
        }
        CursorShape.ARROW -> {}
    }
    if (isClickable) {
        drawCircle(border, cursorSize * 0.45f, position, style = Stroke(width = w * 0.6f))
    }
}

private fun DrawScope.drawDefaultCursor(
    position: Offset,
    cursorSize: Float,
    opacity: Float,
    cursorColor: Color,
    matchBorder: Boolean,
    roundedCorners: Boolean,
    isHoldActive: Boolean,
    isClickable: Boolean
) {
    // Arrowhead shape
    val side1Y = cursorSize * 1.0f
    val side4Y = cursorSize * 0.7f
    val side2X = cursorSize * 0.3f
    val side2Y = side1Y - side4Y
    val side2 = sqrt(side2X.pow(2) + side2Y.pow(2))
    val side3X = side2
    val holdOffsetX = cursorSize * 0.10f
    val holdOffsetY = cursorSize * 0.25f

    val cornerRadius = cursorSize * if (roundedCorners) 0.15f else 0f
    val theta = atan2(side2X, side1Y - side4Y)

    val cursorPath = Path().apply {
        moveTo(position.x, position.y + cornerRadius)
        lineTo(position.x, position.y + side1Y - cornerRadius)
        quadraticTo(position.x, position.y + side1Y, position.x + cornerRadius * sin(theta), position.y + side1Y - cornerRadius * cos(theta))
        lineTo(position.x + side2X - cornerRadius * sin(theta), position.y + side4Y + cornerRadius * cos(theta))
        quadraticTo(position.x + side2X, position.y + side4Y, position.x + side2X + cornerRadius, position.y + side4Y)
        lineTo(position.x + side2X + side3X - cornerRadius, position.y + side4Y)
        quadraticTo(position.x + side2X + side3X, position.y + side4Y, position.x + side2X + side3X - cornerRadius * sin(theta), position.y + side4Y - cornerRadius * cos(theta))
        lineTo(position.x + cornerRadius * cos(theta), position.y + cornerRadius * sin(theta))
        quadraticTo(position.x, position.y, position.x, position.y + cornerRadius)
        close()
    }

    drawPath(
        path = cursorPath,
        color = cursorColor.copy(alpha = opacity),
    )

    drawPath(
        path = cursorPath,
        color = if (matchBorder) cursorColor else Color.Black,
        style = Stroke(width = cursorSize * 0.1f),
    )

    if (isClickable) {
        val radius = cursorSize * 0.25f
        val center = Offset(position.x, position.y)
        val rect = Rect(
            left = center.x - radius,
            top = center.y - radius,
            right = center.x + radius,
            bottom = center.y + radius
        )
        val padding = 1
        val angle = theta * 180 / PI
        val path = Path().apply {
            arcTo(
                rect = rect,
                startAngleDegrees = ((1 - padding) * angle).toFloat(),
                sweepAngleDegrees = -(360 - (90 - angle) - 2 * padding * angle).toFloat(),
                forceMoveTo = false
            )
        }
        drawPath(path, if (matchBorder) cursorColor else Color.Black, style = Stroke(width = cursorSize * 0.1f))
    }

    // Trace bottom of cursor
    if (isHoldActive) {
        val holdPath =
            Path().apply {
                moveTo(position.x + holdOffsetX, position.y + side1Y + holdOffsetY)
                lineTo(position.x + side2X + holdOffsetX, position.y + side4Y + holdOffsetY)
                lineTo(
                    position.x + side2X + side3X + holdOffsetX,
                    position.y + side4Y + holdOffsetY
                )
            }

        drawPath(
            path = holdPath,
            color = Color.Black,
            style = Stroke(width = cursorSize * 0.1f)
        )
    }
}
