# Suivi des Retours Soirée — Apéro Club (`v0.1.1` → `v0.1.2`)

> **Statut :** Correctifs déterministes appliqués, vérifiés par **23/23 tests unitaires Kotlin (`testDebugUnitTest`)**, contrôle syntaxique JS (`node --check`), build release signé **`v0.1.2` (`versionCode = 12`)**, et publiés sur GitHub Releases (`PureTV/AperoClub`, tag `v0.1.2`).  
> **Important QA :** Aucune exécution en direct sur la Nvidia Shield TV ni capture visuelle / multi-téléphones n'a été effectuée sur ce build `v0.1.2` (les refontes UI nécessitant la Shield TV ont été volontairement laissées de côté).

---

## A. Corrections réalisées & compilées (`v0.1.2`)

### 1. Salons, Hôte, Reconnexion, Cache & Sortie TV
- **Synchronisation hôte sur tous les moteurs :**
  - `PartyServer.kt` : ajout de `syncHostAcrossEngines(hostId)` appelé lors des reconnexions/reprises/déconnexions (`handleJoin`, `handleReclaim`, `handleDisconnect`) pour `drunkopoly`, `solo`, `undercover`, `blindtest` (et exposition côté `SoloEngine.kt`, `UndercoverEngine.kt`, `BlindTestEngine.kt` via `syncHost`).
  - Vérification stricte de `isHost(boundPlayerId ?: msg.playerId)` sur `select_game` et `start_game`.
- **Sortie vers le Salon depuis TV & Mobile :**
  - `MainActivity.kt` : gestion du bouton Retour télécommande (`BackHandler`) en phase `AppPhase.IN_GAME` avec boîte de dialogue de confirmation `"Quitter la partie ?"` -> `"Retour au Salon"` (`partyServer.returnToLobbyFromTv()`).
  - `PartyServer.kt` : ajout de `returnToLobbyFromTv()`.
  - `web/views/drunkopoly.html` & `web/js/drunkopoly.js` : ajout du bouton `#be-btn-round-end-lobby` (`RETOUR AU SALON`) sur l'écran `ROUND_END`, et remplacement de `window.confirm(...)` par une confirmation inline en 2 appuis sur `#be-btn-quit` et `#be-btn-skip-turn`.
  - `web/views/soif.html` & `web/app.js` : ajout d'un bouton de sortie hôte `#btn-soif-return-lobby` (confirmation en 2 appuis) et restriction du bouton `RETOUR AU LOBBY` de `GAME_OVER` à l'hôte (`window.isHost`).
- **Persistance client, reconnect & erreurs explicites :**
  - `PartyServer.kt` (`serveAsset`) : ajout de `Cache-Control: no-store, must-revalidate` sur les assets HTTP web.
  - `PartyServer.kt` : remplissage explicite du champ `error` lors des refus d'entrée (`IN_GAME` sans reclaim, salon plein) au lieu de `error = null`.
  - `web/app.js` : persistance de `partytv_color`, `partytv_avatar` et `partytv_selfie` dans `localStorage` avec renvoi au `ws.onopen` et `visibilitychange` ; blocage de l'ouverture d'un second WebSocket tant que l'état est `CONNECTING` ; affichage de `#join-error-banner` sur `#screen-join` quand `data.error` est présent ; exposition de `window.isHost = me.isHost`.
- **Feux d'artifice de victoire :**
  - Création de `PartyFireworksOverlay.kt` (branchement dans `MainActivity.kt` sur `GAME_OVER` et `DrunkopolyPhase.ROUND_END`).

### 2. Blind Test
- **Rotation de l'arbitre sur les manches Buzzer (`BlindTestModels.kt`, `BlindTestEngine.kt`, `web/js/blindtest.js`) :**
  - Ajout de `arbitratorId`, `arbitratorName`, `myIsArbitrator` dans l'état envoyé aux joueurs.
  - Rotation ronde par ronde (`humans[buzzerRoundCounter % humans.size]`) entre joueurs humains dès qu'il y a au moins 2 humains (repli sur l'hôte si < 2 humains).
  - L'arbitre est exclu du buzz et des lockouts, reçoit `myHostAnswerHint` et valide via `validate_yes` / `validate_no`.
  - Côté mobile (`web/js/blindtest.js`), le buzzer est désactivé pour `st.myIsArbitrator` avec `"C'est à toi d'arbitrer cette manche !"` et la barre d'arbitrage (`#bt-m-host-bar` / `#bt-m-host-answer` / `#bt-m-host-buzz-btns`) suit `st.myIsArbitrator`.
- **Tolérance feats & titres (`BlindTestMatcher.kt`) :**
  - Nettoyage des `feat.` / `ft.` / `featuring` hors parenthèses et des mentions de remaster dans `cleanTrackTitle`.
  - Découpage multi-artistes sur `,`, `/`, `&`, `+`, `;`, `feat`, `ft`, `featuring`, `with`, `avec`, `et`, `vs`, `x`, `and` avant suppression globale de ponctuation, et suppression des articles initiaux par segment.
  - Extraction des artistes en featuring depuis `targetTitle` lorsque `target == ARTIST` ou `EITHER`.

