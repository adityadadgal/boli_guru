package com.example.core

import java.security.MessageDigest

enum class CapabilityStatus {
    VERIFIED,
    BETA,
    TEXT_FALLBACK
}

data class LanguageCapability(
    val code: String,
    val bcp47: String,
    val englishName: String,
    val nativeName: String,
    val greeting: String,
    val whatLearnedPrompt: String,
    val uiAvailable: Boolean,
    val sttAvailable: Boolean,
    val ttsAvailable: Boolean,
    val aiAvailable: Boolean,
    val testingStatus: CapabilityStatus,
    val limitationNoticeNative: String,
    val voiceAliases: List<String>
)

object LanguageRegistry {
    val allLanguages: List<LanguageCapability> = listOf(
        LanguageCapability(
            code = "hi",
            bcp47 = "hi-IN",
            englishName = "Hindi",
            nativeName = "हिन्दी",
            greeting = "नमस्ते! स्कूल कैसा रहा आज?",
            whatLearnedPrompt = "आज स्कूल में क्या सीखा?",
            uiAvailable = true,
            sttAvailable = true,
            ttsAvailable = true,
            aiAvailable = true,
            testingStatus = CapabilityStatus.VERIFIED,
            limitationNoticeNative = "अगर आवाज़ पहचानने में दिक्कत हो, तो आप नीचे लिखकर भी पूछ सकते हैं।",
            voiceAliases = listOf("hindi", "हिन्दी", "हिंदी")
        ),
        LanguageCapability(
            code = "mr",
            bcp47 = "mr-IN",
            englishName = "Marathi",
            nativeName = "मराठी",
            greeting = "नमस्कार! आज शाळा कशी होती?",
            whatLearnedPrompt = "आज शाळेत काय शिकलास?",
            uiAvailable = true,
            sttAvailable = true,
            ttsAvailable = true,
            aiAvailable = true,
            testingStatus = CapabilityStatus.VERIFIED,
            limitationNoticeNative = "आवाज ओळखण्यात अडचण आल्यास तुम्ही खाली टाइप करूनही विचारू शकता.",
            voiceAliases = listOf("marathi", "मराठी", "मराठीत")
        ),
        LanguageCapability(
            code = "en",
            bcp47 = "en-IN",
            englishName = "English",
            nativeName = "English",
            greeting = "Hello! Welcome back. How was your school today?",
            whatLearnedPrompt = "What did you learn today?",
            uiAvailable = true,
            sttAvailable = true,
            ttsAvailable = true,
            aiAvailable = true,
            testingStatus = CapabilityStatus.VERIFIED,
            limitationNoticeNative = "If voice input is unavailable on your device, you can type your answer below.",
            voiceAliases = listOf("english", "अंग्रेजी", "इंग्रजी", "इंगलिश", "इंग्लिश")
        ),
        LanguageCapability(
            code = "bn",
            bcp47 = "bn-IN",
            englishName = "Bengali",
            nativeName = "বাংলা",
            greeting = "নমস্কার! আজ স্কুল কেমন ছিল?",
            whatLearnedPrompt = "আজ স্কুলে কী শিখেছ?",
            uiAvailable = true,
            sttAvailable = true,
            ttsAvailable = true,
            aiAvailable = true,
            testingStatus = CapabilityStatus.VERIFIED,
            limitationNoticeNative = "ভয়েস ইনপুট কাজ না করলে নিচে লিখেও প্রশ্ন করতে পারো।",
            voiceAliases = listOf("bengali", "bangla", "বাংলা")
        ),
        LanguageCapability(
            code = "ta",
            bcp47 = "ta-IN",
            englishName = "Tamil",
            nativeName = "தமிழ்",
            greeting = "வணக்கம்! இன்று பள்ளி எப்படி இருந்தது?",
            whatLearnedPrompt = "இன்று பள்ளியில் என்ன கற்றுக்கொண்டாய்?",
            uiAvailable = true,
            sttAvailable = true,
            ttsAvailable = true,
            aiAvailable = true,
            testingStatus = CapabilityStatus.VERIFIED,
            limitationNoticeNative = "குரல் உள்ளீடு வேலை செய்யாவிட்டால் கீழே தட்டச்சு செய்து கேட்கலாம்.",
            voiceAliases = listOf("tamil", "தமிழ்", "தமிழில்")
        ),
        LanguageCapability(
            code = "te",
            bcp47 = "te-IN",
            englishName = "Telugu",
            nativeName = "తెలుగు",
            greeting = "నమస్కారం! ఈరోజు బడి ఎలా జరిగింది?",
            whatLearnedPrompt = "ఈరోజు బడిలో ఏం నేర్చుకున్నావు?",
            uiAvailable = true,
            sttAvailable = true,
            ttsAvailable = true,
            aiAvailable = true,
            testingStatus = CapabilityStatus.VERIFIED,
            limitationNoticeNative = "వాయిస్ ఇన్‌పుట్ పనిచేయకపోతే కింద టైప్ చేసి కూడా అడగవచ్చు.",
            voiceAliases = listOf("telugu", "తెలుగు", "తెలుగులో")
        ),
        LanguageCapability(
            code = "gu",
            bcp47 = "gu-IN",
            englishName = "Gujarati",
            nativeName = "ગુજરાતી",
            greeting = "નમસ્તે! આજે શાળા કેવી રહી?",
            whatLearnedPrompt = "આજે શાળામાં શું શીખ્યા?",
            uiAvailable = true,
            sttAvailable = true,
            ttsAvailable = true,
            aiAvailable = true,
            testingStatus = CapabilityStatus.VERIFIED,
            limitationNoticeNative = "જો અવાજ ઓળખવામાં મુશ્કેલી હોય, તો નીચે લખીને પણ પૂછી શકો છો.",
            voiceAliases = listOf("gujarati", "ગુજરાતી", "ગુજરાતીમાં")
        ),
        LanguageCapability(
            code = "kn",
            bcp47 = "kn-IN",
            englishName = "Kannada",
            nativeName = "ಕನ್ನಡ",
            greeting = "ನಮಸ್ಕಾರ! ಇಂದು ಶಾಲೆ ಹೇಗಿತ್ತು?",
            whatLearnedPrompt = "ಇಂದು ಶಾಲೆಯಲ್ಲಿ ಏನು ಕಲಿತೆ?",
            uiAvailable = true,
            sttAvailable = true,
            ttsAvailable = true,
            aiAvailable = true,
            testingStatus = CapabilityStatus.VERIFIED,
            limitationNoticeNative = "ಧ್ವನಿ ಗುರುತಿಸುವಿಕೆ ಲಭ್ಯವಿಲ್ಲದಿದ್ದರೆ ಕೆಳಗೆ ಟೈಪ್ ಮಾಡಿ ಕೇಳಬಹುದು.",
            voiceAliases = listOf("kannada", "ಕನ್ನಡ", "ಕನ್ನಡದಲ್ಲಿ")
        ),
        LanguageCapability(
            code = "ml",
            bcp47 = "ml-IN",
            englishName = "Malayalam",
            nativeName = "മലയാളം",
            greeting = "നമസ്കാരം! ഇന്ന് സ്കൂൾ എങ്ങനെയുണ്ടായിരുന്നു?",
            whatLearnedPrompt = "ഇന്ന് സ്കൂളിൽ എന്താണ് പഠിച്ചത്?",
            uiAvailable = true,
            sttAvailable = true,
            ttsAvailable = true,
            aiAvailable = true,
            testingStatus = CapabilityStatus.VERIFIED,
            limitationNoticeNative = "ശബ്ദ ഇൻപുട്ട് ലഭ്യമല്ലെങ്കിൽ താഴെ ടൈപ്പ് ചെയ്തും ചോദിക്കാം.",
            voiceAliases = listOf("malayalam", "മലയാളം", "മലയാളത്തിൽ")
        ),
        LanguageCapability(
            code = "pa",
            bcp47 = "pa-IN",
            englishName = "Punjabi",
            nativeName = "ਪੰਜਾਬੀ",
            greeting = "ਸਤ ਸ੍ਰੀ ਅਕਾਲ! ਅੱਜ ਸਕੂਲ ਕਿਵੇਂ ਰਿਹਾ?",
            whatLearnedPrompt = "ਅੱਜ ਸਕੂਲ ਵਿੱਚ ਕੀ ਸਿੱਖਿਆ?",
            uiAvailable = true,
            sttAvailable = true,
            ttsAvailable = true,
            aiAvailable = true,
            testingStatus = CapabilityStatus.VERIFIED,
            limitationNoticeNative = "ਜੇ ਆਵਾਜ਼ ਪਛਾਣਨ ਵਿੱਚ ਮੁਸ਼ਕਲ ਹੋਵੇ, ਤਾਂ ਹੇਠਾਂ ਲਿਖ ਕੇ ਵੀ ਪੁੱਛ ਸਕਦੇ ਹੋ।",
            voiceAliases = listOf("punjabi", "ਪੰਜਾਬੀ")
        ),
        LanguageCapability(
            code = "or",
            bcp47 = "or-IN",
            englishName = "Odia",
            nativeName = "ଓଡ଼ିଆ",
            greeting = "ନମସ୍କାର! ଆଜି ସ୍କୁଲ କେମିତି ଥିଲା?",
            whatLearnedPrompt = "ଆଜି ସ୍କୁଲରେ କଣ ଶିଖିଲ?",
            uiAvailable = true,
            sttAvailable = true,
            ttsAvailable = true,
            aiAvailable = true,
            testingStatus = CapabilityStatus.BETA,
            limitationNoticeNative = "ଯଦି ଭଏସ୍ ଚିହ୍ନଟ କରିବାରେ ଅସୁବିଧା ହୁଏ, ତେବେ ତଳେ ଲେଖି ମଧ୍ୟ ପଚାରିପାରିବେ।",
            voiceAliases = listOf("odia", "oriya", "ଓଡ଼ିଆ")
        ),
        LanguageCapability(
            code = "as",
            bcp47 = "as-IN",
            englishName = "Assamese",
            nativeName = "অসমীয়া",
            greeting = "নমস্কাৰ! আজি স্কুল কেনেকুৱা আছিল?",
            whatLearnedPrompt = "আজি স্কুলত কি শিকিলা?",
            uiAvailable = true,
            sttAvailable = false,
            ttsAvailable = true,
            aiAvailable = true,
            testingStatus = CapabilityStatus.BETA,
            limitationNoticeNative = "এই ডিভাইচত অসমীয়া ভয়েচ চিনাক্তকৰণ সীমিত হ'ব পাৰে। আপুনি তলত লিখি বা লাইভ ভয়েচত কথা পাতিব পাৰে।",
            voiceAliases = listOf("assamese", "অসমীয়া")
        ),
        LanguageCapability(
            code = "ur",
            bcp47 = "ur-IN",
            englishName = "Urdu",
            nativeName = "اردو",
            greeting = "السلام علیکم! آج اسکول کیسا رہا؟",
            whatLearnedPrompt = "آج اسکول میں کیا سیکھا؟",
            uiAvailable = true,
            sttAvailable = true,
            ttsAvailable = true,
            aiAvailable = true,
            testingStatus = CapabilityStatus.VERIFIED,
            limitationNoticeNative = "اگر آواز پہچاننے میں دشواری ہو تو آپ نیچے لکھ کر بھی پوچھ سکتے ہیں۔",
            voiceAliases = listOf("urdu", "اردو")
        ),
        LanguageCapability(
            code = "ne",
            bcp47 = "ne-IN",
            englishName = "Nepali",
            nativeName = "नेपाली",
            greeting = "नमस्ते! आज विद्यालय कस्तो रह्यो?",
            whatLearnedPrompt = "आज विद्यालयमा के सिक्यौ?",
            uiAvailable = true,
            sttAvailable = true,
            ttsAvailable = true,
            aiAvailable = true,
            testingStatus = CapabilityStatus.BETA,
            limitationNoticeNative = "आवाज पहिचानमा समस्या भए तल टाइप गरेर पनि सोध्न सकिन्छ।",
            voiceAliases = listOf("nepali", "नेपाली")
        ),
        LanguageCapability(
            code = "kok",
            bcp47 = "kok-IN",
            englishName = "Konkani",
            nativeName = "कोंकणी",
            greeting = "नमस्कार! आयज शाळा कशी आशिल्ली?",
            whatLearnedPrompt = "आयज शाळेंत कितें शिकलें?",
            uiAvailable = true,
            sttAvailable = false,
            ttsAvailable = true,
            aiAvailable = true,
            testingStatus = CapabilityStatus.BETA,
            limitationNoticeNative = "कोंकणी आवाज वळख मर्यादित आसूंक शकता. तुमी सोंप्या रितीन बरवन वा लायव्ह आवाजान विचारूंक शकतात.",
            voiceAliases = listOf("konkani", "कोंकणी")
        ),
        LanguageCapability(
            code = "mai",
            bcp47 = "mai-IN",
            englishName = "Maithili",
            nativeName = "मैथिली",
            greeting = "प्रणाम! आइ स्कूल केहन रहल?",
            whatLearnedPrompt = "आइ स्कूल मे की सीखलहुँ?",
            uiAvailable = true,
            sttAvailable = false,
            ttsAvailable = true,
            aiAvailable = true,
            testingStatus = CapabilityStatus.BETA,
            limitationNoticeNative = "मैथिली आवाज पहचान एखन सीमित अछि। अहाँ नीचाँ लिखि कए वा लाइव वॉयस सँ पूछि सकैत छी।",
            voiceAliases = listOf("maithili", "मैथिली")
        ),
        LanguageCapability(
            code = "sd",
            bcp47 = "sd-IN",
            englishName = "Sindhi",
            nativeName = "सिन्धी / سنڌي",
            greeting = "नमस्ते! अजु स्कूल कीअं हो?",
            whatLearnedPrompt = "अजु स्कूल में छा सिख्यो?",
            uiAvailable = true,
            sttAvailable = false,
            ttsAvailable = true,
            aiAvailable = true,
            testingStatus = CapabilityStatus.BETA,
            limitationNoticeNative = "सिन्धी आवाज़ पछाण सीमित आहे। तव्हां हेठ लिखी या लाइव वॉयस सा पुछी सघो था।",
            voiceAliases = listOf("sindhi", "सिन्धी", "سنڌي")
        ),
        LanguageCapability(
            code = "sa",
            bcp47 = "sa-IN",
            englishName = "Sanskrit",
            nativeName = "संस्कृतम्",
            greeting = "नमस्ते! अद्य विद्यालयः कथम् आसीत्?",
            whatLearnedPrompt = "अद्य विद्यालये किं पठितम्?",
            uiAvailable = true,
            sttAvailable = false,
            ttsAvailable = true,
            aiAvailable = true,
            testingStatus = CapabilityStatus.BETA,
            limitationNoticeNative = "संस्कृतध्वनिग्रहणं सीमितं भवितुम् अर्हति। भवान् अधः लिखित्वा अपि प्रष्टुं शक्नोति।",
            voiceAliases = listOf("sanskrit", "संस्कृत", "संस्कृतम्")
        ),
        LanguageCapability(
            code = "doi",
            bcp47 = "doi-IN",
            englishName = "Dogri",
            nativeName = "डोगरी",
            greeting = "नमस्ते! अज्ज स्कूल किहा रेहा?",
            whatLearnedPrompt = "अज्ज स्कूल च केह सिखेआ?",
            uiAvailable = true,
            sttAvailable = false,
            ttsAvailable = false,
            aiAvailable = true,
            testingStatus = CapabilityStatus.TEXT_FALLBACK,
            limitationNoticeNative = "डोगरी च वॉयस सपोर्ट सीमित ऐ। तुस हेठ लिखी करी या लाइव टीचर कन्नै गल्ल करी सकदे ओ।",
            voiceAliases = listOf("dogri", "डोगरी")
        ),
        LanguageCapability(
            code = "brx",
            bcp47 = "brx-IN",
            englishName = "Bodo",
            nativeName = "बड़ो",
            greeting = "खुलुमबाय! दिनै फरायसालिया माबोरै दंमोन?",
            whatLearnedPrompt = "दिनै फरायसालियाव मा सोलोंदों?",
            uiAvailable = true,
            sttAvailable = false,
            ttsAvailable = false,
            aiAvailable = true,
            testingStatus = CapabilityStatus.TEXT_FALLBACK,
            limitationNoticeNative = "बड़ो रावनि वॉयस सुबिधाया दासिम सीमित दं। नोंथाङा गाहायाव लिरनानैबो सोंनो हागोन।",
            voiceAliases = listOf("bodo", "बड़ो", "बोडो")
        ),
        LanguageCapability(
            code = "ks",
            bcp47 = "ks-IN",
            englishName = "Kashmiri",
            nativeName = "कॉशुर / کٲشُر",
            greeting = "आदाब! अज़ स्कुल कुथ ओस?",
            whatLearnedPrompt = "अज़ स्कुलस मंज़ क्या हेछुख?",
            uiAvailable = true,
            sttAvailable = false,
            ttsAvailable = false,
            aiAvailable = true,
            testingStatus = CapabilityStatus.TEXT_FALLBACK,
            limitationNoticeNative = "कॉशुर ज़बान मंज़ वॉयस सपोर्ट सीमित छु। तोह्यि हेकिव बोन लिखिथ ति प्रुछिथ।",
            voiceAliases = listOf("kashmiri", "कॉशुर", "कश्मीरी", "کٲشُر")
        ),
        LanguageCapability(
            code = "mni",
            bcp47 = "mni-IN",
            englishName = "Manipuri",
            nativeName = "মৈতৈলোন্",
            greeting = "খুরুমজরি! ঙসি স্কুল করম তৌই?",
            whatLearnedPrompt = "ঙসি স্কুলদা করি তম্লকই?",
            uiAvailable = true,
            sttAvailable = false,
            ttsAvailable = false,
            aiAvailable = true,
            testingStatus = CapabilityStatus.TEXT_FALLBACK,
            limitationNoticeNative = "মৈতৈলোন্‌দা ভোইস সপোর্ত অসি হৌজিক সীমিত ওইরি। অদোম মখাদা ইদুনা হংবা য়াই।",
            voiceAliases = listOf("manipuri", "meitei", "মৈতৈলোন্")
        ),
        LanguageCapability(
            code = "sat",
            bcp47 = "sat-IN",
            englishName = "Santali",
            nativeName = "ᱥᱟᱱᱛᱟᱲᱤ",
            greeting = "ᱡᱚᱦᱟᱨ! ᱛᱮᱦᱮᱧ ᱤᱥᱠᱩᱞ ᱪᱮᱫ ᱞᱮᱠᱟ ᱛᱟᱦᱮᱸ ᱠᱟᱱᱟ?",
            whatLearnedPrompt = "ᱛᱮᱦᱮᱧ ᱤᱥᱠᱩᱞ ᱨᱮ ᱪᱮᱫ ᱮᱢ ᱪᱮᱫ ᱠᱮᱫᱟ?",
            uiAvailable = true,
            sttAvailable = false,
            ttsAvailable = false,
            aiAvailable = true,
            testingStatus = CapabilityStatus.TEXT_FALLBACK,
            limitationNoticeNative = "ᱥᱟᱱᱛᱟᱲᱤ ᱛᱮ ᱵᱷᱚᱭᱮᱥ ᱥᱚᱯᱚᱨᱴ ᱫᱚ ᱱᱤᱛᱚᱜ ᱥᱤᱢᱤᱛ ᱜᱮᱭᱟ᱾ ᱞᱟᱛᱟᱨ ᱨᱮ ᱚᱞ ᱠᱟᱛᱮ ᱦᱚᱸ ᱠᱩᱠᱞᱤ ᱫᱟᱲᱮᱭᱟᱜᱼᱟᱢ᱾",
            voiceAliases = listOf("santali", "santhali", "संताली", "ᱥᱟᱱᱛᱟᱲᱤ")
        )
    )

