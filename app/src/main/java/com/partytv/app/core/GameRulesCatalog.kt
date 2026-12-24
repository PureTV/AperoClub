package com.partytv.app.core

import kotlinx.serialization.Serializable

@Serializable
data class RulesVisualAsset(
    val path: String,
    val label: String,
    val sublabel: String = "",
    val badgeColor: String = "#FFD600",
    val kind: String = "card",
    val secondaryPath: String? = null
)

@Serializable
data class RulesStepItem(
    val badge: String,
    val title: String,
    val body: String,
    val accentHex: String = "#FFD600",
    val iconAsset: String? = null
)

@Serializable
data class RulesPagePayload(
    val pageTitle: String,
    val kicker: String,
    val headline: String,
    val summary: String,
    val steps: List<RulesStepItem> = emptyList(),
    val assets: List<RulesVisualAsset> = emptyList(),
    val footerTip: String = ""
)

@Serializable
data class RulesBundlePayload(
    val gameId: String,
    val gameTitle: String,
    val accentHex: String,
    val themeStyle: String,
    val pages: List<RulesPagePayload>
)

@Serializable
data class RulesStatePayload(
    val type: String = "rules_state",
    val activeOnTv: Boolean = false,
    val blockingStart: Boolean = false,
    val gameId: String = "",
    val pageIndex: Int = 0,
    val bundle: RulesBundlePayload? = null
)

data class RulesConfigSnapshot(
    val playerCount: Int = 4,
    val soloStacking: Boolean = true,
    val soloZeroSeven: Boolean = false,
    val ucMrWhite: Boolean = true,
    val ucUndercoverCount: Int = 0,
    val casseAperoMode: Boolean = false,
    val soifMode: String = "turbo",
    val btMode: String = "show_tv",
    val btTheme: String = "annees_90",
    val btRoundCount: Int = 15,
    val btAperoMode: Boolean = false,
    val drunkAlcootest: Boolean = false,
    val sgTargetScore: Int = 7,
    val sgFreeCard: Boolean = true,
    val sgMode: String = "mixte",
    val picassoDifficulty: String = "classique",
    val picassoDrawSeconds: Int = 60,
    val dixCordRounds: Int = 5,
    val dixCordWriteSeconds: Int = 60,
    val dixCordLives: Int = 4,
    val bancalMode: String = "race30",
    val bancalDifficulty: String = "normal",
    val bancalAttacks: Boolean = true,
    val bancalRounds: Int = 3
)

object GameRulesCatalog {

    fun buildBundle(gameId: String, cfg: RulesConfigSnapshot): RulesBundlePayload? {
        return when (gameId) {
            "poker" -> null
            "casse_royal" -> buildCasseRoyal(cfg)
            "solo" -> buildSolo(cfg)
            "undercover" -> buildUndercover(cfg)
            "sans_gene" -> buildSansGene(cfg)
            "soif_de_pouvoir" -> buildSoifDePouvoir(cfg)
            "blindtest" -> buildBlindTest(cfg)
            "drunkopoly" -> buildDrunkopoly(cfg)
            "picasso" -> buildPicasso(cfg)
            "dix_cord" -> buildDixCord(cfg)
            "bancal" -> buildBancal(cfg)
            "mieux_avant" -> buildMieuxAvant(cfg)
            else -> null
        }
    }

    private fun buildMieuxAvant(cfg: RulesConfigSnapshot): RulesBundlePayload {
        val page1 = RulesPagePayload(
            pageTitle = "LE CONCEPT",
            kicker = "RÈGLES • PAGE 1/3",
            headline = "10 HITS PAR ANNÉE, 1 SEUL SURVIT\u00A0!",
            summary = "Traversez les 10 années d'une décennie mythique de la variété française. À chaque année, 10 grands hits défilent : un seul sera sauvé de l'oubli par vos votes.",
            steps = listOf(
                RulesStepItem("ÉTAPE 1", "Choisissez une décennie", "Des années 60 aux années 2010 : 600 hits cultes prêts à être réécoutés.", "#F3D27A"),
                RulesStepItem("ÉTAPE 2", "10 titres par année", "Chaque morceau passe en extrait sur la TV avec sa vraie pochette d'album.", "#38BDF8")
            ),
            assets = listOf(
                RulesVisualAsset("tv/tex/cover_mieux_avant.jpg", "600 HITS CULTES", "1960 – 2019", "#F3D27A", "wide_art")
            ),
            footerTip = "Astuce : Le vote est ouvert sur votre téléphone dès le 1er morceau !"
        )
        val page2 = RulesPagePayload(
            pageTitle = "ÉCOUTE & VOTE",
            kicker = "RÈGLES • PAGE 2/3",
            headline = "ÉCOUTEZ, SKIPPEZ SI VOUS VOULEZ, VOTEZ\u00A0!",
            summary = "Chaque extrait dure 20 secondes par défaut. L'hôte peut passer un titre à tout moment avec le bouton Passer.",
            steps = listOf(
                RulesStepItem("VOTE DIRECT", "Sélectionnez votre favori", "Touchez un titre sur votre téléphone puis validez votre vote dès que vous êtes sûr.", "#16A34A"),
                RulesStepItem("CONSENSUS", "+100 pts par accord", "Si le morceau que vous avez voté est sauvé par la majorité, vous gagnez +100 pts (+25 pts par série).", "#F59E0B")
            ),
            assets = listOf(
                RulesVisualAsset("tv/tex/mieux_avant_turntable.jpg", "PLATINE VINYLE", "Vote en direct", "#38BDF8", "square_art")
            ),
            footerTip = "Une fois les extraits passés, dès que tout le monde a validé, place à la révélation !"
        )
        val page3 = RulesPagePayload(
            pageTitle = "GRANDE FINALE",
            kicker = "RÈGLES • PAGE 3/3",
            headline = "ÉLISEZ LE TUBE ULTIME DE LA DÉCENNIE\u00A0!",
            summary = "Une fois les 10 années terminées, les 10 hits sauvés s'affrontent lors d'un Super-Vote final pour désigner le Tube de la Décennie.",
            steps = listOf(
                RulesStepItem("SUPER-VOTE", "10 hits en finale", "Réécoutez si besoin et votez pour le morceau légendaire (+200 pts bonus si vous visez juste).", "#E11D48"),
                RulesStepItem("PODIUM", "Playlist & Trophées", "Retrouvez votre playlist complète des 10 hits sauvés et le classement final.", "#D4AF37")
            ),
            assets = listOf(
                RulesVisualAsset("tv/tex/mieux_avant_mystery_cover.jpg", "TUBE DE LA DÉCENNIE", "+200 pts bonus", "#E11D48", "square_art")
            ),
            footerTip = "Que le meilleur hit gagne !"
        )
        return RulesBundlePayload(
            gameId = "mieux_avant",
            gameTitle = "C'ÉTAIT MIEUX AVANT !",
            accentHex = "#F3D27A",
            themeStyle = "retro",
            pages = listOf(page1, page2, page3)
        )
    }

