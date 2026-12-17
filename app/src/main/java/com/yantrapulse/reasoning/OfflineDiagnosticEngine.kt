package com.yantrapulse.reasoning

import com.yantrapulse.dsp.FaultClass
import com.yantrapulse.dsp.MachineCategory
import com.yantrapulse.dsp.ScanDiagnosis
import com.yantrapulse.dsp.UrgencyLevel
import kotlinx.serialization.Serializable

@Serializable
data class RepairCostInr(
    val partsMin: Int,
    val partsMax: Int,
    val laborMin: Int,
    val laborMax: Int,
    val fairTotalNote: String
)

@Serializable
data class DiagnosticReport(
    val summaryEn: String,
    val summaryHi: String,
    val rootCauseEn: String,
    val rootCauseHi: String,
    val urgency: UrgencyLevel,
    val diyChecksEn: List<String>,
    val diyChecksHi: List<String>,
    val technicianBriefEn: String,
    val technicianBriefHi: String,
    val fairCostInr: RepairCostInr,
    val generatedBy: String
)

/**
 * 100% Offline, deterministic <5ms diagnostic & fair Indian repair cost engine.
 * Adapts tone, explanation, DIY checks, and repair guidance dynamically to:
 *   1) Health Score Tier (Healthy 80+ / Monitor 60-79 / Service Soon 35-59 / Critical 0-34)
 *   2) Specific MachineCategory (Fridge vs Fan vs Pump vs AC vs Washer vs Two-Wheeler)
 *   3) Primary FaultClass
 * Uses plain, everyday language with zero engineering jargon.
 */
object OfflineDiagnosticEngine {

    fun generate(
        category: MachineCategory,
        diagnosis: ScanDiagnosis,
        modelText: String? = null,
        ledBlinkCount: Int = 0
    ): DiagnosticReport {
        val score = diagnosis.healthScore
        val fault = diagnosis.primaryFault
        val modelPrefixEn = if (!modelText.isNullOrBlank()) "[$modelText] " else ""
        val ledNoteEn = if (ledBlinkCount >= 2) " ($ledBlinkCount indicator blinks spotted)" else ""
        val ledNoteHi = if (ledBlinkCount >= 2) " (इंडिकेटर लाइट $ledBlinkCount बार झपकी)" else ""

        // Tier 1: Healthy (80-100) or harmless mains hum
        if (score >= 80 || fault == FaultClass.HEALTHY || fault == FaultClass.ELECTRICAL_HUM_ONLY) {
            return buildHealthyReport(category, score, fault, modelPrefixEn, ledNoteEn, ledNoteHi)
        }

        // Tier 2 / 3 / 4: Fault or Monitor (0-79), adapted to score severity + machine type
        val isMonitor = score >= 60
        val isCritical = score < 35
        val cost = fairCostTable(category, fault, isMonitor)

        val (summaryEn, summaryHi, causeEn, causeHi) = buildFaultNarrative(
            category = category,
            fault = fault,
            score = score,
            isMonitor = isMonitor,
            isCritical = isCritical,
            modelPrefixEn = modelPrefixEn,
            ledNoteEn = ledNoteEn,
            ledNoteHi = ledNoteHi
        )

        val (diyEn, diyHi) = buildDiyChecks(category, fault, isMonitor)
        val (techEn, techHi) = buildTechnicianBrief(category, fault, isMonitor)

        return DiagnosticReport(
            summaryEn = summaryEn,
            summaryHi = summaryHi,
            rootCauseEn = causeEn,
            rootCauseHi = causeHi,
            urgency = diagnosis.urgency,
            diyChecksEn = diyEn,
            diyChecksHi = diyHi,
            technicianBriefEn = techEn,
            technicianBriefHi = techHi,
            fairCostInr = cost,
            generatedBy = "Instant On-Device Check"
        )
    }

