package com.partytv.app.games.blindtest

import org.junit.Assert.assertEquals
import org.junit.Test

class BlindTestMatcherTest {
    @Test
    fun `exact and accented matches are accepted`() {
        assertEquals(
            BlindTestMatcher.MatchOutcome.EXACT,
            BlindTestMatcher.evaluate("Céline Dion", "Pour que tu m'aimes encore", "Celine Dion", BlindTestQuestionTarget.ARTIST)
        )
        assertEquals(
            BlindTestMatcher.MatchOutcome.EXACT,
            BlindTestMatcher.evaluate("Bohemian Rhapsody", "Bohemian Rhapsody (Remastered 2011)", "Queen", BlindTestQuestionTarget.TITLE)
        )
    }

    @Test
    fun `typos within tolerance are fuzzy accepted`() {
        assertEquals(
            BlindTestMatcher.MatchOutcome.FUZZY_ACCEPTED,
            BlindTestMatcher.evaluate("bohemian rapsody", "Bohemian Rhapsody", "Queen", BlindTestQuestionTarget.TITLE)
        )
        assertEquals(
            BlindTestMatcher.MatchOutcome.FUZZY_ACCEPTED,
            BlindTestMatcher.evaluate("mickael jakson", "Thriller", "Michael Jackson", BlindTestQuestionTarget.ARTIST)
        )
        assertEquals(
            BlindTestMatcher.MatchOutcome.FUZZY_ACCEPTED,
            BlindTestMatcher.evaluate("stromai", "Alors on danse", "Stromae", BlindTestQuestionTarget.ARTIST)
        )
    }

    @Test
    fun `close and wrong answers are distinguished`() {
        assertEquals(
            BlindTestMatcher.MatchOutcome.CLOSE,
            BlindTestMatcher.evaluate("boheman rapsdi", "Bohemian Rhapsody", "Queen", BlindTestQuestionTarget.TITLE)
        )
        assertEquals(
            BlindTestMatcher.MatchOutcome.WRONG,
            BlindTestMatcher.evaluate("nirvana", "Bohemian Rhapsody", "Queen", BlindTestQuestionTarget.ARTIST)
        )
    }

    @Test
    fun `featuring artists in title or comma slash artists match accurately`() {
        assertEquals(
            BlindTestMatcher.MatchOutcome.EXACT,
            BlindTestMatcher.evaluate("Pharrell Williams", "Get Lucky (feat. Pharrell Williams)", "Daft Punk", BlindTestQuestionTarget.ARTIST)
        )
        assertEquals(
            BlindTestMatcher.MatchOutcome.EXACT,
            BlindTestMatcher.evaluate("Damso", "Dégaine", "Aya Nakamura, Damso", BlindTestQuestionTarget.ARTIST)
        )
        assertEquals(
            BlindTestMatcher.MatchOutcome.EXACT,
            BlindTestMatcher.evaluate("Weeknd", "Starboy", "The Weeknd feat. Daft Punk", BlindTestQuestionTarget.ARTIST)
        )
        assertEquals(
            BlindTestMatcher.MatchOutcome.EXACT,
            BlindTestMatcher.evaluate("Get Lucky", "Get Lucky feat. Pharrell Williams", "Daft Punk", BlindTestQuestionTarget.TITLE)
        )
        assertEquals(
            BlindTestMatcher.MatchOutcome.EXACT,
            BlindTestMatcher.evaluate("Daft Punk Pharrell Williams", "Get Lucky (feat. Pharrell Williams)", "Daft Punk", BlindTestQuestionTarget.ARTIST)
        )
        assertEquals(
            BlindTestMatcher.MatchOutcome.EXACT,
            BlindTestMatcher.evaluate("Aya Nakamura et Damso", "Dégaine", "Aya Nakamura, Damso", BlindTestQuestionTarget.ARTIST)
        )
        assertEquals(
            BlindTestMatcher.MatchOutcome.EXACT,
            BlindTestMatcher.evaluate("pimp", "P.I.M.P.", "50 Cent", BlindTestQuestionTarget.TITLE)
        )
        assertEquals(
            BlindTestMatcher.MatchOutcome.EXACT,
            BlindTestMatcher.evaluate("cest la vie", "C'est la vie", "Khaled", BlindTestQuestionTarget.TITLE)
        )
        assertEquals(
            BlindTestMatcher.MatchOutcome.EXACT,
            BlindTestMatcher.evaluate("Sky Full of Stars", "A Sky Full of Stars (Official Audio)", "Coldplay", BlindTestQuestionTarget.TITLE)
        )
        assertEquals(
            BlindTestMatcher.MatchOutcome.EXACT,
            BlindTestMatcher.evaluate("Happy Nation", "Happy Nation (Moody Gold Mix)", "Ace of Base", BlindTestQuestionTarget.TITLE)
        )
        assertEquals(
            BlindTestMatcher.MatchOutcome.EXACT,
            BlindTestMatcher.evaluate("Queen Bohemian Rhapsody", "Bohemian Rhapsody", "Queen", BlindTestQuestionTarget.ARTIST)
        )
    }