    private fun buildCasseRoyal(cfg: RulesConfigSnapshot): RulesBundlePayload {
        val page1 = RulesPagePayload(
            pageTitle = "BUT DU JEU",
            kicker = "RÈGLES • PAGE 1/3",
            headline = "BRAQUEURS VS TAUPES : OUVREZ LE COFFRE\u00A0!",
            summary = "Deux camps s'affrontent en secret autour de terminaux piégés. " +
                "Les Braqueurs doivent trouver tous les Verrous Verts avant la fin des 4 manches, tandis que les Taupes sabotent le casse.",
            steps = listOf(
                RulesStepItem(
                    badge = "BRAQUEURS",
                    title = "Débloquer tous les Verrous Verts",
                    body = "Coopérez pour repérer les câbles verts et évitez absolument l'Alarme Rouge.",
                    accentHex = "#00E676"
                ),
                RulesStepItem(
                    badge = "TAUPES",
                    title = "Saboter ou faire sauter l'Alarme",
                    body = "Mentez sur vos terminaux et attirez le Décrypteur sur l'Alarme Rouge ou faites expirer le temps.",
                    accentHex = "#FF4D6D"
                ),
                RulesStepItem(
                    badge = "DÉCRYPTEUR",
                    title = "Un pirate actif à chaque tour",
                    body = "Seul le détenteur du Décrypteur choisit quel terminal pirater sur son téléphone.",
                    accentHex = "#FFD54F"
                )
            ),
            assets = listOf(
                RulesVisualAsset("tv/tex/casse_role_braqueur.jpg", "BRAQUEUR", "Trouve les verrous verts", "#00E676", "wide_art"),
                RulesVisualAsset("tv/tex/casse_role_taupe.jpg", "TAUPE", "Cache l'alarme ou gagne du temps", "#FF4D6D", "wide_art"),
                RulesVisualAsset("tv/tex/casse_decryptor.png", "DÉCRYPTEUR", "Autorise 1 piratage par tour", "#FFD54F", "token")
            ),
            footerTip = "Regarde ton rôle secret en maintenant le bouton sur ton téléphone sans le montrer."
        )

        val page2 = RulesPagePayload(
            pageTitle = "LES TERMINAUX",
            kicker = "RÈGLES • PAGE 2/3",
            headline = "MÉMORISE TES CÂBLES AVANT LE MÉLANGE",
            summary = "Au début de chaque manche, tu observes tes propres terminaux quelques secondes. Ensuite ils sont mélangés face cachée sur ta console !",
            steps = listOf(
                RulesStepItem(
                    badge = "ÉTAPE 1",
                    title = "Observation secrète",
                    body = "Retiens combien de Verrous Verts et si l'Alarme Rouge se cache devant toi.",
                    accentHex = "#00E5FF"
                ),
                RulesStepItem(
                    badge = "ÉTAPE 2",
                    title = "Mélange anonyme",
                    body = "Tes câbles changent d'ordre : tu sais ce que tu possèdes, plus où c'est branché !",
                    accentHex = "#FFD54F"
                ),
                RulesStepItem(
                    badge = "ÉTAPE 3",
                    title = "Annonces orales & bluff",
                    body = "Débattez à voix haute : qui dit la vérité, qui essaie de vous piéger\u00A0?",
                    accentHex = "#00E676"
                )
            ),
            assets = listOf(
                RulesVisualAsset("tv/tex/casse_card_green_lock.jpg", "VERROU VERT", "+1 vers la victoire Braqueurs", "#00E676", "card"),
                RulesVisualAsset("tv/tex/casse_card_false_wire.jpg", "CÂBLE BLANC", "Neutre : aucune progression", "#94A3B8", "card"),
                RulesVisualAsset("tv/tex/casse_card_red_alarm.jpg", "ALARME ROUGE", "Défaite immédiate des Braqueurs !", "#FF4D6D", "card"),
                RulesVisualAsset("tv/tex/casse_card_back.jpg", "TERMINAL CACHÉ", "Mélangé après l'observation", "#D4AF37", "card")
            ),
            footerTip = "Astuce : une Taupe peut annoncer un faux Verrou Vert pour voler le Décrypteur."
        )

        val steps3 = mutableListOf(
            RulesStepItem(
                badge = "PASSAGE",
                title = "Le Décrypteur passe au piraté",
                body = "Le joueur dont tu coupes le câble récupère aussitôt le Décrypteur pour le tour suivant.",
                accentHex = "#FFD54F"
            ),
            RulesStepItem(
                badge = "4 MANCHES MAX",
                title = "Course contre la montre",
                body = "Après une manche complète de piratages, toutes les cartes restantes sont remélangées.",
                accentHex = "#38BDF8"
            )
        )
        if (cfg.casseAperoMode) {
            steps3.add(
                RulesStepItem(
                    badge = "MODE APÉRO",
                    title = "Gage pour le camp vaincu",
                    body = "Option activée : le camp perdant hérite d'un gage tiré au sort à la fin du braquage !",
                    accentHex = "#FF6B6B"
                )
            )
        } else {
            steps3.add(
                RulesStepItem(
                    badge = "VICTOIRE",
                    title = "Dernier verrou ou détonation",
                    body = "Les Braqueurs gagnent dès le dernier Verrou Vert ; les Taupes sur l'Alarme ou à la fin du temps.",
                    accentHex = "#00E676"
                )
            )
        }

        val page3 = RulesPagePayload(
            pageTitle = "PIRATAGE & VICTOIRE",
            kicker = "RÈGLES • PAGE 3/3",
            headline = "COUPE LE BON CÂBLE, FAIS TOMBER LA TAUPE",
            summary = if (cfg.casseAperoMode) {
                "Chaque piratage transfère le Décrypteur et resserre l'étau. Le camp battu devra assumer son gage Apéro !"
            } else {
                "Chaque piratage transfère le Décrypteur à la cible choisie et rapproche un des deux camps de la victoire."
            },
            steps = steps3,
            assets = listOf(
                RulesVisualAsset("tv/tex/casse_badge_braqueurs.png", "VICTOIRE BRAQUEURS", "Tous les verrous verts ouverts", "#00E676", "badge"),
                RulesVisualAsset("tv/tex/casse_badge_taupes.png", "VICTOIRE TAUPES", "Alarme rouge ou 4 manches écoulées", "#FF4D6D", "badge")
            ),
            footerTip = "La cible piratée devient le prochain Décrypteur : ne la laisse pas aux mains d'une Taupe !"
        )

        return RulesBundlePayload(
            gameId = "casse_royal",
            gameTitle = "CASSE ROYAL",
            accentHex = "#FFD54F",
            themeStyle = "casse",
            pages = listOf(page1, page2, page3)
        )
    }

