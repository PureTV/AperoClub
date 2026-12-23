package com.partytv.app.games.picasso

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.random.Random

@Serializable
private data class PicassoGeneratorData(
    val sujets: List<String> = emptyList(),
    val actions: List<String> = emptyList(),
    val lieux: List<String> = emptyList()
)

@Serializable
private data class PicassoPromptsFile(
    val facile: List<String> = emptyList(),
    val moyen: List<String> = emptyList(),
    val difficile: List<String> = emptyList(),
    val generator: PicassoGeneratorData = PicassoGeneratorData()
)

class PicassoPromptBank(context: Context? = null) {
    private val json = Json { ignoreUnknownKeys = true }
    private val data: PicassoPromptsFile
    private val usedPrompts = mutableSetOf<String>()

    init {
        val loaded = if (context != null) {
            runCatching {
                val raw = context.assets.open("picasso_prompts.json").bufferedReader().use { it.readText() }
                json.decodeFromString<PicassoPromptsFile>(raw)
            }.getOrNull()
        } else {
            null
        }
        data = loaded ?: fallbackPrompts()
    }

    @Synchronized
    fun resetHistory() {
        usedPrompts.clear()
    }

    @Synchronized
    fun drawPrompt(difficulty: PicassoDifficulty): String {
        val pool = when (difficulty) {
            PicassoDifficulty.FACILE -> data.facile
            PicassoDifficulty.MOYEN -> data.moyen
            PicassoDifficulty.DIFFICILE -> data.difficile
            PicassoDifficulty.CLASSIQUE -> (data.facile + data.moyen + data.difficile)
        }
        val unused = pool.filter { it !in usedPrompts }
        val candidate = if (unused.isNotEmpty()) {
            unused.random(Random)
        } else {
            // Combinatorial generator before recycling old prompts
            val generated = generateCombinatorial(includeLieu = (difficulty == PicassoDifficulty.DIFFICILE || Random.nextBoolean()))
            if (generated != null && generated !in usedPrompts) {
                generated
            } else {
                usedPrompts.clear()
                pool.randomOrNull(Random) ?: generated ?: "Un dinosaure qui fait du roller"
            }
        }
        usedPrompts.add(candidate)
        return candidate
    }

    @Synchronized
    fun drawRandomHelperPrompt(): String {
        val combined = data.facile + data.moyen + data.difficile
        val gen = generateCombinatorial(includeLieu = Random.nextFloat() < 0.35f)
        val pool = if (gen != null && Random.nextFloat() < 0.25f) listOf(gen) else combined.filter { it !in usedPrompts }
        val picked = pool.randomOrNull(Random) ?: combined.randomOrNull(Random) ?: "Un chat DJ en boîte de nuit"
        usedPrompts.add(picked)
        return picked
    }

    private fun generateCombinatorial(includeLieu: Boolean): String? {
        val g = data.generator
        if (g.sujets.isEmpty() || g.actions.isEmpty()) return null
        val s = g.sujets.random(Random)
        val a = g.actions.random(Random)
        return if (includeLieu && g.lieux.isNotEmpty()) {
            val l = g.lieux.random(Random)
            "$s $a $l"
        } else {
            "$s $a"
        }
    }

    private fun fallbackPrompts(): PicassoPromptsFile = PicassoPromptsFile(
        facile = listOf(
            "Un chat qui dort",
            "Un soleil avec des lunettes",
            "Une pizza géante",
            "Un poisson dans un bocal",
            "Un robot qui danse",
            "Une fusée vers la lune"
        ),
        moyen = listOf(
            "Un dinosaure qui fait du roller",
            "Un chat DJ en boîte de nuit",
            "Un poulpe qui joue de la batterie",
            "Un dragon qui allume un barbecue",
            "Un pirate avec un perroquet",
            "Un cowboy sur une autruche"
        ),
        difficile = listOf(
            "Un vampire chez le dentiste",
            "Le Père Noël coincé dans la cheminée",
            "Un T-Rex qui essaie de faire son lit",
            "Une pieuvre qui essaie de mettre un t-shirt",
            "Un escargot arrêté pour excès de vitesse"
        ),
        generator = PicassoGeneratorData(
            sujets = listOf("Un dinosaure", "Un robot", "Un manchot", "Un lama"),
            actions = listOf("qui fait du roller", "qui mange une pizza", "qui joue de la trompette"),
            lieux = listOf("sur la Lune", "au supermarché", "dans un sauna")
        )
    )
}
