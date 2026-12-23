# PartyTV — Règle de Génération Vocale (IA Locale : Qwen3-TTS + Chatterbox Multilingual)

Pour toute génération de voix / répliques destinées aux jeux PartyTV via l'IA vocale locale :

1. **Dossier dédié**
   - Déposer tous les scripts `.md` dans `tools/voice_scripts/`.
   - Ne placer aucun autre fichier `.md` (documentation, README, etc.) dans `tools/voice_scripts/` afin que l'IA locale ne scanne que de vrais scripts vocaux.

2. **Sortie audio & nommage**
   - Les fichiers audio `.wav` générés doivent être déposés **dans le même dossier** que les `.md` (`dossier_sortie: tools/voice_scripts`).
   - Les fichiers audio doivent **porter le même nom que le `.md`** (ex. pour `soif_presentateur.md` : `<id_fichier>.wav` = `soif_presentateur.wav` s'il n'y a qu'une réplique, ou préfixé par `soif_presentateur_<id>.wav` s'il y a plusieurs répliques).

3. **Profil personnage & identité stable (`# Personnage : <Nom> (<description>)`)**
   - Toujours attribuer un **nom explicite, fixe et unique** au narrateur ou personnage et réutiliser **STRICTEMENT** le même `<Nom>` et le même profil sur tous les `.md` d'un même personnage.
   - Toujours préciser **4 éléments concrets** entre parenthèses pour sculpter la voix de référence :
     1. **Genre et âge approximatif** (ex: `homme 50 ans`, `jeune femme 22 ans`, `créature lutin`)
     2. **Hauteur et timbre** (ex: `voix grave et rocailleuse`, `voix aiguë et nasillarde`, `voix chaude et veloutée`)
     3. **Caractère / grain** (ex: `espiègle`, `autoritaire`, `mystérieux`, `fatigué`)
     4. **Rôle / style général** (ex: `conteur nocturne théâtral`, `présentateur TV survolté`)

4. **Direction d'acteur par réplique (crochets `[...]`)**
   - Ne jamais mettre un seul mot vague (ex: `[triste]`). Décrire le jeu sur **4 axes** :
     1. **Émotion / intention** (`menaçant`, `moqueur`, `inquiet`, `enthousiaste`, `solennel`)
     2. **Volume / proximité micro** (`chuchoté tout près`, `voix basse retenue`, `projeté comme sur scène`)
     3. **Débit / rythme** (`très lent avec pauses`, `vif et pressé`, `posé`, `haché`)
     4. **Couleur d'expression** (`avec un sourire cruel`, `voix légèrement tremblante`, `haletant`)
   - Exemple : `[chuchoté tout près du micro, voix sourde et menaçante, débit lent avec une pause avant la fin]`
   - Si une réplique a une intensité différente de l'en-tête, ajouter à la fin des crochets : `| emotion: 0.85` (de `0.3` calme à `0.95` très théâtral).

5. **Écriture du texte parlé (prosodie en français)**
   - Écrire pour l'oreille, pas pour la lecture :
     - `...` pour forcer de vrais silences dramatiques.
     - `,` pour placer les respirations.
     - `!` et `?` pour guider les montées d'intonation.
   - Couper les phrases longues : viser **10 à 25 mots max par phrase** pour garder un souffle naturel.
   - Écrire **tous les nombres, sigles et abréviations en toutes lettres** (ex: `trois`, `vingt-quatre`, `monsieur`, jamais `3` ou `M.`).
   - Ne **JAMAIS** mettre de didascalies ni de texte entre `*...*` ou `(...)` dans la phrase prononcée (tout le jeu d'acteur reste dans `[...]`).
   - Pour des effets spéciaux (vrai chuchotement, cri fort, ricanement), commencer par une courte interjection naturelle prononçable (`Chut...`, `Héhé !`, `Aïe...`) ou signaler `[chuchoté réel]` pour que l'IA vocale adapte le moteur utilisé.

6. **Format obligatoire des fichiers `.md`**
   ```markdown
   # Personnage : <Nom> (<genre et âge>, <hauteur et timbre>, <caractère/grain>, <rôle/style>)
   - langue: fr
   - emotion: <0.3 à 0.9 selon l'intensité dramatique>
   - dossier_sortie: tools/voice_scripts

   ## Répliques
   - `<nom_du_md>[_<id>].wav` | [<émotion/intention>, <volume/proximité>, <débit/rythme>, <couleur d'expression> | emotion: <optionnel>] : <Texte exact à prononcer en français, bien ponctué pour l'intonation>
   ```

7. **Registre des narrateurs & personnages utilisés**
   - `Le Conteur de Thiercelieux` : `# Personnage : Le Conteur de Thiercelieux (homme 50 ans, voix grave et veloutée, mystérieux et posé, conteur nocturne théâtral)` *(jeu type Loup-Garou de Thiercelieux)*