    private fun buildSolo(cfg: RulesConfigSnapshot): RulesBundlePayload {
        val page1 = RulesPagePayload(
            pageTitle = "BUT DU JEU",
            kicker = "RÈGLES • PAGE 1/3",
            headline = "SOIS LE PREMIER À VIDER TA MAIN\u00A0!",
            summary = "À ton tour, pose une carte qui correspond à la Défausse par sa Couleur ou son Chiffre/Symbole. Si tu ne peux rien jouer, pioche 1 carte !",
            steps = listOf(
                RulesStepItem(
                    badge = "COMPATIBILITÉ",
                    title = "Même couleur ou même valeur",
                    body = "Joue par-dessus la carte du milieu avec la même couleur, le même chiffre ou le même symbole.",
                    accentHex = "#00E5FF"
                ),
                RulesStepItem(
                    badge = "PIOCHE ACTIVE",
                    title = "Carte piochée jouable = pose directe",
                    body = "Si tu dois piocher une carte et qu'elle est jouable, tu peux la poser immédiatement (ou passer).",
                    accentHex = "#FFD600"
                ),
                RulesStepItem(
                    badge = "TOUR ACTIF",
                    title = "Ordre du tour clair sur la TV",
                    body = "Le badge doré À SON TOUR, le halo lumineux et la flèche de sens indiquent qui joue.",
                    accentHex = "#FF2E93"
                )
            ),
            assets = listOf(
                RulesVisualAsset("tv/tex/sc_ruby_n7.jpg", "CARTE EN JEU", "7 Rouge sur la Défausse", "#FF2E55", "card"),
                RulesVisualAsset("tv/tex/sc_sapphire_n7.jpg", "MÊME CHIFFRE", "Joue un 7 d'une autre couleur", "#00E5FF", "card"),
                RulesVisualAsset("tv/tex/sc_ruby_n3.jpg", "MÊME COULEUR", "Joue n'importe quel Rouge", "#FF2E55", "card"),
                RulesVisualAsset("tv/tex/solo_card_back.jpg", "PIOCHER", "1 carte si bloqué", "#FFD600", "card")
            ),
            footerTip = "Utilise les boutons Couleur, Valeur ou Jouables pour trier ta main sur le téléphone !"
        )

        val steps2 = mutableListOf(
            RulesStepItem(
                badge = "PASSE & SENS",
                title = "Bloque ou retourne le tour",
                body = "Passe fait sauter le joueur suivant. Inversion change le sens de rotation (et rejoue à 2 joueurs).",
                accentHex = "#22C55E"
            ),
            if (cfg.soloStacking) {
                RulesStepItem(
                    badge = "CUMUL ACTIF",
                    title = "+2 et +4 cumulables !",
                    body = "Réponds à un +2 par un autre +2 (ou +4), ou surenchéris sur un +4 avec un +4 pour faire exploser la pioche.",
                    accentHex = "#FF2E93"
                )
            } else {
                RulesStepItem(
                    badge = "MODE CLASSIQUE",
                    title = "Pas de cumul sur les +2 et +4",
                    body = "Cumul désactivé : la victime pioche immédiatement ses 2 ou 4 cartes et passe son tour.",
                    accentHex = "#38BDF8"
                )
            },
            RulesStepItem(
                badge = "JOKER",
                title = "Impose la nouvelle couleur",
                body = "Le Joker et le +4 se posent sur n'importe quelle carte et te laissent choisir la couleur.",
                accentHex = "#FFD600"
            )
        )
        if (cfg.soloZeroSeven) {
            steps2.add(
                RulesStepItem(
                    badge = "RÈGLE 7 & 0",
                    title = "7 = Échange • 0 = Rotation",
                    body = "Option activée : un 7 échange ta main avec le joueur de ton choix ; un 0 fait tourner toutes les mains !",
                    accentHex = "#A855F7"
                )
            )
        }

        val page2Summary = buildString {
            append(
                if (cfg.soloStacking) {
                    "Mode Cumul activé : enchaîne les +2 et +4 pour piéger ton voisin ! "
                } else {
                    "Mode Classique sans cumul : quand un +2 ou +4 tombe, le joueur suivant encaisse tout de suite et passe son tour. "
                }
            )
            if (cfg.soloZeroSeven) {
                append("Règle 7 & 0 active pour pimenter les échanges de mains.")
            }
        }

        val page2 = RulesPagePayload(
            pageTitle = "CARTES SPÉCIALES",
            kicker = "RÈGLES • PAGE 2/3",
            headline = if (cfg.soloStacking) "ACTIONS, JOKERS & CUMULS" else "ACTIONS & JOKERS (MODE CLASSIQUE)",
            summary = page2Summary,
            steps = steps2,
            assets = listOf(
                RulesVisualAsset("tv/tex/sc_emerald_skip.jpg", "PASSE", "Saute le suivant", "#22C55E", "card"),
                RulesVisualAsset("tv/tex/sc_amber_reverse.jpg", "INVERSION", "Change le sens", "#FACC15", "card"),
                RulesVisualAsset(
                    "tv/tex/sc_ruby_draw2.jpg",
                    if (cfg.soloStacking) "+2 CUMULABLE" else "+2 DIRECT",
                    if (cfg.soloStacking) "Surenchéris ou pioche" else "Pioche 2 et passe",
                    "#FF2E55",
                    "card"
                ),
                RulesVisualAsset(
                    "tv/tex/sc_wild_wild4.jpg",
                    if (cfg.soloStacking) "+4 CUMULABLE" else "+4 DIRECT",
                    if (cfg.soloStacking) "Couleur + cumul +4" else "Couleur + pioche 4",
                    "#A855F7",
                    "card"
                )
            ),
            footerTip = if (cfg.soloZeroSeven) "Rappel : le 7 échange une main et le 0 fait tourner toutes les mains." else "En mode Classique, anticipe les +2 sans compter sur un contre."
        )

        val page3 = RulesPagePayload(
            pageTitle = "LE CRI « SOLO ! »",
            kicker = "RÈGLES • PAGE 3/3",
            headline = "N'OUBLIE PAS DE CRIER « SOLO\u00A0! »",
            summary = "Quand il ne te reste plus qu'une seule carte en main, appuie vite sur CRIER SOLO ! sur ton téléphone avant qu'un adversaire ne te dénonce !",
            steps = listOf(
                RulesStepItem(
                    badge = "1 CARTE",
                    title = "Appuie sur « CRIER SOLO ! »",
                    body = "Le bouton s'allume dès que tu poses ton avant-dernière carte.",
                    accentHex = "#FFD600"
                ),
                RulesStepItem(
                    badge = "PIÈGE",
                    title = "CONTRE-SOLO (+2 cartes)",
                    body = "Si tu oublies de crier, n'importe quel joueur peut appuyer sur CONTRE-SOLO ! et te faire piocher +2 cartes.",
                    accentHex = "#FF2E55"
                ),
                RulesStepItem(
                    badge = "0 CARTE",
                    title = "Main vide = Victoire !",
                    body = "Dès que tu poses ta dernière carte, la manche s'arrête et le feu d'artifice démarre.",
                    accentHex = "#00E5FF"
                )
            ),
            assets = listOf(
                RulesVisualAsset("tv/tex/sc_sapphire_n1.jpg", "DERNIÈRE CARTE", "Plus que 1 carte en main !", "#00E5FF", "card"),
                RulesVisualAsset("tv/tex/sc_wild_wild.jpg", "FINISHER", "Garde un Joker pour finir vite", "#FFD600", "card")
            ),
            footerTip = "Garde un œil sur les autres joueurs : s'ils oublient de crier SOLO, sanctionne-les tout de suite !"
        )

        return RulesBundlePayload(
            gameId = "solo",
            gameTitle = "SOLO",
            accentHex = "#00E5FF",
            themeStyle = "solo",
            pages = listOf(page1, page2, page3)
        )
    }

