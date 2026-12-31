package dev.rattil.model

/**
 * A city for prayer times. [zone] is its own IANA time zone (prayer times are worked out on
 * its clock); [default] marks the one city a phone in that zone gets when none is chosen.
 */
data class City(
    val id: String,
    val en: String,
    val ar: String,
    val latitude: Double,
    val longitude: Double,
    val zone: String,
    val default: Boolean = true,
)

/**
 * Cities to pick from for prayer times. No location permission: the default is the city of
 * the phone's time zone, and anyone can pick another in Settings. A zone with no city of its
 * own gets the nearest one by clock, and Home asks once which city is right ([isGuess]).
 */
object Cities {
    val all: List<City> = listOf(
        City("cairo", "Cairo", "القاهرة", 30.0444, 31.2357, "Africa/Cairo"),
        City("alexandria", "Alexandria", "الإسكندرية", 31.2001, 29.9187, "Africa/Cairo", default = false),
        City("giza", "Giza", "الجيزة", 30.0131, 31.2089, "Africa/Cairo", default = false),
        City("mansoura", "Mansoura", "المنصورة", 31.0409, 31.3785, "Africa/Cairo", default = false),
        City("tanta", "Tanta", "طنطا", 30.7865, 31.0004, "Africa/Cairo", default = false),
        City("zagazig", "Zagazig", "الزقازيق", 30.5877, 31.5020, "Africa/Cairo", default = false),
        City("port-said", "Port Said", "بورسعيد", 31.2653, 32.3019, "Africa/Cairo", default = false),
        City("suez", "Suez", "السويس", 29.9668, 32.5498, "Africa/Cairo", default = false),
        City("ismailia", "Ismailia", "الإسماعيلية", 30.5965, 32.2715, "Africa/Cairo", default = false),
        City("asyut", "Asyut", "أسيوط", 27.1783, 31.1859, "Africa/Cairo", default = false),
        City("luxor", "Luxor", "الأقصر", 25.6872, 32.6396, "Africa/Cairo", default = false),
        City("aswan", "Aswan", "أسوان", 24.0889, 32.8998, "Africa/Cairo", default = false),
        City("makkah", "Makkah", "مكة المكرمة", 21.4225, 39.8262, "Asia/Riyadh"),
        City("madinah", "Madinah", "المدينة المنورة", 24.4672, 39.6111, "Asia/Riyadh", default = false),
        City("riyadh", "Riyadh", "الرياض", 24.7136, 46.6753, "Asia/Riyadh", default = false),
        City("jeddah", "Jeddah", "جدة", 21.4858, 39.1925, "Asia/Riyadh", default = false),
        City("dubai", "Dubai", "دبي", 25.2048, 55.2708, "Asia/Dubai"),
        City("abu-dhabi", "Abu Dhabi", "أبوظبي", 24.4539, 54.3773, "Asia/Dubai", default = false),
        City("doha", "Doha", "الدوحة", 25.2854, 51.5310, "Asia/Qatar"),
        City("kuwait", "Kuwait City", "الكويت", 29.3759, 47.9774, "Asia/Kuwait"),
        City("manama", "Manama", "المنامة", 26.2235, 50.5876, "Asia/Bahrain"),
        City("muscat", "Muscat", "مسقط", 23.5880, 58.3829, "Asia/Muscat"),
        City("amman", "Amman", "عمّان", 31.9454, 35.9284, "Asia/Amman"),
        City("jerusalem", "Jerusalem", "القدس", 31.7683, 35.2137, "Asia/Jerusalem"),
        City("gaza", "Gaza", "غزة", 31.5017, 34.4668, "Asia/Gaza"),
        City("beirut", "Beirut", "بيروت", 33.8938, 35.5018, "Asia/Beirut"),
        City("damascus", "Damascus", "دمشق", 33.5138, 36.2765, "Asia/Damascus"),
        City("baghdad", "Baghdad", "بغداد", 33.3152, 44.3661, "Asia/Baghdad"),
        City("sanaa", "Sanaa", "صنعاء", 15.3694, 44.1910, "Asia/Aden"),
        City("khartoum", "Khartoum", "الخرطوم", 15.5007, 32.5599, "Africa/Khartoum"),
        City("tripoli", "Tripoli", "طرابلس", 32.8872, 13.1913, "Africa/Tripoli"),
        City("tunis", "Tunis", "تونس", 36.8065, 10.1815, "Africa/Tunis"),
        City("algiers", "Algiers", "الجزائر", 36.7538, 3.0588, "Africa/Algiers"),
        City("casablanca", "Casablanca", "الدار البيضاء", 33.5731, -7.5898, "Africa/Casablanca"),
        City("istanbul", "Istanbul", "إسطنبول", 41.0082, 28.9784, "Europe/Istanbul"),
        City("karachi", "Karachi", "كراتشي", 24.8607, 67.0011, "Asia/Karachi"),
        City("dhaka", "Dhaka", "دكا", 23.8103, 90.4125, "Asia/Dhaka"),
        City("kuala-lumpur", "Kuala Lumpur", "كوالالمبور", 3.1390, 101.6869, "Asia/Kuala_Lumpur"),
        City("jakarta", "Jakarta", "جاكرتا", -6.2088, 106.8456, "Asia/Jakarta"),
        City("london", "London", "لندن", 51.5074, -0.1278, "Europe/London"),
        City("paris", "Paris", "باريس", 48.8566, 2.3522, "Europe/Paris"),
        City("berlin", "Berlin", "برلين", 52.5200, 13.4050, "Europe/Berlin"),
        City("new-york", "New York", "نيويورك", 40.7128, -74.0060, "America/New_York"),
        City("toronto", "Toronto", "تورونتو", 43.6532, -79.3832, "America/Toronto"),
        City("dammam", "Dammam", "الدمام", 26.4207, 50.0888, "Asia/Riyadh", default = false),
        City("erbil", "Erbil", "أربيل", 36.1911, 44.0092, "Asia/Baghdad", default = false),
        City("ankara", "Ankara", "أنقرة", 39.9334, 32.8597, "Europe/Istanbul", default = false),
        City("lahore", "Lahore", "لاهور", 31.5204, 74.3587, "Asia/Karachi", default = false),
        City("islamabad", "Islamabad", "إسلام آباد", 33.6844, 73.0479, "Asia/Karachi", default = false),
        City("delhi", "Delhi", "دلهي", 28.6139, 77.209, "Asia/Kolkata"),
        City("mumbai", "Mumbai", "مومباي", 19.076, 72.8777, "Asia/Kolkata", default = false),
        City("hyderabad", "Hyderabad", "حيدر آباد", 17.385, 78.4867, "Asia/Kolkata", default = false),
        City("kabul", "Kabul", "كابل", 34.5553, 69.2075, "Asia/Kabul"),
        City("tehran", "Tehran", "طهران", 35.6892, 51.389, "Asia/Tehran"),
        City("baku", "Baku", "باكو", 40.4093, 49.8671, "Asia/Baku"),
        City("tashkent", "Tashkent", "طشقند", 41.2995, 69.2401, "Asia/Tashkent"),
        City("dushanbe", "Dushanbe", "دوشنبه", 38.5598, 68.787, "Asia/Dushanbe"),
        City("almaty", "Almaty", "ألماتي", 43.222, 76.8512, "Asia/Almaty"),
        City("colombo", "Colombo", "كولومبو", 6.9271, 79.8612, "Asia/Colombo"),
        City("male", "Malé", "ماليه", 4.1755, 73.5093, "Indian/Maldives"),
        City("singapore", "Singapore", "سنغافورة", 1.3521, 103.8198, "Asia/Singapore"),
        City("brunei", "Bandar Seri Begawan", "بندر سري بكاوان", 4.9031, 114.9398, "Asia/Brunei"),
        City("surabaya", "Surabaya", "سورابايا", -7.2575, 112.7521, "Asia/Jakarta", default = false),
        City("makassar", "Makassar", "ماكاسار", -5.1477, 119.4327, "Asia/Makassar"),
        City("bangkok", "Bangkok", "بانكوك", 13.7563, 100.5018, "Asia/Bangkok"),
        City("manila", "Manila", "مانيلا", 14.5995, 120.9842, "Asia/Manila"),
        City("beijing", "Beijing", "بكين", 39.9042, 116.4074, "Asia/Shanghai"),
        City("urumqi", "Urumqi", "أورومتشي", 43.8256, 87.6168, "Asia/Urumqi"),
        City("seoul", "Seoul", "سول", 37.5665, 126.978, "Asia/Seoul"),
        City("tokyo", "Tokyo", "طوكيو", 35.6762, 139.6503, "Asia/Tokyo"),
        City("lagos", "Lagos", "لاغوس", 6.5244, 3.3792, "Africa/Lagos"),
        City("kano", "Kano", "كانو", 12.0022, 8.592, "Africa/Lagos", default = false),
        City("dakar", "Dakar", "داكار", 14.7167, -17.4677, "Africa/Dakar"),
        City("nouakchott", "Nouakchott", "نواكشوط", 18.0735, -15.9582, "Africa/Nouakchott"),
        City("bamako", "Bamako", "باماكو", 12.6392, -8.0029, "Africa/Bamako"),
        City("niamey", "Niamey", "نيامي", 13.5116, 2.1254, "Africa/Niamey"),
        City("ndjamena", "N'Djamena", "انجامينا", 12.1348, 15.0557, "Africa/Ndjamena"),
        City("accra", "Accra", "أكرا", 5.6037, -0.187, "Africa/Accra"),
        City("addis-ababa", "Addis Ababa", "أديس أبابا", 9.03, 38.74, "Africa/Addis_Ababa"),
        City("djibouti", "Djibouti", "جيبوتي", 11.5721, 43.1456, "Africa/Djibouti"),
        City("mogadishu", "Mogadishu", "مقديشو", 2.0469, 45.3182, "Africa/Mogadishu"),
        City("nairobi", "Nairobi", "نيروبي", -1.2921, 36.8219, "Africa/Nairobi"),
        City("dar-es-salaam", "Dar es Salaam", "دار السلام", -6.7924, 39.2083, "Africa/Dar_es_Salaam"),
        City("johannesburg", "Johannesburg", "جوهانسبرغ", -26.2041, 28.0473, "Africa/Johannesburg"),
        City("cape-town", "Cape Town", "كيب تاون", -33.9249, 18.4241, "Africa/Johannesburg", default = false),
        City("birmingham", "Birmingham", "برمنغهام", 52.4862, -1.8904, "Europe/London", default = false),
        City("dublin", "Dublin", "دبلن", 53.3498, -6.2603, "Europe/Dublin"),
        City("madrid", "Madrid", "مدريد", 40.4168, -3.7038, "Europe/Madrid"),
        City("rome", "Rome", "روما", 41.9028, 12.4964, "Europe/Rome"),
        City("brussels", "Brussels", "بروكسل", 50.8503, 4.3517, "Europe/Brussels"),
        City("amsterdam", "Amsterdam", "أمستردام", 52.3676, 4.9041, "Europe/Amsterdam"),
        City("zurich", "Zurich", "زيورخ", 47.3769, 8.5417, "Europe/Zurich"),
        City("vienna", "Vienna", "فيينا", 48.2082, 16.3738, "Europe/Vienna"),
        City("copenhagen", "Copenhagen", "كوبنهاغن", 55.6761, 12.5683, "Europe/Copenhagen"),
        City("oslo", "Oslo", "أوسلو", 59.9139, 10.7522, "Europe/Oslo"),
        City("stockholm", "Stockholm", "ستوكهولم", 59.3293, 18.0686, "Europe/Stockholm"),
        City("athens", "Athens", "أثينا", 37.9838, 23.7275, "Europe/Athens"),
        City("sarajevo", "Sarajevo", "سراييفو", 43.8563, 18.4131, "Europe/Sarajevo"),
        City("moscow", "Moscow", "موسكو", 55.7558, 37.6173, "Europe/Moscow"),
        City("kazan", "Kazan", "قازان", 55.7963, 49.1088, "Europe/Moscow", default = false),
        City("montreal", "Montreal", "مونتريال", 45.5017, -73.5673, "America/Toronto", default = false),
        City("dearborn", "Dearborn", "ديربورن", 42.3223, -83.1763, "America/Detroit"),
        City("chicago", "Chicago", "شيكاغو", 41.8781, -87.6298, "America/Chicago"),
        City("houston", "Houston", "هيوستن", 29.7604, -95.3698, "America/Chicago", default = false),
        City("denver", "Denver", "دنفر", 39.7392, -104.9903, "America/Denver"),
        City("calgary", "Calgary", "كالغاري", 51.0447, -114.0719, "America/Edmonton"),
        City("phoenix", "Phoenix", "فينيكس", 33.4484, -112.074, "America/Phoenix"),
        City("los-angeles", "Los Angeles", "لوس أنجلوس", 34.0522, -118.2437, "America/Los_Angeles"),
        City("vancouver", "Vancouver", "فانكوفر", 49.2827, -123.1207, "America/Vancouver"),
        City("mexico-city", "Mexico City", "مكسيكو سيتي", 19.4326, -99.1332, "America/Mexico_City"),
        City("sao-paulo", "São Paulo", "ساو باولو", -23.5505, -46.6333, "America/Sao_Paulo"),
        City("buenos-aires", "Buenos Aires", "بوينس آيرس", -34.6037, -58.3816, "America/Argentina/Buenos_Aires"),
        City("perth", "Perth", "بيرث", -31.9505, 115.8605, "Australia/Perth"),
        City("brisbane", "Brisbane", "بريزبن", -27.4698, 153.0251, "Australia/Brisbane"),
        City("sydney", "Sydney", "سيدني", -33.8688, 151.2093, "Australia/Sydney"),
        City("melbourne", "Melbourne", "ملبورن", -37.8136, 144.9631, "Australia/Melbourne"),
        City("auckland", "Auckland", "أوكلاند", -36.8485, 174.7633, "Pacific/Auckland"),
    )