### 3. Drunkopoly
- **Mode Alcootest pré-partie (`Models.kt`, `PartyServer.kt`, `web/views/lobby.html`, `web/js/app.js`, `DrunkopolyEngine.kt`) :**
  - Ajout du réglage `drunkAlcootest` (`#drunk-config-box` / `#drunk-toggle-alcootest` -> message WS `drunk_config` -> `drunkopolyEngine.startGame(..., alcootestMode)`).
  - Suivi de `recentDrinks`, `lastFullGlassTurn`, `bacLevel` par joueur et de `turnCounter` global sur les 3 chemins de boisson (`handleValidation`, `DRINK_AND_ADVANCE`, `slave_punish`).
  - Sur `TileType.DRINK_SELF` avec pénalité `>= 5` (verre entier = 8 gorgées), réduction de moitié (`8 -> 4`) en cas de verre entier récent / alcoolémie élevée relative.

### 4. Solo
- **Sens horaire visuel sur TV (`SoloTvScreen.kt`) :**
  - Inversion de l'ordre d'affichage de la rangée du bas (`players.drop(half).reversed()`) afin que l'ordre `0 -> 1 -> ... -> n-1 -> 0` tourne visuellement dans le sens des aiguilles d'une montre autour du tapis TV.
- **Pioche d'une carte jouable (`SoloEngine.kt`, `web/views/solo.html`, `web/app.js`) :**
  - Ajout de la phase `SoloPhase.DRAWN_DECISION`, `drawnCardId` et de l'action `"pass_after_draw"`.
  - Lors d'une pioche simple (`wasSingleDraw`) d'une carte jouable (`isCardPlayable(dCard)`), le joueur conserve la main en `DRAWN_DECISION` pour soit jouer la carte, soit appuyer sur `#btn-solo-pass` (`PASSER MON TOUR`).

### 5. Undercover
- **Lisibilité des indices sur TV (`UndercoverTvScreen.kt`) :**
  - Contraste renforcé des badges d'indices dans `AgentDossierCard` : texte brun foncé `Color(0xFF1E140B)` sur fond parchemin `Color(0xCCEAD5A7)` avec bordure `0x885C4326` (au lieu du blanc cassé peu lisible).
- **Badge de victoire (`UndercoverTvScreen.kt`) :**
  - Détourage circulaire (`CircleShape` + bordure dorée) sur `uc_badge_*.png` dans `UndercoverGameOverOverlay` pour supprimer les bords noirs carrés visibles.
- **Mots hors-sujet dans `"pack": "pop"` (`undercover_words.json`) :**
  - Remplacement de 10 paires hors-thème Pop Culture (`pop_228`, `229`, `235`, `252`, `253`, `254`, `255`, `263`, `268`, `269`) par des paires dédiées Pop Culture. *(Note : le comportement du sélecteur multi-thèmes du lobby reste à vérifier — voir section C.)*

### 6. Poker
- **Fin de manche ~10 s & choix Show/Muck (`PokerEngine.kt`, `web/views/poker.html`, `web/app.js`) :**
  - Passage du délai `scheduleNextHand()` à `10_000L` (`10 s`) avec `turnDeadline` et compte à rebours affiché dans `FIN DE LA MAIN`.
  - Ajout de `revealedByChoice` et des actions `"show_cards"` / `"muck_cards"` en `SHOWDOWN`, avec panneau `#pk-showdown-box` (`MONTRER` / `CACHER`) sur mobile.
- **Mode spectateur pour éliminés (`PokerEngine.kt`, `web/app.js`) :**
  - Exposition des `revealedCards` aux joueurs éliminés (`me.stack <= 0 && me.folded`) dans `getStateFor`, et affichage dans `#pk-opponents-strip`.
- **Correction jeton `500` sur TV (`PokerTvScreen.kt`) :**
  - Correction de l'ordre des conditions dans `chipAsset` (`>= 500` testé avant `>= 100`).

### 7. Soif de Pouvoir *(hors refonte UI & hors réglage final pions)*
- **Concurrence achats & enchères (`SoifDePouvoirEngine.kt`, `web/app.js`) :**
  - Ajout de `@Synchronized` sur `rollDiceWithValues`, `chooseBusMove`, `chooseTripleTile`, `payBail`, `buyProperty`, `declineProperty`, `placeBid` ainsi que verrouillage des ticks dans `auctionJob`.
  - Désactivation immédiate (`this.disabled = true`) du bouton `ACHETER` au tap côté mobile.
