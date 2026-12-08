package com.capji.vpn.data

import java.util.Locale

/**
 * Country metadata: ISO code -> flag emoji, English + Arabic names and search aliases.
 * Unknown codes fall back to the platform locale data (ICU on Android).
 */
object Countries {

    data class Info(val iso: String, val en: String, val ar: String, val aliases: List<String>)

    // ISO | English | Arabic | aliases (comma separated, Arabic or English)
    private const val TABLE = """
AE|United Arab Emirates|الإمارات العربية المتحدة|uae,emirates,dubai,الامارات,دبي
AL|Albania|ألبانيا|
AM|Armenia|أرمينيا|
AR|Argentina|الأرجنتين|
AT|Austria|النمسا|
AU|Australia|أستراليا|
AZ|Azerbaijan|أذربيجان|
BA|Bosnia and Herzegovina|البوسنة والهرسك|
BD|Bangladesh|بنغلاديش|
BE|Belgium|بلجيكا|
BG|Bulgaria|بلغاريا|
BH|Bahrain|البحرين|
BR|Brazil|البرازيل|
BY|Belarus|بيلاروسيا|
CA|Canada|كندا|
CH|Switzerland|سويسرا|
CL|Chile|تشيلي|
CN|China|الصين|
CO|Colombia|كولومبيا|
CY|Cyprus|قبرص|
CZ|Czechia|التشيك|czech republic,تشيكيا
DE|Germany|ألمانيا|deutschland,المانيا
DK|Denmark|الدنمارك|
DZ|Algeria|الجزائر|
EE|Estonia|إستونيا|
EG|Egypt|مصر|
ES|Spain|إسبانيا|اسبانيا
FI|Finland|فنلندا|
FR|France|فرنسا|
GB|United Kingdom|المملكة المتحدة|uk,great britain,britain,england,london,بريطانيا,انجلترا,إنجلترا,لندن
GE|Georgia|جورجيا|
GR|Greece|اليونان|
HK|Hong Kong|هونغ كونغ|هونج كونج
HR|Croatia|كرواتيا|
HU|Hungary|المجر|هنغاريا
ID|Indonesia|إندونيسيا|اندونيسيا
IE|Ireland|أيرلندا|ايرلندا
IL|Israel|إسرائيل|
IN|India|الهند|
IQ|Iraq|العراق|
IR|Iran|إيران|ايران
IS|Iceland|أيسلندا|ايسلندا
IT|Italy|إيطاليا|ايطاليا
JO|Jordan|الأردن|الاردن
JP|Japan|اليابان|tokyo,طوكيو
KE|Kenya|كينيا|
KG|Kyrgyzstan|قيرغيزستان|
KH|Cambodia|كمبوديا|
KR|South Korea|كوريا الجنوبية|korea,korea republic of,seoul,كوريا,سيول
KW|Kuwait|الكويت|
KZ|Kazakhstan|كازاخستان|
LB|Lebanon|لبنان|
LK|Sri Lanka|سريلانكا|
LT|Lithuania|ليتوانيا|
LU|Luxembourg|لوكسمبورغ|
LV|Latvia|لاتفيا|
LY|Libya|ليبيا|
MA|Morocco|المغرب|
MD|Moldova|مولدوفا|
MM|Myanmar|ميانمار|
MN|Mongolia|منغوليا|
MX|Mexico|المكسيك|
MY|Malaysia|ماليزيا|
NG|Nigeria|نيجيريا|
NL|Netherlands|هولندا|holland,amsterdam,امستردام,أمستردام
NO|Norway|النرويج|
NP|Nepal|نيبال|
NZ|New Zealand|نيوزيلندا|نيوزلندا
OM|Oman|عُمان|عمان,سلطنة عمان
PE|Peru|بيرو|
PH|Philippines|الفلبين|
PK|Pakistan|باكستان|
PL|Poland|بولندا|
PS|Palestine|فلسطين|
PT|Portugal|البرتغال|
QA|Qatar|قطر|
RO|Romania|رومانيا|
RS|Serbia|صربيا|
RU|Russia|روسيا|russian federation,moscow,موسكو
SA|Saudi Arabia|السعودية|ksa,المملكة العربية السعودية,السعوديه
SD|Sudan|السودان|
SE|Sweden|السويد|
SG|Singapore|سنغافورة|سنغافوره
SI|Slovenia|سلوفينيا|
SK|Slovakia|سلوفاكيا|
SY|Syria|سوريا|
TH|Thailand|تايلاند|
TN|Tunisia|تونس|
TR|Turkey|تركيا|turkiye,türkiye,istanbul,اسطنبول
TW|Taiwan|تايوان|
UA|Ukraine|أوكرانيا|اوكرانيا
US|United States|الولايات المتحدة|usa,america,united states of america,امريكا,أمريكا,الولايات المتحده
UZ|Uzbekistan|أوزبكستان|
VE|Venezuela|فنزويلا|
VN|Vietnam|فيتنام|viet nam
YE|Yemen|اليمن|
ZA|South Africa|جنوب أفريقيا|جنوب افريقيا
"""

    private val byIso: Map<String, Info> = TABLE.lineSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .map { line ->
            val p = line.split('|')
            Info(
                iso = p[0],
                en = p[1],
                ar = p[2],
                aliases = p.getOrElse(3) { "" }.split(',').map { it.trim() }.filter { it.isNotEmpty() },
            )
        }
        .associateBy { it.iso }

    fun isValidIso(iso: String?): Boolean =
        iso != null && iso.length == 2 && iso.all { it in 'A'..'Z' || it in 'a'..'z' }

    /** Flag emoji built from the two regional-indicator symbols, e.g. "GB" -> 🇬🇧. */
    fun flag(iso: String): String {
        if (!isValidIso(iso)) return "🌐" // globe
        val sb = StringBuilder()
        for (c in iso.uppercase()) sb.appendCodePoint(0x1F1E6 + (c - 'A'))
        return sb.toString()
    }

    fun nameEn(iso: String, fallback: String = ""): String {
        val code = iso.uppercase()
        byIso[code]?.let { return it.en }
        if (fallback.isNotBlank()) return fallback
        val d = platformName(code, Locale.ENGLISH)
        return if (d.isNullOrBlank() || d == code) code else d
    }

    fun nameAr(iso: String, fallback: String = ""): String {
        val code = iso.uppercase()
        byIso[code]?.let { return it.ar }
        val d = platformName(code, Locale.forLanguageTag("ar"))
        return when {
            !d.isNullOrBlank() && d != code -> d
            fallback.isNotBlank() -> fallback
            else -> code
        }
    }

    private fun platformName(code: String, inLocale: Locale): String? = try {
        Locale.Builder().setRegion(code).build().getDisplayCountry(inLocale)
    } catch (_: Exception) {
        null
    }

    fun aliases(iso: String): List<String> = byIso[iso.uppercase()]?.aliases ?: emptyList()

    /** Display name in the requested language (Arabic when [arabic] is true). */
    fun displayName(iso: String, arabic: Boolean, fallback: String = ""): String =
        if (arabic) nameAr(iso, fallback) else nameEn(iso, fallback)

    val knownCodes: Set<String> get() = byIso.keys
}