    fun byId(id: String?): City? = all.firstOrNull { it.id == id }

    /** Older names some phones still give for the same zones. */
    private val aliases = mapOf(
        "Asia/Calcutta" to "Asia/Kolkata",
        "America/Buenos_Aires" to "America/Argentina/Buenos_Aires",
        "America/Montreal" to "America/Toronto",
        "Asia/Istanbul" to "Europe/Istanbul",
        "Turkey" to "Europe/Istanbul",
        "Egypt" to "Africa/Cairo",
        "Europe/Belfast" to "Europe/London",
        "GB" to "Europe/London",
        "Asia/Ujung_Pandang" to "Asia/Makassar",
        "Asia/Chongqing" to "Asia/Shanghai",
        "Asia/Kashgar" to "Asia/Urumqi",
        "US/Central" to "America/Chicago",
        "US/Eastern" to "America/New_York",
        "US/Mountain" to "America/Denver",
        "US/Pacific" to "America/Los_Angeles",
        "US/Michigan" to "America/Detroit",
        "Australia/NSW" to "Australia/Sydney",
        "Australia/ACT" to "Australia/Sydney",
        "Australia/Victoria" to "Australia/Melbourne",
        "Australia/West" to "Australia/Perth",
        "NZ" to "Pacific/Auckland",
    )

