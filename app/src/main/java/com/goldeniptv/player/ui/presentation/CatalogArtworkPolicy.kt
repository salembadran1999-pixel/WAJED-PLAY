package com.goldeniptv.player.ui.presentation

import java.text.Normalizer
import java.util.Locale

/** Presentation only: never changes provider item/category identity, order or names. */
internal object CatalogArtworkPolicy {
    private val marks = Regex("\\p{M}+")
    private val separators = Regex("[^\\p{L}\\p{N}]+")
    private val bracketCode = Regex("^\\s*[\\[({]([A-Za-z]{2,3})[\\])}]")
    private val prefixCode = Regex("^\\s*([A-Za-z]{2,3})\\s*[:|]")
    private fun normalize(value: String): String =
        separators.replace(marks.replace(Normalizer.normalize(value.lowercase(Locale.ROOT), Normalizer.Form.NFD), "")
            .replace('ى', 'ي').replace('ة', 'ه').replace("ـ", ""), " ").trim()

    private val aliases = linkedMapOf(
        "eg" to "egypt|egyptian|مصر|مصري|المصريه",
        "sa" to "ksa|saudi arabia|saudi|السعوديه|سعودي",
        "ae" to "uae|united arab emirates|emirates|الامارات|امارات",
        "kw" to "kuwait|الكويت|كويتي",
        "qa" to "qatar|قطر|قطري",
        "bh" to "bahrain|البحرين|بحريني",
        "om" to "oman|سلطنه عمان|عماني|عمان",
        "ye" to "yemen|اليمن|يمني",
        "jo" to "jordan|الاردن|اردني",
        "ps" to "palestine|فلسطين|فلسطيني",
        "lb" to "lebanon|لبنان|لبناني",
        "sy" to "syria|سوريا|سوريه|سوري",
        "iq" to "iraq|العراق|عراقي",
        "ma" to "morocco|المغرب|مغربي|maroc",
        "dz" to "algeria|الجزائر|جزائري|algerie",
        "tn" to "tunisia|تونس|تونسي|tunisie",
        "ly" to "libya|ليبيا|ليبي",
        "sd" to "sudan|السودان|سوداني",
        "mr" to "mauritania|موريتانيا",
        "so" to "somalia|الصومال",
        "tr" to "turkey|turkiye|تركيا|تركي",
        "gb" to "uk|united kingdom|britain|england|بريطانيا|انجلترا|المملكه المتحده",
        "fr" to "france|french|فرنسا|فرنسي",
        "de" to "germany|deutschland|المانيا|الماني",
        "it" to "italy|italia|ايطاليا|ايطالي",
        "es" to "spain|espana|اسبانيا|اسباني",
        "pt" to "portugal|البرتغال|برتغالي",
        "nl" to "netherlands|holland|هولندا",
        "be" to "belgium|belgie|بلجيكا",
        "ch" to "switzerland|سويسرا",
        "at" to "austria|النمسا",
        "se" to "sweden|السويد",
        "no" to "norway|النرويج",
        "dk" to "denmark|الدنمارك",
        "fi" to "finland|فنلندا",
        "gr" to "greece|اليونان",
        "pl" to "poland|بولندا",
        "hu" to "hungary|hungarian|magyar|magyarorszag|المجر|مجر|مجري|المجريه|هنغاريا|هنغاري|هنجاريا",
        "ro" to "romania|رومانيا",
        "ua" to "ukraine|اوكرانيا",
        "ru" to "russia|روسيا|روسي",
        "us" to "usa|united states|امريكا|الولايات المتحده",
        "ca" to "canada|كندا",
        "mx" to "mexico|المكسيك",
        "br" to "brazil|brasil|البرازيل",
        "co" to "colombia|colombian|كولومبيا|كلومبيا|كولومبي|كلومبي|الكولومبيه",
        "ar" to "argentina|الارجنتين",
        "in" to "india|الهند|هندي",
        "pk" to "pakistan|باكستان",
        "bd" to "bangladesh|بنغلاديش",
        "af" to "afghanistan|افغانستان",
        "ir" to "iran|ايران",
        "cn" to "china|الصين",
        "jp" to "japan|اليابان",
        "kr" to "south korea|كوريا الجنوبيه",
        "id" to "indonesia|اندونيسيا",
        "my" to "malaysia|ماليزيا",
        "ph" to "philippines|الفلبين",
        "au" to "australia|استراليا",
        "nz" to "new zealand|نيوزيلندا",
        "za" to "south africa|جنوب افريقيا"
    ).mapValues { (_, names) -> names.split('|').map(::normalize) }