    private fun buildHealthyReport(
        category: MachineCategory,
        score: Int,
        fault: FaultClass,
        modelPrefixEn: String,
        ledNoteEn: String,
        ledNoteHi: String
    ): DiagnosticReport {
        val isHum = fault == FaultClass.ELECTRICAL_HUM_ONLY
        val summaryEn = when {
            isHum -> "${modelPrefixEn}Your ${category.displayName.lowercase()} is running fine — only a normal power hum was heard.$ledNoteEn"
            category == MachineCategory.REFRIGERATOR -> "${modelPrefixEn}Your refrigerator is running smoothly with normal cooling vibration (Score $score/100).$ledNoteEn"
            else -> "${modelPrefixEn}Your ${category.displayName.lowercase()} is running smoothly and looks healthy (Score $score/100).$ledNoteEn"
        }
        val summaryHi = when {
            isHum -> "आपका ${category.hindiName} बिल्कुल ठीक चल रहा है — केवल बिजली की सामान्य गुंजन है।$ledNoteHi"
            else -> "आपका ${category.hindiName} बिल्कुल सही और संतुलित चल रहा है (स्कोर $score/100)।$ledNoteHi"
        }
        val causeEn = when {
            isHum -> "The mild hum is normal electrical sound; moving parts and mounts are steady."
            category == MachineCategory.REFRIGERATOR -> "Compressor vibration and cooling airflow are within normal quiet limits."
            else -> "No unusual shaking, rattling, or rubbing sounds were detected."
        }
        val causeHi = "कोई असामान्य झटका, खड़खड़ाहट या घिसाव नहीं मिला।"

        val diyEn = when (category) {
            MachineCategory.REFRIGERATOR -> listOf(
                "No repair needed. Keep a few inches of breathing space behind the fridge.",
                "Save this as your Healthy Reference to spot changes later."
            )
            MachineCategory.FAN -> listOf(
                "No repair needed. Wipe dust off the blades every few weeks to keep it balanced.",
                "Save this as your Healthy Reference for future checks."
            )
            else -> listOf(
                "No repair needed. Keep air vents and outer covers clean.",
                "Save this scan as your Healthy Reference to track wear over time."
            )
        }
        val diyHi = listOf(
            "अभी किसी रिपेयर की जरूरत नहीं है। मशीन और वेंट्स साफ रखें।",
            "भविष्य की तुलना के लिए इसे 'Healthy Reference' के रूप में सेव करें।"
        )

        return DiagnosticReport(
            summaryEn = summaryEn,
            summaryHi = summaryHi,
            rootCauseEn = causeEn,
            rootCauseHi = causeHi,
            urgency = UrgencyLevel.SAFE,
            diyChecksEn = diyEn,
            diyChecksHi = diyHi,
            technicianBriefEn = "No technician visit needed right now.",
            technicianBriefHi = "अभी किसी मैकेनिक को बुलाने की जरूरत नहीं है।",
            fairCostInr = RepairCostInr(0, 0, 0, 0, "No repair needed."),
            generatedBy = "Instant On-Device Check"
        )
    }

    private data class Narrative(
        val summaryEn: String,
        val summaryHi: String,
        val causeEn: String,
        val causeHi: String
    )

