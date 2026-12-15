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
    val generatedBy: String // "Hybrid AI (Cloud)" or "Edge Offline Engine"
)

/**
 * 100% Offline, deterministic <5ms diagnostic & fair Indian repair cost engine
 * covering all 6 rotating machine categories x 6 fault classes in English & Hindi.
 */
object OfflineDiagnosticEngine {

    fun generate(
        category: MachineCategory,
        diagnosis: ScanDiagnosis,
        modelText: String? = null,
        ledBlinkCount: Int = 0
    ): DiagnosticReport {
        val fault = diagnosis.primaryFault
        val rpmStr = if (diagnosis.evidence.measuredRpm > 0f) {
            "${diagnosis.evidence.measuredRpm.toInt()} RPM"
        } else "Normal speed"

        val modelPrefixEn = if (!modelText.isNullOrBlank()) "[$modelText] " else ""
        val ledNoteEn = if (ledBlinkCount >= 2) " Note: $ledBlinkCount error LED blinks observed." else ""
        val ledNoteHi = if (ledBlinkCount >= 2) " नोट: $ledBlinkCount एरर LED ब्लिंक दर्ज हुए।" else ""

        val cost = fairCostTable(category, fault)

        return when (fault) {
            FaultClass.HEALTHY -> DiagnosticReport(
                summaryEn = "${modelPrefixEn}${category.displayName} is running smoothly ($rpmStr, Health ${diagnosis.healthScore}/100).$ledNoteEn",
                summaryHi = "${category.hindiName} बिल्कुल सही चल रही है ($rpmStr, हेल्थ ${diagnosis.healthScore}/100)।$ledNoteHi",
                rootCauseEn = "Harmonic vibration and bearing kurtosis (${"%.2f".format(diagnosis.evidence.kurtosis)}) are inside healthy limits.",
                rootCauseHi = "वाइब्रेशन हार्मोनिक्स और बेयरिंग कर्टोसिस सामान्य सीमा के अंदर हैं।",
                urgency = diagnosis.urgency,
                diyChecksEn = listOf(
                    "No repair needed. Keep air vents & blades dust-free.",
                    "Save this scan as your Healthy Baseline for future comparison."
                ),
                diyChecksHi = listOf(
                    "किसी रिपेयर की जरूरत नहीं है। धूल और वेंट्स साफ रखें।",
                    "भविष्य की तुलना के लिए इसे हेल्दी बेसलाइन के रूप में सेव करें।"
                ),
                technicianBriefEn = "No technician visit required.",
                technicianBriefHi = "अभी किसी मैकेनिक को बुलाने की आवश्यकता नहीं है।",
                fairCostInr = cost,
                generatedBy = "Edge Offline Engine"
            )

            FaultClass.ELECTRICAL_HUM_ONLY -> DiagnosticReport(
                summaryEn = "${modelPrefixEn}Detected steady 50/100Hz mains electrical hum on ${category.displayName}; bearings and rotor balance look normal.$ledNoteEn",
                summaryHi = "${category.hindiName} में केवल 50/100Hz बिजली का सामान्य गुंजन है; बेयरिंग और रोटर ठीक हैं।$ledNoteHi",
                rootCauseEn = "Narrowband electromagnetic stator/supply hum with low mechanical impact energy.",
                rootCauseHi = "यह मोटर वाइंडिंग/बिजली सप्लाई का सामान्य मैग्नेटिक साउंड है, मैकेनिकल खराबी नहीं।",
                urgency = UrgencyLevel.SAFE,
                diyChecksEn = listOf(
                    "Check wall regulator or stabilizer connection (avoid cheap TRIAC dimmers).",
                    "Verify mounting screws on outer plastic cowl are snug."
                ),
                diyChecksHi = listOf(
                    "रेगुलेटर या स्टेबलाइज़र कनेक्शन जांचें।",
                    "बाहरी कवर के स्क्रू हल्के से चेक करें।"
                ),
                technicianBriefEn = "Ask technician only to inspect capacitor/regulator if hum worsens; full motor rewind is NOT required.",
                technicianBriefHi = "यदि आवाज़ बढ़े तो केवल कैपेसिटर/रेगुलेटर चेक कराएं; पूरी मोटर बदलवाने की जरूरत नहीं है।",
                fairCostInr = cost,
                generatedBy = "Edge Offline Engine"
            )

            FaultClass.ROTOR_UNBALANCE -> {
                val deltaStr = diagnosis.evidence.deltaH1Db?.let { " (+${"%.1f".format(it)} dB at 1x RPM)" } ?: ""
                DiagnosticReport(
                    summaryEn = "${modelPrefixEn}Mechanical rotor/blade unbalance detected on ${category.displayName} at $rpmStr$deltaStr.$ledNoteEn",
                    summaryHi = "${category.hindiName} में $rpmStr पर रोटर/ब्लेड असंतुलन (Unbalance) पाया गया है।$ledNoteHi",
                    rootCauseEn = "Asymmetric mass on rotating blades/impeller is generating strong 1x centrifugal housing vibration.",
                    rootCauseHi = "घूमने वाले ब्लेड/इंपेलर पर असमान वजन या गंदगी जमा होने से 1x झटका आ रहा है।",
                    urgency = diagnosis.urgency,
                    diyChecksEn = listOf(
                        "Switch OFF power completely before touching blades/drum.",
                        "Clean uneven dust/debris from blades or check for stuck foreign objects/clips.",
                        "Tighten base stand collar or outer mounting nuts."
                    ),
                    diyChecksHi = listOf(
                        "जांच से पहले बिजली का स्विच पूरी तरह बंद करें।",
                        "ब्लेड पर जमी धूल या फंसी कोई चीज़ साफ करें।",
                        "मशीन के बेस स्टैंड या बाहरी नट-बोल्ट टाइट करें।"
                    ),
                    technicianBriefEn = "Request blade/impeller balancing or replacement only. Do NOT approve unnecessary motor winding replacement.",
                    technicianBriefHi = "मैकेनिक से केवल ब्लेड/रोटर बैलेंसिंग या ब्लेड बदलने को कहें। पूरी मोटर वाइंडिंग की जरूरत नहीं है।",
                    fairCostInr = cost,
                    generatedBy = "Edge Offline Engine"
                )
            }

            FaultClass.MECHANICAL_LOOSENESS -> DiagnosticReport(
                summaryEn = "${modelPrefixEn}Structural looseness or shaft misalignment detected on ${category.displayName} (strong 2x/3x harmonics).$ledNoteEn",
                summaryHi = "${category.hindiName} में ढीले माउंट या शाफ्ट मिसअलाइनमेंट के संकेत मिले हैं।$ledNoteHi",
                rootCauseEn = "Loose mounting bolts, worn rubber grommets, or shaft coupling play causing multi-harmonic housing rattle.",
                rootCauseHi = "ढीले बोल्ट, घिसी हुई रबर बुश या शाफ्ट प्ले के कारण बॉडी में तेज कंपन हो रहा है।",
                urgency = diagnosis.urgency,
                diyChecksEn = listOf(
                    "Unplug machine and check visible mounting brackets, stand screws, and anti-vibration rubber feet.",
                    "Ensure appliance sits level on a firm surface."
                ),
                diyChecksHi = listOf(
                    "प्लग निकालकर बाहरी ब्रैकेट, स्टैंड के स्क्रू और रबर पैड की जांच करें।",
                    "सुनिश्चित करें कि मशीन समतल सतह पर रखी हो।"
                ),
                technicianBriefEn = "Ask technician to tighten shaft coupling, motor mounts, and replace worn rubber dampers.",
                technicianBriefHi = "मैकेनिक से माउंटिंग बोल्ट, शाफ्ट कपलिंग और रबर डैम्पर बदलने को कहें।",
                fairCostInr = cost,
                generatedBy = "Edge Offline Engine"
            )

            FaultClass.BEARING_WEAR -> DiagnosticReport(
                summaryEn = "${modelPrefixEn}Early bearing wear / raceway pitting detected on ${category.displayName} (Kurtosis ${"%.2f".format(diagnosis.evidence.kurtosis)}).$ledNoteEn",
                summaryHi = "${category.hindiName} के बेयरिंग में घिसाव/सूखापन पाया गया है। समय रहते बदलने से बड़ा खर्च बचेगा।$ledNoteHi",
                rootCauseEn = "Micro-impacts inside dry or pitted ball bearings (high kurtosis & crest factor) risk rotor seizure if ignored.",
                rootCauseHi = "बेयरिंग में ग्रीस सूखने या छोटे गड्ढे बनने से झटके आ रहे हैं; देरी करने पर मोटर जाम हो सकती है।",
                urgency = diagnosis.urgency,
                diyChecksEn = listOf(
                    "Avoid running continuously at max speed until serviced.",
                    "Do NOT spray water or cooking oil onto sealed motor bearings."
                ),
                diyChecksHi = listOf(
                    "सर्विस होने तक मशीन को लगातार फुल स्पीड पर न चलाएं।",
                    "बेयरिंग पर पानी या खाने का तेल न डालें।"
                ),
                technicianBriefEn = "Replace shaft ball bearings (e.g., 6201/6202/6203 ZZ series) and re-grease. Prevents ₹5,000+ winding burnout.",
                technicianBriefHi = "केवल शाफ्ट के बॉल बेयरिंग (जैसे 6201/6202 ZZ) बदलवाएं। इससे ₹5,000+ की मोटर जलने से बचेगी।",
                fairCostInr = cost,
                generatedBy = "Edge Offline Engine"
            )

            FaultClass.FRICTION_CAVITATION -> DiagnosticReport(
                summaryEn = "${modelPrefixEn}High-frequency friction or fluid cavitation noise detected on ${category.displayName}.$ledNoteEn",
                summaryHi = "${category.hindiName} में तेज घर्षण या पानी/हवा के कैविटेशन की आवाज़ पाई गई है।$ledNoteHi",
                rootCauseEn = "Dry seal rubbing, belt/fan shroud rub, or air-locked impeller cavitation creating 3–12 kHz acoustic hiss.",
                rootCauseHi = "सील्स का सूखना, किसी हिस्से का रगड़ खाना या पंप में हवा फंसना (कैविटेशन) मुख्य कारण है।",
                urgency = diagnosis.urgency,
                diyChecksEn = listOf(
                    "For water pumps: check suction pipe leaks & prime pump with water.",
                    "For fans/ACs: inspect whether outer grill or shroud lightly touches spinning blades."
                ),
                diyChecksHi = listOf(
                    "पंप के लिए: सक्शन पाइप में हवा रिसाव जांचें और प्राइमिंग करें।",
                    "पंखे/एसी के लिए: देखें कि जाली या कवर ब्लेड से टकरा तो नहीं रहा।"
                ),
                technicianBriefEn = "Inspect mechanical seal, shroud clearance, or suction valve; avoid unnecessary full unit replacement.",
                technicianBriefHi = "मैकेनिकल सील, रबर बुश या सक्शन वॉल्व की जांच कराएं; पूरी यूनिट बदलने की जरूरत नहीं है।",
                fairCostInr = cost,
                generatedBy = "Edge Offline Engine"
            )
        }
    }

