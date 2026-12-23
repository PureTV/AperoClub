package com.partytv.app.games.undercover

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.random.Random

@Serializable
data class WordPairEntry(
    val id: String,
    val pack: String,
    val wordA: String,
    val wordB: String,
    val cluesA: List<String>,
    val cluesB: List<String>
)

data class DrawnWordPair(
    val id: String,
    val pack: String,
    val civilWord: String,
    val undercoverWord: String,
    val civilClues: List<String>,
    val undercoverClues: List<String>
)

class UndercoverWordBank(
    private val context: Context?,
    private val initialPairsOverride: List<WordPairEntry>? = null
) {
    private val prefs = context?.getSharedPreferences("partytv_undercover_prefs", Context.MODE_PRIVATE)
    private val memoryUsedIds = mutableSetOf<String>()
    private val json = Json { ignoreUnknownKeys = true }

    private val allPairs: List<WordPairEntry> by lazy {
        initialPairsOverride ?: runCatching {
            val raw = context!!.assets.open("undercover_words.json").bufferedReader().use { it.readText() }
            json.decodeFromString<List<WordPairEntry>>(raw)
        }.getOrElse { emptyList() }
    }

    @Synchronized
    fun getUsedIds(): MutableSet<String> {
        return prefs?.getStringSet("used_pair_ids", emptySet())?.toMutableSet() ?: memoryUsedIds.toMutableSet()
    }

    @Synchronized
    private fun saveUsedIds(ids: Set<String>) {
        if (prefs != null) {
            prefs.edit().putStringSet("used_pair_ids", ids).apply()
        } else {
            memoryUsedIds.clear()
            memoryUsedIds.addAll(ids)
        }
    }

    @Synchronized
    fun resetHistory() {
        if (prefs != null) {
            prefs.edit().remove("used_pair_ids").apply()
        } else {
            memoryUsedIds.clear()
        }
    }

    @Synchronized
    fun getStats(selectedPacks: Set<String>): Pair<Int, Int> {
        val pool = if (selectedPacks.isEmpty()) allPairs else allPairs.filter { it.pack in selectedPacks }
        val used = getUsedIds()
        val remaining = pool.count { it.id !in used }
        return remaining to pool.size
    }

    @Synchronized
    fun drawPair(selectedPacks: Set<String>): DrawnWordPair {
        val pool = (if (selectedPacks.isEmpty()) allPairs else allPairs.filter { it.pack in selectedPacks })
            .ifEmpty { allPairs }
        if (pool.isEmpty()) {
            return DrawnWordPair("fallback_001", "classique", "Café", "Thé", listOf("Matin", "Tasse", "Noir"), listOf("Infusion", "Sachet", "Vert"))
        }

        val used = getUsedIds()
        var unseen = pool.filter { it.id !in used }
        if (unseen.isEmpty()) {
            val poolIds = pool.map { it.id }.toSet()
            used.removeAll(poolIds)
            saveUsedIds(used)
            unseen = pool
        }

        val chosen = unseen[Random.nextInt(unseen.size)]
        used.add(chosen.id)
        saveUsedIds(used)

        val swap = Random.nextBoolean()
        return if (swap) {
            DrawnWordPair(chosen.id, chosen.pack, chosen.wordB, chosen.wordA, chosen.cluesB, chosen.cluesA)
        } else {
            DrawnWordPair(chosen.id, chosen.pack, chosen.wordA, chosen.wordB, chosen.cluesA, chosen.cluesB)
        }
    }
}
