# PartyTV — Spécifications Design & Expérience Utilisateur

## 1. Philosophie générale (Obligatoire)
- **Zéro interface "outil / debug / boîtes grises"** : PartyTV doit ressembler à un **vrai jeu vidéo console 2026** (niveau *Jackbox / Mario Party / PS5*), jamais à un tableau de bord ou un prototype.
- **Zéro télécommande** : Au lancement sur Android TV / Fire Stick, l'écran affiche directement le QR code. Le **1er joueur connecté devient l'Hôte** et gère tout depuis son smartphone (choix du jeu, joueurs virtuels, lancement).
- **Français intégral** : Toutes les interfaces, règles, cartes (*« As de Cœur »*, *« 9 de Carreau »*, *« 8 de Trèfle »*) et notifications sont en français naturel.

---

## 2. Direction Artistique du Plateau Drunkopoly (Point Critique)
- **Le plateau doit être 100 % illustré avec de vraies images générées**, pas des cases rectangulaires plates codées en dur :
  - **Chaque case** (ou un plateau complet illustré en haute résolution + tuiles dédiées) doit avoir son **propre visuel soigné** (icônes illustrées, textures riches, style *Black Edition* cohérent et supérieur au plateau papier d'origine).
  - **Ne pas limiter le nombre d'images** : générer autant d'assets qu'il faut (36 cases si nécessaire, dos de carte, cartes de jeu illustrées, dé 3D, fonds d'arène).
- **Cartes à jouer** :
  - Vrai jeu de 32 cartes (7 à As × ♥ ♠ ♦ ♣) avec **animation de retournement** sur la TV et affichage clair de la règle en dessous.
- **Pions & Selfies** :
  - Chaque joueur choisit sa couleur et prend un **selfie** (avec **guide ovale du visage**, zoom et recadrage pour centrer le visage dans le pion) ou un avatar.
  - Les pions sont des jetons stylés qui **se déplacent case par case** avec animation fluide.
  - **Zoom caméra dynamique** : la caméra zoome sur le pion qui avance pour qu'on voie clairement sur quelle case il tombe (indispensable sur TV comme sur tablette).

---

## 3. Rythme, Lisibilité & Contrôleur Mobile
- **Vrai tour par tour avec validation obligatoire** :
  - Chaque joueur concerné par une case ou une carte reçoit l'instruction précise sur son téléphone et doit **valider** (*« J'ai validé ! ✓ »*) pour que la partie continue.
  - **Fil d'actions en direct** sur tous les téléphones : tout le monde voit qui doit faire quoi et qui a déjà validé.
  - **Rythme lisible** : les joueurs virtuels (bots) doivent laisser le temps de lire (pas d'enchaînement instantané).
- **Identité du jeu sur téléphone** :
  - Dans le salon : en-tête **PartyTV** + jaquette du jeu.
  - En partie : en-tête **Drunkopoly** + animation de dé qui roule au tour du joueur + suivi des statuts (*Alcooliques Anonymes* avec décompte de tours, *Case Départ*).

---

## 4. Processus de Validation Design
- **Agent `design-critic`** : avant de considérer une refonte terminée, lancer une **vraie partie virtuelle** sur la Shield TV, capturer des captures d'écran **en pleine partie** (Lobby, Plateau, Déplacement/Zoom, Tirage de carte) et vérifier que le rendu déclenche un vrai effet **"WAOUH"**.