    private fun buildUndercover(cfg: RulesConfigSnapshot): RulesBundlePayload {
        val mrWhiteActive = cfg.ucMrWhite && cfg.playerCount >= 4
        val totalPages = if (mrWhiteActive) 3 else 2

        val rolesSteps = mutableListOf(
            RulesStepItem(
                badge = "CIVILS",
                title = "Même mot de code secret",
                body = if (mrWhiteActive) {
                    "La majorité des agents partagent exactement le même mot et doivent démasquer les imposteurs."
                } else {
                    "La majorité des agents partagent exactement le même mot et doivent démasquer l'Undercover."
                },
                accentHex = "#38BDF8"
            ),
            RulesStepItem(
                badge = "UNDERCOVER",
                title = "Mot très proche mais différent",
                body = "L'Undercover reçoit un mot voisin sans savoir au début qu'il est l'intrus !",
                accentHex = "#FF4D6D"
            )
        )
        val roleAssets = mutableListOf(
            RulesVisualAsset("tv/tex/rules_uc_civil.png", "AGENT CIVIL", "Mot secret partagé", "#38BDF8", "badge"),
            RulesVisualAsset("tv/tex/rules_uc_undercover.png", "UNDERCOVER", "Mot proche différent", "#FF4D6D", "badge")
        )
        if (mrWhiteActive) {
            rolesSteps.add(
                RulesStepItem(
                    badge = "MR. WHITE",
                    title = "Aucun mot sur son dossier",
                    body = "Mr. White doit bluffer à partir des indices des autres et deviner le mot des Civils.",
                    accentHex = "#FFD54F"
                )
            )
            roleAssets.add(
                RulesVisualAsset("tv/tex/rules_uc_mrwhite.png", "MR. WHITE", "Aucun mot : improvise !", "#FFD54F", "badge")
            )
        }

        val page1 = RulesPagePayload(
            pageTitle = "BUT & RÔLES",
            kicker = "RÈGLES • PAGE 1/$totalPages",
            headline = if (mrWhiteActive) {
                "QUI A LE FAUX MOT OU AUCUN MOT\u00A0?"
            } else {
                "DÉMASQUE L'AGENT UNDERCOVER\u00A0!"
            },
            summary = if (mrWhiteActive) {
                "Chaque joueur consulte son dossier classifié sur son téléphone. Écoute les indices, repère les incohérences et élimine les imposteurs."
            } else {
                "Chaque agent consulte son mot secret sur son téléphone. Les Civils partagent le même mot, tandis que l'Undercover reçoit un mot très proche !"
            },
            steps = rolesSteps,
            assets = roleAssets,
            footerTip = "Maintiens appuyé sur le sceau CONFIDENTIEL de ton téléphone pour lire ton mot à l'abri des regards."
        )

        val page2 = RulesPagePayload(
            pageTitle = "INDICES & VOTE",
            kicker = "RÈGLES • PAGE 2/$totalPages",
            headline = "UN INDICE PAR TOUR, PUIS LE TRIBUNAL",
            summary = "À tour de rôle, donne un indice subtil sans jamais prononcer ton mot, puis passe au vote d'élimination.",
            steps = listOf(
                RulesStepItem(
                    badge = "TOUR D'INDICES",
                    title = "1 mot ou courte expression",
                    body = if (mrWhiteActive) {
                        "Sois assez précis pour rassurer les Civils, mais assez flou pour ne pas tout révéler aux imposteurs."
                    } else {
                        "Sois assez précis pour rassurer les Civils, mais assez flou pour ne pas tout révéler à l'Undercover."
                    },
                    accentHex = "#D4AF37"
                ),
                RulesStepItem(
                    badge = "CARNET",
                    title = "Observe tous les indices à la TV",
                    body = "Compare chaque mot affiché sous les dossiers : qui a hésité ou dévié du thème\u00A0?",
                    accentHex = "#38BDF8"
                ),
                RulesStepItem(
                    badge = "ÉLIMINATION",
                    title = "Vote sur ton téléphone",
                    body = if (mrWhiteActive) {
                        "La majorité élimine le suspect et révèle son camp. Si c'est Mr. White, attention au retournement !"
                    } else {
                        "La majorité élimine le suspect et révèle aussitôt s'il était Civil ou Undercover !"
                    },
                    accentHex = "#FF4D6D"
                )
            ),
            assets = listOf(
                RulesVisualAsset("tv/tex/uc_card_dossier.jpg", "DOSSIER CLASSIFIÉ", "Maintiens pour lire ton mot", "#D4AF37", "card"),
                RulesVisualAsset("tv/tex/rules_uc_wax.png", "VOTE DU TRIBUNAL", "Élimine le suspect #1", "#FF4D6D", "badge")
            ),
            footerTip = if (mrWhiteActive) "Ne donne pas un indice trop évident au Tour 1 : Mr. White s'en servirait pour deviner votre mot !" else "Restez attentifs au moindre détail : un indice légèrement hors sujet trahit souvent l'Undercover."
        )

        val pages = mutableListOf(page1, page2)
        if (mrWhiteActive) {
            pages.add(
                RulesPagePayload(
                    pageTitle = "DERNIÈRE CHANCE : MR. WHITE",
                    kicker = "RÈGLES • PAGE 3/3",
                    headline = "MR. WHITE ÉLIMINÉ\u00A0? IL PEUT ENCORE VOLER LA VICTOIRE\u00A0!",
                    summary = "Mr. White est inclus dans cette partie. Si vous l'éliminez au vote, il obtient une ultime chance en or de deviner le mot exact des Civils !",
                    steps = listOf(
                        RulesStepItem(
                            badge = "INTERCEPTION",
                            title = "1 essai pour tout voler",
                            body = "Dès son élimination, Mr. White tape le mot exact des Civils sur son téléphone.",
                            accentHex = "#FFD54F"
                        ),
                        RulesStepItem(
                            badge = "BON MOT",
                            title = "Victoire immédiate de Mr. White",
                            body = "S'il devine juste, il rafle la victoire à la dernière seconde !",
                            accentHex = "#FF4D6D"
                        ),
                        RulesStepItem(
                            badge = "MAUVAIS MOT",
                            title = "La mission continue",
                            body = "S'il se trompe, il est définitivement hors jeu et le duel reprend jusqu'à la fin.",
                            accentHex = "#38BDF8"
                        )
                    ),
                    assets = listOf(
                        RulesVisualAsset("tv/tex/rules_uc_mrwhite.png", "MR. WHITE", "Tape le mot exact des Civils", "#FFD54F", "badge"),
                        RulesVisualAsset("tv/tex/rules_uc_civil.png", "ESPIONS RESTANTS", "Survivez jusqu'à l'égalité", "#FF4D6D", "badge")
                    ),
                    footerTip = "Civils : protégez votre mot secret jusqu'au bout !"
                )
            )
        }

        return RulesBundlePayload(
            gameId = "undercover",
            gameTitle = "UNDERCOVER",
            accentHex = "#FF4D6D",
            themeStyle = "undercover",
            pages = pages
        )
    }

