package com.partytv.app.games.blindtest

import java.text.Normalizer

object ArtistGenderHelper {
    enum class VocalProfile {
        FEMALE,
        MALE,
        UNKNOWN
    }

    private val diacriticsRegex = Regex("\\p{InCombiningDiacriticalMarks}+")
    private val nonAlnumRegex = Regex("[^a-z0-9\\s]")
    private val multiSpaceRegex = Regex("\\s+")

    private val femaleArtists = setOf(
        "celine dion", "mylene farmer", "lara fabian", "zazie", "axelle red", "amel bent",
        "vitaa", "aya nakamura", "angele", "louane", "clara luciani", "vanessa paradis",
        "france gall", "edith piaf", "dalida", "sheryfa luna", "shym", "shy m", "alizee",
        "larusso", "diams", "diam s", "nadiya", "jenifer", "nolwenn leroy", "helene segara",
        "patricia kaas", "veronique sanson", "francoise hardy", "desireless", "jeanne mas",
        "juliette armanet", "indila", "zaho", "camelia jordana", "koxie", "leslie",
        "britney spears", "madonna", "whitney houston", "mariah carey", "beyonce", "rihanna",
        "lady gaga", "taylor swift", "adele", "shakira", "katy perry", "dua lipa",
        "ariana grande", "miley cyrus", "billie eilish", "olivia rodrigo", "camila cabello",
        "selena gomez", "jennifer lopez", "christina aguilera", "pink", "p nk", "avril lavigne",
        "nelly furtado", "alicia keys", "amy winehouse", "lana del rey", "sia", "gala",
        "anastacia", "kylie minogue", "spice girls", "destinys child", "destiny s child", "tlc",
        "pussycat dolls", "the pussycat dolls", "little mix", "blackpink", "bonnie tyler",
        "cyndi lauper", "tina turner", "cher", "donna summer", "gloria gaynor", "aretha franklin",
        "janet jackson", "toni braxton", "brandy", "ashanti", "mary j blige", "kelly rowland",
        "dido", "alanis morissette", "shania twain", "natalie imbruglia", "lorde", "doja cat",
        "sza", "sabrina carpenter", "charli xcx", "lauryn hill", "missy elliott", "nicki minaj",
        "cardi b", "rosalia", "karol g", "tate mcrae", "chappell roan", "ellie goulding",
        "rita ora", "anne marie", "halsey", "zara larsson", "ava max", "kesha", "gwen stefani",
        "ciara", "aaliyah", "fergie", "kelis", "norah jones", "tracy chapman", "kate bush",
        "annie lennox", "blondie", "irene cara", "kim wilde", "sade", "eurythmics"
    )

    private val maleArtists = setOf(
        "michael jackson", "jean jacques goldman", "florent pagny", "johnny hallyday", "stromae",
        "gims", "maitre gims", "dadju", "slimane", "vianney", "julien dore", "calogero",
        "patrick bruel", "francis cabrel", "daniel balavoine", "michel berger", "claude francois",
        "charles aznavour", "jacques brel", "serge gainsbourg", "alain souchon", "laurent voulzy",
        "renaud", "pascal obispo", "marc lavoine", "garou", "christophe mae", "m pokora",
        "matt pokora", "kendji girac", "amir", "soprano", "black m", "booba", "jul", "ninho",
        "nekfeu", "orelsan", "pnl", "damso", "sch", "vald", "lomepal", "iam", "supreme ntm",
        "mc solaar", "sniper", "fonky family", "k maro", "tragedie", "manau", "de palmas",
        "gerald de palmas", "louise attaque", "indochine", "telephone", "eminem", "dr dre",
        "snoop dogg", "2pac", "tupac", "coolio", "ice t", "50 cent", "jay z", "kanye west",
        "drake", "kendrick lamar", "travis scott", "post malone", "the weeknd", "bruno mars",
        "justin bieber", "justin timberlake", "usher", "chris brown", "ne yo", "akon",
        "sean paul", "pitbull", "flo rida", "jason derulo", "ed sheeran", "shawn mendes",
        "harry styles", "charlie puth", "sam smith", "john legend", "pharrell williams",
        "david guetta", "calvin harris", "avicii", "martin garrix", "kygo", "dj snake", "kungs",
        "will smith", "prince", "elton john", "phil collins", "sting", "george michael",
        "david bowie", "queen", "bryan adams", "bruce springsteen", "bon jovi", "billy idol",
        "rick astley", "lionel richie", "stevie wonder", "marvin gaye", "bob marley",
        "nirvana", "red hot chili peppers", "coldplay", "linkin park", "green day", "oasis",
        "blur", "radiohead", "muse", "u2", "depeche mode", "the police", "ac dc", "acdc",
        "metallica", "guns n roses", "korn", "system of a down", "mudvayne", "stone sour",
        "naughty by nature", "rappin 4 tay", "daft punk", "justice", "bob sinclar"
    )

    private val femaleFirstNames = setOf(
        "celine", "clara", "lea", "emma", "sarah", "taylor", "katy", "ariana", "miley",
        "selena", "jennifer", "laura", "julie", "sophie", "marie", "vanessa", "helene",
        "patricia", "veronique", "francoise", "jeanne", "juliette", "britney", "whitney",
        "mariah", "christina", "avril", "nelly", "alicia", "amy", "lana", "kylie", "bonnie",
        "cyndi", "tina", "donna", "gloria", "aretha", "janet", "toni", "mary", "kelly",
        "alanis", "shania", "natalie", "sabrina", "ellie", "rita", "zara", "ava", "gwen"
    )

    private val maleFirstNames = setOf(
        "jean", "pierre", "patrick", "florent", "michael", "david", "justin", "chris",
        "bruno", "john", "paul", "mark", "tom", "alex", "julien", "nicolas", "sebastien",
        "johnny", "daniel", "michel", "claude", "charles", "jacques", "serge", "alain",
        "laurent", "pascal", "marc", "christophe", "francis", "bryan", "bruce", "billy",
        "rick", "lionel", "stevie", "marvin", "bob", "elton", "phil", "george", "will",
        "sean", "jason", "ed", "shawn", "harry", "charlie", "sam", "calvin", "martin"
    )

    fun detect(artistName: String): VocalProfile {
        val norm = normalize(artistName)
        if (norm.isBlank()) return VocalProfile.UNKNOWN
        if (norm in femaleArtists) return VocalProfile.FEMALE
        if (norm in maleArtists) return VocalProfile.MALE

        val firstWord = norm.split(" ").firstOrNull() ?: return VocalProfile.UNKNOWN
        return when {
            firstWord in femaleFirstNames -> VocalProfile.FEMALE
            firstWord in maleFirstNames -> VocalProfile.MALE
            else -> VocalProfile.UNKNOWN
        }
    }

    fun isCompatible(target: VocalProfile, candidate: VocalProfile): Boolean {
        return when (target) {
            VocalProfile.FEMALE -> candidate != VocalProfile.MALE
            VocalProfile.MALE -> candidate != VocalProfile.FEMALE
            VocalProfile.UNKNOWN -> true
        }
    }

    private fun normalize(input: String): String {
        val noDiacritics = diacriticsRegex.replace(
            Normalizer.normalize(input.trim().replace("я", "r", ignoreCase = true), Normalizer.Form.NFD),
            ""
        )
        return multiSpaceRegex.replace(nonAlnumRegex.replace(noDiacritics.lowercase(), " "), " ").trim()
    }
}
