package com.example.ui.components

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.LruCache
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.model.ChronoContextFocus
import com.example.model.ChronoMoodMode
import com.example.model.ChronoMoodPhase
import com.example.model.FileKind
import com.example.model.KronoFileItem
import com.example.ui.icons.filled.Folder
import com.example.ui.icons.outlined.Folder
import com.example.ui.icons.rounded.CalendarMonth
import com.example.ui.theme.ActiveAccentCyan
import com.example.ui.theme.BackdropBottom
import com.example.ui.theme.BackdropMid
import com.example.ui.theme.BackdropTop
import com.example.ui.theme.ClayRecessedWell
import com.example.ui.theme.CrystalHighlight
import com.example.ui.theme.CyanGlass
import com.example.ui.theme.DeepSapphire
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.FrostedPearl
import com.example.ui.theme.GlassBorderCyan
import com.example.ui.theme.GlassLowerDepth
import com.example.ui.theme.GlassShadowDeep
import com.example.ui.theme.GlassSpecularHighlight
import com.example.ui.theme.GlassSurfaceBase
import com.example.ui.theme.IceCyan
import com.example.ui.theme.IndigoGlass
import com.example.ui.theme.LiquidEmerald
import com.example.ui.theme.MoltenAmber
import com.example.ui.theme.NeonRed
import com.example.ui.theme.NeonVioletSoft
import com.example.ui.theme.PrismaticViolet
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarmAmber
import com.example.ui.theme.WarmGold
import com.example.util.FormatUtils
import com.example.util.KronoSoundCue
import com.example.util.LocalKronoSound
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Calendar

enum class BottomNavTab(val label: String, val tag: String) {
  HOME("Home", "nav_home"),
  ALL_FILES("All Files", "nav_all_files"),
  CALENDAR("Calendar", "nav_calendar"),
  SEARCH("Search", "nav_search"),
  VAULT("Vault", "nav_vault"),
}

/**
 * Clean, modern Claymorphism pastel backdrop with soft alabaster-periwinkle depth
 * and faint pastel ambient clay glows so elevated matte clay cards pop effortlessly.
 */
@Composable
fun KronoObsidianBackdrop(
  modifier: Modifier = Modifier,
  cyanIntensity: Float = 0.22f,
  violetIntensity: Float = 0.18f,
  amberIntensity: Float = 0.14f,
  chronoMoodMode: ChronoMoodMode = ChronoMoodMode.AUTO,
  contextFocus: ChronoContextFocus = ChronoContextFocus.GENERAL,
  content: @Composable BoxScope.() -> Unit,
) {
  val currentHour = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }
  val moodPhase = remember(chronoMoodMode, currentHour) { chronoMoodMode.resolvePhase(currentHour) }

  val moodPrimaryGlow by animateColorAsState(
    targetValue =
      when (contextFocus) {
        ChronoContextFocus.VAULT -> PrismaticViolet
        ChronoContextFocus.CLEANUP -> WarmAmber
        ChronoContextFocus.CALENDAR -> LiquidEmerald
        ChronoContextFocus.DOCS -> DeepSapphire
        ChronoContextFocus.MEDIA -> IceCyan
        ChronoContextFocus.GENERAL ->
          when (moodPhase) {
            ChronoMoodPhase.MORNING -> WarmGold
            ChronoMoodPhase.AFTERNOON -> IceCyan
            ChronoMoodPhase.EVENING -> MoltenAmber
            ChronoMoodPhase.NIGHT -> IndigoGlass
          }
      },
    animationSpec = tween(420),
    label = "mood_primary_glow",
  )

  val moodSecondaryGlow by animateColorAsState(
    targetValue =
      when (moodPhase) {
        ChronoMoodPhase.MORNING -> ElectricBlue
        ChronoMoodPhase.AFTERNOON -> LiquidEmerald
        ChronoMoodPhase.EVENING -> PrismaticViolet
        ChronoMoodPhase.NIGHT -> IceCyan
      },
    animationSpec = tween(420),
    label = "mood_secondary_glow",
  )

  val backdropTopTint by animateColorAsState(
    targetValue =
      when (moodPhase) {
        ChronoMoodPhase.MORNING -> Color(0xFFF3EFEA)
        ChronoMoodPhase.AFTERNOON -> BackdropTop
        ChronoMoodPhase.EVENING -> Color(0xFFEEEBF6)
        ChronoMoodPhase.NIGHT -> Color(0xFFE3E8F6)
      },
    animationSpec = tween(420),
    label = "mood_top_tint",
  )

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(
          Brush.linearGradient(
            colors = listOf(backdropTopTint, BackdropMid, BackdropBottom),
            start = Offset.Zero,
            end = Offset(1080f, 2400f),
          )
        ),
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val w = size.width
      val h = size.height
      // Chrono-Adaptive primary clay atmosphere orb upper-left
      drawCircle(
        brush =
          Brush.radialGradient(
            colors =
              listOf(
                moodPrimaryGlow.copy(alpha = (cyanIntensity * 0.30f).coerceIn(0.04f, 0.16f)),
                Color.Transparent,
              ),
            center = Offset(w * 0.14f, h * 0.14f),
            radius = size.maxDimension * 0.54f,
          ),
        radius = size.maxDimension * 0.54f,
        center = Offset(w * 0.14f, h * 0.14f),
      )
      // Chrono-Adaptive secondary pastel cloud upper-right
      drawCircle(
        brush =
          Brush.radialGradient(
            colors =
              listOf(
                moodSecondaryGlow.copy(alpha = (violetIntensity * 0.28f).coerceIn(0.03f, 0.14f)),
                Color.Transparent,
              ),
            center = Offset(w * 0.88f, h * 0.22f),
            radius = size.maxDimension * 0.48f,
          ),
        radius = size.maxDimension * 0.48f,
        center = Offset(w * 0.88f, h * 0.22f),
      )
      // Soft warm cream-amber mist lower-right
      drawCircle(
        brush =
          Brush.radialGradient(
            colors =
              listOf(
                MoltenAmber.copy(alpha = (amberIntensity * 0.24f).coerceIn(0.02f, 0.12f)),
                Color.Transparent,
              ),
            center = Offset(w * 0.82f, h * 0.84f),
            radius = size.maxDimension * 0.46f,
          ),
        radius = size.maxDimension * 0.46f,
        center = Offset(w * 0.82f, h * 0.84f),
      )
    }
    content()
  }
}

/**
 * Tactile 3D Claymorphism Inflated Surface:
 * - Soft cool outer drop shadow (down-right) + faint white outer lift (top-left)
 * - Pillowy matte clay gradient with delicate pastel tinting
 * - Crisp top-left inner highlight + soft bottom-right inner clay depth shadow
 * - Generous rounded corners & responsive spring compression on press
 */