    private fun buildSansGene(cfg: RulesConfigSnapshot): RulesBundlePayload {
        val ambianceFr = when (cfg.sgMode) {
            "famille" -> "Famille"
            "adulte" -> "Adulte +18"
            else -> "Mixte"
        }
        val page1 = RulesPagePayload(
            pageTitle = "BUT & LE PATRON",
            kicker = "RÈGLES • PAGE 1/2",
            headline = "COMPLÈTE LA PHRASE NOIRE AVEC LE PIRE HUMOUR\u00A0!",
            summary = "Chaque manche affiche une Phrase Noire sur la TV. Tous les joueurs choisissent leur Carte Blanche la plus drôle ou décalée, sauf le Patron qui désigne le gagnant.",
            steps = listOf(
                RulesStepItem(
                    badge = "1ER PATRON ALÉATOIRE",
                    title = "Tirage au sort dès le début !",
                    body = "Le premier Patron est tiré au sort parmi tous les joueurs dès la manche 1 et affiché sur l'écran, puis le rôle tourne à chaque manche.",
                    accentHex = "#F6DC86"
                ),
                RulesStepItem(
                    badge = "SÉLECTION",
                    title = "Choisis ta meilleure Carte Blanche",
                    body = "Depuis ta main (ambiance $ambianceFr), envoie anonymement la réponse la plus marquante pour la Phrase Noire.",
                    accentHex = "#FFF8EB"
                ),
                RulesStepItem(
                    badge = "OBJECTIF",
                    title = "Premier à ${cfg.sgTargetScore} points",
                    body = "Chaque carte élue par le Patron rapporte +1 point. Le premier joueur à atteindre ${cfg.sgTargetScore} points remporte la soirée !",
                    accentHex = "#D4AF37"
                )
            ),
            assets = listOf(
                RulesVisualAsset("tv/tex/cover_sans_gene.jpg", "NOIRES & BLANCHES", "Complète la phrase avec humour", "#F6DC86", "wide_art"),
                RulesVisualAsset("tv/tex/rules_sg_couronne.jpg", "PATRON ALÉATOIRE", "Tiré au sort en Manche 1", "#F6DC86", "square_art")
            ),
            footerTip = "Adapte ton humour à celui du Patron du tour pour rafler son vote !"
        )

        val steps2 = mutableListOf(
            RulesStepItem(
                badge = "ANONYMAT",
                title = "Révélation dramatique sur la TV",
                body = "Toutes les cartes s'affichent sans nom d'auteur : le Patron lit chaque combinaison à voix haute.",
                accentHex = "#F6DC86"
            ),
            RulesStepItem(
                badge = "VERDICT",
                title = "Le Patron clique sur sa préférée",
                body = "Le gagnant de la manche est révélé avec +1 point et chacun repioche pour rester à main pleine.",
                accentHex = "#22C55E"
            )
        )
        if (cfg.sgFreeCard) {
            steps2.add(
                RulesStepItem(
                    badge = "CARTE LIBRE (1×)",
                    title = "Écris ta propre punchline !",
                    body = "Option activée : une seule fois dans toute la partie, utilise « Carte Libre » pour rédiger ta propre réponse sur mesure.",
                    accentHex = "#C084FC"
                )
            )
        } else {
            steps2.add(
                RulesStepItem(
                    badge = "CARTES OFFICIELLES",
                    title = "Jeu 100 % cartes du paquet",
                    body = "La Carte Libre est désactivée : joue uniquement avec les cartes blanches distribuées.",
                    accentHex = "#94A3B8"
                )
            )
        }

        val page2 = RulesPagePayload(
            pageTitle = "BLUFF & PUNCHLINES",
            kicker = "RÈGLES • PAGE 2/2",
            headline = if (cfg.sgFreeCard) "VOTE ANONYME & CARTE LIBRE" else "RÉVÉLATION ANONYME & VERDICT",
            summary = if (cfg.sgFreeCard) {
                "Personne ne sait qui a posé quoi avant le verdict du Patron. Utilise ta Carte Blanche Libre au bon moment pour arracher la victoire !"
            } else {
                "Personne ne sait qui a posé quoi avant le verdict du Patron. Combine les meilleures cartes blanches du paquet pour marquer !"
            },
            steps = steps2,
            assets = listOf(
                RulesVisualAsset("tv/tex/cover_sans_gene.jpg", "BLUFF ANONYME", "Aucune signature avant le verdict", "#FFF8EB", "wide_art"),
                RulesVisualAsset(
                    "tv/tex/rules_sg_couronne.jpg",
                    if (cfg.sgFreeCard) "CARTE LIBRE (1×)" else "OBJECTIF ${cfg.sgTargetScore} PTS",
                    if (cfg.sgFreeCard) "Écris ta propre réplique !" else "Premier à ${cfg.sgTargetScore} points gagne",
                    "#D4AF37",
                    "square_art"
                )
            ),
            footerTip = if (cfg.sgFreeCard) "Réserve ta Carte Libre pour une manche décisive ou une private joke !" else "Garde toujours en tête la personnalité du Patron en cours."
        )

        return RulesBundlePayload(
            gameId = "sans_gene",
            gameTitle = "SANS GÊNE",
            accentHex = "#F6DC86",
            themeStyle = "sansgene",
            pages = listOf(page1, page2)
        )
    }

    private fun buildSoifDePouvoir(cfg: RulesConfigSnapshot): RulesBundlePayload {
        val isTurbo = cfg.soifMode == "turbo"
        val modeLabel = when (cfg.soifMode) {
            "turbo" -> "Mode Turbo (Dé de Rapidité actif !)"
            "vip_rush" -> "Mode VIP Rush (20 minutes)"
            else -> "Mode Classique (2 dés blancs)"
        }

        val page1 = RulesPagePayload(
            pageTitle = "BUT & PLATEAU",
            kicker = "RÈGLES • PAGE 1/2",
            headline = "BÂTIS TON EMPIRE ET RUINE TES RIVAUX\u00A0!",
            summary = "$modeLabel. Parcours le plateau, achète les quartiers festifs, encaisse les loyers et deviens le joueur le plus riche avant la fin !",
            steps = listOf(
                RulesStepItem(
                    badge = "ACHETER",
                    title = "Acquiers rues, bars & lieux VIP",
                    body = "Tombe sur une case libre pour l'acheter, sinon elle part aussitôt aux Enchères Éclair !",
                    accentHex = "#E5B84B"
                ),
                RulesStepItem(
                    badge = "CONSTRUIRE",
                    title = "Comptoirs et QG VIP",
                    body = "Possède tout un quartier de la même couleur pour ajouter des Comptoirs puis un QG et multiplier les loyers !",
                    accentHex = "#38BDF8"
                ),
                RulesStepItem(
                    badge = "SURVIVRE",
                    title = "Hypothèque ou négocie",
                    body = "En cas de coup dur, hypothèque un bien ou propose un échange depuis ton téléphone pour éviter la faillite.",
                    accentHex = "#22C55E"
                )
            ),
            assets = listOf(
                RulesVisualAsset("tv/soif_de_pouvoir/board_vue_du_ciel.webp", "PLATEAU DE JEU", "Quartiers & cases spéciales", "#E5B84B", "board"),
                RulesVisualAsset("tv/soif_de_pouvoir/billets/500 euros.png", "LIQUIDITÉS", "Capital de départ & loyers", "#22C55E", "coin"),
                RulesVisualAsset("tv/soif_de_pouvoir/etoile.png", "COMPTOIRS", "Augmentent le loyer", "#38BDF8", "token"),
                RulesVisualAsset("tv/soif_de_pouvoir/couronne.png", "QG VIP", "Loyer maximum du quartier", "#FACC15", "token")
            ),
            footerTip = "Consulte « MES BIENS » et « ÉCHANGER » en bas de ton téléphone à tout moment."
        )

        val steps2 = mutableListOf(
            RulesStepItem(
                badge = "DÉS BLANCS",
                title = "Doubles = rejoue (3× = Cellule !)",
                body = "Un double te fait rejouer aussitôt, mais 3 doubles d'affilée t'envoient en Cellule de Dégrisement.",
                accentHex = "#F8FAFC"
            )
        )
        val diceAssets = mutableListOf(
            RulesVisualAsset("tv/soif_de_pouvoir/dice/white_3.webp", "DÉ BLANC", "Avance sur le plateau", "#E2E8F0", "die"),
            RulesVisualAsset("tv/soif_de_pouvoir/dice/white_1.webp", "DOUBLES", "Tu rejoues juste après\u00A0!", "#FACC15", "double_die", secondaryPath = "tv/soif_de_pouvoir/dice/white_1.webp")
        )
        if (isTurbo) {
            steps2.add(
                RulesStepItem(
                    badge = "DÉ ROUGE RAPIDITÉ",
                    title = "1/2/3, BUS ou ÉCLAIR dès ton 2e tour !",
                    body = "Chiffres 1-3 : avance plus vite. BUS : choisis d'utiliser un seul dé ou leur somme. ÉCLAIR : envole-toi directement sur la case de ton choix !",
                    accentHex = "#FF4D6D"
                )
            )
            diceAssets.add(
                RulesVisualAsset("tv/soif_de_pouvoir/dice/speed_eclair.webp", "DÉ ÉCLAIR", "Va sur la case de ton choix", "#FF4D6D", "die")
            )
            diceAssets.add(
                RulesVisualAsset("tv/soif_de_pouvoir/dice/speed_bus.webp", "DÉ BUS", "Choisis ton total sur le téléphone", "#FF9F1C", "die")
            )
        } else {
            steps2.add(
                RulesStepItem(
                    badge = "ENCHÈRES ÉCLAIR",
                    title = "20 secondes pour surenchérir",
                    body = "Si tu refuses d'acheter une case libre, tous les joueurs peuvent enchérir en direct depuis leur téléphone !",
                    accentHex = "#FACC15"
                )
            )
        }
        steps2.add(
            RulesStepItem(
                badge = "FIN DE PARTIE",
                title = "Dernier en jeu ou plus gros patrimoine",
                body = "À la fin du chrono ou si tous les autres font faillite, le joueur au patrimoine total le plus élevé gagne !",
                accentHex = "#E5B84B"
            )
        )

        val page2 = RulesPagePayload(
            pageTitle = if (isTurbo) "DÉS & MODE TURBO" else "DÉS & ENCHÈRES",
            kicker = "RÈGLES • PAGE 2/2",
            headline = if (isTurbo) "LES 2 DÉS BLANCS + LE DÉ DE RAPIDITÉ ROUGE" else "LANCER DE DÉS, ENCHÈRES & ÉCHANGES",
            summary = if (isTurbo) {
                "Après ton premier tour complet du plateau, le Dé de Rapidité rouge du mode Turbo se débloque à chacun de tes lancers !"
            } else {
                "Enchaîne les doubles, profite des enchères éclair quand un rival hésite et négocie tes échanges stratégiques."
            },
            steps = steps2,
            assets = diceAssets,
            footerTip = if (isTurbo) "Éclair ou Bus : choisis ta case directement sur ton téléphone\u00A0!" else "Ne laisse pas une rue clé partir pour 10\u00A0€ aux enchères\u00A0!"
        )

        return RulesBundlePayload(
            gameId = "soif_de_pouvoir",
            gameTitle = "SOIF DE POUVOIR",
            accentHex = "#E5B84B",
            themeStyle = "soif",
            pages = listOf(page1, page2)
        )
    }

