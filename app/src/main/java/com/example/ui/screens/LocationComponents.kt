package com.example.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ShareLocation
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.LocationPayload
import com.example.location.CachedMapTile
import com.example.location.DeviceLocation
import com.example.location.ShanLocationManager
import kotlin.math.max
import kotlin.math.roundToInt

private val LIVE_DURATIONS_MIN = listOf(15, 60, 480)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocationPickerSheet(
  isDarkTheme: Boolean,
  onSendStaticLocation: (DeviceLocation, String) -> Unit,
  onStartLiveLocation: (DeviceLocation, String, Int) -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  var isLoading by remember { mutableStateOf(true) }
  var currentLocation by remember { mutableStateOf<DeviceLocation?>(null) }
  var resolvedAddress by remember { mutableStateOf("") }
  var selectedLiveMinutes by remember { mutableIntStateOf(15) }
  var refreshTick by remember { mutableIntStateOf(0) }

  LaunchedEffect(refreshTick) {
    isLoading = true
    val loc = ShanLocationManager.fetchCurrentLocation(context)
    currentLocation = loc
    resolvedAddress = if (loc != null) {
      ShanLocationManager.reverseGeocodeAddress(context, loc.latitude, loc.longitude)
    } else {
      ""
    }
    isLoading = false
  }

  ModalBottomSheet(onDismissRequest = onDismiss) {
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp)
          .padding(bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.LocationOn,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
          )
          Text(
            text = stringResource(id = R.string.location_sheet_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
          )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
          IconButton(onClick = { refreshTick += 1 }) {
            Icon(Icons.Rounded.Refresh, contentDescription = "Konumu yenile")
          }
          IconButton(onClick = onDismiss) {
            Icon(Icons.Rounded.Close, contentDescription = stringResource(id = R.string.clear_all_cancel))
          }
        }
      }

      // Google Maps preview box centered on live GPS pin
      Box(
        modifier =
          Modifier
            .fillMaxWidth()
            .height(210.dp)
            .clip(RoundedCornerShape(18.dp)),
      ) {
        val loc = currentLocation
        if (loc != null) {
          MapTilePreviewBox(
            latitude = loc.latitude,
            longitude = loc.longitude,
            isDarkTheme = isDarkTheme,
            isLiveActive = true,
            onClick = {
              ShanLocationManager.openInGoogleMaps(
                context = context,
                latitude = loc.latitude,
                longitude = loc.longitude,
                label = resolvedAddress,
              )
            },
            modifier = Modifier.fillMaxSize(),
          )

          Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color.Black.copy(alpha = 0.65f),
            modifier = Modifier.align(Alignment.TopStart).padding(10.dp),
          ) {
            Text(
              text =
                if (loc.accuracyMeters != null) "Doğruluk: ±${loc.accuracyMeters.roundToInt()} m"
                else ShanLocationManager.formatCoords(loc.latitude, loc.longitude),
              color = Color.White,
              style = MaterialTheme.typography.labelSmall,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            )
          }

          Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color.Black.copy(alpha = 0.68f),
            modifier =
              Modifier
                .align(Alignment.BottomEnd)
                .padding(10.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable {
                  ShanLocationManager.openInGoogleMaps(
                    context = context,
                    latitude = loc.latitude,
                    longitude = loc.longitude,
                    label = resolvedAddress,
                  )
                },
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.Directions,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(14.dp),
              )
              Text(
                text = "Google Haritalar",
                color = Color.White,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
              )
            }
          }
        } else {
          Box(
            modifier =
              Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
          ) {
            if (isLoading) {
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                CircularProgressIndicator(modifier = Modifier.size(30.dp))
                Text(
                  text = stringResource(id = R.string.location_fetching),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            } else {
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Text(
                  text = "GPS konumu alınamadı. Konum servisini açıp tekrar deneyin.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = { refreshTick += 1 }) {
                  Text("Tekrar Dene")
                }
              }
            }
          }
        }
      }

      // 1. Send static current location (WhatsApp style)
      val readyLoc = currentLocation
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier =
          Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = readyLoc != null) {
              if (readyLoc != null) {
                onSendStaticLocation(readyLoc, resolvedAddress)
              }
            }
            .testTag("send_current_location_button"),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(14.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Box(
            modifier =
              Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Rounded.MyLocation,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onPrimaryContainer,
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = stringResource(id = R.string.location_send_current),
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.SemiBold,
            )
            Text(
              text =
                if (readyLoc != null) resolvedAddress.ifBlank {
                  ShanLocationManager.formatCoords(readyLoc.latitude, readyLoc.longitude)
                } else stringResource(id = R.string.location_fetching),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }

      // 2. Share live location with duration chips (15 dk / 1 saat / 8 saat)
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            modifier =
              Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable(enabled = readyLoc != null) {
                  if (readyLoc != null) {
                    onStartLiveLocation(readyLoc, resolvedAddress, selectedLiveMinutes)
                  }
                }
                .testTag("send_live_location_button"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Box(
              modifier =
                Modifier
                  .size(44.dp)
                  .clip(CircleShape)
                  .background(Color(0xFF10B981).copy(alpha = 0.2f)),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = Icons.Rounded.ShareLocation,
                contentDescription = null,
                tint = Color(0xFF10B981),
              )
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = stringResource(id = R.string.location_share_live),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
              )
              Text(
                text = stringResource(id = R.string.location_live_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            LIVE_DURATIONS_MIN.forEach { mins ->
              val label = if (mins < 60) "$mins dk" else "${mins / 60} saat"
              FilterChip(
                selected = selectedLiveMinutes == mins,
                onClick = { selectedLiveMinutes = mins },
                label = { Text(label) },
                modifier = Modifier.weight(1f),
              )
            }
          }
        }
      }
    }
  }
}