@Composable
fun GlassCard(
  modifier: Modifier = Modifier,
  cornerRadius: Dp = 24.dp,
  borderAccentStart: Color = GlassBorderCyan,
  borderAccentEnd: Color = PrismaticViolet,
  fillAlphaTop: Float = 0.28f,
  fillAlphaBottom: Float = 0.16f,
  elevationShadowAlpha: Float = 0.52f,
  soundCue: KronoSoundCue = KronoSoundCue.TAP,
  onClick: (() -> Unit)? = null,
  content: @Composable BoxScope.() -> Unit,
) {
  val playSound = LocalKronoSound.current
  val effectiveRadius = if (cornerRadius < 18.dp) cornerRadius else cornerRadius
  val shape = RoundedCornerShape(effectiveRadius)
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val pressScale by animateFloatAsState(
    targetValue = if (onClick != null && isPressed) 0.975f else 1f,
    animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessHigh),
    label = "clay_card_scale",
  )
  val pressDepth by animateFloatAsState(
    targetValue = if (onClick != null && isPressed) 1f else 0f,
    animationSpec = tween(80),
    label = "clay_card_depth",
  )

  val tintMixStart = (fillAlphaTop * 0.14f).coerceIn(0.02f, 0.12f)
  val tintMixEnd = (fillAlphaBottom * 0.14f).coerceIn(0.02f, 0.10f)

  val fillBrush =
    Brush.linearGradient(
      colors =
        listOf(
          GlassSpecularHighlight,
          GlassSurfaceBase,
          GlassLowerDepth.copy(alpha = 0.72f),
        ),
      start = Offset.Zero,
      end = Offset(900f, 900f),
    )

  val rimBrush =
    Brush.linearGradient(
      colors =
        listOf(
          Color.White.copy(alpha = 0.96f),
          borderAccentStart.copy(alpha = 0.24f),
          GlassShadowDeep.copy(alpha = 0.22f),
        ),
      start = Offset.Zero,
      end = Offset(800f, 800f),
    )

  Box(
    modifier =
      modifier
        .graphicsLayer {
          scaleX = pressScale
          scaleY = pressScale
        }
        .drawBehind {
          val cr = effectiveRadius.toPx()
          val shadowMult = 1f - 0.35f * pressDepth
          val yOff = 6.dp.toPx() * shadowMult
          val xOff = 2.dp.toPx() * shadowMult
          val shadowAlpha = (elevationShadowAlpha * 0.56f).coerceIn(0.18f, 0.42f)

          // 1. Top-left soft white clay ambient lift
          drawRoundRect(
            color = Color.White.copy(alpha = 0.72f * shadowMult),
            topLeft = Offset(-2.dp.toPx(), -2.dp.toPx()),
            size = size,
            cornerRadius = CornerRadius(cr, cr),
          )
          // 2. Soft diffused lower-right outer clay drop shadow
          drawRoundRect(
            color = GlassShadowDeep.copy(alpha = shadowAlpha * 0.42f),
            topLeft = Offset(xOff + 1.5.dp.toPx(), yOff + 2.dp.toPx()),
            size = size,
            cornerRadius = CornerRadius(cr + 2.dp.toPx(), cr + 2.dp.toPx()),
          )
          drawRoundRect(
            color = GlassShadowDeep.copy(alpha = shadowAlpha * 0.72f),
            topLeft = Offset(xOff, yOff),
            size = size,
            cornerRadius = CornerRadius(cr, cr),
          )
        }
        .clip(shape)
        .background(fillBrush)
        .drawBehind {
          val cr = effectiveRadius.toPx().coerceAtMost(size.minDimension / 2f)
          // Subtle pastel surface tint wash
          drawRoundRect(
            brush =
              Brush.linearGradient(
                colors =
                  listOf(
                    borderAccentStart.copy(alpha = tintMixStart),
                    Color.Transparent,
                    borderAccentEnd.copy(alpha = tintMixEnd),
                  )
              ),
            cornerRadius = CornerRadius(cr, cr),
          )
          // Inner bottom-right soft shaded clay cushion
          drawRoundRect(
            brush =
              Brush.linearGradient(
                colors =
                  listOf(
                    Color.Transparent,
                    GlassShadowDeep.copy(alpha = 0.22f + 0.08f * pressDepth),
                  ),
                start = Offset(size.width * 0.25f, size.height * 0.25f),
                end = Offset(size.width, size.height),
              ),
            topLeft = Offset(2.dp.toPx(), 2.dp.toPx()),
            size = Size((size.width - 3.dp.toPx()).coerceAtLeast(1f), (size.height - 3.dp.toPx()).coerceAtLeast(1f)),
            cornerRadius = CornerRadius((cr - 2.dp.toPx()).coerceAtLeast(4f), (cr - 2.dp.toPx()).coerceAtLeast(4f)),
            style = Stroke(width = 4.5.dp.toPx()),
          )
          // Inner top-left fluffy white clay pillow highlight
          drawRoundRect(
            brush =
              Brush.linearGradient(
                colors =
                  listOf(
                    Color.White.copy(alpha = 0.96f),
                    Color.White.copy(alpha = 0.28f),
                    Color.Transparent,
                  ),
                start = Offset.Zero,
                end = Offset(size.width * 0.65f, size.height * 0.65f),
              ),
            topLeft = Offset(1.8.dp.toPx(), 1.8.dp.toPx()),
            size = Size((size.width - 3.6.dp.toPx()).coerceAtLeast(1f), (size.height - 3.6.dp.toPx()).coerceAtLeast(1f)),
            cornerRadius = CornerRadius((cr - 1.8.dp.toPx()).coerceAtLeast(4f), (cr - 1.8.dp.toPx()).coerceAtLeast(4f)),
            style = Stroke(width = 3.2.dp.toPx()),
          )
        }
        .border(width = 1.dp, brush = rimBrush, shape = shape)
        .then(
          if (onClick != null) {
            Modifier.clickable(
              interactionSource = interactionSource,
              indication = LocalIndication.current,
              onClick = {
                playSound(soundCue)
                onClick()
              },
            )
          } else Modifier
        ),
    content = content,
  )
}

/**
 * Tactile 3D Clay Pebble Orb Button:
 * Soft inflated spherical clay puck with outer shadow, inner top-left highlight & bottom-right shading.
 */
