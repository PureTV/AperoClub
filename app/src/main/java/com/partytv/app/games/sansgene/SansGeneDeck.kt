package com.partytv.app.games.sansgene

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
private data class RawSansGeneDeck(
    val black_cards: List<SansGeneCard> = emptyList(),
    val white_cards: List<SansGeneCard> = emptyList()
)

class SansGeneDeck(context: Context? = null) {
    private val json = Json { ignoreUnknownKeys = true }
    private val allBlackCards: List<SansGeneCard>
    private val allWhiteCards: List<SansGeneCard>

    private var activeMode: String = "mixte"
    private val blackPool = mutableListOf<SansGeneCard>()
    private val whitePool = mutableListOf<SansGeneCard>()

    init {
        val parsed = context?.let { ctx ->
            runCatching {
                ctx.assets.open("sans_gene_cards.json").bufferedReader().use { reader ->
                    json.decodeFromString<RawSansGeneDeck>(reader.readText())
                }
            }.getOrNull()
        }
        allBlackCards = parsed?.black_cards?.takeIf { it.isNotEmpty() } ?: fallbackBlackCards()
        allWhiteCards = parsed?.white_cards?.takeIf { it.isNotEmpty() } ?: fallbackWhiteCards()
        resetAndShuffle("mixte")
    }

    private fun filteredBlackCards(mode: String): List<SansGeneCard> {
        val list = when (mode) {
            "famille" -> allBlackCards.filter { it.pack == "famille" }
            "adulte" -> allBlackCards.filter { it.pack == "adulte" }
            else -> allBlackCards
        }
        return list.ifEmpty { allBlackCards }
    }

    private fun filteredWhiteCards(mode: String): List<SansGeneCard> {
        val list = when (mode) {
            "famille" -> allWhiteCards.filter { it.pack == "famille" }
            "adulte" -> allWhiteCards.filter { it.pack == "adulte" }
            else -> allWhiteCards
        }
        return list.ifEmpty { allWhiteCards }
    }

    @Synchronized
    fun resetAndShuffle(mode: String = "mixte") {
        activeMode = mode
        blackPool.clear()
        blackPool.addAll(filteredBlackCards(mode).shuffled())
        whitePool.clear()
        whitePool.addAll(filteredWhiteCards(mode).shuffled())
    }

    @Synchronized
    fun drawBlackCard(): SansGeneCard {
        if (blackPool.isEmpty()) {
            blackPool.addAll(filteredBlackCards(activeMode).shuffled())
        }
        return blackPool.removeAt(0)
    }

    @Synchronized
    fun drawWhiteCard(): SansGeneCard {
        if (whitePool.isEmpty()) {
            whitePool.addAll(filteredWhiteCards(activeMode).shuffled())
        }
        return whitePool.removeAt(0)
    }

    @Synchronized
    fun drawWhiteHand(count: Int): MutableList<SansGeneCard> {
        val hand = mutableListOf<SansGeneCard>()
        repeat(count) {
            hand.add(drawWhiteCard())
        }
        return hand
    }

    companion object {
        private fun fallbackBlackCards() = listOf(
            SansGeneCard("b01", "Pour réussir son premier rendez-vous, il suffit de ______.", pack = "famille"),
            SansGeneCard("b02", "La vraie raison pour laquelle je suis en retard ce matin, c'est ______.", pack = "famille"),
            SansGeneCard("b03", "Au repas de famille, Mamie a jeté un froid en parlant de ______.", pack = "famille"),
            SansGeneCard("b04", "Le secret d'un apéro réussi entre potes, c'est toujours ______.", pack = "famille"),
            SansGeneCard("ba01", "Pendant le sexe, j'aime bien penser à ______.", pack = "adulte"),
            SansGeneCard("ba02", "Qu'est-ce qui a mis un terme à ma dernière relation ? ______.", pack = "adulte")
        )

        private fun fallbackWhiteCards() = listOf(
            SansGeneCard("w01", "un PowerPoint de mes ex", pack = "famille"),
            SansGeneCard("w02", "l'addition partagée au centime", pack = "famille"),
            SansGeneCard("w03", "un malaise silencieux", pack = "famille"),
            SansGeneCard("w04", "mon historique Google", pack = "famille"),
            SansGeneCard("w05", "un tuto YouTube suspect", pack = "famille"),
            SansGeneCard("w06", "un chien qui juge", pack = "famille"),
            SansGeneCard("w07", "ma playlist de 2012", pack = "famille"),
            SansGeneCard("w08", "un kebab sauce blanche à 4h du mat", pack = "famille"),
            SansGeneCard("w09", "la raclette de la veille réchauffée au micro-ondes", pack = "famille"),
            SansGeneCard("w10", "des chaussettes dans des claquettes", pack = "famille"),
            SansGeneCard("w11", "un audio WhatsApp de 9 minutes", pack = "famille"),
            SansGeneCard("w12", "un contrôle fiscal surprise", pack = "famille"),
            SansGeneCard("w13", "trois shots de tequila tiède", pack = "famille"),
            SansGeneCard("w14", "la touche « répondre à tous »", pack = "famille"),
            SansGeneCard("w15", "un karaoké sur Patrick Sébastien", pack = "famille"),
            SansGeneCard("w16", "mon découvert bancaire à 4 chiffres", pack = "famille"),
            SansGeneCard("wa01", "le Viagra", pack = "adulte"),
            SansGeneCard("wa02", "les capotes à la fraise", pack = "adulte"),
            SansGeneCard("wa03", "du porno SM allemand", pack = "adulte"),
            SansGeneCard("wa04", "lâcher une caisse et se barrer vite fait", pack = "adulte")
        )
    }
}
