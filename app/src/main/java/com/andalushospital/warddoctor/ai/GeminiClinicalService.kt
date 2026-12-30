package com.andalushospital.warddoctor.ai

import android.util.Base64
import com.andalushospital.warddoctor.data.entity.FloorConfigEntity
import com.andalushospital.warddoctor.data.entity.PatientEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

/**
 * Direct REST client for Google Gemini Multimodal API (free tier available at aistudio.google.com).
 * Supports both new AQ. Authorization keys and standard AIza keys via x-goog-api-key header.
 * Features:
 * 1) High-precision Handwritten Clinical Paper / Handover Sheet OCR (1..N photos)
 * 2) Bilingual Egyptian Arabic + English Medical Voice Dictation (native audio understanding)
 * 3) Pasted / Typed Clinical Handover Text Parsing
 * 4) On-Call Residents & Consultants Schedule OCR
 * 5) SBAR Handover Polish
 */
class GeminiClinicalService {

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .build()

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private fun sanitizeApiKey(raw: String): String =
        raw.trim().trim('"', '\'').replace("\n", "").replace("\r", "")

    suspend fun listAvailableModels(apiKey: String): Result<List<String>> = withContext(Dispatchers.IO) {
        val cleanKey = sanitizeApiKey(apiKey)
        if (cleanKey.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Please enter your Gemini API key first."))
        }
        runCatching {
            val request = Request.Builder()
                .url("https://generativelanguage.googleapis.com/v1beta/models?pageSize=100")
                .header("x-goog-api-key", cleanKey)
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                val bodyStr = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val errMsg = runCatching {
                        json.parseToJsonElement(bodyStr).jsonObject["error"]
                            ?.jsonObject?.get("message")?.jsonPrimitive?.contentOrNull
                    }.getOrNull()
                    val hint = if (response.code == 401) {
                        " (Note: newly created AQ. keys in AI Studio can take ~1 minute to activate — retry shortly.)"
                    } else ""
                    throw IllegalStateException("Gemini API Error (${response.code}): ${errMsg ?: bodyStr.take(250)}$hint")
                }
                val root = json.parseToJsonElement(bodyStr).jsonObject
                val modelsArr = root["models"]?.jsonArray ?: return@use emptyList()
                val excludedTokens = listOf(
                    "tts", "embedding", "imagen", "veo", "aqa", "live",
                    "transcribe", "decision", "robotics", "image", "nano-banana",
                    "omni", "lyria", "genie", "computer-use"
                )
                modelsArr.mapNotNull { elem ->
                    val obj = elem.jsonObject
                    val methods = obj["supportedGenerationMethods"]?.jsonArray
                        ?.mapNotNull { it.jsonPrimitive.contentOrNull }.orEmpty()
                    if ("generateContent" !in methods) return@mapNotNull null
                    val rawName = obj["name"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                    val id = rawName.removePrefix("models/")
                    if (!id.startsWith("gemini-")) return@mapNotNull null
                    if (excludedTokens.any { it in id.lowercase() }) return@mapNotNull null
                    id
                }.sortedDescending()
            }
        }
    }

    suspend fun testConnection(apiKey: String, model: String): Result<String> = withContext(Dispatchers.IO) {
        val cleanKey = sanitizeApiKey(apiKey)
        if (cleanKey.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Please enter your Gemini API key first."))
        }
        runCatching {
            val payload = buildJsonObject {
                put("contents", buildJsonArray {
                    add(buildJsonObject {
                        put("parts", buildJsonArray {
                            add(buildJsonObject { put("text", "Reply with exactly: OK") })
                        })
                    })
                })
            }
            val cleanModel = model.trim().removePrefix("models/").ifBlank { "gemini-3.8-flash" }
            val text = executeGeminiRequest(cleanKey, cleanModel, payload)
            "Connected to $cleanModel (${text.trim().take(32)})"
        }
    }

    suspend fun analyzeHandwrittenSheets(
        apiKey: String,
        model: String,
        jpegPages: List<ByteArray>,
        activeFloor: FloorConfigEntity,
        allFloors: List<FloorConfigEntity>,
        activeCharts: List<com.andalushospital.warddoctor.data.model.PatientFullChart>,
        focusRoomNumber: Int? = null
    ): Result<AiExtractionResult> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Gemini API key is not configured. Open Settings → AI Setup to add your free key."))
        }
        if (jpegPages.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Capture or select at least one photo of the handover or order sheet."))
        }
        runCatching {
            val prompt = buildClinicalExtractionPrompt(
                mode = "PAPER_SCAN",
                activeFloor = activeFloor,
                allFloors = allFloors,
                activeCharts = activeCharts,
                focusRoomNumber = focusRoomNumber
            )
            val parts = buildJsonArray {
                add(buildJsonObject { put("text", prompt) })
                jpegPages.forEach { bytes ->
                    add(buildJsonObject {
                        put("inline_data", buildJsonObject {
                            put("mime_type", "image/jpeg")
                            put("data", Base64.encodeToString(bytes, Base64.NO_WRAP))
                        })
                    })
                }
            }
            val rawJson = callStructuredJson(apiKey, model, parts)
            parseExtractionJson(rawJson, "PAPER_SCAN")
        }
    }

    suspend fun analyzeVoiceDictation(
        apiKey: String,
        model: String,
        audioBytes: ByteArray,
        mimeType: String = "audio/mp4",
        activeFloor: FloorConfigEntity,
        allFloors: List<FloorConfigEntity>,
        activeCharts: List<com.andalushospital.warddoctor.data.model.PatientFullChart>,
        focusRoomNumber: Int? = null
    ): Result<AiExtractionResult> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Gemini API key is not configured. Open Settings → AI Setup to add your free key."))
        }
        if (audioBytes.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("No audio was recorded."))
        }
        runCatching {
            val prompt = buildClinicalExtractionPrompt(
                mode = "VOICE_DICTATION",
                activeFloor = activeFloor,
                allFloors = allFloors,
                activeCharts = activeCharts,
                focusRoomNumber = focusRoomNumber
            )
            val parts = buildJsonArray {
                add(buildJsonObject { put("text", prompt) })
                add(buildJsonObject {
                    put("inline_data", buildJsonObject {
                        put("mime_type", mimeType)
                        put("data", Base64.encodeToString(audioBytes, Base64.NO_WRAP))
                    })
                })
            }
            val rawJson = callStructuredJson(apiKey, model, parts)
            parseExtractionJson(rawJson, "VOICE_DICTATION")
        }
    }

    suspend fun analyzeClinicalText(
        apiKey: String,
        model: String,
        rawText: String,
        activeFloor: FloorConfigEntity,
        allFloors: List<FloorConfigEntity>,
        activeCharts: List<com.andalushospital.warddoctor.data.model.PatientFullChart>,
        focusRoomNumber: Int? = null
    ): Result<AiExtractionResult> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Gemini API key is not configured. Open Settings → AI Setup to add your free key."))
        }
        if (rawText.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Please enter or paste clinical notes first."))
        }
        runCatching {
            val prompt = buildClinicalExtractionPrompt(
                mode = "TEXT_NOTE",
                activeFloor = activeFloor,
                allFloors = allFloors,
                activeCharts = activeCharts,
                focusRoomNumber = focusRoomNumber
            ) + "\n\nCLINICAL INPUT TEXT:\n$rawText"
            val parts = buildJsonArray {
                add(buildJsonObject { put("text", prompt) })
            }
            val rawJson = callStructuredJson(apiKey, model, parts)
            parseExtractionJson(rawJson, "TEXT_NOTE")
        }
    }

    suspend fun polishSbarHandover(
        apiKey: String,
        model: String,
        rawSbar: String
    ): Result<String> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Gemini API key is not configured."))
        }
        runCatching {
            val payload = buildJsonObject {
                put("contents", buildJsonArray {
                    add(buildJsonObject {
                        put("parts", buildJsonArray {
                            add(buildJsonObject {
                                put(
                                    "text",
                                    """
                                    You are an expert hospital ward physician preparing a crystal-clear, safe shift handover for the incoming doctor.
                                    Refine the SBAR handover below into a tight, ultra-scannable WhatsApp-friendly format.
                                    STRICT RULES:
                                    - Preserve EVERY room number, patient name (keep Arabic names intact), exact vital sign, drug dose, pending lab/rad/blood, allergy, and monitoring task.
                                    - NEVER invent or omit any clinical detail or number.
                                    - Keep Critical, Post-ICU, and OR/Post-Op patients highlighted at the top.
                                    
                                    RAW SBAR:
                                    $rawSbar
                                    """.trimIndent()
                                )
                            })
                        })
                    })
                })
                put("generationConfig", buildJsonObject {
                    put("temperature", 0.1)
                })
            }
            executeGeminiRequest(apiKey, model, payload)
        }
    }

    suspend fun scanDoctorsSchedule(
        apiKey: String,
        model: String,
        jpegPages: List<ByteArray>,
        defaultRole: String = "RESIDENT"
    ): Result<AiResidentScheduleResult> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Gemini API key is not configured. Open Settings → AI Setup first."))
        }
        if (jpegPages.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Please capture or choose a photo of the hospital schedule."))
        }
        runCatching {
            val roleLabel = if (defaultRole == "CONSULTANT") {
                "On-Call Consultants / Specialists (الاستشاريين — لطلبات العرض)"
            } else {
                "On-Call Residents / Registrars (جدول النواب النبطشيين)"
            }
            val prompt = """
                You are extracting an Egyptian hospital's daily $roleLabel schedule from the attached photo(s) (printed table, WhatsApp screenshot, or handwritten list).
                Extract EVERY doctor row accurately — note that a single specialty often has MULTIPLE consultants listed (1st call, 2nd call, backup), so preserve ALL of them in order!
                - Preserve full names accurately (prefix with "Dr. " or keep Arabic name clearly as written).
                - Map each specialty clearly (Internal Medicine, General Surgery, Post-ICU, ICU, Urology, OB/GYN, Orthopedics, Cardiology, Neurology, Pulmonology, Nephrology, ENT, Pediatrics, Anesthesia, Vascular, etc. — or custom label if unique).
                - Extract exact Egyptian phone numbers (010..., 011..., 012..., 015...) or internal extensions WITHOUT guessing digits! If any digit is blurry, set confidence = "LOW_VERIFY".
                - Set role to "$defaultRole" unless a row clearly specifies otherwise.

                RETURN STRICT JSON ONLY:
                {
                  "shiftDateDetected": "string",
                  "notes": "string",
                  "residents": [
                    {
                      "name": "string",
                      "specialty": "string",
                      "phone": "string",
                      "role": "$defaultRole",
                      "notes": "string",
                      "confidence": "HIGH | MEDIUM | LOW_VERIFY"
                    }
                  ]
                }
            """.trimIndent()

            val parts = buildJsonArray {
                add(buildJsonObject { put("text", prompt) })
                jpegPages.forEach { bytes ->
                    add(buildJsonObject {
                        put("inline_data", buildJsonObject {
                            put("mime_type", "image/jpeg")
                            put("data", Base64.encodeToString(bytes, Base64.NO_WRAP))
                        })
                    })
                }
            }
            val raw = callStructuredJson(apiKey, model, parts)
            val cleaned = extractJsonObject(raw)
            json.decodeFromString(AiResidentScheduleResult.serializer(), cleaned)
        }
    }

    private fun callStructuredJson(
        apiKey: String,
        model: String,
        parts: JsonArray
    ): String {
        val payload = buildJsonObject {
            put("contents", buildJsonArray {
                add(buildJsonObject {
                    put("role", "user")
                    put("parts", parts)
                })
            })
            put("generationConfig", buildJsonObject {
                put("temperature", 0.05)
                put("responseMimeType", "application/json")
            })
        }
        return executeGeminiRequest(apiKey, model, payload)
    }

    private fun executeGeminiRequest(
        apiKey: String,
        model: String,
        payload: JsonObject
    ): String {
        val cleanKey = sanitizeApiKey(apiKey)
        val cleanModel = model.trim().removePrefix("models/").ifBlank { "gemini-3.8-flash" }
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$cleanModel:generateContent"
        val request = Request.Builder()
            .url(url)
            .header("x-goog-api-key", cleanKey)
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        client.newCall(request).execute().use { response ->
            val bodyStr = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val errMsg = runCatching {
                    json.parseToJsonElement(bodyStr).jsonObject["error"]
                        ?.jsonObject?.get("message")?.jsonPrimitive?.contentOrNull
                }.getOrNull()
                val hint = when (response.code) {
                    404 -> " (Tip: Open Settings -> Clinical AI Setup and tap 'Test & Auto-Match' or 'Fetch My Models'.)"
                    401 -> " (Tip: Newly created AQ. keys in AI Studio can take ~1 minute to activate — wait briefly and retry.)"
                    else -> ""
                }
                throw IllegalStateException("Gemini API Error (${response.code}): ${errMsg ?: bodyStr.take(250)}$hint")
            }
            val root = json.parseToJsonElement(bodyStr).jsonObject
            val candidates = root["candidates"]?.jsonArray
                ?: throw IllegalStateException("Gemini returned no candidates.")
            val first = candidates.firstOrNull()?.jsonObject
                ?: throw IllegalStateException("Gemini returned empty response.")
            val respParts = first["content"]?.jsonObject?.get("parts")?.jsonArray
                ?: throw IllegalStateException("Gemini response had no content parts.")
            val nonThoughtParts = respParts.filter {
                it.jsonObject["thought"]?.jsonPrimitive?.booleanOrNull != true
            }
            val effectiveParts = nonThoughtParts.ifEmpty { respParts }
            return effectiveParts.mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull }
                .joinToString("\n")
                .trim()
        }
    }

    internal fun parseExtractionJson(rawResponse: String, sourceMode: String): AiExtractionResult {
        val cleaned = extractJsonObject(rawResponse)
        val parsed = json.decodeFromString(AiExtractionResult.serializer(), cleaned)
        return parsed.copy(sourceMode = sourceMode)
    }

    private fun extractJsonObject(text: String): String {
        val trimmed = text.trim()
            .removePrefix("```json")
            .removePrefix("```JSON")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val start = trimmed.indexOf('{')
        val end = trimmed.lastIndexOf('}')
        return if (start >= 0 && end > start) trimmed.substring(start, end + 1) else trimmed
    }

    private fun buildClinicalExtractionPrompt(
        mode: String,
        activeFloor: FloorConfigEntity,
        allFloors: List<FloorConfigEntity>,
        activeCharts: List<com.andalushospital.warddoctor.data.model.PatientFullChart>,
        focusRoomNumber: Int?
    ): String {
        val rosterText = if (activeCharts.isEmpty()) {
            "No patients currently recorded on ${activeFloor.title}."
        } else {
            activeCharts.joinToString("\n") { c ->
                val p = c.patient
                val meds = c.activeDrugSheet.joinToString(", ") { "${it.drugName} ${it.dose} ${it.frequency}".trim() }
                val pending = c.pendingOrders.joinToString(", ") { "${it.category.shortLabel}:${it.title}" }
                val openT = c.openTasks.joinToString(", ") { it.title }
                buildString {
                    append("- Room ${p.roomNumber}: ${p.fullName} | ${p.age}${p.gender.shortLabel} | ${c.displaySpecialty}")
                    if (p.isPostIcu) append(" [POST-ICU]")
                    append(" | Dr: ${p.attendingDoctorName} | Dx: ${p.primaryDiagnosis}")
                    if (meds.isNotBlank()) append(" | Active Meds: [$meds]")
                    if (pending.isNotBlank()) append(" | Pending Orders: [$pending]")
                    if (openT.isNotBlank()) append(" | Open Tasks: [$openT]")
                }
            }
        }

        val floorLayout = allFloors.joinToString("; ") { "${it.title}: rooms ${it.roomRangeLabel}" }
        val focusNote = if (focusRoomNumber != null) {
            "IMPORTANT: The doctor initiated this specifically for Room $focusRoomNumber. Unless the input explicitly switches to another room, assign entries to Room $focusRoomNumber."
        } else {
            "The input may reference ONE or MULTIPLE rooms on ${activeFloor.title} (rooms ${activeFloor.roomRangeLabel}). Match each item carefully by spoken/written room number (e.g., 504, 'خمسة زيرو أربعة', 'أوضة 4' -> ${activeFloor.roomBase + 4}) OR by patient name from the active roster."
        }

        val modeDirective = when (mode) {
            "PAPER_SCAN" -> """
                TASK: Carefully examine the attached handwritten/printed hospital paper sheet photo(s) (shift handover sheet, doctor order sheet, post-op order sheet, drug sheet, once sheet, or lab/radiology notes).
                HANDWRITING PRECISION RULES:
                - Read EVERY tiny detail, margin note, arrow, circled lab value, check mark, underlined medication, and doctor shorthand (Egyptian hospital conventions: C/O, O/E, BP, HR, SpO2, RBS, GCS 15/13/10 DCL, NPO, IV, IM, SC, PO, Neb, OD, BD, TDS, QID, q6h, q8h, q12h, STAT, Once, PRN, Post-ICU, Post-Op, Pre-Op, UOP, CBC, RFT, LFT, ABG, CXR, ECG, Echo, PRBCs, FFP, DJ stent, Foley, Drain, and common Egyptian brand/generic drugs like Perfalgan, Controloc, Clexane, Lasix, Unasyn, Ketolac, Zofran, Augmentin, Ceftriaxone, Farcolin, Atrovent, Solu-Medrol, Actrapid, Lantus, Plavix, Meropenem).
                - Put a complete line-by-line transcription of the sheet in `transcriptOrOcrSummary`.
            """.trimIndent()
            "VOICE_DICTATION" -> """
                TASK: Listen carefully to the attached voice recording by an Egyptian hospital ward doctor.
                BILINGUAL CODE-SWITCHING RULES:
                - The doctor speaks natural Egyptian Arabic freely mixed with English medical terminology (e.g. "غرفة خمسمية وواحد عم أحمد ضغطه مية وستين على مية واديناله Lasix 40mg IV في شيت الـ Once وكلمت دكتور خالد قال نعمل Troponin و ECG ونتابع الضغط بعد ساعة").
                - Put an accurate verbatim bilingual transcript in `transcriptOrOcrSummary`.
                - Convert spoken Arabic numbers into exact numeric values (e.g. "مية وعشرين على تمانين" -> bpSystolic: 120, bpDiastolic: 80; "غرفة خمسة زيرو أربعة" -> roomNumber: 504; "أوضة أربعة" on Floor 5 -> 504).
                - Resolve patient names spoken in Arabic (even partial names like "عم أحمد" or "مدام فاطمة") against the Active Floor Roster below.
            """.trimIndent()
            else -> """
                TASK: Parse the clinical handover / shift note text (Arabic, English, or mixed) into exact structured room updates.
                Put a brief summary of parsed input in `transcriptOrOcrSummary`.
            """.trimIndent()
        }

        return """
            You are a clinical medical documentation AI assisting a Ward Doctor (طبيب دور) at an Egyptian hospital.
            $modeDirective

            PATIENT SAFETY IS LIFE-OR-DEATH ("حياة بني آدمين"):
            1. NEVER guess, hallucinate, or invent a medication name, dose, unit, route, frequency, vital sign, or room number.
            2. If ANY handwriting, spoken word, drug dose, frequency, or room number is smudged, ambiguous, cut off, or even slightly uncertain:
               - Set `confidence` to "LOW_VERIFY"
               - Write a clear clinical alert in `warningNote` (e.g., "Handwriting unclear: dose could be 40mg or 400mg — VERIFY ON ORIGINAL SHEET")
               - Include exact raw reading in `verbatimText`.
            3. Correctly separate medications into:
               - "DRUG_SHEET" = standing / regular / recurring orders (OD, BD, TDS, q6h, q8h, q12h, infusions, sliding scale)
               - "ONCE_SHEET" = single-dose / STAT / one-time orders ("once", "مرة واحدة", "وانس", "STAT", bolus)
            4. Correctly categorize clinical requests into:
               - "LAB" (CBC, RFT, LFT, Electrolytes, ABG, Troponin, CRP, INR, RBS, Cultures, etc.)
               - "RADIOLOGY" (X-Ray, CXR, US, CT, MRI, ECG, Echo, Doppler)
               - "BLOOD" (Packed RBCs, FFP, Platelets, Grouping & Cross-Match)
               - "CONSULT" (Cardiology, Nephrology, ICU, Anesthesia, etc.)
            5. EDITING / UPDATING EXISTING PATIENT DATA:
               - If the doctor explicitly asks to EDIT, CORRECT, or CHANGE an already-recorded value ("عدّل التشخيص", "صحح وقت نزول العمليات", "الحالة مش NPO خلاص", "غيّر الدكتور"), set `overwriteExistingFields: true` and provide ONLY the fields to change!
               - If the doctor asks to STOP an existing medication ("وقّف الـ Clexane"), add the drug name to `medicationsToStop`.
               - If the doctor asks to CHANGE the dose/route/frequency of an existing medication ("عدّل جرعة الـ Lasix لـ 20mg"), add an entry in `medicationEdits`.
               - If the doctor reports a RESULT or STATUS UPDATE for an EXISTING pending Lab/Rad/Blood/Consult ("نتيجة التروبونين طلعت سلبية", "دكتور القلب رد وقال هيمر الساعة 6", "كيس الدم خلص الساعة 6 ونص"), put it in `orderUpdates` instead of creating a duplicate order!
               - If the doctor says an open task/reminder is finished, put keywords in `completeTasksMatching`.
            6. CRITICAL — EXACT CLINICAL TIMESTAMPS & DURATIONS:
               - Current local clock time right now is: ${com.andalushospital.warddoctor.domain.ClinicalTimeUtils.formatTime24(System.currentTimeMillis())} (${com.andalushospital.warddoctor.domain.ClinicalTimeUtils.formatTime12(System.currentTimeMillis())}).
               - Convert any spoken/written time ("الساعة 10 الصبح", "اتنين ونص الضهر", "من 4 لـ 6 ونص", "من نص ساعة") into 24-hour "HH:mm" in the corresponding time fields.
            7. Preserve Arabic patient names in Arabic and write clinical terms clearly in English.

            HOSPITAL CONTEXT:
            - Active Floor: ${activeFloor.title} (Rooms ${activeFloor.roomRangeLabel}, prefix ${activeFloor.roomBase})
            - All Hospital Floors: $floorLayout
            - $focusNote

            ACTIVE FLOOR ROSTER (WITH EXISTING ACTIVE MEDS, PENDING ORDERS & TASKS):
            $rosterText

            RETURN STRICT JSON ONLY matching this exact schema (no markdown fences, no extra prose):
            {
              "sourceMode": "$mode",
              "transcriptOrOcrSummary": "string",
              "globalWarnings": ["string"],
              "roomUpdates": [
                {
                  "roomNumber": 501,
                  "roomNumberRaw": "501",
                  "overwriteExistingFields": false,
                  "patientName": "string or null",
                  "age": 60,
                  "gender": "MALE | FEMALE | null",
                  "specialty": "INTERNAL_MEDICINE | GENERAL_SURGERY | POST_ICU | UROLOGY | OB_GYN | ORTHOPEDICS | CARDIOLOGY | NEUROLOGY | PULMONOLOGY | NEPHROLOGY | ENT | VASCULAR | ONCOLOGY | PEDIATRICS | custom label | null",
                  "isPostIcu": true,
                  "attendingDoctor": "string or null",
                  "residentDoctor": "string or null",
                  "diagnosis": "string or null",
                  "careStatus": "ADMITTED | PRE_OP | IN_OR | POST_OP | DISCHARGE_PLANNED | null",
                  "acuity": "STABLE | WATCH | CRITICAL | null",
                  "allergies": "string or null",
                  "comorbidities": "string or null",
                  "isNpo": false,
                  "admittedTime": "HH:mm or null",
                  "sentToOrTime": "HH:mm or null",
                  "returnedFromOrTime": "HH:mm or null",
                  "historyNote": "string or null",
                  "examNote": "string or null",
                  "linesDrainsNote": "string or null",
                  "vitals": {
                    "bpSystolic": 140,
                    "bpDiastolic": 90,
                    "heartRate": 96,
                    "spo2": 95,
                    "oxygenSupport": "ROOM_AIR | NASAL_CANNULA | FACE_MASK | NON_REBREATHER | HIGH_FLOW",
                    "oxygenLiters": 2.0,
                    "temperature": 37.5,
                    "respiratoryRate": 20,
                    "rbs": 180,
                    "gcs": 15,
                    "avpu": "ALERT | CONFUSION | VOICE | PAIN | UNRESPONSIVE",
                    "painScore": 3,
                    "urineOutputNote": "string or null",
                    "recordedTime": "HH:mm or null",
                    "notes": "string or null",
                    "confidence": "HIGH | MEDIUM | LOW_VERIFY",
                    "warningNote": "string or null"
                  },
                  "medications": [
                    {
                      "sheetType": "DRUG_SHEET | ONCE_SHEET",
                      "drugName": "string",
                      "dose": "string",
                      "route": "IV | IM | SC | PO | Neb | Infusion | Topical",
                      "frequency": "OD | BD | TDS | QID | q6h | q8h | q12h | ONCE | PRN",
                      "indication": "string",
                      "orderedBy": "string",
                      "givenTime": "HH:mm or null",
                      "verbatimText": "string",
                      "confidence": "HIGH | MEDIUM | LOW_VERIFY",
                      "warningNote": "string or null"
                    }
                  ],
                  "medicationsToStop": ["string"],
                  "medicationEdits": [
                    {
                      "drugNameMatch": "string",
                      "newDose": "string or null",
                      "newRoute": "string or null",
                      "newFrequency": "string or null",
                      "note": "string or null"
                    }
                  ],
                  "orders": [
                    {
                      "category": "LAB | RADIOLOGY | BLOOD | CONSULT",
                      "title": "string",
                      "details": "string",
                      "urgency": "ROUTINE | URGENT | STAT",
                      "resultSummary": "string",
                      "orderedBy": "string",
                      "orderedTime": "HH:mm or null",
                      "startedTime": "HH:mm or null",
                      "endedTime": "HH:mm or null",
                      "verbatimText": "string",
                      "confidence": "HIGH | MEDIUM | LOW_VERIFY",
                      "warningNote": "string or null"
                    }
                  ],
                  "orderUpdates": [
                    {
                      "orderTitleMatch": "string",
                      "newStatus": "IN_PROGRESS | RESULT_READY | COMPLETED | null",
                      "resultSummary": "string or null",
                      "isCritical": false,
                      "endedTime": "HH:mm or null",
                      "consultDoctorName": "string or null",
                      "consultCallOutcome": "No Answer | Answered — Will Visit | Seen | null",
                      "consultExpectedVisit": "string or null"
                    }
                  ],
                  "events": [
                    {
                      "eventType": "COMPLAINT | COMPLICATION | DOCTOR_CALL | DOCTOR_VISIT | NURSING_ALERT | POST_OP_RETURN | HANDOVER_NOTE | PROCEDURE",
                      "severity": "INFO | WARNING | CRITICAL",
                      "title": "string",
                      "details": "string",
                      "contactedPerson": "string",
                      "contactMode": "Phone Call | WhatsApp | In-Person Round | Emergency Bedside | empty",
                      "doctorResponse": "string",
                      "eventTime": "HH:mm or null",
                      "endTime": "HH:mm or null",
                      "confidence": "HIGH | MEDIUM | LOW_VERIFY",
                      "warningNote": "string or null"
                    }
                  ],
                  "tasks": [
                    {
                      "title": "string",
                      "details": "string",
                      "category": "VITALS_FOLLOWUP | POST_OP_CHECK | LAB_FOLLOWUP | RAD_FOLLOWUP | BLOOD_FOLLOWUP | PAPERWORK | DOCTOR_CALLBACK | GENERAL",
                      "dueInMinutes": 60,
                      "isUrgent": false,
                      "confidence": "HIGH | MEDIUM | LOW_VERIFY",
                      "warningNote": "string or null"
                    }
                  ],
                  "completeTasksMatching": ["string"],
                  "confidence": "HIGH | MEDIUM | LOW_VERIFY",
                  "warningNote": "string or null"
                }
              ]
            }
            Omit null vitals objects when no vitals are mentioned for a room. Include every extracted room in `roomUpdates`.
        """.trimIndent()
    }
}