    private fun buildFaultNarrative(
        category: MachineCategory,
        fault: FaultClass,
        score: Int,
        isMonitor: Boolean,
        isCritical: Boolean,
        modelPrefixEn: String,
        ledNoteEn: String,
        ledNoteHi: String
    ): Narrative {
        val severityEn = when {
            isMonitor -> "Mild"
            isCritical -> "Heavy"
            else -> "Noticeable"
        }
        val severityHi = when {
            isMonitor -> "हल्का"
            isCritical -> "तेज"
            else -> "स्पष्ट"
        }

        return when (fault) {
            FaultClass.ROTOR_UNBALANCE -> when (category) {
                MachineCategory.REFRIGERATOR -> Narrative(
                    "${modelPrefixEn}$severityEn wobble detected near your refrigerator's rear fan or compressor ($score/100).$ledNoteEn",
                    "फ्रिज के पिछले हिस्से में $severityHi कंपन पाया गया है ($score/100)।$ledNoteHi",
                    if (isMonitor) "The fridge may be slightly uneven on the floor, or the rear fan has light dust buildup."
                    else "Uneven compressor rubber mounts or an off-balance rear cooling fan is shaking the body.",
                    "फ्रिज की सतह असमान होने या पीछे के पंखे/रबर पैड में असंतुलन से कंपन हो रहा है।"
                )
                MachineCategory.WASHING_MACHINE -> Narrative(
                    "${modelPrefixEn}$severityEn drum wobble detected during spin ($score/100).$ledNoteEn",
                    "वॉशिंग मशीन के ड्रम में $severityHi असंतुलन (झटका) है ($score/100)।$ledNoteHi",
                    if (isMonitor) "Clothes may be bunched on one side, or the machine feet need leveling."
                    else "Worn drum shock absorbers or uneven load is causing heavy side-to-side shaking.",
                    "कपड़े एक तरफ इकट्ठा होने या ड्रम के शॉक एब्जॉर्बर कमजोर होने से कंपन हो रहा है।"
                )
                else -> Narrative(
                    "${modelPrefixEn}$severityEn wobbling detected in your ${category.displayName.lowercase()} ($score/100).$ledNoteEn",
                    "आपके ${category.hindiName} में $severityHi असंतुलन (Wobble) मिला है ($score/100)।$ledNoteHi",
                    if (isMonitor) "Light dust buildup on the blades or a slightly loose base may be causing mild shake."
                    else "Uneven weight on the spinning blades or rotor is making the unit shake more than normal.",
                    "घूमने वाले ब्लेड पर धूल जमने या रोटर असंतुलन से मशीन हिल रही है।"
                )
            }

            FaultClass.MECHANICAL_LOOSENESS -> Narrative(
                "${modelPrefixEn}$severityEn rattling or loose part vibration on your ${category.displayName.lowercase()} ($score/100).$ledNoteEn",
                "आपके ${category.hindiName} में $severityHi खड़खड़ाहट या ढीले हिस्से का कंपन है ($score/100)।$ledNoteHi",
                if (isMonitor) "A few outer screws, panels, or rubber feet may have loosened slightly over time."
                else "Loose mounting bolts, worn rubber pads, or a shaking outer frame is causing loud rattle.",
                "ढीले स्क्रू, घिसे हुए रबर पैड या बाहरी बॉडी के ढीलेपन से आवाज़ आ रही है।"
            )

            FaultClass.BEARING_WEAR -> when (category) {
                MachineCategory.REFRIGERATOR -> Narrative(
                    "${modelPrefixEn}$severityEn knocking or rough vibration from your refrigerator ($score/100).$ledNoteEn",
                    "फ्रिज के पीछे से $severityHi खटखट या रूखा कंपन महसूस हुआ ($score/100)।$ledNoteHi",
                    if (isMonitor) "Early wear in the rear condenser fan or aging rubber compressor cushions."
                    else "Dry rear fan motor or hardened compressor mounts are causing sharp vibrations. Getting it checked prevents bigger damage.",
                    "पीछे के कूलिंग फैन या कंप्रेसर के रबर माउंट सूखने/घिसाव से तेज झटके आ रहे हैं।"
                )
                else -> Narrative(
                    "${modelPrefixEn}$severityEn rough vibration — likely worn motor bearings ($score/100).$ledNoteEn",
                    "मोटर में $severityHi घिसाव (बेयरिंग की दिक्कत) के संकेत हैं ($score/100)।$ledNoteHi",
                    if (isMonitor) "The motor bearings are starting to dry out, creating small rough pulses."
                    else "Dry or worn motor bearings are creating sharp internal jolts. Replacing them early saves the motor.",
                    "मोटर के बेयरिंग सूखने या घिसने से अंदर झटके आ रहे हैं; समय पर बदलने से मोटर बचेगी।"
                )
            }

            FaultClass.FRICTION_CAVITATION -> when (category) {
                MachineCategory.WATER_PUMP -> Narrative(
                    "${modelPrefixEn}$severityEn hissing or air-lock noise in your water pump ($score/100).$ledNoteEn",
                    "पानी की मोटर में $severityHi घर्षण या हवा फंसने (Air-lock) की आवाज़ है ($score/100)।$ledNoteHi",
                    "Air trapped in the suction pipe or a dry pump seal is causing rough high-pitched noise.",
                    "पाइप में हवा फंसने या वाटर सील सूखने से तेज घर्षण की आवाज़ आ रही है।"
                )
                else -> Narrative(
                    "${modelPrefixEn}$severityEn rubbing or scraping sound on your ${category.displayName.lowercase()} ($score/100).$ledNoteEn",
                    "आपके ${category.hindiName} में $severityHi रगड़ या घर्षण की आवाज़ पाई गई है ($score/100)।$ledNoteHi",
                    if (isMonitor) "A fan guard, belt, or cover may be lightly brushing against a moving part."
                    else "A dry seal, worn belt, or outer guard is rubbing against spinning parts.",
                    "जाली, कवर या सील किसी घूमते हिस्से से रगड़ खा रही है।"
                )
            }

            else -> Narrative(
                "${modelPrefixEn}Your ${category.displayName.lowercase()} looks healthy ($score/100).$ledNoteEn",
                "आपका ${category.hindiName} स्वस्थ है ($score/100)।$ledNoteHi",
                "Vibration and sound are within safe limits.",
                "कंपन और आवाज़ सामान्य सीमा में हैं।"
            )
        }
    }