    /** The city of [zone] itself, or of an older name for it; null when the list has none. */
    fun ofZone(zone: String): City? {
        val id = aliases[zone] ?: zone
        return all.firstOrNull { it.zone == id && it.default }
    }

    /**
     * The city for the phone's time zone: its own, or else the one nearest by clock (the same
     * standard offset, else the closest), Makkah if the zone is unknown.
     */
    fun defaultFor(zone: String): City {
        ofZone(zone)?.let { return it }
        val offset = standardOffset(zone) ?: return byId("makkah")!!
        return all.filter { it.default }.minWith(compareBy({ kotlin.math.abs(standardOffset(it.zone)!! - offset) }, { all.indexOf(it) }))
    }

    /** Whether the default for [zone] is only a guess by clock (Home then asks once). */
    fun isGuess(zone: String): Boolean = ofZone(zone) == null

    /**
     * The clock prayer times are told on: a chosen city's own zone, else the phone's (a city
     * guessed by clock keeps the phone's time).
     */
    fun zoneOf(id: String?, phone: java.time.ZoneId): java.time.ZoneId =
        byId(id)?.let { runCatching { java.time.ZoneId.of(it.zone) }.getOrNull() } ?: phone

    /**
     * The day (epoch day) it is at [at] for the reader: on the chosen city's clock, as its prayer
     * times are, else the phone's. Home, the reader, reminders and widgets all count days by it.
     */
    fun dayOf(id: String?, at: java.time.Instant, phone: java.time.ZoneId): Long =
        at.atZone(zoneOf(id, phone)).toLocalDate().toEpochDay()

