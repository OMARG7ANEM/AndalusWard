package com.andalushospital.warddoctor.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.PhoneMissed
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.andalushospital.warddoctor.ai.AiConsultRequestDraft
import com.andalushospital.warddoctor.data.entity.DoctorEntity
import com.andalushospital.warddoctor.data.model.PatientFullChart
import com.andalushospital.warddoctor.domain.AlAndalusDutyRoutingEngine
import com.andalushospital.warddoctor.domain.ConsultantScheduleEngine
import com.andalushospital.warddoctor.domain.SavedConsultantSchedule
import com.andalushospital.warddoctor.ui.i18n.L10n
import com.andalushospital.warddoctor.ui.i18n.Text
import com.andalushospital.warddoctor.ui.theme.ClinicalPalette
import java.util.Calendar

private val AL_ANDALUS_CONSULT_SPECIALTIES = listOf(
    "باطنة", "قلب", "صدر", "كلى", "جهاز هضمي ومناظير",
    "عظام", "جراحة عامة", "مسالك", "أنف وأذن", "مخ وأعصاب",
    "جراحة مخ وأعصاب", "أوعية دموية", "نسا وتوليد", "أطفال",
    "أورام", "أمراض دم", "نفسية وعصبية", "علاج ألم", "روماتيزم", "تخدير"
)

private val QUICK_CONSULT_REPLIES = listOf(
    "وهيمر إن شاء الله",
    "وقال هيمر خلال ساعة بإذن الله",
    "وهيمر كمان ساعتين ان شاء الله",
    "وهيمر انهارده بليل",
    "هيمر الصبح إن شاء الله",
    "شاف الحالة وكتب تعليماته"
)

