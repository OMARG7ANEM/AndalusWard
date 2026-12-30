package com.andalushospital.warddoctor.domain

import com.andalushospital.warddoctor.data.model.MedicationSheetType
import com.andalushospital.warddoctor.data.model.OrderCategory
import com.andalushospital.warddoctor.data.model.PatientFullChart

enum class TimelineCategory(val label: String) {
    ADMISSION("Admission"),
    OR_PATHWAY("OR / Surgery"),
    DOCTOR("Doctor Round / Call"),
    VITALS("Vitals"),
    MEDICATION("Drug / Once Sheet"),
    BLOOD("Blood Transfusion"),
    ORDER("Lab / Rad / Consult"),
    EVENT("Clinical Event")
}

data class ClinicalTimelineRow(
    val id: String,
    val startMs: Long,
    val endMs: Long? = null,
    val category: TimelineCategory,
    val title: String,
    val subtitle: String = "",
    val isAlert: Boolean = false
) {
    val timeLabel: String
        get() = ClinicalTimeUtils.formatTimeRange(startMs, endMs)
}

/**
 * Unifies EVERY timed milestone for a patient into one chronological clinical timeline table:
 * - Ward admission time
 * - OR departure -> OR return (with calculated duration)
 * - Doctor rounds & calls
 * - Vitals checks (BP, Pulse, SpO2, GCS)
 * - Regular Drug Sheet & Once Sheet administrations
 * - Blood transfusions (start -> end duration) & Lab/Radiology requests
 * - Complaints, complications, and procedures (with optional duration)
 */
object ClinicalTimelineBuilder {

    fun build(chart: PatientFullChart): List<ClinicalTimelineRow> {
        val p = chart.patient
        val rows = mutableListOf<ClinicalTimelineRow>()

        // 1. Ward admission milestone
        rows.add(
            ClinicalTimelineRow(
                id = "adm_${p.id}",
                startMs = p.admittedAt,
                category = TimelineCategory.ADMISSION,
                title = "Admitted to Room ${p.roomNumber} (${chart.displaySpecialty})",
                subtitle = buildString {
                    if (p.primaryDiagnosis.isNotBlank()) append("Dx: ${p.primaryDiagnosis}")
                    if (p.attendingDoctorName.isNotBlank()) append(" • ${p.attendingDoctorName}")
                    if (p.isPostIcu) append(" • Post-ICU")
                }
            )
        )

        // 2. OR departure & return milestones
        if (p.sentToOrAt != null) {
            rows.add(
                ClinicalTimelineRow(
                    id = "or_stay_${p.id}",
                    startMs = p.sentToOrAt,
                    endMs = p.returnedFromOrAt,
                    category = TimelineCategory.OR_PATHWAY,
                    title = if (p.returnedFromOrAt != null) {
                        "OR Stay: ${p.procedureName.ifBlank { "Surgery" }}"
                    } else {
                        "Sent to OR: ${p.procedureName.ifBlank { "Surgery" }}"
                    },
                    subtitle = if (p.returnedFromOrAt != null) {
                        "Returned to ward @ ${ClinicalTimeUtils.formatTime24(p.returnedFromOrAt)}"
                    } else "Currently in OR"
                )
            )
        } else if (p.returnedFromOrAt != null) {
            rows.add(
                ClinicalTimelineRow(
                    id = "or_ret_${p.id}",
                    startMs = p.returnedFromOrAt,
                    category = TimelineCategory.OR_PATHWAY,
                    title = "Returned from OR (${p.procedureName.ifBlank { "Post-Op" }})",
                    subtitle = p.postOpSummary.take(90)
                )
            )
        }

        // 3. Vitals
        for (v in chart.vitals) {
            val summary = buildList {
                if (v.bpSystolic != null && v.bpDiastolic != null) add("BP ${v.bpSystolic}/${v.bpDiastolic}")
                if (v.heartRate != null) add("HR ${v.heartRate}")
                if (v.spo2 != null) add("SpO2 ${v.spo2}%")
                if (v.gcs != null) add("GCS ${v.gcs}/15")
                if (v.temperature != null) add("T ${"%.1f".format(v.temperature)}°C")
                if (v.rbs != null) add("RBS ${v.rbs}")
            }.joinToString(" • ")
            rows.add(
                ClinicalTimelineRow(
                    id = "vit_${v.id}",
                    startMs = v.recordedAt,
                    category = TimelineCategory.VITALS,
                    title = summary.ifBlank { "Vitals Checked" },
                    subtitle = buildString {
                        append("NEWS2: ${v.news2Score}")
                        if (v.notes.isNotBlank()) append(" • ${v.notes}")
                    },
                    isAlert = v.news2Score >= 5 || (v.gcs != null && v.gcs < 15)
                )
            )
        }

        // 4. Medications (Drug Sheet & Once Sheet)
        for (m in chart.medications) {
            val ts = m.administeredAt ?: m.createdAt
            val prefix = if (m.sheetType == MedicationSheetType.ONCE_SHEET) "Once:" else "Drug Sheet:"
            val givenTag = if (m.isAdministered && m.administeredAt != null) " • Given" else ""
            rows.add(
                ClinicalTimelineRow(
                    id = "med_${m.id}",
                    startMs = ts,
                    category = TimelineCategory.MEDICATION,
                    title = "$prefix ${m.drugName} ${m.dose} ${m.route} ${m.frequency}".trim(),
                    subtitle = "${m.orderedBy.ifBlank { m.sourceLabel }}$givenTag"
                )
            )
        }

        // 5. Clinical Orders (Blood Transfusions with Start->End duration + Labs/Rad/Consults)
        for (o in chart.orders) {
            val cat = if (o.category == OrderCategory.BLOOD) TimelineCategory.BLOOD else TimelineCategory.ORDER
            rows.add(
                ClinicalTimelineRow(
                    id = "ord_${o.id}",
                    startMs = o.startedAt ?: o.createdAt,
                    endMs = o.completedAt,
                    category = cat,
                    title = "${o.category.shortLabel}: ${o.title}",
                    subtitle = buildString {
                        append(o.status.label)
                        if (o.resultSummary.isNotBlank()) append(" • Result: ${o.resultSummary}")
                        else if (o.details.isNotBlank()) append(" • ${o.details}")
                    },
                    isAlert = o.isCriticalResult || o.category == OrderCategory.BLOOD
                )
            )
        }

        // 6. Clinical Events & Doctor Calls/Visits
        for (ev in chart.events) {
            val cat = if (ev.contactedPerson.isNotBlank()) TimelineCategory.DOCTOR else TimelineCategory.EVENT
            rows.add(
                ClinicalTimelineRow(
                    id = "ev_${ev.id}",
                    startMs = ev.createdAt,
                    endMs = ev.endAt,
                    category = cat,
                    title = ev.title,
                    subtitle = buildString {
                        if (ev.contactedPerson.isNotBlank()) {
                            append("${ev.contactedPerson} (${ev.contactMode.ifBlank { "Contact" }})")
                            if (ev.doctorResponse.isNotBlank()) append(": ${ev.doctorResponse}")
                        } else if (ev.details.isNotBlank()) {
                            append(ev.details)
                        }
                    },
                    isAlert = ev.severity.name == "CRITICAL"
                )
            )
        }

        return rows.sortedByDescending { it.startMs }
    }
}