    private fun buildDiyChecks(
        category: MachineCategory,
        fault: FaultClass,
        isMonitor: Boolean
    ): Pair<List<String>, List<String>> {
        if (category == MachineCategory.REFRIGERATOR) {
            return listOf(
                "Check that all 4 fridge feet sit flat on the floor and nothing is rattling on top or behind.",
                "Pull the fridge slightly forward to ensure the rear copper pipes aren't touching the wall.",
                if (isMonitor) "Re-scan in a few days to see if the vibration stays steady."
                else "If knocking continues, book a quick technician check for the rear fan or compressor mounts."
            ) to listOf(
                "जांचें कि फ्रिज के चारों पैर फर्श पर बराबर टिके हों और ऊपर या पीछे कोई चीज़ टकरा न रही हो।",
                "सुनिश्चित करें कि पीछे की पाइप दीवार से न सट रही हो।",
                if (isMonitor) "कुछ दिनों बाद दोबारा जांच करें।" else "यदि खटखट जारी रहे तो पीछे के फैन या रबर माउंट की जांच कराएं।"
            )
        }
        return when (fault) {
            FaultClass.ROTOR_UNBALANCE -> listOf(
                "Switch OFF power completely before touching any moving parts.",
                "Clean dust or debris off blades/drum and ensure the base sits level."
            ) to listOf(
                "जांच से पहले बिजली का स्विच पूरी तरह बंद करें।",
                "ब्लेड पर जमी धूल साफ करें और मशीन को समतल जगह पर रखें।"
            )
            FaultClass.MECHANICAL_LOOSENESS -> listOf(
                "Unplug the machine and gently tighten visible outer screws, brackets, or stands.",
                "Check that rubber anti-vibration pads underneath are intact."
            ) to listOf(
                "प्लग निकालकर बाहरी स्क्रू, ब्रैकेट और स्टैंड टाइट करें।",
                "नीचे लगे रबर पैड की स्थिति जांचें।"
            )
            FaultClass.BEARING_WEAR -> listOf(
                if (isMonitor) "Avoid running continuously at top speed until checked." else "Limit heavy use until serviced to avoid motor overheating.",
                "Never pour water or cooking oil onto sealed motor parts."
            ) to listOf(
                "सर्विस होने तक मशीन को लगातार फुल स्पीड पर न चलाएं।",
                "मोटर के अंदर पानी या खाने का तेल न डालें।"
            )
            FaultClass.FRICTION_CAVITATION -> listOf(
                if (category == MachineCategory.WATER_PUMP) "Check the suction pipe for air leaks and prime the pump with water."
                else "Switch off and check if the outer grill or cover is touching the blades.",
                "Clear any stuck thread, leaves, or debris near the shaft."
            ) to listOf(
                if (category == MachineCategory.WATER_PUMP) "पाइप में हवा रिसाव जांचें और पंप में पानी भरकर चलाएं।"
                else "स्विच बंद करके देखें कि जाली या कवर ब्लेड से टकरा तो नहीं रहा।",
                "शाफ्ट के पास फंसी गंदगी साफ करें।"
            )
            else -> listOf("No action needed.") to listOf("किसी कार्रवाई की जरूरत नहीं है।")
        }
    }

