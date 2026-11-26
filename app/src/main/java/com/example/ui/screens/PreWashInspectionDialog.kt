package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.data.Booking
import com.example.data.BookingStatus
import com.example.data.PRE_WASH_INSPECTION_FLAGS
import com.example.data.VEHICLE_INSPECTION_ZONES
import com.example.data.ZoneDamageCondition
import com.example.data.decodeSignatureStrokes
import com.example.data.decodeZoneMarks
import com.example.data.encodeSignatureStrokes
import com.example.data.encodeZoneMarks
import com.example.ui.theme.AmberSurface
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.AquaContainer
import com.example.ui.theme.AquaSecondary
import com.example.ui.theme.CobaltContainer
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.CrispBorder
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CrimsonSurface
import com.example.ui.theme.DeepCobaltInk
import com.example.ui.theme.DeepNavyInk
import com.example.ui.theme.ElevatedTintSurface
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.EmeraldSurface
import com.example.ui.theme.MutedInk
import com.example.ui.theme.PureCardSurface
import com.example.ui.theme.SlateSecondaryInk

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PreWashInspectionDialog(
  booking: Booking,
  transitionTarget: BookingStatus? = null,
  onDismiss: () -> Unit,
  onSave: (
    flags: List<String>,
    zones: List<String>,
    notes: String,
    signatureEncoded: String,
    signedBy: String,
  ) -> Unit,
) {
  val selectedFlags = remember {
    mutableStateListOf<String>().apply {
      addAll(booking.inspectionFlags)
    }
  }
  val zoneMarks = remember {
    mutableStateMapOf<String, ZoneDamageCondition>().apply {
      putAll(decodeZoneMarks(booking.inspectionZones))
    }
  }
  var activeZoneLabel by remember { mutableStateOf(VEHICLE_INSPECTION_ZONES.first().label) }
  var notes by remember { mutableStateOf(booking.inspectionNotes) }
  var signedBy by remember {
    mutableStateOf(booking.inspectionSignedBy.ifBlank { booking.customerName })
  }

  // Normalized strokes [0f..1f] so orientation/size changes preserve ink cleanly
  val strokes = remember {
    mutableStateListOf<List<Pair<Float, Float>>>().apply {
      addAll(decodeSignatureStrokes(booking.inspectionSignature))
    }
  }
  var activeStroke by remember { mutableStateOf<List<Pair<Float, Float>>>(emptyList()) }
  var padSize by remember { mutableStateOf(IntSize(1, 1)) }
  var strokeTick by remember { mutableIntStateOf(0) }
  var validationError by remember { mutableStateOf<String?>(null) }

  val flaggedZoneCount = zoneMarks.values.count { it != ZoneDamageCondition.CLEAN }

  AlertDialog(
    onDismissRequest = onDismiss,
    icon = { Icon(Icons.Default.Checklist, contentDescription = null, tint = AquaSecondary) },
    title = {
      Text(
        text = if (transitionTarget != null) "Required Pre-Wash Check" else "Pre-Wash Vehicle Inspection",
      )
    },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (transitionTarget != null) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = AmberSurface,
            border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth().testTag("inspection_gate_banner"),
          ) {
            Row(
              modifier = Modifier.padding(10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = null,
                tint = AmberWarning,
                modifier = Modifier.size(20.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = "Complete damage inspection & signature to move this vehicle to ${transitionTarget.label}.",
                style = MaterialTheme.typography.bodySmall,
                color = DeepNavyInk,
                fontWeight = FontWeight.Medium,
              )
            }
          }
        }

        Text(
          text = "${booking.carDetails}${if (booking.carPlate.isNotBlank()) " · ${booking.carPlate}" else ""} (${booking.customerName})",
          style = MaterialTheme.typography.labelLarge,
          color = CobaltPrimary,
        )

        // Top-Down Vehicle Diagram + Header
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column {
            Text(
              text = "Vehicle Exterior Zones",
              style = MaterialTheme.typography.labelLarge,
              color = DeepNavyInk,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = if (flaggedZoneCount == 0) "Tap a zone below to record prior marks" else "$flaggedZoneCount zone(s) marked with prior damage",
              style = MaterialTheme.typography.bodySmall,
              color = if (flaggedZoneCount == 0) SlateSecondaryInk else CrimsonAlert,
            )
          }
          TextButton(
            onClick = {
              VEHICLE_INSPECTION_ZONES.forEach { zoneMarks[it.label] = ZoneDamageCondition.CLEAN }
            },
            modifier = Modifier.testTag("inspection_all_clean_btn"),
          ) {
            Text("All Clean")
          }
        }

        VehicleTopDownDiagram(
          zoneMarks = zoneMarks,
          activeZoneLabel = activeZoneLabel,
          modifier = Modifier
            .fillMaxWidth()
            .height(144.dp),
        )

        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          VEHICLE_INSPECTION_ZONES.forEach { zone ->
            val cond = zoneMarks[zone.label] ?: ZoneDamageCondition.CLEAN
            val isActive = activeZoneLabel == zone.label
            val isDamaged = cond != ZoneDamageCondition.CLEAN
            FilterChip(
              selected = isActive,
              onClick = { activeZoneLabel = zone.label },
              label = {
                Text(
                  text = if (isDamaged) "${zone.shortLabel}: ${cond.label}" else zone.shortLabel,
                  style = MaterialTheme.typography.labelMedium,
                )
              },
              colors = FilterChipDefaults.filterChipColors(
                containerColor = if (isDamaged) CrimsonSurface else ElevatedTintSurface,
                labelColor = if (isDamaged) CrimsonAlert else DeepNavyInk,
                selectedContainerColor = if (isDamaged) CrimsonSurface else CobaltContainer,
                selectedLabelColor = if (isDamaged) CrimsonAlert else DeepCobaltInk,
              ),
              border = FilterChipDefaults.filterChipBorder(
                enabled = true,
                selected = isActive,
                borderColor = if (isDamaged) CrimsonAlert.copy(alpha = 0.5f) else CrispBorder,
                selectedBorderColor = if (isDamaged) CrimsonAlert else CobaltPrimary,
              ),
              modifier = Modifier.testTag("zone_chip_${zone.id}"),
            )
          }
        }

        // Active zone condition selector
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = ElevatedTintSurface,
          border = BorderStroke(1.dp, CrispBorder),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
              text = "Condition for $activeZoneLabel:",
              style = MaterialTheme.typography.labelMedium,
              color = DeepNavyInk,
              fontWeight = FontWeight.SemiBold,
            )
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              ZoneDamageCondition.entries.forEach { cond ->
                val current = zoneMarks[activeZoneLabel] ?: ZoneDamageCondition.CLEAN
                val selected = current == cond
                FilterChip(
                  selected = selected,
                  onClick = { zoneMarks[activeZoneLabel] = cond },
                  label = { Text(cond.label, style = MaterialTheme.typography.labelMedium) },
                  colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = when (cond) {
                      ZoneDamageCondition.CLEAN -> EmeraldSurface
                      ZoneDamageCondition.SCRATCH, ZoneDamageCondition.SCUFF -> AmberSurface
                      else -> CrimsonSurface
                    },
                    selectedLabelColor = when (cond) {
                      ZoneDamageCondition.CLEAN -> EmeraldGreen
                      ZoneDamageCondition.SCRATCH, ZoneDamageCondition.SCUFF -> AmberWarning
                      else -> CrimsonAlert
                    },
                  ),
                  modifier = Modifier.testTag("condition_chip_${cond.name.lowercase()}"),
                )
              }
            }
          }
        }

        HorizontalDivider(color = CrispBorder)

        Text(
          text = "Safety & Valuables Checklist",
          style = MaterialTheme.typography.labelLarge,
          color = DeepNavyInk,
          fontWeight = FontWeight.Bold,
        )

        PRE_WASH_INSPECTION_FLAGS.forEach { flag ->
          val checked = selectedFlags.contains(flag)
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Checkbox(
              checked = checked,
              onCheckedChange = { isChecked ->
                if (isChecked && !selectedFlags.contains(flag)) selectedFlags.add(flag)
                else if (!isChecked) selectedFlags.remove(flag)
              },
            )
            Text(
              text = flag,
              style = MaterialTheme.typography.bodyMedium,
              color = DeepNavyInk,
            )
          }
        }

        OutlinedTextField(
          value = notes,
          onValueChange = { notes = it },
          label = { Text("Damage / Valuables Notes") },
          placeholder = { Text("e.g. Rear bumper scuff, sunglasses in console") },
          maxLines = 3,
          modifier = Modifier.fillMaxWidth().testTag("inspection_notes_input"),
        )

        HorizontalDivider(color = CrispBorder)

        // Finger Signature Pad Section
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Draw, contentDescription = null, tint = CobaltPrimary, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = "Sign-Off (Required)",
              style = MaterialTheme.typography.labelLarge,
              color = DeepNavyInk,
              fontWeight = FontWeight.Bold,
            )
          }
          TextButton(
            onClick = {
              strokes.clear()
              activeStroke = emptyList()
              strokeTick++
              validationError = null
            },
            modifier = Modifier.testTag("signature_clear_button"),
          ) {
            Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Clear")
          }
        }

        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(136.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(PureCardSurface)
            .border(
              width = 1.5.dp,
              color = if (validationError != null) CrimsonAlert else CrispBorder,
              shape = RoundedCornerShape(12.dp),
            )
            .onSizeChanged { padSize = it }
            .pointerInput(Unit) {
              awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                down.consume()
                val w = padSize.width.coerceAtLeast(1).toFloat()
                val h = padSize.height.coerceAtLeast(1).toFloat()
                val currentPts = mutableListOf(
                  (down.position.x / w).coerceIn(0f, 1f) to (down.position.y / h).coerceIn(0f, 1f)
                )
                activeStroke = currentPts.toList()
                validationError = null
                strokeTick++

                while (true) {
                  val event = awaitPointerEvent()
                  val change = event.changes.firstOrNull() ?: break
                  if (!change.pressed) {
                    change.consume()
                    break
                  }
                  change.consume()
                  val nx = (change.position.x / w).coerceIn(0f, 1f)
                  val ny = (change.position.y / h).coerceIn(0f, 1f)
                  currentPts.add(nx to ny)
                  activeStroke = currentPts.toList()
                  strokeTick++
                }
                if (currentPts.isNotEmpty()) {
                  strokes.add(currentPts.toList())
                  activeStroke = emptyList()
                  strokeTick++
                }
              }
            }
            .testTag("inspection_signature_pad"),
        ) {
          Canvas(modifier = Modifier.fillMaxSize()) {
            // Baseline signature guide
            val guideY = size.height * 0.78f
            drawLine(
              color = CrispBorder,
              start = Offset(24f, guideY),
              end = Offset(size.width - 24f, guideY),
              strokeWidth = 2f,
            )
            @Suppress("UNUSED_EXPRESSION")
            strokeTick
            val allStrokes = strokes.toList() + if (activeStroke.isNotEmpty()) listOf(activeStroke) else emptyList()
            allStrokes.forEach { pts ->
              drawNormalizedStroke(pts, size.width, size.height, DeepNavyInk, strokeWidth = 5f)
            }
          }

          if (strokes.isEmpty() && activeStroke.isEmpty()) {
            Text(
              text = "Draw signature here with your finger",
              style = MaterialTheme.typography.bodySmall,
              color = MutedInk,
              modifier = Modifier.align(Alignment.Center),
            )
          }
        }

        OutlinedTextField(
          value = signedBy,
          onValueChange = {
            signedBy = it
            validationError = null
          },
          label = { Text("Signed By (Customer or Bay Lead)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("signature_signer_input"),
        )

        if (validationError != null) {
          Text(
            text = validationError.orEmpty(),
            color = CrimsonAlert,
            style = MaterialTheme.typography.bodySmall,
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val hasInk = strokes.any { it.isNotEmpty() }
          val cleanSigner = signedBy.trim()
          if (!hasInk) {
            validationError = "Please draw a signature above before saving."
            return@Button
          }
          if (cleanSigner.isEmpty()) {
            validationError = "Enter the name of the person signing off."
            return@Button
          }
          val encodedSig = encodeSignatureStrokes(
            strokes = strokes.toList(),
            canvasWidth = 1f,
            canvasHeight = 1f,
          )
          val encodedZones = encodeZoneMarks(zoneMarks)
          onSave(selectedFlags.toList(), encodedZones, notes, encodedSig, cleanSigner)
          onDismiss()
        },
        colors = ButtonDefaults.buttonColors(
          containerColor = if (transitionTarget == BookingStatus.COMPLETED) EmeraldGreen else CobaltPrimary,
        ),
        modifier = Modifier.testTag("save_inspection_button"),
      ) {
        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          when (transitionTarget) {
            BookingStatus.IN_PROGRESS -> "Save & Start Wash"
            BookingStatus.COMPLETED -> "Save & Complete"
            else -> "Save Inspection"
          }
        )
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}

@Composable
fun SignaturePreviewBox(
  encodedSignature: String,
  signedBy: String,
  modifier: Modifier = Modifier,
) {
  val strokes = remember(encodedSignature) { decodeSignatureStrokes(encodedSignature) }
  if (strokes.isEmpty()) return

  Surface(
    shape = RoundedCornerShape(10.dp),
    color = PureCardSurface,
    border = BorderStroke(1.dp, CrispBorder),
    modifier = modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Canvas(
        modifier = Modifier
          .width(96.dp)
          .height(38.dp)
          .clip(RoundedCornerShape(6.dp))
          .background(ElevatedTintSurface),
      ) {
        strokes.forEach { pts ->
          drawNormalizedStroke(pts, size.width, size.height, DeepNavyInk, strokeWidth = 3f)
        }
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "Signed by ${signedBy.ifBlank { "Customer / Lead" }}",
          style = MaterialTheme.typography.labelMedium,
          color = DeepNavyInk,
          fontWeight = FontWeight.SemiBold,
        )
        Text(
          text = "Pre-wash signature verified",
          style = MaterialTheme.typography.labelSmall,
          color = EmeraldGreen,
        )
      }
    }
  }
}