    fun findByCode(code: String?): LanguageCapability {
        if (code.isNullOrBlank()) return allLanguages.first { it.code == "hi" }
        val normalized = code.lowercase().trim().substringBefore("-")
        return allLanguages.firstOrNull {
            it.code.equals(normalized, ignoreCase = true) ||
                it.bcp47.equals(code.trim(), ignoreCase = true)
        } ?: allLanguages.first { it.code == "hi" }
    }

    /**
     * Detects explicit spoken or typed requests to switch response language, e.g.:
     * "Explain this in English", "मला मराठीत समजावून सांग", "हिंदी में बताओ", "Tell me in Tamil".
     */
    fun detectLanguageSwitchRequest(utterance: String): LanguageCapability? {
        val lower = utterance.lowercase()
        val switchTriggers = listOf(
            "explain in", "in ", "tell me in", "speak in", "switch to", "translate to",
            "समजावून", "मध्ये", "में", "बताओ", "समझाओ", "बोलो", "करो",
            "தமிழில்", "తెలుగులో", "বাংলায়", "ગુજરાતીમાં", "ಕನ್ನಡದಲ್ಲಿ", "മലയാളത്തിൽ", "ਪੰਜਾਬੀ"
        )
        val looksLikeSwitch = switchTriggers.any { lower.contains(it) }
        if (!looksLikeSwitch) return null

        return allLanguages.firstOrNull { lang ->
            lang.voiceAliases.any { alias -> lower.contains(alias.lowercase()) }
        }
    }

