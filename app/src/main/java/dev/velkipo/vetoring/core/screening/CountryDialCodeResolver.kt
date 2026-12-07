package dev.velkipo.vetoring.core.screening

import android.content.Context
import android.telephony.TelephonyManager
import java.util.Locale

/**
 * Resolves the device's E.164 calling prefix (e.g. "+34", "+44", "+1") completely offline
 * without requiring extra permissions, using network/SIM ISO country codes or locale fallback.
 */
object CountryDialCodeResolver {

    fun resolveCallingCode(context: Context): String {
        val tm = runCatching {
            context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
        }.getOrNull()

        val countryIso = sequenceOf(
            tm?.networkCountryIso,
            tm?.simCountryIso,
            Locale.getDefault().country
        )
            .mapNotNull { it?.trim()?.uppercase(Locale.US)?.takeIf { code -> code.length == 2 } }
            .firstOrNull()

        return callingCodeForIso(countryIso, Locale.getDefault().language)
    }

    fun callingCodeForIso(countryIso: String?, fallbackLanguage: String? = null): String {
        val code = countryIso?.trim()?.uppercase(Locale.US)
        if (code != null) {
            ISO_TO_DIAL_CODE[code]?.let { return "+$it" }
        }
        return when (fallbackLanguage?.lowercase(Locale.US)) {
            "es" -> "+34"
            "en" -> "+1"
            "fr" -> "+33"
            "de" -> "+49"
            "it" -> "+39"
            "pt" -> "+351"
            else -> "+1"
        }
    }

    private val ISO_TO_DIAL_CODE: Map<String, String> = mapOf(
        "AD" to "376", "AE" to "971", "AF" to "93", "AG" to "1", "AI" to "1",
        "AL" to "355", "AM" to "374", "AO" to "244", "AR" to "54", "AS" to "1",
        "AT" to "43", "AU" to "61", "AW" to "297", "AZ" to "994", "BA" to "387",
        "BB" to "1", "BD" to "880", "BE" to "32", "BF" to "226", "BG" to "359",
        "BH" to "973", "BI" to "257", "BJ" to "229", "BM" to "1", "BN" to "673",
        "BO" to "591", "BR" to "55", "BS" to "1", "BT" to "975", "BW" to "267",
        "BY" to "375", "BZ" to "501", "CA" to "1", "CD" to "243", "CF" to "236",
        "CG" to "242", "CH" to "41", "CI" to "225", "CK" to "682", "CL" to "56",
        "CM" to "237", "CN" to "86", "CO" to "57", "CR" to "506", "CU" to "53",
        "CV" to "238", "CY" to "357", "CZ" to "420", "DE" to "49", "DJ" to "253",
        "DK" to "45", "DM" to "1", "DO" to "1", "DZ" to "213", "EC" to "593",
        "EE" to "372", "EG" to "20", "ER" to "291", "ES" to "34", "ET" to "251",
        "FI" to "358", "FJ" to "679", "FK" to "500", "FM" to "691", "FO" to "298",
        "FR" to "33", "GA" to "241", "GB" to "44", "GD" to "1", "GE" to "995",
        "GF" to "594", "GH" to "233", "GI" to "350", "GL" to "299", "GM" to "220",
        "GN" to "224", "GP" to "590", "GQ" to "240", "GR" to "30", "GT" to "502",
        "GU" to "1", "GW" to "245", "GY" to "592", "HK" to "852", "HN" to "504",
        "HR" to "385", "HT" to "509", "HU" to "36", "ID" to "62", "IE" to "353",
        "IL" to "972", "IN" to "91", "IQ" to "964", "IR" to "98", "IS" to "354",
        "IT" to "39", "JM" to "1", "JO" to "962", "JP" to "81", "KE" to "254",
        "KG" to "996", "KH" to "855", "KI" to "686", "KM" to "269", "KN" to "1",
        "KP" to "850", "KR" to "82", "KW" to "965", "KY" to "1", "KZ" to "7",
        "LA" to "856", "LB" to "961", "LC" to "1", "LI" to "423", "LK" to "94",
        "LR" to "231", "LS" to "266", "LT" to "370", "LU" to "352", "LV" to "371",
        "LY" to "218", "MA" to "212", "MC" to "377", "MD" to "373", "ME" to "382",
        "MG" to "261", "MH" to "692", "MK" to "389", "ML" to "223", "MM" to "95",
        "MN" to "976", "MO" to "853", "MP" to "1", "MQ" to "596", "MR" to "222",
        "MS" to "1", "MT" to "356", "MU" to "230", "MV" to "960", "MW" to "265",
        "MX" to "52", "MY" to "60", "MZ" to "258", "NA" to "264", "NC" to "687",
        "NE" to "227", "NG" to "234", "NI" to "505", "NL" to "31", "NO" to "47",
        "NP" to "977", "NR" to "674", "NU" to "683", "NZ" to "64", "OM" to "968",
        "PA" to "507", "PE" to "51", "PF" to "689", "PG" to "675", "PH" to "63",
        "PK" to "92", "PL" to "48", "PR" to "1", "PS" to "970", "PT" to "351",
        "PW" to "680", "PY" to "595", "QA" to "974", "RE" to "262", "RO" to "40",
        "RS" to "381", "RU" to "7", "RW" to "250", "SA" to "966", "SB" to "677",
        "SC" to "248", "SD" to "249", "SE" to "46", "SG" to "65", "SI" to "386",
        "SK" to "421", "SL" to "232", "SM" to "378", "SN" to "221", "SO" to "252",
        "SR" to "597", "SS" to "211", "ST" to "239", "SV" to "503", "SY" to "963",
        "SZ" to "268", "TC" to "1", "TD" to "235", "TG" to "228", "TH" to "66",
        "TJ" to "992", "TL" to "670", "TM" to "993", "TN" to "216", "TO" to "676",
        "TR" to "90", "TT" to "1", "TV" to "688", "TW" to "886", "TZ" to "255",
        "UA" to "380", "UG" to "256", "UK" to "44", "US" to "1", "UY" to "598",
        "UZ" to "998", "VA" to "379", "VC" to "1", "VE" to "58", "VG" to "1",
        "VI" to "1", "VN" to "84", "VU" to "678", "WS" to "685", "XK" to "383",
        "YE" to "967", "ZA" to "27", "ZM" to "260", "ZW" to "263"
    )
}