    @Test
    fun `musical shows and ensemble contributors match both show name and singers`() {
        val detected = BlindTestMusicalCatalog.detectMusicalShow(
            title = "Belle (Extrait du spectacle «Notre Dame de Paris 1998» Live)",
            artist = "Patrick Fiori",
            album = "Notre Dame de Paris - Live au Palais des Congrés 1998"
        )
        assertEquals("Notre-Dame de Paris", detected?.showName)

        // Player types musical name -> ACCEPTED
        assertEquals(
            BlindTestMatcher.MatchOutcome.EXACT,
            BlindTestMatcher.evaluate(
                guess = "Notre Dame de Paris",
                targetTitle = "Belle (Extrait du spectacle «Notre Dame de Paris 1998» Live)",
                targetArtist = "Patrick Fiori",
                target = BlindTestQuestionTarget.ARTIST,
                extraArtists = listOf("Garou", "Daniel Lavoie"),
                musicalShow = detected?.showName
            )
        )
        // Player types co-singer Garou -> ACCEPTED
        assertEquals(
            BlindTestMatcher.MatchOutcome.EXACT,
            BlindTestMatcher.evaluate(
                guess = "Garou",
                targetTitle = "Belle (Extrait du spectacle «Notre Dame de Paris 1998» Live)",
                targetArtist = "Patrick Fiori",
                target = BlindTestQuestionTarget.ARTIST,
                extraArtists = listOf("Garou", "Daniel Lavoie"),
                musicalShow = detected?.showName
            )
        )
        // Song title "Belle" still matches TITLE
        assertEquals(
            BlindTestMatcher.MatchOutcome.EXACT,
            BlindTestMatcher.evaluate(
                guess = "Belle",
                targetTitle = "Belle (Extrait du spectacle «Notre Dame de Paris 1998» Live)",
                targetArtist = "Patrick Fiori",
                target = BlindTestQuestionTarget.TITLE
            )
        )
    }

    @Test
    fun `decade query intent normalizes francais annee 80 and rejects mixed decades`() {
        val intent = BlindTestMusicalCatalog.parseSearchIntent("francais année 80")
        org.junit.Assert.assertTrue(intent.wantsFrench)
        assertEquals(1980, intent.singleDecade)
        org.junit.Assert.assertTrue(intent.curatedPlaylistIds.isNotEmpty())
        org.junit.Assert.assertTrue(intent.expandedPlaylistQueries.contains("variete francaise annees 80"))

        // Playlist compatibility: rejects "Français année 80 / 90", keeps clean 80s
        org.junit.Assert.assertFalse(BlindTestMusicalCatalog.isPlaylistDecadeCompatible("français année 80 / 90", intent))
        org.junit.Assert.assertFalse(BlindTestMusicalCatalog.isPlaylistDecadeCompatible("Tubes des années 70 80 90", intent))
        org.junit.Assert.assertTrue(BlindTestMusicalCatalog.isPlaylistDecadeCompatible("Années 80 : variété française", intent))

        // Track decade filtering: accepts remastered 1987 release, rejects 1998 Notre Dame de Paris & 2002 Louise Attaque
        org.junit.Assert.assertTrue(
            BlindTestMusicalCatalog.isTrackCompatibleWithDecade("Ella, elle l'a (Remasterisé en 2004)", "Babacar (Remasterisé en 2004)", 1987, 1980)
        )
        org.junit.Assert.assertFalse(
            BlindTestMusicalCatalog.isTrackCompatibleWithDecade("J't'emmène au vent", "Louise Attaque", 2002, 1980)
        )
        org.junit.Assert.assertFalse(
            BlindTestMusicalCatalog.isTrackCompatibleWithDecade("Belle", "Notre Dame de Paris - Live 1998", 1998, 1980)
        )
        org.junit.Assert.assertTrue(
            BlindTestMusicalCatalog.isCoverOrJunkTrack("La Machine A Danser", "Génération 80", "Le Meilleur Des Années 80 Vol. 3")
        )
    }
}
