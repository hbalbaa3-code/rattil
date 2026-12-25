package dev.rattil.data

/**
 * The surah names as the King Fahd Complex draws them in the headings of its Madinah Mushaf
 * (owner, 25 Dec 2026: "exactly like the Complex draws them, name and drawing wise, with tashkil").
 *
 * The drawing is the Complex's own: its basmala font (QCF2BSML, our `fonts/bsml.ttf`, shipped
 * unmodified with the page fonts) holds the heading's frame, the word «سورة» and all 114 names
 * as calligraphy. [glyph] says which character draws which name; the page painter draws headings
 * from it (`ui/reader/MushafCanvas.kt`), never from typed text.
 *
 * Where a name is typed (lists, Home, search, notifications, widgets), it is [ARABIC]: the same
 * letters, with the vowels the Complex draws on that name and no others. The calligrapher marks
 * only some letters (البَقَرةِ has no fatha on its ر, النَجمِ no shadda), and every name ends as it
 * does after «سُورَةُ» in the heading. The ornaments of the script (small hooks and ‹v› signs, the
 * small letters under س, ص, ع and ح) are not vowels and are not typed. The spellings are the
 * Complex's: إبراهيم, الإنسان, الانفطار and الانشقاق, where rattil-data's quran-index.json (from the
 * layout dataset) has ابراهيم, الانسان, الإنفطار and الإنشقاق. The bundled index stays the release's
 * byte for byte (CI compares them); [QuranIndex.parse] puts these names in its place.
 */
object SurahNames {
    /** The heading's frame, eight ems wide, in the basmala font. */
    const val FRAME = '\u00F2'

    /** «سُورَةُ», drawn before the name, in the basmala font. */
    const val SURA = '\u005C'

    /** The Arabic names, surah 1 first, as the Complex vowels them. */
    val ARABIC: List<String> = listOf(
        "الفَاتِحَةِ", // 1
        "البَقَرةِ", // 2
        "آلِ عِمْرَانَ", // 3
        "النِّسَاءِ", // 4
        "المَائِدَةِ", // 5
        "الأَنْعَامِ", // 6
        "الأَعْرَافِ", // 7
        "الأَنفَالِ", // 8
        "التَّوْبَةِ", // 9
        "يُونسَ", // 10
        "هُودٍ", // 11
        "يُوسُفَ", // 12
        "الرَّعْدِ", // 13
        "إِبرَاهِيمَ", // 14
        "الحِجْرِ", // 15
        "النَّحْلِ", // 16
        "الإِسْرَاءِ", // 17
        "الكَهْفِ", // 18
        "مَريَمَ", // 19
        "طَه", // 20
        "الأَنبيَاءِ", // 21
        "الحَجِّ", // 22
        "المُؤْمنُونَ", // 23
        "النُّورِ", // 24
        "الفُرْقَانِ", // 25
        "الشُّعَرَاءِ", // 26
        "النَّمْلِ", // 27
        "القَصَصِ", // 28
        "العَنْكبُوتِ", // 29
        "الرُّومِ", // 30
        "لُقْمَانَ", // 31
        "السَّجْدَةِ", // 32
        "الأَحْزَابِ", // 33
        "سَبَإٍ", // 34
        "فَاطِرٍ", // 35
        "يسٓ", // 36
        "الصَّافَّاتِ", // 37
        "صٓ", // 38
        "الزُّمَرِ", // 39
        "غَافِرٍ", // 40
        "فُصّلَتْ", // 41
        "الشُّورَى", // 42
        "الزّخْرُفِ", // 43
        "الدُّخَانِ", // 44
        "الجَاثِيَةِ", // 45
        "الأَحْقَافِ", // 46
        "مُحَمَّدٍ", // 47
        "الفَتْحِ", // 48
        "الحُجُراتِ", // 49
        "قٓ", // 50
        "الذَّارياتِ", // 51
        "الطُّورِ", // 52
        "النَجمِ", // 53
        "القَمَرِ", // 54
        "الرَّحْمنِ", // 55
        "الوَاقِعَةِ", // 56
        "الحَدِيدِ", // 57
        "المُجَادلَةِ", // 58
        "الحَشْرِ", // 59
        "المُمْتَحَنةِ", // 60
        "الصَّفِّ", // 61
        "الجُمُعَةِ", // 62
        "المُنَافِقُونَ", // 63
        "التَغَابُنِ", // 64
        "الطَّلَاقِ", // 65
        "التَّحْرِيمِ", // 66
        "المُلكِ", // 67
        "القَلَمِ", // 68
        "الحَاقّةِ", // 69
        "المَعَارِجِ", // 70
        "نُوحٍ", // 71
        "الْجِنِّ", // 72
        "المُزَّمِّلِ", // 73
        "المُدّثِّرِ", // 74
        "القِيَامَةِ", // 75
        "الإِنسَانِ", // 76
        "المُرْسَلَاتِ", // 77
        "النَّبإِ", // 78
        "النَّازِعَاتِ", // 79
        "عَبَسَ", // 80
        "التَّكْوِيرِ", // 81
        "الانفِطَارِ", // 82
        "المُطَفِّفِينَ", // 83
        "الانشِقَاقِ", // 84
        "البُروجِ", // 85
        "الطَّارِقِ", // 86
        "الأَعْلَى", // 87
        "الغَاشِيَةِ", // 88
        "الفَجْرِ", // 89
        "الْبَلَدِ", // 90
        "الشَمْسِ", // 91
        "اللَيْلِ", // 92
        "الضّحَى", // 93
        "الشَرْحِ", // 94
        "التِّينِ", // 95
        "العَلَقِ", // 96
        "القَدْرِ", // 97
        "البَيّنَةِ", // 98
        "الزَّلزَلَةِ", // 99
        "العَادِيَاتِ", // 100
        "القَارِعَةِ", // 101
        "التَّكَاثُرِ", // 102
        "العَصْرِ", // 103
        "الهُمَزَةِ", // 104
        "الفِيلِ", // 105
        "قُرَيْشٍ", // 106
        "المَاعُونِ", // 107
        "الكَوْثَرِ", // 108
        "الكَافِرُونَ", // 109
        "النَّصْرِ", // 110
        "المَسَدِ", // 111
        "الإِخْلَاصِ", // 112
        "الفَلَقِ", // 113
        "النَّاسِ", // 114
    )

    /**
     * The character that draws surah [number]'s name in the basmala font: 1 to 35 are U+005D to
     * U+007F, 36 to 114 are U+00A1 to U+00F1 without U+00AD (the font maps nothing to U+00B7).
     */
    fun glyph(number: Int): Char {
        require(number in 1..114) { "surah $number" }
        return GLYPHS[number - 1]
    }

    private val GLYPHS: CharArray = buildList {
        for (c in 0x5D..0x7F) add(c.toChar())
        for (c in 0xA1..0xF1) if (c != 0xAD && c != 0xB7) add(c.toChar())
    }.toCharArray()
}