    private fun buildBlindTest(cfg: RulesConfigSnapshot): RulesBundlePayload {
        val modeDesc = when (cfg.btMode) {
            "qcm" -> "Mode QCM : 4 propositions affichées sur chaque téléphone, plus vite tu réponds plus tu gagnes !"
            "typing" -> "Mode Clavier : tape le titre ou l'artiste exact sur ton téléphone pour marquer."
            "buzzer" -> "Mode Buzzer : l'Arbitre tourne à tour de rôle entre tous les joueurs, les autres buzzent et répondent à l'oral !"
            else -> "Mode Mixte : alterne QCM, Clavier et manches Buzzer (où le rôle d'Arbitre tourne entre tous les joueurs) !"
        }
        val aperoStep = if (cfg.btAperoMode) {
            RulesStepItem(
                badge = "MODE APÉRO",
                title = "Gages pour les derniers",
                body = "En fin de partie (10 à 30 manches au choix), le bas du classement hérite d'un gage Apéro !",
                accentHex = "#FF2E93"
            )
        } else {
            RulesStepItem(
                badge = "PODIUM",
                title = "Feu d'artifice final",
                body = "Jusqu'à +1 000 pts selon ta rapidité, plus bonus de premier (+150/+300) et de série !",
                accentHex = "#FFD600"
            )
        }

        val page = RulesPagePayload(
            pageTitle = "BUT & MODES DE JEU",
            kicker = "RÈGLES • GUIDE COMPLET",
            headline = "ÉCOUTE L'EXTRAIT ET SOIS LE PLUS RAPIDE\u00A0!",
            summary = "Reconnais le titre ou l'artiste avant la fin du chrono. L'hôte choisit d'abord la playlist et le format juste avant que la musique ne démarre.",
            steps = listOf(
                RulesStepItem(
                    badge = "FORMAT ACTUEL",
                    title = "QCM, Clavier ou Buzzer",
                    body = modeDesc,
                    accentHex = "#00E5FF"
                ),
                RulesStepItem(
                    badge = "RAPIDITÉ",
                    title = "Bonus de vitesse",
                    body = "Plus tu réponds tôt pendant l'extrait audio, plus ton score grimpe !",
                    accentHex = "#FF2E93"
                ),
                aperoStep
            ),
            assets = listOf(
                RulesVisualAsset("tv/tex/blindtest_vinyl.jpg", "PLAYLIST LIVE", "Extraits audio synchronisés TV", "#FF2E93", "vinyl"),
                RulesVisualAsset("tv/tex/rules_bt_buzzer.jpg", "ARBITRE TOURNANT", "Arbitre différent par manche", "#00E5FF", "vinyl")
            ),
            footerTip = "L'hôte peut aussi changer le thème, la difficulté ou la durée juste après cet écran !"
        )

        return RulesBundlePayload(
            gameId = "blindtest",
            gameTitle = "BLIND TEST",
            accentHex = "#FF2E93",
            themeStyle = "blindtest",
            pages = listOf(page)
        )
    }

    private fun buildDrunkopoly(cfg: RulesConfigSnapshot): RulesBundlePayload {
        val step3 = if (cfg.drunkAlcootest) {
            RulesStepItem(
                badge = "ALCOOTEST ACTIF",
                title = "Équilibrage automatique",
                body = "Ton taux grimpe à chaque gorgée. Si ton alcoolémie dépasse les autres, les gros verres rapprochés sont réduits de moitié !",
                accentHex = "#22C55E"
            )
        } else {
            RulesStepItem(
                badge = "CARTES & GAGES",
                title = "52 cases & jeu de 32 cartes",
                body = "Suis les plaques du plateau (Cœur, Pique, Carreau, Trèfle), valide sur ton téléphone et passe au joueur suivant !",
                accentHex = "#E5B84B"
            )
        }

        val page = RulesPagePayload(
            pageTitle = "BUT DU JEU",
            kicker = "RÈGLES • GUIDE COMPLET",
            headline = "LANCE LE DÉ, AFFRONTE LES CASES & SURVIS À LA SOIRÉE\u00A0!",
            summary = if (cfg.drunkAlcootest) {
                "Black Edition avec Alcootest actif : le jeu surveille l'écart de gorgées pour garder l'ambiance équitable toute la nuit !"
            } else {
                "Black Edition : à ton tour, appuie sur le Dé 3D de ton téléphone, avance sur le plateau et applique l'effet de la case ou de la carte tirée."
            },
            steps = listOf(
                RulesStepItem(
                    badge = "LANCER 3D",
                    title = "Touche le dé sur ton téléphone",
                    body = "Ton pion avance case par case sur le plateau 4K puis déclenche l'événement de la case.",
                    accentHex = "#FFD54F"
                ),
                RulesStepItem(
                    badge = "VALIDATIONS",
                    title = "Valide chaque action pour avancer",
                    body = "Dès que la gorgée ou le défi est effectué, les joueurs concernés valident sur leur écran.",
                    accentHex = "#38BDF8"
                ),
                step3
            ),
            assets = listOf(
                RulesVisualAsset("tv/tex/sign_drunkopoly.jpg", "BLACK EDITION", "52 cases & 32 cartes illustrées", "#D4AF37", "wide_art"),
                RulesVisualAsset("tv/tex/die_3d_6.png", "DÉ 3D", "Touche le dé à ton tour", "#FACC15", "die")
            ),
            footerTip = "Toujours jouer avec modération — une gorgée d'eau compte aussi !"
        )

        return RulesBundlePayload(
            gameId = "drunkopoly",
            gameTitle = "DRUNKOPOLY",
            accentHex = "#D4AF37",
            themeStyle = "drunkopoly",
            pages = listOf(page)
        )
    }