    /** Short ISO codes are accepted only in explicit tags or on their own.
     * AR is commonly 'Arabic' in IPTV; don't interpret AR alone as Argentina.
     * Mixed countries get a generic category icon rather than a misleading flag.
     */
    fun countryCode(label: String): String? {
        val normalized = normalize(label)
        if (normalized.isEmpty()) return null
        val padded = " $normalized "
        val matched = aliases.filterValues { names -> names.any { " $it " in padded } }.keys.toMutableSet()
        val tag = (bracketCode.find(label) ?: prefixCode.find(label))?.groupValues?.get(1)?.lowercase(Locale.ROOT)
            ?: normalized.takeIf { it.length == 2 }
        val mapped = when (tag) { "uk" -> "gb"; "ar" -> null; else -> tag }
        if (mapped != null && mapped in aliases) matched.add(mapped)
        return matched.singleOrNull()
    }

    private val quality = setOf("hd", "fhd", "uhd", "sd", "4k", "8k", "hevc", "h265", "tv", "live", "ar")
    fun logoLetters(title: String): String {
        val words = normalize(title).split(' ').filter { it.isNotBlank() && it !in quality }
        if (words.isEmpty()) return "TV"
        return (if (words.size == 1) words[0].take(2) else words[0].take(1) + words[1].take(1)).uppercase(Locale.ROOT)
    }

    fun logoColorIndex(title: String, paletteSize: Int): Int {
        require(paletteSize > 0)
        return Math.floorMod(normalize(title).hashCode(), paletteSize)
    }

    fun logoCandidates(logo: String, poster: String): List<String> =
        listOf(logo, poster).map(String::trim).filter {
            it.startsWith("https://", ignoreCase = true) || it.startsWith("http://", ignoreCase = true)
        }.distinct()

    enum class PackageBrand {
        MBC, OSN, NETFLIX, SHAHID, BEIN_SPORTS, BEIN_ENTERTAINMENT, ROTANA, ART,
        SSC, ABU_DHABI_SPORTS, DUBAI_SPORTS, PRIME_VIDEO,
        WWE, THMANYAH, SHASH, STARZPLAY, ALWAN, ARABC, STC, ALKASS,
        ROYA, ALFAJER, ALMAJD, ZINA, ONC, BABYTV, FORJA, POWER_CINEMA, ALRABIAA,
        SPOTIFY, ANGHAMI, TOD, SOLO_SPORT, SHAARAWY,
        ALJAZEERA, ALARABIYA, ALHADATH, SKY_NEWS, BBC, CNN, ALQAHERA,
        ALMASHHAD, RT_ARABIC, FRANCE24, ASHARQ, DW, ALGHAD, ALEKHBARIYA, EXTRA_NEWS, AMOS
    }