@Composable
fun GlassBubbleButton(
  icon: ImageVector,
  contentDescription: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  size: Dp = 48.dp,
  iconSize: Dp = 22.dp,
  tint: Color = TextPrimary,
  accentStart: Color = IceCyan,
  accentEnd: Color = WarmGold,
  isActive: Boolean = false,
  badgeCount: Int = 0,
  soundCue: KronoSoundCue = KronoSoundCue.TAP,
) {
  val playSound = LocalKronoSound.current
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val pressScale by animateFloatAsState(
    targetValue = if (isPressed) 0.92f else 1f,
    animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessHigh),
    label = "clay_orb_scale",
  )
  val pressDepth by animateFloatAsState(
    targetValue = if (isPressed) 1f else 0f,
    animationSpec = tween(80),
    label = "clay_orb_depth",
  )

  // Guarantee icon legibility if any caller passes white tint on a light clay surface
  val resolvedTint =
    if (!isActive && (tint == FrostedPearl || tint == Color.White)) {
      if (accentStart != FrostedPearl && accentStart != Color.White) accentStart else TextPrimary
    } else if (isActive && (tint == TextPrimary || tint == TextSecondary)) {
      Color.White
    } else {
      tint
    }

  val rimBrush =
    Brush.linearGradient(
      colors =
        if (isActive) {
          listOf(Color.White.copy(alpha = 0.72f), accentStart, accentEnd)
        } else {
          listOf(Color.White, GlassShadowDeep.copy(alpha = 0.24f))
        },
      start = Offset.Zero,
      end = Offset(180f, 180f),
    )

  Box(
    modifier =
      modifier
        .minimumInteractiveComponentSize()
        .size(size)
        .graphicsLayer {
          scaleX = pressScale
          scaleY = pressScale
        }
        .drawBehind {
          val radius = this.size.minDimension / 2f
          val center = Offset(this.size.width / 2f, this.size.height / 2f)
          val lift = 1f - 0.35f * pressDepth
          // White top-left outer halo
          drawCircle(
            color = Color.White.copy(alpha = 0.72f * lift),
            radius = radius,
            center = Offset(center.x - 1.5.dp.toPx(), center.y - 1.5.dp.toPx()),
          )
          // Soft drop shadow beneath clay puck
          drawCircle(
            color = (if (isActive) accentStart else GlassShadowDeep).copy(alpha = if (isActive) 0.34f else 0.36f * lift),
            radius = radius * 1.03f,
            center = Offset(center.x + 1.5.dp.toPx() * lift, center.y + 4.dp.toPx() * lift),
          )
        }
        .clip(CircleShape)
        .background(
          if (isActive) {
            Brush.linearGradient(
              colors = listOf(accentStart, accentEnd),
              start = Offset.Zero,
              end = Offset(140f, 140f),
            )
          } else {
            Brush.linearGradient(
              colors = listOf(Color.White, GlassSurfaceBase, GlassLowerDepth),
              start = Offset.Zero,
              end = Offset(140f, 140f),
            )
          }
        )
        .drawBehind {
          val strokeSize = Size(this.size.width - 3.dp.toPx(), this.size.height - 3.dp.toPx())
          val strokeTopLeft = Offset(1.5.dp.toPx(), 1.5.dp.toPx())
          // Inner top-left cushion highlight
          drawArc(
            color = Color.White.copy(alpha = if (isActive) 0.45f else 0.95f),
            startAngle = 175f,
            sweepAngle = 115f,
            useCenter = false,
            topLeft = strokeTopLeft,
            size = strokeSize,
            style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round),
          )
          // Inner bottom-right depth shading
          drawArc(
            color = GlassShadowDeep.copy(alpha = if (isActive) 0.25f else 0.28f),
            startAngle = 10f,
            sweepAngle = 100f,
            useCenter = false,
            topLeft = strokeTopLeft,
            size = strokeSize,
            style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round),
          )
        }
        .border(width = 1.dp, brush = rimBrush, shape = CircleShape)
        .clickable(
          interactionSource = interactionSource,
          indication = LocalIndication.current,
          onClick = {
            playSound(soundCue)
            onClick()
          },
        ),
    contentAlignment = Alignment.Center,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = contentDescription,
      tint = resolvedTint,
      modifier = Modifier.size(iconSize),
    )
    if (badgeCount > 0) {
      Box(
        modifier =
          Modifier.align(Alignment.TopEnd)
            .padding(2.dp)
            .size(18.dp)
            .clip(CircleShape)
            .background(
              Brush.linearGradient(listOf(WarmAmber, NeonRed))
            )
            .border(1.2.dp, Color.White, CircleShape),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = if (badgeCount > 9) "9+" else badgeCount.toString(),
          style = MaterialTheme.typography.labelSmall,
          color = Color.White,
          fontWeight = FontWeight.Bold,
        )
      }
    }
  }
}

/**
 * Tactile 3D Pastel Clay Icon Vessel for category tiles, lists, and settings rows.
 */
@Composable
fun LiquidGlassIconOrb(
  icon: ImageVector,
  contentDescription: String?,
  accent: Color,
  modifier: Modifier = Modifier,
  boxSize: Dp = 44.dp,
  iconSize: Dp = boxSize * 0.52f,
  cornerRadius: Dp = 16.dp,
  secondaryAccent: Color = ElectricBlue,
) {
  val shape = RoundedCornerShape(cornerRadius)
  Box(
    modifier =
      modifier
        .size(boxSize)
        .drawBehind {
          val cr = cornerRadius.toPx()
          drawRoundRect(
            color = GlassShadowDeep.copy(alpha = 0.26f),
            topLeft = Offset(1.dp.toPx(), 3.dp.toPx()),
            size = size,
            cornerRadius = CornerRadius(cr, cr),
          )
        }
        .clip(shape)
        .background(
          Brush.linearGradient(
            colors =
              listOf(
                Color.White,
                accent.copy(alpha = 0.14f),
                secondaryAccent.copy(alpha = 0.14f),
              ),
            start = Offset.Zero,
            end = Offset(120f, 120f),
          )
        )
        .drawBehind {
          val cr = cornerRadius.toPx()
          drawRoundRect(
            color = Color.White.copy(alpha = 0.85f),
            topLeft = Offset(1.5.dp.toPx(), 1.5.dp.toPx()),
            size = Size((size.width - 3.dp.toPx()).coerceAtLeast(1f), (size.height - 3.dp.toPx()).coerceAtLeast(1f)),
            cornerRadius = CornerRadius((cr - 1.5.dp.toPx()).coerceAtLeast(2f), (cr - 1.5.dp.toPx()).coerceAtLeast(2f)),
            style = Stroke(width = 2.dp.toPx()),
          )
          drawRoundRect(
            brush =
              Brush.linearGradient(
                listOf(Color.Transparent, GlassShadowDeep.copy(alpha = 0.18f))
              ),
            cornerRadius = CornerRadius(cr, cr),
          )
        }
        .border(
          width = 1.dp,
          brush =
            Brush.linearGradient(
              listOf(Color.White, accent.copy(alpha = 0.36f)),
              start = Offset.Zero,
              end = Offset(120f, 120f),
            ),
          shape = shape,
        ),
    contentAlignment = Alignment.Center,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = contentDescription,
      tint = accent,
      modifier = Modifier.size(iconSize),
    )
  }
}

/**
 * Tactile 3D Clay Primary Action Pill CTA Button.
 */
@Composable
fun LiquidGlassActionButton(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  accentStart: Color = IceCyan,
  accentEnd: Color = DeepSapphire,
  contentColor: Color = Color.White,
  contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
  soundCue: KronoSoundCue = KronoSoundCue.PRIMARY,
  content: @Composable RowScope.() -> Unit,
) {
  val playSound = LocalKronoSound.current
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val pressScale by animateFloatAsState(
    targetValue = if (enabled && isPressed) 0.96f else 1f,
    animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessHigh),
    label = "clay_action_scale",
  )
  val pressDepth by animateFloatAsState(
    targetValue = if (enabled && isPressed) 1f else 0f,
    animationSpec = tween(80),
    label = "clay_action_depth",
  )
  val shape = RoundedCornerShape(50)

  val effectiveStart = if (enabled) accentStart else GlassLowerDepth
  val effectiveEnd = if (enabled) accentEnd else ClayRecessedWell
  val resolvedContentColor = if (enabled) contentColor else TextMuted

  Row(
    modifier =
      modifier
        .minimumInteractiveComponentSize()
        .heightIn(min = 44.dp)
        .graphicsLayer {
          scaleX = pressScale
          scaleY = pressScale
          alpha = if (enabled) 1f else 0.72f
        }
        .drawBehind {
          val cr = size.height / 2f
          if (enabled) {
            val lift = 1f - 0.35f * pressDepth
            drawRoundRect(
              color = effectiveEnd.copy(alpha = 0.38f * lift),
              topLeft = Offset(1.dp.toPx(), 5.dp.toPx() * lift),
              size = size,
              cornerRadius = CornerRadius(cr, cr),
            )
          }
        }
        .clip(shape)
        .background(
          Brush.linearGradient(
            colors = listOf(effectiveStart, effectiveEnd),
            start = Offset.Zero,
            end = Offset(400f, 120f),
          )
        )
        .drawBehind {
          val cr = size.height / 2f
          // Top inner white clay cushion highlight
          drawRoundRect(
            brush =
              Brush.verticalGradient(
                listOf(Color.White.copy(alpha = 0.34f), Color.Transparent),
                startY = 0f,
                endY = size.height * 0.50f,
              ),
            topLeft = Offset(2.dp.toPx(), 1.5.dp.toPx()),
            size = Size((size.width - 4.dp.toPx()).coerceAtLeast(1f), size.height * 0.45f),
            cornerRadius = CornerRadius(cr, cr),
          )
          // Subtle bottom inner clay depth curve (zero pitch-black)
          drawRoundRect(
            brush = Brush.verticalGradient(listOf(Color.Transparent, GlassShadowDeep.copy(alpha = 0.28f))),
            topLeft = Offset(0f, size.height * 0.52f),
            size = Size(size.width, size.height * 0.48f),
            cornerRadius = CornerRadius(cr, cr),
          )
        }
        .border(
          width = 1.dp,
          brush = Brush.linearGradient(listOf(Color.White.copy(alpha = 0.65f), effectiveEnd.copy(alpha = 0.8f))),
          shape = shape,
        )
        .clickable(
          enabled = enabled,
          interactionSource = interactionSource,
          indication = LocalIndication.current,
          onClick = {
            playSound(soundCue)
            onClick()
          },
        )
        .padding(contentPadding),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.Center,
    content = {
      CompositionLocalProvider(LocalContentColor provides resolvedContentColor) {
        content()
      }
    },
  )
}

