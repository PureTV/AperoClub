"""Soif de Pouvoir (ex-Apéro Tycoon) — 40-tile 3D board & nightlife city diorama.

Run headless with Blender:
  & "C:\\Program Files\\Blender Foundation\\Blender 5.3\\blender.exe" -b -P tools\\blender_pipeline\\boards\\soif_de_pouvoir_board.py
"""

from __future__ import annotations

import math
import sys
from pathlib import Path

import bpy

PIPELINE_DIR = Path(__file__).resolve().parents[1]
if str(PIPELINE_DIR) not in sys.path:
    sys.path.insert(0, str(PIPELINE_DIR))

import core_renderer as cr  # noqa: E402

OUT_DIR = cr.OUTPUT_DIR / "soif_de_pouvoir"
SOIF_GLB_RAW = cr.ASSETS_GLB_DIR / "soif_buildings"
SOIF_GLB_OPT = cr.ASSETS_GLB_DIR / "soif_buildings_opt"


def _resolve_glb(fname: str) -> Path:
    opt = SOIF_GLB_OPT / fname
    if opt.exists() and opt.stat().st_size > 1024:
        return opt
    return SOIF_GLB_RAW / fname

SIDE_INNER = 9
TILE_W = 0.95
TILE_D = 1.45
CORNER_S = 1.45
GAP = 0.04
BOARD_H = 0.30

INNER_S = SIDE_INNER * (TILE_W + GAP) - GAP
HALF_S = INNER_S / 2.0 + CORNER_S / 2.0 + GAP
TOTAL_S = INNER_S + 2.0 * CORNER_S + 2.0 * GAP

FAMILIES = {
    "brown": (0.45, 0.24, 0.12, 1.0),
    "light_blue": (0.35, 0.72, 0.92, 1.0),
    "pink": (0.85, 0.24, 0.58, 1.0),
    "orange": (0.95, 0.48, 0.10, 1.0),
    "red": (0.85, 0.14, 0.16, 1.0),
    "yellow": (0.94, 0.78, 0.12, 1.0),
    "green": (0.14, 0.65, 0.28, 1.0),
    "dark_blue": (0.12, 0.24, 0.72, 1.0),
}

TILES = [
    {"name": "L'APÉRO\nCOMMENCE", "type": "corner", "family": None},
    {"name": "Le Kebab\nde 3h", "type": "prop", "family": "brown"},
    {"name": "Soirée\nArrosée", "type": "card", "family": None},
    {"name": "La Baraque\nà Frites", "type": "prop", "family": "brown"},
    {"name": "Note Salée\n-100 €", "type": "tax", "family": None},
    {"name": "Le\nNoctilien", "type": "transport", "family": None},
    {"name": "Le PMU\ndu Coin", "type": "prop", "family": "light_blue"},
    {"name": "Coup de\nChance", "type": "card", "family": None},
    {"name": "Le Bar\nTabac", "type": "prop", "family": "light_blue"},
    {"name": "Le Zinc\ndu Quartier", "type": "prop", "family": "light_blue"},
    {"name": "CELLULE DE\nDÉGRISEMENT", "type": "corner", "family": None},
    {"name": "Le Pub\nIrlandais", "type": "prop", "family": "pink"},
    {"name": "Fournisseur\nGlaçons", "type": "utility", "family": None},
    {"name": "La\nBrasserie", "type": "prop", "family": "pink"},
    {"name": "Le Bar\nà Bières", "type": "prop", "family": "pink"},
    {"name": "Trottinette\nÉlectrique", "type": "transport", "family": None},
    {"name": "Le Bar à\nCocktails", "type": "prop", "family": "orange"},
    {"name": "Soirée\nArrosée", "type": "card", "family": None},
    {"name": "Le\nSpeakeasy", "type": "prop", "family": "orange"},
    {"name": "Le\nRooftop", "type": "prop", "family": "orange"},
    {"name": "VESTIAIRE\nGRATUIT", "type": "corner", "family": None},
    {"name": "La Boîte\nRétro", "type": "prop", "family": "red"},
    {"name": "Coup de\nChance", "type": "card", "family": None},
    {"name": "Le\nKaraoké", "type": "prop", "family": "red"},
    {"name": "Le Comedy\nClub", "type": "prop", "family": "red"},
    {"name": "Le VTC", "type": "transport", "family": None},
    {"name": "Le Club\nÉlectro", "type": "prop", "family": "yellow"},
    {"name": "La\nDiscothèque", "type": "prop", "family": "yellow"},
    {"name": "Brasserie\nArtisanale", "type": "utility", "family": None},
    {"name": "La Plage\nPrivée", "type": "prop", "family": "yellow"},
    {"name": "CONTRÔLE\nALCOOLÉMIE", "type": "corner", "family": None},
    {"name": "Le Casino\nClandestin", "type": "prop", "family": "green"},
    {"name": "Le Lounge\nVIP", "type": "prop", "family": "green"},
    {"name": "Soirée\nArrosée", "type": "card", "family": None},
    {"name": "Le\nPalace", "type": "prop", "family": "green"},
    {"name": "Hélicoptère\nPrivé", "type": "transport", "family": None},
    {"name": "Coup de\nChance", "type": "card", "family": None},
    {"name": "Le Yacht\nPrivé", "type": "prop", "family": "dark_blue"},
    {"name": "Tournée\n-200 €", "type": "tax", "family": None},
    {"name": "L'Île\nVIP", "type": "prop", "family": "dark_blue"},
]


def _make_box(name: str, sx: float, sy: float, sz: float, loc, mat, bevel=0.018):
    bpy.ops.mesh.primitive_cube_add(size=1.0, location=(0.0, 0.0, 0.0))
    obj = bpy.context.active_object
    obj.name = name
    obj.scale = (sx, sy, sz)
    bpy.ops.object.transform_apply(scale=True)
    obj.location = loc
    obj.data.materials.append(mat)
    if bevel > 0:
        cr.add_bevel_modifier(obj, width=bevel, segments=3)
    return obj


def _make_displaced_grid(name: str, sx: float, sy: float, loc, mat, cuts: int, tex_scale: float, strength: float):
    """Create a finely subdivided 3D surface with real geometric Displace waves/dunes."""
    bpy.ops.mesh.primitive_grid_add(x_subdivisions=cuts, y_subdivisions=cuts, size=1.0, location=(0.0, 0.0, 0.0))
    obj = bpy.context.active_object
    obj.name = name
    obj.scale = (sx, sy, 1.0)
    bpy.ops.object.transform_apply(scale=True)
    obj.location = loc
    for poly in obj.data.polygons:
        poly.use_smooth = True
    obj.data.materials.append(mat)

    tex = bpy.data.textures.get("SharedCoastWaveTex") or bpy.data.textures.new("SharedCoastWaveTex", type="CLOUDS")
    tex.noise_scale = tex_scale
    tex.noise_depth = 3
    mod = obj.modifiers.new("Displace", "DISPLACE")
    mod.texture = tex
    mod.texture_coords = "GLOBAL"
    mod.strength = strength
    mod.mid_level = 0.5
    return obj


def _add_text(name: str, body: str, loc, rot_z: float, size: float, mat, extrude=0.003, bevel_depth=0.0, bevel_res=2, space_char=1.0):
    curve = bpy.data.curves.new(name=f"{name}_c", type="FONT")
    curve.body = body
    curve.align_x = "CENTER"
    curve.align_y = "CENTER"
    curve.size = size
    curve.space_line = 1.15
    curve.space_character = space_char
    curve.extrude = extrude
    curve.bevel_depth = bevel_depth
    curve.bevel_resolution = bevel_res
    curve.materials.append(mat)
    obj = bpy.data.objects.new(name=name, object_data=curve)
    bpy.context.scene.collection.objects.link(obj)
    obj.location = loc
    obj.rotation_euler = (0.0, 0.0, rot_z)
    return obj


def _add_point_light(name: str, loc, energy: float, color, radius: float = 0.45):
    ldata = bpy.data.lights.new(name=name, type="POINT")
    ldata.energy = energy
    ldata.color = color
    ldata.shadow_soft_size = radius
    lobj = bpy.data.objects.new(name=name, object_data=ldata)
    bpy.context.scene.collection.objects.link(lobj)
    lobj.location = loc
    return lobj


def _add_ao_contact(mat, distance: float = 0.40, strength: float = 0.65):
    """Multiply Cycles Ambient Occlusion into Base Color for grounded contact shadows."""
    nt = mat.node_tree
    bsdf = nt.nodes.get("Principled BSDF")
    if bsdf is None:
        return
    base_sock = bsdf.inputs["Base Color"]
    ao = nt.nodes.new("ShaderNodeAmbientOcclusion")
    ao.samples = 16
    ao.inputs["Distance"].default_value = distance

    mix = nt.nodes.new("ShaderNodeMix")
    mix.data_type = "RGBA"
    mix.blend_type = "MULTIPLY"
    mix.inputs["Factor"].default_value = strength

    if base_sock.is_linked:
        orig_out = base_sock.links[0].from_socket
        nt.links.remove(base_sock.links[0])
        nt.links.new(orig_out, mix.inputs[6])
    else:
        mix.inputs[6].default_value = tuple(base_sock.default_value)
    nt.links.new(ao.outputs["Color"], mix.inputs[7])
    nt.links.new(mix.outputs[2], base_sock)


def _setup_midnight_gradient_world():
    """Replace pure black void with a rich deep midnight-blue studio gradient."""
    scene = bpy.context.scene
    if scene.world is None:
        scene.world = bpy.data.worlds.new("MidnightWorld")
    scene.world.use_nodes = True
    nt = scene.world.node_tree
    nt.nodes.clear()

    out = nt.nodes.new("ShaderNodeOutputWorld")
    bg = nt.nodes.new("ShaderNodeBackground")
    bg.inputs["Strength"].default_value = 0.85

    tc = nt.nodes.new("ShaderNodeTexCoord")
    sep = nt.nodes.new("ShaderNodeSeparateXYZ")
    ramp = nt.nodes.new("ShaderNodeValToRGB")
    ramp.color_ramp.elements[0].position = 0.0
    ramp.color_ramp.elements[0].color = (0.018, 0.028, 0.058, 1.0)  # Deep midnight blue bottom
    ramp.color_ramp.elements[1].position = 0.85
    ramp.color_ramp.elements[1].color = (0.006, 0.009, 0.022, 1.0)  # Darker night sky top

    nt.links.new(tc.outputs["Window"], sep.inputs["Vector"])
    nt.links.new(sep.outputs["Y"], ramp.inputs["Fac"])
    nt.links.new(ramp.outputs["Color"], bg.inputs["Color"])
    nt.links.new(bg.outputs["Background"], out.inputs["Surface"])


