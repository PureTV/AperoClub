package com.partytv.app.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GameRulesCatalogTest {

    @Test
    fun pokerHasNoRulesBundle_othersHaveValidPagesAndGoalFirst() {
        assertNull(GameRulesCatalog.buildBundle("poker", RulesConfigSnapshot()))
        listOf("casse_royal", "solo", "undercover", "sans_gene", "soif_de_pouvoir", "blindtest", "drunkopoly", "picasso", "dix_cord").forEach { gid ->
            val bundle = GameRulesCatalog.buildBundle(gid, RulesConfigSnapshot())
            assertNotNull("Expected bundle for $gid", bundle)
            assertTrue("Expected pages for $gid", bundle!!.pages.isNotEmpty())
            assertTrue("First page of $gid must explain game goal", bundle.pages.first().pageTitle.contains("BUT"))
            bundle.pages.forEach { p ->
                assertTrue("Headline missing for $gid/${p.pageTitle}", p.headline.isNotBlank())
                assertTrue("Assets missing for $gid/${p.pageTitle}", p.assets.isNotEmpty())
            }
        }
    }

    @Test
    fun soloClassicModeHidesStackingAndZeroSevenWhenDisabled() {
        val classic = GameRulesCatalog.buildBundle(
            "solo",
            RulesConfigSnapshot(soloStacking = false, soloZeroSeven = false)
        )!!
        val allText = classic.pages.joinToString("\n") { p ->
            "${p.headline}\n${p.summary}\n${p.footerTip}\n" +
                p.steps.joinToString("\n") { "${it.badge} ${it.title} ${it.body}" } +
                p.assets.joinToString("\n") { "${it.label} ${it.sublabel}" }
        }
        assertFalse(allText.contains("cumulables", ignoreCase = true))
        assertFalse(allText.contains("Surenchéris", ignoreCase = true))
        assertFalse(allText.contains("Échange • 0", ignoreCase = true))
        assertTrue(allText.contains("Mode Classique", ignoreCase = true))

        val custom = GameRulesCatalog.buildBundle(
            "solo",
            RulesConfigSnapshot(soloStacking = true, soloZeroSeven = true)
        )!!
        val customText = custom.pages.joinToString("\n") { p ->
            "${p.summary}\n" + p.steps.joinToString("\n") { "${it.badge} ${it.title} ${it.body}" }
        }
        assertTrue(customText.contains("CUMUL ACTIF", ignoreCase = true))
        assertTrue(customText.contains("RÈGLE 7 & 0", ignoreCase = true))
    }

    @Test
    fun undercoverOmitsMrWhiteCompletelyWhenDisabledOrUnder4Players() {
        val noMrWhite = GameRulesCatalog.buildBundle(
            "undercover",
            RulesConfigSnapshot(playerCount = 5, ucMrWhite = false)
        )!!
        assertEquals(2, noMrWhite.pages.size)
        val noMwSerialized = noMrWhite.pages.toString()
        assertFalse("Mr. White should not appear when disabled", noMwSerialized.contains("Mr. White", ignoreCase = true))

        val under4 = GameRulesCatalog.buildBundle(
            "undercover",
            RulesConfigSnapshot(playerCount = 3, ucMrWhite = true)
        )!!
        assertEquals(2, under4.pages.size)

        val withMrWhite = GameRulesCatalog.buildBundle(
            "undercover",
            RulesConfigSnapshot(playerCount = 5, ucMrWhite = true)
        )!!
        assertEquals(3, withMrWhite.pages.size)
        assertTrue(withMrWhite.pages[2].pageTitle.contains("MR. WHITE", ignoreCase = true))
    }

    @Test
    fun soifDePouvoirUsesGenuineRedSpeedDieAssetsInTurboMode() {
        val turbo = GameRulesCatalog.buildBundle(
            "soif_de_pouvoir",
            RulesConfigSnapshot(soifMode = "turbo")
        )!!
        val page2 = turbo.pages[1]
        val paths = page2.assets.map { it.path }
        assertTrue(paths.contains("tv/soif_de_pouvoir/dice/white_3.webp"))
        assertTrue(paths.contains("tv/soif_de_pouvoir/dice/speed_eclair.webp"))
        assertTrue(paths.contains("tv/soif_de_pouvoir/dice/speed_bus.webp"))

        val classic = GameRulesCatalog.buildBundle(
            "soif_de_pouvoir",
            RulesConfigSnapshot(soifMode = "classic")
        )!!
        val classicPaths = classic.pages[1].assets.map { it.path }
        assertFalse(classicPaths.any { it.contains("speed_") })
    }

    @Test
    fun sansGeneExplainsRandomFirstPatronAndDynamicTargetScore() {
        val sg = GameRulesCatalog.buildBundle(
            "sans_gene",
            RulesConfigSnapshot(sgTargetScore = 10, sgFreeCard = false)
        )!!
        val page1Text = sg.pages[0].steps.joinToString(" ") { "${it.badge} ${it.title} ${it.body}" }
        assertTrue(page1Text.contains("tiré au sort", ignoreCase = true))
        assertTrue(page1Text.contains("10 points", ignoreCase = true))
        val page2Text = sg.pages[1].steps.joinToString(" ") { "${it.badge} ${it.title} ${it.body}" }
        assertTrue(page2Text.contains("désactivée", ignoreCase = true))
    }
}
