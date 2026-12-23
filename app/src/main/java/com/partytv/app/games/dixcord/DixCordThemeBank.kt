package com.partytv.app.games.dixcord

import android.content.Context
import kotlinx.serialization.json.Json

class DixCordThemeBank(private val context: Context?) {

    private val json = Json { ignoreUnknownKeys = true }
    private val allThemes: List<DixCordTheme> by lazy { loadThemes() }
    private val remaining = mutableListOf<DixCordTheme>()

    private fun loadThemes(): List<DixCordTheme> {
        val raw = runCatching {
            context?.assets?.open("dixcord_themes.json")?.bufferedReader()?.use { it.readText() }
        }.getOrNull()

        if (!raw.isNullOrBlank()) {
            val parsed = runCatching { json.decodeFromString<List<DixCordTheme>>(raw) }.getOrNull()
            if (!parsed.isNullOrEmpty()) return parsed
        }
        return FALLBACK_THEMES
    }

    @Synchronized
    fun reset() {
        remaining.clear()
        remaining.addAll(allThemes.shuffled())
    }

    @Synchronized
    fun drawTheme(): DixCordTheme {
        if (remaining.isEmpty()) {
            remaining.addAll(allThemes.shuffled())
        }
        return remaining.removeAt(0)
    }

    companion object {
        private val FALLBACK_THEMES = listOf(
            DixCordTheme("fb_01", "Le pire cadeau à recevoir pour son anniversaire", "Cadeau de rêve", "L'enfer absolu", "soiree"),
            DixCordTheme("fb_02", "Une excuse à sortir quand tu arrives avec 1 heure de retard", "Zéro crédibilité", "Génie diplomatique", "soiree"),
            DixCordTheme("fb_03", "Un objet à emmener sur une île déserte", "Complètement inutile", "Indispensable", "aventure"),
            DixCordTheme("fb_04", "Un super-pouvoir du quotidien", "Franchement nul", "Incroyable", "fun"),
            DixCordTheme("fb_05", "Un ingrédient à mettre sur une pizza", "Crime culinaire", "Pure merveille", "food")
        )

        /**
         * Realistic topic-aware and intensity-graded bot answers from 1 to 10.
         * Prefers bespoke per-theme answers stored inside [DixCordTheme.botAnswers] when present.
         */
        fun botAnswerFor(level: Int, theme: DixCordTheme): String {
            val lvl = level.coerceIn(1, 10)
            val direct = theme.botAnswers.getOrNull(lvl - 1)?.trim()
            if (!direct.isNullOrBlank()) return direct
            return botAnswerFor(lvl, theme.category, theme.theme, theme.minLabel, theme.maxLabel)
        }

        fun botAnswerFor(
            level: Int,
            category: String = "fun",
            themeText: String = "",
            minLabel: String = "",
            maxLabel: String = ""
        ): String {
            val lvl = level.coerceIn(1, 10)
            val t = themeText.lowercase()
            if (t.contains("métier") || t.contains("incapable d'exercer")) {
                return when (lvl) {
                    1 -> "Testeur de canapés dans un magasin"
                    2 -> "Vendeur de glaces en bord de plage"
                    3 -> "Bibliothécaire dans un village calme"
                    4 -> "Contrôleur de tickets dans un parc"
                    5 -> "Serveur en terrasse un samedi soir"
                    6 -> "Animateur de colonie avec trente enfants"
                    7 -> "Agent de la circulation aux heures de pointe"
                    8 -> "Laveur de vitres sur un gratte-ciel"
                    9 -> "Chirurgien cardiaque en pleine urgence"
                    else -> "Démineur d'explosifs les yeux bandés !"
                }
            }
            if (t.contains("annuler") || t.contains("retard") || t.contains("excuse")) {
                return when (lvl) {
                    1 -> "J'avais juste la flemme de me bouger"
                    2 -> "J'ai oublié de regarder l'heure sur mon téléphone"
                    3 -> "Mon chat s'est endormi juste sur mes clés"
                    4 -> "Un épisode de série était beaucoup trop prenant"
                    5 -> "Il y avait un énorme bouchon sur toute la rocade"
                    6 -> "J'ai dû aider ma voisine coincée devant sa porte"
                    7 -> "Une fuite d'eau soudaine dans ma salle de bains"
                    8 -> "Mon train est resté bloqué en pleine campagne"
                    9 -> "J'ai secouru un chien perdu au milieu du boulevard"
                    else -> "Hospitalisation d'urgence d'un proche en pleine nuit"
                }
            }
            if (t.contains("rencontre") || t.contains("appli") || t.contains("premier rendez-vous") || t.contains("drague")) {
                return when (lvl) {
                    1 -> "Une petite faute d'orthographe plutôt mignonne"
                    2 -> "Un selfie pris en contre-plongée un peu flou"
                    3 -> "Répondre uniquement par de très longs messages vocaux"
                    4 -> "Avoir son ex présent sur chaque photo de profil"
                    5 -> "Parler de son ex pendant les vingt premières minutes"
                    6 -> "Demander ton thème astral dès le premier bonjour"
                    7 -> "Proposer un dîner chandelles au fast-food du coin"
                    8 -> "Se couper les ongles à table avant l'entrée"
                    9 -> "Avouer dormir avec ses quinze serpents en liberté"
                    else -> "Demander ton code de carte bleue avant l'addition !"
                }
            }
            if (t.contains("honte") || t.contains("faire semblant") || t.contains("personne ne regarde") || t.contains("gên") || t.contains("éclater de rire")) {
                return when (lvl) {
                    1 -> "Chantonner tout doucement sous l'eau chaude"
                    2 -> "Parler tout seul devant le frigo grand ouvert"
                    3 -> "Renifler sa chaussette avant de choisir la paire"
                    4 -> "Se recoiffer face à une vitrine en pleine rue"
                    5 -> "Lécher le couvercle du yaourt avec sérieux"
                    6 -> "Mimer une remise d'Oscar devant le miroir"
                    7 -> "Improviser une chorégraphie ridicule dans le salon"
                    8 -> "Pouffer tout seul en plein silence d'enterrement"
                    9 -> "Sortir en peignoir récupérer un colis devant les voisins"
                    else -> "Faire un concert privé nu avec le balai-brosse !"
                }
            }
            if (t.contains("déguisement") || t.contains("costume") || t.contains("déguisée")) {
                return when (lvl) {
                    1 -> "Juste des lunettes noires en intérieur"
                    2 -> "Un torchon noué sur la tête façon pirate"
                    3 -> "Un vieux drap blanc percé de deux trous"
                    4 -> "Une couverture accrochée en cape de roi"
                    5 -> "Un peignoir avec ceinture en sabre laser"
                    6 -> "Armure complète en cartons de pizza scotchés"
                    7 -> "Robot articulé en boîtes de conserve empilées"
                    8 -> "Chevalier médiéval tout en casseroles et poêles"
                    9 -> "Cosmonaute intégral emballé dans l'aluminium"
                    else -> "Costume géant illuminé par des guirlandes clignotantes !"
                }
            }
            if (t.contains("restaurant") || t.contains("garagiste")) {
                return when (lvl) {
                    1 -> "Mon téléphone ne capte presque rien ici"
                    2 -> "La couleur du sol me plaît beaucoup"
                    3 -> "Ça fait un drôle de bruit à l'arrière"
                    4 -> "Vous pensez que ce sera prêt bientôt ?"
                    5 -> "Combien ça va me coûter cette histoire ?"
                    6 -> "Attention, c'est encore brûlant là-dessous !"
                    7 -> "Vous pouvez regarder sous le capot rapidement ?"
                    8 -> "Je sens que l'addition va être bien salée"
                    9 -> "Allez-y doucement sur l'huile, s'il vous plaît !"
                    else -> "Ne me rajoutez rien en plus sans me prévenir !"
                }
            }
            if (t.contains("pouvoir") || t.contains("super")) {
                return when (lvl) {
                    1 -> "Cligner des yeux à peine plus vite"
                    2 -> "Deviner exactement la météo de la veille"
                    3 -> "Recharger sa batterie en cliquant des doigts"
                    4 -> "Trouver une place libre devant chaque boutique"
                    5 -> "Ne plus jamais faire de faute d'orthographe"
                    6 -> "Parler couramment toutes les langues du monde"
                    7 -> "Devenir complètement invisible sur commande"
                    8 -> "Mettre le temps sur pause quand on veut"
                    9 -> "Traverser les nuages en volant à toute allure"
                    else -> "Guérir et sauver qui on veut d'un simple geste !"
                }
            }
            if (t.contains("grand-mère") || t.contains("noël") || t.contains("cadeau")) {
                return when (lvl) {
                    1 -> "Un vieux calendrier publicitaire déjà périmé"
                    2 -> "Une chaussette solitaire sans sa jumelle"
                    3 -> "Un pull qui gratte avec un renne fluo"
                    4 -> "Un mug banal sans aucune inscription"
                    5 -> "Un gros pot de confiture de mirabelles maison"
                    6 -> "Une boîte de chocolats de marque classique"
                    7 -> "Une belle enceinte nomade pour écouter de la musique"
                    8 -> "Un week-end surprise au soleil tout compris"
                    9 -> "Un magnifique voyage lointain offert avec le sourire"
                    else -> "Les clés d'une villa avec piscine face à la mer !"
                }
            }
            if (t.contains("bruit") || t.contains("voisin") || t.contains("klaxon") || t.contains("chanson") || t.contains("rock")) {
                return when (lvl) {
                    1 -> "Une petite goutte d'eau qui tombe doucement"
                    2 -> "Un murmure discret à travers la cloison"
                    3 -> "Un long solo de flûte à bec faux et grinçant"
                    4 -> "Un aspirateur passé au beau milieu de la nuit"
                    5 -> "Un vieux tube disco chanté sous la douche"
                    6 -> "Un solo de batterie endiablé dans le salon"
                    7 -> "Une perceuse à percussion dans le mur porteur"
                    8 -> "Un stade entier qui reprend le même refrain"
                    9 -> "Un rugissement de lion dans la cage d'escalier"
                    else -> "Une fusée spatiale qui décolle depuis le balcon !"
                }
            }
            if (t.contains("animal")) {
                return when (lvl) {
                    1 -> "Un petit poisson rouge silencieux en bocal"
                    2 -> "Un hamster calme dans sa roue nocturne"
                    3 -> "Un chat très indépendant qui dort partout"
                    4 -> "Un perroquet bavard qui répète tes secrets"
                    5 -> "Un husky hyperactif qui réclame cinq balades"
                    6 -> "Une chèvre curieuse qui grignote les câbles"
                    7 -> "Un singe farceur qui ouvre tous les placards"
                    8 -> "Un kangourou qui détruit le salon en sautant"
                    9 -> "Un crocodile affamé installé dans la baignoire"
                    else -> "Un éléphant adulte dans un studio mansardé !"
                }
            }
            if (t.contains("île") || t.contains("valise") || t.contains("objet") || t.contains("brocante") || t.contains("tiroir") || t.contains("siècle")) {
                return when (lvl) {
                    1 -> "Une pile électrique complètement vide et rouillée"
                    2 -> "Un trombone tordu oublié au fond d'une poche"
                    3 -> "Un vieux lecteur de cassettes sans écouteurs"
                    4 -> "Un jeu de cartes auquel il manque des as"
                    5 -> "Un gros pull bien chaud pour la nuit fraîche"
                    6 -> "Une lampe frontale neuve avec ses piles"
                    7 -> "Un couteau suisse multifonction très solide"
                    8 -> "Un grand kit de survie étanche et complet"
                    9 -> "Un téléphone satellite chargé au maximum"
                    else -> "Un bateau moteur plein d'essence prêt à partir !"
                }
            }
            if (t.contains("film") || t.contains("série") || t.contains("célébrité") || t.contains("gamer") || t.contains("zombie") || t.contains("action")) {
                return when (lvl) {
                    1 -> "Une suite ratée vue une fois en avion"
                    2 -> "Un vieux dialogue ringard sans aucun impact"
                    3 -> "Un petit caméo discret passé inaperçu"
                    4 -> "Une comédie romantique sympa mais prévisible"
                    5 -> "Un blockbuster efficace pour le dimanche soir"
                    6 -> "Une série culte pleine de rebondissements"
                    7 -> "Une réplique culte reprise à chaque soirée"
                    8 -> "Un thriller haletant jusqu'à la dernière seconde"
                    9 -> "Une scène finale gravée dans l'histoire du cinéma"
                    else -> "Le chef-d'œuvre absolu que tout le monde cite !"
                }
            }
            if (t.contains("sport") || t.contains("olympique") || t.contains("chorégraphie")) {
                return when (lvl) {
                    1 -> "Lever le petit doigt depuis le fond du canapé"
                    2 -> "Chercher la télécommande sous les coussins"
                    3 -> "Marcher tranquillement jusqu'à la boulangerie"
                    4 -> "Faire une partie de pétanque avec un verre"
                    5 -> "Courir pour ne pas rater le dernier bus"
                    6 -> "Un tournoi endiablé de ping-pong au sous-sol"
                    7 -> "Gravir une piste noire sans bâtons ni pause"
                    8 -> "Un sprint final sur le dancefloor jusqu'à l'aube"
                    9 -> "Courir un marathon entier sous la pluie battante"
                    else -> "Décrocher l'or olympique sur un triple salto arrière !"
                }
            }
            return when (category.lowercase()) {
                "food" -> when (lvl) {
                    1 -> "De l'eau tiède avec du pain complètement rassis"
                    2 -> "Un fond de boîte de conserve oubliée au placard"
                    3 -> "Des pâtes nature trop cuites sans beurre ni sel"
                    4 -> "Une tartine un peu sèche mangée sur le pouce"
                    5 -> "Un bol de riz blanc simple bien réchauffé"
                    6 -> "Des coquillettes jambon-emmental bien filantes"
                    7 -> "Une pizza au feu de bois bien croustillante"
                    8 -> "Un risotto crémeux aux cèpes fraîchement préparé"
                    9 -> "Un menu gastronomique raffiné en cinq services"
                    else -> "Un festin royal préparé par un grand chef étoilé !"
                }
                "soiree" -> when (lvl) {
                    1 -> "Un tout petit détail vite oublié de tous"
                    2 -> "Une remarque légère qui passe sans faire de vague"
                    3 -> "Un moment un peu limite mais vite pardonné"
                    4 -> "Une petite maladresse dont on sourit déjà"
                    5 -> "Quelque chose d'assez marquant pour animer le dîner"
                    6 -> "Une vraie péripétie dont toute la table parle"
                    7 -> "Un épisode franchement mémorable de la soirée"
                    8 -> "Une histoire incroyable racontée pendant des mois"
                    9 -> "Un coup d'éclat totalement hors norme et fou"
                    else -> "Le sommet absolu de la soirée gravé dans la légende !"
                }
                "voyage" -> when (lvl) {
                    1 -> "Une tente percée sous une pluie glaciale"
                    2 -> "Un voyage debout dans un train bloqué sans clim"
                    3 -> "Un vieux camping sans douche ni réseau téléphonique"
                    4 -> "Un long trajet de nuit en car peu confortable"
                    5 -> "Un covoiturage classique avec pause café"
                    6 -> "Un hôtel propre et calme juste face à la mer"
                    7 -> "Un road-trip décapotable sur la côte ensoleillée"
                    8 -> "Une croisière tout confort dans les criques bleues"
                    9 -> "Un vol en première classe vers l'autre bout du monde"
                    else -> "Une île privée paradisiaque avec chef cuisinier !"
                }
                "famille" -> when (lvl) {
                    1 -> "Un silence pesant autour de la table basse"
                    2 -> "Une discussion tiède sur la pluie et le beau temps"
                    3 -> "Un jeu de société poussiéreux sans mode d'emploi"
                    4 -> "Un album photo ressorti par un cousin curieux"
                    5 -> "Un goûter convivial avec crêpes encore chaudes"
                    6 -> "Un grand fou rire partagé au milieu du salon"
                    7 -> "Une surprise organisée en secret par tout le clan"
                    8 -> "Un week-end entier réunis dans une belle maison"
                    9 -> "Un anniversaire inoubliable avec discours émouvant"
                    else -> "Le meilleur souvenir de famille de toute l'année !"
                }
                else -> when (lvl) {
                    1 -> "Une proposition beaucoup trop sage et sans saveur"
                    2 -> "Une option banale qu'on oublie après deux secondes"
                    3 -> "Un choix timide qui manque clairement d'audace"
                    4 -> "Une piste modeste mais encore un peu tiède"
                    5 -> "Un juste milieu équilibré entre calme et folie"
                    6 -> "Une bonne trouvaille qui commence à se démarquer"
                    7 -> "Une proposition solide qui fait sourire tout le monde"
                    8 -> "Un choix carrément audacieux et très réussi"
                    9 -> "Une idée brillante digne des meilleurs fous rires"
                    else -> "Le sommet absolu de la démesure totale !"
                }
            }
        }
    }
}