    private fun buildPicasso(cfg: RulesConfigSnapshot): RulesBundlePayload {
        val isClassic = cfg.picassoDifficulty.equals("classique", ignoreCase = true)
        val diffFr = when (cfg.picassoDifficulty.lowercase()) {
            "facile" -> "Facile"
            "moyen" -> "Moyen"
            "difficile" -> "Difficile"
            else -> "Classique (Libre)"
        }
        val page1 = RulesPagePayload(
            pageTitle = "BUT & CHAÎNE DU DESSIN",
            kicker = "RÈGLES • PAGE 1/2",
            headline = "DESSINE, FAIS DEVINER & ADMIRE LES DÉRAPAGES\u00A0!",
            summary = if (isClassic) {
                "En mode $diffFr, tu inventes une phrase de départ, puis chaque carnet tourne entre les joueurs entre dessin au doigt et devinette !"
            } else {
                "En mode $diffFr, chaque joueur reçoit une idée secrète et la dessine au doigt en ${cfg.picassoDrawSeconds}s avant de passer le relais !"
            },
            steps = listOf(
                RulesStepItem(
                    badge = if (isClassic) "1. IDÉE LIBRE" else "1. THÈME $diffFr".uppercase(),
                    title = if (isClassic) "Invente ta phrase de départ" else "Reçois ton idée secrète",
                    body = if (isClassic) {
                        "Écris une scène drôle ou pioche une idée au hasard sur ton téléphone pour lancer ton carnet."
                    } else {
                        "Pas besoin d'inventer : une expression de niveau $diffFr t'est attribuée automatiquement au départ."
                    },
                    accentHex = "#38BDF8"
                ),
                RulesStepItem(
                    badge = "2. AU DOIGT",
                    title = "Dessine avant le buzzer (${cfg.picassoDrawSeconds}s)",
                    body = "Utilise les couleurs, tailles de pinceau et gomme sur ton écran. Envoi automatique à 0s !",
                    accentHex = "#EC4899"
                ),
                RulesStepItem(
                    badge = "3. RELAIS",
                    title = "Alterne dessin et devinette",
                    body = "Le joueur suivant devine ton dessin, puis le suivant dessine sa phrase… jusqu'au bouquet final sur la TV !",
                    accentHex = "#FACC15"
                )
            ),
            assets = listOf(
                RulesVisualAsset("tv/tex/cover_picasso.jpg", "PICASSO DE WISH", "Mode $diffFr • ${cfg.picassoDrawSeconds}s", "#38BDF8", "wide_art"),
                RulesVisualAsset("tv/tex/rules_picasso_sketch.jpg", "ATELIER DU SOIR", "Dessins & devinettes en chaîne", "#EC4899", "square_art")
            ),
            footerTip = if (isClassic) "Astuce : reste concis dans ta phrase pour laisser une vraie chance au dessinateur !" else "Pas besoin de savoir dessiner : les pires œuvres font souvent les meilleurs fous rires !"
        )

        val page2 = RulesPagePayload(
            pageTitle = "RÉVÉLATION & VOTES",
            kicker = "RÈGLES • PAGE 2/2",
            headline = "DÉCOUVREZ CHAQUE CARNET & VOTEZ COUP DE CŒUR\u00A0!",
            summary = "À la fin des relais, toute la bande découvre les chaînes étape par étape sur la TV et attribue les points bonus.",
            steps = listOf(
                RulesStepItem(
                    badge = "+1 PT / ÉTAPE",
                    title = "Points de participation",
                    body = "Chaque dessin ou devinette rendu dans les temps rapporte automatiquement +1 point.",
                    accentHex = "#22C55E"
                ),
                RulesStepItem(
                    badge = "COUP DE CŒUR",
                    title = "Vote sur chaque chaîne",
                    body = "Sur ton téléphone, vote pour le dessin ou la réplique la plus mythique de la chaîne (+1 point par vote).",
                    accentHex = "#FACC15"
                ),
                RulesStepItem(
                    badge = "PODIUM",
                    title = "Contrôles hôte à la TV",
                    body = "L'hôte peut laisser défiler en automatique ou passer manuellement à l'étape/chaîne suivante jusqu'au palmarès.",
                    accentHex = "#EC4899"
                )
            ),
            assets = listOf(
                RulesVisualAsset("tv/tex/picasso_podium_bg.jpg", "PODIUM & COUPS DE CŒUR", "De l'idée au chef-d'œuvre final", "#FACC15", "wide_art")
            ),
            footerTip = "Les 10 dernières secondes déclenchent le buzzer urgent : surveille le chrono !"
        )

        return RulesBundlePayload(
            gameId = "picasso",
            gameTitle = "PICASSO DE WISH",
            accentHex = "#38BDF8",
            themeStyle = "picasso",
            pages = listOf(page1, page2)
        )
    }