/**
 * Tactile Soft Matte Clay Secondary Pill Button ("Cancel" / "Dismiss" / "Reset").
 */
@Composable
fun LiquidGlassFrostedButton(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  contentColor: Color = Color.Unspecified,
  contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 9.dp),
  soundCue: KronoSoundCue = KronoSoundCue.BACK,
  content: @Composable RowScope.() -> Unit,
) {
  val playSound = LocalKronoSound.current
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val pressScale by animateFloatAsState(
    targetValue = if (isPressed) 0.96f else 1f,
    animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessHigh),
    label = "clay_sec_scale",
  )
  val shape = RoundedCornerShape(50)
  val resolvedColor =
    if (contentColor == Color.Unspecified || contentColor == FrostedPearl || contentColor == Color.White) {
      TextPrimary
    } else {
      contentColor
    }

  Row(
    modifier =
      modifier
        .minimumInteractiveComponentSize()
        .heightIn(min = 42.dp)
        .graphicsLayer {
          scaleX = pressScale
          scaleY = pressScale
        }
        .drawBehind {
          val cr = size.height / 2f
          drawRoundRect(
            color = GlassShadowDeep.copy(alpha = 0.30f),
            topLeft = Offset(1.dp.toPx(), 4.dp.toPx()),
            size = size,
            cornerRadius = CornerRadius(cr, cr),
          )
        }
        .clip(shape)
        .background(
          Brush.linearGradient(
            listOf(Color.White, GlassSurfaceBase, GlassLowerDepth),
            start = Offset.Zero,
            end = Offset(300f, 120f),
          )
        )
        .drawBehind {
          val cr = size.height / 2f
          drawRoundRect(
            color = Color.White.copy(alpha = 0.94f),
            topLeft = Offset(1.5.dp.toPx(), 1.5.dp.toPx()),
            size = Size((size.width - 3.dp.toPx()).coerceAtLeast(1f), (size.height - 3.dp.toPx()).coerceAtLeast(1f)),
            cornerRadius = CornerRadius(cr, cr),
            style = Stroke(width = 2.dp.toPx()),
          )
          drawRoundRect(
            brush = Brush.verticalGradient(listOf(Color.Transparent, GlassShadowDeep.copy(alpha = 0.16f))),
            topLeft = Offset(0f, size.height * 0.52f),
            size = Size(size.width, size.height * 0.48f),
            cornerRadius = CornerRadius(cr, cr),
          )
        }
        .border(
          width = 1.dp,
          brush = Brush.linearGradient(listOf(Color.White, GlassShadowDeep.copy(alpha = 0.25f))),
          shape = shape,
        )
        .clickable(
          interactionSource = interactionSource,
          indication = LocalIndication.current,
          onClick = {
            playSound(soundCue)
            onClick()
          },
        )
        .padding(contentPadding),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.Center,
    content = {
      CompositionLocalProvider(LocalContentColor provides resolvedColor) {
        content()
      }
    },
  )
}

/**
 * Raised Pastel Clay Micro-Badge Pill.
 */