    /**
     * Resolves an auto-detected language code or name (e.g. "mr", "mr-IN", "Marathi", "मराठी")
     * returned from textbook photo analysis. Returns null if unrecognized.
     */
    fun findExactByCodeOrName(codeOrName: String?): LanguageCapability? {
        if (codeOrName.isNullOrBlank()) return null
        val trimmed = codeOrName.trim()
        val normalizedCode = trimmed.lowercase().substringBefore("-").substringBefore("_")
        return allLanguages.firstOrNull { lang ->
            lang.code.equals(normalizedCode, ignoreCase = true) ||
                lang.bcp47.equals(trimmed, ignoreCase = true) ||
                lang.englishName.equals(trimmed, ignoreCase = true) ||
                lang.nativeName.equals(trimmed, ignoreCase = true) ||
                lang.voiceAliases.any { it.equals(trimmed, ignoreCase = true) }
        }
    }

    /**
     * Gentle prompt asking a young student (e.g. Class 1-5) to snap a photo of today's poem, story,
     * or lesson when they forgot or have trouble explaining what they learned in words.
     */
    fun photoSuggestionPrompt(language: LanguageCapability): String = when (language.code) {
        "mr" -> "काही हरकत नाही! तू आज शिकलेल्या कवितेचा, गोष्टीचा किंवा धड्याचा फोटो काढू शकतोस का? खाली कॅमेरा बटनावर टॅप करून फोटो दाखव, आपण मिळून शिकूया!"
        "hi" -> "कोई बात नहीं! तुमने आज जो कविता, कहानी या पाठ सीखा है, क्या उसकी फोटो खींच सकते हो? नीचे कैमरा बटन दबाकर फोटो दिखाओ, हम साथ में समझेंगे!"
        "en" -> "No worries at all! Can you take a photo of the poem, story, or lesson you learned today? Tap the camera button below and show me!"
        "bn" -> "চিন্তা কোরো না! আজ যে কবিতা, গল্প বা পাঠ শিখেছ, তার একটি ছবি তুলতে পারবে? নিচের ক্যামেরা বোতামে ট্যাপ করে ছবি দেখাও!"
        "ta" -> "கவலைப்படாதே! இன்று படித்த பாடல், கதை அல்லது பாடத்தின் புகைப்படம் எடுக்க முடியுமா? கீழே உள்ள கேமரா பட்டனை அழுத்தி காட்டு!"
        "te" -> "పర్వాలేదు! ఈరోజు నేర్చుకున్న పద్యం, కథ లేదా పాఠం ఫోటో తీయగలవా? కింద ఉన్న కెమెరా బటన్ నొక్కి చూపించు!"
        "gu" -> "ચિંતા ન કરો! આજે શીખેલી કવિતા, વાર્તા કે પાઠનો ફોટો પાડી શકો છો? નીચેના કેમેરા બટન પર ટૅપ કરીને બતાવો!"
        "kn" -> "ಚಿಂತಿಸಬೇಡ! ಇಂದು ಕಲಿತ ಪದ್ಯ, ಕಥೆ ಅಥವಾ ಪಾಠದ ಫೋಟೋ ತೆಗೆಯಬಹುದೇ? ಕೆಳಗಿನ ಕ್ಯಾಮೆರಾ ಬಟನ್ ಒತ್ತಿ ತೋರಿಸು!"
        "ml" -> "സാരമില്ല! ഇന്ന് പഠിച്ച കവിതയോ കഥയോ പാഠമോ ഫോട്ടോ എടുക്കാമോ? താഴെയുള്ള ക്യാമറ ബട്ടൺ അമർത്തി കാണിക്കൂ!"
        "pa" -> "ਕੋਈ ਗੱਲ ਨਹੀਂ! ਅੱਜ ਸਿੱਖੀ ਕਵਿਤਾ, ਕਹਾਣੀ ਜਾਂ ਪਾਠ ਦੀ ਫੋਟੋ ਖਿੱਚ ਸਕਦੇ ਹੋ? ਹੇਠਾਂ ਕੈਮਰਾ ਬਟਨ ਦਬਾ ਕੇ ਦਿਖਾਓ!"
        "ur" -> "کوئی بات نہیں! آج سیکھی ہوئی نظم، کہانی یا سبق کی تصویر کھینچ سکتے ہو؟ نیچے کیمرہ بٹن دبا کر دکھاؤ!"
        else -> "No worries! Can you take a photo of the poem, story, or lesson you learned today? Tap the camera button below!"
    }

