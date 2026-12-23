package com.aistudio.aihotelos.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FlipCameraAndroid
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.aistudio.aihotelos.data.AdaptiveRouteDecision
import com.aistudio.aihotelos.data.CrossValidationCheck
import com.aistudio.aihotelos.data.FieldAssessment
import com.aistudio.aihotelos.data.GuestEntity
import com.aistudio.aihotelos.data.IdDocumentType
import com.aistudio.aihotelos.data.ReservationEntity
import com.aistudio.aihotelos.data.RoomEntity
import com.aistudio.aihotelos.data.ScannedGuestDraft
import com.aistudio.aihotelos.data.SmartScanIdParser
import com.aistudio.aihotelos.data.SmartScanOcrEngine
import com.aistudio.aihotelos.ui.components.PillTone
import com.aistudio.aihotelos.ui.components.StatusPill
import com.aistudio.aihotelos.util.calculateHospitalityGst
import com.aistudio.aihotelos.util.dayOffsetIso
import com.aistudio.aihotelos.util.formatInr
import com.aistudio.aihotelos.util.todayIso
import kotlinx.coroutines.launch

private enum class SmartScanStep {
    CAMERA_FRONT,
    CAMERA_BACK,
    EXTRACTING,
    VERIFY
}

@Composable
fun SmartScanCheckInDialog(
    guests: List<GuestEntity>,
    reservations: List<ReservationEntity>,
    rooms: List<RoomEntity>,
    onCompleteCheckIn: (
        draft: ScannedGuestDraft,
        phone: String,
        email: String,
        existingGuest: GuestEntity?,
        matchedReservation: ReservationEntity?,
        walkInRoom: RoomEntity?,
        nights: Int,
        adults: Int,
        consentConfirmed: Boolean
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val ocrEngine = remember { SmartScanOcrEngine() }

    DisposableEffect(Unit) {
        onDispose { ocrEngine.close() }
    }

    var cameraGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        cameraGranted = granted
    }

    LaunchedEffect(Unit) {
        if (!cameraGranted) permissionLauncher.launch(Manifest.permission.CAMERA)
    }

    var step by remember { mutableStateOf(SmartScanStep.CAMERA_FRONT) }
    var frontRawText by remember { mutableStateOf("") }
    var frontSecondaryText by remember { mutableStateOf("") }
    var backRawText by remember { mutableStateOf("") }
    var qrRawPayload by remember { mutableStateOf("") }
    var draft by remember { mutableStateOf(ScannedGuestDraft()) }
    var reviewedFieldKeys by remember { mutableStateOf(setOf<String>()) }
    var phone by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var selectedExistingGuest by remember { mutableStateOf<GuestEntity?>(null) }
    var selectedReservation by remember { mutableStateOf<ReservationEntity?>(null) }
    var selectedWalkInRoom by remember { mutableStateOf<RoomEntity?>(null) }
    var nightsInput by remember { mutableStateOf("1") }
    var consentChecked by remember { mutableStateOf(false) }

    val availableRooms = remember(rooms) {
        rooms.filter { it.status == "available" }.sortedBy { it.number }
    }

    val duplicateMatches = remember(draft, guests) {
        SmartScanIdParser.findDuplicateGuests(draft, guests)
    }
    val reservationMatches = remember(draft, reservations) {
        SmartScanIdParser.findMatchingReservations(draft, reservations)
    }

    val unreviewedRequiredFields = remember(draft, reviewedFieldKeys) {
        draft.fieldsRequiringReview.filter { it.fieldKey !in reviewedFieldKeys }
    }

    fun markReviewed(key: String) {
        if (key !in reviewedFieldKeys) {
            reviewedFieldKeys = reviewedFieldKeys + key
        }
    }

    fun toggleReviewed(key: String, checked: Boolean) {
        reviewedFieldKeys = if (checked) reviewedFieldKeys + key else reviewedFieldKeys - key
    }

    fun processBitmap(bitmap: Bitmap, rotation: Int, isBack: Boolean) {
        step = SmartScanStep.EXTRACTING
        scope.launch {
            val outcome = try {
                ocrEngine.scanWithAdaptivePipeline(
                    rawBitmap = bitmap,
                    rotationDegrees = rotation,
                    isBack = isBack,
                    todayIso = todayIso(),
                    existingFrontText = frontRawText,
                    existingSecondaryFrontText = frontSecondaryText,
                    existingBackText = backRawText,
                    existingQrPayload = qrRawPayload
                )
            } finally {
                // Immediately discard unmasked ID frame from memory
                if (!bitmap.isRecycled) bitmap.recycle()
            }
            frontRawText = outcome.frontText
            frontSecondaryText = outcome.secondaryFrontText
            backRawText = outcome.backText
            qrRawPayload = outcome.qrPayload
            draft = outcome.draft
            // Reset review acknowledgements whenever a new capture runs so reception verifies updated values
            reviewedFieldKeys = emptySet()
            if (selectedWalkInRoom == null) {
                selectedWalkInRoom = availableRooms.firstOrNull { it.cleanliness == "clean" } ?: availableRooms.firstOrNull()
            }
            step = SmartScanStep.VERIFY
        }
    }

    fun processUri(uri: Uri, isBack: Boolean) {
        step = SmartScanStep.EXTRACTING
        scope.launch {
            val bmp = ocrEngine.decodeScaledBitmapFromUri(context, uri)
            if (bmp != null) {
                processBitmap(bmp, 0, isBack)
            } else {
                step = SmartScanStep.VERIFY
            }
        }
    }

    BackHandler {
        if (step == SmartScanStep.CAMERA_BACK) step = SmartScanStep.VERIFY
        else onDismiss()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        when (step) {
            SmartScanStep.CAMERA_FRONT -> SmartScanCameraView(
                sideLabel = "Front",
                cameraGranted = cameraGranted,
                onRequestPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                onImageCaptured = { bmp, rot -> processBitmap(bmp, rot, isBack = false) },
                onGalleryPicked = { uri -> processUri(uri, isBack = false) },
                onClose = onDismiss
            )

            SmartScanStep.CAMERA_BACK -> SmartScanCameraView(
                sideLabel = "Back",
                cameraGranted = cameraGranted,
                onRequestPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                onImageCaptured = { bmp, rot -> processBitmap(bmp, rot, isBack = true) },
                onGalleryPicked = { uri -> processUri(uri, isBack = true) },
                onClose = { step = SmartScanStep.VERIFY }
            )

            SmartScanStep.EXTRACTING -> Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background
            ) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(48.dp))
                    Spacer(modifier = Modifier.height(16.dp))
                    Text("Running Document Intelligence…", style = MaterialTheme.typography.titleLarge)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "Stage 1: ISO card crop + ML Kit OCR (Latin + Hindi) + QR scan. Stage 2: Adaptive contrast fallback & MRZ/Verhoeff cross-checks locally in RAM. Raw image is discarded immediately.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            SmartScanStep.VERIFY -> Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Header
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = onDismiss) {
                                Icon(Icons.Rounded.Close, contentDescription = "Close verification")
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("VERIFY & CHECK IN", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                                Text(draft.documentType.displayLabel, style = MaterialTheme.typography.titleLarge)
                            }
                            StatusPill("${draft.extractionLatencyMs} ms", PillTone.EMERALD)
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Adaptive Pipeline Summary Banner
                        AdaptiveSummaryBanner(
                            draft = draft,
                            unreviewedCount = unreviewedRequiredFields.size
                        )

                        // Document type selector & Back-side / Retake buttons
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState())
                        ) {
                            IdDocumentType.entries.forEach { t ->
                                FilterChip(
                                    selected = draft.documentType == t,
                                    onClick = { draft = draft.copy(documentType = t) },
                                    label = { Text(t.displayLabel) }
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { step = SmartScanStep.CAMERA_FRONT },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Text("Retake Front")
                            }
                            if (draft.documentType.supportsBackSide) {
                                OutlinedButton(
                                    onClick = { step = SmartScanStep.CAMERA_BACK },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("smartscan_scan_back_button")
                                ) {
                                    Icon(Icons.Rounded.FlipCameraAndroid, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (draft.backScanned) "Rescan Back" else "Scan Back")
                                }
                            }
                        }

                        // Cross-Validation Strip
                        if (draft.crossChecks.isNotEmpty()) {
                            CrossValidationStrip(checks = draft.crossChecks)
                        }

                        // Warnings
                        draft.warnings.forEach { warn ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Rounded.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.size(18.dp))
                                    Text(warn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
                                }
                            }
                        }

                        // Editable extracted fields with calibrated per-field confidence & inline review checkboxes
                        Text("Extracted Guest Profile (Masked ID Only)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)

                        ConfidenceFieldBlock(
                            assessment = draft.fieldAssessments["fullName"],
                            isReviewed = "fullName" in reviewedFieldKeys,
                            onToggleReviewed = { toggleReviewed("fullName", it) }
                        ) {
                            OutlinedTextField(
                                value = draft.fullName,
                                onValueChange = {
                                    draft = draft.copy(fullName = it)
                                    markReviewed("fullName")
                                },
                                label = { Text("Full Legal Name *") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("smartscan_name_input")
                            )
                        }

                        ConfidenceFieldBlock(
                            assessment = draft.fieldAssessments["maskedDocumentNumber"],
                            isReviewed = "maskedDocumentNumber" in reviewedFieldKeys,
                            onToggleReviewed = { toggleReviewed("maskedDocumentNumber", it) }
                        ) {
                            OutlinedTextField(
                                value = draft.maskedDocumentNumber,
                                onValueChange = {
                                    val masked = if (draft.documentType == IdDocumentType.AADHAAR && it.filter { c -> c.isDigit() }.length == 12) {
                                        SmartScanIdParser.maskDocumentNumber(it, IdDocumentType.AADHAAR)
                                    } else it
                                    draft = draft.copy(
                                        maskedDocumentNumber = masked,
                                        documentSuffix = masked.filter { c -> c.isLetterOrDigit() }.takeLast(4).uppercase()
                                    )
                                    markReviewed("maskedDocumentNumber")
                                },
                                label = { Text("Masked ID Number (${draft.documentType.shortCode})") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("smartscan_id_input")
                            )
                        }

                        ConfidenceFieldBlock(
                            assessment = draft.fieldAssessments["dobIso"],
                            isReviewed = "dobIso" in reviewedFieldKeys,
                            onToggleReviewed = { toggleReviewed("dobIso", it) }
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedTextField(
                                    value = draft.dobIso,
                                    onValueChange = {
                                        draft = draft.copy(dobIso = it)
                                        markReviewed("dobIso")
                                    },
                                    label = { Text("DOB (YYYY-MM-DD)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f).testTag("smartscan_dob_input")
                                )
                                OutlinedTextField(
                                    value = draft.documentExpiryIso,
                                    onValueChange = { draft = draft.copy(documentExpiryIso = it) },
                                    label = { Text("Expiry (Optional)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        ConfidenceFieldBlock(
                            assessment = draft.fieldAssessments["address"],
                            isReviewed = "address" in reviewedFieldKeys,
                            onToggleReviewed = { toggleReviewed("address", it) }
                        ) {
                            OutlinedTextField(
                                value = draft.address,
                                onValueChange = {
                                    draft = draft.copy(address = it)
                                    markReviewed("address")
                                },
                                label = { Text("Address (From ID Back / Optional)") },
                                maxLines = 2,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = draft.nationality,
                                onValueChange = { draft = draft.copy(nationality = it) },
                                label = { Text("Nationality") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                OutlinedTextField(
                                    value = draft.postalCode,
                                    onValueChange = {
                                        val clean = it.filter { c -> c.isDigit() }.take(6)
                                        draft = draft.copy(postalCode = clean)
                                        markReviewed("postalCode")
                                    },
                                    label = { Text("Postal PIN") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("smartscan_pin_input")
                                )
                            }
                        }
                        draft.fieldAssessments["postalCode"]?.takeIf { it.requiresReview }?.let { pinAssess ->
                            ReviewAckRow(
                                assessment = pinAssess,
                                isReviewed = "postalCode" in reviewedFieldKeys,
                                onToggleReviewed = { toggleReviewed("postalCode", it) }
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = phone,
                                onValueChange = { phone = it },
                                label = { Text("Mobile Number") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = email,
                                onValueChange = { email = it },
                                label = { Text("Email (Optional)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        // Duplicate Guest Detection
                        if (duplicateMatches.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(Icons.Rounded.PersonSearch, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Text("Possible Existing Guest Profile", style = MaterialTheme.typography.labelLarge)
                                    }
                                    duplicateMatches.take(3).forEach { m ->
                                        val isChosen = selectedExistingGuest?.id == m.guest.id
                                        FilterChip(
                                            selected = isChosen,
                                            onClick = { selectedExistingGuest = if (isChosen) null else m.guest },
                                            label = { Text("Use ${m.guest.fullName} · ${m.matchReason}") }
                                        )
                                    }
                                }
                            }
                        }

                        // Smart Reservation Match OR Walk-in Room Selection
                        Text("Reservation & Room Allocation", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        if (reservationMatches.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("Matching Reservation(s) Found", style = MaterialTheme.typography.labelLarge)
                                    reservationMatches.forEach { m ->
                                        val isChosen = selectedReservation?.id == m.reservation.id
                                        FilterChip(
                                            selected = isChosen,
                                            onClick = {
                                                selectedReservation = if (isChosen) null else m.reservation
                                            },
                                            label = { Text("${m.reservation.reference} · Rm ${m.reservation.roomNumber} · ${m.reservation.guestName}") }
                                        )
                                    }
                                }
                            }
                        }

                        if (selectedReservation == null) {
                            Text(
                                text = "Walk-in Room Allocation (${availableRooms.size} available)",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.horizontalScroll(rememberScrollState())
                            ) {
                                availableRooms.forEach { rm ->
                                    FilterChip(
                                        selected = selectedWalkInRoom?.id == rm.id,
                                        onClick = { selectedWalkInRoom = rm },
                                        label = { Text("Rm ${rm.number} · ${rm.roomType} · ${formatInr(rm.nightlyRate)}") }
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = nightsInput,
                                    onValueChange = { nightsInput = it.filter { c -> c.isDigit() }.take(2) },
                                    label = { Text("Nights") },
                                    singleLine = true,
                                    modifier = Modifier.width(100.dp)
                                )
                                selectedWalkInRoom?.let { rm ->
                                    val n = nightsInput.toIntOrNull()?.coerceAtLeast(1) ?: 1
                                    val gst = calculateHospitalityGst(rm.nightlyRate, n)
                                    Column {
                                        Text("${formatInr(gst.totalWithTax)} incl. ${gst.taxRatePercent}% GST", style = MaterialTheme.typography.labelLarge)
                                        Text("${todayIso()} → ${dayOffsetIso(n.toLong())}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }

                        // Privacy & Consent Notice (UIDAI safe & Aadhaar optional)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Rounded.Security, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                    Text("Privacy Notice · Format Check Only", style = MaterialTheme.typography.labelLarge)
                                }
                                Text(
                                    "Aadhaar is optional — Passport, Driving Licence, Voter ID, PAN, Visa, or other Govt IDs are accepted. Raw scan images stay in RAM and are discarded immediately. Only the masked ID number is stored. OCR/QR/checksum checks validate format consistency only — not government identity authentication.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .clickable { consentChecked = !consentChecked }
                                ) {
                                    Checkbox(checked = consentChecked, onCheckedChange = { consentChecked = it })
                                    Text(
                                        "Guest notice provided & details verified by receptionist",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }

                    // Bottom Action Bar
                    val allChecksSatisfied = unreviewedRequiredFields.isEmpty()
                    val canComplete = draft.fullName.trim().length >= 2 &&
                        consentChecked &&
                        allChecksSatisfied &&
                        (selectedReservation != null || selectedWalkInRoom != null)

                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (!allChecksSatisfied) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.ErrorOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Review or edit ${unreviewedRequiredFields.size} flagged field(s) below ${ScannedGuestDraft.AUTO_ACCEPT_THRESHOLD_PCT}% confidence to continue.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                            Button(
                                onClick = {
                                    val n = nightsInput.toIntOrNull()?.coerceIn(1, 30) ?: 1
                                    onCompleteCheckIn(
                                        draft,
                                        phone.trim(),
                                        email.trim(),
                                        selectedExistingGuest,
                                        selectedReservation,
                                        if (selectedReservation == null) selectedWalkInRoom else null,
                                        n,
                                        2,
                                        consentChecked
                                    )
                                },
                                enabled = canComplete,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("smartscan_complete_checkin_button")
                            ) {
                                Icon(
                                    imageVector = if (selectedReservation != null) Icons.Rounded.CheckCircle else Icons.Rounded.Badge,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(if (selectedReservation != null) "Check In Matched Booking" else "Complete Walk-in Check-in")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdaptiveSummaryBanner(
    draft: ScannedGuestDraft,
    unreviewedCount: Int
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth().testTag("smartscan_summary_banner")
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(
                        imageVector = if (draft.qrDetected) Icons.Rounded.QrCodeScanner else Icons.Rounded.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = draft.ocrEngineLabel,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                StatusPill(
                    text = when {
                        draft.routeDecision == AdaptiveRouteDecision.REQUEST_RECAPTURE -> "Retake Recommended"
                        unreviewedCount == 0 -> "All Verified"
                        else -> "$unreviewedCount Review"
                    },
                    tone = when {
                        draft.routeDecision == AdaptiveRouteDecision.REQUEST_RECAPTURE -> PillTone.CORAL
                        unreviewedCount == 0 -> PillTone.EMERALD
                        else -> PillTone.AMBER
                    }
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                StatusPill("${ScannedGuestDraft.AUTO_ACCEPT_THRESHOLD_PCT}% Auto-Accept Gate", PillTone.NEUTRAL)
                if (draft.dualPassUsed) StatusPill("Pass 2 Enhanced Ran", PillTone.GOLD)
                if (draft.qrDetected) StatusPill("QR Detected", PillTone.EMERALD)
                if (draft.correctedFieldKeys.isNotEmpty()) StatusPill("${draft.correctedFieldKeys.size} Code Normalized", PillTone.AMBER)
            }
        }
    }
}

@Composable
private fun CrossValidationStrip(checks: List<CrossValidationCheck>) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth().testTag("smartscan_cross_validation_strip")
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Cross-Validation Checks", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            checks.forEach { chk ->
                val tone = when (chk.passed) {
                    true -> PillTone.EMERALD
                    false -> PillTone.CORAL
                    null -> PillTone.NEUTRAL
                }
                val badge = when (chk.passed) {
                    true -> "PASS"
                    false -> "CHECK"
                    null -> "INFO"
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusPill(badge, tone)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(chk.label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        Text(chk.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun ConfidenceFieldBlock(
    assessment: FieldAssessment?,
    isReviewed: Boolean,
    onToggleReviewed: (Boolean) -> Unit,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        if (assessment != null) {
            val pillText = when {
                assessment.scorePct == 0 -> "Missing"
                assessment.autoAccepted -> "${assessment.scorePct}% · Auto"
                isReviewed -> "${assessment.scorePct}% · Reviewed"
                else -> "${assessment.scorePct}% · Review"
            }
            val pillTone = when {
                assessment.scorePct == 0 -> PillTone.CORAL
                assessment.autoAccepted -> PillTone.EMERALD
                isReviewed -> PillTone.GOLD
                else -> PillTone.AMBER
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = assessment.reason,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(6.dp))
                StatusPill(pillText, pillTone)
            }
        }
        content()
        if (assessment != null && assessment.requiresReview) {
            ReviewAckRow(
                assessment = assessment,
                isReviewed = isReviewed,
                onToggleReviewed = onToggleReviewed
            )
        }
    }
}

@Composable
private fun ReviewAckRow(
    assessment: FieldAssessment,
    isReviewed: Boolean,
    onToggleReviewed: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable { onToggleReviewed(!isReviewed) }
            .testTag("smartscan_review_checkbox_${assessment.fieldKey}")
    ) {
        Checkbox(checked = isReviewed, onCheckedChange = onToggleReviewed)
        Text(
            text = "Reviewed ${assessment.label} against physical ID",
            style = MaterialTheme.typography.bodySmall,
            color = if (isReviewed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
