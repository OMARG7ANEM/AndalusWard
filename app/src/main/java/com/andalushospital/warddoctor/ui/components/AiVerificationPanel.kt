package com.andalushospital.warddoctor.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.andalushospital.warddoctor.ai.AiExtractionResult
import com.andalushospital.warddoctor.ai.AiRoomUpdate
import com.andalushospital.warddoctor.ai.AiVitalDraft
import com.andalushospital.warddoctor.data.model.PatientFullChart
import com.andalushospital.warddoctor.domain.ObstetricCalculator
import com.andalushospital.warddoctor.ui.i18n.L10n
import com.andalushospital.warddoctor.ui.i18n.Text
import com.andalushospital.warddoctor.ui.theme.ClinicalPalette

/**
 * Ultra-Organized Mandatory Physician Confirmation Box ("حياة بني آدمين"):
 * Displays EVERY extracted patient detail cleanly grouped into numbered sections —
 * Identity & Doctors, Vitals (الفيتله), OB/GYN & Blood/Rh, History/Exam/Lines, OR/Surgery,
 * Paper Chart Flags, Medications (Drug/Once), Orders, Events, To-Do Tasks, and Edits/Stops.
 *
 * Every room, every section, and every individual item has its own checkbox + inline editable
 * Room #, Patient Name, and Attending Doctor so the doctor approves or rejects with 100% control!
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OrganizedAiConfirmationPanel(
    extraction: AiExtractionResult,
    activeFloorCharts: List<PatientFullChart>,
    doctors: List<com.andalushospital.warddoctor.data.entity.DoctorEntity> = emptyList(),
    savedConsultantSchedule: com.andalushospital.warddoctor.domain.SavedConsultantSchedule = com.andalushospital.warddoctor.domain.SavedConsultantSchedule(),
    chatTurns: List<com.andalushospital.warddoctor.ai.AiChatTurn> = emptyList(),
    isRefiningOrAuditing: Boolean = false,
    onAudit120: ((AiExtractionResult) -> Unit)? = null,
    onSendChatRefinement: ((String, AiExtractionResult) -> Unit)? = null,
    onToast: ((String) -> Unit)? = null,
    onConfirmApply: (List<AiRoomUpdate>) -> Unit,
    onDiscard: () -> Unit
) {
    val ar = L10n.isArabic
    val haptic = LocalHapticFeedback.current
    val editableUpdates = remember(extraction) { mutableStateListOf(*extraction.roomUpdates.toTypedArray()) }
    val initialPaperResidents = remember(extraction) { extraction.roomUpdates.map { it.residentDoctor } }
    val selectedRoomFlags = remember(extraction) { mutableStateListOf(*Array(extraction.roomUpdates.size) { true }) }

    // Granular per-section & per-item approval flags: key = "r{roomIdx}_{section}_{itemIdx}" -> Boolean
    val itemChecks = remember(extraction) { mutableStateMapOf<String, Boolean>() }
    fun isChecked(key: String): Boolean = itemChecks[key] ?: true
    fun setChecked(key: String, value: Boolean) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        itemChecks[key] = value
    }

    var showTranscript by remember(extraction) { mutableStateOf(false) }
    val activeByRoom = remember(activeFloorCharts) { activeFloorCharts.associateBy { it.patient.roomNumber } }

    fun currentEditedExtraction(): AiExtractionResult = extraction.copy(roomUpdates = editableUpdates.toList())

    // Helper: prune an AiRoomUpdate to ONLY the sections & individual items the doctor approved!
    fun buildApprovedUpdate(roomIdx: Int, u: AiRoomUpdate): AiRoomUpdate {
        val keepIdentity = isChecked("r${roomIdx}_identity")
        val keepObGyn = isChecked("r${roomIdx}_obgyn")
        val keepHistoryLines = isChecked("r${roomIdx}_history")
        val keepOr = isChecked("r${roomIdx}_or")
        val keepPaper = isChecked("r${roomIdx}_paper")

        val approvedVitals = u.allVitals().filterIndexed { i, _ -> isChecked("r${roomIdx}_vital_$i") }
        val approvedMeds = u.medications.filterIndexed { i, _ -> isChecked("r${roomIdx}_med_$i") }
        val approvedOrders = u.orders.filterIndexed { i, _ -> isChecked("r${roomIdx}_ord_$i") }
        val approvedEvents = u.events.filterIndexed { i, _ -> isChecked("r${roomIdx}_ev_$i") }
        val approvedTasks = u.tasks.filterIndexed { i, _ -> isChecked("r${roomIdx}_task_$i") }
        val approvedStops = u.medicationsToStop.filterIndexed { i, _ -> isChecked("r${roomIdx}_stop_$i") }
        val approvedEdits = u.medicationEdits.filterIndexed { i, _ -> isChecked("r${roomIdx}_mededit_$i") }
        val approvedOrdUpdates = u.orderUpdates.filterIndexed { i, _ -> isChecked("r${roomIdx}_ordupd_$i") }
        val approvedCompleteTasks = u.completeTasksMatching.filterIndexed { i, _ -> isChecked("r${roomIdx}_done_$i") }

        return u.copy(
            patientName = if (keepIdentity) u.patientName else null,
            age = if (keepIdentity) u.age else null,
            gender = if (keepIdentity) u.gender else null,
            mrn = if (keepIdentity) u.mrn else null,
            specialty = if (keepIdentity) u.specialty else null,
            isPostIcu = if (keepIdentity) u.isPostIcu else null,
            attendingDoctor = if (keepIdentity) u.attendingDoctor else null,
            attendingDoctorPhone = if (keepIdentity) u.attendingDoctorPhone else null,
            residentDoctor = if (keepIdentity) u.residentDoctor else null,
            residentPhone = if (keepIdentity) u.residentPhone else null,
            diagnosis = if (keepIdentity) u.diagnosis else null,
            careStatus = if (keepIdentity) u.careStatus else null,
            acuity = if (keepIdentity) u.acuity else null,
            allergies = if (keepIdentity) u.allergies else null,
            comorbidities = if (keepIdentity) u.comorbidities else null,
            customTags = if (keepIdentity) u.customTags else null,
            isNpo = if (keepIdentity) u.isNpo else null,
            isIsolation = if (keepIdentity) u.isIsolation else null,
            isFallRisk = if (keepIdentity) u.isFallRisk else null,
            isOnAnticoagulant = if (keepIdentity) u.isOnAnticoagulant else null,
            admittedTime = if (keepIdentity) u.admittedTime else null,

            bloodGroupRh = if (keepObGyn) u.bloodGroupRh else null,
            lmpDateIso = if (keepObGyn) u.lmpDateIso else null,
            obstetricSummary = if (keepObGyn) u.obstetricSummary else null,
            obGravida = if (keepObGyn) u.obGravida else null,
            obNvdCount = if (keepObGyn) u.obNvdCount else null,
            obCsCount = if (keepObGyn) u.obCsCount else null,
            obAbortionCount = if (keepObGyn) u.obAbortionCount else null,
            obLiquorLeak = if (keepObGyn) u.obLiquorLeak else null,
            obVaginalBleeding = if (keepObGyn) u.obVaginalBleeding else null,
            obAbdominalPain = if (keepObGyn) u.obAbdominalPain else null,
            obFetalMovement = if (keepObGyn) u.obFetalMovement else null,
            obNotes = if (keepObGyn) u.obNotes else null,

            chiefComplaint = if (keepHistoryLines) u.chiefComplaint else null,
            historyNote = if (keepHistoryLines) u.historyNote else null,
            pastMedicalHistory = if (keepHistoryLines) u.pastMedicalHistory else null,
            pastSurgicalHistory = if (keepHistoryLines) u.pastSurgicalHistory else null,
            homeMedications = if (keepHistoryLines) u.homeMedications else null,
            examNote = if (keepHistoryLines) u.examNote else null,
            initialPlan = if (keepHistoryLines) u.initialPlan else null,
            ivAccess = if (keepHistoryLines) u.ivAccess else null,
            foleyCatheter = if (keepHistoryLines) u.foleyCatheter else null,
            linesDrainsNote = if (keepHistoryLines) u.linesDrainsNote else null,
            fluidBalanceNotes = if (keepHistoryLines) u.fluidBalanceNotes else null,

            isSurgicalCase = if (keepOr) u.isSurgicalCase else null,
            procedureName = if (keepOr) u.procedureName else null,
            surgeonName = if (keepOr) u.surgeonName else null,
            scheduledOrTime = if (keepOr) u.scheduledOrTime else null,
            anesthesiaType = if (keepOr) u.anesthesiaType else null,
            postOpSummary = if (keepOr) u.postOpSummary else null,
            sentToOrTime = if (keepOr) u.sentToOrTime else null,
            returnedFromOrTime = if (keepOr) u.returnedFromOrTime else null,

            admissionSheetWritten = if (keepPaper) u.admissionSheetWritten else null,
            consentSigned = if (keepPaper) u.consentSigned else null,
            initialDrugSheetWritten = if (keepPaper) u.initialDrugSheetWritten else null,
            vitalsChartUpdated = if (keepPaper) u.vitalsChartUpdated else null,
            postOpDrugSheetDone = if (keepPaper) u.postOpDrugSheetDone else null,
            dischargeSummaryReady = if (keepPaper) u.dischargeSummaryReady else null,

            vitals = null,
            vitalsList = approvedVitals,
            medications = approvedMeds,
            orders = approvedOrders,
            events = approvedEvents,
            tasks = approvedTasks,
            medicationsToStop = approvedStops,
            medicationEdits = approvedEdits,
            orderUpdates = approvedOrdUpdates,
            completeTasksMatching = approvedCompleteTasks
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 1. HEADER CONFIRMATION BANNER + 120% SELF-AUDIT SCORE + 1-TAP RE-VERIFY BUTTON
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            if (ar) "بوكس التأكيد قبل الحفظ — راجع ووافق" else "Confirmation Box — Review Before Saving",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            if (ar) "تقدر تعدّل أي خانة بسهولة، أو تضغط (راجع 120%) للتدقيق التلقائي، أو تكلم الموديل بالأسفل ليعدل لك فوراً!"
                            else "Edit any field freely, tap Re-Audit 120% for a deep double-check, or chat with AI below to refine!",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    extraction.selfAudit?.let { audit ->
                        val conf = audit.confidencePercent.coerceIn(0, 100)
                        ClinicalPill(
                            text = if (ar) "دقة $conf%" else "$conf% IQ",
                            containerColor = if (conf >= 90) ClinicalPalette.stableBg else ClinicalPalette.watchBg,
                            contentColor = if (conf >= 90) ClinicalPalette.stableFg else ClinicalPalette.watchFg
                        )
                    }
                }

                // Built-in Self-Audit Notes
                extraction.selfAudit?.let { audit ->
                    if (audit.verifiedSummaryAr.isNotBlank() || audit.correctionsMade.isNotEmpty() || audit.needsDoctorCheck.isNotEmpty()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                if (audit.verifiedSummaryAr.isNotBlank()) {
                                    Text(
                                        "🛡️ ${audit.verifiedSummaryAr}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = ClinicalPalette.stableFg
                                    )
                                }
                                audit.correctionsMade.forEach { fix ->
                                    Text("✓ $fix", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
                                }
                                audit.needsDoctorCheck.forEach { chk ->
                                    Text("⚠️ $chk", style = MaterialTheme.typography.labelSmall, color = ClinicalPalette.criticalFg, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }

                // Quick Count Summary Chips + 1-Tap "راجع بدقة 120%" Self-Audit Button
                val totalVitals = editableUpdates.sumOf { it.allVitals().size }
                val totalMeds = editableUpdates.sumOf { it.medications.size }
                val totalOrders = editableUpdates.sumOf { it.orders.size }
                val totalTasks = editableUpdates.sumOf { it.tasks.size }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ClinicalPill(
                        if (ar) "${editableUpdates.size} غرفة" else "${editableUpdates.size} Room(s)",
                        MaterialTheme.colorScheme.primary,
                        MaterialTheme.colorScheme.onPrimary
                    )
                    if (totalVitals > 0) ClinicalPill(if (ar) "🩺 $totalVitals علامات" else "🩺 $totalVitals Vitals", MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
                    if (totalMeds > 0) ClinicalPill(if (ar) "💊 $totalMeds أدوية" else "💊 $totalMeds Meds", MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
                    if (totalOrders > 0) ClinicalPill(if (ar) "🧪 $totalOrders طلبات" else "🧪 $totalOrders Orders", MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
                    if (totalTasks > 0) ClinicalPill(if (ar) "✅ $totalTasks مهام" else "✅ $totalTasks Tasks", MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
                }

                if (onAudit120 != null) {
                    androidx.compose.material3.FilledTonalButton(
                        enabled = !isRefiningOrAuditing,
                        onClick = { onAudit120(currentEditedExtraction()) },
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (isRefiningOrAuditing) {
                                if (ar) "جاري المراجعة والتدقيق 120%..." else "Auditing 120%..."
                            } else {
                                if (ar) "🔍 راجع النتيجة مع الموديل بدقة 120% (Self-Audit)" else "🔍 Re-Audit 120% Against Original Sheet"
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // 1.5. INTERACTIVE CONSULT CALL LADDER + EXACT WHATSAPP GROUP COMPOSER (auto-shown whenever a Consult is detected!)
        val detectedConsultDraft = remember(extraction, editableUpdates.toList(), activeByRoom) {
            val explicit = extraction.consultRequest?.takeIf { it.hasContent }
            if (explicit != null) {
                val roomNum = explicit.roomNumber ?: editableUpdates.firstOrNull()?.roomNumber
                val chartMatch = roomNum?.let { activeByRoom[it] }
                explicit.copy(
                    roomNumber = roomNum,
                    patientName = explicit.patientName.ifBlank {
                        editableUpdates.firstOrNull()?.patientName.orEmpty().ifBlank { chartMatch?.patient?.fullName.orEmpty() }
                    },
                    attendingDoctor = explicit.attendingDoctor.ifBlank {
                        editableUpdates.firstOrNull()?.attendingDoctor.orEmpty().ifBlank { chartMatch?.patient?.attendingDoctorName.orEmpty() }
                    },
                    patientSpecialty = explicit.patientSpecialty.ifBlank {
                        editableUpdates.firstOrNull()?.specialty.orEmpty().ifBlank { chartMatch?.displaySpecialty.orEmpty() }
                    }
                )
            } else {
                // Auto-synthesize if any room has a CONSULT order!
                val pair = editableUpdates.firstNotNullOfOrNull { rm ->
                    val ord = rm.orders.firstOrNull { it.category.equals("CONSULT", ignoreCase = true) }
                    if (ord != null) rm to ord else null
                }
                if (pair != null) {
                    val (rm, ord) = pair
                    val chartMatch = rm.roomNumber?.let { activeByRoom[it] }
                    com.andalushospital.warddoctor.ai.AiConsultRequestDraft(
                        consultSpecialty = ord.title.removePrefix("عرض ").trim(),
                        roomNumber = rm.roomNumber,
                        patientName = rm.patientName.orEmpty().ifBlank { chartMatch?.patient?.fullName.orEmpty() },
                        attendingDoctor = rm.attendingDoctor.orEmpty().ifBlank { chartMatch?.patient?.attendingDoctorName.orEmpty() },
                        patientSpecialty = rm.specialty.orEmpty().ifBlank { chartMatch?.displaySpecialty.orEmpty() },
                        reasonOrProcedure = ord.details
                    )
                } else null
            }
        }

        if (detectedConsultDraft != null) {
            ConsultEscalationWorkflowCard(
                initialDraft = detectedConsultDraft,
                savedConsultantSchedule = savedConsultantSchedule,
                doctors = doctors,
                onToast = { onToast?.invoke(it) },
                onConsultUpdated = { contactedDoc, reply, _ ->
                    // Automatically sync responding consultant back into the matching room's CONSULT order!
                    if (contactedDoc.isNotBlank()) {
                        val rmIdx = editableUpdates.indexOfFirst { it.roomNumber == detectedConsultDraft.roomNumber }
                            .takeIf { it >= 0 } ?: 0
                        if (rmIdx in editableUpdates.indices) {
                            val rm = editableUpdates[rmIdx]
                            val ordIdx = rm.orders.indexOfFirst { it.category.equals("CONSULT", ignoreCase = true) }
                            if (ordIdx >= 0) {
                                val updatedOrders = rm.orders.toMutableList()
                                val orig = updatedOrders[ordIdx]
                                val detailsCombined = listOfNotNull(
                                    "تم التواصل مع $contactedDoc",
                                    reply.takeIf { it.isNotBlank() }
                                ).joinToString(" — ")
                                updatedOrders[ordIdx] = orig.copy(details = detailsCombined)
                                editableUpdates[rmIdx] = rm.copy(orders = updatedOrders)
                            }
                        }
                    }
                }
            )
        }

        // 2. COLLAPSIBLE VERBATIM TRANSCRIPT / OCR READBACK (compact by default so organized cards sit above the fold!)
        if (extraction.transcriptOrOcrSummary.isNotBlank()) {
            Surface(
                onClick = { showTranscript = !showTranscript },
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            if (extraction.sourceMode == "VOICE_DICTATION" || extraction.sourceMode == "VOICE_CONSULT") {
                                if (ar) "🎙 نص التفريغ الصوتي الأصلي" else "🎙 Verbatim Voice Transcript"
                            } else {
                                if (ar) "📄 القراءة الحرفية للورقة" else "📄 Verbatim Paper Readback"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Icon(
                            if (showTranscript) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    AnimatedVisibility(visible = showTranscript) {
                        Text(extraction.transcriptOrOcrSummary, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        // 3. GLOBAL WARNINGS
        if (extraction.globalWarnings.isNotEmpty()) {
            Surface(
                color = ClinicalPalette.criticalBg,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        if (ar) "⚠️ تنبيهات هامة تحتاج مراجعتك:" else "⚠️ Handwriting / Audio Alerts:",
                        style = MaterialTheme.typography.labelLarge,
                        color = ClinicalPalette.criticalFg,
                        fontWeight = FontWeight.Bold
                    )
                    extraction.globalWarnings.forEach { w ->
                        Text("• $w", style = MaterialTheme.typography.bodySmall, color = ClinicalPalette.criticalFg)
                    }
                }
            }
        }

        if (editableUpdates.isEmpty() && detectedConsultDraft == null) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    if (ar) "لم يتم استخراج بيانات غرف من هذه الصورة أو التسجيل. راجع النص الأصلي أعلاه أو اطلب من الموديل في المحادثة بالأسفل."
                    else "No structured room updates were extracted. Check the transcript above or use the refinement chat below.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(14.dp)
                )
            }
        }

        // 4. ORGANIZED PER-ROOM CONFIRMATION CARDS
        editableUpdates.forEachIndexed { idx, update ->
            val roomChecked = selectedRoomFlags.getOrElse(idx) { true }
            val matchedChart = update.roomNumber?.let { activeByRoom[it] }
            val needsCheck = update.needsVerification
            val initialPaperResident = initialPaperResidents.getOrNull(idx)

            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (roomChecked) MaterialTheme.colorScheme.surfaceContainerLowest
                    else MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.5f)
                ),
                border = BorderStroke(
                    if (needsCheck) 1.6.dp else 1.dp,
                    if (needsCheck) ClinicalPalette.criticalFg else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // ROOM HEADER BAR + EDITABLE ROOM NUMBER
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Checkbox(
                            checked = roomChecked,
                            onCheckedChange = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (idx < selectedRoomFlags.size) selectedRoomFlags[idx] = it
                            }
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = if (ar) "غرفة ${update.roomNumber ?: "؟؟؟"}" else "Room ${update.roomNumber ?: "???"}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                ClinicalPill(
                                    text = if (matchedChart != null) {
                                        if (ar) "تحديث: ${matchedChart.patient.fullName}" else "MATCHED: ${matchedChart.patient.fullName}"
                                    } else {
                                        if (ar) "دخول جديد ✨" else "NEW ADMISSION ✨"
                                    },
                                    containerColor = if (matchedChart != null) ClinicalPalette.stableBg else MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = if (matchedChart != null) ClinicalPalette.stableFg else MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                            if (needsCheck) {
                                Text(
                                    update.warningNote ?: (if (ar) "⚠️ راجع البنود المعلّمة بالأحمر قبل الموافقة" else "⚠️ Verify flagged details below before saving"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ClinicalPalette.criticalFg,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        OutlinedTextField(
                            value = update.roomNumber?.toString() ?: "",
                            onValueChange = { raw ->
                                val num = raw.filter { it.isDigit() }.take(4).toIntOrNull()
                                editableUpdates[idx] = update.copy(roomNumber = num)
                            },
                            label = { Text(if (ar) "غرفة" else "Room") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.width(82.dp)
                        )
                    }

                    if (roomChecked) {
                        // ===== EXISTING ROOM DIFF COMPARISON (BEFORE → AFTER) =====
                        if (matchedChart != null) {
                            ExistingRoomComparisonCard(
                                existing = matchedChart,
                                incoming = update,
                                overwriteExisting = update.overwriteExistingFields,
                                onToggleOverwrite = { ov ->
                                    editableUpdates[idx] = update.copy(overwriteExistingFields = ov)
                                }
                            )
                        }

                        // ===== SECTION 1: 👤 PATIENT IDENTITY, ATTENDING DOCTOR, SMART RESIDENT CHOICE & STATUS =====
                        if (update.hasIdentityOrStatusData || matchedChart == null) {
                            var editExtraIdentity by remember(idx) { mutableStateOf(false) }
                            val resolvedSpecialty = remember(update.specialty, matchedChart) {
                                com.andalushospital.warddoctor.data.model.Specialty.fromFlexible(
                                    update.specialty?.takeIf { it.isNotBlank() }
                                        ?: matchedChart?.patient?.specialty?.label.orEmpty()
                                )
                            }
                            ConfirmSectionCard(
                                title = if (ar) "👤 بيانات المريض والاستشاري والنائب" else "👤 Patient Identity, Consultant & Resident",
                                checked = isChecked("r${idx}_identity"),
                                onCheckedChange = { setChecked("r${idx}_identity", it) },
                                accentColor = MaterialTheme.colorScheme.primary
                            ) {
                                if (!update.patientName.isNullOrBlank() || matchedChart == null) {
                                    OutlinedTextField(
                                        value = update.patientName.orEmpty(),
                                        onValueChange = { editableUpdates[idx] = update.copy(patientName = it) },
                                        label = { Text(if (ar) "اسم المريض" else "Patient Name") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                // Smart Doctor Select Fields (Consultant + Resident with Today's On-Call Resident vs Paper Signature chips!)
                                ClinicalDoctorSelectField(
                                    label = if (ar) "الاستشاري / الطبيب المعالج (الحالة تبعه)" else "Attending / Consultant",
                                    value = update.attendingDoctor.orEmpty(),
                                    onValueChange = { editableUpdates[idx] = update.copy(attendingDoctor = it.ifBlank { null }) },
                                    doctors = doctors,
                                    role = com.andalushospital.warddoctor.data.model.DoctorRole.CONSULTANT,
                                    specialty = resolvedSpecialty,
                                    onSelectDoctorWithPhone = { name, phone ->
                                        editableUpdates[idx] = update.copy(
                                            attendingDoctor = name,
                                            attendingDoctorPhone = phone.ifBlank { update.attendingDoctorPhone }
                                        )
                                    }
                                )
                                ClinicalDoctorSelectField(
                                    label = if (ar) "النائب (اختر نائب اليوم أو الممضي بالورقة)" else "Resident (Today's On-Call or Paper-Signed)",
                                    value = update.residentDoctor.orEmpty(),
                                    onValueChange = { editableUpdates[idx] = update.copy(residentDoctor = it.ifBlank { null }) },
                                    doctors = doctors,
                                    role = com.andalushospital.warddoctor.data.model.DoctorRole.RESIDENT,
                                    specialty = resolvedSpecialty,
                                    diagnosis = update.diagnosis.orEmpty().ifBlank { matchedChart?.patient?.primaryDiagnosis.orEmpty() },
                                    paperSignedResidentName = initialPaperResident,
                                    onSelectDoctorWithPhone = { name, phone ->
                                        editableUpdates[idx] = update.copy(
                                            residentDoctor = name,
                                            residentPhone = phone.ifBlank { update.residentPhone }
                                        )
                                    }
                                )
                                if (!update.attendingDoctor.isNullOrBlank() || !update.residentDoctor.isNullOrBlank()) {
                                    TextButton(
                                        onClick = {
                                            editableUpdates[idx] = update.copy(
                                                attendingDoctor = update.residentDoctor,
                                                attendingDoctorPhone = update.residentPhone,
                                                residentDoctor = update.attendingDoctor,
                                                residentPhone = update.attendingDoctorPhone
                                            )
                                        },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            if (ar) "⇄ تبديل الاستشاري ↔ النائب" else "⇄ Swap Consultant ↔ Resident",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                if (!update.diagnosis.isNullOrBlank() || matchedChart == null) {
                                    OutlinedTextField(
                                        value = update.diagnosis.orEmpty(),
                                        onValueChange = { editableUpdates[idx] = update.copy(diagnosis = it) },
                                        label = { Text(if (ar) "التشخيص الرئيسي" else "Primary Diagnosis") },
                                        maxLines = 3,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                                // Toggleable full inline editing for Age, MRN, Specialty, Allergies, Comorbidities & Flags
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    TextButton(
                                        onClick = { editExtraIdentity = !editExtraIdentity },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            if (editExtraIdentity) (if (ar) "إخفاء التعديل التفصيلي" else "Done Editing")
                                            else (if (ar) "تعديل السن / التخصص / الحساسية" else "Edit Age / Spec / Flags"),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                if (editExtraIdentity) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                        OutlinedTextField(
                                            value = update.age?.takeIf { it > 0 }?.toString().orEmpty(),
                                            onValueChange = { raw ->
                                                editableUpdates[idx] = update.copy(age = raw.filter { it.isDigit() }.take(3).toIntOrNull())
                                            },
                                            label = { Text(if (ar) "السن" else "Age") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            singleLine = true,
                                            modifier = Modifier.weight(0.7f)
                                        )
                                        OutlinedTextField(
                                            value = update.mrn.orEmpty(),
                                            onValueChange = { editableUpdates[idx] = update.copy(mrn = it.ifBlank { null }) },
                                            label = { Text("MRN") },
                                            singleLine = true,
                                            modifier = Modifier.weight(1.3f)
                                        )
                                    }
                                    OutlinedTextField(
                                        value = update.specialty.orEmpty(),
                                        onValueChange = { editableUpdates[idx] = update.copy(specialty = it.ifBlank { null }) },
                                        label = { Text(if (ar) "التخصص" else "Specialty") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = update.allergies.orEmpty(),
                                        onValueChange = { editableUpdates[idx] = update.copy(allergies = it.ifBlank { null }) },
                                        label = { Text(if (ar) "الحساسية" else "Allergies") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = update.comorbidities.orEmpty(),
                                        onValueChange = { editableUpdates[idx] = update.copy(comorbidities = it.ifBlank { null }) },
                                        label = { Text(if (ar) "الأمراض المزمنة" else "Comorbidities") },
                                        maxLines = 2,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        FilterChip(
                                            selected = update.isNpo == true,
                                            onClick = { editableUpdates[idx] = update.copy(isNpo = if (update.isNpo == true) false else true) },
                                            label = { Text("NPO") }
                                        )
                                        FilterChip(
                                            selected = update.isPostIcu == true,
                                            onClick = { editableUpdates[idx] = update.copy(isPostIcu = !(update.isPostIcu == true)) },
                                            label = { Text("Post-ICU") }
                                        )
                                        FilterChip(
                                            selected = update.isOnAnticoagulant == true,
                                            onClick = { editableUpdates[idx] = update.copy(isOnAnticoagulant = !(update.isOnAnticoagulant == true)) },
                                            label = { Text(if (ar) "سيولة" else "Anticoag") }
                                        )
                                        FilterChip(
                                            selected = update.isIsolation == true,
                                            onClick = { editableUpdates[idx] = update.copy(isIsolation = !(update.isIsolation == true)) },
                                            label = { Text(if (ar) "عزل" else "Isolation") }
                                        )
                                    }
                                } else {
                                    // Clean structured key-value rows for remaining identity/status details
                                    KeyValueDetailRow(if (ar) "السن والنوع" else "Age / Sex", listOfNotNull(update.age?.takeIf { it > 0 }?.let { "$it ${if (ar) "سنة" else "y"}" }, update.gender).joinToString(" • "))
                                    KeyValueDetailRow(if (ar) "رقم الملف (MRN)" else "MRN", update.mrn)
                                    KeyValueDetailRow(if (ar) "التخصص" else "Specialty", update.specialty)
                                    KeyValueDetailRow(if (ar) "تليفون الاستشاري" else "Consultant Phone", update.attendingDoctorPhone)
                                    KeyValueDetailRow(if (ar) "تليفون النائب" else "Resident Phone", update.residentPhone)
                                    KeyValueDetailRow(if (ar) "الحالة / الخطورة" else "Status / Acuity", listOfNotNull(update.careStatus, update.acuity, update.admittedTime?.let { "${if (ar) "دخول" else "Adm"} @$it" }).joinToString(" • "))
                                    KeyValueDetailRow(if (ar) "الحساسية ⚠️" else "Allergies ⚠️", update.allergies, isAlert = true)
                                    KeyValueDetailRow(if (ar) "الأمراض المزمنة" else "Comorbidities", update.comorbidities)
                                    KeyValueDetailRow(if (ar) "علامات إضافية" else "Tags", update.customTags)

                                    val flagLabels = buildList {
                                        if (update.isPostIcu == true) add(if (ar) "بعد العناية (Post-ICU)" else "Post-ICU")
                                        if (update.isNpo == true) add(if (ar) "صائم (NPO)" else "NPO")
                                        if (update.isNpo == false) add(if (ar) "مسموح بالأكل (Not NPO)" else "Not NPO")
                                        if (update.isOnAnticoagulant == true) add(if (ar) "على مضاد تجلط" else "Anticoagulant")
                                        if (update.isIsolation == true) add(if (ar) "عزل (Isolation)" else "Isolation")
                                        if (update.isFallRisk == true) add(if (ar) "خطر سقوط" else "Fall Risk")
                                    }
                                    if (flagLabels.isNotEmpty()) {
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            flagLabels.forEach { flag ->
                                                ClinicalPill(flag, ClinicalPalette.watchBg, ClinicalPalette.watchFg)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // ===== SECTION 2: 🩺 VITALS (الفيتله — supports editing every reading!) =====
                        val vitalsEntries = update.allVitals()
                        if (vitalsEntries.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                SectionMiniHeader(if (ar) "🩺 العلامات الحيوية (الفيتله) (${vitalsEntries.size})" else "🩺 Vital Signs (${vitalsEntries.size})")
                                vitalsEntries.forEachIndexed { vIdx, v ->
                                    val vChecked = isChecked("r${idx}_vital_$vIdx")
                                    VitalsConfirmTile(
                                        vital = v,
                                        checked = vChecked,
                                        onCheckedChange = { setChecked("r${idx}_vital_$vIdx", it) },
                                        onUpdateVital = { editedVital ->
                                            val list = update.allVitals().toMutableList()
                                            if (vIdx < list.size) {
                                                list[vIdx] = editedVital
                                                editableUpdates[idx] = update.copy(
                                                    vitals = list.firstOrNull(),
                                                    vitalsList = list.drop(1)
                                                )
                                            }
                                        }
                                    )
                                }
                            }
                        }

                        // ===== SECTION 3: 🤰 BLOOD GROUP / Rh & OB/GYN =====
                        if (update.hasObGynOrBloodData) {
                            val isRhNeg = update.bloodGroupRh?.contains("-") == true
                            ConfirmSectionCard(
                                title = if (ar) "🤰 فصيلة الدم و Rh والنساء والولادة" else "🤰 Blood Group / Rh & OB/GYN",
                                checked = isChecked("r${idx}_obgyn"),
                                onCheckedChange = { setChecked("r${idx}_obgyn", it) },
                                accentColor = if (isRhNeg) ClinicalPalette.criticalFg else MaterialTheme.colorScheme.tertiary
                            ) {
                                update.bloodGroupRh?.takeIf { it.isNotBlank() }?.let { rh ->
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        ClinicalPill(
                                            text = if (isRhNeg) "⚠️ Rh NEGATIVE ($rh) • Anti-D" else "🩸 ${if (ar) "فصيلة الدم" else "Blood"}: $rh",
                                            containerColor = if (isRhNeg) ClinicalPalette.criticalBg else ClinicalPalette.stableBg,
                                            contentColor = if (isRhNeg) ClinicalPalette.criticalFg else ClinicalPalette.stableFg
                                        )
                                    }
                                }
                                val obNums = listOfNotNull(
                                    update.obstetricSummary?.takeIf { it.isNotBlank() },
                                    if ((update.obGravida ?: 0) > 0 || (update.obNvdCount ?: 0) > 0 || (update.obCsCount ?: 0) > 0) {
                                        "G${update.obGravida ?: 0} • NVD:${update.obNvdCount ?: 0} • C/S:${update.obCsCount ?: 0} • Ab:${update.obAbortionCount ?: 0}"
                                    } else null
                                ).distinct().joinToString(" • ")
                                KeyValueDetailRow(if (ar) "التاريخ التوليدي" else "OB History", obNums)
                                update.lmpDateIso?.takeIf { it.isNotBlank() }?.let { rawLmp ->
                                    val calc = ObstetricCalculator.calculate(rawLmp)
                                    val lmpText = if (calc != null) {
                                        "$rawLmp → GA ${calc.weeks}w+${calc.days}d • EDD ${calc.eddFormatted}"
                                    } else rawLmp
                                    KeyValueDetailRow("LMP / GA / EDD", lmpText, highlight = true)
                                }
                                val obFlags = buildList {
                                    if (update.obLiquorLeak == true) add(if (ar) "نزول مياه (+)" else "Liquor Leak (+)")
                                    if (update.obVaginalBleeding == true) add(if (ar) "نزيف مهبلي (+)" else "Vaginal Bleeding (+)")
                                    if (update.obAbdominalPain == true) add(if (ar) "مغص / طلق (+)" else "Labor / Pain (+)")
                                    update.obFetalMovement?.takeIf { it.isNotBlank() }?.let { add("${if (ar) "حركة الجنين" else "Fetal Mvmt"}: $it") }
                                }
                                if (obFlags.isNotEmpty()) {
                                    KeyValueDetailRow(if (ar) "أعراض النساء" else "OB Symptoms", obFlags.joinToString(" • "), isAlert = update.obVaginalBleeding == true || update.obLiquorLeak == true)
                                }
                                KeyValueDetailRow(if (ar) "ملاحظات النساء" else "OB Notes", update.obNotes)
                            }
                        }

                        // ===== SECTION 4: 🏥 HISTORY, EXAM, LINES & DRAINS (EDITABLE!) =====
                        if (update.hasHistoryExamOrLinesData) {
                            var editLines by remember(idx) { mutableStateOf(false) }
                            ConfirmSectionCard(
                                title = if (ar) "🏥 التاريخ المرضي والفحص والوصلات" else "🏥 History, Exam, Lines & Drains",
                                checked = isChecked("r${idx}_history"),
                                onCheckedChange = { setChecked("r${idx}_history", it) },
                                accentColor = MaterialTheme.colorScheme.secondary
                            ) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    TextButton(
                                        onClick = { editLines = !editLines },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            if (editLines) (if (ar) "تم التعديل" else "Done") else (if (ar) "تعديل الوصلات والملاحظات" else "Edit Lines & Notes"),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                if (editLines) {
                                    OutlinedTextField(
                                        value = update.ivAccess.orEmpty(),
                                        onValueChange = { editableUpdates[idx] = update.copy(ivAccess = it.ifBlank { null }) },
                                        label = { Text(if (ar) "الكانيولا / الخط الوريدي" else "IV Access") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = update.foleyCatheter.orEmpty(),
                                        onValueChange = { editableUpdates[idx] = update.copy(foleyCatheter = it.ifBlank { null }) },
                                        label = { Text(if (ar) "القسطرة البولية (U.C)" else "Foley Catheter") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = update.linesDrainsNote.orEmpty(),
                                        onValueChange = { editableUpdates[idx] = update.copy(linesDrainsNote = it.ifBlank { null }) },
                                        label = { Text(if (ar) "الدرنقات والأنابيب (Ryle / CVC...)" else "Lines & Drains") },
                                        maxLines = 2,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = update.chiefComplaint.orEmpty(),
                                        onValueChange = { editableUpdates[idx] = update.copy(chiefComplaint = it.ifBlank { null }) },
                                        label = { Text(if (ar) "الشكوى الرئيسية" else "Chief Complaint") },
                                        maxLines = 2,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = update.examNote.orEmpty(),
                                        onValueChange = { editableUpdates[idx] = update.copy(examNote = it.ifBlank { null }) },
                                        label = { Text(if (ar) "الفحص الإكلينيكي" else "Physical Exam") },
                                        maxLines = 3,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = update.initialPlan.orEmpty(),
                                        onValueChange = { editableUpdates[idx] = update.copy(initialPlan = it.ifBlank { null }) },
                                        label = { Text(if (ar) "الخطة المبدئية" else "Initial Plan") },
                                        maxLines = 3,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                } else {
                                    KeyValueDetailRow(if (ar) "الشكوى الرئيسية (C/O)" else "Chief Complaint", update.chiefComplaint)
                                    KeyValueDetailRow(if (ar) "تاريخ المرض الحالي (HPI)" else "HPI", update.historyNote)
                                    KeyValueDetailRow(if (ar) "تاريخ مرضي سابق" else "Past Medical Hx", update.pastMedicalHistory)
                                    KeyValueDetailRow(if (ar) "عمليات سابقة" else "Past Surgical Hx", update.pastSurgicalHistory)
                                    KeyValueDetailRow(if (ar) "العلاج المنزلي" else "Home Medications", update.homeMedications)
                                    KeyValueDetailRow(if (ar) "الفحص الإكلينيكي (O/E)" else "Physical Exam", update.examNote)
                                    KeyValueDetailRow(if (ar) "الخطة المبدئية" else "Initial Plan", update.initialPlan)
                                    KeyValueDetailRow(if (ar) "الكانيولا / الخط الوريدي" else "IV Access", update.ivAccess)
                                    KeyValueDetailRow(if (ar) "القسطرة البولية (U.C)" else "Foley Catheter", update.foleyCatheter)
                                    KeyValueDetailRow(if (ar) "الدرنقات والأنابيب" else "Lines & Drains", update.linesDrainsNote)
                                    KeyValueDetailRow(if (ar) "توازن السوائل (I/O)" else "Fluid Balance", update.fluidBalanceNotes)
                                }
                            }
                        }

                        // ===== SECTION 5: 🔪 SURGICAL / OR / POST-OP =====
                        if (update.hasSurgicalOrData) {
                            ConfirmSectionCard(
                                title = if (ar) "🔪 ملف العمليات وما بعد العملية (OR)" else "🔪 Surgical / OR / Post-Op Pathway",
                                checked = isChecked("r${idx}_or"),
                                onCheckedChange = { setChecked("r${idx}_or", it) },
                                accentColor = MaterialTheme.colorScheme.tertiary
                            ) {
                                KeyValueDetailRow(if (ar) "اسم العملية" else "Procedure", update.procedureName, highlight = true)
                                KeyValueDetailRow(if (ar) "الجراح" else "Surgeon", update.surgeonName)
                                KeyValueDetailRow(if (ar) "التخدير" else "Anesthesia", update.anesthesiaType)
                                KeyValueDetailRow(
                                    if (ar) "توقيتات العمليات" else "OR Timestamps",
                                    listOfNotNull(
                                        update.scheduledOrTime?.let { "${if (ar) "الميعاد" else "Sched"} @$it" },
                                        update.sentToOrTime?.let { "${if (ar) "دخول" else "In"} @$it" },
                                        update.returnedFromOrTime?.let { "${if (ar) "خروج" else "Out"} @$it" }
                                    ).joinToString(" • ")
                                )
                                KeyValueDetailRow(if (ar) "ملخص ما بعد العملية" else "Post-Op Summary", update.postOpSummary)
                            }
                        }

                        // ===== SECTION 6: 📄 HOSPITAL PAPER CHART FLAGS =====
                        if (update.hasPaperFlagsData) {
                            ConfirmSectionCard(
                                title = if (ar) "📄 حالة ورق المستشفى" else "📄 Hospital Paper Chart Status",
                                checked = isChecked("r${idx}_paper"),
                                onCheckedChange = { setChecked("r${idx}_paper", it) },
                                accentColor = ClinicalPalette.watchFg
                            ) {
                                val paperItems = buildList {
                                    if (update.admissionSheetWritten == true) add(if (ar) "✓ ورقة الدخول مكتوبة" else "✓ Admission Sheet")
                                    if (update.consentSigned == true) add(if (ar) "✓ الإقرار موقع" else "✓ Consent Signed")
                                    if (update.initialDrugSheetWritten == true) add(if (ar) "✓ شيت الأدوية مكتوب" else "✓ Drug Sheet Written")
                                    if (update.vitalsChartUpdated == true) add(if (ar) "✓ ورقة العلامات محدثة" else "✓ Vitals Chart Updated")
                                    if (update.postOpDrugSheetDone == true) add(if (ar) "✓ شيت ما بعد العملية" else "✓ Post-Op Drug Sheet")
                                    if (update.dischargeSummaryReady == true) add(if (ar) "✓ ملخص الخروج جاهز" else "✓ Discharge Ready")
                                }
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    paperItems.forEach { ClinicalPill(it, ClinicalPalette.stableBg, ClinicalPalette.stableFg) }
                                }
                            }
                        }

                        // ===== SECTION 7: 💊 MEDICATIONS (CHECKBOX + FULL INLINE EDIT PER DRUG!) =====
                        if (update.medications.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                SectionMiniHeader(if (ar) "💊 الأدوية (${update.medications.size})" else "💊 Medications (${update.medications.size})")
                                update.medications.forEachIndexed { mIdx, m ->
                                    val mChecked = isChecked("r${idx}_med_$mIdx")
                                    val isOnce = m.sheetType.contains("ONCE", true)
                                    var editingMed by remember(idx, mIdx) { mutableStateOf(false) }

                                    fun updateMed(newMed: com.andalushospital.warddoctor.ai.AiMedicationDraft) {
                                        val list = update.medications.toMutableList()
                                        if (mIdx < list.size) {
                                            list[mIdx] = newMed
                                            editableUpdates[idx] = update.copy(medications = list)
                                        }
                                    }

                                    Surface(
                                        color = when {
                                            !mChecked -> MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.45f)
                                            m.needsVerification -> ClinicalPalette.criticalBg
                                            else -> MaterialTheme.colorScheme.surfaceContainerLow
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        border = if (m.needsVerification && mChecked) BorderStroke(1.dp, ClinicalPalette.criticalFg.copy(alpha = 0.5f)) else null,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)) {
                                            Row(verticalAlignment = Alignment.Top) {
                                                Checkbox(checked = mChecked, onCheckedChange = { setChecked("r${idx}_med_$mIdx", it) })
                                                Column(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .clickable { setChecked("r${idx}_med_$mIdx", !mChecked) }
                                                        .padding(top = 6.dp),
                                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                                ) {
                                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                        ClinicalPill(
                                                            if (isOnce) (if (ar) "ورقة Once" else "ONCE SHEET") else (if (ar) "ورقة الأدوية" else "DRUG SHEET"),
                                                            if (isOnce) ClinicalPalette.watchBg else MaterialTheme.colorScheme.primaryContainer,
                                                            if (isOnce) ClinicalPalette.watchFg else MaterialTheme.colorScheme.onPrimaryContainer
                                                        )
                                                        Text(
                                                            "${m.drugName} ${m.dose} ${m.route} ${m.frequency}" +
                                                                (m.givenTime?.let { " @$it" } ?: ""),
                                                            style = MaterialTheme.typography.bodySmall,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                    if (m.indication.isNotBlank() || m.orderedBy.isNotBlank()) {
                                                        Text(
                                                            listOfNotNull(
                                                                m.indication.takeIf { it.isNotBlank() },
                                                                m.orderedBy.takeIf { it.isNotBlank() }?.let { "Dr: $it" }
                                                            ).joinToString(" • "),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                    if (m.verbatimText.isNotBlank()) {
                                                        Text("\"${m.verbatimText}\"", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                    }
                                                    m.warningNote?.let {
                                                        Text("⚠️ $it", style = MaterialTheme.typography.labelSmall, color = ClinicalPalette.criticalFg, fontWeight = FontWeight.Bold)
                                                    }
                                                }
                                                IconButton(onClick = { editingMed = !editingMed }, modifier = Modifier.size(44.dp)) {
                                                    Icon(
                                                        if (editingMed) Icons.Default.CheckCircle else Icons.Default.Edit,
                                                        contentDescription = "Edit",
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                            AnimatedVisibility(visible = editingMed) {
                                                Column(
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                        FilterChip(
                                                            selected = !isOnce,
                                                            onClick = { updateMed(m.copy(sheetType = "DRUG_SHEET")) },
                                                            label = { Text(if (ar) "ورقة الأدوية" else "Drug Sheet") }
                                                        )
                                                        FilterChip(
                                                            selected = isOnce,
                                                            onClick = { updateMed(m.copy(sheetType = "ONCE_SHEET")) },
                                                            label = { Text(if (ar) "ورقة Once" else "Once Sheet") }
                                                        )
                                                    }
                                                    OutlinedTextField(
                                                        value = m.drugName,
                                                        onValueChange = { updateMed(m.copy(drugName = it)) },
                                                        label = { Text(if (ar) "اسم الدواء" else "Drug Name") },
                                                        singleLine = true,
                                                        modifier = Modifier.fillMaxWidth()
                                                    )
                                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                        OutlinedTextField(
                                                            value = m.dose,
                                                            onValueChange = { updateMed(m.copy(dose = it)) },
                                                            label = { Text(if (ar) "الجرعة" else "Dose") },
                                                            singleLine = true,
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                        OutlinedTextField(
                                                            value = m.route,
                                                            onValueChange = { updateMed(m.copy(route = it)) },
                                                            label = { Text(if (ar) "الطريقة" else "Route") },
                                                            singleLine = true,
                                                            modifier = Modifier.weight(0.8f)
                                                        )
                                                        OutlinedTextField(
                                                            value = m.frequency,
                                                            onValueChange = { updateMed(m.copy(frequency = it)) },
                                                            label = { Text(if (ar) "التكرار" else "Freq") },
                                                            singleLine = true,
                                                            modifier = Modifier.weight(0.9f)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // ===== SECTION 8: 🧪 CLINICAL ORDERS (CHECKBOX + FULL INLINE EDIT PER ORDER!) =====
                        if (update.orders.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                SectionMiniHeader(if (ar) "🧪 الطلبات (تحاليل / أشعة / دم / استشارات) (${update.orders.size})" else "🧪 Clinical Orders (${update.orders.size})")
                                update.orders.forEachIndexed { oIdx, o ->
                                    val oChecked = isChecked("r${idx}_ord_$oIdx")
                                    var editingOrder by remember(idx, oIdx) { mutableStateOf(false) }

                                    fun updateOrder(newOrd: com.andalushospital.warddoctor.ai.AiOrderDraft) {
                                        val list = update.orders.toMutableList()
                                        if (oIdx < list.size) {
                                            list[oIdx] = newOrd
                                            editableUpdates[idx] = update.copy(orders = list)
                                        }
                                    }

                                    val timeSpan = buildString {
                                        if (!o.startedTime.isNullOrBlank()) {
                                            append(" [${o.startedTime}")
                                            if (!o.endedTime.isNullOrBlank()) append(" → ${o.endedTime}")
                                            append("]")
                                        } else if (!o.orderedTime.isNullOrBlank()) {
                                            append(" @${o.orderedTime}")
                                        }
                                    }
                                    Surface(
                                        color = when {
                                            !oChecked -> MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.45f)
                                            o.needsVerification -> ClinicalPalette.criticalBg
                                            else -> MaterialTheme.colorScheme.surfaceContainerLow
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)) {
                                            Row(verticalAlignment = Alignment.Top) {
                                                Checkbox(checked = oChecked, onCheckedChange = { setChecked("r${idx}_ord_$oIdx", it) })
                                                Column(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .clickable { setChecked("r${idx}_ord_$oIdx", !oChecked) }
                                                        .padding(top = 6.dp),
                                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                                ) {
                                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                                        ClinicalPill(
                                                            o.category,
                                                            MaterialTheme.colorScheme.secondaryContainer,
                                                            MaterialTheme.colorScheme.onSecondaryContainer
                                                        )
                                                        if (o.urgency.equals("STAT", true) || o.urgency.equals("URGENT", true)) {
                                                            ClinicalPill(o.urgency, ClinicalPalette.criticalBg, ClinicalPalette.criticalFg)
                                                        }
                                                        Text("${o.title}$timeSpan", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                                                    }
                                                    if (o.details.isNotBlank()) {
                                                        Text(o.details, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                    }
                                                    if (o.resultSummary.isNotBlank()) {
                                                        Text("${if (ar) "النتيجة" else "Result"}: ${o.resultSummary}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                                                    }
                                                    o.warningNote?.let {
                                                        Text("⚠️ $it", style = MaterialTheme.typography.labelSmall, color = ClinicalPalette.criticalFg)
                                                    }
                                                }
                                                IconButton(onClick = { editingOrder = !editingOrder }, modifier = Modifier.size(44.dp)) {
                                                    Icon(
                                                        if (editingOrder) Icons.Default.CheckCircle else Icons.Default.Edit,
                                                        contentDescription = "Edit",
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                            AnimatedVisibility(visible = editingOrder) {
                                                Column(
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                        listOf("LAB", "RADIOLOGY", "BLOOD", "CONSULT").forEach { cat ->
                                                            FilterChip(
                                                                selected = o.category.equals(cat, true),
                                                                onClick = { updateOrder(o.copy(category = cat)) },
                                                                label = { Text(cat) }
                                                            )
                                                        }
                                                    }
                                                    OutlinedTextField(
                                                        value = o.title,
                                                        onValueChange = { updateOrder(o.copy(title = it)) },
                                                        label = { Text(if (ar) "اسم الطلب" else "Order Title") },
                                                        singleLine = true,
                                                        modifier = Modifier.fillMaxWidth()
                                                    )
                                                    OutlinedTextField(
                                                        value = o.details,
                                                        onValueChange = { updateOrder(o.copy(details = it)) },
                                                        label = { Text(if (ar) "تفاصيل إضافية" else "Details") },
                                                        maxLines = 2,
                                                        modifier = Modifier.fillMaxWidth()
                                                    )
                                                    OutlinedTextField(
                                                        value = o.resultSummary,
                                                        onValueChange = { updateOrder(o.copy(resultSummary = it)) },
                                                        label = { Text(if (ar) "النتيجة (إن وُجدت)" else "Result") },
                                                        singleLine = true,
                                                        modifier = Modifier.fillMaxWidth()
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // ===== SECTION 9: 📞 EVENTS & DOCTOR CONTACTS (EDITABLE!) =====
                        if (update.events.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                SectionMiniHeader(if (ar) "📞 الأحداث وتبليغات الأطباء (${update.events.size})" else "📞 Events & Doctor Calls (${update.events.size})")
                                update.events.forEachIndexed { eIdx, ev ->
                                    val eChecked = isChecked("r${idx}_ev_$eIdx")
                                    var editingEv by remember(idx, eIdx) { mutableStateOf(false) }

                                    fun updateEv(newEv: com.andalushospital.warddoctor.ai.AiEventDraft) {
                                        val list = update.events.toMutableList()
                                        if (eIdx < list.size) {
                                            list[eIdx] = newEv
                                            editableUpdates[idx] = update.copy(events = list)
                                        }
                                    }

                                    val t = buildString {
                                        if (!ev.eventTime.isNullOrBlank()) {
                                            append("[${ev.eventTime}")
                                            if (!ev.endTime.isNullOrBlank()) append("→${ev.endTime}")
                                            append("] ")
                                        }
                                    }
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Checkbox(checked = eChecked, onCheckedChange = { setChecked("r${idx}_ev_$eIdx", it) })
                                                Column(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .clickable { setChecked("r${idx}_ev_$eIdx", !eChecked) }
                                                ) {
                                                    Text("$t${ev.title}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                                                    val sub = listOfNotNull(
                                                        ev.contactedPerson.takeIf { it.isNotBlank() },
                                                        ev.doctorResponse.takeIf { it.isNotBlank() },
                                                        ev.details.takeIf { it.isNotBlank() }
                                                    ).joinToString(" — ")
                                                    if (sub.isNotBlank()) {
                                                        Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                    }
                                                }
                                                IconButton(onClick = { editingEv = !editingEv }, modifier = Modifier.size(44.dp)) {
                                                    Icon(
                                                        if (editingEv) Icons.Default.CheckCircle else Icons.Default.Edit,
                                                        contentDescription = "Edit",
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                            AnimatedVisibility(visible = editingEv) {
                                                Column(
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    OutlinedTextField(
                                                        value = ev.title,
                                                        onValueChange = { updateEv(ev.copy(title = it)) },
                                                        label = { Text(if (ar) "عنوان الحدث" else "Event Title") },
                                                        singleLine = true,
                                                        modifier = Modifier.fillMaxWidth()
                                                    )
                                                    OutlinedTextField(
                                                        value = ev.details,
                                                        onValueChange = { updateEv(ev.copy(details = it)) },
                                                        label = { Text(if (ar) "التفاصيل" else "Details") },
                                                        maxLines = 2,
                                                        modifier = Modifier.fillMaxWidth()
                                                    )
                                                    OutlinedTextField(
                                                        value = ev.doctorResponse,
                                                        onValueChange = { updateEv(ev.copy(doctorResponse = it)) },
                                                        label = { Text(if (ar) "رد الدكتور" else "Doctor Response") },
                                                        maxLines = 2,
                                                        modifier = Modifier.fillMaxWidth()
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // ===== SECTION 10: ✅ FOLLOW-UP TO-DO TASKS (EDITABLE!) =====
                        if (update.tasks.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                SectionMiniHeader(if (ar) "✅ المهام والمتابعات (To-Do) (${update.tasks.size})" else "✅ Follow-Up Tasks (${update.tasks.size})")
                                update.tasks.forEachIndexed { tIdx, task ->
                                    val tChecked = isChecked("r${idx}_task_$tIdx")
                                    var editingTask by remember(idx, tIdx) { mutableStateOf(false) }

                                    fun updateTask(newTask: com.andalushospital.warddoctor.ai.AiTaskDraft) {
                                        val list = update.tasks.toMutableList()
                                        if (tIdx < list.size) {
                                            list[tIdx] = newTask
                                            editableUpdates[idx] = update.copy(tasks = list)
                                        }
                                    }

                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Checkbox(checked = tChecked, onCheckedChange = { setChecked("r${idx}_task_$tIdx", it) })
                                                Column(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .clickable { setChecked("r${idx}_task_$tIdx", !tChecked) }
                                                ) {
                                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                        Text(
                                                            task.title + (task.dueInMinutes?.let { " (${if (ar) "بعد $it د" else "in ${it}m"})" } ?: ""),
                                                            style = MaterialTheme.typography.bodySmall,
                                                            fontWeight = FontWeight.SemiBold
                                                        )
                                                        if (task.isUrgent) {
                                                            ClinicalPill(if (ar) "عاجل" else "Urgent", ClinicalPalette.criticalBg, ClinicalPalette.criticalFg)
                                                        }
                                                    }
                                                    if (task.details.isNotBlank()) {
                                                        Text(task.details, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                    }
                                                }
                                                IconButton(onClick = { editingTask = !editingTask }, modifier = Modifier.size(44.dp)) {
                                                    Icon(
                                                        if (editingTask) Icons.Default.CheckCircle else Icons.Default.Edit,
                                                        contentDescription = "Edit",
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                            AnimatedVisibility(visible = editingTask) {
                                                Column(
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    OutlinedTextField(
                                                        value = task.title,
                                                        onValueChange = { updateTask(task.copy(title = it)) },
                                                        label = { Text(if (ar) "المهمة / المطلوب" else "Task Title") },
                                                        singleLine = true,
                                                        modifier = Modifier.fillMaxWidth()
                                                    )
                                                    OutlinedTextField(
                                                        value = task.details,
                                                        onValueChange = { updateTask(task.copy(details = it)) },
                                                        label = { Text(if (ar) "تفاصيل" else "Details") },
                                                        maxLines = 2,
                                                        modifier = Modifier.fillMaxWidth()
                                                    )
                                                    FilterChip(
                                                        selected = task.isUrgent,
                                                        onClick = { updateTask(task.copy(isUrgent = !task.isUrgent)) },
                                                        label = { Text(if (ar) "عاجل (Urgent)" else "Urgent") }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // ===== SECTION 11: ✏️ STOPS, EDITS & ORDER RESULT UPDATES =====
                        if (update.medicationsToStop.isNotEmpty() || update.medicationEdits.isNotEmpty() || update.orderUpdates.isNotEmpty() || update.completeTasksMatching.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                SectionMiniHeader(if (ar) "✏️ تعديلات وتحديثات على المسجّل سابقاً" else "✏️ Edits, Stops & Result Updates")
                                update.medicationsToStop.forEachIndexed { sIdx, stopName ->
                                    val c = isChecked("r${idx}_stop_$sIdx")
                                    Surface(
                                        onClick = { setChecked("r${idx}_stop_$sIdx", !c) },
                                        color = ClinicalPalette.criticalBg,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)) {
                                            Checkbox(checked = c, onCheckedChange = { setChecked("r${idx}_stop_$sIdx", it) })
                                            Text(if (ar) "🛑 إيقاف الدواء: $stopName" else "🛑 Stop Med: $stopName", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = ClinicalPalette.criticalFg)
                                        }
                                    }
                                }
                                update.medicationEdits.forEachIndexed { eIdx, edit ->
                                    val c = isChecked("r${idx}_mededit_$eIdx")
                                    val changes = listOfNotNull(edit.newDose, edit.newRoute, edit.newFrequency).joinToString(" ")
                                    Surface(
                                        onClick = { setChecked("r${idx}_mededit_$eIdx", !c) },
                                        color = ClinicalPalette.watchBg,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)) {
                                            Checkbox(checked = c, onCheckedChange = { setChecked("r${idx}_mededit_$eIdx", it) })
                                            Text("✏️ ${edit.drugNameMatch} → $changes", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = ClinicalPalette.watchFg)
                                        }
                                    }
                                }
                                update.orderUpdates.forEachIndexed { uIdx, ou ->
                                    val c = isChecked("r${idx}_ordupd_$uIdx")
                                    val detail = listOfNotNull(
                                        ou.resultSummary?.takeIf { it.isNotBlank() }?.let { "${if (ar) "النتيجة" else "Result"}: $it" },
                                        ou.consultCallOutcome?.takeIf { it.isNotBlank() },
                                        ou.consultExpectedVisit?.takeIf { it.isNotBlank() }?.let { "ETA $it" },
                                        ou.endedTime?.takeIf { it.isNotBlank() }?.let { "@$it" }
                                    ).joinToString(" • ")
                                    Surface(
                                        onClick = { setChecked("r${idx}_ordupd_$uIdx", !c) },
                                        color = ClinicalPalette.stableBg.copy(alpha = 0.75f),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)) {
                                            Checkbox(checked = c, onCheckedChange = { setChecked("r${idx}_ordupd_$uIdx", it) })
                                            Text("✅ ${ou.orderTitleMatch}: $detail", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = ClinicalPalette.stableFg)
                                        }
                                    }
                                }
                                update.completeTasksMatching.forEachIndexed { dIdx, kw ->
                                    val c = isChecked("r${idx}_done_$dIdx")
                                    Surface(
                                        onClick = { setChecked("r${idx}_done_$dIdx", !c) },
                                        color = ClinicalPalette.stableBg.copy(alpha = 0.6f),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)) {
                                            Checkbox(checked = c, onCheckedChange = { setChecked("r${idx}_done_$dIdx", it) })
                                            Text(if (ar) "✓ إنهاء مهمة: $kw" else "✓ Complete Task: $kw", style = MaterialTheme.typography.bodySmall, color = ClinicalPalette.stableFg)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4.5. INTERACTIVE POST-READ REFINEMENT CHAT ("محادثة تعديل مباشر مع الذكاء الاصطناعي")
        if (onSendChatRefinement != null) {
            var chatInput by remember { mutableStateOf("") }
            val quickRefinePrompts = remember(ar) {
                if (ar) {
                    listOf(
                        "صحح اسم النائب من التوقيع أسفل الورقة",
                        "تأكد من كل الأرقام والجرعات تاني",
                        "ترجم أي تاسك للعربي",
                        "جهّز صيغة عرض واتساب"
                    )
                } else {
                    listOf(
                        "Verify Resident from bottom signature",
                        "Double-check all room numbers & doses",
                        "Translate all tasks to Arabic",
                        "Draft WhatsApp consult message"
                    )
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (ar) "💬 محادثة تعديل مباشر مع الذكاء الاصطناعي" else "💬 Chat with AI to Refine Results",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        if (isRefiningOrAuditing) {
                            androidx.compose.material3.CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp
                            )
                        }
                    }
                    Text(
                        text = if (ar) "قوله يعدل أي اسم أو جرعة أو يقرأ سطر خطه وحش تاني أو يجهز رسالة الواتساب — هيراجع الورقة الأصلية ويحدّث البوكس فوراً!"
                        else "Tell the AI what to fix, re-read messy handwriting, or draft a WhatsApp consult — it re-checks the original photo/audio and updates live!",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (chatTurns.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            chatTurns.takeLast(6).forEach { turn ->
                                Surface(
                                    color = if (turn.isUser) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                    } else {
                                        MaterialTheme.colorScheme.surface
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "${if (turn.isUser) (if (ar) "أنت: " else "You: ") else "AI: "}${turn.text}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = if (turn.isUser) FontWeight.SemiBold else FontWeight.Normal,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }
                    }

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        quickRefinePrompts.forEach { suggestion ->
                            FilterChip(
                                selected = false,
                                enabled = !isRefiningOrAuditing,
                                onClick = { onSendChatRefinement(suggestion, currentEditedExtraction()) },
                                label = { Text(suggestion, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = chatInput,
                            onValueChange = { chatInput = it },
                            enabled = !isRefiningOrAuditing,
                            placeholder = {
                                Text(
                                    if (ar) "مثال: غيّر جرعة اللازيكس لـ 40، أو أعد قراءة اسم النائب..."
                                    else "e.g. Fix Lasix dose to 40mg, or re-read resident name..."
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            enabled = chatInput.isNotBlank() && !isRefiningOrAuditing,
                            onClick = {
                                val msg = chatInput.trim()
                                chatInput = ""
                                onSendChatRefinement(msg, currentEditedExtraction())
                            },
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Text(if (ar) "تعديل" else "Send", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // 5. CRYSTAL-CLEAR APPROVE / REJECT ACTION BAR
        val approvedList = editableUpdates.mapIndexedNotNull { idx, u ->
            if (selectedRoomFlags.getOrElse(idx) { true } && u.roomNumber != null) {
                buildApprovedUpdate(idx, u)
            } else null
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp, bottom = 28.dp)
        ) {
            OutlinedButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onDiscard()
                },
                shape = CircleShape,
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (ar) "رفض / إلغاء" else "Reject")
            }
            Button(
                enabled = approvedList.isNotEmpty() && !isRefiningOrAuditing,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onConfirmApply(approvedList)
                },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier.weight(1.75f)
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    if (ar) "موافقة وحفظ (${approvedList.size} غرفة)" else "Approve & Save (${approvedList.size})"
                )
            }
        }
    }
}

@Composable
private fun SectionMiniHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.ExtraBold,
        color = MaterialTheme.colorScheme.primary
    )
}

@Composable
private fun ConfirmSectionCard(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    accentColor: Color,
    content: @Composable () -> Unit
) {
    Surface(
        color = if (checked) MaterialTheme.colorScheme.surfaceContainerLow else MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.4f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, if (checked) accentColor.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onCheckedChange(!checked) }
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(checked = checked, onCheckedChange = onCheckedChange)
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = accentColor,
                    modifier = Modifier.weight(1f)
                )
            }
            AnimatedVisibility(visible = checked) {
                Column(
                    modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    content()
                }
            }
        }
    }
}

@Composable
private fun KeyValueDetailRow(
    label: String,
    value: String?,
    highlight: Boolean = false,
    isAlert: Boolean = false
) {
    val clean = value?.trim().orEmpty()
    if (clean.isBlank()) return
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = "$label:",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = if (isAlert) ClinicalPalette.criticalFg else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = clean,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (highlight || isAlert) FontWeight.Bold else FontWeight.Normal,
            color = if (isAlert) ClinicalPalette.criticalFg else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VitalsConfirmTile(
    vital: AiVitalDraft,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    onUpdateVital: (AiVitalDraft) -> Unit
) {
    val ar = L10n.isArabic
    var editing by remember { mutableStateOf(false) }
    val pills = buildList {
        vital.recordedTime?.takeIf { it.isNotBlank() }?.let { add("🕐 $it") }
        if (vital.bpSystolic != null && vital.bpDiastolic != null) add("BP ${vital.bpSystolic}/${vital.bpDiastolic}")
        else if (vital.bpSystolic != null) add("SBP ${vital.bpSystolic}")
        vital.heartRate?.let { add("HR $it") }
        vital.spo2?.let { add("SpO2 $it%") }
        vital.temperature?.let { add("T ${"%.1f".format(it)}°C") }
        vital.respiratoryRate?.let { add("RR $it") }
        vital.rbs?.let { add("RBS $it") }
        vital.gcs?.let { add("GCS $it/15") }
        vital.painScore?.let { add("Pain $it/10") }
        if (!vital.oxygenSupport.isNullOrBlank() && !vital.oxygenSupport.equals("ROOM_AIR", ignoreCase = true)) {
            add("O2 ${vital.oxygenSupport}${vital.oxygenLiters?.let { " ${it}L" } ?: ""}")
        }
    }

    Surface(
        color = when {
            !checked -> MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.45f)
            vital.needsVerification -> ClinicalPalette.criticalBg
            else -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.42f)
        },
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            1.dp,
            if (vital.needsVerification && checked) ClinicalPalette.criticalFg.copy(alpha = 0.5f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Checkbox(checked = checked, onCheckedChange = onCheckedChange)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onCheckedChange(!checked) }
                        .padding(top = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        pills.forEach { metric ->
                            ClinicalPill(
                                text = metric,
                                containerColor = MaterialTheme.colorScheme.surface,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    if (!vital.urineOutputNote.isNullOrBlank()) {
                        Text("${if (ar) "البول (UOP)" else "UOP"}: ${vital.urineOutputNote}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (!vital.notes.isNullOrBlank()) {
                        Text("${if (ar) "ملاحظة" else "Note"}: ${vital.notes}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    vital.warningNote?.let {
                        Text("⚠️ $it", style = MaterialTheme.typography.labelSmall, color = ClinicalPalette.criticalFg, fontWeight = FontWeight.Bold)
                    }
                }
                IconButton(onClick = { editing = !editing }, modifier = Modifier.size(44.dp)) {
                    Icon(
                        if (editing) Icons.Default.CheckCircle else Icons.Default.Edit,
                        contentDescription = "Edit",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            AnimatedVisibility(visible = editing) {
                Column(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = vital.bpSystolic?.toString().orEmpty(),
                            onValueChange = { onUpdateVital(vital.copy(bpSystolic = it.filter(Char::isDigit).take(3).toIntOrNull())) },
                            label = { Text("SBP") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = vital.bpDiastolic?.toString().orEmpty(),
                            onValueChange = { onUpdateVital(vital.copy(bpDiastolic = it.filter(Char::isDigit).take(3).toIntOrNull())) },
                            label = { Text("DBP") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = vital.heartRate?.toString().orEmpty(),
                            onValueChange = { onUpdateVital(vital.copy(heartRate = it.filter(Char::isDigit).take(3).toIntOrNull())) },
                            label = { Text("HR") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = vital.spo2?.toString().orEmpty(),
                            onValueChange = { onUpdateVital(vital.copy(spo2 = it.filter(Char::isDigit).take(3).toIntOrNull())) },
                            label = { Text("SpO2%") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = vital.temperature?.toString().orEmpty(),
                            onValueChange = { raw ->
                                val clean = raw.filter { it.isDigit() || it == '.' }
                                onUpdateVital(vital.copy(temperature = clean.toFloatOrNull()))
                            },
                            label = { Text("Temp") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = vital.rbs?.toString().orEmpty(),
                            onValueChange = { onUpdateVital(vital.copy(rbs = it.filter(Char::isDigit).take(3).toIntOrNull())) },
                            label = { Text("RBS") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = vital.respiratoryRate?.toString().orEmpty(),
                            onValueChange = { onUpdateVital(vital.copy(respiratoryRate = it.filter(Char::isDigit).take(2).toIntOrNull())) },
                            label = { Text("RR") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = vital.gcs?.toString().orEmpty(),
                            onValueChange = { onUpdateVital(vital.copy(gcs = it.filter(Char::isDigit).take(2).toIntOrNull())) },
                            label = { Text("GCS") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = vital.recordedTime.orEmpty(),
                            onValueChange = { onUpdateVital(vital.copy(recordedTime = it.ifBlank { null })) },
                            label = { Text(if (ar) "الوقت" else "Time") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}