- **Visibilité des dés dès le lancer (`tv/soif_de_pouvoir.js`, `web/views/soif.html`, `web/app.js`) :**
  - Correction du déclenchement d'animation dès le tour 1 (`prevDiceKey`) et maintien du plateau de dés TV visible pendant `1800 ms` avant le fondu de `applyZoom()`.
  - Ajout de `#soif-dice-pill` sur l'écran mobile pour voir le résultat des dés dès le lancer.
- **Stabilité des formulaires Échanges / Enchères / Triple & BUG JS (`web/app.js`) :**
  - Comparaison par empreinte (`_soifActionSig`, `_soifAucKey`, `_soifInboxSig`, `_soifPropsSig`) pour ne plus écraser les `<select>` / `<input>` toutes les 1,5 s.
  - Correction de `toggleSoifSubpanel` (appel à `handleSoifState` au lieu des symboles inexistants `updateSoifPhone`/`lastSoifState`).
  - Filtrage de `#soif-trade-req` selon les propriétés réellement possédées par `#soif-trade-target`.

- **Pioche Chance & Soirée en cycle continu (`SoifDePouvoirEngine.kt`) :**
  - Remplacement de `deck.random()` par deux paquets mélangés en début de partie (`chanceDeck` / `soireeDeck`) : chaque carte est piochée en haut (`removeAt(0)`) puis replacée en dessous (`add(drawn)`). *(Modifié localement après l'envoi initial de `v0.1.2` sur GitHub — à inclure au prochain build release.)*

### 8. Vérifications locales exécutées
- **Tests unitaires Gradle (`.\gradlew.bat testDebugUnitTest`) :** **27 tests exécutés, 0 échec, 0 erreur, 0 ignoré** :
  - `CasseRoyalEngineTest` (1), `UpdateManagerTest` (3), `DrunkopolyEngineTest` (4), `BlindTestMatcherTest` (4), `SansGeneEngineTest` (3), `SoifDePouvoirEngineTest` (7), `PokerEngineTest` (2), `SoloEngineTest` (2), `UndercoverEngineTest` (1).
- **Syntaxe JavaScript (`node --check`) :** OK sans erreur sur `web/app.js`, `web/js/app.js`, `web/js/drunkopoly.js`, `web/js/blindtest.js`, `tv/soif_de_pouvoir.js`.
- **Build & GitHub Releases :** `.\gradlew.bat assembleRelease` réussi sur le lot précédent (`AperoClub.apk`, `247 779 282` octets, `versionName = "0.1.2"`, `versionCode = 12`), publié en release `latest` sous le tag `v0.1.2` sur `PureTV/AperoClub` et vérifié anonymement (`HTTP 302 -> HTTP 200`, `Content-Length: 247779282`). *(N'inclut pas encore la mise à jour locale `chanceDeck`/`soireeDeck` ci-dessus.)*

---

## B. Ce qu'il faudra vérifier en conditions réelles sur ces corrections

1. **Reconnexion multi-téléphones & transfert d'hôte (avec la Shield / Stick) :**
   - Vérifier le scénario exact de soirée : redémarrage de l'app TV, un **autre joueur** qui se reconnecte/scanne **en premier** (prenant le slot 0), puis l'ancien joueur rouge qui revient avec le même téléphone (`localStorage` + selfie restauré) ou après avoir rescanné le QR code -> observer la bannière `#join-error-banner` éventuelle et vérifier l'absence de blocage silencieux.
   - Tester le bouton Retour de la télécommande TV (`BackHandler`) en pleine partie sur chaque jeu + les boutons `RETOUR AU SALON` mobiles (notamment Drunkopoly `ROUND_END` et Soif `GAME_OVER`).
2. **Blind Test :**
   - Sur 3+ téléphones en mode Buzzer : vérifier que l'arbitre tourne bien entre chaque joueur humain à chaque manche, que l'arbitre ne peut pas buzzer et que le joueur Rouge participe normalement dès la manche 2.
   - Tester quelques titres avec `feat.` / artistes multiples en manche écrite.
3. **Drunkopoly Mode Alcootest :**
   - Vérifier que la bascule pré-partie s'active bien dans le Lobby et divise par 2 (`8 -> 4`) lorsqu'un joueur enchaîne rapidement un second verre entier avec un niveau relatif élevé.
4. **Solo :**
   - Vérifier à 3 et 4 joueurs que l'enchaînement des tours suit bien le sens visuel autour de l'écran TV (y compris sur `REVERSE` / `SKIP`) et que la pioche d'une carte valide ouvre bien le choix Jouer / `PASSER MON TOUR`.
5. **Undercover :**
   - Vérifier à distance salon sur la TV la lisibilité des indices sombres sur fond parchemin et le rendu du badge circulaire en fin de partie (ainsi que le thème Pop Culture).
6. **Poker :**
   - Vérifier la fenêtre de `10 s` en fin de main avec choix `MONTRER` / `CACHER` (surtout quand tout le monde se couche), et la visibilité des cartes des autres joueurs pour un joueur éliminé.
7. **Soif de Pouvoir :**
   - Vérifier qu'un double-tap sur `ACHETER` n'achète plus deux fois, que les dés s'affichent bien dès le lancer sur TV et téléphone, et que les formulaires d'échanges / enchères ne se referment plus tout seuls pendant la saisie.

---

## C. Non fait volontairement (nécessite la Shield TV / refontes UI / tests ensemble)

Ces points ont été **laissés intacts** conformément à la consigne de ne pas faire de refontes UI nécessitant la Shield TV :

1. **Poker — Refonte plateau TV & UX mobile complète :**
   - Repositionnement complet des cartes sur le tapis (cartes latérales trop proches du board, chevauchement bannière `SHOWDOWN` avec le siège bas, inclinaison au showdown) et affichage visuel de piles de jetons proportionnelles devant chaque joueur pour leurs tapis (`stack`).
   - Refonte ergonomique complète de l'interface Poker sur téléphone.
2. **Soif de Pouvoir — Refonte UX mobile, sélection interactive sur plateau & pions TV :**
   - Refonte globale de l'interface in-game joueur sur mobile (actuellement jugée insatisfaisante malgré les correctifs de formulaires/boutons).
   - Sélection directe / interactive d'une case sur le plateau TV lors d'un triple au dé de rapidité (`CHOOSE_TRIPLE`, actuellement encore basé sur le sélecteur textuel mobile sans curseur visuel sur la TV).
   - Vérification et finalisation de l'enchaînement `ECLAIR` + `isDouble` dans le même tour (si souhaité comme limite 1 achat/tour ou conservé tel quel selon les règles).
   - Recalibrage visuel final des pions et ombres sur le plateau 4K sur la Shield TV.
3. **Undercover — Ergonomie de sélection des thèmes au Lobby (`lobby.html` / `js/app.js`) :**
   - Par défaut les 5 thèmes sont présélectionnés ; revoir éventuellement l'UX ("Tout décocher" / 1 thème actif par défaut ou radio/toggle explicite) pour éviter qu'un clic sur `"Pop Culture"` ne le *désactive* à la place des 4 autres.
4. **QA Visuel live sur Shield TV (`.agents/rules/partytv-qa-gate.md`) :**
   - Déploiement de `v0.1.2`, captures fraîches TV + mobile (`390x844`) et inspection visuelle complète des feux d'artifice (`PartyFireworksOverlay`), d'Undercover, Poker, Solo, Blind Test et Soif de Pouvoir à reprendre ensemble sur la Shield TV.

---

## D. Prochaines améliorations notées (`23/12/2026` — à faire dans une future mise à jour)

1. **Drunkopoly — Placement des pions en bas de case (`DrunkopolyTvScreen.kt`) :**
   - Décaler l'ancrage des pions pour que leur base se place **juste en dessous des écritures, à quelques pixels du bord inférieur de chaque case** (au lieu du milieu vertical actuel), tout en gardant un regroupement propre sur les coins (`DÉPART`, `AA`, `BONNE DESCENTE`, `BISTRO`).
   - Référence visuelle relevée sur Fire TV Stick (`C:\Users\hide\Desktop\Drunkopoly_Pions_Firestick\fs_drunk_turn_*.png`).
2. **Drunkopoly — Cartouche joueur mode 3 joueurs (`DrunkopolyTvScreen.kt`) :**
   - Éviter la troncature `Maxi...` quand un prénom de 6+ lettres affiche le badge `TOUR` à côté en mode non-compact sans Alcootest (`fs_drunk_turn_12.png`, `fs_drunk_turn_18.png`).
3. **Distribution & Chantiers restants :**
   - Reprise et audit de **Soif de Pouvoir** (voir section C.2).
   - Publication d'une release GitHub / OTA si tu veux diffuser ces correctifs au-delà de la Shield TV et de la Fire TV Stick locales.

---

## E. Clôture complète (`v0.1.3` → `v0.1.4`) — Vérification Live E2E & QA Gate (`PRET` 6/6)

> **Statut final (`v0.1.4`, `versionCode = 14`) :** Tous les chantiers des sections B, C et D sont implémentés, testés de bout en bout (E2E multi-écrans + reconnexions + retours au Salon) sur la **Fire TV Stick (`192.168.1.10:5555`)** sans aucune erreur HTTP ni JS (`overflow = false` en `390×844`), validés **6/6 `PRET`** par l'auditeur QA visuel adversarial (`Model: "pro"`), et publiés en release `v0.1.4` (`PureTV/AperoClub`).

### 1. Musiques d'ambiance adaptatives (18 pistes MP3)
- Encodage et intégration de 18 pistes d'ambiance adaptatives (`casse_bgm_1..3`, `undercover_bgm_1..3`, `solo_bgm_1..3`, `sansgene_bgm_1..3`, `picasso_bgm_1..3`, `poker_bgm_1..3`) dans `app/src/main/assets/tv/sfx/` et pilotage automatique selon la tension / phase de jeu (`PartyAudioManager.kt`, `PartyServer.kt`).

### 2. Règles illustrées & Refonte Picasso de Wish
- Ajout des règles illustrées interactives synchronisées TV/Mobile pour **Picasso de Wish** (`GameRulesCatalog.kt`, `GameRulesTvOverlay.kt`, `rules.js`, `rules.css`, bouton `?` en partie + `rulesPaused` dans `PicassoEngine.kt`), avec illustration dédiée `rules_picasso_sketch.jpg` et fond de podium `picasso_podium_bg.jpg`.
- Correction de la grille TV 5–12 joueurs (suppression du `.take(6)` limitant), cartes mystères d'étape de révélation, correction grammaticale `1 PT / PTS`, support des égalités à 4 ex-æquo sur le podium TV, et adaptation complète de la page 2 des règles mobiles sans coupure sur `390×844`.
- Partie réelle E2E complète avec 4 artistes (`pic_00`..`pic_07`, reconnexion en cours de partie, vote coup de cœur, podium final et retour Salon) validée sans erreur.

### 3. Refonte Soif de Pouvoir (TV + Mobile)
- Ajout de `rollSeq` et `triplePreviewTile` (`SoifDePouvoirModels.kt`, `SoifDePouvoirEngine.kt`, `PartyServer.kt`) avec dés 3D fiables sur TV et nouveaux dés 3D à points SVG sur mobile (`web/app.js`, `web/style.css`).
- **Triple au dé de rapidité (`CHOOSE_TRIPLE`) :** plateau TV dézoomé avec anneau cible doré centré sur la case visée + mini-plateau interactif à 40 cases sur téléphone (`DÉP / CEL / VEST / POL`).
- **Tiroir Art Déco persistant (`MES BIENS / ÉCHANGER / CONSTRUIRE / HYPOTHÉQUER`) :** état d'échange (`_soifTradeDraft`) préservé à travers les ticks WebSocket, étiquettes et unité `€` explicites, fiches de services/gares non constructibles corrigées (`houseCost == 0`), sous-titres de quartiers variés, modale Enchères Éclair et écran Champion Art Déco (`winner-overlay`) avec classement final complet sur TV & Mobile (`RETOUR AU SALON`).

### 4. Drunkopoly & Undercover Lobby
- **Drunkopoly (`DrunkopolyTvScreen.kt`) :** ancrage des pions ajusté en bas de case (`+ 14f * camFitScale`) et largeur partagée `Modifier.weight(1f)` sur les cartouches à 4+ joueurs (suppression définitive des troncatures `Maxime` / `Lucas`).
- **Undercover Lobby (`lobby.html`, `app.js`, `js/app.js`) :** ajout du mode `Tous` / `Mode : 1 seul`, compteur temps réel, icônes vectorielles sur les 6 thèmes et centrage automatique de la tuile sélectionnée dans le carrousel mobile.

---

## F. Audit A→Z & Intégration Dix-Cord (`v0.1.5`, `versionCode = 15`) — QA Gate (`PRET` 6/6)

> **Statut final (`v0.1.5`, `versionCode = 15`) :** Audit complet de **Dix-Cord** de A à Z sur **Fire TV Stick (`192.168.1.10:5555`)** avec partie réelle multi-joueurs (7 joueurs : hôte mobile `390×844` + 2 pairs WebSocket + 4 bots, reconnexion en cours de manche, scénario Grand Chelem + défaite prématurée à 0 vie, bouton `REJOUER`, retour au Salon et non-régression sélection pack unique Undercover), **0 erreur console/HTTP**, `overflow = false` partout, validé **6/6 `PRET`** par l'auditeur QA visuel adversarial (`Model: "pro"`, Pass 4) et publié en release `v0.1.5` (`PureTV/AperoClub`).

### Corrections & Améliorations vérifiées (`v0.1.5`)
- **Gestion propre des cartes non révélées (`DixCordTvScreen.kt`, `web/js/dix_cord.js`, `web/css/dix_cord.css`) :** lors d'une fin de manche prématurée à `0` vie (`lives <= 0`), les cartes jamais retournées (`revealOrder == null`) s'affichent en style ardoise (`NON CLASSÉE` / `—`) au lieu d'un faux positif vert, et sont exclues du décompte de validation et des points répondeur.
- **Thèmes & Réponses de bots cohérentes (`dixcord_themes.json`, `DixCordModels.kt`, `DixCordThemeBank.kt`, `DixCordEngine.kt`) :** ajout de 720 réponses graduées 1→10 dédiées thème par thème (`botAnswers` sur les 72 thèmes), suppression de toute fuite de numéro secret `(1)`/`(10)` ou double parenthèse, et correction de `Direct poubelle (1)` (`dc_59`).
- **Support complet jusqu'à 11 joueurs (`PlayerAvatar.kt`, `PartyServer.kt`, `web/app.js`, `DixCordTvScreen.kt`) :** génération et intégration des 5 portraits manquants `avatar_7..avatar_11` (lion, loup, manchot, panda, cerf) pour éviter toute duplication au-delà de 6 joueurs, adaptation dynamique des largeurs de cartes (6–10 cartes) et suppression du plafond `.take(3)` dans la barre de score TV.
- **Clarté TV & Mobile (`DixCordTvScreen.kt`, `web/js/dix_cord.js`, `web/css/dix_cord.css`) :** arrondi propre `.roundToInt()` de `PTS / MANCHE`, sous-bannière concise sur 2 lignes, affichage explicite du bonus `+ 3 bonus Grand Chelem` sur le bilan Cap'Ten mobile, compteur `VIES X/Y` continu dans l'en-tête mobile, meilleur contraste de l'indice de niveau, ancrage des portraits sur les plaques du podium et confettis confinés aux marges latérales sous l'en-tête.

---

## G. Vérification E2E complète des 6 autres jeux, Reconnexion & QA Gate (`PRET` 6/6)

> **Statut final (`v0.1.5` révisée, `versionCode = 15`) :** Vérification live complète sur **Fire TV Stick (`192.168.1.10:5555`)** des 6 autres jeux (`Blind Test`, `Solo`, `Undercover`, `Casse Royal`, `Poker Royale`, `Sans Gêne`), du transfert d'hôte / reconnexion WebSocket sans erreur, et du bouton Retour télécommande TV (`BackHandler`), avec **0 erreur console/HTTP** et `overflow = false` (`390×844`), validée **6/6 `PRET`** par l'auditeur QA visuel (`Model: "pro"`).

### Correctifs appliqués suite à cette vérification
- **Sans Gêne mobile & démarrage (`sans_gene.css`, `PartyServer.kt`) :** correction de l'en-tête `.sg-m-topbar` à `390×844` (fin du chevauchement entre le bouton `?` et le badge `PATRON`, badge `PATRON` entièrement lisible) et démarrage de `sansGeneEngine.startGame(...)` avant le passage en `AppPhase.IN_GAME`.
- **Undercover mobile (`rules.css`, `app.js`) :** bouton d'aide `?` restylé dans la palette or/sépia (`.rules-theme-uc`) et accord féminin sur `(Éliminée)` dans la liste d'indices.
- **Casse Royal (`casse.js`, `casse_card_*.jpg`, `CasseRoyalTvScreen.kt`) :** optimisation des 3 textures de cartes `832×1248` (~900 Ko) en `512×768` (~125 Ko), préchargement en mémoire des cartes et avatars dans `casse.js` pour éviter tout écran vide en phase d'observation, et grille TV `2×2` équilibrée à 4 joueurs en fin de partie.
- **Poker Royale (`app.js`, `PokerEngine.kt`), Blind Test (`BlindTestTvScreen.kt`, `blindtest.js`) & Feux d'artifice (`PartyFireworksOverlay.kt`) :** formatage uniforme des milliers (`1 050`, `4 000`), libellé `Vainqueur !` à l'abattage, accords `Championne de la table` / `Éliminée`, rangs ex-æquo `#2 / #2` cohérents sur Blind Test, et graine de feux d'artifice renouvelée par écran de victoire.

---

## H. Optimisation APK Fire TV Stick Lite (`AFTSS`, `v0.1.6`) & Durcissement OTA (`PRET` 6/6)

> **Statut final (`v0.1.6`, `versionCode = 16`) :** APK release réduit de **338,87 Mo** à **132,00 Mo (`132 006 122` octets, `-61 %`)** afin d'éviter `INSTALL_FAILED_INSUFFICIENT_STORAGE` sur les Fire TV Stick `AFTSS` à partition `/data` restreinte (`4,9 Go`). Installé par-dessus l'existant (`adb install -r`) sur Fire TV Stick `192.168.1.10:5555` (`AFTSS`, SDK 28), vérifié sur les 14 captures TV & mobile (`0` erreur console/HTTP, `scrollW = 390`), et validé **6/6 `PRET`** en Passe 3 par l'auditeur QA visuel (`Model: "pro"`).

### Correctifs appliqués
- **Allègement des ressources (`assets/` & `res/drawable*`, ~197,7 Mo économisés avant compression APK) :** rééchantillonnage + quantification PNG avec préservation alpha des billets géants (`soif_de_pouvoir/billets/*.png`), icônes (`couronne.png`, `etoile.png`), sprites (`cards_kit/sprites/*.png`) et logos découpés (`logo_*_cutout.png`) ; compression JPEG propre des grandes textures (`tex/`, `drawable-nodpi`) ; réencodage MP3 `96 kbps` des pistes longues.
- **Durcissement OTA (`UpdateManager.kt`) & Signature (`app/build.gradle.kts`) :** contrôle préalable d'espace libre via `StatFs` (`2 × APK + 120 Mo`), vérification stricte du total d'octets téléchargés, contrôle d'intégrité `PackageManager.getPackageArchiveInfo` avant d'ouvrir l'installeur Android, fallback `ACTION_APPLICATION_DETAILS_SETTINGS`, passage à `versionCode = 16` / `versionName = "0.1.6"` avec `enableV1Signing = true` & `enableV2Signing = true`.
- **Finitions visuelles issues du QA Gate v0.1.6 :**
  - `PokerTvScreen.kt` : dégagement du bandeau `POT TOTAL` / pile de jetons et placement des mises diagonales hors du cadre des 5 cartes communes.
  - `app.js` / `style.css` (`Soif de Pouvoir` mobile) : remplacement du dé éclair jaune SVG/CSS par les vrais rendus 3D `/tv/soif_de_pouvoir/dice/*.webp` utilisés sur la TV.
  - `soif_de_pouvoir.js` / `soif_de_pouvoir.css` & `DrunkopolyTvScreen.kt` : ancrage des pions *Soif* sur le rebord intérieur des cases pour préserver la lecture des noms de rues, et regroupement compact de la grappe de 6 pions sur `DÉPART` (*Drunkopoly*) afin d'éviter tout débordement sur `Boire 1 coup`.

---

## I. Blind Test — Recherche libre décennies & Comédies musicales (`v0.1.7`, `PRET` 6/6)

> **Statut final (`v0.1.7`, `versionCode = 17`) :** Vérification E2E complète de bout en bout sur Fire TV Stick (`192.168.1.10:5555`) avec la recherche libre exacte `"francais année 80"` : **20/20 titres 100 % français des années 80** sur deux passes live Deezer (zéro titre 90s/2000s, zéro reprise), reconnexion WebSocket validée, `0` erreur console/HTTP, `scrollW = 390` sur les 17 captures, et **6/6 `PRET`** en Passe 2 par l'auditeur QA visuel (`Model: "pro"`).

### Correctifs appliqués
- **Filtrage décennies & normalisation des requêtes libres ([BlindTestMusicalCatalog.kt](file:///c:/Users/hide/Documents/Antigravity/PartyTV/app/src/main/java/com/partytv/app/games/blindtest/BlindTestMusicalCatalog.kt), [DeezerApiClient.kt](file:///c:/Users/hide/Documents/Antigravity/PartyTV/app/src/main/java/com/partytv/app/games/blindtest/DeezerApiClient.kt)) :**
  - Détection d'intention (`année 80`, `francais année 80`, `année 80 france`, `90`, `2000`…), normalisation singulier/pluriel + requêtes dédiées + playlists FR 80 vérifiées.
  - Rejet des playlists multi-décennies (`80 / 90`, `70 80 90`), filtrage des reprises/covers (`Génération 80`, `Nostalgie Disco`, etc.) et contrôle de cohérence via `release_date` sur `/track/{id}`.
- **Comédies musicales & co-interprètes ([BlindTestModels.kt](file:///c:/Users/hide/Documents/Antigravity/PartyTV/app/src/main/java/com/partytv/app/games/blindtest/BlindTestModels.kt), [BlindTestMatcher.kt](file:///c:/Users/hide/Documents/Antigravity/PartyTV/app/src/main/java/com/partytv/app/games/blindtest/BlindTestMatcher.kt), [BlindTestEngine.kt](file:///c:/Users/hide/Documents/Antigravity/PartyTV/app/src/main/java/com/partytv/app/games/blindtest/BlindTestEngine.kt)) :**
  - Détection des comédies musicales (*Notre-Dame de Paris*, *Roméo et Juliette*, *Les Dix Commandements*, *Le Roi Soleil*, *Starmania*, etc.) et récupération des `contributors` Deezer.
  - QCM affiche le nom de la comédie musicale (avec d'autres comédies musicales en distracteurs) et prompt `QUELLE COMÉDIE MUSICALE ?`, tout en acceptant le nom du spectacle comme chacun des chanteurs en Clavier / Buzzer et en les affichant ensemble à la révélation.
- **Finitions visuelles & règles (`GameRulesCatalog.kt`, `blindtest.js`, `blindtest.css`, `BlindTestTvScreen.kt`) :** règles alignées sur le choix `10–30` manches et le barème avec bonus, masquage du chrono figé pendant la révélation mobile, et coins plus doux sans rognage des pochettes d'album.


---

## J. Audit complet de **Bancal !** (`v0.1.8`, `PRET` 6/6)

> **Statut final (`v0.1.8`, `versionCode = 18`) :** Premier audit complet de **Bancal !** de A à Z mené sur Fire TV Stick réelle (`192.168.1.10:5555`, `AFTSS`) avec partie E2E à 6 joueurs (hôte mobile `390×844` + 3 pairs WebSocket + 2 bots), couvrant Hub → Règles P1/P2 → Salon pré-partie → Jeu actif Matter.js + attaques (`VENT`, `GLISSADE`, `POIDS LOURD`) → Reconnexion WebSocket → Règles en cours de partie (`?`) → Fin de manches 1–3 → Podium final → Retour au Salon (`0` erreur console/HTTP/WebView, `scrollW = 390` sur les 19 captures). **62/62 tests unitaires passés (`0` échec, `0` ignoré)** et validé **6/6 `PRET`** par l'auditeur QA visuel (`Model: "pro"`).

### Correctifs appliqués
- **Moteur & règles (`BancalEngine.kt`, `BancalEngineTest.kt`, `GameRulesCatalog.kt`, `rules.css`, `rules.js`) :**
  - Calcul des égalités exactes (`EX-ÆQUO`) par manche avec partage des points et reclassement général par score total en fin de partie ; priorité hauteur en `Course aux 30m` ; interdiction de marquer le vainqueur avec `Tour la plus bancale !` lorsqu'un rival est éligible.
  - Correction de l'élision française et de l'intitulé glace (`verglace la tour d'Alex !`), précision des règles (`manche`/`manches`, texte page 2 adapté au mode & nombre de manches, message clair à `0` cœur et espace insécable avant `!`), affichage des illustrations 16:9 des règles mobiles en entier (`object-fit: contain`) sans rognage ni découpe de l'encadré `Astuce :`, et libellé `AFFICHÉ SUR LA TV`.
- **TV (`bancal_tv.html`) :**
  - Dégagement du moulin `TEMPÊTE DE VENT !` hors du mât de grue, remplacement des bulles par de vrais cristaux/flocons géométriques pour `GLISSADE !`, câble de grue renforcé avec poulie agrippée au sommet du bloc actif et positionnement anti-collision des tags d'attaque vis-à-vis d'`ARRIVÉE 30m`.
  - Plinthes en pierre ancrées sur les marches du podium, chiffres de podium agrandis, gestion complète des badges `EX-ÆQUO` sans chevauchement de rivets, ordre strict des co-leaders, feux d'artifice étoffés avec étoiles, ancrage serré des avatars au-dessus des tours et formatage métrique français (`6,9m`).
- **Mobile (`bancal.js`, `bancal.css`, `bancal.html`) :**
  - Refonte illustrée de l'arène mobile assortie à la TV (ciel pastel avec nuages et fanions, plancher bois cloué, socle en pierre ancré par croix de bois, grue en bois à chariot-poulie, règle de charpentier rivetée) avec zoom adaptatif gardant le socle et la base intacts jusqu'à `30m`.
  - Curseur de hauteur décalé à droite des graduations (`10`, `20`, `30` lisibles en permanence), toasts d'attaque en parchemin riveté accordés à la TV, grille 2 colonnes sans rognage dans la popup de ciblage (`RIVAL N°1` sur une ligne), icône enclume pour `POIDS LOURD`, préservation de `SUIV.` et du bloc actif à la reconnexion, et cohérence `M3 : Xm` sur le bilan final.

---

## K. Audit de « C'était Mieux Avant ! » (`v0.1.9`) — Fire TV Stick (`192.168.1.10:5555`)

- **Optimisation des assets (~8 Mo économisés)** : compression/redimensionnement de `cover_mieux_avant.jpg`, `backdrop_mieux_avant.jpg`, `mieux_avant_stage_bg.jpg`, `mieux_avant_mystery_cover.jpg`, `mieux_avant_turntable.jpg`.
- **Règles & Contrôleur mobile (`GameRulesCatalog.kt`, `rules.css`, `mieux_avant.html/js/css`)** :
  - Ajout du thème `retro` dans `rules.css` et des illustrations sur les 3 pages de règles.
  - Bouton `?` en cours de partie, bouton `Salon` pour l'hôte, cartes sombres bordées d'or avec vignettes d'albums, bandeau bordeaux/or, avatar joueur, et correction du débordement en-tête (`ANNÉE 1 / 10`, `Salon`, `.ma-title-main`).
- **Écran TV (`MieuxAvantTvScreen.kt`, `LobbyScreen.kt`) & Données (`songs_db.json`)** :
  - Correction de l'espace dans `C'ÉTAIT MIEUX AVANT !` sur le Hub.
  - Podium 3D à 3 marches (`2e`, `1er`, `3e`) en fin de partie, bilan `YEAR_REVEAL`, et accents français corrigés dans `songs_db.json`.
- **Tests** : `MieuxAvantEngineTest.kt` + suite unitaire complète (`testDebugUnitTest` + `assembleRelease`) validés ; E2E Fire TV Stick sans erreur HTTP/console (`sw=390`).