    private fun buildTechnicianBrief(
        category: MachineCategory,
        fault: FaultClass,
        isMonitor: Boolean
    ): Pair<String, String> {
        if (category == MachineCategory.REFRIGERATOR) {
            return (if (isMonitor) {
                "Optional check: inspect rear condenser fan and compressor rubber grommets. Gas refill or new compressor is NOT needed."
            } else {
                "Ask technician to check compressor rubber mounts, rear fan bush, and tubing clearance first — avoid unnecessary gas/compressor replacement."
            }) to "मैकेनिक से पहले पीछे के कूलिंग फैन और कंप्रेसर के रबर माउंट चेक कराएं; पूरा कंप्रेसर या गैस बदलने की जरूरत नहीं है।"
        }
        return when (fault) {
            FaultClass.ROTOR_UNBALANCE -> "Ask for blade/drum balancing or cleaning only — motor coil does NOT need rewinding." to
                "केवल ब्लेड/ड्रम की सफाई और बैलेंसिंग कराएं; मोटर वाइंडिंग की जरूरत नहीं है।"
            FaultClass.MECHANICAL_LOOSENESS -> "Ask technician to tighten mounting bolts, brackets, and replace worn rubber dampers." to
                "माउंटिंग बोल्ट, ब्रैकेट टाइट कराएं और घिसे रबर डैम्पर बदलवाएं।"
            FaultClass.BEARING_WEAR -> "Ask technician to replace the shaft bearings and re-grease. Prevents costly motor burnout." to
                "केवल मोटर के बेयरिंग बदलवाएं और ग्रीस कराएं। इससे महंगी मोटर जलने से बचेगी।"
            FaultClass.FRICTION_CAVITATION -> "Inspect mechanical seal, shroud clearance, or suction valve; full unit replacement is unnecessary." to
                "मैकेनिकल सील, कवर क्लियरेंस या सक्शन वॉल्व चेक कराएं; पूरी मशीन बदलने की जरूरत नहीं है।"
            else -> "No technician visit needed." to "मैकेनिक की आवश्यकता नहीं है।"
        }
    }

    private fun fairCostTable(
        category: MachineCategory,
        fault: FaultClass,
        isMonitor: Boolean
    ): RepairCostInr {
        if (fault == FaultClass.HEALTHY || fault == FaultClass.ELECTRICAL_HUM_ONLY) {
            return RepairCostInr(0, 0, 0, 0, "No repair needed.")
        }
        if (isMonitor) {
            return RepairCostInr(0, 250, 150, 350, "Optional basic inspection & tightening only.")
        }
        return when (category) {
            MachineCategory.FAN -> when (fault) {
                FaultClass.ROTOR_UNBALANCE -> RepairCostInr(0, 350, 150, 250, "Cleaning or blade replacement; motor coil safe.")
                FaultClass.BEARING_WEAR -> RepairCostInr(120, 260, 200, 350, "Motor bearing set + labor.")
                else -> RepairCostInr(50, 250, 150, 300, "Stand/bush tightening or capacitor check.")
            }
            MachineCategory.WATER_PUMP -> when (fault) {
                FaultClass.BEARING_WEAR -> RepairCostInr(250, 600, 350, 600, "Bearing + water seal replacement.")
                FaultClass.FRICTION_CAVITATION -> RepairCostInr(200, 500, 300, 500, "Mechanical seal & pipe priming check.")
                else -> RepairCostInr(250, 700, 300, 550, "Impeller cleaning & mount bolts.")
            }
            MachineCategory.AIR_CONDITIONER -> when (fault) {
                FaultClass.ROTOR_UNBALANCE -> RepairCostInr(300, 900, 400, 700, "Blower/fan blade cleaning or swap.")
                FaultClass.MECHANICAL_LOOSENESS -> RepairCostInr(150, 450, 350, 600, "Anti-vibration rubber pads & frame bolts.")
                else -> RepairCostInr(400, 1200, 500, 800, "Fan motor bearing/bush service (compressor safe).")
            }
            MachineCategory.WASHING_MACHINE -> when (fault) {
                FaultClass.ROTOR_UNBALANCE -> RepairCostInr(350, 950, 400, 750, "Shock absorber / suspension rod service.")
                FaultClass.BEARING_WEAR -> RepairCostInr(600, 1500, 600, 1100, "Drum bearing + seal kit.")
                else -> RepairCostInr(250, 700, 400, 700, "Drain pump/belt tension or tub mount.")
            }
            MachineCategory.REFRIGERATOR -> RepairCostInr(200, 650, 350, 650, "Compressor rubber mounts or rear fan bush.")
            MachineCategory.TWO_WHEELER -> when (fault) {
                FaultClass.BEARING_WEAR -> RepairCostInr(250, 650, 250, 500, "Wheel/clutch bearing replacement.")
                FaultClass.ROTOR_UNBALANCE -> RepairCostInr(200, 800, 250, 450, "Wheel balancing / roller check.")
                else -> RepairCostInr(150, 500, 200, 450, "Engine mount bush, chain slack, or shield tightening.")
            }
        }
    }
}