def _tile_coords():
    coords = []
    start = INNER_S / 2.0 - TILE_W / 2.0
    coords.append((HALF_S, -HALF_S, CORNER_S, CORNER_S, 0.0))
    for i in range(SIDE_INNER):
        coords.append((start - i * (TILE_W + GAP), -HALF_S, TILE_W, TILE_D, 0.0))
    coords.append((-HALF_S, -HALF_S, CORNER_S, CORNER_S, 0.0))
    for i in range(SIDE_INNER):
        coords.append((-HALF_S, -start + i * (TILE_W + GAP), TILE_D, TILE_W, -math.pi / 2.0))
    coords.append((-HALF_S, HALF_S, CORNER_S, CORNER_S, math.pi))
    for i in range(SIDE_INNER):
        coords.append((-start + i * (TILE_W + GAP), HALF_S, TILE_W, TILE_D, math.pi))
    coords.append((HALF_S, HALF_S, CORNER_S, CORNER_S, math.pi))
    for i in range(SIDE_INNER):
        coords.append((HALF_S, start - i * (TILE_W + GAP), TILE_D, TILE_W, math.pi / 2.0))
    return coords


def _create_urban_materials():
    mats = {}
    # Dark anthracite slate (#12161E linear) satin frame with subtle micro-grain (replaces bulky mahogany wood)
    slate = cr.create_pbr_material("SlateAnthraciteFrame", (0.0061, 0.0080, 0.0130), roughness=0.49, metallic=0.22, specular=0.35)
    nt_sf = slate.node_tree
    bsdf_sf = nt_sf.nodes.get("Principled BSDF")
    tc_sf = nt_sf.nodes.new("ShaderNodeNewGeometry")
    noise_sf = nt_sf.nodes.new("ShaderNodeTexNoise")
    noise_sf.inputs["Scale"].default_value = 26.0
    noise_sf.inputs["Detail"].default_value = 8.0
    ramp_col_sf = nt_sf.nodes.new("ShaderNodeValToRGB")
    ramp_col_sf.color_ramp.elements[0].position = 0.25
    ramp_col_sf.color_ramp.elements[0].color = (0.0052, 0.0068, 0.0112, 1.0)
    ramp_col_sf.color_ramp.elements[1].position = 0.78
    ramp_col_sf.color_ramp.elements[1].color = (0.0110, 0.0142, 0.0220, 1.0)
    ramp_r_sf = nt_sf.nodes.new("ShaderNodeValToRGB")
    ramp_r_sf.color_ramp.elements[0].position = 0.20
    ramp_r_sf.color_ramp.elements[0].color = (0.45, 0.45, 0.45, 1.0)
    ramp_r_sf.color_ramp.elements[1].position = 0.80
    ramp_r_sf.color_ramp.elements[1].color = (0.55, 0.55, 0.55, 1.0)
    bump_sf = nt_sf.nodes.new("ShaderNodeBump")
    bump_sf.inputs["Strength"].default_value = 0.08
    bump_sf.inputs["Distance"].default_value = 0.006
    nt_sf.links.new(tc_sf.outputs["Position"], noise_sf.inputs["Vector"])
    nt_sf.links.new(noise_sf.outputs["Fac"], ramp_col_sf.inputs["Fac"])
    nt_sf.links.new(noise_sf.outputs["Fac"], ramp_r_sf.inputs["Fac"])
    nt_sf.links.new(ramp_col_sf.outputs["Color"], bsdf_sf.inputs["Base Color"])
    nt_sf.links.new(ramp_r_sf.outputs["Color"], bsdf_sf.inputs["Roughness"])
    nt_sf.links.new(noise_sf.outputs["Fac"], bump_sf.inputs["Height"])
    nt_sf.links.new(bump_sf.outputs["Normal"], bsdf_sf.inputs["Normal"])
    mats["slate_frame"] = slate
    _add_ao_contact(mats["slate_frame"], distance=0.35, strength=0.60)

    # Brushed antique brass (#C59B43 linear) matching logo_soif_de_pouvoir.glb
    mats["brass_frame"] = cr.create_pbr_material("BrushedBrassFrame", (0.558, 0.328, 0.056), roughness=0.28, metallic=0.90, specular=0.65)
    mats["gold"] = cr.create_pbr_material("BrushedGold", (0.85, 0.66, 0.24), roughness=0.24, metallic=0.90)
    mats["tile"] = cr.create_pbr_material("DarkTile", (0.06, 0.065, 0.08), roughness=0.60, specular=0.22)

    mats["asphalt"] = cr.create_pbr_material("CityAsphalt", (0.036, 0.039, 0.046), roughness=0.88, specular=0.12)
    _add_ao_contact(mats["asphalt"], distance=0.45, strength=0.75)

    mats["sidewalk"] = cr.create_pbr_material("CitySidewalk", (0.15, 0.15, 0.16), roughness=0.88, specular=0.10)
    _add_ao_contact(mats["sidewalk"], distance=0.35, strength=0.70)

    mats["curb"] = cr.create_pbr_material("StoneCurb", (0.26, 0.25, 0.23), roughness=0.82, specular=0.12)
    _add_ao_contact(mats["curb"], distance=0.30, strength=0.60)

    # Worn off-white crosswalk paint
    cross = cr.create_pbr_material("CrosswalkWorn", (0.56, 0.54, 0.50), roughness=0.92, specular=0.06)
    nt_c = cross.node_tree
    bsdf_c = nt_c.nodes.get("Principled BSDF")
    tc_c = nt_c.nodes.new("ShaderNodeTexCoord")
    noise_c = nt_c.nodes.new("ShaderNodeTexNoise")
    noise_c.inputs["Scale"].default_value = 30.0
    noise_c.inputs["Detail"].default_value = 8.0
    ramp_c = nt_c.nodes.new("ShaderNodeValToRGB")
    ramp_c.color_ramp.elements[0].position = 0.25
    ramp_c.color_ramp.elements[0].color = (0.34, 0.33, 0.31, 1.0)
    ramp_c.color_ramp.elements[1].position = 0.65
    ramp_c.color_ramp.elements[1].color = (0.60, 0.58, 0.54, 1.0)
    nt_c.links.new(tc_c.outputs["Object"], noise_c.inputs["Vector"])
    nt_c.links.new(noise_c.outputs["Fac"], ramp_c.inputs["Fac"])
    nt_c.links.new(ramp_c.outputs["Color"], bsdf_c.inputs["Base Color"])
    mats["crosswalk"] = cross

    mats["wood"] = cr.create_pbr_material("PierWood", (0.24, 0.14, 0.07), roughness=0.78, specular=0.15)
    mats["ivory"] = cr.create_pbr_material("IvoryInk", (0.92, 0.90, 0.86), roughness=0.4)
    mats["card_dark"] = cr.create_pbr_material("CardDeckDark", (0.06, 0.065, 0.08), roughness=0.88, specular=0.10)
    mats["gold_logo"] = cr.create_pbr_material(
        "GoldLogo", (0.94, 0.74, 0.24), roughness=0.22, metallic=0.45, emission_color=(0.95, 0.75, 0.25), emission_strength=0.35
    )
    mats["brass_logo"] = cr.create_pbr_material(
        "BrushedBrassLogo", (0.88, 0.67, 0.22), roughness=0.22, metallic=0.90, specular=0.65
    )
    _add_ao_contact(mats["brass_logo"], distance=0.18, strength=0.45)
    mats["gold_underglow"] = cr.create_pbr_material(
        "GoldUnderglow", (1.0, 0.76, 0.28), roughness=0.35, emission_color=(1.0, 0.74, 0.24), emission_strength=0.95
    )
    mats["bronze_plaque"] = cr.create_pbr_material(
        "BronzeSlatePlaque", (0.042, 0.040, 0.046), roughness=0.48, metallic=0.32, specular=0.25
    )
    _add_ao_contact(mats["bronze_plaque"], distance=0.28, strength=0.65)
    # Soft warm amber globe (no blown-out white hotspot)
    mats["bulb"] = cr.create_pbr_material(
        "WarmBulb", (1.0, 0.78, 0.42), roughness=0.25, emission_color=(1.0, 0.75, 0.35), emission_strength=1.15
    )

    # 1. Zone Populaire (Trottoir Bas: sombre, use & patine par double Noise, Roughness 0.65-0.90)
    pop = cr.create_pbr_material("ZonePopulaireMat", (0.09, 0.088, 0.092), roughness=0.78, specular=0.10)
    nt_p = pop.node_tree
    bsdf_p = nt_p.nodes.get("Principled BSDF")
    tc_p = nt_p.nodes.new("ShaderNodeNewGeometry")
    n_fine = nt_p.nodes.new("ShaderNodeTexNoise")
    n_fine.inputs["Scale"].default_value = 32.0
    n_fine.inputs["Detail"].default_value = 8.0
    n_wear = nt_p.nodes.new("ShaderNodeTexNoise")
    n_wear.inputs["Scale"].default_value = 3.5
    n_wear.inputs["Detail"].default_value = 5.0
    mix_p = nt_p.nodes.new("ShaderNodeMix")
    mix_p.data_type = "FLOAT"
    mix_p.inputs["Factor"].default_value = 0.45
    ramp_col_p = nt_p.nodes.new("ShaderNodeValToRGB")
    ramp_col_p.color_ramp.elements[0].position = 0.25
    ramp_col_p.color_ramp.elements[0].color = (0.055, 0.055, 0.058, 1.0)
    ramp_col_p.color_ramp.elements[1].position = 0.78
    ramp_col_p.color_ramp.elements[1].color = (0.115, 0.110, 0.106, 1.0)
    ramp_r_p = nt_p.nodes.new("ShaderNodeValToRGB")
    ramp_r_p.color_ramp.elements[0].position = 0.2
    ramp_r_p.color_ramp.elements[0].color = (0.65, 0.65, 0.65, 1.0)
    ramp_r_p.color_ramp.elements[1].position = 0.8
    ramp_r_p.color_ramp.elements[1].color = (0.90, 0.90, 0.90, 1.0)
    bump_p = nt_p.nodes.new("ShaderNodeBump")
    bump_p.inputs["Strength"].default_value = 0.22
    bump_p.inputs["Distance"].default_value = 0.015
    nt_p.links.new(tc_p.outputs["Position"], n_fine.inputs["Vector"])
    nt_p.links.new(tc_p.outputs["Position"], n_wear.inputs["Vector"])
    nt_p.links.new(n_fine.outputs["Fac"], mix_p.inputs[2])
    nt_p.links.new(n_wear.outputs["Fac"], mix_p.inputs[3])
    nt_p.links.new(mix_p.outputs[0], ramp_col_p.inputs["Fac"])
    nt_p.links.new(n_wear.outputs["Fac"], ramp_r_p.inputs["Fac"])
    nt_p.links.new(ramp_col_p.outputs["Color"], bsdf_p.inputs["Base Color"])
    nt_p.links.new(ramp_r_p.outputs["Color"], bsdf_p.inputs["Roughness"])
    nt_p.links.new(mix_p.outputs[0], bump_p.inputs["Height"])
    nt_p.links.new(bump_p.outputs["Normal"], bsdf_p.inputs["Normal"])
    _add_ao_contact(pop, distance=0.40, strength=0.72)
    mats["sidewalk_pop"] = pop

    # 2. Zone Centrale & Festif (Place centrale + rues gauche & haut: paves carres reguliers Brick + Noise)
    plaza = cr.create_pbr_material("ZoneFestifPavesMat", (0.18, 0.165, 0.15), roughness=0.72, specular=0.14)
    nt = plaza.node_tree
    bsdf = nt.nodes.get("Principled BSDF")
    tc = nt.nodes.new("ShaderNodeNewGeometry")
    brick = nt.nodes.new("ShaderNodeTexBrick")
    brick.offset = 0.5
    brick.inputs["Scale"].default_value = 1.0
    brick.inputs["Mortar Size"].default_value = 0.016
    brick.inputs["Mortar Smooth"].default_value = 0.25
    brick.inputs["Brick Width"].default_value = 0.15
    brick.inputs["Row Height"].default_value = 0.15
    brick.inputs["Color1"].default_value = (0.19, 0.175, 0.158, 1.0)
    brick.inputs["Color2"].default_value = (0.25, 0.23, 0.205, 1.0)
    brick.inputs["Mortar"].default_value = (0.075, 0.07, 0.068, 1.0)
    n_pave = nt.nodes.new("ShaderNodeTexNoise")
    n_pave.inputs["Scale"].default_value = 7.0
    n_pave.inputs["Detail"].default_value = 4.0
    mix_f = nt.nodes.new("ShaderNodeMix")
    mix_f.data_type = "RGBA"
    mix_f.blend_type = "MULTIPLY"
    mix_f.inputs["Factor"].default_value = 0.22
    ramp_n_f = nt.nodes.new("ShaderNodeValToRGB")
    ramp_n_f.color_ramp.elements[0].color = (0.76, 0.74, 0.72, 1.0)
    ramp_n_f.color_ramp.elements[1].color = (1.0, 0.98, 0.95, 1.0)
    bump = nt.nodes.new("ShaderNodeBump")
    bump.inputs["Strength"].default_value = 0.34
    bump.inputs["Distance"].default_value = 0.02
    nt.links.new(tc.outputs["Position"], brick.inputs["Vector"])
    nt.links.new(tc.outputs["Position"], n_pave.inputs["Vector"])
    nt.links.new(n_pave.outputs["Fac"], ramp_n_f.inputs["Fac"])
    nt.links.new(brick.outputs["Color"], mix_f.inputs[6])
    nt.links.new(ramp_n_f.outputs["Color"], mix_f.inputs[7])
    nt.links.new(mix_f.outputs[2], bsdf.inputs["Base Color"])
    nt.links.new(brick.outputs["Fac"], bump.inputs["Height"])
    nt.links.new(bump.outputs["Normal"], bsdf.inputs["Normal"])
    _add_ao_contact(plaza, distance=0.40, strength=0.68)
    mats["plaza"] = plaza
    mats["sidewalk_festif"] = plaza

    # 3. Zone VIP / Marina / Luxe (Droite: grand dallage travertin/pierre claire, joints fins, satin 0.38)
    vip = cr.create_pbr_material("ZoneVIPTravertinMat", (0.52, 0.48, 0.42), roughness=0.38, specular=0.42)
    nt_v = vip.node_tree
    bsdf_v = nt_v.nodes.get("Principled BSDF")
    tc_v = nt_v.nodes.new("ShaderNodeNewGeometry")
    brick_v = nt_v.nodes.new("ShaderNodeTexBrick")
    brick_v.offset = 0.0
    brick_v.inputs["Scale"].default_value = 1.0
    brick_v.inputs["Mortar Size"].default_value = 0.010
    brick_v.inputs["Mortar Smooth"].default_value = 0.15
    brick_v.inputs["Brick Width"].default_value = 0.34
    brick_v.inputs["Row Height"].default_value = 0.24
    brick_v.inputs["Color1"].default_value = (0.48, 0.445, 0.385, 1.0)
    brick_v.inputs["Color2"].default_value = (0.58, 0.54, 0.47, 1.0)
    brick_v.inputs["Mortar"].default_value = (0.28, 0.255, 0.225, 1.0)
    n_vein = nt_v.nodes.new("ShaderNodeTexNoise")
    n_vein.inputs["Scale"].default_value = 5.5
    n_vein.inputs["Detail"].default_value = 6.0
    mix_v = nt_v.nodes.new("ShaderNodeMix")
    mix_v.data_type = "RGBA"
    mix_v.blend_type = "MULTIPLY"
    mix_v.inputs["Factor"].default_value = 0.14
    ramp_v = nt_v.nodes.new("ShaderNodeValToRGB")
    ramp_v.color_ramp.elements[0].color = (0.85, 0.83, 0.80, 1.0)
    ramp_v.color_ramp.elements[1].color = (1.0, 0.99, 0.97, 1.0)
    ramp_rv = nt_v.nodes.new("ShaderNodeValToRGB")
    ramp_rv.color_ramp.elements[0].color = (0.34, 0.34, 0.34, 1.0)
    ramp_rv.color_ramp.elements[1].color = (0.44, 0.44, 0.44, 1.0)
    bump_v = nt_v.nodes.new("ShaderNodeBump")
    bump_v.inputs["Strength"].default_value = 0.15
    bump_v.inputs["Distance"].default_value = 0.01
    nt_v.links.new(tc_v.outputs["Position"], brick_v.inputs["Vector"])
    nt_v.links.new(tc_v.outputs["Position"], n_vein.inputs["Vector"])
    nt_v.links.new(n_vein.outputs["Fac"], ramp_v.inputs["Fac"])
    nt_v.links.new(n_vein.outputs["Fac"], ramp_rv.inputs["Fac"])
    nt_v.links.new(brick_v.outputs["Color"], mix_v.inputs[6])
    nt_v.links.new(ramp_v.outputs["Color"], mix_v.inputs[7])
    nt_v.links.new(mix_v.outputs[2], bsdf_v.inputs["Base Color"])
    nt_v.links.new(ramp_rv.outputs["Color"], bsdf_v.inputs["Roughness"])
    nt_v.links.new(brick_v.outputs["Fac"], bump_v.inputs["Height"])
    nt_v.links.new(bump_v.outputs["Normal"], bsdf_v.inputs["Normal"])
    _add_ao_contact(vip, distance=0.35, strength=0.55)
    mats["sidewalk_vip"] = vip

    # Map world X directly: <= 3.44 dry golden sand -> 3.78 foam -> >= 4.14 deep turquoise water
    coast = cr.create_pbr_material("CoastalBeachWater", (0.65, 0.52, 0.34), roughness=0.5)
    nt_cw = coast.node_tree
    bsdf_cw = nt_cw.nodes.get("Principled BSDF")
    tc_cw = nt_cw.nodes.new("ShaderNodeNewGeometry")
    sep_cw = nt_cw.nodes.new("ShaderNodeSeparateXYZ")
    noise_cw = nt_cw.nodes.new("ShaderNodeTexNoise")
    noise_cw.inputs["Scale"].default_value = 2.6
    noise_cw.inputs["Detail"].default_value = 5.0
    # Perturb world X slightly for organic curved shoreline waves
    math_add = nt_cw.nodes.new("ShaderNodeMath")
    math_add.operation = "ADD"
    math_mul = nt_cw.nodes.new("ShaderNodeMath")
    math_mul.operation = "MULTIPLY"
    math_mul.inputs[1].default_value = 0.20

    map_r = nt_cw.nodes.new("ShaderNodeMapRange")
    map_r.inputs["From Min"].default_value = 3.44
    map_r.inputs["From Max"].default_value = 4.14

    col_ramp = nt_cw.nodes.new("ShaderNodeValToRGB")
    el0 = col_ramp.color_ramp.elements[0]
    el0.position = 0.0
    el0.color = (0.76, 0.63, 0.43, 1.0)  # Dry golden sand
    el1 = col_ramp.color_ramp.elements[1]
    el1.position = 1.0
    el1.color = (0.02, 0.22, 0.32, 1.0)  # Rich deep turquoise water
    e_wet = col_ramp.color_ramp.elements.new(0.40)
    e_wet.color = (0.52, 0.42, 0.28, 1.0)  # Wet shoreline sand
    e_foam = col_ramp.color_ramp.elements.new(0.49)
    e_foam.color = (0.84, 0.93, 0.95, 1.0)  # Crisp shoreline seafoam
    e_turq = col_ramp.color_ramp.elements.new(0.62)
    e_turq.color = (0.06, 0.56, 0.60, 1.0)  # Vibrant shallow turquoise water

    rough_ramp = nt_cw.nodes.new("ShaderNodeValToRGB")
    rough_ramp.color_ramp.elements[0].position = 0.42
    rough_ramp.color_ramp.elements[0].color = (0.94, 0.94, 0.94, 1.0)  # Matte sand
    rough_ramp.color_ramp.elements[1].position = 0.56
    rough_ramp.color_ramp.elements[1].color = (0.06, 0.06, 0.06, 1.0)  # Glossy water

    bump_cw = nt_cw.nodes.new("ShaderNodeBump")
    bump_cw.inputs["Strength"].default_value = 0.24
    bump_cw.inputs["Distance"].default_value = 0.02

    nt_cw.links.new(tc_cw.outputs["Position"], sep_cw.inputs["Vector"])
    nt_cw.links.new(tc_cw.outputs["Position"], noise_cw.inputs["Vector"])
    nt_cw.links.new(noise_cw.outputs["Fac"], math_mul.inputs[0])
    nt_cw.links.new(sep_cw.outputs["X"], math_add.inputs[0])
    nt_cw.links.new(math_mul.outputs["Value"], math_add.inputs[1])
    nt_cw.links.new(math_add.outputs["Value"], map_r.inputs["Value"])
    nt_cw.links.new(map_r.outputs["Result"], col_ramp.inputs["Fac"])
    nt_cw.links.new(map_r.outputs["Result"], rough_ramp.inputs["Fac"])
    nt_cw.links.new(col_ramp.outputs["Color"], bsdf_cw.inputs["Base Color"])
    nt_cw.links.new(rough_ramp.outputs["Color"], bsdf_cw.inputs["Roughness"])
    nt_cw.links.new(noise_cw.outputs["Fac"], bump_cw.inputs["Height"])
    nt_cw.links.new(bump_cw.outputs["Normal"], bsdf_cw.inputs["Normal"])
    mats["coast"] = coast

    # Glossy Turquoise Water for Fountain Basins & Port
    mats["fountain_water"] = cr.create_pbr_material(
        "FountainWater", (0.06, 0.52, 0.58), roughness=0.05, specular=0.75, emission_color=(0.04, 0.35, 0.42), emission_strength=0.18
    )
    mats["sand_pure"] = cr.create_pbr_material("SandPure", (0.72, 0.59, 0.40), roughness=0.94, specular=0.06)
    return mats