@Composable
fun LocationMessageBubbleCard(
  location: LocationPayload,
  isMine: Boolean,
  isDarkTheme: Boolean,
  onOpenGoogleMaps: () -> Unit,
  onStopLiveSharing: () -> Unit,
) {
  val now = System.currentTimeMillis()
  val isLiveCurrentlyActive =
    location.isLive &&
      !location.isStopped &&
      (location.liveExpiresAtMillis == null || location.liveExpiresAtMillis > now)

  val remainingMin = remember(location.liveExpiresAtMillis, isLiveCurrentlyActive) {
    val exp = location.liveExpiresAtMillis ?: return@remember 0
    (((exp - System.currentTimeMillis()) / 60_000L) + 1L).toInt().coerceAtLeast(1)
  }

  Column(
    modifier = Modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Box(
      modifier =
        Modifier
          .fillMaxWidth()
          .height(148.dp)
          .clip(RoundedCornerShape(12.dp))
          .clickable(onClick = onOpenGoogleMaps),
    ) {
      MapTilePreviewBox(
        latitude = location.latitude,
        longitude = location.longitude,
        isDarkTheme = isDarkTheme,
        isLiveActive = isLiveCurrentlyActive,
        onClick = onOpenGoogleMaps,
        modifier = Modifier.fillMaxSize(),
      )

      Surface(
        shape = RoundedCornerShape(10.dp),
        color =
          if (isLiveCurrentlyActive) Color(0xFF10B981).copy(alpha = 0.9f)
          else Color.Black.copy(alpha = 0.65f),
        modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
      ) {
        Text(
          text = when {
            isLiveCurrentlyActive -> "${stringResource(id = R.string.location_live_badge)} • $remainingMin dk"
            location.isLive -> stringResource(id = R.string.location_live_ended)
            else -> stringResource(id = R.string.location_static_badge)
          },
          color = Color.White,
          style = MaterialTheme.typography.labelSmall,
          fontWeight = FontWeight.SemiBold,
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
      }
    }

    Text(
      text = location.address.ifBlank {
        ShanLocationManager.formatCoords(location.latitude, location.longitude)
      },
      style = MaterialTheme.typography.bodyMedium,
      fontWeight = FontWeight.Medium,
      color = MaterialTheme.colorScheme.onSurface,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
    )
    Text(
      text = ShanLocationManager.formatCoords(location.latitude, location.longitude),
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

    if (isMine && isLiveCurrentlyActive) {
      OutlinedButton(
        onClick = onStopLiveSharing,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
        modifier = Modifier.fillMaxWidth().height(38.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.StopCircle,
          contentDescription = null,
          modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = stringResource(id = R.string.location_stop_live),
          style = MaterialTheme.typography.labelMedium,
        )
      }
    } else {
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onOpenGoogleMaps)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
      ) {
        Icon(
          imageVector = Icons.Rounded.Directions,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(17.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = stringResource(id = R.string.location_open_google_maps),
          style = MaterialTheme.typography.labelMedium,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.primary,
        )
      }
    }
  }
}

@Composable
fun MapTilePreviewBox(
  latitude: Double,
  longitude: Double,
  isDarkTheme: Boolean,
  isLiveActive: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var tile by remember(latitude, longitude, isDarkTheme) { mutableStateOf<CachedMapTile?>(null) }
  var boxSize by remember { mutableStateOf(IntSize.Zero) }
  val density = LocalDensity.current

  LaunchedEffect(latitude, longitude, isDarkTheme) {
    tile = ShanLocationManager.loadMapTileInRam(latitude, longitude, isDarkTheme)
  }

  val pulseTransition = rememberInfiniteTransition(label = "live_pin_pulse")
  val pulseScale by pulseTransition.animateFloat(
    initialValue = 1f,
    targetValue = if (isLiveActive) 1.75f else 1f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 1200),
      repeatMode = RepeatMode.Restart,
    ),
    label = "pin_pulse_scale",
  )
  val pulseAlpha by pulseTransition.animateFloat(
    initialValue = if (isLiveActive) 0.55f else 0f,
    targetValue = 0f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 1200),
      repeatMode = RepeatMode.Restart,
    ),
    label = "pin_pulse_alpha",
  )

  val gridLineColor =
    if (isDarkTheme) Color(0xFF1E293B) else Color(0xFFCBD5E1)
  val bgColor =
    if (isDarkTheme) Color(0xFF0F172A) else Color(0xFFE2E8F0)
  val accent = MaterialTheme.colorScheme.primary

  val pinPosition = remember(tile, boxSize) {
    val w = boxSize.width.toFloat()
    val h = boxSize.height.toFloat()
    val t = tile
    if (w <= 0f || h <= 0f || t == null) {
      Offset(w / 2f, h / 2f)
    } else {
      val bmpW = t.bitmap.width.toFloat()
      val bmpH = t.bitmap.height.toFloat()
      val scale = max(w / bmpW, h / bmpH)
      val scaledW = bmpW * scale
      val scaledH = bmpH * scale
      val idealLeft = (w / 2f) - t.pinFractionX * scaledW
      val idealTop = (h / 2f) - t.pinFractionY * scaledH
      val left = idealLeft.coerceIn(w - scaledW, 0f)
      val top = idealTop.coerceIn(h - scaledH, 0f)
      Offset(left + t.pinFractionX * scaledW, top + t.pinFractionY * scaledH)
    }
  }

  Box(
    modifier =
      modifier
        .background(bgColor)
        .onSizeChanged { boxSize = it }
        .clickable(onClick = onClick),
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val t = tile
      if (t != null) {
        val bmpW = t.bitmap.width.toFloat()
        val bmpH = t.bitmap.height.toFloat()
        val scale = max(size.width / bmpW, size.height / bmpH)
        val scaledW = bmpW * scale
        val scaledH = bmpH * scale
        val idealLeft = (size.width / 2f) - t.pinFractionX * scaledW
        val idealTop = (size.height / 2f) - t.pinFractionY * scaledH
        val left = idealLeft.coerceIn(size.width - scaledW, 0f)
        val top = idealTop.coerceIn(size.height - scaledH, 0f)
        drawImage(
          image = t.bitmap.asImageBitmap(),
          dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
          dstSize = IntSize(scaledW.roundToInt(), scaledH.roundToInt()),
        )
      } else {
        val step = 28.dp.toPx()
        var x = 0f
        while (x < size.width) {
          drawLine(gridLineColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
          x += step
        }
        var y = 0f
        while (y < size.height) {
          drawLine(gridLineColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
          y += step
        }
        drawCircle(
          color = accent.copy(alpha = 0.25f),
          radius = size.minDimension * 0.3f,
          center = center,
          style = Stroke(width = 1.5.dp.toPx()),
        )
      }

      if (isLiveActive) {
        drawCircle(
          color = accent.copy(alpha = pulseAlpha),
          radius = 18.dp.toPx() * pulseScale,
          center = pinPosition,
        )
      }
      drawCircle(
        color = Color.White,
        radius = 8.dp.toPx(),
        center = pinPosition,
      )
      drawCircle(
        color = Color(0xFFEA4335),
        radius = 5.5.dp.toPx(),
        center = pinPosition,
      )
    }

    val pinIconSizePx = with(density) { 30.dp.toPx() }
    Icon(
      imageVector = Icons.Rounded.LocationOn,
      contentDescription = null,
      tint = Color(0xFFEA4335),
      modifier =
        Modifier
          .offset {
            IntOffset(
              (pinPosition.x - pinIconSizePx / 2f).roundToInt(),
              (pinPosition.y - pinIconSizePx).roundToInt(),
            )
          }
          .size(30.dp),
    )
  }
}