/**
 * Interactive Al-Andalus Consultation Escalation & WhatsApp Group Composer:
 * 1) Displays Today's Ordered Consultant Call Ladder (#1 -> #2 -> #3) directly from the Monthly Schedule
 *    with 1-tap Call, "No Answer" (auto-advances highlight to #2!), and "Answered" (fills WhatsApp text live!).
 * 2) Includes 1-tap Escalation to Today's Administrative Resident (`النائب الإداري`) if nobody answers!
 * 3) Live-generates the EXACT `اطباء ادوار الاندلس` WhatsApp message with 1-tap Copy & Direct WhatsApp Share!
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ConsultEscalationWorkflowCard(
    initialDraft: AiConsultRequestDraft,
    savedConsultantSchedule: SavedConsultantSchedule,
    doctors: List<DoctorEntity>,
    onToast: (String) -> Unit,
    onConsultUpdated: ((contactedDoctor: String, reply: String, whatsappMessage: String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val ar = L10n.isArabic
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    var consultSpec by remember(initialDraft) {
        mutableStateOf(
            AlAndalusDutyRoutingEngine.arabicSpecialtyShort(initialDraft.consultSpecialty).ifBlank { "باطنة" }
        )
    }
    var reasonText by remember(initialDraft) { mutableStateOf(initialDraft.reasonOrProcedure) }
    var contactedName by remember(initialDraft) { mutableStateOf(initialDraft.contactedDoctorName) }
    var contactedReply by remember(initialDraft) { mutableStateOf(initialDraft.contactedDoctorReply) }
    var isCancellation by remember(initialDraft) { mutableStateOf(initialDraft.isCancellation) }
    var cancelReason by remember(initialDraft) { mutableStateOf(initialDraft.cancellationReason) }

    // Track per-consultant call outcomes in ladder: "NO_ANSWER" | "ANSWERED"
    val callStates = remember(initialDraft, consultSpec) { mutableStateMapOf<String, String>() }

    val orderedConsultants = remember(savedConsultantSchedule, doctors, consultSpec) {
        AlAndalusDutyRoutingEngine.resolveOrderedConsultantsForToday(
            schedule = savedConsultantSchedule,
            savedDoctors = doctors,
            consultSpecialtyQuery = consultSpec,
            calendar = Calendar.getInstance()
        )
    }
    val adminResident = remember(doctors) {
        AlAndalusDutyRoutingEngine.findAdministrativeResident(doctors)
    }

    fun generateFormattedMessage(): String = AlAndalusDutyRoutingEngine.buildAlAndalusWhatsAppConsultMessage(
        consultSpecialty = consultSpec,
        patientName = initialDraft.patientName,
        roomNumber = initialDraft.roomNumber,
        attendingDoctor = initialDraft.attendingDoctor,
        patientSpecialty = initialDraft.patientSpecialty,
        reasonOrProcedure = reasonText,
        contactedDoctorName = contactedName,
        contactedDoctorReply = contactedReply,
        isCancellation = isCancellation,
        cancellationReason = cancelReason
    )

    var editableWhatsappMsg by remember(initialDraft) {
        mutableStateOf(
            initialDraft.whatsappMessage.ifBlank { generateFormattedMessage() }
        )
    }

    // Regenerate live whenever doctor changes specialty, responding consultant, reply, or cancellation!
    var userEditedTextManually by remember(initialDraft) { mutableStateOf(false) }
    LaunchedEffect(consultSpec, reasonText, contactedName, contactedReply, isCancellation, cancelReason) {
        if (!userEditedTextManually) {
            val fresh = generateFormattedMessage()
            editableWhatsappMsg = fresh
            onConsultUpdated?.invoke(contactedName, contactedReply, fresh)
        }
    }

    val dayCode = remember { ConsultantScheduleEngine.dayCodeForCalendar() }
    val todayLabel = if (ar) ConsultantScheduleEngine.arabicDayLabel(dayCode) else ConsultantScheduleEngine.englishDayLabel(dayCode)

    // First consultant in ladder not yet marked NO_ANSWER (gets prominent highlight!)
    val nextActiveIndex = remember(orderedConsultants, callStates.toMap(), contactedName) {
        if (contactedName.isNotBlank()) -1
        else orderedConsultants.indexOfFirst { callStates[it.name] != "NO_ANSWER" }
    }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = ClinicalPalette.stableBg.copy(alpha = 0.24f)),
        border = BorderStroke(1.3.dp, ClinicalPalette.stableFg.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            // Header Row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    shape = CircleShape,
                    color = ClinicalPalette.stableFg,
                    contentColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.SupportAgent, contentDescription = null, modifier = Modifier.size(20.dp))
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (ar) "مساعد طلب العرض + واتساب ($todayLabel)" else "Consult Call Ladder & WhatsApp ($todayLabel)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = ClinicalPalette.stableFg
                    )
                    Text(
                        text = if (ar) "تواصل بالترتيب مع استشاريي اليوم واضغط (رد) لكتابة رسالة الجروب تلقائياً"
                        else "Call today's consultants in order, mark Answered to auto-draft the WhatsApp message",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FilterChip(
                    selected = isCancellation,
                    onClick = {
                        userEditedTextManually = false
                        isCancellation = !isCancellation
                    },
                    label = {
                        Text(
                            if (ar) "إلغاء عرض" else "Cancel",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                )
            }

            // Consult Specialty Select Menu
            ClinicalSelectDropdown(
                label = if (ar) "تخصص العرض المطلوب" else "Consult Specialty",
                options = (listOf(consultSpec) + AL_ANDALUS_CONSULT_SPECIALTIES).distinct(),
                selected = consultSpec,
                onSelect = {
                    userEditedTextManually = false
                    consultSpec = it
                },
                optionLabel = { it },
                modifier = Modifier.fillMaxWidth()
            )

            if (isCancellation) {
                OutlinedTextField(
                    value = cancelReason,
                    onValueChange = {
                        userEditedTextManually = false
                        cancelReason = it
                    },
                    label = { Text(if (ar) "سبب إلغاء العرض" else "Cancellation Reason") },
                    placeholder = { Text(if (ar) "مثال: خروج الحالة حسب الطلب" else "e.g. Discharged AMA") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                // ==================== ORDERED CONSULTANT CALL LADDER ====================
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(11.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (ar) "📋 استشاريو $consultSpec اليوم بالترتيب ($todayLabel):"
                                else "📋 Today's Ordered $consultSpec Consultants ($todayLabel):",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            ClinicalPill(
                                text = "${orderedConsultants.size}",
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }

                        if (orderedConsultants.isEmpty()) {
                            Text(
                                text = if (ar) "لا يوجد استشاريون مسجلون لتخصص ($consultSpec) اليوم — يمكنك استيراد ملف PDF الجدول الشهري من زر النواب والاستشاريين بالأعلى، أو اكتب اسم الاستشاري مباشرة أدناه."
                                else "No consultants stored for $consultSpec today — import your Monthly Consultant Schedule PDF from On-Call Team, or enter the doctor name below.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            orderedConsultants.forEachIndexed { idx, doc ->
                                val state = callStates[doc.name]
                                val isAnswered = state == "ANSWERED" ||
                                    (contactedName.isNotBlank() &&
                                        AlAndalusDutyRoutingEngine.stripDoctorPrefix(contactedName)
                                            .equals(AlAndalusDutyRoutingEngine.stripDoctorPrefix(doc.name), ignoreCase = true))
                                val isNoAnswer = state == "NO_ANSWER"
                                val isNextUp = idx == nextActiveIndex

                                val rowBg by animateColorAsState(
                                    targetValue = when {
                                        isAnswered -> ClinicalPalette.stableBg.copy(alpha = 0.55f)
                                        isNoAnswer -> MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.55f)
                                        isNextUp -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
                                        else -> MaterialTheme.colorScheme.surfaceContainerLowest
                                    },
                                    label = "ladder_row_bg"
                                )

                                Surface(
                                    color = rowBg,
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(
                                        width = if (isAnswered || isNextUp) 1.3.dp else 0.8.dp,
                                        color = when {
                                            isAnswered -> ClinicalPalette.stableFg
                                            isNextUp -> MaterialTheme.colorScheme.primary
                                            else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                        }
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(7.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            val orderLabel = when (doc.callOrder) {
                                                1 -> if (ar) "#1 استدعاء أول" else "#1 First Call"
                                                2 -> if (ar) "#2 استدعاء ثاني" else "#2 Second Call"
                                                3 -> if (ar) "#3 استدعاء ثالث" else "#3 Third Call"
                                                else -> "#${doc.callOrder}"
                                            }
                                            ClinicalPill(
                                                text = orderLabel,
                                                containerColor = when {
                                                    isAnswered -> ClinicalPalette.stableFg
                                                    isNextUp -> MaterialTheme.colorScheme.primary
                                                    else -> MaterialTheme.colorScheme.surfaceContainerHigh
                                                },
                                                contentColor = when {
                                                    isAnswered -> MaterialTheme.colorScheme.surface
                                                    isNextUp -> MaterialTheme.colorScheme.onPrimary
                                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                                }
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = doc.name,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = if (isNoAnswer) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                                                )
                                                val meta = listOfNotNull(
                                                    doc.phone.takeIf { it.isNotBlank() },
                                                    doc.timeWindow.takeIf { it.isNotBlank() },
                                                    if (ar) doc.sourceTagAr else doc.sourceTagEn
                                                ).joinToString(" • ")
                                                if (meta.isNotBlank()) {
                                                    Text(
                                                        text = meta,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }

                                        // 1-Tap Action Row: Call | No Answer (advance to #2) | Answered!
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            if (doc.phone.isNotBlank()) {
                                                FilledTonalButton(
                                                    onClick = {
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        runCatching {
                                                            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${doc.phone}")))
                                                        }
                                                    },
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Icon(Icons.Rounded.Phone, contentDescription = null, modifier = Modifier.size(15.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text(if (ar) "اتصال" else "Call", style = MaterialTheme.typography.labelMedium)
                                                }
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    callStates[doc.name] = "NO_ANSWER"
                                                    if (AlAndalusDutyRoutingEngine.stripDoctorPrefix(contactedName)
                                                            .equals(AlAndalusDutyRoutingEngine.stripDoctorPrefix(doc.name), ignoreCase = true)
                                                    ) {
                                                        userEditedTextManually = false
                                                        contactedName = ""
                                                    }
                                                },
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(Icons.Rounded.PhoneMissed, contentDescription = null, modifier = Modifier.size(15.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text(
                                                    if (isNoAnswer) (if (ar) "لم يرد ✓" else "Missed ✓")
                                                    else (if (ar) "لم يرد" else "No Ans"),
                                                    style = MaterialTheme.typography.labelMedium
                                                )
                                            }
                                            Button(
                                                onClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    callStates[doc.name] = "ANSWERED"
                                                    userEditedTextManually = false
                                                    contactedName = doc.name
                                                    if (contactedReply.isBlank()) {
                                                        contactedReply = "وهيمر إن شاء الله"
                                                    }
                                                },
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = if (isAnswered) ClinicalPalette.stableFg else MaterialTheme.colorScheme.primary
                                                ),
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                                modifier = Modifier.weight(1.1f)
                                            ) {
                                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(15.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text(
                                                    if (isAnswered) (if (ar) "ردّ ✓" else "OK ✓")
                                                    else (if (ar) "ردّ وهيمر" else "Answered"),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Administrative Resident Escalation Fallback (Dr. Shadad Protocol!)
                        if (adminResident != null) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (ar) "تصعيد: النائب الإداري (${adminResident.name})"
                                        else "Escalate: Admin Resident (${adminResident.name})",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = ClinicalPalette.watchFg
                                    )
                                    Text(
                                        text = if (ar) "لو محدش بيرد واتعطلت كلم النائب الإداري"
                                        else "Call Admin Resident if nobody answers",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (adminResident.phone.isNotBlank()) {
                                    FilledTonalButton(
                                        onClick = {
                                            runCatching {
                                                context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${adminResident.phone}")))
                                            }
                                        },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Icon(Icons.Rounded.Phone, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (ar) "اتصال" else "Call", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }
                }

                // Editable Responding Doctor + Quick Expected Visit Reply Chips
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = contactedName,
                        onValueChange = {
                            userEditedTextManually = false
                            contactedName = it
                        },
                        label = { Text(if (ar) "تم التواصل مع د." else "Contacted Dr.") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = reasonText,
                        onValueChange = {
                            userEditedTextManually = false
                            reasonText = it
                        },
                        label = { Text(if (ar) "السبب / قبل العملية" else "Reason") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                }

                AnimatedVisibility(visible = contactedName.isNotBlank()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = contactedReply,
                            onValueChange = {
                                userEditedTextManually = false
                                contactedReply = it
                            },
                            label = { Text(if (ar) "رد الاستشاري / موعد المرور" else "Consultant Reply / ETA") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            QUICK_CONSULT_REPLIES.forEach { replyChip ->
                                FilterChip(
                                    selected = contactedReply == replyChip,
                                    onClick = {
                                        userEditedTextManually = false
                                        contactedReply = replyChip
                                    },
                                    label = { Text(replyChip, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }
                }
            }

            // ==================== READY-TO-SEND WHATSAPP MESSAGE BOX ====================
            OutlinedTextField(
                value = editableWhatsappMsg,
                onValueChange = {
                    userEditedTextManually = true
                    editableWhatsappMsg = it
                    onConsultUpdated?.invoke(contactedName, contactedReply, it)
                },
                label = {
                    Text(if (ar) "صيغة رسالة الواتساب الجاهزة (جروب أطباء أدوار الأندلس)" else "Ready WhatsApp Group Message")
                },
                minLines = 3,
                maxLines = 6,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("Al-Andalus Consult Request", editableWhatsappMsg))
                        onToast(if (ar) "تم نسخ صيغة العرض — جاهزة للصق على الجروب ✓" else "Consult message copied ✓")
                    },
                    shape = CircleShape,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(if (ar) "نسخ الصيغة" else "Copy", fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        AlAndalusDutyRoutingEngine.shareToWhatsApp(context, editableWhatsappMsg)
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ClinicalPalette.stableFg,
                        contentColor = MaterialTheme.colorScheme.surface
                    ),
                    modifier = Modifier.weight(1.35f)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (ar) "إرسال على واتساب" else "Send WhatsApp", fontWeight = FontWeight.ExtraBold)
                }
            }
        }
    }
}

/**
 * 1-Tap Offline ModalBottomSheet launched directly from PatientChartScreen or WardSheetScreen
 * so the doctor can call today's ordered consultants & blast the exact WhatsApp message anytime!
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PatientConsultWhatsAppSheet(
    chart: PatientFullChart,
    initialConsultSpecialty: String = "باطنة",
    initialReason: String = "",
    savedConsultantSchedule: SavedConsultantSchedule,
    doctors: List<DoctorEntity>,
    onToast: (String) -> Unit,
    onSaveConsultOrder: ((consultSpec: String, contactedDoc: String, reply: String, whatsappMsg: String) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val ar = L10n.isArabic
    val p = chart.patient
    val draft = remember(p.id, initialConsultSpecialty, initialReason) {
        AiConsultRequestDraft(
            consultSpecialty = initialConsultSpecialty,
            roomNumber = p.roomNumber,
            patientName = p.fullName,
            attendingDoctor = p.attendingDoctorName,
            patientSpecialty = chart.displaySpecialty,
            reasonOrProcedure = initialReason
        )
    }
    var latestContacted by remember { mutableStateOf("") }
    var latestReply by remember { mutableStateOf("") }
    var latestMsg by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.9f)
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (ar) "طلب عرض — غرفة ${p.roomNumber}" else "Consult Request — Room ${p.roomNumber}",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "${p.fullName} • ${p.attendingDoctorName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (ar) "إغلاق" else "Close")
                }
            }

            ConsultEscalationWorkflowCard(
                initialDraft = draft,
                savedConsultantSchedule = savedConsultantSchedule,
                doctors = doctors,
                onToast = onToast,
                onConsultUpdated = { doc, rep, msg ->
                    latestContacted = doc
                    latestReply = rep
                    latestMsg = msg
                }
            )

            if (onSaveConsultOrder != null) {
                FilledTonalButton(
                    onClick = {
                        onSaveConsultOrder(initialConsultSpecialty, latestContacted, latestReply, latestMsg)
                        onDismiss()
                    },
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (ar) "حفظ العرض في ملف المريض ✓" else "Save Consult to Patient Chart ✓",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