def build_board(
    test_only: bool = False,
    desktop_4k: bool = False,
    top_view: bool = False,
    desktop_ingame: bool = False,
    export_4k_8angles: bool = False,
):
    cr.reset_scene()
    if top_view:
        cr.configure_render(engine="CYCLES", width=2160, height=2160, samples=72, webp_quality=95)
    elif desktop_4k or export_4k_8angles:
        cr.configure_render(engine="CYCLES", width=3840, height=2160, samples=72, webp_quality=85)
    elif desktop_ingame:
        cr.configure_render(engine="CYCLES", width=1920, height=1080, samples=56, webp_quality=95)
    else:
        cr.configure_render(engine="CYCLES", width=1920, height=1080, samples=56, webp_quality=92)
    cr.setup_warm_studio_lighting(target=(0.0, 0.0, 0.0), scale=1.4, key_energy=1350.0, fill_energy=420.0, rim_energy=850.0)
    _setup_midnight_gradient_world()

    # Main warm directional golden-hour key Sun (soft shadows, crisp architectural facade relief)
    sun_data = bpy.data.lights.new(name="GoldenHourSun", type="SUN")
    sun_data.energy = 1.65
    sun_data.color = (1.0, 0.87, 0.68)
    sun_data.angle = math.radians(12.0)
    sun_obj = bpy.data.objects.new(name="GoldenHourSun", object_data=sun_data)
    bpy.context.scene.collection.objects.link(sun_obj)
    sun_obj.rotation_euler = (math.radians(52.0), math.radians(-18.0), math.radians(-28.0))

    mats = _create_urban_materials()
    fam_mats = {k: cr.create_pbr_material(f"Fam_{k}", v, roughness=0.35) for k, v in FAMILIES.items()}

    # 1. Slim Dark Slate Board Frame (#12161E) + Brushed Brass Borders (#C59B43) & 40 Tiles
    _make_box("BoardBase", TOTAL_S + 0.26, TOTAL_S + 0.26, 0.22, (0, 0, -0.11), mats["slate_frame"], bevel=0.020)
    _make_box("BrassOuterTrim", TOTAL_S + 0.31, TOTAL_S + 0.31, 0.036, (0, 0, -0.024), mats["brass_frame"], bevel=0.010)
    _make_box("CityGround", INNER_S - 0.1, INNER_S - 0.1, 0.04, (0, 0, 0.02), mats["asphalt"], bevel=0.01)

    # Fine brushed-brass inner inlay framing the 40-tile perimeter against the central 3D city
    inlay_off = INNER_S / 2.0 - 0.006
    inlay_len = INNER_S + 0.012
    for i_name, ix, iy, iw, ih in [
        ("BrassInner_S", 0.0, -inlay_off, inlay_len, 0.022),
        ("BrassInner_N", 0.0, inlay_off, inlay_len, 0.022),
        ("BrassInner_W", -inlay_off, 0.0, 0.022, inlay_len),
        ("BrassInner_E", inlay_off, 0.0, 0.022, inlay_len),
    ]:
        _make_box(i_name, iw, ih, 0.014, (ix, iy, 0.043), mats["brass_frame"], bevel=0.003)

    tiles_data = []
    for idx, (cx, cy, tw, th, rz) in enumerate(_tile_coords()):
        t = TILES[idx]
        _make_box(f"Tile_{idx:02d}", tw, th, 0.06, (cx, cy, 0.03), mats["tile"], bevel=0.015)
        cos_r, sin_r = math.cos(rz), math.sin(rz)
        if t["family"]:
            off = TILE_D / 2.0 - 0.15
            wx = cx - off * sin_r
            wy = cy + off * cos_r
            bw = TILE_W * 0.88 if abs(cos_r) > 0.5 else 0.22
            bh = 0.22 if abs(cos_r) > 0.5 else TILE_W * 0.88
            _make_box(f"Header_{idx:02d}", bw, bh, 0.012, (wx, wy, 0.062), fam_mats[t["family"]], bevel=0.004)
        _add_text(f"Txt_{idx:02d}", t["name"], (cx, cy, 0.063), rz, 0.11 if t["type"] != "corner" else 0.13, mats["ivory"])
        tiles_data.append({"id": idx, "name": t["name"].replace("\n", " "), "world_pos": (cx, cy, 0.07)})

    # 2. Anchored Sidewalks with 3 Procedural Wealth-Tier Materials (Populaire / Festif / VIP Travertin)
    for s_name, sx, sy, lx, ly, s_mat in [
        ("Sidewalk_Bottom", 7.64, 1.62, -0.43, -3.37, mats["sidewalk_pop"]),
        ("Sidewalk_Left", 1.62, 4.68, -3.55, -0.24, mats["sidewalk_festif"]),
        ("Sidewalk_Top", 6.09, 1.55, -1.105, 3.35, mats["sidewalk_festif"]),
        ("Sidewalk_Right", 0.98, 4.08, 3.04, 0.00, mats["sidewalk_vip"]),
    ]:
        _make_box(f"{s_name}_Curb", sx + 0.12, sy + 0.12, 0.018, (lx, ly, 0.044), mats["curb"], bevel=0.008)
        _make_box(s_name, sx, sy, 0.024, (lx, ly, 0.050), s_mat, bevel=0.012)

    bpy.ops.mesh.primitive_cylinder_add(vertices=64, radius=1.82, depth=0.032, location=(0.0, 0.0, 0.05))
    plaza = bpy.context.active_object
    plaza.name = "CentralPlaza"
    plaza.data.materials.append(mats["plaza"])
    cr.add_bevel_modifier(plaza, width=0.012, segments=2)

    # Thinner, worn off-white crosswalk stripes around all 4 plaza approaches
    for ax, ay, horiz in [(0.0, -2.16, True), (0.0, 2.16, True), (-2.16, 0.0, False), (2.16, 0.0, False)]:
        for s_i in range(-3, 4):
            sx = ax + (s_i * 0.18 if horiz else 0.0)
            sy = ay + (0.0 if horiz else s_i * 0.18)
            _make_box(f"CW_{ax}_{ay}_{s_i}", 0.065 if horiz else 0.42, 0.42 if horiz else 0.065, 0.005, (sx, sy, 0.043), mats["crosswalk"], bevel=0.0)

    # Road lane dashes along all 4 unbroken avenues
    for r_i in range(-7, 8):
        pos = r_i * 0.36
        if 0.72 < abs(pos) < 2.25:
            _make_box(f"Dash_B_{r_i}", 0.18, 0.035, 0.004, (pos, -2.18, 0.043), mats["crosswalk"], bevel=0.0)
            _make_box(f"Dash_T_{r_i}", 0.18, 0.035, 0.004, (pos, 2.18, 0.043), mats["crosswalk"], bevel=0.0)
            _make_box(f"Dash_L_{r_i}", 0.035, 0.18, 0.004, (-2.18, pos, 0.043), mats["crosswalk"], bevel=0.0)
            _make_box(f"Dash_R_{r_i}", 0.035, 0.18, 0.004, (2.18, pos, 0.043), mats["crosswalk"], bevel=0.0)

    # Shifted card decks symmetrically around the +45% enlarged central logo with crisp clearance
    for cname, cloc, crot, label in [
        ("Deck_Chance", (-1.44, 0.34, 0.088), 0.42, "COUP DE\nCHANCE"),
        ("Deck_Soiree", (1.44, -0.34, 0.088), 0.42, "SOIRÉE\nARROSÉE"),
    ]:
        d_trim = _make_box(f"{cname}_Trim", 0.46, 0.66, 0.055, cloc, mats["gold"], bevel=0.01)
        d_trim.rotation_euler = (0.0, 0.0, crot)
        d_top = _make_box(cname, 0.40, 0.60, 0.016, (cloc[0], cloc[1], cloc[2] + 0.032), mats["card_dark"], bevel=0.004)
        d_top.rotation_euler = (0.0, 0.0, crot)
        _add_text(f"{cname}_Txt", label, (cloc[0], cloc[1], cloc[2] + 0.044), crot, 0.068, mats["gold_logo"], extrude=0.004)

    # 3. Seamless Coastal Sand Beach + Turquoise Water (aligned via world Geometry.Position & GLOBAL displace)
    _make_displaced_grid("Beach_TopCove", 1.50, 1.84, (2.75, 3.43, 0.050), mats["coast"], cuts=36, tex_scale=0.42, strength=0.022)
    _make_displaced_grid("Water_TopRightGap", 0.90, 0.48, (3.08, 2.28, 0.050), mats["coast"], cuts=20, tex_scale=0.42, strength=0.022)
    _make_displaced_grid("Water_EastLagoon", 0.85, 8.70, (3.925, 0.0, 0.050), mats["coast"], cuts=48, tex_scale=0.42, strength=0.022)
    _make_displaced_grid("Beach_PortBay", 0.14, 1.84, (3.47, -3.43, 0.050), mats["coast"], cuts=16, tex_scale=0.42, strength=0.022)
    _make_displaced_grid("Water_BayFill", 0.95, 0.48, (3.025, -2.28, 0.050), mats["coast"], cuts=20, tex_scale=0.42, strength=0.022)

    # Stone seawall & coastal promenade curbs separating urban avenues from sandy coves (stopping at Sidewalk_Right edge)
    _make_box("CoastCurb_TopBeach", 0.12, 1.84, 0.046, (2.00, 3.43, 0.058), mats["curb"], bevel=0.010)
    _make_box("CoastCurb_TopRoad", 0.68, 0.12, 0.046, (2.28, 2.51, 0.058), mats["curb"], bevel=0.010)
    _make_box("CoastCurb_PortLeft", 0.12, 1.84, 0.046, (3.39, -3.43, 0.058), mats["curb"], bevel=0.010)
    _make_box("CoastCurb_PortRoad", 0.16, 0.12, 0.046, (3.46, -2.51, 0.058), mats["curb"], bevel=0.010)

    # Wooden slatted pier anchored to coastal seawall/sand & extending over turquoise water beside the yacht
    for p_i in range(5):
        _make_box(f"PierPlank_{p_i}", 0.14, 0.36, 0.028, (3.44 + p_i * 0.15, -2.92, 0.080), mats["wood"], bevel=0.004)
    for px, py in [(3.48, -2.76), (3.48, -3.08), (3.80, -2.76), (3.80, -3.08), (4.04, -2.76), (4.04, -3.08)]:
        _make_box(f"PierPost_{px}_{py}", 0.05, 0.05, 0.09, (px, py, 0.058), mats["wood"], bevel=0.005)

    # Circular Helipad strictly opposite tile "Hélicoptère Privé" (y = 0.00, right VIP promenade)
    bpy.ops.mesh.primitive_cylinder_add(vertices=48, radius=0.44, depth=0.03, location=(3.04, 0.00, 0.064))
    bpy.context.active_object.data.materials.append(mats["sidewalk_vip"])
    bpy.ops.mesh.primitive_torus_add(major_radius=0.37, minor_radius=0.015, major_segments=48, minor_segments=8, location=(3.04, 0.00, 0.080))
    bpy.context.active_object.data.materials.append(mats["gold"])
    _add_text("Helipad_H", "H", (3.04, 0.00, 0.081), 0.0, 0.30, mats["gold"])

    # Cohesive entrance terrace extending Karaoke toward the central VTC plaza (clear of station_vtc at x=-0.42)
    _make_box("Terrace_Karaoke_Curb", 0.36, 1.24, 0.014, (-0.69, 3.28, 0.056), mats["curb"], bevel=0.005)
    _make_box("Terrace_Karaoke_Deck", 0.32, 1.18, 0.016, (-0.69, 3.28, 0.057), mats["sidewalk_vip"], bevel=0.005)

    # Architectural rear facade dressing on Club Electro (-Y wall at y=2.73) so it blends cleanly without looking boxy or cut off
    _make_box("ClubElectro_RearPlinth", 1.27, 0.07, 0.14, (1.24, 2.730, 0.120), mats["curb"], bevel=0.006)
    _make_box("ClubElectro_RearCornice", 1.30, 0.09, 0.055, (1.24, 2.724, 0.995), mats["curb"], bevel=0.008)
    _make_box("ClubElectro_RearBrassFillet", 1.31, 0.095, 0.014, (1.24, 2.723, 0.962), mats["brass_frame"], bevel=0.003)
    _make_box("ClubElectro_RearDoorFrame", 0.38, 0.04, 0.36, (1.24, 2.726, 0.235), mats["brass_frame"], bevel=0.004)
    _make_box("ClubElectro_RearDoor", 0.34, 0.045, 0.34, (1.24, 2.722, 0.230), mats["bronze_plaque"], bevel=0.004)
    _make_box("ClubElectro_RearAwning", 0.48, 0.14, 0.036, (1.24, 2.668, 0.435), mats["bronze_plaque"], bevel=0.008)
    for sc_x in (1.01, 1.47):
        _make_box(f"ClubElectro_RearSconce_{sc_x}", 0.032, 0.028, 0.052, (sc_x, 2.716, 0.34), mats["bulb"], bevel=0.005)

    # Slim beveled slate-brass plinth cleanly elevating enlarged central logo above plaza pavers (zero Z-fighting)
    _make_box("Logo_Base_Plinth", 1.72, 0.88, 0.008, (0.0, -0.44, 0.066), mats["bronze_plaque"], bevel=0.004)
    _make_box("Logo_Base_BrassRim", 1.76, 0.92, 0.005, (0.0, -0.44, 0.065), mats["brass_frame"], bevel=0.003)

    # 4. Import All Main Buildings, Stations, Emblem & Hero Vehicles (100% outward-facing toward Monopoly tiles)
    placements = [
        ("landmark_fontaine.glb", (0.0, 0.96, 0.058), 0.85, 0.0, None),
        ("logo_soif_de_pouvoir.glb", (0.0, -0.44, 0.070), 0.098, 0.0, None),
        ("bld_kiosque_presse.glb", (-1.42, -0.98, 0.058), 0.60, 0.4, None),
        # Moving traffic & parked food truck well clear of central crosswalk (0, -2.16)
        ("veh_taxi_vintage.glb", (-1.42, -2.26, 0.039), 0.28, 0.0, None),
        ("veh_food_truck.glb", (1.32, -2.46, 0.039), 0.36, 0.0, None),
        # Bottom Street (100% outward facing -Y toward Bottom tiles; ZERO Salle d'Arcade on bottom row; plinths sunken)
        ("bld_commissariat_police.glb", (-3.78, -3.44, 0.050), 0.78, 0.0, None),
        ("bld_bar_tabac_pmu.glb", (-2.55, -3.32, 0.014), 1.24, 0.0, None),
        ("bld_pmu_coin.glb", (-1.22, -3.34, 0.048), 1.18, 0.0, None),
        ("station_noctilien.glb", (0.00, -3.38, 0.018), 0.62, 0.0, None),
        ("bld_baraque_frites.glb", (1.82, -3.34, 0.048), 0.86, 0.0, None),
        ("bld_kebab.glb", (2.90, -3.34, 0.020), 1.18, 0.0, None),
        # Left Street (100% outward facing -X = -pi/2 toward Left tiles; Trottinette Electrique at center y = 0.00)
        ("bld_irish_pub.glb", (-3.38, -1.96, 0.020), 1.10, -math.pi / 2, None),
        ("bld_boulangerie.glb", (-3.38, -0.96, 0.046), 0.96, -math.pi / 2, None),
        ("station_trottinettes.glb", (-3.56, 0.00, 0.020), 0.65, -math.pi / 2, None),
        ("bld_rooftop_bar.glb", (-3.40, 1.28, 0.048), 1.28, -math.pi / 2, None),
        # Top Street (100% outward facing +Y toward Top tiles; v1.1 refined Karaoke & Club Electro alignment/proportions)
        ("bld_salle_arcade.glb", (-3.50, 3.32, 0.044), 0.84, math.pi, None, (1.08, 1.06, 1.0)),
        ("bld_karaoke.glb", (-1.76, 3.28, 0.006), 1.28, -math.pi / 2, 0.048, (1.05, 1.46, 1.04)),
        ("station_vtc.glb", (0.00, 3.32, -0.008), 0.72, math.pi, 0.052),
        ("bld_club_electro.glb", (1.24, 3.28, 0.004), 1.08, -math.pi / 2, 0.048, (1.04, 1.08, 0.98)),
        ("bld_bar_plage.glb", (2.70, 3.36, -0.038), 0.92, math.pi, 0.048, (1.04, 1.06, 1.02)),
        # Right Street & Coastal VIP Marina (100% outward facing +X = +pi/2 toward Right tiles; Helicopter on y=0.00)
        ("bld_theatre_casino.glb", (2.98, 1.36, 0.050), 1.05, math.pi / 2, None),
        ("veh_helicoptere.glb", (3.04, 0.00, 0.078), 0.28, math.pi / 2, None),
        ("bld_palace_hotel.glb", (2.98, -1.38, 0.032), 1.12, math.pi / 2, None),
        ("veh_yacht_luxe.glb", (3.86, -2.42, 0.042), 0.40, 0.0, None),
        ("bld_cabane_ile_vip.glb", (3.70, -3.90, 0.038), 0.56, -0.5, None),
    ]

    def _decimate_mesh_obj(mesh_obj, target_polys: int):
        if not mesh_obj or mesh_obj.type != "MESH" or not mesh_obj.data:
            return
        n_polys = len(mesh_obj.data.polygons)
        if n_polys <= target_polys:
            return
        ratio = max(0.04, min(1.0, target_polys / float(n_polys)))
        bpy.ops.object.select_all(action="DESELECT")
        mesh_obj.select_set(True)
        bpy.context.view_layer.objects.active = mesh_obj
        mod = mesh_obj.modifiers.new(name="AutoDecimate", type="DECIMATE")
        mod.decimate_type = "COLLAPSE"
        mod.ratio = ratio
        bpy.ops.object.modifier_apply(modifier=mod.name)

    import bmesh
    for idx, spec in enumerate(placements):
        fname, loc, h, rz, trim_z = spec[:5]
        sx, sy, sz = spec[5] if len(spec) > 5 else (1.0, 1.0, 1.0)
        p = _resolve_glb(fname)
        if p.exists():
            root_obj = cr.import_glb(p, location=loc, rotation=(0.0, 0.0, rz), target_height=h, name=f"City_{idx}_{p.stem}")
            if (sx, sy, sz) != (1.0, 1.0, 1.0):
                root_obj.scale = (root_obj.scale[0] * sx, root_obj.scale[1] * sy, root_obj.scale[2] * sz)
                bpy.context.view_layer.update()
            target_polys = 60000 if fname == "logo_soif_de_pouvoir.glb" else 36000
            for child in [root_obj] + list(root_obj.children_recursive):
                if trim_z is not None and child.type == "MESH" and child.data and len(child.data.polygons) > 0:
                    bpy.context.view_layer.update()
                    bm = bmesh.new()
                    bm.from_mesh(child.data)
                    mw = child.matrix_world
                    to_del = [f for f in bm.faces if all((mw @ v.co).z < trim_z for v in f.verts)]
                    if to_del:
                        bmesh.ops.delete(bm, geom=to_del, context="FACES")
                        bm.to_mesh(child.data)
                        child.data.update()
                    bm.free()
                if p.parent != SOIF_GLB_OPT:
                    _decimate_mesh_obj(child, target_polys)

    # 5. Linked Instancing (Alt+D equivalent) for all 25 Modular Props & Foliage
    def _spawn_prop_instances(fname: str, base_height: float, instances: list[tuple]):
        """Load prop once at `base_height`, then spawn linked mesh instances (`loc`, `rot_z`, optional `scale_mult`)."""
        p = _resolve_glb(fname)
        if not p.exists() or not instances:
            return
        root_obj = cr.import_glb(p, location=(0.0, 0.0, 0.0), target_height=base_height, name=f"Master_{p.stem}")
        meshes = [o for o in [root_obj] + list(root_obj.children_recursive) if o.type == "MESH" and len(o.data.vertices) > 0]
        if not meshes:
            return
        master = meshes[0]
        if p.parent != SOIF_GLB_OPT:
            _decimate_mesh_obj(master, 8000)
        bpy.ops.object.select_all(action="DESELECT")
        master.select_set(True)
        bpy.context.view_layer.objects.active = master
        bpy.ops.object.parent_clear(type="CLEAR_KEEP_TRANSFORM")
        bpy.ops.object.transform_apply(location=True, rotation=True, scale=True)
        if root_obj != master:
            bpy.data.objects.remove(root_obj, do_unlink=True)

        stem_tag = p.stem
        for idx, spec in enumerate(instances):
            loc, rz = spec[0], spec[1]
            s_mult = spec[2] if len(spec) > 2 else 1.0
            obj = master if idx == 0 else master.copy()  # Shares mesh datablock (Alt+D instancing)
            if idx > 0:
                bpy.context.scene.collection.objects.link(obj)
            obj.name = f"Prop_{stem_tag}_{idx:02d}"
            obj.location = loc
            obj.rotation_euler = (0.0, 0.0, rz)
            obj.scale = (s_mult, s_mult, s_mult)

    # 5A. Zone Plage, Marina & Ponton (palmiers sans collision avec la cabane, transats, bouee, surf, bitte d'amarrage)
    _spawn_prop_instances("prop_palmier_grand.glb", 0.62, [
        ((2.06, 2.72, 0.048), 0.4, 1.05),
        ((2.06, 4.02, 0.048), 2.1, 0.92),
        ((3.46, -4.16, 0.048), 1.2, 0.88),
    ])
    _spawn_prop_instances("prop_palmier_petit.glb", 0.44, [
        ((2.68, 3.92, 0.048), -1.1, 1.0),
        ((3.98, -4.14, 0.048), 0.8, 0.88),
        ((1.88, 3.96, 0.048), 2.5, 0.90),
    ])
    _spawn_prop_instances("prop_palmier_tonneau.glb", 0.30, [
        ((2.06, 3.38, 0.048), 0.3, 1.0),
        ((3.46, -2.66, 0.048), -0.4, 0.95),
        ((3.40, 1.72, 0.060), 0.9, 0.95),
        ((3.40, -1.62, 0.060), -1.2, 0.95),
    ])
    _spawn_prop_instances("prop_transat_plage.glb", 0.14, [
        ((2.95, 3.68, 0.048), -0.35, 1.0),
        ((2.95, 3.32, 0.048), -0.40, 1.0),
    ])
    _spawn_prop_instances("prop_chilienne_plage.glb", 0.15, [
        ((2.68, 2.82, 0.048), -0.60, 1.0),
        ((3.48, -3.44, 0.048), -0.45, 0.95),
    ])
    _spawn_prop_instances("prop_parasol_plage.glb", 0.34, [
        ((2.86, 3.50, 0.048), 0.4, 1.0),
        ((2.78, 2.88, 0.048), 1.9, 0.95),
        ((3.52, -3.55, 0.048), -0.7, 0.90),
    ])
    _spawn_prop_instances("prop_table_cocktails_plage.glb", 0.13, [
        ((2.86, 3.12, 0.048), 0.3, 1.0),
        ((3.56, -3.38, 0.048), 1.1, 0.95),
    ])
    _spawn_prop_instances("prop_panier_plage.glb", 0.12, [
        ((2.62, 3.04, 0.048), 0.5, 1.0),
        ((3.52, -4.08, 0.048), -0.4, 0.95),
    ])
    _spawn_prop_instances("prop_glaciere_plage.glb", 0.10, [
        ((2.75, 3.18, 0.048), -0.2, 1.0),
        ((3.46, -3.96, 0.048), 0.6, 0.95),
    ])
    _spawn_prop_instances("prop_tongs_plage.glb", 0.025, [
        ((2.84, 3.74, 0.048), -0.5, 1.0),
        ((3.54, -3.48, 0.048), 0.4, 1.0),
    ])
    _spawn_prop_instances("prop_bouee_sauvetage.glb", 0.28, [
        ((3.46, -2.68, 0.052), -0.4, 0.95),
    ])
    _spawn_prop_instances("prop_planche_surf.glb", 0.26, [
        ((3.46, -3.14, 0.052), 0.35, 0.95),
        ((2.06, 2.86, 0.048), -0.75, 0.95),
    ])
    _spawn_prop_instances("prop_bitte_amarrage.glb", 0.15, [
        ((3.64, -2.76, 0.092), 0.2, 1.0),
        ((3.98, -2.76, 0.092), -0.5, 1.0),
    ])

    # 5B. Zone Bistrot, PMU & Bars (terrasses sur trottoirs devant Bar-Tabac, PMU, Pub et Boulangerie)
    def _chair_rot(cx: float, cy: float, tx: float, ty: float) -> float:
        # Verified in Blender: prop_chaise_bistro local front faces -Y at rot_z=0
        return math.atan2(ty - cy, tx - cx) + math.pi / 2.0

    bistro_tables = [
        (-2.72, -4.02),  # devant Bar-Tabac gauche (cote avant -Y)
        (-2.30, -4.02),  # devant Bar-Tabac droite (cote avant -Y)
        (-1.22, -4.04),  # devant PMU du Coin (cote avant -Y)
        (-4.08, -1.96),  # devant Irish Pub (cote rue exterieur -X)
        (-4.08, -0.96),  # devant Boulangerie (cote rue exterieur -X)
        (-0.69, 3.54),   # terrasse d'entree Karaoke nord (haut)
        (-0.69, 3.00),   # terrasse d'entree Karaoke sud (bas)
    ]
    _spawn_prop_instances("prop_table_bistro.glb", 0.16, [
        ((tx, ty, 0.065 if idx >= 5 else 0.062), 0.2 * idx, 1.0) for idx, (tx, ty) in enumerate(bistro_tables)
    ])
    chair_specs = []
    for idx, (tx, ty) in enumerate(bistro_tables):
        horiz_pair = idx < 3 or idx >= 5
        dx, dy = (0.125, 0.0) if horiz_pair else (0.0, 0.125)
        cz = 0.065 if idx >= 5 else 0.062
        for sx, sy in [(tx - dx, ty - dy), (tx + dx, ty + dy)]:
            chair_specs.append(((sx, sy, cz), _chair_rot(sx, sy, tx, ty), 1.0))
    _spawn_prop_instances("prop_chaise_bistro.glb", 0.16, chair_specs)

    _spawn_prop_instances("prop_parasol_bistro.glb", 0.34, [
        ((-2.30, -4.02, 0.062), 0.3, 1.0),
        ((-1.22, -4.04, 0.062), 1.1, 1.0),
        ((-4.08, -1.72, 0.062), -0.5, 1.0),
        ((-4.08, -0.72, 0.062), 0.8, 1.0),
        ((-0.69, 3.26, 0.065), 0.45, 1.0),
    ])
    _spawn_prop_instances("prop_chevalet_menu.glb", 0.18, [
        ((-3.06, -4.02, 0.062), 0.2, 1.0),
        ((-1.56, -4.02, 0.062), -0.15, 1.0),
        ((-4.06, -2.28, 0.062), -math.pi / 2 - 0.15, 1.0),
        ((-4.06, -1.24, 0.062), -math.pi / 2 + 0.15, 1.0),
        ((-0.66, 3.84, 0.065), math.pi + 0.15, 1.0),
    ])

    # 5C. Arrieres des batiments et ruelles (+Y derriere bas, +X derriere gauche, -Y derriere Club Electro)
    _spawn_prop_instances("prop_benne_ordures.glb", 0.18, [
        ((-0.78, -2.76, 0.062), 0.0, 1.0),
        ((-2.82, -2.18, 0.062), math.pi / 2, 1.0),
        ((1.36, -2.72, 0.062), 0.05, 1.0),
        ((1.68, 2.63, 0.062), math.pi, 0.95),
    ])
    _spawn_prop_instances("prop_palette_caisses.glb", 0.17, [
        ((-1.54, -2.76, 0.062), 0.05, 1.0),
        ((2.90, -2.72, 0.062), -0.10, 1.0),
        ((-2.82, -0.96, 0.062), math.pi / 2, 1.0),
    ])
    _spawn_prop_instances("veh_scooter_vespa.glb", 0.20, [
        ((-0.58, -2.76, 0.062), math.pi / 2, 1.0),
        ((-2.82, -1.36, 0.062), 0.15, 1.0),
        ((0.84, 2.63, 0.062), -math.pi / 2, 1.0),
    ])
    _spawn_prop_instances("veh_velo_vintage.glb", 0.19, [
        ((1.90, -2.72, 0.062), 0.35, 1.0),
        ((-1.60, -0.60, 0.066), 0.95, 1.0),
    ])

    # 5D. Trottoirs et place centrale (placette Noctilien degagee, arbres sureleves sur paves, bancs tangents au cercle, panneau Marina)
    _spawn_prop_instances("prop_arbre_grille.glb", 0.62, [
        ((-1.28, 1.22, 0.067), 0.2, 1.02),
        ((1.28, 1.22, 0.067), 1.4, 1.00),
        ((-0.98, -1.42, 0.067), -0.8, 0.96),
        ((0.98, -1.42, 0.067), 2.3, 0.98),
        ((-2.86, 2.70, 0.063), 0.7, 1.02),
        ((-2.86, 1.88, 0.063), -1.1, 1.00),
        ((0.88, -3.24, 0.063), 0.4, 0.95),
    ])
    _spawn_prop_instances("prop_jardiniere_fleurs.glb", 0.15, [
        ((-0.76, 1.46, 0.066), 0.0, 1.0),
        ((0.76, 1.46, 0.066), 0.0, 1.0),
        ((-0.52, -1.46, 0.066), 0.0, 1.0),
        ((0.52, -1.46, 0.066), 0.0, 1.0),
    ])
    _spawn_prop_instances("prop_arbuste_pot.glb", 0.22, [
        ((-2.82, 0.42, 0.062), 0.4, 1.0),
        ((-2.82, 1.42, 0.062), 1.2, 1.0),
        ((-0.58, 2.72, 0.065), 0.2, 0.95),
        ((-0.58, 3.82, 0.065), -0.9, 0.95),
        ((0.62, 2.63, 0.062), 0.5, 0.95),
        ((1.84, 2.63, 0.062), -0.6, 0.95),
        ((2.64, 1.52, 0.062), -0.5, 1.0),
        ((2.64, -1.24, 0.062), 0.8, 1.0),
    ])
    _spawn_prop_instances("prop_cypres_tonneau.glb", 0.26, [
        ((-2.90, -2.42, 0.062), 0.3, 1.0),
        ((0.88, -2.76, 0.062), 1.1, 1.0),
        ((2.64, 0.46, 0.062), -0.7, 1.0),
    ])

    def _bench_rot(bx: float, by: float, tx: float = 0.0, ty: float = 0.15) -> float:
        # Verified in Blender: prop_banc_public local front faces -52.5 deg at rot_z=0
        return math.atan2(ty - by, tx - bx) - math.radians(-52.5)

    bench_locs = [
        (0.0, 1.64, 0.066),
        (-1.60, 0.16, 0.066),
        (1.60, 0.16, 0.066),
        (0.0, -1.56, 0.066),
    ]
    _spawn_prop_instances("prop_banc_public.glb", 0.18, [
        (loc, _bench_rot(loc[0], loc[1], 0.0, 0.15), 1.0) for loc in bench_locs
    ] + [
        ((0.76, -3.44, 0.062), _bench_rot(0.76, -3.44, 0.76, -4.2), 1.0),
    ])
    _spawn_prop_instances("prop_poubelle_rue.glb", 0.15, [
        ((-1.46, 0.34, 0.066), 0.3, 1.0),
        ((1.46, -0.34, 0.066), -0.4, 1.0),
        ((-2.82, -1.64, 0.062), 0.0, 1.0),
        ((2.64, -0.62, 0.062), 0.9, 1.0),
    ])
    _spawn_prop_instances("prop_panneau_marina.glb", 0.34, [
        ((2.62, 0.60, 0.062), -0.35, 1.0),
        ((1.92, 2.58, 0.062), 0.30, 0.95),
    ])

    # Glossy turquoise water filling 100% of both circular fountain basins cleanly below stone rim
    for fz, fr in [(0.194, 0.418), (0.478, 0.215)]:
        bpy.ops.mesh.primitive_cylinder_add(vertices=48, radius=fr, depth=0.014, location=(0.0, 0.96, fz))
        bpy.context.active_object.data.materials.append(mats["fountain_water"])

    # Parisian Double-Lantern Streetlamps (Alt+D instances + soft warm glow lights)
    lamp_positions = [
        (-1.68, 0.25, 0.064),
        (1.68, -0.25, 0.064),
        (0.25, -1.68, 0.064),
        (-1.18, -1.18, 0.064),
        (1.18, 1.18, 0.064),
        (-2.76, -2.68, 0.060),
        (0.54, 2.63, 0.060),
    ]
    _spawn_prop_instances("prop_lampadaire_parisien.glb", 0.42, [
        (pos, idx * 0.7, 1.0) for idx, pos in enumerate(lamp_positions)
    ])
    for lx, ly, lz in lamp_positions:
        _add_point_light(f"LampGlow_{lx}_{ly}", (lx, ly, lz + 0.44), 15.0, (1.0, 0.80, 0.45), radius=0.22)

    # Soft Nightlife & Neon Accents (muted twilight lavender aimed at front +Y facades, avoiding purple spill on rear/left walls)
    _add_point_light("Light_Plaza", (0.0, 0.0, 2.5), 95.0, (1.0, 0.84, 0.58), radius=0.8)
    _add_point_light("Light_BottomStreet", (-0.5, -3.0, 2.0), 80.0, (1.0, 0.80, 0.52), radius=0.7)
    _add_point_light("Light_ClubNeon", (1.24, 4.05, 1.25), 35.0, (0.64, 0.52, 0.84), radius=0.55)
    _add_point_light("Light_KaraokeNeon", (-1.76, 4.05, 1.25), 55.0, (0.42, 0.80, 0.96), radius=0.55)
    _add_point_light("Light_VIPPort", (2.8, -2.8, 2.8), 65.0, (0.75, 0.92, 1.0), radius=0.8)

    # Deduplicate UUID shared prop textures (.001/.002) and downscale oversized images in memory to fit GPU VRAM
    import re
    canonical_imgs = {}
    for img in list(bpy.data.images):
        if img.size[0] == 0 or img.size[1] == 0:
            continue
        base_key = re.sub(r"\.\d{3}$", "", img.name)
        if re.match(r"^[0-9a-f]{8}-", base_key):
            canonical_imgs.setdefault(base_key, img)
    for mat in bpy.data.materials:
        if mat.use_nodes and mat.node_tree:
            for node in mat.node_tree.nodes:
                if node.type == "TEX_IMAGE" and node.image is not None:
                    base_key = re.sub(r"\.\d{3}$", "", node.image.name)
                    if base_key in canonical_imgs:
                        node.image = canonical_imgs[base_key]
    for img in list(bpy.data.images):
        if img.users == 0:
            bpy.data.images.remove(img)
    scaled_count = 0
    for img in bpy.data.images:
        w, h = img.size
        if w == 0 or h == 0:
            continue
        low_name = img.name.lower()
        max_dim = 512 if any(k in low_name for k in ("rough", "metal", "norm", "bump")) else 768
        if max(w, h) > max_dim:
            s = max_dim / float(max(w, h))
            img.scale(max(1, int(w * s)), max(1, int(h * s)))
            scaled_count += 1
    bpy.context.scene.render.use_simplify = True
    if hasattr(bpy.context.scene.cycles, "texture_limit_render"):
        bpy.context.scene.cycles.texture_limit_render = "1024"
    if hasattr(bpy.context.scene.cycles, "debug_use_compact_bvh"):
        bpy.context.scene.cycles.debug_use_compact_bvh = True
    total_polys = sum(len(m.polygons) for m in bpy.data.meshes)
    print(f"[PartyTV] Optimized scene VRAM: {len(bpy.data.images)} unique images ({scaled_count} downscaled), {total_polys:,} total polys", flush=True)

    def _safe_render(out_path):
        try:
            cr.render_board(out_path, webp_quality=92)
        except RuntimeError as exc:
            if "out of GPU" in str(exc) or "memory" in str(exc).lower():
                print("[PartyTV] GPU VRAM limit reached, falling back to Cycles CPU cleanly...")
                bpy.context.scene.cycles.device = "CPU"
                cr.render_board(out_path, webp_quality=92)
            else:
                raise

    OUT_DIR.mkdir(parents=True, exist_ok=True)
    if top_view:
        cam_top = cr.setup_camera(location=(0.0, -0.001, 19.2), target=(0.0, 0.0, 0.0), lens=50.0, name="TopViewCam")
        cam_top.rotation_euler = (0.0, 0.0, 0.0)
        out_png = Path(r"C:\Users\hide\Desktop\Soif_de_Pouvoir_Vue_Dessus.png")
        scene = bpy.context.scene
        scene.render.film_transparent = False
        scene.render.image_settings.file_format = "PNG"
        scene.render.image_settings.color_mode = "RGB"
        scene.render.filepath = str(out_png)
        try:
            bpy.ops.render.render(write_still=True)
        except RuntimeError as exc:
            if "out of GPU" in str(exc) or "memory" in str(exc).lower():
                print("[PartyTV] GPU VRAM limit reached on TopView, falling back to Cycles CPU cleanly...")
                scene.cycles.device = "CPU"
                bpy.ops.render.render(write_still=True)
            else:
                raise
        print(f"[PartyTV] Saved Top-Down PNG: {out_png} ({out_png.stat().st_size / (1024*1024):.2f} MB)")
    elif desktop_4k:
        cr.setup_camera(location=(0.0, -16.8, 13.8), target=(0.0, -0.4, 0.2), lens=35.0, name="Desktop4KCam")
        out_png = Path(r"C:\Users\hide\Desktop\Soif_de_Pouvoir_Plateau_4K.png")
        scene = bpy.context.scene
        scene.render.film_transparent = False
        scene.render.image_settings.file_format = "PNG"
        scene.render.image_settings.color_mode = "RGB"
        scene.render.filepath = str(out_png)
        try:
            bpy.ops.render.render(write_still=True)
        except RuntimeError as exc:
            if "out of GPU" in str(exc) or "memory" in str(exc).lower():
                print("[PartyTV] GPU VRAM limit reached on 4K, falling back to Cycles CPU cleanly...")
                scene.cycles.device = "CPU"
                bpy.ops.render.render(write_still=True)
            else:
                raise
        print(f"[PartyTV] Saved 4K Desktop PNG: {out_png} ({out_png.stat().st_size / (1024*1024):.2f} MB)")
    elif desktop_ingame:
        desktop_folder = Path(r"C:\Users\hide\Desktop") if "--desktop-root" in sys.argv else Path(r"C:\Users\hide\Desktop\soif de pouvoir")
        desktop_folder.mkdir(parents=True, exist_ok=True)
        use_jpg = "--jpg" in sys.argv
        suffix = next((a.split("=", 1)[1] for a in sys.argv if a.startswith("--suffix=")), "")
        scene = bpy.context.scene
        scene.render.film_transparent = False
        scene.render.image_settings.file_format = "JPEG" if use_jpg else "PNG"
        if use_jpg:
            scene.render.image_settings.quality = 94
        scene.render.image_settings.color_mode = "RGB"
        orbit_r = 20.0
        orbit_z = 14.8
        angle_specs = [
            (0, "01_angle_000_bas"),
            (45, "02_angle_045_bas_droite_depart"),
            (90, "03_angle_090_droite"),
            (135, "04_angle_135_haut_droite_controle"),
            (180, "05_angle_180_haut"),
            (225, "06_angle_225_haut_gauche_vestiaire"),
            (270, "07_angle_270_gauche"),
            (315, "08_angle_315_bas_gauche_cellule"),
        ]
        # Allow filtering via --angles=0,180,225 when re-rendering specific views cleanly
        angles_arg = next((a.split("=", 1)[1] for a in sys.argv if a.startswith("--angles=")), "")
        if angles_arg:
            wanted = {int(x.strip()) for x in angles_arg.split(",") if x.strip()}
            angle_specs = [(d, stem) for d, stem in angle_specs if d in wanted]
        ext = ".jpg" if use_jpg else ".png"
        for deg, stem in angle_specs:
            fname = f"{stem}{suffix}{ext}"
            rad = math.radians(deg)
            # Orbit starts at Bottom (0, -R) and rotates counter-clockwise every 45 deg
            cx = orbit_r * math.sin(rad)
            cy = -orbit_r * math.cos(rad)
            cr.setup_camera(location=(cx, cy, orbit_z), target=(0.0, 0.0, 0.0), lens=33.0, name=f"InGame_{deg:03d}")
            out_png = desktop_folder / fname
            scene.render.filepath = str(out_png)
            try:
                bpy.ops.render.render(write_still=True)
            except RuntimeError as exc:
                if "out of GPU" in str(exc) or "memory" in str(exc).lower():
                    print(f"[PartyTV] GPU VRAM limit on {deg}deg, falling back to Cycles CPU...", flush=True)
                    scene.cycles.device = "CPU"
                    bpy.ops.render.render(write_still=True)
                else:
                    raise
            print(f"[PartyTV] Saved {fname} ({out_png.stat().st_size / (1024*1024):.2f} MB)", flush=True)
    elif export_4k_8angles:
        out_dir_4k = Path.home() / "Desktop" / "soif_de_pouvoir_4k_8angles"
        out_dir_4k.mkdir(parents=True, exist_ok=True)
        scene = bpy.context.scene
        scene.render.film_transparent = False
        orbit_r = 20.0
        orbit_z = 14.8
        specs_4k = [
            (0, "board_000_bas"),
            (45, "board_045_bas_droite"),
            (90, "board_090_droite"),
            (135, "board_135_haut_droite"),
            (180, "board_180_haut"),
            (225, "board_225_haut_gauche"),
            (270, "board_270_gauche"),
            (315, "board_315_bas_gauche"),
            ("top", "board_vue_du_ciel"),
        ]
        angles_arg = next((a.split("=", 1)[1] for a in sys.argv if a.startswith("--angles=")), "")
        if angles_arg:
            wanted = {x.strip() for x in angles_arg.split(",") if x.strip()}
            specs_4k = [(d, stem) for d, stem in specs_4k if str(d) in wanted]
        for deg, stem in specs_4k:
            if deg == "top":
                cam_top = cr.setup_camera(location=(0.0, -0.001, 21.8), target=(0.0, 0.0, 0.0), lens=32.0, name="Cam4K_Top")
                cam_top.rotation_euler = (0.0, 0.0, 0.0)
                tag = "TOP"
            else:
                rad = math.radians(deg)
                cx = orbit_r * math.sin(rad)
                cy = -orbit_r * math.cos(rad)
                cr.setup_camera(location=(cx, cy, orbit_z), target=(0.0, 0.0, 0.0), lens=33.0, name=f"Cam4K_{deg:03d}")
                tag = f"{deg:03d}°"

            out_png = out_dir_4k / f"{stem}.png"
            out_webp = out_dir_4k / f"{stem}.webp"
            scene.render.image_settings.file_format = "PNG"
            scene.render.image_settings.color_mode = "RGB"
            scene.render.filepath = str(out_png)
            try:
                bpy.ops.render.render(write_still=True)
            except RuntimeError as exc:
                if "out of GPU" in str(exc) or "memory" in str(exc).lower():
                    print(f"[PartyTV] GPU VRAM limit on {tag} 4K, falling back to Cycles CPU...", flush=True)
                    scene.cycles.device = "CPU"
                    bpy.ops.render.render(write_still=True)
                else:
                    raise

            scene.render.image_settings.file_format = "WEBP"
            scene.render.image_settings.color_mode = "RGB"
            scene.render.image_settings.quality = 85
            render_res = bpy.data.images.get("Render Result")
            if render_res is not None:
                render_res.save_render(filepath=str(out_webp), scene=scene)
            print(
                f"[PartyTV] 4K {tag} -> {out_png} ({out_png.stat().st_size / (1024*1024):.2f} MB) | "
                f"{out_webp} ({out_webp.stat().st_size / 1024:.1f} KB)",
                flush=True,
            )
    elif test_only:
        cam = cr.setup_camera(location=(0.0, -16.8, 13.8), target=(0.0, -0.4, 0.2), lens=35.0, name="TestCam0")
        cr.export_board_layout(tiles_data, OUT_DIR / "board_layout_cam_0.json", camera=cam)
        _safe_render(OUT_DIR / "board_cam_0_3d_test.webp")
        # Also render opposite 180° angle to verify back alleys (ruelles arrière, scooter, bennes, palettes)
        cam2 = cr.setup_camera(location=(0.0, 16.8, 13.8), target=(0.0, 0.4, 0.2), lens=35.0, name="TestCam2")
        _safe_render(OUT_DIR / "board_cam_2_3d_test.webp")
    else:
        camera_configs = [
            ("cam_0_bottom_0deg", (0.0, -17.2, 14.2), (0.0, -0.5, 0.0)),
            ("cam_1_left_90deg", (-17.2, 0.0, 14.2), (-0.5, 0.0, 0.0)),
            ("cam_2_top_180deg", (0.0, 17.2, 14.2), (0.0, 0.5, 0.0)),
            ("cam_3_right_270deg", (17.2, 0.0, 14.2), (0.5, 0.0, 0.0)),
            ("cam_4_depart_45deg", (12.8, -12.8, 14.2), (0.4, -0.4, 0.0)),
            ("cam_5_cellule_135deg", (-12.8, -12.8, 14.2), (-0.4, -0.4, 0.0)),
            ("cam_6_vestiaire_225deg", (-12.8, 12.8, 14.2), (-0.4, 0.4, 0.0)),
            ("cam_7_controle_315deg", (12.8, 12.8, 14.2), (0.4, 0.4, 0.0)),
        ]
        for idx, (cname, loc, target) in enumerate(camera_configs):
            cam = cr.setup_camera(location=loc, target=target, lens=35.0, name=cname)
            cr.export_board_layout(tiles_data, OUT_DIR / f"board_layout_cam_{idx}.json", camera=cam)
            _safe_render(OUT_DIR / f"board_cam_{idx}.webp")


if __name__ == "__main__":
    desktop_4k_flag = "--desktop-4k" in sys.argv
    top_view_flag = "--top-view" in sys.argv
    desktop_ingame_flag = "--desktop-ingame" in sys.argv
    export_4k_8angles_flag = "--export-4k-8angles" in sys.argv
    build_board(
        test_only=not (desktop_4k_flag or top_view_flag or desktop_ingame_flag or export_4k_8angles_flag),
        desktop_4k=desktop_4k_flag,
        top_view=top_view_flag,
        desktop_ingame=desktop_ingame_flag,
        export_4k_8angles=export_4k_8angles_flag,
    )