    // Match whole normalized names, never substrings like ART in CARTOON.
    // Recognized brands outrank country flags (e.g. [QA] beIN Sports).
    private val brandAliases = linkedMapOf(
        PackageBrand.MBC to "mbc|mbc1|mbc2|mbc3|mbc4|mbc5|ام بي سي|ام بي سي",
        PackageBrand.OSN to "osn|osnplus|osn plus|او اس ان|اوربت شوتايم",
        PackageBrand.NETFLIX to "netflix|net flix|نتفليكس|نت فليكس|نت غليكس|نتفلكس|نيتفليكس",
        PackageBrand.SHAHID to "shahid|shahid vip|shahidvip|شاهد",
        PackageBrand.ROTANA to "rotana|روتانا",
        PackageBrand.ART to "art|اي ار تي|راديو وتلفزيون العرب",
        PackageBrand.SSC to "ssc|ssc1|ssc2|ssc3|اس اس سي|الرياضيه السعوديه",
        PackageBrand.ABU_DHABI_SPORTS to "abu dhabi sports|ad sports|ابوظبي الرياضيه|ابو ظبي الرياضيه",
        PackageBrand.DUBAI_SPORTS to "dubai sports|دبي الرياضيه",
        PackageBrand.PRIME_VIDEO to "prime video|amazon prime|primevideo|برايم فيديو|امازون برايم",
        PackageBrand.WWE to "wwe|wwe golden",
        PackageBrand.THMANYAH to "thmanyah|thamanyah|thamaniyah|ثمانية|ثمانيه",
        PackageBrand.SHASH to "shash|shasha|shaasha|shash sport|shash sports|shasha sport|shasha sports|shaasha sports|شاش|شاشا|شاشا سبورت|شاشا الرياضيه",
        PackageBrand.STARZPLAY to "starzplay|starz play|starz play sports|ستارز بلاي",
        PackageBrand.ALWAN to "alwan sports|alwan sport|alwan|alwan alriyadia|الوان رياضه|الوان الرياضيه|الوان سبورت|الوان",
        PackageBrand.ARABC to "arabc sports|arabc sport|arabic sports|الرياضه العربيه",
        PackageBrand.STC to "stc sport|stc sports|stc tv|اس تي سي سبورت",
        PackageBrand.ALKASS to "alkass|al kass|alkas|al kas|al kass sports|alkass sports|الكاس|قنوات الكاس",
        PackageBrand.ROYA to "roya tv|roya|رؤيا",
        PackageBrand.ALFAJER to "alfajer|alfajertv|fajer tv|al fajer tv|al fajr tv|al fajer|al fajr|الفجر|تلفزيون الفجر",
        PackageBrand.ALMAJD to "almajed|almajd|al majd|al majed|المجد",
        PackageBrand.ZINA to "zina tv|zina|زينا",
        PackageBrand.ONC to "onc|on c|on cinema|اون سي",
        PackageBrand.BABYTV to "baby tv|babytv|بيبي تي في",
        PackageBrand.FORJA to "forja tv|forja|فورجا|فرجه",
        PackageBrand.POWER_CINEMA to "power cinema|باور سينما",
        PackageBrand.ALRABIAA to "alrabiaa|al rabiaa|al rabia|الرابعه",
        PackageBrand.SPOTIFY to "spotify|سبوتيفاي",
        PackageBrand.ANGHAMI to "anghami|انغامي",
        PackageBrand.TOD to "tod|tod by bein|تود",
        PackageBrand.SOLO_SPORT to "solo sport|solo sports|solo network|سولو سبورت",
        PackageBrand.SHAARAWY to "shaarawy|sharawy|al shaarawy|al sharawy|الشعراوي",
        PackageBrand.ALJAZEERA to "al jazeera|aljazeera|الجزيره",
        PackageBrand.ALARABIYA to "al arabiya|alarabiya|العربيه الاخباريه|قناه العربيه",
        PackageBrand.ALHADATH to "al hadath|alhadath|الحدث",
        PackageBrand.SKY_NEWS to "sky news|skynews|سكاي نيوز",
        PackageBrand.BBC to "bbc|bbc news|بي بي سي",
        PackageBrand.CNN to "cnn|سي ان ان",
        PackageBrand.ALQAHERA to "al qahera news|alqahera|القاهره الاخباريه",
        PackageBrand.ALMASHHAD to "al mashhad|almashhad|المشهد",
        PackageBrand.RT_ARABIC to "rt arabic|russia today|روسيا اليوم",
        PackageBrand.FRANCE24 to "france 24|france24|فرانس 24",
        PackageBrand.ASHARQ to "asharq|al sharq news|الشرق للاخبار|الشرق",
        PackageBrand.DW to "dw|deutsche welle|دويتشه فيله",
        PackageBrand.ALGHAD to "alghad|al ghad|الغد",
        PackageBrand.ALEKHBARIYA to "alekhbariya|al ekhbariya|الاخباريه السعوديه",
        PackageBrand.EXTRA_NEWS to "extra news|extranews|اكسترا نيوز",
        PackageBrand.AMOS to "amos|amos satellite|اموس|عاموس"
    ).mapValues { (_, names) -> names.split('|').map(::normalize) }