    private fun fairCostTable(category: MachineCategory, fault: FaultClass): RepairCostInr {
        if (fault == FaultClass.HEALTHY || fault == FaultClass.ELECTRICAL_HUM_ONLY) {
            return RepairCostInr(0, 200, 0, 250, "No major repair needed; optional capacitor/checkup only.")
        }
        return when (category) {
            MachineCategory.FAN -> when (fault) {
                FaultClass.ROTOR_UNBALANCE -> RepairCostInr(0, 350, 150, 250, "Cleaning/blade set replacement; motor coil safe.")
                FaultClass.BEARING_WEAR -> RepairCostInr(120, 260, 200, 350, "Pair of 6201/6202 ZZ bearings + labor.")
                else -> RepairCostInr(50, 250, 150, 300, "Stand/bush tightening or capacitor service.")
            }
            MachineCategory.WATER_PUMP -> when (fault) {
                FaultClass.BEARING_WEAR -> RepairCostInr(250, 600, 350, 600, "6202/6203 bearings + oil seal replacement.")
                FaultClass.FRICTION_CAVITATION -> RepairCostInr(200, 500, 300, 500, "Mechanical seal & suction priming check.")
                else -> RepairCostInr(250, 700, 300, 550, "Impeller cleaning/balancing & mount bolts.")
            }
            MachineCategory.AIR_CONDITIONER -> when (fault) {
                FaultClass.ROTOR_UNBALANCE -> RepairCostInr(300, 900, 400, 700, "Blower/condenser fan blade cleaning or swap.")
                FaultClass.MECHANICAL_LOOSENESS -> RepairCostInr(150, 450, 350, 600, "Rubber anti-vibration grommets & frame bolts.")
                else -> RepairCostInr(400, 1200, 500, 800, "Fan motor bearing/bush service (compressor unaffected).")
            }
            MachineCategory.WASHING_MACHINE -> when (fault) {
                FaultClass.ROTOR_UNBALANCE -> RepairCostInr(350, 950, 400, 750, "Shock absorber / suspension rod check.")
                FaultClass.BEARING_WEAR -> RepairCostInr(600, 1500, 600, 1100, "Drum bearing + oil seal kit.")
                else -> RepairCostInr(250, 700, 400, 700, "Drain pump/belt tension or tub mount service.")
            }
            MachineCategory.REFRIGERATOR -> RepairCostInr(200, 650, 350, 650, "Compressor rubber grommets or condenser fan bush.")
            MachineCategory.TWO_WHEELER -> when (fault) {
                FaultClass.BEARING_WEAR -> RepairCostInr(250, 650, 250, 500, "Wheel/clutch bearing set replacement.")
                FaultClass.ROTOR_UNBALANCE -> RepairCostInr(200, 800, 250, 450, "Wheel balancing / variator roller inspection.")
                else -> RepairCostInr(150, 500, 200, 450, "Engine mount bush, chain slack, or heat-shield tightening.")
            }
        }
    }
}