    /** The chosen city, or the time zone's when none is chosen. */
    fun resolve(id: String?, zone: String): City = byId(id) ?: defaultFor(zone)

    /**
     * The cities whose name, Arabic or English, has a word starting with [query] (tester 218
     * #50: a list of a hundred cities wants a search). Arabic is matched plain, so «الاسكندرية»
     * finds «الإسكندرية» and «مكه» finds «مكة»; «ال» at a word's start is optional. Empty: all.
     */
    fun matching(query: String): List<City> {
        val q = fold(query)
        if (q.isEmpty()) return all
        return all.filter { c -> listOf(c.en, c.ar).any { name -> words(name).any { it.startsWith(q) || bare(it).startsWith(bare(q)) } || fold(name).startsWith(q) } }
    }

    private fun fold(text: String) = QuranSearch.plain(text).lowercase()

    private fun words(name: String) = fold(name).split(' ', '-').filter { it.isNotEmpty() }

    private fun bare(word: String) = if (word.startsWith("ال") && word.length > 3) word.drop(2) else word

    private fun standardOffset(zone: String): Int? = runCatching {
        java.time.ZoneId.of(zone).rules.getStandardOffset(java.time.Instant.parse("2026-01-15T12:00:00Z")).totalSeconds
    }.getOrNull()
}