    fun packageBrand(label: String): PackageBrand? {
        val value = " ${normalize(label)} "
        fun has(vararg names: String) = names.any { " ${normalize(it)} " in value }
        val found = brandAliases.filterValues { names -> names.any { " $it " in value } }.keys.toMutableSet()
        if (has("العربيه") && (normalize(label) == "العربيه" || has("news", "اخبار", "اخباريه")))
            found.add(PackageBrand.ALARABIYA)
        // "MBC Shahid" is a single product, not a mixed package.
        if (PackageBrand.SHAHID in found) found.remove(PackageBrand.MBC)
        // ART as a generic arts category is not the television network.
        if (has("art and culture", "arts", "art culture", "art documentaries", "fine art"))
            found.remove(PackageBrand.ART)
        if (has("bein", "be in", "bein sports", "beinsport", "beinsports", "bein sport",
                "bein entertainment", "bein intartimt", "bein intartiment", "beinentertainment",
                "بي ان", "بي ان سبورت", "بين سبورت", "بين سبورتس", "بي إن سبورتس")) {
            val entertainment = has("entertainment", "intartimt", "intartiment", "entertainments",
                "beinentertainment", "ترفيه", "ترفيهي", "الترفيه", "افلام", "movies")
            val sports = has("sports", "sport", "beinsport", "beinsports", "سبورت", "سبورتس", "رياضه", "رياضيه")
            if (PackageBrand.TOD !in found)
                found.add(if (sports && !entertainment) PackageBrand.BEIN_SPORTS else PackageBrand.BEIN_ENTERTAINMENT)
        }
        // Al Arabiya Al Hadath is the specific sister channel.
        if (PackageBrand.ALHADATH in found) found.remove(PackageBrand.ALARABIYA)
        return found.singleOrNull()
    }

    /** Own channel brand wins; otherwise use its provider category's recognized brand. */
    fun channelBrand(title: String, category: String): PackageBrand? =
        packageBrand(splitChannelNumber(title)) ?: packageBrand(category)

    // Split common joined IPTV names (MBC1, SSC2, beINSPORTS3) without
    // splitting arbitrary channel names. Provider titles are never rewritten.
    private val joinedChannelNumber = Regex(
        "(?i)\\b(mbc|ssc|osn|bein(?:sports?|max)?|alkass|alkas|alfajer|alwan|shaasha|shasha|shash|rotana|art|tod)([0-9]+)\\b"
    )
    private fun splitChannelNumber(title: String): String = joinedChannelNumber.replace(title) {
        it.groupValues[1] + " " + it.groupValues[2]
    }
    private val leadingChannelTag = Regex("^\\s*(?:\\[[^]]+]|\\([^)]*\\)|[A-Za-z]{2,3}\\s*[:|])\\s*")
    private val channelQuality = quality + setOf("raw", "hdr", "1080p", "720p", "2160p", "50fps", "60fps")

