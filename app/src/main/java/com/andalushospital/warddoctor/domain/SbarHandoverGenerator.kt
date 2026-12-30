package com.andalushospital.warddoctor.domain

import com.andalushospital.warddoctor.data.entity.FloorConfigEntity
import com.andalushospital.warddoctor.data.model.CareStatus
import com.andalushospital.warddoctor.data.model.HospitalTopology
import com.andalushospital.warddoctor.data.model.OrderStatus
import com.andalushospital.warddoctor.data.model.PatientFullChart
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Generates concise, structured, WhatsApp-ready SBAR Shift Handover reports
 * prioritizing critical, Post-ICU, Watch, In-OR, and Post-Op patients.
 */
object SbarHandoverGenerator {

    private val timeFmt = SimpleDateFormat("HH:mm", Locale.US)

    fun generateFloorHandover(
        hospitalName: String = HospitalTopology.DEFAULT_HOSPITAL_NAME,
        floor: FloorConfigEntity,
        shiftDate: String,
        shiftLabel: String,
        outgoingDoctor: String,
        charts: List<PatientFullChart>
    ): String {
        val sorted = charts.sortedWith(
            compareBy<PatientFullChart> { it.patient.acuity.sortPriority }
                .thenByDescending { it.patient.isPostIcu }
                .thenByDescending { it.patient.careStatus == CareStatus.IN_OR || it.patient.careStatus == CareStatus.POST_OP }
                .thenBy { it.patient.roomNumber }
        )

        val criticalCount = sorted.count { it.patient.acuity.sortPriority == 0 }
        val watchCount = sorted.count { it.patient.acuity.sortPriority == 1 }
        val orPostOpCount = sorted.count {
            it.patient.careStatus in listOf(CareStatus.PRE_OP, CareStatus.IN_OR, CareStatus.POST_OP)
        }
        val pendingOrdersCount = sorted.sumOf { it.pendingOrders.size }
        val openTasksCount = sorted.sumOf { it.openTasks.size }

        val sb = StringBuilder()
        sb.appendLine("🏥 *${hospitalName.uppercase()} — SHIFT HANDOVER (SBAR)*")
        sb.appendLine("📍 *${floor.title}* (Rooms ${floor.roomRangeLabel})")
        sb.appendLine("🗓 $shiftDate • $shiftLabel")
        sb.appendLine("👨‍⚕️ Outgoing Ward Doctor: ${outgoingDoctor.ifBlank { "Ward Doctor" }}")
        sb.appendLine("━━━━━━━━━━━━━━━━━━━━━━")
        sb.appendLine(
            "📊 Occupied: ${sorted.size}/${floor.roomCount} | " +
                "🔴 Critical: $criticalCount | 🟡 Watch: $watchCount | 🟣 OR/Post-Op: $orPostOpCount"
        )
        sb.appendLine("🧪 Pending Orders: $pendingOrdersCount | ⏰ Open Tasks: $openTasksCount")
        sb.appendLine()

        if (sorted.isEmpty()) {
            sb.appendLine("No occupied rooms currently logged on ${floor.title}.")
            return sb.toString()
        }

        for (chart in sorted) {
            val p = chart.patient
            val acuityIcon = when (p.acuity.sortPriority) {
                0 -> "🔴"
                1 -> "🟡"
                else -> "🟢"
            }
            val tags = buildList {
                add(chart.displaySpecialty)
                if (p.isPostIcu && !chart.displaySpecialty.contains("ICU", ignoreCase = true)) add("POST-ICU")
                if (p.careStatus != CareStatus.ADMITTED) add(p.careStatus.label.uppercase())
                if (p.bloodGroupRh.isNotBlank()) {
                    if (ObstetricCalculator.isRhNegative(p.bloodGroupRh)) add("🩸 Rh NEG (${p.bloodGroupRh}) — CHECK ANTI-D")
                    else add("Blood: ${p.bloodGroupRh}")
                }
                if (p.isNpo) add("NPO")
                if (p.isOnAnticoagulant) add("ANTICOAG")
                chart.customTagList.forEach { add(it) }
                if (p.allergies.isNotBlank()) add("⚠️ ALLERGY: ${p.allergies}")
            }

            sb.appendLine("$acuityIcon *Room ${p.roomNumber} — ${p.fullName}* (${p.age}${p.gender.shortLabel})")
            sb.appendLine("• *S (Situation):* ${p.primaryDiagnosis.ifBlank { "Under evaluation" }} [${tags.joinToString(" • ")}]")
            sb.appendLine(
                "  Team: ${p.attendingDoctorName.ifBlank { "Unassigned" }}" +
                    if (p.residentName.isNotBlank()) " | Res: ${p.residentName}" else ""
            )

            val obCalc = ObstetricCalculator.calculate(p.lmpDateIso)
            val obFormula = ObstetricCalculator.formatObstetricFormula(
                p.obGravida, p.obNvdCount, p.obCsCount, p.obAbortionCount, p.obstetricSummary
            )
            val obSymptoms = buildList {
                if (p.obLiquorLeak) add("Liquor Leak (+)")
                if (p.obVaginalBleeding) add("PV Bleeding (+)")
                if (p.obAbdominalPain) add("Abd Pain/Labor (+)")
                if (p.obFetalMovement.isNotBlank()) add("Fetal Mvmt: ${p.obFetalMovement}")
            }
            val bgParts = buildList {
                if (obCalc != null || obFormula.isNotBlank() || obSymptoms.isNotEmpty()) {
                    val obStr = buildList {
                        if (obFormula.isNotBlank()) add(obFormula)
                        if (obCalc != null) add("LMP ${obCalc.lmpFormatted} | GA ${obCalc.gaShortLabel} | EDD ${obCalc.eddFormatted}")
                        if (obSymptoms.isNotEmpty()) add(obSymptoms.joinToString(", "))
                    }.joinToString(" • ")
                    add("OB: $obStr")
                }
                if (p.comorbidities.isNotBlank()) add("PMH: ${p.comorbidities}")
                if (p.isSurgicalCase && p.procedureName.isNotBlank()) add("Procedure: ${p.procedureName}")
                if (p.drainsNotes.isNotBlank()) add("Lines/Drains: ${p.drainsNotes}")
            }
            if (bgParts.isNotEmpty()) {
                sb.appendLine("• *B (Background):* ${bgParts.joinToString(" | ")}")
            }

            val v = chart.latestVital
            if (v != null) {
                val vitalLine = buildList {
                    if (v.bpSystolic != null && v.bpDiastolic != null) add("BP ${v.bpSystolic}/${v.bpDiastolic}")
                    if (v.heartRate != null) add("HR ${v.heartRate}")
                    if (v.spo2 != null) add("SpO2 ${v.spo2}% (${v.oxygenSupport.label})")
                    if (v.gcs != null) add("GCS ${v.gcs}/15")
                    if (v.temperature != null) add("T ${"%.1f".format(v.temperature)}°C")
                    if (v.rbs != null) add("RBS ${v.rbs}")
                }.joinToString(" | ")
                sb.appendLine("• *A (Assessment):* $vitalLine [NEWS2: ${v.news2Score}] @ ${timeFmt.format(Date(v.recordedAt))}")
            }

            val recentEvents = chart.events.sortedByDescending { it.createdAt }.take(2)
            for (ev in recentEvents) {
                val t = timeFmt.format(Date(ev.createdAt))
                val resp = if (ev.doctorResponse.isNotBlank()) " → ${ev.contactedPerson}: ${ev.doctorResponse}" else ""
                sb.appendLine("  ↳ [$t] ${ev.title}$resp")
            }

            val recParts = mutableListOf<String>()
            val pendingOrders = chart.orders.filter { it.status.isPending }
            if (pendingOrders.isNotEmpty()) {
                val orderStr = pendingOrders.joinToString(", ") {
                    val res = if (it.status == OrderStatus.RESULT_READY && it.resultSummary.isNotBlank()) {
                        " (${it.resultSummary})"
                    } else ""
                    "${it.category.shortLabel}: ${it.title}$res"
                }
                recParts.add("Pending: $orderStr")
            }
            if (chart.openTasks.isNotEmpty()) {
                recParts.add("Tasks: ${chart.openTasks.joinToString("; ") { it.title }}")
            }
            if (chart.totalUnchartedPaperItems > 0) {
                recParts.add("⚠️ ${chart.totalUnchartedPaperItems} item(s) still need paper charting")
            }
            if (recParts.isNotEmpty()) {
                sb.appendLine("• *R (Action / Handover):* ${recParts.joinToString(" | ")}")
            }
            sb.appendLine()
        }

        return sb.toString().trimEnd()
    }