@Composable
fun LiquidGlassBadgePill(
  text: String,
  accent: Color = IceCyan,
  secondaryAccent: Color = WarmGold,
  leadingIcon: ImageVector? = null,
  modifier: Modifier = Modifier,
) {
  val shape = RoundedCornerShape(50)
  Row(
    modifier =
      modifier
        .drawBehind {
          val cr = size.height / 2f
          drawRoundRect(
            color = GlassShadowDeep.copy(alpha = 0.24f),
            topLeft = Offset(0.5.dp.toPx(), 2.5.dp.toPx()),
            size = size,
            cornerRadius = CornerRadius(cr, cr),
          )
        }
        .clip(shape)
        .background(
          Brush.linearGradient(
            listOf(Color.White, accent.copy(alpha = 0.15f), secondaryAccent.copy(alpha = 0.12f))
          )
        )
        .drawBehind {
          val cr = size.height / 2f
          drawRoundRect(
            color = Color.White.copy(alpha = 0.86f),
            topLeft = Offset(1.dp.toPx(), 1.dp.toPx()),
            size = Size((size.width - 2.dp.toPx()).coerceAtLeast(1f), (size.height - 2.dp.toPx()).coerceAtLeast(1f)),
            cornerRadius = CornerRadius(cr, cr),
            style = Stroke(width = 1.6.dp.toPx()),
          )
        }
        .border(
          width = 1.dp,
          brush = Brush.linearGradient(listOf(Color.White, accent.copy(alpha = 0.42f))),
          shape = shape,
        )
        .padding(horizontal = 10.dp, vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    if (leadingIcon != null) {
      Icon(
        leadingIcon,
        contentDescription = null,
        tint = if (accent == IceCyan) ActiveAccentCyan else accent,
        modifier = Modifier.size(12.dp),
      )
    }
    Text(
      text = text,
      style = MaterialTheme.typography.labelSmall,
      color = TextPrimary,
      fontWeight = FontWeight.SemiBold,
    )
  }
}

/**
 * Tactile 3D Clay Filter & Action Chip.
 */
@Composable
fun GlassChip(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  leadingIcon: ImageVector? = null,
  accentColor: Color = IceCyan,
  soundCue: KronoSoundCue = KronoSoundCue.TAP,
) {
  val playSound = LocalKronoSound.current
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val pressScale by animateFloatAsState(
    targetValue = if (isPressed) 0.95f else 1f,
    animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessHigh),
    label = "clay_chip_scale",
  )

  val secondaryTint =
    when (accentColor) {
      WarmAmber, WarmGold -> WarmAmber
      PrismaticViolet -> IndigoGlass
      LiquidEmerald -> CyanGlass
      else -> DeepSapphire
    }
  val shape = RoundedCornerShape(50)

  Row(
    modifier =
      modifier
        .minimumInteractiveComponentSize()
        .graphicsLayer {
          scaleX = pressScale
          scaleY = pressScale
        }
        .drawBehind {
          val cr = size.height / 2f
          drawRoundRect(
            color = (if (selected) accentColor else GlassShadowDeep).copy(alpha = if (selected) 0.30f else 0.28f),
            topLeft = Offset(1.dp.toPx(), 3.5.dp.toPx()),
            size = size,
            cornerRadius = CornerRadius(cr, cr),
          )
        }
        .clip(shape)
        .background(
          if (selected) {
            Brush.linearGradient(
              listOf(accentColor, secondaryTint),
              start = Offset.Zero,
              end = Offset(300f, 100f),
            )
          } else {
            Brush.linearGradient(
              listOf(Color.White, GlassSurfaceBase, GlassLowerDepth),
              start = Offset.Zero,
              end = Offset(300f, 100f),
            )
          }
        )
        .drawBehind {
          val cr = size.height / 2f
          drawRoundRect(
            brush =
              Brush.verticalGradient(
                listOf(Color.White.copy(alpha = if (selected) 0.30f else 0.88f), Color.Transparent),
                startY = 0f,
                endY = size.height * 0.45f,
              ),
            cornerRadius = CornerRadius(cr, cr),
          )
          drawRoundRect(
            brush =
              Brush.verticalGradient(
                listOf(Color.Transparent, GlassShadowDeep.copy(alpha = if (selected) 0.20f else 0.16f)),
                startY = size.height * 0.55f,
                endY = size.height,
              ),
            cornerRadius = CornerRadius(cr, cr),
          )
        }
        .border(
          width = 1.dp,
          brush =
            if (selected) Brush.linearGradient(listOf(Color.White.copy(alpha = 0.65f), secondaryTint))
            else Brush.linearGradient(listOf(Color.White, GlassShadowDeep.copy(alpha = 0.22f))),
          shape = shape,
        )
        .clickable(
          interactionSource = interactionSource,
          indication = LocalIndication.current,
          onClick = {
            playSound(soundCue)
            onClick()
          },
        )
        .padding(horizontal = 14.dp, vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    if (leadingIcon != null) {
      Icon(
        imageVector = leadingIcon,
        contentDescription = null,
        tint = if (selected) Color.White else accentColor,
        modifier = Modifier.size(16.dp),
      )
    }
    Text(
      text = label,
      style = MaterialTheme.typography.labelLarge,
      color = if (selected) Color.White else TextSecondary,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

/**
 * Recessed Clay Track holding an Inflated Raised Clay Selector Pill.
 */
@Composable
fun GlassSegmentedToggle(
  options: List<String>,
  selectedIndex: Int,
  onSelect: (Int) -> Unit,
  modifier: Modifier = Modifier,
  soundCue: KronoSoundCue = KronoSoundCue.TOGGLE,
) {
  val playSound = LocalKronoSound.current
  Row(
    modifier =
      modifier
        .drawBehind {
          val cr = size.height / 2f
          drawRoundRect(
            color = Color.White.copy(alpha = 0.72f),
            topLeft = Offset(0f, 1.5.dp.toPx()),
            size = size,
            cornerRadius = CornerRadius(cr, cr),
          )
        }
        .clip(RoundedCornerShape(50))
        .background(ClayRecessedWell)
        .drawBehind {
          val cr = size.height / 2f
          // Inner top-left recessed track shadow
          drawRoundRect(
            brush =
              Brush.verticalGradient(
                listOf(GlassShadowDeep.copy(alpha = 0.34f), Color.Transparent),
                startY = 0f,
                endY = size.height * 0.45f,
              ),
            cornerRadius = CornerRadius(cr, cr),
          )
        }
        .border(1.dp, GlassShadowDeep.copy(alpha = 0.24f), RoundedCornerShape(50))
        .padding(4.dp),
    horizontalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    options.forEachIndexed { idx, title ->
      val active = idx == selectedIndex
      val interactionSource = remember { MutableInteractionSource() }
      val isPressed by interactionSource.collectIsPressedAsState()
      val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.96f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessHigh),
        label = "clay_seg_scale",
      )
      val bg by animateColorAsState(
        targetValue = if (active) Color.White else Color.Transparent,
        animationSpec = tween(120),
        label = "clay_seg_bg",
      )
      Box(
        modifier =
          Modifier.weight(1f)
            .minimumInteractiveComponentSize()
            .graphicsLayer {
              scaleX = pressScale
              scaleY = pressScale
            }
            .then(
              if (active) {
                Modifier.drawBehind {
                  val cr = size.height / 2f
                  drawRoundRect(
                    color = GlassShadowDeep.copy(alpha = 0.30f),
                    topLeft = Offset(0.5.dp.toPx(), 2.5.dp.toPx()),
                    size = size,
                    cornerRadius = CornerRadius(cr, cr),
                  )
                }
              } else Modifier
            )
            .clip(RoundedCornerShape(50))
            .background(bg)
            .then(
              if (active) {
                Modifier.drawBehind {
                  val cr = size.height / 2f
                  drawRoundRect(
                    brush = Brush.verticalGradient(listOf(Color.Transparent, GlassShadowDeep.copy(alpha = 0.15f))),
                    topLeft = Offset(0f, size.height * 0.55f),
                    size = Size(size.width, size.height * 0.45f),
                    cornerRadius = CornerRadius(cr, cr),
                  )
                }.border(
                  1.dp,
                  Brush.linearGradient(listOf(Color.White, GlassShadowDeep.copy(alpha = 0.18f))),
                  RoundedCornerShape(50),
                )
              } else Modifier
            )
            .clickable(
              interactionSource = interactionSource,
              indication = LocalIndication.current,
              onClick = {
                playSound(soundCue)
                onSelect(idx)
              },
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = title,
          style = MaterialTheme.typography.labelLarge,
          color = if (active) ActiveAccentCyan else TextSecondary,
          fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

private object VideoThumbCache {
  val cache = LruCache<String, Bitmap>(64)
}

@Composable
fun FileThumbnailOrIcon(
  item: KronoFileItem,
  modifier: Modifier = Modifier,
  boxSize: Dp = 46.dp,
  cornerRadius: Dp = 16.dp,
) {
  val accent = FormatUtils.accentForKind(item.kind)
  val context = LocalContext.current
  if (item.kind == FileKind.IMAGE && !item.isDirectory) {
    val shape = RoundedCornerShape(cornerRadius)
    Box(
      modifier =
        modifier
          .size(boxSize)
          .drawBehind {
            val cr = cornerRadius.toPx()
            drawRoundRect(
              color = GlassShadowDeep.copy(alpha = 0.28f),
              topLeft = Offset(1.dp.toPx(), 3.dp.toPx()),
              size = size,
              cornerRadius = CornerRadius(cr, cr),
            )
          }
          .clip(shape)
          .border(1.2.dp, Color.White, shape),
      contentAlignment = Alignment.Center,
    ) {
      val imageModel: Any = item.contentUri?.let { Uri.parse(it) } ?: File(item.absolutePath)
      val req =
        remember(imageModel) {
          ImageRequest.Builder(context)
            .data(imageModel)
            .size(256)
            .crossfade(100)
            .build()
        }
      AsyncImage(
        model = req,
        contentDescription = item.name,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize().clip(shape),
      )
    }
  } else if (item.kind == FileKind.VIDEO && !item.isDirectory) {
    val cacheKey = remember(item.absolutePath, item.lastModifiedMs) { "${item.absolutePath}|${item.lastModifiedMs}" }
    val videoBitmap by
      produceState<Bitmap?>(initialValue = VideoThumbCache.cache.get(cacheKey), key1 = cacheKey) {
        if (value == null) {
          value =
            withContext(Dispatchers.IO) {
              runCatching {
                val retriever = MediaMetadataRetriever()
                try {
                  if (item.contentUri != null && !File(item.absolutePath).exists()) {
                    retriever.setDataSource(context, Uri.parse(item.contentUri))
                  } else {
                    retriever.setDataSource(item.absolutePath)
                  }
                  val frame =
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                      retriever.getScaledFrameAtTime(
                        1_000_000L,
                        MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                        256,
                        256,
                      ) ?: retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    } else {
                      retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                        ?: retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    }
                  frame?.also { VideoThumbCache.cache.put(cacheKey, it) }
                } finally {
                  runCatching { retriever.release() }
                }
              }.getOrNull()
            }
        }
      }
    if (videoBitmap != null) {
      val shape = RoundedCornerShape(cornerRadius)
      Box(
        modifier =
          modifier
            .size(boxSize)
            .drawBehind {
              val cr = cornerRadius.toPx()
              drawRoundRect(
                color = GlassShadowDeep.copy(alpha = 0.28f),
                topLeft = Offset(1.dp.toPx(), 3.dp.toPx()),
                size = size,
                cornerRadius = CornerRadius(cr, cr),
              )
            }
            .clip(shape)
            .border(1.2.dp, Color.White, shape),
        contentAlignment = Alignment.Center,
      ) {
        Image(
          bitmap = videoBitmap!!.asImageBitmap(),
          contentDescription = item.name,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
        Box(
          modifier =
            Modifier.size(22.dp)
              .clip(CircleShape)
              .background(Color.White.copy(alpha = 0.92f))
              .border(1.dp, PrismaticViolet.copy(alpha = 0.45f), CircleShape),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = FormatUtils.iconForKind(item.kind),
            contentDescription = null,
            tint = PrismaticViolet,
            modifier = Modifier.size(13.dp),
          )
        }
      }
    } else {
      LiquidGlassIconOrb(
        icon = FormatUtils.iconForKind(item.kind),
        contentDescription = item.kind.name,
        accent = accent,
        secondaryAccent = ElectricBlue,
        boxSize = boxSize,
        iconSize = boxSize * 0.52f,
        cornerRadius = cornerRadius,
        modifier = modifier,
      )
    }
  } else {
    LiquidGlassIconOrb(
      icon = FormatUtils.iconForKind(item.kind),
      contentDescription = item.kind.name,
      accent = accent,
      secondaryAccent = if (accent == WarmAmber) WarmGold else ElectricBlue,
      boxSize = boxSize,
      iconSize = boxSize * 0.52f,
      cornerRadius = cornerRadius,
      modifier = modifier,
    )
  }
}

@Composable
fun FloatingGlassBottomBar(
  selectedTab: BottomNavTab,
  onSelectTab: (BottomNavTab) -> Unit,
  modifier: Modifier = Modifier,
  soundCue: KronoSoundCue = KronoSoundCue.TAP,
) {
  val playSound = LocalKronoSound.current
  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .padding(horizontal = 12.dp, vertical = 10.dp),
    contentAlignment = Alignment.Center,
  ) {
    GlassCard(
      modifier = Modifier.widthIn(max = 580.dp).fillMaxWidth(),
      cornerRadius = 30.dp,
      borderAccentStart = IceCyan,
      borderAccentEnd = PrismaticViolet,
      fillAlphaTop = 0.20f,
      fillAlphaBottom = 0.12f,
      elevationShadowAlpha = 0.65f,
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        BottomNavTab.entries.forEach { tab ->
          val active = tab == selectedTab
          val interactionSource = remember { MutableInteractionSource() }
          val isPressed by interactionSource.collectIsPressedAsState()
          val pressScale by animateFloatAsState(
            targetValue = if (isPressed) 0.93f else 1f,
            animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessHigh),
            label = "clay_nav_tab_scale",
          )
          val icon =
            when (tab) {
              BottomNavTab.HOME -> if (active) Icons.Filled.Home else Icons.Outlined.Home
              BottomNavTab.ALL_FILES -> if (active) Icons.Filled.Folder else Icons.Outlined.Folder
              BottomNavTab.CALENDAR -> Icons.Rounded.CalendarMonth
              BottomNavTab.SEARCH -> if (active) Icons.Filled.Search else Icons.Outlined.Search
              BottomNavTab.VAULT -> if (active) Icons.Filled.Lock else Icons.Outlined.Lock
            }
          val itemTint = if (active) Color.White else TextMuted
          val pillShape = RoundedCornerShape(22.dp)

          Box(
            modifier =
              Modifier.weight(1f)
                .minimumInteractiveComponentSize()
                .graphicsLayer {
                  scaleX = pressScale
                  scaleY = pressScale
                }
                .then(
                  if (active) {
                    Modifier.drawBehind {
                      val cr = 22.dp.toPx()
                      drawRoundRect(
                        color = IceCyan.copy(alpha = 0.28f),
                        topLeft = Offset(0.5.dp.toPx(), 3.dp.toPx()),
                        size = size,
                        cornerRadius = CornerRadius(cr, cr),
                      )
                    }
                  } else Modifier
                )
                .clip(pillShape)
                .then(
                  if (active) {
                    Modifier.background(
                      Brush.linearGradient(listOf(IceCyan, DeepSapphire))
                    ).drawBehind {
                      val cr = 22.dp.toPx()
                      drawRoundRect(
                        brush = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.30f), Color.Transparent)),
                        topLeft = Offset(1.5.dp.toPx(), 1.5.dp.toPx()),
                        size = Size((size.width - 3.dp.toPx()).coerceAtLeast(1f), size.height * 0.42f),
                        cornerRadius = CornerRadius(cr, cr),
                      )
                      drawRoundRect(
                        brush = Brush.verticalGradient(listOf(Color.Transparent, GlassShadowDeep.copy(alpha = 0.24f))),
                        topLeft = Offset(0f, size.height * 0.58f),
                        size = Size(size.width, size.height * 0.42f),
                        cornerRadius = CornerRadius(cr, cr),
                      )
                    }.border(
                      1.dp,
                      Brush.linearGradient(listOf(Color.White.copy(alpha = 0.72f), DeepSapphire)),
                      pillShape,
                    )
                  } else Modifier
                )
                .clickable(
                  interactionSource = interactionSource,
                  indication = LocalIndication.current,
                  onClick = {
                    playSound(soundCue)
                    onSelectTab(tab)
                  },
                )
                .testTag(tab.tag)
                .padding(vertical = 7.dp, horizontal = 2.dp),
            contentAlignment = Alignment.Center,
          ) {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
              Icon(
                imageVector = icon,
                contentDescription = tab.label,
                tint = itemTint,
                modifier = Modifier.size(20.dp),
              )
              Text(
                text = tab.label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                color = if (active) Color.White else TextMuted,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
fun GlassNavigationRail(
  selectedTab: BottomNavTab,
  onSelectTab: (BottomNavTab) -> Unit,
  modifier: Modifier = Modifier,
  soundCue: KronoSoundCue = KronoSoundCue.TAP,
) {
  val playSound = LocalKronoSound.current
  GlassCard(
    modifier = modifier.fillMaxHeight().padding(12.dp).width(92.dp),
    cornerRadius = 30.dp,
    borderAccentStart = IceCyan,
    borderAccentEnd = PrismaticViolet,
    elevationShadowAlpha = 0.65f,
  ) {
    Column(
      modifier = Modifier.fillMaxSize().padding(vertical = 18.dp, horizontal = 8.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      BottomNavTab.entries.forEach { tab ->
        val active = tab == selectedTab
        val interactionSource = remember { MutableInteractionSource() }
        val isPressed by interactionSource.collectIsPressedAsState()
        val pressScale by animateFloatAsState(
          targetValue = if (isPressed) 0.94f else 1f,
          animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessHigh),
          label = "clay_rail_tab_scale",
        )
        val icon =
          when (tab) {
            BottomNavTab.HOME -> if (active) Icons.Filled.Home else Icons.Outlined.Home
            BottomNavTab.ALL_FILES -> if (active) Icons.Filled.Folder else Icons.Outlined.Folder
            BottomNavTab.CALENDAR -> Icons.Rounded.CalendarMonth
            BottomNavTab.SEARCH -> if (active) Icons.Filled.Search else Icons.Outlined.Search
            BottomNavTab.VAULT -> if (active) Icons.Filled.Lock else Icons.Outlined.Lock
          }
        val pillShape = RoundedCornerShape(20.dp)
        Column(
          modifier =
            Modifier.fillMaxWidth()
              .minimumInteractiveComponentSize()
              .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
              }
              .then(
                if (active) {
                  Modifier.drawBehind {
                    val cr = 20.dp.toPx()
                    drawRoundRect(
                      color = IceCyan.copy(alpha = 0.28f),
                      topLeft = Offset(0.5.dp.toPx(), 3.dp.toPx()),
                      size = size,
                      cornerRadius = CornerRadius(cr, cr),
                    )
                  }
                } else Modifier
              )
              .clip(pillShape)
              .then(
                if (active) {
                  Modifier.background(
                    Brush.linearGradient(listOf(IceCyan, DeepSapphire))
                  ).drawBehind {
                    val cr = 20.dp.toPx()
                    drawRoundRect(
                      brush = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.30f), Color.Transparent)),
                      topLeft = Offset(1.5.dp.toPx(), 1.5.dp.toPx()),
                      size = Size((size.width - 3.dp.toPx()).coerceAtLeast(1f), size.height * 0.42f),
                      cornerRadius = CornerRadius(cr, cr),
                    )
                    drawRoundRect(
                      brush = Brush.verticalGradient(listOf(Color.Transparent, GlassShadowDeep.copy(alpha = 0.24f))),
                      topLeft = Offset(0f, size.height * 0.58f),
                      size = Size(size.width, size.height * 0.42f),
                      cornerRadius = CornerRadius(cr, cr),
                    )
                  }.border(
                    1.dp,
                    Brush.linearGradient(listOf(Color.White.copy(alpha = 0.72f), DeepSapphire)),
                    pillShape,
                  )
                } else Modifier
              )
              .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = {
                  playSound(soundCue)
                  onSelectTab(tab)
                },
              )
              .testTag(tab.tag)
              .padding(vertical = 10.dp, horizontal = 4.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Icon(
            imageVector = icon,
            contentDescription = tab.label,
            tint = if (active) Color.White else TextMuted,
            modifier = Modifier.size(22.dp),
          )
          Text(
            text = tab.label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) Color.White else TextMuted,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
          )
        }
      }
    }
  }
}

/**
 * Tactile 3D Clay Orb Checkbox (minimum 48dp accessible touch target).
 */
@Composable
fun LiquidGlassCheckboxOrb(
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
  accent: Color = IceCyan,
  contentDescription: String = if (checked) "Checked" else "Unchecked",
  soundCue: KronoSoundCue = KronoSoundCue.TOGGLE,
) {
  val playSound = LocalKronoSound.current
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val scale by animateFloatAsState(
    targetValue = if (isPressed) 0.90f else 1f,
    animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessHigh),
    label = "clay_checkbox_scale",
  )

  Box(
    modifier =
      modifier
        .minimumInteractiveComponentSize()
        .size(48.dp)
        .graphicsLayer {
          scaleX = scale
          scaleY = scale
        }
        .clickable(
          interactionSource = interactionSource,
          indication = LocalIndication.current,
          onClick = {
            playSound(soundCue)
            onCheckedChange(!checked)
          },
        ),
    contentAlignment = Alignment.Center,
  ) {
    Box(
      modifier =
        Modifier.size(26.dp)
          .drawBehind {
            drawCircle(
              color = (if (checked) accent else GlassShadowDeep).copy(alpha = 0.28f),
              radius = size.minDimension * 0.54f,
              center = Offset(size.width / 2f + 1.dp.toPx(), size.height / 2f + 2.dp.toPx()),
            )
          }
          .clip(CircleShape)
          .background(
            if (checked) {
              Brush.linearGradient(colors = listOf(accent, DeepSapphire))
            } else {
              Brush.linearGradient(colors = listOf(ClayRecessedWell, Color.White))
            }
          )
          .border(
            width = 1.2.dp,
            brush =
              Brush.linearGradient(
                if (checked) listOf(Color.White.copy(alpha = 0.72f), accent)
                else listOf(GlassShadowDeep.copy(alpha = 0.35f), Color.White)
              ),
            shape = CircleShape,
          ),
      contentAlignment = Alignment.Center,
    ) {
      if (checked) {
        Icon(
          imageVector = Icons.Rounded.Check,
          contentDescription = contentDescription,
          tint = Color.White,
          modifier = Modifier.size(16.dp),
        )
      }
    }
  }
}

/**
 * Tactile 3D Clay Capsule Scrub Seekbar with recessed clay channel & raised spherical thumb.
 */
@Composable
fun LiquidGlassScrubBar(
  valueFraction: Float,
  onSeekFraction: (Float) -> Unit,
  modifier: Modifier = Modifier,
  accentStart: Color = IceCyan,
  accentEnd: Color = PrismaticViolet,
) {
  val clamped = valueFraction.coerceIn(0f, 1f)
  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .height(34.dp)
        .pointerInput(Unit) {
          detectTapGestures { offset ->
            if (size.width > 0) {
              onSeekFraction((offset.x / size.width.toFloat()).coerceIn(0f, 1f))
            }
          }
        }
        .pointerInput(Unit) {
          detectHorizontalDragGestures { change, _ ->
            change.consume()
            if (size.width > 0) {
              onSeekFraction((change.position.x / size.width.toFloat()).coerceIn(0f, 1f))
            }
          }
        },
    contentAlignment = Alignment.Center,
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val trackHeight = 9.dp.toPx()
      val cy = size.height / 2f
      val thumbRadius = 10.dp.toPx()
      val padX = thumbRadius
      val usableWidth = (size.width - padX * 2f).coerceAtLeast(1f)
      val fillWidth = usableWidth * clamped
      val thumbX = padX + fillWidth

      // 1. Recessed clay track groove
      drawRoundRect(
        color = ClayRecessedWell,
        topLeft = Offset(padX, cy - trackHeight / 2f),
        size = Size(usableWidth, trackHeight),
        cornerRadius = CornerRadius(trackHeight / 2f, trackHeight / 2f),
      )
      drawRoundRect(
        color = GlassShadowDeep.copy(alpha = 0.26f),
        topLeft = Offset(padX, cy - trackHeight / 2f),
        size = Size(usableWidth, trackHeight),
        cornerRadius = CornerRadius(trackHeight / 2f, trackHeight / 2f),
        style = Stroke(width = 1.dp.toPx()),
      )

      // 2. Active gradient clay fill
      if (fillWidth > 1f) {
        drawRoundRect(
          brush = Brush.horizontalGradient(listOf(accentStart, LiquidEmerald, accentEnd)),
          topLeft = Offset(padX, cy - trackHeight / 2f),
          size = Size(fillWidth, trackHeight),
          cornerRadius = CornerRadius(trackHeight / 2f, trackHeight / 2f),
        )
        drawRoundRect(
          color = Color.White.copy(alpha = 0.35f),
          topLeft = Offset(padX, cy - trackHeight / 2f),
          size = Size(fillWidth, trackHeight * 0.40f),
          cornerRadius = CornerRadius(trackHeight / 4f, trackHeight / 4f),
        )
      }

      // 3. Tactile raised 3D clay sphere thumb
      drawCircle(
        color = GlassShadowDeep.copy(alpha = 0.36f),
        radius = thumbRadius * 1.12f,
        center = Offset(thumbX + 1.dp.toPx(), cy + 2.5.dp.toPx()),
      )
      drawCircle(
        brush =
          Brush.radialGradient(
            colors = listOf(Color.White, CrystalHighlight, accentStart),
            center = Offset(thumbX - thumbRadius * 0.3f, cy - thumbRadius * 0.3f),
            radius = thumbRadius * 1.35f,
          ),
        radius = thumbRadius,
        center = Offset(thumbX, cy),
      )
      drawCircle(
        color = Color.White,
        radius = thumbRadius,
        center = Offset(thumbX, cy),
        style = Stroke(width = 1.4.dp.toPx()),
      )
    }
  }
}