    /**
     * Individual offline badge label: MBC1 -> 1, MBC MASR 2 -> MASR 2,
     * beIN SPORTS MAX 1 -> MAX 1. Inherited package branding never replaces
     * the channel's own name. A null label means a channel is the brand itself.
     */
    fun channelBadgeLabel(title: String, brand: PackageBrand?): String? {
        var cleaned = title.trim()
        repeat(3) { cleaned = leadingChannelTag.replaceFirst(cleaned, "") }
        cleaned = normalize(splitChannelNumber(cleaned)).split(' ').filter { it.isNotEmpty() && it !in channelQuality }.joinToString(" ")
        if (cleaned.isEmpty()) return null
        if (brand != null) {
            val names = when (brand) {
                PackageBrand.BEIN_SPORTS, PackageBrand.BEIN_ENTERTAINMENT -> listOf(
                    "bein sports", "bein sport", "beinsports", "beinsport", "bein entertainment",
                    "beinentertainment", "bein", "be in", "بي ان سبورتس", "بي ان سبورت", "بي ان"
                ).map(::normalize)
                else -> brandAliases[brand].orEmpty()
            }
            // Numbered names such as MBC1 must retain their number.
            val prefix = names.filter { name ->
                cleaned == name || cleaned.startsWith("$name ")
            }.maxByOrNull { it.length }
            if (prefix != null) cleaned = cleaned.removePrefix(prefix).trim()
        }
        if (cleaned.isEmpty()) return null
        val label = cleaned.uppercase(Locale.ROOT)
        // Prefer a short recognizable name and preserve the final channel number.
        if (label.length <= 13) return label
        val words = label.split(' ')
        val last = words.last()
        return if (words.size > 1 && last.all { it.isDigit() } && last.length <= 4) {
            words.dropLast(1).joinToString(" ").take(12 - last.length).trimEnd() + " " + last
        } else label.take(13).trimEnd()
    }

    /** Only named networks/collections qualify for representative provider artwork.
     * Generic education, religion, children or documentary groups have no single official brand.
     */
    fun providerArtworkKey(label: String): String? {
        val value = " ${normalize(label)} "
        if (listOf("box office", "boxoffice", "بوكس اوفيس").any { " ${normalize(it)} " in value })
            return "BOX_OFFICE"
        return when (val brand = channelBrand(label, "")) {
            PackageBrand.ONC, PackageBrand.FORJA, PackageBrand.POWER_CINEMA,
            PackageBrand.ZINA -> brand.name
            else -> null
        }
    }

    fun representativeLogo(expectedKey: String, title: String, logo: String, poster: String): String? =
        if (providerArtworkKey(title) == expectedKey) logoCandidates(logo, poster).firstOrNull() else null

    enum class CategoryKind { ALL, FAVORITE, RECENT, SPORT, NEWS, QURAN, KIDS, MOVIE, SERIES, MUSIC, DOCUMENTARY, EDUCATION, ISLAMIC, CHRISTIAN, GENERAL }
    fun categoryKind(label: String): CategoryKind {
        val value = " ${normalize(label)} "
        fun has(vararg labels: String) = labels.any { " ${normalize(it)} " in value }
        return when {
            has("all", "الجميع", "الكل", "جميع القنوات") -> CategoryKind.ALL
            has("favorite", "favorites", "المفضلة") -> CategoryKind.FAVORITE
            has("recent", "history", "استئناف المشاهدة", "شوهدت مؤخرا", "اكمل المشاهدة") -> CategoryKind.RECENT
            has("quran", "qur", "قرآن", "القرآن", "القران") -> CategoryKind.QURAN
            has("christian", "مسيحيه", "مسيحي") -> CategoryKind.CHRISTIAN
            has("islamic", "religious", "اسلاميه", "اسلامي", "دينيه", "rel") -> CategoryKind.ISLAMIC
            has("documentary", "doc", "وثائقي", "وثائقيه") -> CategoryKind.DOCUMENTARY
            has("learn", "education", "educational", "edu", "تعلم", "تعليميه") -> CategoryKind.EDUCATION
            has("music", "radio", "موسيقى", "اغاني") -> CategoryKind.MUSIC
            has("sports", "sport", "رياضة", "الرياضة", "رياضية", "الرياضية") -> CategoryKind.SPORT
            has("news", "اخبار", "الاخبار", "اخبارية", "الاخبارية") -> CategoryKind.NEWS
            has("kids", "children", "cartoon", "اطفال", "الاطفال", "كرتون") -> CategoryKind.KIDS
            has("movie", "movies", "films", "افلام", "الافلام", "cinema", "box office") -> CategoryKind.MOVIE
            has("series", "drama", "مسلسلات", "المسلسلات", "دراما") -> CategoryKind.SERIES
            has("vod") -> CategoryKind.MOVIE
            else -> CategoryKind.GENERAL
        }
    }
}
