package com.andalushospital.warddoctor.domain

import com.andalushospital.warddoctor.data.entity.VitalSignEntity
import com.andalushospital.warddoctor.data.model.AvpuStatus
import com.andalushospital.warddoctor.data.model.OxygenSupport

enum class News2Risk(val label: String) {
    LOW("Low Risk"),
    LOW_MEDIUM("Single Red Flag"),
    MEDIUM("Medium Risk"),
    HIGH("High Risk — Urgent Review")
}

data class News2Assessment(
    val totalScore: Int,
    val risk: News2Risk,
    val flags: List<String>,
    val hasSingleRedParameter: Boolean
)

/**
 * Royal College of Physicians NEWS2 calculator plus ward-critical DBP and RBS alerts.
 */
object News2Calculator {

    fun evaluate(
        bpSystolic: Int?,
        bpDiastolic: Int?,
        heartRate: Int?,
        spo2: Int?,
        oxygenSupport: OxygenSupport = OxygenSupport.ROOM_AIR,
        temperature: Float? = null,
        respiratoryRate: Int? = null,
        rbs: Int? = null,
        gcs: Int? = 15,
        avpu: AvpuStatus = AvpuStatus.ALERT
    ): News2Assessment {
        var score = 0
        var hasRedParam = false
        val flags = mutableListOf<String>()

        fun addParam(points: Int, flag: String?) {
            score += points
            if (points >= 3) hasRedParam = true
            if (flag != null) flags.add(flag)
        }

        // Respiratory Rate
        respiratoryRate?.let { rr ->
            when {
                rr <= 8 -> addParam(3, "RR critically low ($rr/min)")
                rr in 9..11 -> addParam(1, "RR borderline low ($rr/min)")
                rr in 21..24 -> addParam(2, "Tachypnea ($rr/min)")
                rr >= 25 -> addParam(3, "Severe tachypnea ($rr/min)")
            }
        }

        // SpO2 (Scale 1 standard)
        spo2?.let { s ->
            when {
                s <= 91 -> addParam(3, "Hypoxemia SpO2 $s%")
                s in 92..93 -> addParam(2, "Low SpO2 $s%")
                s in 94..95 -> addParam(1, "Borderline SpO2 $s%")
            }
        }

        // Supplemental Oxygen
        if (oxygenSupport.isSupplemental) {
            addParam(2, "On ${oxygenSupport.label}")
        }

        // Systolic BP
        bpSystolic?.let { sbp ->
            when {
                sbp <= 90 -> addParam(3, "Hypotension SBP $sbp")
                sbp in 91..100 -> addParam(2, "Low SBP $sbp")
                sbp in 101..110 -> addParam(1, null)
                sbp >= 220 -> addParam(3, "Hypertensive crisis SBP $sbp")
                sbp >= 160 -> flags.add("High SBP $sbp")
            }
        }

        // Diastolic BP (non-NEWS2 clinical ward alert)
        bpDiastolic?.let { dbp ->
            when {
                dbp >= 110 -> flags.add("Severe high DBP $dbp")
                dbp >= 100 -> flags.add("High DBP $dbp")
                dbp < 50 -> flags.add("Low DBP $dbp")
            }
        }

        // Heart Rate / Pulse
        heartRate?.let { hr ->
            when {
                hr <= 40 -> addParam(3, "Severe bradycardia ($hr bpm)")
                hr in 41..50 -> addParam(1, "Bradycardia ($hr bpm)")
                hr in 91..110 -> addParam(1, "Mild tachycardia ($hr bpm)")
                hr in 111..130 -> addParam(2, "Tachycardia ($hr bpm)")
                hr >= 131 -> addParam(3, "Severe tachycardia ($hr bpm)")
            }
        }

        // Consciousness (Ward GCS or AVPU)
        val gcsAltered = gcs != null && gcs < 15
        if (gcsAltered) {
            val desc = when {
                gcs!! <= 10 -> "DCL — GCS $gcs/15"
                gcs <= 13 -> "Reduced alertness — GCS $gcs/15"
                else -> "Mild confusion — GCS $gcs/15"
            }
            addParam(3, desc)
        } else if (avpu != AvpuStatus.ALERT) {
            addParam(avpu.news2Points, "Altered mental status (${avpu.label})")
        }

        // Temperature (°C)
        temperature?.let { t ->
            when {
                t <= 35.0f -> addParam(3, "Hypothermia (${"%.1f".format(t)}°C)")
                t in 35.1f..36.0f -> addParam(1, null)
                t in 38.1f..39.0f -> addParam(1, "Fever (${"%.1f".format(t)}°C)")
                t >= 39.1f -> addParam(2, "High fever (${"%.1f".format(t)}°C)")
            }
        }

        // Blood Sugar / RBS (non-NEWS2 clinical ward alert)
        rbs?.let { g ->
            when {
                g < 70 -> flags.add("HYPOGLYCEMIA RBS $g mg/dL")
                g >= 300 -> flags.add("Severe hyperglycemia RBS $g mg/dL")
                g >= 220 -> flags.add("Elevated RBS $g mg/dL")
            }
        }

        val risk = when {
            score >= 7 -> News2Risk.HIGH
            score in 5..6 -> News2Risk.MEDIUM
            hasRedParam -> News2Risk.LOW_MEDIUM
            else -> News2Risk.LOW
        }

        return News2Assessment(
            totalScore = score,
            risk = risk,
            flags = flags,
            hasSingleRedParameter = hasRedParam
        )
    }

