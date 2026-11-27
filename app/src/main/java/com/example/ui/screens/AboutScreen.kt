package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.ui.components.GlassBubbleButton
import com.example.ui.components.GlassCard
import com.example.ui.components.LiquidGlassActionButton
import com.example.ui.components.LiquidGlassFrostedButton
import com.example.ui.components.LiquidGlassIconOrb
import com.example.ui.icons.rounded.Business
import com.example.ui.icons.rounded.ContentCopy
import com.example.ui.icons.rounded.Language
import com.example.ui.theme.DeepSapphire
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.FrostedPearl
import com.example.ui.theme.IceCyan
import com.example.ui.theme.LiquidEmerald
import com.example.ui.theme.MoltenAmber
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.PrismaticViolet
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarmAmber
import com.example.ui.theme.WarmGold
import com.example.util.KronoSoundCue
import com.example.util.LocalKronoSound

object KronoAboutInfo {
  const val APP_NAME = "KronoFiles"
  const val DEVELOPER = "Mariyaseelan Ezhappiriyan"
  const val COMPANY = "Qubit"
  const val LOCATION = "Barathipuram, Kilinochchi, Sri Lanka"
  const val WEBSITE = "https://qubit.gt.tc"
  const val EMAIL = "qubit.lanka.it@gmail.com"
  const val PHONE = "+94 70 454 6496"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AboutScreen(
  onBack: () -> Unit,
  onNotify: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current

  fun copyValue(label: String, value: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cm?.setPrimaryClip(ClipData.newPlainText(label, value))
    onNotify("$label copied to clipboard")
  }

  fun openWebsite() {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(KronoAboutInfo.WEBSITE))
    runCatching { context.startActivity(intent) }.onFailure {
      onNotify("No browser found to open website")
    }
  }

  fun composeEmail() {
    val intent =
      Intent(Intent.ACTION_SENDTO).apply {
        data = Uri.parse("mailto:${KronoAboutInfo.EMAIL}")
        putExtra(Intent.EXTRA_SUBJECT, "KronoFiles Support & Feedback")
      }
    runCatching { context.startActivity(intent) }.onFailure {
      onNotify("No email app found on this device")
    }
  }

