# PartyTV — Règles du Pipeline 3D Blender (`tools/blender_pipeline/`)

> **Lecture préalable obligatoire :** Relire ce fichier avant toute nouvelle tâche sur les plateaux 3D, et le mettre à jour après chaque modification structurelle ou ajout d'asset `.glb`.
>
> **Règle d'entrée de projet (Visual Concept 2D obligatoire) :** Chaque fois qu'une image de référence est fournie en début de création ou de refonte d'un plateau, il est **impératif** de commencer par produire un **Visual Concept 2D** (`output/concept_2d.png`) et d'obtenir la validation de l'utilisateur avant d'écrire la moindre ligne de modélisation 3D dans Blender.

---

## 1. Environnement & Exécutable Blender

- **Statut actuel :** Installé et vérifié (**Blender 5.3.1**).
- **Chemin exact de l'exécutable :** `C:\Program Files\Blender Foundation\Blender 5.3\blender.exe`
- **Commande CLI headless standard :**
  ```powershell
  & "C:\Program Files\Blender Foundation\Blender 5.3\blender.exe" -b -P tools\blender_pipeline\boards\<nom_du_plateau>_board.py
  ```

---

## 2. Contraintes Matérielles & Format de Sortie (Fire TV Stick 1 Go RAM)

- **Approche :** 2.5D pré-calculée (zéro moteur 3D temps réel sur Android TV).
- **Résolution :** `1920×1080` exacte.
- **Format image plateau :** `.webp` opaque (`RGB`), qualité ~85, **objectif < 400 Ko** pour `board_base.webp`.
- **Format sprites individuels (pions, dés, bâtiments) :** `.webp` ou `.png` transparent (`RGBA`), rendus **sous exactement la même caméra et le même éclairage** que le plateau.

---

## 3. Règles Graphiques Strictes & Anti-Primitives

1. **Moteur & Rendu :** `core_renderer.py` (`Cycles` avec dénoising + adaptive sampling, ou `EEVEE`), gestion des couleurs `AgX` (fallback `Filmic`).
2. **Éclairage studio 3 points chaleureux :** Key light chaude, Fill light douce, Rim light dorée + monde ambiant subtil (jamais de vide noir plat).
3. **Architecture du plateau en Python (`bpy`) :** Vrai volume 3D obligatoire (biseaux `Bevel` sur les cases, bordures en relief, socle/table d'arrière-plan, matériaux PBR avec rugosité et reflets).
4. **Règle Anti-Primitives (pions, bâtiments, accessoires) :**
   - Interdiction de coder des pions ou bâtiments complexes à partir de primitives empilées.
   - Sourcer d'abord des modèles **CC0 / Public Domain** (`.glb` / `.gltf`) sur **Poly Pizza**, **Kenney.nl** ou **Quaternius**, ou générer via IA 3D (Tripo3D / Meshy), et **demander validation** avant import.
   - Interdiction absolue d'utiliser des emojis système comme graphismes.
5. **Vérification visuelle des chevauchements & marges :** Avant de présenter un rendu, toujours inspecter l'image générée pour vérifier qu'aucun élément (paquet de cartes, logo, encarts de règles, pions) ne chevauche ou ne frôle un autre élément sans marge nette.
6. **Modularité :** Séparer strictement `core_renderer.py` (moteur commun) de `boards/*_board.py` (géométrie spécifique à un jeu).

---

## 4. Schéma JSON Exact (`board_layout.json`)

Les coordonnées doivent **impérativement** être calculées par projection mathématique (`bpy_extras.object_utils.world_to_camera_view`) sur les objets 3D réels de la scène, **jamais estimées à la main**.

```json
{
  "resolution": { "width": 1920, "height": 1080 },
  "camera": { "name": "MainCamera", "location": [0.0, -12.0, 10.0], "type": "PERSP" },
  "tiles": [
    {
      "id": 0,
      "x": 960.0,
      "y": 540.0,
      "z_order": 0,
      "depth": 14.1234,
      "in_frame": true,
      "building_slot": { "x": 960.0, "y": 520.0 }
    }
  ]
}
```

- `x`, `y` : coordonnées pixels en repère haut-gauche (`0..1920`, `0..1080`) prêtes pour Jetpack Compose.
- `z_order` : entier trié par profondeur caméra (plus proche = `z_order` plus élevé).
- `building_slot` : coordonnées pixels exactes pour l'emplacement de bâtiment/amélioration de la case.

---

## 5. Inventaire des Modèles `.glb` Validés (`assets_glb/`)

Source complète conservée dans `tools/blender_pipeline/assets_library/` (CityTycoon, JDSherbert Dice, KayKit BoardGameBits/City/RPG, Kenney Commercial/Suburban/Food).

- **`assets_glb/pawns/` (10 pions)** : `Token_Crown.glb`, `Token_TopHat.glb`, `Token_Rocket.glb`, `Token_MiniCar.glb`, `Token_GemDiamond.glb`, `Token_Key.glb`, `Token_Cat.glb`, `Token_Dog.glb`, `Token_Duck.glb`, `Token_Yacht.glb`
- **`assets_glb/dice/` (6 dés)** : `Prop_Die_Ivory.glb`, `Prop_Die_Obsidian.glb`, `Prop_Die_Gold.glb`, `Prop_Die_Ruby.glb`, `Prop_Die_Emerald.glb`, `Prop_Die_SkyBlue.glb`
- **`assets_glb/cards/` (6 cartes/paquets)** : `Prop_CardStack_Chance.glb`, `Prop_CardStack_Treasure.glb`, `Prop_CardTray_Chance.glb`, `Prop_CardTray_Treasure.glb`, `Prop_CardSingle_Chance.glb`, `Prop_CardSingle_Treasure.glb`
- **`assets_glb/drinks/` (6 boissons Kenney)** : `wine-red.glb`, `wine-white.glb`, `soda-bottle.glb`, `soda-can.glb`, `soda-glass.glb`, `cup-coffee.glb`
- **`assets_glb/buildings/` (3 bâtiments évolutifs)** : `House_Tier1.glb`, `Villa_Tier2.glb`, `Hotel_Tier3.glb`
- **`assets_glb/soif_buildings/` (17 modèles Tripo3D + aperçus `.png` associés)** :
  - Bâtiments : `bld_bar_plage`, `bld_bar_tabac_pmu`, `bld_boulangerie`, `bld_cabane_ile_vip`, `bld_club_electro`, `bld_irish_pub`, `bld_karaoke`, `bld_kebab`, `bld_kiosque_presse`, `bld_palace_hotel`, `bld_rooftop_bar`, `bld_theatre_casino`
  - Monument & Véhicules : `landmark_fontaine`, `veh_food_truck`, `veh_helicoptere`, `veh_taxi_vintage`, `veh_yacht_luxe`