    /**
     * First teacher question right after the child snaps a photo: "यात काय होतं?" / "What was in this?"
     */
    fun whatWasInPhotoPrompt(language: LanguageCapability, topic: String, contentType: String): String {
        val cleanTopic = topic.ifBlank { "हा धडा" }
        return when (language.code) {
            "mr" -> "अरे वा! मला तुझ्या पुस्तकातील '$cleanTopic' दिसलं. आधी तू सांग बरं, यात काय होतं?"
            "hi" -> "अरे वाह! मुझे तुम्हारी किताब में '$cleanTopic' दिखा। पहले तुम बताओ, इसमें क्या था?"
            "en" -> "Awesome! I can see '$cleanTopic' from your book. First tell me, what was in this?"
            "gu" -> "વાહ! મને તારી ચોપડીમાં '$cleanTopic' દેખાયું. પહેલા તું કહે, આમાં શું હતું?"
            "bn" -> "দারুণ! আমি তোমার বইয়ে '$cleanTopic' দেখতে পাচ্ছি। আগে তুমি বলো তো, এতে কী ছিল?"
            "ta" -> "சூப்பர்! உன் புத்தகத்தில் '$cleanTopic' தெரிகிறது. முதலில் நீ சொல்லு, இதில் என்ன இருந்தது?"
            "te" -> "చాలా బాగుంది! నీ పుస్తకంలో '$cleanTopic' కనిపిస్తోంది. ముందు నువ్వు చెప్పు, ఇందులో ఏముంది?"
            else -> "Great! I can see '$cleanTopic' from your book ($contentType). First tell me, what was in this?"
        }
    }

