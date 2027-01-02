package com.andalushospital.warddoctor.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.andalushospital.warddoctor.ai.AiRoomUpdate
import com.andalushospital.warddoctor.data.model.PatientFullChart
import com.andalushospital.warddoctor.ui.i18n.L10n
import com.andalushospital.warddoctor.ui.i18n.Text
import com.andalushospital.warddoctor.ui.theme.ClinicalPalette

enum class RoomDiffKind {
    CHANGED,
    ADDED,
    SAME
}

data class RoomDiffItem(
    val label: String,
    val existingValue: String,
    val incomingValue: String,
    val kind: RoomDiffKind
)

private fun normDiffText(raw: String?): String =
    raw.orEmpty()
        .trim()
        .replace(Regex("^(?:أ\\.د\\s*/\\s*|أ\\.د\\.?\\s+|د\\s*/\\s*|د\\.?\\s+|Prof\\.?\\s*Dr\\.?\\s+|Dr\\.?\\s+)", RegexOption.IGNORE_CASE), "")
        .replace(Regex("\\s+"), " ")
        .lowercase()

/**
 * Pure, deterministic diff between an existing inpatient chart and an incoming AI update.
 * Lets the ward doctor see EVERY change, addition, or duplicate before clicking Approve.
 */
internal fun computeRoomDiffs(
    existing: PatientFullChart,
    incoming: AiRoomUpdate,
    isArabic: Boolean = L10n.isArabic
): List<RoomDiffItem> {
    val p = existing.patient
    val diffs = mutableListOf<RoomDiffItem>()

    fun compareText(labelAr: String, labelEn: String, cur: String, inc: String?) {
        val incClean = inc?.trim().orEmpty()
        if (incClean.isBlank()) return
        val curClean = cur.trim()
        val label = if (isArabic) labelAr else labelEn
        val kind = when {
            curClean.isBlank() -> RoomDiffKind.ADDED
            normDiffText(curClean) == normDiffText(incClean) -> RoomDiffKind.SAME
            else -> RoomDiffKind.CHANGED
        }
        diffs.add(RoomDiffItem(label, curClean, incClean, kind))
    }

    fun compareBool(labelAr: String, labelEn: String, cur: Boolean, inc: Boolean?) {
        if (inc == null) return
        val label = if (isArabic) labelAr else labelEn
        val curStr = if (cur) (if (isArabic) "نعم" else "Yes") else (if (isArabic) "لا" else "No")
        val incStr = if (inc) (if (isArabic) "نعم" else "Yes") else (if (isArabic) "لا" else "No")
        diffs.add(
            RoomDiffItem(
                label = label,
                existingValue = curStr,
                incomingValue = incStr,
                kind = if (cur == inc) RoomDiffKind.SAME else RoomDiffKind.CHANGED
            )
        )
    }

    compareText("اسم المريض", "Patient Name", p.fullName, incoming.patientName)
    if (incoming.age != null && incoming.age > 0) {
        val curAge = if (p.age > 0) "${p.age}" else ""
        val incAge = "${incoming.age}"
        diffs.add(
            RoomDiffItem(
                label = if (isArabic) "السن" else "Age",
                existingValue = curAge,
                incomingValue = incAge,
                kind = when {
                    curAge.isBlank() -> RoomDiffKind.ADDED
                    curAge == incAge -> RoomDiffKind.SAME
                    else -> RoomDiffKind.CHANGED
                }
            )
        )
    }
    compareText("الاستشاري", "Consultant", p.attendingDoctorName, incoming.attendingDoctor)
    compareText("النائب", "Resident", p.residentName, incoming.residentDoctor)
    compareText("التخصص", "Specialty", existing.displaySpecialty, incoming.specialty)
    compareText("التشخيص", "Diagnosis", p.primaryDiagnosis, incoming.diagnosis)
    compareText("رقم الملف", "MRN", p.mrn, incoming.mrn)
    compareText("الحساسية", "Allergies", p.allergies, incoming.allergies)
    compareText("الحالة", "Care Status", p.careStatus.name, incoming.careStatus)
    compareText("الخطورة", "Acuity", p.acuity.name, incoming.acuity)
    compareBool("صائم (NPO)", "NPO", p.isNpo, incoming.isNpo)
    compareBool("بعد العناية", "Post-ICU", p.isPostIcu, incoming.isPostIcu)
    compareBool("سيولة", "Anticoag", p.isOnAnticoagulant, incoming.isOnAnticoagulant)
    compareText("الكانيولا / الخط", "IV Access", p.ivAccess, incoming.ivAccess)
    compareText("القسطرة", "Foley", p.foleyCatheter, incoming.foleyCatheter)
    compareText("الوصلات والدرنقات", "Lines & Drains", p.drainsNotes, incoming.linesDrainsNote)
    compareText("فصيلة الدم", "Blood Group", p.bloodGroupRh, incoming.bloodGroupRh)

    // Latest vitals comparison
    val incomingVitals = incoming.allVitals()
    if (incomingVitals.isNotEmpty()) {
        val curV = existing.latestVital
        val curSummary = if (curV == null) "" else buildList {
            if (curV.bpSystolic != null && curV.bpDiastolic != null) add("BP ${curV.bpSystolic}/${curV.bpDiastolic}")
            curV.heartRate?.let { add("HR $it") }
            curV.spo2?.let { add("SpO2 $it%") }
            curV.temperature?.let { add("T ${"%.1f".format(it)}°") }
            curV.rbs?.let { add("RBS $it") }
        }.joinToString(" • ")
        val firstInc = incomingVitals.first()
        val incSummary = buildList {
            if (firstInc.bpSystolic != null && firstInc.bpDiastolic != null) add("BP ${firstInc.bpSystolic}/${firstInc.bpDiastolic}")
            firstInc.heartRate?.let { add("HR $it") }
            firstInc.spo2?.let { add("SpO2 $it%") }
            firstInc.temperature?.let { add("T ${"%.1f".format(it)}°") }
            firstInc.rbs?.let { add("RBS $it") }
            if (incomingVitals.size > 1) add("+${incomingVitals.size - 1}")
        }.joinToString(" • ")
        diffs.add(
            RoomDiffItem(
                label = if (isArabic) "العلامات الحيوية" else "Vitals",
                existingValue = curSummary,
                incomingValue = incSummary,
                kind = if (curSummary.isBlank()) RoomDiffKind.ADDED else RoomDiffKind.CHANGED
            )
        )
    }

    // Medications comparison (flag if drug already exists on active Drug Sheet)
    val existingMedNames = existing.activeDrugSheet.map { it.drugName.trim().lowercase() }.toSet()
    incoming.medications.forEach { m ->
        val alreadyActive = existingMedNames.any { it.contains(m.drugName.trim().lowercase()) || m.drugName.trim().lowercase().contains(it) }
        val desc = "${m.drugName} ${m.dose} ${m.frequency}".trim()
        diffs.add(
            RoomDiffItem(
                label = if (isArabic) "دواء" else "Med",
                existingValue = if (alreadyActive) (if (isArabic) "مسجّل بالفعل في شيت الأدوية" else "Already active on Drug Sheet") else "",
                incomingValue = desc,
                kind = if (alreadyActive) RoomDiffKind.CHANGED else RoomDiffKind.ADDED
            )
        )
    }

    // Orders comparison
    val existingOrderTitles = existing.pendingOrders.map { it.title.trim().lowercase() }.toSet()
    incoming.orders.forEach { o ->
        val alreadyPending = existingOrderTitles.any { it.contains(o.title.trim().lowercase()) || o.title.trim().lowercase().contains(it) }
        diffs.add(
            RoomDiffItem(
                label = if (isArabic) "طلب (${o.category})" else "Order (${o.category})",
                existingValue = if (alreadyPending) (if (isArabic) "مطلوب بالفعل ومعلق" else "Already pending") else "",
                incomingValue = o.title,
                kind = if (alreadyPending) RoomDiffKind.CHANGED else RoomDiffKind.ADDED
            )
        )
    }

    // Tasks comparison
    val existingTaskTitles = existing.openTasks.map { it.title.trim().lowercase() }.toSet()
    incoming.tasks.forEach { t ->
        val alreadyOpen = existingTaskTitles.any { it.contains(t.title.trim().lowercase()) || t.title.trim().lowercase().contains(it) }
        diffs.add(
            RoomDiffItem(
                label = if (isArabic) "مهمة" else "Task",
                existingValue = if (alreadyOpen) (if (isArabic) "موجودة بالفعل" else "Already open") else "",
                incomingValue = t.title,
                kind = if (alreadyOpen) RoomDiffKind.SAME else RoomDiffKind.ADDED
            )
        )
    }

    return diffs
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ExistingRoomComparisonCard(
    existing: PatientFullChart,
    incoming: AiRoomUpdate,
    overwriteExisting: Boolean,
    onToggleOverwrite: (Boolean) -> Unit
) {
    val ar = L10n.isArabic
    val diffs = remember(existing, incoming, ar) { computeRoomDiffs(existing, incoming, ar) }
    val changed = remember(diffs) { diffs.filter { it.kind == RoomDiffKind.CHANGED } }
    val added = remember(diffs) { diffs.filter { it.kind == RoomDiffKind.ADDED } }
    val sameCount = remember(diffs) { diffs.count { it.kind == RoomDiffKind.SAME } }
    var expanded by remember(existing.patient.id) { mutableStateOf(true) }

    if (diffs.isEmpty()) return

    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            1.dp,
            if (changed.isNotEmpty()) ClinicalPalette.watchFg.copy(alpha = 0.55f)
            else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        if (ar) "🔍 مقارنة التعديلات مع المسجّل حالياً في الغرفة"
                        else "🔍 Compare Changes vs Existing Room Record",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Start
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (changed.isNotEmpty()) {
                            ClinicalPill(
                                if (ar) "${changed.size} تعديل / فرق" else "${changed.size} changed",
                                ClinicalPalette.watchBg,
                                ClinicalPalette.watchFg
                            )
                        }
                        if (added.isNotEmpty()) {
                            ClinicalPill(
                                if (ar) "+${added.size} إضافة جديدة" else "+${added.size} new",
                                ClinicalPalette.stableBg,
                                ClinicalPalette.stableFg
                            )
                        }
                        if (sameCount > 0) {
                            ClinicalPill(
                                if (ar) "✓ $sameCount مطابق" else "✓ $sameCount unchanged",
                                MaterialTheme.colorScheme.surfaceContainerHigh,
                                MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Icon(
                    if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                    changed.forEach { d ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, ClinicalPalette.watchFg.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    d.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = ClinicalPalette.watchFg,
                                    textAlign = TextAlign.Start
                                )
                                Text(
                                    "${if (ar) "الموجود" else "Current"}: ${d.existingValue}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textDecoration = if (overwriteExisting) TextDecoration.LineThrough else TextDecoration.None,
                                    textAlign = TextAlign.Start
                                )
                                Text(
                                    "${if (ar) "الجديد" else "New"}: ${d.incomingValue}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    textAlign = TextAlign.Start
                                )
                            }
                        }
                    }

                    added.forEach { d ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = ClinicalPalette.stableBg,
                                contentColor = ClinicalPalette.stableFg
                            ) {
                                Text(
                                    if (ar) "جديد +" else "NEW +",
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "${d.label}: ${d.incomingValue}",
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                textAlign = TextAlign.Start
                            )
                        }
                    }

                    if (changed.isNotEmpty()) {
                        Surface(
                            onClick = { onToggleOverwrite(!overwriteExisting) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (overwriteExisting) ClinicalPalette.watchBg else MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    if (overwriteExisting) {
                                        if (ar) "✓ استبدال النصوص القديمة (الحساسية/الملاحظات) بالجديدة"
                                        else "✓ Replace existing notes/allergies with edited values"
                                    } else {
                                        if (ar) "دمج ذكي (إضافة الجديد مع الاحتفاظ بالقديم)"
                                        else "Smart merge (append new while keeping existing)"
                                    },
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (overwriteExisting) ClinicalPalette.watchFg else MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Start
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