  fun dialPhone() {
    val telDigits = KronoAboutInfo.PHONE.replace(" ", "")
    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$telDigits"))
    runCatching { context.startActivity(intent) }.onFailure {
      onNotify("No phone dialer found on this device")
    }
  }

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .statusBarsPadding()
        .navigationBarsPadding(),
  ) {
    Column(
      modifier =
        Modifier.fillMaxSize()
          .widthIn(max = 760.dp)
          .align(Alignment.TopCenter)
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 16.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      // Top Liquid Glass Bar
      GlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 22.dp,
        borderAccentStart = IceCyan.copy(alpha = 0.72f),
        borderAccentEnd = WarmGold.copy(alpha = 0.52f),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          GlassBubbleButton(
            icon = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = "Back to Home",
            onClick = onBack,
            accentStart = IceCyan,
            accentEnd = DeepSapphire,
            soundCue = KronoSoundCue.BACK,
            modifier = Modifier.testTag("about_back_button"),
          )
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "About ${KronoAboutInfo.APP_NAME}",
              style = MaterialTheme.typography.titleLarge,
              color = TextPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = "Creator, Studio & Contact Info",
              style = MaterialTheme.typography.labelSmall,
              color = IceCyan,
            )
          }
          LiquidGlassIconOrb(
            icon = Icons.Rounded.Info,
            contentDescription = null,
            accent = LiquidEmerald,
            secondaryAccent = IceCyan,
            boxSize = 42.dp,
            iconSize = 20.dp,
          )
        }
      }

      // Hero Identity Card
      GlassCard(
        modifier = Modifier.fillMaxWidth().testTag("about_hero_card"),
        cornerRadius = 28.dp,
        borderAccentStart = LiquidEmerald.copy(alpha = 0.85f),
        borderAccentEnd = WarmAmber.copy(alpha = 0.7f),
        fillAlphaTop = 0.24f,
        fillAlphaBottom = 0.12f,
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 24.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Box(
            modifier =
              Modifier.size(92.dp)
                .drawBehind {
                  drawCircle(
                    brush =
                      Brush.radialGradient(
                        listOf(
                          LiquidEmerald.copy(alpha = 0.45f),
                          IceCyan.copy(alpha = 0.28f),
                          Color.Transparent,
                        )
                      ),
                    radius = size.maxDimension * 0.82f,
                  )
                }
                .clip(RoundedCornerShape(24.dp))
                .border(
                  width = 1.8.dp,
                  brush =
                    Brush.linearGradient(
                      listOf(FrostedPearl.copy(alpha = 0.9f), LiquidEmerald, IceCyan, WarmGold)
                    ),
                  shape = RoundedCornerShape(24.dp),
                ),
            contentAlignment = Alignment.Center,
          ) {
            Image(
              painter = painterResource(id = R.drawable.kronofiles_logo),
              contentDescription = "KronoFiles Logo",
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize(),
            )
          }

          Text(
            text = KronoAboutInfo.APP_NAME,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = TextPrimary,
          )

          Box(
            modifier =
              Modifier.clip(RoundedCornerShape(50))
                .background(
                  Brush.horizontalGradient(
                    listOf(IceCyan.copy(alpha = 0.24f), LiquidEmerald.copy(alpha = 0.24f))
                  )
                )
                .border(
                  1.dp,
                  Brush.linearGradient(listOf(FrostedPearl.copy(alpha = 0.6f), IceCyan)),
                  RoundedCornerShape(50),
                )
                .padding(horizontal = 14.dp, vertical = 6.dp),
          ) {
            Text(
              text = "Version ${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
              style = MaterialTheme.typography.labelMedium,
              color = IceCyan,
              fontWeight = FontWeight.SemiBold,
            )
          }

          Text(
            text = "Offline-first Luminous Liquid Glass file explorer, encrypted Safe Vault, media studio, and Chronos timeline.",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            textAlign = TextAlign.Center,
          )
        }
      }

      // Creator & Company Card
      GlassCard(
        modifier = Modifier.fillMaxWidth().testTag("about_details_card"),
        cornerRadius = 26.dp,
        borderAccentStart = IceCyan.copy(alpha = 0.72f),
        borderAccentEnd = PrismaticViolet.copy(alpha = 0.56f),
        fillAlphaTop = 0.22f,
        fillAlphaBottom = 0.11f,
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(18.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(
            text = "Developer & Company",
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
          )

          AboutInfoRow(
            icon = Icons.Rounded.Person,
            label = "Developer / Creator",
            value = KronoAboutInfo.DEVELOPER,
            accent = IceCyan,
            onCopy = { copyValue("Developer", KronoAboutInfo.DEVELOPER) },
          )
          GlassRowDivider()
          AboutInfoRow(
            icon = Icons.Rounded.Business,
            label = "Company",
            value = KronoAboutInfo.COMPANY,
            accent = LiquidEmerald,
            onCopy = { copyValue("Company", KronoAboutInfo.COMPANY) },
          )
          GlassRowDivider()
          AboutInfoRow(
            icon = Icons.Rounded.LocationOn,
            label = "Location",
            value = KronoAboutInfo.LOCATION,
            accent = WarmGold,
            onCopy = { copyValue("Location", KronoAboutInfo.LOCATION) },
          )
          GlassRowDivider()
          AboutInfoRow(
            icon = Icons.Rounded.Language,
            label = "Website",
            value = KronoAboutInfo.WEBSITE,
            accent = NeonCyan,
            onRowClick = ::openWebsite,
            onCopy = { copyValue("Website", KronoAboutInfo.WEBSITE) },
            rowTestTag = "about_website_row",
          )
          GlassRowDivider()
          AboutInfoRow(
            icon = Icons.Rounded.Email,
            label = "Email",
            value = KronoAboutInfo.EMAIL,
            accent = PrismaticViolet,
            onRowClick = ::composeEmail,
            onCopy = { copyValue("Email", KronoAboutInfo.EMAIL) },
            rowTestTag = "about_email_row",
          )
          GlassRowDivider()
          AboutInfoRow(
            icon = Icons.Rounded.Phone,
            label = "Contact Phone",
            value = KronoAboutInfo.PHONE,
            accent = NeonGreen,
            onRowClick = ::dialPhone,
            onCopy = { copyValue("Phone", KronoAboutInfo.PHONE) },
            rowTestTag = "about_phone_row",
          )
        }
      }

      // Quick Actions Row
      FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        LiquidGlassActionButton(
          onClick = ::openWebsite,
          accentStart = LiquidEmerald,
          accentEnd = IceCyan,
          modifier = Modifier.testTag("about_open_website_btn"),
        ) {
          Icon(Icons.Rounded.Language, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Visit Qubit", fontWeight = FontWeight.Bold)
        }
        LiquidGlassFrostedButton(
          onClick = ::composeEmail,
          contentColor = FrostedPearl,
          modifier = Modifier.testTag("about_send_email_btn"),
        ) {
          Icon(Icons.Rounded.Email, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Email")
        }
        LiquidGlassFrostedButton(
          onClick = ::dialPhone,
          contentColor = WarmGold,
          modifier = Modifier.testTag("about_call_phone_btn"),
        ) {
          Icon(Icons.Rounded.Phone, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Call")
        }
      }

      Spacer(modifier = Modifier.height(12.dp))
    }
  }
}

@Composable
private fun GlassRowDivider() {
  HorizontalDivider(
    color = FrostedPearl.copy(alpha = 0.14f),
    thickness = 0.75.dp,
  )
}

@Composable
private fun AboutInfoRow(
  icon: ImageVector,
  label: String,
  value: String,
  accent: Color,
  onCopy: () -> Unit,
  onRowClick: (() -> Unit)? = null,
  rowTestTag: String? = null,
) {
  val playSound = LocalKronoSound.current
  val baseModifier =
    Modifier.fillMaxWidth()
      .clip(RoundedCornerShape(16.dp))
      .let { m -> if (rowTestTag != null) m.testTag(rowTestTag) else m }
      .let { m ->
        if (onRowClick != null) {
          m.clickable {
            playSound(KronoSoundCue.TAP)
            onRowClick()
          }
        } else m
      }
      .padding(vertical = 6.dp, horizontal = 4.dp)

  Row(
    modifier = baseModifier,
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    LiquidGlassIconOrb(
      icon = icon,
      contentDescription = label,
      accent = accent,
      secondaryAccent = if (accent == WarmGold) MoltenAmber else ElectricBlue,
      boxSize = 44.dp,
      iconSize = 20.dp,
      cornerRadius = 14.dp,
    )
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = TextSecondary,
      )
      Text(
        text = value,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.SemiBold,
        color = if (onRowClick != null) IceCyan else TextPrimary,
      )
    }
    GlassBubbleButton(
      icon = Icons.Rounded.ContentCopy,
      contentDescription = "Copy $label",
      onClick = onCopy,
      size = 48.dp,
      iconSize = 18.dp,
      tint = FrostedPearl,
      accentStart = accent,
      accentEnd = NeonCyan,
    )
  }
}
