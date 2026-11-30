package com.monlauncher.tv

data class Texte(
    val arabe: String,
    val francais: String,
    val source: String,
    val tailleArabe: Int = 19,
)

/** Ajoute, retire ou modifie librement les textes ici. */
object IslamicContent {

    /** Adhkar / dou'a après la salah — défilent automatiquement. */
    val ADHKAR = listOf(
        Texte(
            "أستغفر الله (٣) — اللهم أنت السلام ومنك السلام، تباركت يا ذا الجلال والإكرام",
            "Je demande pardon à Allah (3 fois). Ô Allah, Tu es la Paix et de Toi vient la paix ; béni sois-Tu, ô Toi qui détiens la majesté et la générosité.",
            "Rapporté par Muslim",
        ),
        Texte(
            "لا إله إلا الله وحده لا شريك له، له الملك وله الحمد وهو على كل شيء قدير، اللهم لا مانع لما أعطيت ولا معطي لما منعت ولا ينفع ذا الجد منك الجد",
            "Nul dieu sauf Allah, Seul, sans associé ; à Lui la royauté et la louange, Il est capable de toute chose. Ô Allah, nul ne retient ce que Tu donnes ni ne donne ce que Tu retiens.",
            "Rapporté par Al-Bukhari et Muslim",
            tailleArabe = 16,
        ),
        Texte(
            "سبحان الله (٣٣) — الحمد لله (٣٣) — الله أكبر (٣٣)",
            "Gloire à Allah ×33, louange à Allah ×33, Allah est le plus Grand ×33, puis « Lâ ilâha illa Allah wahdahu lâ charîka lah… » pour compléter cent.",
            "Rapporté par Muslim",
        ),
        Texte(
            "الله لا إله إلا هو الحي القيوم لا تأخذه سنة ولا نوم له ما في السماوات وما في الأرض من ذا الذي يشفع عنده إلا بإذنه يعلم ما بين أيديهم وما خلفهم ولا يحيطون بشيء من علمه إلا بما شاء وسع كرسيه السماوات والأرض ولا يؤوده حفظهما وهو العلي العظيم",
            "Ayat al-Kursi — sourate Al-Baqara, verset 255.",
            "Lecture après chaque prière — rapporté par An-Nasa'i",
            tailleArabe = 14,
        ),
        Texte(
            "اللهم أعني على ذكرك وشكرك وحسن عبادتك",
            "Ô Allah, aide-moi à T'évoquer, à Te remercier et à bien T'adorer.",
            "Rapporté par Abou Dawoud et An-Nasa'i",
        ),
        Texte(
            "قل هو الله أحد — قل أعوذ برب الفلق — قل أعوذ برب الناس",
            "Réciter Al-Ikhlas, Al-Falaq et An-Nas après chaque prière (3 fois après Fajr et Maghrib).",
            "Rapporté par Abou Dawoud et At-Tirmidhi",
        ),
    )

    /** Hadiths — un différent chaque jour. */
    val HADITHS = listOf(
        Texte("إنما الأعمال بالنيات، وإنما لكل امرئ ما نوى",
            "Les actes ne valent que par les intentions, et chacun n'aura que ce qu'il a eu l'intention de faire.",
            "Al-Bukhari et Muslim"),
        Texte("لا يؤمن أحدكم حتى يحب لأخيه ما يحب لنفسه",
            "Aucun de vous n'est vraiment croyant tant qu'il n'aime pas pour son frère ce qu'il aime pour lui-même.",
            "Al-Bukhari et Muslim"),
        Texte("من كان يؤمن بالله واليوم الآخر فليقل خيرا أو ليصمت",
            "Que celui qui croit en Allah et au Jour dernier dise du bien ou se taise.",
            "Al-Bukhari et Muslim"),
        Texte("الكلمة الطيبة صدقة",
            "La bonne parole est une aumône.",
            "Al-Bukhari et Muslim"),
        Texte("تبسمك في وجه أخيك لك صدقة",
            "Ton sourire envers ton frère est pour toi une aumône.",
            "At-Tirmidhi"),
        Texte("المسلم من سلم المسلمون من لسانه ويده",
            "Le musulman est celui dont les musulmans n'ont à craindre ni la langue ni la main.",
            "Al-Bukhari et Muslim"),
        Texte("أحب الأعمال إلى الله أدومها وإن قل",
            "Les actes les plus aimés d'Allah sont les plus réguliers, même s'ils sont peu nombreux.",
            "Al-Bukhari et Muslim"),
        Texte("خيركم من تعلم القرآن وعلمه",
            "Le meilleur d'entre vous est celui qui apprend le Coran et l'enseigne.",
            "Al-Bukhari"),
        Texte("من حسن إسلام المرء تركه ما لا يعنيه",
            "Fait partie du bon islam de la personne le fait de délaisser ce qui ne la concerne pas.",
            "At-Tirmidhi"),
        Texte("إن الله رفيق يحب الرفق في الأمر كله",
            "Allah est Doux et Il aime la douceur en toute chose.",
            "Al-Bukhari"),
        Texte("الدين النصيحة",
            "La religion, c'est le bon conseil (la sincérité).",
            "Muslim"),
        Texte("لا تغضب",
            "Ne te mets pas en colère.",
            "Al-Bukhari"),
    )
}
