package ru.mikkikss.myschool.data

/**
 * Verified Russian regional portals running the МЭШ / «Моя школа» mobile API.
 */
enum class Region(
    val id: String,
    val title: String,
    val shortTitle: String,
    val domain: String,
    val code: String,
    val baseUrl: String,
    val dSchoolUrl: String = baseUrl,
    val cookieDomain: String,
    val supportsLegacyProfilesId: Boolean = false,
    val isMoscow: Boolean = false,
    val matchHints: List<String>,
) {
    TATARSTAN(
        id = "tatarstan",
        title = "Республика Татарстан",
        shortTitle = "Татарстан",
        domain = "ms-edu.tatar.ru",
        code = "16",
        baseUrl = "https://ms-edu.tatar.ru/",
        cookieDomain = ".tatar.ru",
        matchHints = listOf("ms-edu.tatar.ru", "tatar.ru"),
    ),
    MOSCOW(
        id = "moscow",
        title = "Москва (МЭШ)",
        shortTitle = "Москва",
        domain = "school.mos.ru",
        code = "77",
        baseUrl = "https://school.mos.ru/",
        dSchoolUrl = "https://dnevnik.mos.ru/",
        cookieDomain = ".mos.ru",
        supportsLegacyProfilesId = true,
        isMoscow = true,
        matchHints = listOf("school.mos.ru", "dnevnik.mos.ru", "mos.ru"),
    ),
    MOSREG(
        id = "mosreg",
        title = "Московская область",
        shortTitle = "Подмосковье",
        domain = "authedu.mosreg.ru",
        code = "50",
        baseUrl = "https://authedu.mosreg.ru/",
        dSchoolUrl = "https://myschool.mosreg.ru/",
        cookieDomain = ".mosreg.ru",
        supportsLegacyProfilesId = true,
        matchHints = listOf("mosreg.ru"),
    ),
    KALUGA(
        id = "kaluga",
        title = "Калужская область",
        shortTitle = "Калуга",
        domain = "education.admoblkaluga.ru",
        code = "40",
        baseUrl = "https://education.admoblkaluga.ru/",
        cookieDomain = ".admoblkaluga.ru",
        matchHints = listOf("admoblkaluga.ru"),
    ),
    TYUMEN(
        id = "tyumen",
        title = "Тюменская область",
        shortTitle = "Тюмень",
        domain = "myschool.72to.ru",
        code = "72",
        baseUrl = "https://myschool.72to.ru/",
        cookieDomain = ".72to.ru",
        matchHints = listOf("72to.ru"),
    ),
    DAGESTAN(
        id = "dagestan",
        title = "Республика Дагестан",
        shortTitle = "Дагестан",
        domain = "myschool.05edu.ru",
        code = "05",
        baseUrl = "https://myschool.05edu.ru/",
        cookieDomain = ".05edu.ru",
        matchHints = listOf("05edu.ru"),
    ),
    YANAO(
        id = "yanao",
        title = "Ямало-Ненецкий АО",
        shortTitle = "ЯНАО",
        domain = "school.yanao.ru",
        code = "89",
        baseUrl = "https://school.yanao.ru/",
        cookieDomain = ".yanao.ru",
        matchHints = listOf("yanao.ru"),
    ),
    BASHKORTOSTAN(
        id = "bashkortostan",
        title = "Республика Башкортостан",
        shortTitle = "Башкортостан",
        domain = "dnevnik.edurb.ru",
        code = "02",
        baseUrl = "https://dnevnik.edurb.ru/",
        cookieDomain = ".edurb.ru",
        matchHints = listOf("edurb.ru"),
    ),
    KARELIA(
        id = "karelia",
        title = "Республика Карелия",
        shortTitle = "Карелия",
        domain = "karelia.minedu.ru",
        code = "10",
        baseUrl = "https://karelia.minedu.ru/",
        cookieDomain = ".minedu.ru",
        matchHints = listOf("karelia.minedu.ru", "minedu.ru"),
    ),
    VOLOGDA(
        id = "vologda",
        title = "Вологодская область",
        shortTitle = "Вологда",
        domain = "dnevnik.edu35.ru",
        code = "35",
        baseUrl = "https://dnevnik.edu35.ru/",
        cookieDomain = ".edu35.ru",
        matchHints = listOf("edu35.ru"),
    ),
    TVER(
        id = "tver",
        title = "Тверская область",
        shortTitle = "Тверь",
        domain = "dnevnik.tvobr.ru",
        code = "69",
        baseUrl = "https://dnevnik.tvobr.ru/",
        cookieDomain = ".tvobr.ru",
        matchHints = listOf("tvobr.ru"),
    ),
    MURMANSK(
        id = "murmansk",
        title = "Мурманская область",
        shortTitle = "Мурманск",
        domain = "edu.mso51.ru",
        code = "51",
        baseUrl = "https://edu.mso51.ru/",
        cookieDomain = ".mso51.ru",
        matchHints = listOf("mso51.ru"),
    );

    val apiUrl: String
        get() = "${baseUrl.trimEnd('/')}/api/"

    fun esiaAuthUrl(state: String): String =
        "${baseUrl}v3/auth/esia/login?redirect_url=$REDIRECT_URI&state=$state"

    fun passwordAuthUrl(state: String): String =
        "${baseUrl}v3/auth/kauth/login?redirect_url=$REDIRECT_URI&state=$state"

    companion object {
        const val REDIRECT_URI = "dnevnik-mes://authRegionRedirect"

        fun byId(id: String?): Region =
            entries.firstOrNull { it.id == id } ?: TATARSTAN

        fun matchByIssuer(rawIssuer: String): Region? {
            val lower = rawIssuer.lowercase()
            return entries.firstOrNull { r -> r.matchHints.any { lower.contains(it) } }
        }
    }
}