    /**
     * Generates a crisp, 1-tap WhatsApp clinical update for a single patient
     * (ideal when notifying an Attending Consultant, Resident, or Ward Doctors group).
     */
    fun generateSinglePatientWhatsAppUpdate(
        hospitalName: String = HospitalTopology.DEFAULT_HOSPITAL_NAME,
        floorTitle: String,
        chart: PatientFullChart,
        thresholds: VitalAlertThresholds = VitalAlertThresholds()
    ): String {
        val p = chart.patient
        val v = chart.latestVital
        val alertReport = VitalAlertEvaluator.evaluate(v, thresholds)
        val sb = StringBuilder()

        val headerIcon = if (alertReport.hasAlert || p.acuity.sortPriority == 0) "🚨" else "🩺"
        sb.appendLine("$headerIcon *CLINICAL UPDATE — Room ${p.roomNumber}* ($floorTitle • $hospitalName)")
        sb.appendLine("*Patient:* ${p.fullName} (${p.age}${p.gender.shortLabel}) | *${chart.displaySpecialty}*")
        if (p.primaryDiagnosis.isNotBlank()) {
            sb.appendLine("*Dx:* ${p.primaryDiagnosis}")
        }
        sb.appendLine(
            "*Team:* ${p.attendingDoctorName.ifBlank { "Unassigned" }}" +
                if (p.residentName.isNotBlank()) " | Res: ${p.residentName}" else ""
        )
        val flags = buildList {
            if (p.careStatus != CareStatus.ADMITTED) add(p.careStatus.label)
            if (p.bloodGroupRh.isNotBlank()) {
                if (ObstetricCalculator.isRhNegative(p.bloodGroupRh)) add("🩸 Rh NEGATIVE (${p.bloodGroupRh}) — Check Anti-D")
                else add("Blood: ${p.bloodGroupRh}")
            }
            if (p.isPostIcu) add("Post-ICU")
            if (p.isNpo) add("NPO")
            if (p.isOnAnticoagulant) add("Anticoag")
            if (p.allergies.isNotBlank()) add("⚠️ Allergy: ${p.allergies}")
        }
        if (flags.isNotEmpty()) {
            sb.appendLine("*Flags:* ${flags.joinToString(" • ")}")
        }
        val obCalc = ObstetricCalculator.calculate(p.lmpDateIso)
        val obFormula = ObstetricCalculator.formatObstetricFormula(
            p.obGravida, p.obNvdCount, p.obCsCount, p.obAbortionCount, p.obstetricSummary
        )
        val obSymptoms = buildList {
            if (p.obLiquorLeak) add("Liquor Leak (+)")
            if (p.obVaginalBleeding) add("PV Bleeding (+)")
            if (p.obAbdominalPain) add("Abd Pain/Labor (+)")
            if (p.obFetalMovement.isNotBlank()) add("Fetal Mvmt: ${p.obFetalMovement}")
        }
        if (obCalc != null || obFormula.isNotBlank() || obSymptoms.isNotEmpty()) {
            val obLine = buildList {
                if (obFormula.isNotBlank()) add(obFormula)
                if (obCalc != null) add("LMP ${obCalc.lmpFormatted} | GA ${obCalc.gaShortLabel} (${obCalc.trimesterAndTermLabel}) | EDD ${obCalc.eddFormatted}")
                if (obSymptoms.isNotEmpty()) add(obSymptoms.joinToString(", "))
            }.joinToString(" • ")
            sb.appendLine("*OB/GYN:* $obLine")
        }
        if (alertReport.hasAlert) {
            sb.appendLine("🔴 *VITALS ALERT:* ${alertReport.triggeredFlags.joinToString(" • ")}")
        }
        if (v != null) {
            val vLine = buildList {
                if (v.bpSystolic != null && v.bpDiastolic != null) add("BP ${v.bpSystolic}/${v.bpDiastolic}")
                if (v.heartRate != null) add("HR ${v.heartRate}")
                if (v.spo2 != null) add("SpO2 ${v.spo2}% (${v.oxygenSupport.label})")
                if (v.gcs != null) add("GCS ${v.gcs}/15")
                if (v.temperature != null) add("Temp ${"%.1f".format(v.temperature)}°C")
                if (v.rbs != null) add("RBS ${v.rbs}")
            }.joinToString(" | ")
            sb.appendLine("*Vitals (${timeFmt.format(Date(v.recordedAt))}):* $vLine [NEWS2: ${v.news2Score}]")
        }
        chart.latestEvent?.let { ev ->
            val detail = ev.doctorResponse.ifBlank { ev.details }
            sb.appendLine("*Latest (${timeFmt.format(Date(ev.createdAt))}):* ${ev.title}${if (detail.isNotBlank()) " — $detail" else ""}")
        }
        if (chart.activeDrugSheet.isNotEmpty()) {
            val meds = chart.activeDrugSheet.take(6).joinToString(", ") {
                "${it.drugName} ${it.dose} ${it.frequency}".trim()
            }
            sb.appendLine("*Active Meds:* $meds")
        }
        if (chart.pendingOrders.isNotEmpty()) {
            val pending = chart.pendingOrders.take(5).joinToString(", ") {
                "${it.category.shortLabel}: ${it.title}"
            }
            sb.appendLine("*Pending Orders:* $pending")
        }
        return sb.toString().trimEnd()
    }
}