    private fun buildDixCord(cfg: RulesConfigSnapshot): RulesBundlePayload {
        val timerLabel = if (cfg.dixCordWriteSeconds > 0) "${cfg.dixCordWriteSeconds}s pour répondre" else "temps libre"
        val page1 = RulesPagePayload(
            pageTitle = "BUT & NUMÉRO SECRET",
            kicker = "RÈGLES • PAGE 1/2",
            headline = "INVENTE UNE RÉPONSE À LA HAUTEUR DE TON CHIFFRE\u00A0!",
            summary = "Jeu coopératif de 3 à 11 joueurs en ${cfg.dixCordRounds} manches : un joueur est Cap'Ten et jusqu'à 10 joueurs reçoivent chacun un numéro secret unique de 1 à 10.",
            steps = listOf(
                RulesStepItem(
                    badge = "1. CAP'TEN",
                    title = "Un capitaine différent par manche",
                    body = "Le Cap'Ten ne reçoit pas de numéro : c'est lui qui devra classer vos réponses sur le plateau TV.",
                    accentHex = "#FACC15"
                ),
                RulesStepItem(
                    badge = "2. CHIFFRE 1 → 10",
                    title = "Observe ton numéro secret",
                    body = "1 correspond au minimum (PIRE / DOUX) et 10 au maximum (TOP / EXTRÊME). Ne le montre à personne !",
                    accentHex = "#38BDF8"
                ),
                RulesStepItem(
                    badge = "3. RÉPONSE",
                    title = "Dose ton intensité ($timerLabel)",
                    body = "Écris sur ton téléphone une réponse qui colle pile à ton chiffre par rapport au thème affiché.",
                    accentHex = "#FF2E6E"
                )
            ),
            assets = listOf(
                RulesVisualAsset("tv/tex/rules_dixcord_capten.jpg", "CAP'TEN & CARTES", "${cfg.dixCordRounds} manches • $timerLabel", "#38BDF8", "square_art"),
                RulesVisualAsset("tv/tex/rules_dixcord_secret.jpg", "NUMÉRO SECRET 1 À 10", "Unique jusqu'à 10 joueurs", "#FACC15", "square_art")
            ),
            footerTip = "Astuce : même avec un 4 ou un 6, donne un repère clair pour aider le Cap'Ten à te situer !"
        )

        val page2 = RulesPagePayload(
            pageTitle = "RÉVÉLATION DU CAP'TEN",
            kicker = "RÈGLES • PAGE 2/2",
            headline = "RETOURNEZ LES CARTES DU PLUS PETIT AU PLUS GRAND\u00A0!",
            summary = "Toutes les réponses s'affichent sans chiffre sur la TV. Débattez ensemble pendant que le Cap'Ten tente de les révéler dans l'ordre croissant.",
            steps = listOf(
                RulesStepItem(
                    badge = "ORDRE CROISSANT",
                    title = "Toujours plus grand que le précédent",
                    body = "Chaque carte réussie rapporte +15 PTS à l'équipe (+3 PTS au joueur et +2 PTS au Cap'Ten) !",
                    accentHex = "#22C55E"
                ),
                RulesStepItem(
                    badge = "${cfg.dixCordLives} VIES",
                    title = "Attention aux retours en arrière",
                    body = "Si la carte révélée est inférieure au chiffre précédent, l'équipe perd 1 cœur. À 0 vie, la manche s'arrête !",
                    accentHex = "#EF4444"
                ),
                RulesStepItem(
                    badge = "GRAND CHELEM",
                    title = "Zéro erreur = manche à 100 PTS",
                    body = "Bouclez toute la rangée sans aucune erreur pour hisser le score de la manche à 100 PTS (+3 PTS perso bonus chacun) !",
                    accentHex = "#FACC15"
                )
            ),
            assets = listOf(
                RulesVisualAsset("tv/tex/rules_dixcord_stage.jpg", "ORDRE CROISSANT & GRAND CHELEM", "${cfg.dixCordLives} vies • 0 erreur = manche à 100 PTS", "#22C55E", "wide_art")
            ),
            footerTip = "Astuce : le Cap'Ten peut cibler une carte sur son téléphone pour la faire briller sur la TV avant de la révéler."
        )

        return RulesBundlePayload(
            gameId = "dix_cord",
            gameTitle = "DIX-CORD",
            accentHex = "#FACC15",
            themeStyle = "dix_cord",
            pages = listOf(page1, page2)
        )
    }

    private fun buildBancal(cfg: RulesConfigSnapshot): RulesBundlePayload {
        val modeFr = if (cfg.bancalMode == "survival") "Survie (dernier debout)" else "Course aux 30 mètres"
        val diffFr = if (cfg.bancalDifficulty == "unstable") "Instable" else "Normale"
        val roundsFr = "${cfg.bancalRounds} ${if (cfg.bancalRounds > 1) "manches" else "manche"}"
        val atkSummary = if (cfg.bancalAttacks) {
            "Attaques activées : sélectionne une attaque et touche directement le leader ou un rival dans la fenêtre d'attaques rapides\u00A0!"
        } else {
            "Attaques désactivées pour cette partie : focus 100 % construction ! (Tu peux les activer au salon pour débloquer Vent, Glissade et Poids Lourd.)"
        }
        val page1 = RulesPagePayload(
            pageTitle = "CONSTRUIRE & GRIMPER",
            kicker = "RÈGLES • PAGE 1/2",
            headline = "BÂTIS TA TOUR EN BRIC & BROC SANS TOUT FAIRE TOMBER\u00A0!",
            summary = "Affrontement en temps réel de 2 à 8 joueurs sur $roundsFr ($modeFr • Difficulté $diffFr). Chacun empile ses blocs sur son téléphone pendant que la TV affiche toutes les tours en direct.",
            steps = listOf(
                RulesStepItem(
                    badge = "1. GLISSER",
                    title = "Place chaque bloc au doigt",
                    body = "Fais glisser ton doigt sur la zone de jeu (ou utilise les flèches) pour aligner la pièce qui descend de la grue.",
                    accentHex = "#38BDF8"
                ),
                RulesStepItem(
                    badge = "2. PIVOTER",
                    title = "Touche pour tourner, chute rapide pour poser",
                    body = "Tapote l'écran ou PIVOTER pour orienter les 7 formes classiques, puis appuie sur CHUTE RAPIDE pour foncer.",
                    accentHex = "#FACC15"
                ),
                RulesStepItem(
                    badge = "3. SURVIE",
                    title = "Évite de perdre des blocs dans le vide",
                    body = "Tu disposes de 3 cœurs : chaque pièce qui tombe hors du socle en pierre t'en coûte 1. À 0 cœur, ta tour s'effondre pour cette manche !",
                    accentHex = "#EF4444"
                )
            ),
            assets = listOf(
                RulesVisualAsset("tv/tex/rules_bancal_build.jpg", "EMPILER & ÉQUILIBRER", modeFr, "#F59E0B", "wide_art")
            ),
            footerTip = "Astuce : élargis la base de ta tour sur la plateforme en pierre avant de monter vers les 30m !"
        )

        val page2 = RulesPagePayload(
            pageTitle = "ATTAQUES RAPIDES",
            kicker = "RÈGLES • PAGE 2/2",
            headline = "SABOTE TES ADVERSAIRES EN UN GESTE\u00A0!",
            summary = atkSummary,
            steps = listOf(
                RulesStepItem(
                    badge = "VENT",
                    title = "Rafales latérales sur la tour",
                    body = "Un moulin souffle violemment sur la tour ciblée et fait tanguer les blocs en équilibre.",
                    accentHex = "#FB923C"
                ),
                RulesStepItem(
                    badge = "GLISSADE",
                    title = "Blocs verglacés ultra glissants",
                    body = "Les prochains blocs de la cible deviennent bleu glace avec une adhérence quasi nulle.",
                    accentHex = "#38BDF8"
                ),
                RulesStepItem(
                    badge = "POIDS LOURD",
                    title = "Bloc de fonte masse ×3",
                    body = "Envoie un bloc de fonte trois fois plus lourd qui écrase et fait trembler la tour ennemie à l'impact !",
                    accentHex = "#94A3B8"
                )
            ),
            assets = listOf(
                RulesVisualAsset("tv/tex/rules_bancal_attacks.jpg", "VENT • GLISSADE • POIDS LOURD", "$roundsFr • 100 pts au 1er", "#FACC15", "wide_art")
            ),
            footerTip = "Dès qu'un joueur atteint 22m ou qu'il reste moins de 20s, la musique passe en mode Panique !"
        )

        return RulesBundlePayload(
            gameId = "bancal",
            gameTitle = "BANCAL !",
            accentHex = "#F59E0B",
            themeStyle = "bancal",
            pages = listOf(page1, page2)
        )
    }
}