@Composable
private fun VehicleTopDownDiagram(
  zoneMarks: Map<String, ZoneDamageCondition>,
  activeZoneLabel: String,
  modifier: Modifier = Modifier,
) {
  val neutralFill = PureCardSurface
  val neutralStroke = SlateSecondaryInk
  val activeStroke = CobaltPrimary
  val minorFill = AmberSurface
  val minorStroke = AmberWarning
  val majorFill = CrimsonSurface
  val majorStroke = CrimsonAlert

  fun zoneColors(label: String): Pair<Color, Color> {
    val cond = zoneMarks[label] ?: ZoneDamageCondition.CLEAN
    val isActive = label == activeZoneLabel
    return when (cond) {
      ZoneDamageCondition.CLEAN -> (if (isActive) CobaltContainer else neutralFill) to (if (isActive) activeStroke else neutralStroke)
      ZoneDamageCondition.SCRATCH, ZoneDamageCondition.SCUFF -> minorFill to minorStroke
      else -> majorFill to majorStroke
    }
  }

  Surface(
    shape = RoundedCornerShape(14.dp),
    color = ElevatedTintSurface,
    border = BorderStroke(1.dp, CrispBorder),
    modifier = modifier,
  ) {
    Canvas(modifier = Modifier.fillMaxSize().padding(12.dp)) {
      val w = size.width
      val h = size.height
      val cx = w / 2f
      val cy = h / 2f
      val carLen = (w * 0.72f).coerceAtMost(h * 2.1f)
      val carWid = h * 0.66f
      val left = cx - carLen / 2f
      val top = cy - carWid / 2f

      // Car positioned facing left -> Front Bumper on left, Rear on right
      val (frontFill, frontEdge) = zoneColors("Front Bumper")
      val (bonnetFill, bonnetEdge) = zoneColors("Bonnet / Hood")
      val (glassFill, glassEdge) = zoneColors("Windshield & Glass")
      val (roofFill, roofEdge) = zoneColors("Roof")
      val (leftFill, leftEdge) = zoneColors("Left Side / Doors")
      val (rightFill, rightEdge) = zoneColors("Right Side / Doors")
      val (rearFill, rearEdge) = zoneColors("Rear & Boot")
      val (wheelFill, wheelEdge) = zoneColors("Wheels & Rims")

      // 4 Wheels
      val wheelW = carLen * 0.14f
      val wheelH = carWid * 0.16f
      listOf(
        Offset(left + carLen * 0.16f, top - wheelH * 0.45f),
        Offset(left + carLen * 0.70f, top - wheelH * 0.45f),
        Offset(left + carLen * 0.16f, top + carWid - wheelH * 0.55f),
        Offset(left + carLen * 0.70f, top + carWid - wheelH * 0.55f),
      ).forEach { pos ->
        drawRoundRect(
          color = wheelFill,
          topLeft = pos,
          size = Size(wheelW, wheelH),
          cornerRadius = CornerRadius(6f, 6f),
        )
        drawRoundRect(
          color = wheelEdge,
          topLeft = pos,
          size = Size(wheelW, wheelH),
          cornerRadius = CornerRadius(6f, 6f),
          style = Stroke(width = 3f),
        )
      }

      // Main chassis silhouette
      drawRoundRect(
        color = neutralFill,
        topLeft = Offset(left, top),
        size = Size(carLen, carWid),
        cornerRadius = CornerRadius(28f, 28f),
      )

      // Front Bumper strip (left end)
      drawRoundRect(
        color = frontFill,
        topLeft = Offset(left, top + 6f),
        size = Size(carLen * 0.11f, carWid - 12f),
        cornerRadius = CornerRadius(14f, 14f),
      )
      drawRoundRect(
        color = frontEdge,
        topLeft = Offset(left, top + 6f),
        size = Size(carLen * 0.11f, carWid - 12f),
        cornerRadius = CornerRadius(14f, 14f),
        style = Stroke(width = 3f),
      )

      // Bonnet / Hood
      drawRoundRect(
        color = bonnetFill,
        topLeft = Offset(left + carLen * 0.12f, top + 10f),
        size = Size(carLen * 0.21f, carWid - 20f),
        cornerRadius = CornerRadius(10f, 10f),
      )
      drawRoundRect(
        color = bonnetEdge,
        topLeft = Offset(left + carLen * 0.12f, top + 10f),
        size = Size(carLen * 0.21f, carWid - 20f),
        cornerRadius = CornerRadius(10f, 10f),
        style = Stroke(width = 2.5f),
      )

      // Windshield & Glass
      drawRoundRect(
        color = glassFill,
        topLeft = Offset(left + carLen * 0.34f, top + 12f),
        size = Size(carLen * 0.14f, carWid - 24f),
        cornerRadius = CornerRadius(8f, 8f),
      )
      drawRoundRect(
        color = glassEdge,
        topLeft = Offset(left + carLen * 0.34f, top + 12f),
        size = Size(carLen * 0.14f, carWid - 24f),
        cornerRadius = CornerRadius(8f, 8f),
        style = Stroke(width = 2.5f),
      )

      // Roof
      drawRoundRect(
        color = roofFill,
        topLeft = Offset(left + carLen * 0.49f, top + 14f),
        size = Size(carLen * 0.28f, carWid - 28f),
        cornerRadius = CornerRadius(8f, 8f),
      )
      drawRoundRect(
        color = roofEdge,
        topLeft = Offset(left + carLen * 0.49f, top + 14f),
        size = Size(carLen * 0.28f, carWid - 28f),
        cornerRadius = CornerRadius(8f, 8f),
        style = Stroke(width = 2.5f),
      )

      // Left Side strip (top) & Right Side strip (bottom)
      drawRoundRect(
        color = leftFill,
        topLeft = Offset(left + carLen * 0.18f, top),
        size = Size(carLen * 0.64f, 10f),
        cornerRadius = CornerRadius(5f, 5f),
      )
      drawRoundRect(
        color = leftEdge,
        topLeft = Offset(left + carLen * 0.18f, top),
        size = Size(carLen * 0.64f, 10f),
        cornerRadius = CornerRadius(5f, 5f),
        style = Stroke(width = 2.5f),
      )

      drawRoundRect(
        color = rightFill,
        topLeft = Offset(left + carLen * 0.18f, top + carWid - 10f),
        size = Size(carLen * 0.64f, 10f),
        cornerRadius = CornerRadius(5f, 5f),
      )
      drawRoundRect(
        color = rightEdge,
        topLeft = Offset(left + carLen * 0.18f, top + carWid - 10f),
        size = Size(carLen * 0.64f, 10f),
        cornerRadius = CornerRadius(5f, 5f),
        style = Stroke(width = 2.5f),
      )

      // Rear & Boot strip (right end)
      drawRoundRect(
        color = rearFill,
        topLeft = Offset(left + carLen * 0.85f, top + 6f),
        size = Size(carLen * 0.15f, carWid - 12f),
        cornerRadius = CornerRadius(14f, 14f),
      )
      drawRoundRect(
        color = rearEdge,
        topLeft = Offset(left + carLen * 0.85f, top + 6f),
        size = Size(carLen * 0.15f, carWid - 12f),
        cornerRadius = CornerRadius(14f, 14f),
        style = Stroke(width = 3f),
      )

      // Outer outline
      drawRoundRect(
        color = neutralStroke.copy(alpha = 0.5f),
        topLeft = Offset(left, top),
        size = Size(carLen, carWid),
        cornerRadius = CornerRadius(28f, 28f),
        style = Stroke(width = 2f),
      )
    }
  }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawNormalizedStroke(
  points: List<Pair<Float, Float>>,
  width: Float,
  height: Float,
  color: Color,
  strokeWidth: Float,
) {
  if (points.isEmpty()) return
  if (points.size == 1) {
    val p = points.first()
    drawCircle(
      color = color,
      radius = strokeWidth * 0.7f,
      center = Offset(p.first * width, p.second * height),
    )
    return
  }
  val path = Path().apply {
    moveTo(points.first().first * width, points.first().second * height)
    for (i in 1 until points.size) {
      lineTo(points[i].first * width, points[i].second * height)
    }
  }
  drawPath(
    path = path,
    color = color,
    style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round),
  )
}
