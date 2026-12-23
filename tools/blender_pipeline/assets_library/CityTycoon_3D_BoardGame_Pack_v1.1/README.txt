============================================================
  CITY TYCOON - STYLIZED 3D BOARD GAME ASSET PACK (v1.0)
============================================================

Thank you for downloading the City Tycoon 3D Board Game Asset Pack!
All assets are 100% original stylized low-poly 3D models ready for
Unity, Unreal Engine, Godot, and Blender.

INCLUDED CONTENTS (92 Unique Modular Props):
------------------------------------------------------------
1. Board/ (42 files)
   - Board_Frame (Beveled deluxe board frame with gold inlay trim)
   - Board_CenterPlaza (Lush park lawn, stone pathways, central plaza)
   - 40 Modular Perimeter Tiles (Tile_00_Start ~ Tile_39_prop)
     Each tile has its own clean center pivot at Z=0!

2. Buildings/ (3 files)
   - House_Tier1 (Cozy cottage with green roof & chimney)
   - Villa_Tier2 (Two-story townhouse with awning & balcony)
   - Hotel_Tier3 (Grand red hotel with lobby canopy & golden spire)

3. Landmarks/ (12 files)
   - Landmark_StartGate, Landmark_Jail, Landmark_Gazebo, Landmark_PoliceBox
   - Landmark_TrainStation, Landmark_WindTurbine, Landmark_WaterTower
   - Landmark_CenterFountain (2-tier water basin + golden medallion)
   - Prop_StreetLamp, Prop_ParkBench, Prop_TreePine, Prop_TreeRound

4. Tokens/ (10 files)
   - MiniCar, TopHat, Yacht, Rocket, Crown, Key
   - Dog (Puppy), Cat (Kitty), Duck (Rubber Ducky), GemDiamond

5. Dice/ (6 files - Smooth Rounded + True Concave Recessed Pips!)
   - Prop_Die_Ivory (Classic red 1-pip + dark pips)
   - Prop_Die_Ruby, Prop_Die_Gold, Prop_Die_Emerald,
     Prop_Die_Obsidian, Prop_Die_SkyBlue

6. Props/ (19 files)
   - Separated Card Trays, Card Stacks, and Single Cards (Chance & Treasure)
   - 5 Color-Coded Banknote Bundles + Single Banknotes
   - 6 Gold Coin Stacks & Single Coins

FORMATS INCLUDED:
------------------------------------------------------------
- /GLB/    (glTF 2.0 binary - Godot, Three.js, Web, Blender, Unity)
- /FBX/    (Unity, Unreal Engine)
- /Blend/  (Master Blender 5.x showcase scene with lighting & cameras)

LICENSE:
------------------------------------------------------------
You may use these assets in personal and commercial game projects
(unlimited projects, no attribution required, though appreciated!).
You may NOT resell or redistribute the raw asset files as a standalone
asset pack.

========================================================================
  ENGINE-READY COLLIDERS UPDATE (v1.1) — UNITY / GODOT / UNREAL
========================================================================
Dedicated low-poly physics/walkthrough collision proxies are now bundled!
All exterior/interior doorways, passages, and stairs remain 100% passable.

- GODOT 4 (Plug-and-Play):
  Import `GLB/Full_Scene/CityTycoon_BoardGame_Godot.glb` — meshes ending in `-colonly` automatically
  generate invisible StaticBody3D + CollisionShape3D nodes on import!

- UNREAL ENGINE (Plug-and-Play):
  Import `FBX/Full_Scene/CityTycoon_BoardGame_Unreal.fbx` (uncheck "Auto Generate Collision" so Unreal
  uses the bundled strictly convex `UCX_` collision hulls).

- UNITY / CUSTOM ENGINES:
  Drop the Full Scene alongside `GLB/Collisions/COL_BoardGame_FullScene.glb (plus COL_Dice_Cube for rigidbody dice physics!)` at (0,0,0), attach a
  MeshCollider to the `COL_` child meshes, and disable their MeshRenderer!