    /**
     * Gentle bridge when the child doesn't know what was in the photo before teacher explains fully.
     */
    fun teacherWillExplainNowPrompt(language: LanguageCapability): String = when (language.code) {
        "mr" -> "काही हरकत नाही! आता मी तुला हे छान समजावून सांगतो, नीट ऐक हं!"
        "hi" -> "कोई बात नहीं! अब मैं तुम्हें यह अच्छे से समझाता हूँ, ध्यान से सुनो!"
        "en" -> "That's totally okay! Now let me explain it clearly like your teacher. Listen closely!"
        else -> "That is completely okay! Now let me explain this clearly to you step by step."
    }

    /**
     * Exact comprehension question right after explaining: "तुला यातून काय समजलं?"
     */
    fun whatDidYouUnderstandPrompt(language: LanguageCapability): String = when (language.code) {
        "mr" -> "आता सांग बरं, तुला यातून काय समजलं?"
        "hi" -> "अब बताओ, तुम्हें इसमें से क्या समझ आया?"
        "en" -> "Now tell me, what did you understand from this?"
        "gu" -> "હવે કહે, તને આમાંથી શું સમજાયું?"
        "bn" -> "এবার বলো তো, এখান থেকে তুমি কী বুঝলে?"
        "ta" -> "இப்போது சொல்லு, இதிலிருந்து உனக்கு என்ன புரிந்தது?"
        "te" -> "ఇప్పుడు చెప్పు, దీని నుండి నీకు ఏమి అర్థమైంది?"
        else -> "Now tell me, what did you understand from this?"
    }