    fun evaluate(vital: VitalSignEntity): News2Assessment = evaluate(
        bpSystolic = vital.bpSystolic,
        bpDiastolic = vital.bpDiastolic,
        heartRate = vital.heartRate,
        spo2 = vital.spo2,
        oxygenSupport = vital.oxygenSupport,
        temperature = vital.temperature,
        respiratoryRate = vital.respiratoryRate,
        rbs = vital.rbs,
        gcs = vital.gcs,
        avpu = vital.avpu
    )
}

/**
 * Doctor-customizable clinical red-flag thresholds configured in Settings.
 * Any vital sign breaching these bounds automatically flags the patient's card in crimson
 * with a "VITALS ALERT — NOTIFY DR" tag (whether entered manually or via AI Voice/Paper Scan).
 */
data class VitalAlertThresholds(
    val highSbp: Int = 160,
    val highDbp: Int = 100,
    val lowSbp: Int = 90,
    val lowSpo2: Int = 93,
    val highHr: Int = 115,
    val lowHr: Int = 50,
    val lowGcs: Int = 14,
    val highTemp: Float = 38.3f,
    val highRbs: Int = 250,
    val lowRbs: Int = 70
)

data class VitalThresholdReport(
    val triggeredFlags: List<String>,
    val isBpAbnormal: Boolean,
    val isHrAbnormal: Boolean,
    val isSpo2Abnormal: Boolean,
    val isGcsAbnormal: Boolean,
    val isTempAbnormal: Boolean,
    val isRbsAbnormal: Boolean
) {
    val hasAlert: Boolean get() = triggeredFlags.isNotEmpty()
}

object VitalAlertEvaluator {
    fun evaluate(vital: VitalSignEntity?, thresholds: VitalAlertThresholds): VitalThresholdReport {
        if (vital == null) {
            return VitalThresholdReport(emptyList(), false, false, false, false, false, false)
        }
        val flags = mutableListOf<String>()

        val highBp = (vital.bpSystolic != null && vital.bpSystolic >= thresholds.highSbp) ||
            (vital.bpDiastolic != null && vital.bpDiastolic >= thresholds.highDbp)
        val lowBp = vital.bpSystolic != null && vital.bpSystolic <= thresholds.lowSbp
        val isBpAbnormal = highBp || lowBp
        if (highBp) {
            flags.add("HIGH BP ${vital.bpSystolic ?: "?"}/${vital.bpDiastolic ?: "?"}")
        } else if (lowBp) {
            flags.add("LOW BP ${vital.bpSystolic}/${vital.bpDiastolic ?: "?"}")
        }

        val isSpo2Abnormal = vital.spo2 != null && vital.spo2 <= thresholds.lowSpo2
        if (isSpo2Abnormal) {
            flags.add("LOW SpO2 ${vital.spo2}%")
        }

        val highHr = vital.heartRate != null && vital.heartRate >= thresholds.highHr
        val lowHr = vital.heartRate != null && vital.heartRate <= thresholds.lowHr
        val isHrAbnormal = highHr || lowHr
        if (highHr) flags.add("HIGH HR ${vital.heartRate}")
        else if (lowHr) flags.add("LOW HR ${vital.heartRate}")

        val isGcsAbnormal = vital.gcs != null && vital.gcs <= thresholds.lowGcs
        if (isGcsAbnormal) {
            flags.add(if (vital.gcs!! <= 10) "DCL GCS ${vital.gcs}/15" else "LOW GCS ${vital.gcs}/15")
        }

        val isTempAbnormal = vital.temperature != null && vital.temperature >= thresholds.highTemp
        if (isTempAbnormal) {
            flags.add("FEVER ${"%.1f".format(vital.temperature)}°C")
        }

        val highRbs = vital.rbs != null && vital.rbs >= thresholds.highRbs
        val lowRbs = vital.rbs != null && vital.rbs <= thresholds.lowRbs
        val isRbsAbnormal = highRbs || lowRbs
        if (highRbs) flags.add("HIGH RBS ${vital.rbs}")
        else if (lowRbs) flags.add("HYPO RBS ${vital.rbs}")

        return VitalThresholdReport(
            triggeredFlags = flags,
            isBpAbnormal = isBpAbnormal,
            isHrAbnormal = isHrAbnormal,
            isSpo2Abnormal = isSpo2Abnormal,
            isGcsAbnormal = isGcsAbnormal,
            isTempAbnormal = isTempAbnormal,
            isRbsAbnormal = isRbsAbnormal
        )
    }
}

