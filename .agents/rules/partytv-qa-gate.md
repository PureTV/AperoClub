---
trigger: always_on
---

# PartyTV — Règle Obligatoire de Vérification Visuelle (QA Gate)

Avant de dire à l'utilisateur que l'application est prête à être testée (pour Drunkopoly ou **tout futur mini-jeu PartyTV**), tu DOIS respecter ce protocole :

1. **Test réel sur le DERNIER build déployé**
   - Recompiler, installer et lancer le dernier APK sur l'appareil TV cible demandé par l'utilisateur (Nvidia Shield TV `192.168.1.18:5555` / `100.106.177.82:5555`, ou Fire TV Stick `192.168.1.10:5555` si précisé — ne jamais basculer sur un autre appareil sans accord).
   - Capturer des captures d'écran **fraîches** du **mini-jeu travaillé** sur la **TV** (Partie active avec joueurs virtuels, plus vue zoomée si applicable) ET du **Téléphone** (`390×844`, UI mobile). Inclure le Lobby TV si la tâche modifie le Hub/Lobby ou la configuration pré-partie. Ne jamais réutiliser d'anciennes captures.
   - **Obligatoire lors d'une première audit ou d'une refonte complète d'un jeu** (nouveau mini-jeu comme *Picasso de Wish*, refonte majeure, ou audit complet type *Soif de Pouvoir*) :
     - Mener une **partie réelle complète de A à Z** avec des **bots** + joueur mobile E2E connecté en WebSocket (jamais de simples maquettes figées).
     - Tester et **vérifier chaque écran (TV + Téléphone)** sur l'ensemble du flux : configuration Lobby → règles illustrées (si présentes) → démarrage → **toutes les phases, manches et actions de jeu** → **test de déconnexion / reconnexion en cours de partie** → écran de fin (`GAME_OVER` / `ROUND_END`, podium & feux d'artifice) → retour au Salon (`Lobby`).
     - Contrôler en parallèle l'absence d'erreur console JS, d'erreur HTTP/Asset et de débordement horizontal sur mobile (`390×844`).

2. **Audit adversarial obligatoire par un sous-agent QA Visuel (`Model: "pro"`)**
   - Lancer un sous-agent indépendant (`Model: "pro"`) en lui demandant d'auditer strictement l'**UI/UX implémentée pour le mini-jeu** (HUD TV, pions, dés, cartes, marqueurs, lisibilité, interface mobile) sans lui donner d'indices sur d'éventuels bugs, et **hors éléments externes validés** (ne pas rejeter les autres jeux préexistants du Hub comme `Solo`/`Casse Royal`/`Prochainement` ni la structure de plateau 4K pré-rendue fournie par l'utilisateur). Chasser les 6 signaux d'alerte sur les captures via `read_file` :
     1. **Éléments plats / "site web étudiant"** : Cartes, dés, boutons ou panneaux en rectangle CSS plat sans relief, ou polices système génériques pour les titres/logos.
     2. **Emojis système utilisés comme graphismes** : Emojis OS bruts (`😎`, `👾`, `🍺`, etc.) utilisés à la place de vraies illustrations, icônes ou avatars.
     3. **Incohérence de style / Patchwork** : Mélange de styles incompatibles entre l'habillage TV, les pions/dés et l'écran mobile, ou zones vides/noires cassées.
     4. **Répétition visible d'assets** : Même image copiée-collée en série de façon paresseuse sur les éléments ajoutés.
     5. **Chevauchements & Lisibilité** : Pions, marqueurs, dés, titres ou HUD qui masquent du texte ou flottent maladroitement sur le décor ; texte tronqué, contradictoire ou en anglais.
     6. **Niveau 2026 ("Effet WAOUH entre potes")** : Est-ce qu'un joueur qui lance ce mini-jeu en 2026 trouve l'habillage TV et téléphone réellement beau, cohérent et pro ?

3. **Porte de sortie stricte**
   - Si **un seul** des 6 points échoue (`ECHEC`) : interdiction de demander à l'utilisateur de tester. Corriger immédiatement, recompiler, redéployer, re-capturer et relancer le sous-agent jusqu'à obtenir `PRET` partout.
   - Toujours afficher le verdict **ligne par ligne** du sous-agent dans la réponse finale.