    /**
     * Patient on-topic re-ask when a young child (4-5 yrs old mindset) doesn't answer right away.
     * NEVER changes the topic!
     */
    fun gentleReAskSameQuestion(language: LanguageCapability, lastQuestion: String): String = when (language.code) {
        "mr" -> "काही हरकत नाही बाळा, निवांत विचार कर आणि सांग — $lastQuestion"
        "hi" -> "कोई बात नहीं बेटा, आराम से सोचकर बताओ — $lastQuestion"
        "en" -> "Take your time, buddy! Think gently and tell me — $lastQuestion"
        "gu" -> "કંઈ વાંધો નહીં બેટા, શાંતિથી વિચારીને કહે — $lastQuestion"
        "bn" -> "কোনো অসুবিধা নেই সোনা, ভেবে বলো — $lastQuestion"
        "ta" -> "பரவாயில்லை கண்ணா, மெதுவாக யோசித்து சொல்லு — $lastQuestion"
        "te" -> "పర్వాలేదు నాన్నా, ప్రశాంతంగా ఆలోచించి చెప్పు — $lastQuestion"
        else -> "Take your time, buddy! Let me ask again — $lastQuestion"
    }

    fun howToReciteHeading(language: LanguageCapability, contentType: String): String = when (language.code) {
        "mr" -> if (contentType.equals("POEM", ignoreCase = true)) {
            "ही कविता अशी म्हणता येते"
        } else {
            "हे आपण असं सांगू शकतो"
        }
        "hi" -> if (contentType.equals("POEM", ignoreCase = true)) {
            "यह कविता ऐसे बोल सकते हैं"
        } else {
            "इसे हम ऐसे बता सकते हैं"
        }
        else -> if (contentType.equals("POEM", ignoreCase = true)) {
            "Here is how you can recite this poem"
        } else {
            "Here is how you can explain this"
        }
    }

