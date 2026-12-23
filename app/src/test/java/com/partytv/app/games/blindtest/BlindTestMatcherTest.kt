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
}