/**
 * Pure 3D Claymorphism Capsule Toggle Switch:
 * Recessed pastel clay track + inflated tactile 3D clay sphere thumb with specular dot & soft shadow.
 */
@Composable
fun ClaySwitch(
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
  accentColor: Color = IceCyan,
  soundCue: KronoSoundCue = KronoSoundCue.TOGGLE,
) {
  val playSound = LocalKronoSound.current
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val thumbProgress by animateFloatAsState(
    targetValue = if (checked) 1f else 0f,
    animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
    label = "clay_switch_thumb",
  )
  val scale by animateFloatAsState(
    targetValue = if (isPressed) 0.94f else 1f,
    animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessHigh),
    label = "clay_switch_scale",
  )
  val trackStart by animateColorAsState(
    targetValue = if (checked) accentColor else ClayRecessedWell,
    animationSpec = tween(160),
    label = "clay_switch_track_start",
  )
  val trackEnd by animateColorAsState(
    targetValue = if (checked) DeepSapphire else GlassLowerDepth,
    animationSpec = tween(160),
    label = "clay_switch_track_end",
  )

  Box(
    modifier =
      modifier
        .minimumInteractiveComponentSize()
        .size(width = 58.dp, height = 36.dp)
        .graphicsLayer {
          scaleX = scale
          scaleY = scale
        }
        .clickable(
          interactionSource = interactionSource,
          indication = LocalIndication.current,
          onClick = {
            playSound(soundCue)
            onCheckedChange(!checked)
          },
        ),
    contentAlignment = Alignment.CenterStart,
  ) {
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .height(32.dp)
          .drawBehind {
            val cr = size.height / 2f
            drawRoundRect(
              color = Color.White.copy(alpha = 0.72f),
              topLeft = Offset(0f, 1.5.dp.toPx()),
              size = size,
              cornerRadius = CornerRadius(cr, cr),
            )
          }
          .clip(RoundedCornerShape(50))
          .background(Brush.linearGradient(listOf(trackStart, trackEnd)))
          .drawBehind {
            val cr = size.height / 2f
            drawRoundRect(
              brush =
                Brush.verticalGradient(
                  listOf(GlassShadowDeep.copy(alpha = if (checked) 0.22f else 0.34f), Color.Transparent),
                  startY = 0f,
                  endY = size.height * 0.48f,
                ),
              cornerRadius = CornerRadius(cr, cr),
            )
          }
          .border(
            width = 1.dp,
            brush =
              if (checked) Brush.linearGradient(listOf(accentColor, DeepSapphire))
              else Brush.linearGradient(listOf(GlassShadowDeep.copy(alpha = 0.30f), Color.White)),
            shape = RoundedCornerShape(50),
          )
          .padding(horizontal = 3.dp),
      contentAlignment = Alignment.CenterStart,
    ) {
      Box(
        modifier =
          Modifier.offset { IntOffset(x = (thumbProgress * 26.dp.toPx()).roundToInt(), y = 0) }
            .size(26.dp)
            .drawBehind {
              drawCircle(
                color = GlassShadowDeep.copy(alpha = 0.38f),
                radius = size.minDimension * 0.56f,
                center = Offset(size.width / 2f + 1.dp.toPx(), size.height / 2f + 2.dp.toPx()),
              )
            }
            .clip(CircleShape)
            .background(
              Brush.radialGradient(
                colors = listOf(Color.White, GlassSurfaceBase, GlassLowerDepth),
                center = Offset(10f, 8f),
                radius = 48f,
              )
            )
            .border(1.dp, Color.White, CircleShape),
      )
    }
  }
}