    fun praisePhrase(language: LanguageCapability): String = when (language.code) {
        "mr" -> "शाब्बास! खूप छान उत्तर दिलंस!"
        "hi" -> "शाबाश! बहुत बढ़िया जवाब दिया!"
        "en" -> "Well done! You did a great job!"
        "gu" -> "શાબાશ! ખૂબ સરસ જવાબ આપ્યો!"
        "bn" -> "সাবাশ! দারুণ উত্তর দিয়েছ!"
        "ta" -> "சபாஷ்! அருமையாக சொன்னாய்!"
        "te" -> "శభాష్! చాలా బాగా చెప్పావు!"
        else -> "Well done! Great job!"
    }

    /**
     * Detects when a young child expresses that they forgot, can't explain, or want to show their book.
     */
    fun cannotExplainDetected(utterance: String): Boolean {
        val lower = utterance.lowercase()
        val signals = listOf(
            "माहित नाही", "माहीत नाही", "आठवत नाही", "सांगता येत नाही", "कळत नाही",
            "विसरलो", "विसरले", "पुस्तक", "फोटो", "दाखवतो", "दाखवते",
            "नहीं पता", "पता नहीं", "याद नहीं", "नहीं आता", "बता नहीं", "भूल गया", "भूल गई",
            "किताब", "फोटो", "तस्वीर",
            "don't know", "dont know", "cannot explain", "can't explain", "cant explain",
            "forgot", "don't remember", "dont remember", "not sure", "hard to explain",
            "take photo", "show book", "textbook", "photo", "picture"
        )
        return signals.any { lower.contains(it) }
    }
}

fun hashPin(pin: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(pin.trim().toByteArray(Charsets.UTF_8))
    return digest.joinToString("") { "%02x".format(it) }
}