/**
 * Pure Claymorphism Floating Dropdown Menu Container.
 */
@Composable
fun ClayDropdownMenu(
  expanded: Boolean,
  onDismissRequest: () -> Unit,
  modifier: Modifier = Modifier,
  borderAccent: Color = IceCyan,
  content: @Composable ColumnScope.() -> Unit,
) {
  MaterialTheme(
    shapes = MaterialTheme.shapes.copy(extraSmall = RoundedCornerShape(22.dp)),
  ) {
    DropdownMenu(
      expanded = expanded,
      onDismissRequest = onDismissRequest,
      containerColor = GlassSurfaceBase,
      tonalElevation = 0.dp,
      shadowElevation = 8.dp,
      modifier =
        modifier
          .drawBehind {
            val cr = 22.dp.toPx()
            drawRoundRect(
              brush = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.90f), Color.Transparent)),
              size = Size(size.width, size.height * 0.35f),
              cornerRadius = CornerRadius(cr, cr),
            )
          }
          .border(
            width = 1.2.dp,
            brush = Brush.linearGradient(listOf(Color.White, borderAccent.copy(alpha = 0.45f), GlassShadowDeep.copy(alpha = 0.25f))),
            shape = RoundedCornerShape(22.dp),
          ),
      content = content,
    )
  }
}

@Composable
fun clayOutlinedTextFieldColors(
  focusedAccent: Color = IceCyan,
): TextFieldColors =
  OutlinedTextFieldDefaults.colors(
    focusedBorderColor = focusedAccent,
    unfocusedBorderColor = GlassShadowDeep.copy(alpha = 0.38f),
    focusedContainerColor = ClayRecessedWell.copy(alpha = 0.85f),
    unfocusedContainerColor = ClayRecessedWell.copy(alpha = 0.72f),
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
    focusedLabelColor = if (focusedAccent == IceCyan) ActiveAccentCyan else focusedAccent,
    unfocusedLabelColor = TextSecondary,
    cursorColor = ActiveAccentCyan,
  )
