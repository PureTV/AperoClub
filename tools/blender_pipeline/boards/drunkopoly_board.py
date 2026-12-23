"""Drunkopoly Black Edition — 52-tile floating 3D board & 4-camera 2.5D exporter.

Run headless with Blender:
  & "C:\\Program Files\\Blender Foundation\\Blender 5.3\\blender.exe" -b -P tools\\blender_pipeline\\boards\\drunkopoly_board.py
"""

from __future__ import annotations

import math
import shutil
import sys
from pathlib import Path

import bpy

PIPELINE_DIR = Path(__file__).resolve().parents[1]
if str(PIPELINE_DIR) not in sys.path:
    sys.path.insert(0, str(PIPELINE_DIR))

import core_renderer as cr  # noqa: E402

OUT_DIR = cr.OUTPUT_DIR / "drunkopoly"
SPRITES_DIR = OUT_DIR / "sprites"

# Board geometry constants (15x9 edge tiles + 4 corners = 52 tiles)
COLS_INNER = 15
ROWS_INNER = 9
TILE_W = 0.85
TILE_D = 1.35
CORNER_S = 1.35
GAP = 0.04
BOARD_H = 0.28

INNER_W = COLS_INNER * (TILE_W + GAP) - GAP
INNER_H = ROWS_INNER * (TILE_W + GAP) - GAP
HALF_W = INNER_W / 2.0 + CORNER_S / 2.0 + GAP
HALF_H = INNER_H / 2.0 + CORNER_S / 2.0 + GAP
TOTAL_W = INNER_W + 2.0 * CORNER_S + 2.0 * GAP
TOTAL_H = INNER_H + 2.0 * CORNER_S + 2.0 * GAP

PALETTE = {
    "ivory": (0.88, 0.86, 0.81, 1.0),
    "dark_card": (0.09, 0.10, 0.12, 1.0),
    "corner": (0.12, 0.13, 0.16, 1.0),
    "red": (0.80, 0.14, 0.16, 1.0),
    "blue": (0.14, 0.44, 0.85, 1.0),
    "green": (0.15, 0.65, 0.28, 1.0),
    "purple": (0.58, 0.18, 0.76, 1.0),
    "yellow": (0.90, 0.72, 0.12, 1.0),
}

# 52-tile specification (0 = Départ bottom-right, clockwise)
# accents: list of 0..3 color keys rendered as thin strips at the top/outer edge of each tile
TILE_DEFS = [
    {"name": "DÉPART", "type": "corner", "accents": []},
    {"name": "Boire\n1 coup", "type": "ivory", "accents": []},
    {"name": "Boire\n2 coups", "type": "ivory", "accents": []},
    {"name": "CARTES", "type": "card", "accents": []},
    {"name": "Bleu & Vert\nne boivent pas", "type": "ivory", "accents": ["blue", "green"]},
    {"name": "Personne\nne boit", "type": "ivory", "accents": []},
    {"name": "Vert boit\n1 coup", "type": "ivory", "accents": ["green"]},
    {"name": "Violet boit\n2 coups", "type": "ivory", "accents": ["purple"]},
    {"name": "Retour\nDÉPART", "type": "ivory", "accents": ["blue"]},
    {"name": "Boire 1 coup\net rejouer", "type": "ivory", "accents": []},
    {"name": "Donner\n1 coup", "type": "ivory", "accents": []},
    {"name": "CARTES", "type": "card", "accents": []},
    {"name": "Blanc & Jaune\nboivent", "type": "ivory", "accents": ["ivory", "yellow"]},
    {"name": "Donner\n2 coups", "type": "ivory", "accents": []},
    {"name": "Reculer de\n3 cases", "type": "ivory", "accents": []},
    {"name": "Rouge boit\n1 coup", "type": "ivory", "accents": ["red"]},
    {"name": "ALCOOLIQUE\nANONYME", "type": "corner", "accents": []},
    {"name": "Bleu boit\n2 coups", "type": "ivory", "accents": ["blue"]},
    {"name": "Vos voisins\nboivent", "type": "ivory", "accents": []},
    {"name": "CARTES", "type": "card", "accents": []},
    {"name": "Boire 1 coup\n& avancer 4", "type": "ivory", "accents": []},
    {"name": "Blanc & Bleu\nboivent", "type": "ivory", "accents": ["ivory", "blue"]},
    {"name": "Avancer de\n2 ou 4 cases", "type": "ivory", "accents": []},
    {"name": "CARTES", "type": "card", "accents": []},
    {"name": "Choisir qui\nboit 3 coups", "type": "ivory", "accents": []},
    {"name": "Trinquer\n2 coups", "type": "ivory", "accents": []},
    {"name": "BONNE\nDESCENTE", "type": "corner", "accents": []},
    {"name": "Blanc & Violet\nboivent", "type": "ivory", "accents": ["ivory", "purple"]},
    {"name": "Violet & Jaune\nboivent 2", "type": "ivory", "accents": ["purple", "yellow"]},
    {"name": "Bleu & Vert\nboivent", "type": "ivory", "accents": ["blue", "green"]},
    {"name": "CARTES", "type": "card", "accents": []},
    {"name": "Boire 1\nverre entier", "type": "ivory", "accents": []},
    {"name": "Bleu & Jaune\nboivent", "type": "ivory", "accents": ["blue", "yellow"]},
    {"name": "Reculer de\n2 cases", "type": "ivory", "accents": []},
    {"name": "Retour dernière\nposition", "type": "ivory", "accents": []},
    {"name": "CARTES", "type": "card", "accents": []},
    {"name": "Avancer de\n1 ou 6 cases", "type": "ivory", "accents": []},
    {"name": "Vos voisins\nboivent 2", "type": "ivory", "accents": []},
    {"name": "Bleu Rouge Vert\nne boivent pas", "type": "ivory", "accents": ["blue", "red", "green"]},
    {"name": "Voisin gauche\nboit 2 coups", "type": "ivory", "accents": []},
    {"name": "CARTES", "type": "card", "accents": []},
    {"name": "Rouge & Vert\nne boivent pas", "type": "ivory", "accents": ["red", "green"]},
    {"name": "BISTRO", "type": "corner", "accents": []},
    {"name": "Voisin droite\nboit 2 coups", "type": "ivory", "accents": []},
    {"name": "CARTES", "type": "card", "accents": []},
    {"name": "Jaune Bleu Violet\nne boivent pas", "type": "ivory", "accents": ["yellow", "blue", "purple"]},
    {"name": "Tout le monde\nboit sauf vous", "type": "ivory", "accents": []},
    {"name": "Rouge & Vert\nboivent", "type": "ivory", "accents": ["red", "green"]},
    {"name": "CARTES", "type": "card", "accents": []},
    {"name": "Changer place\navec dernier", "type": "ivory", "accents": []},
    {"name": "Reculer de\n6 cases", "type": "ivory", "accents": []},
    {"name": "Boire\n2 coups", "type": "ivory", "accents": []},
]


def _add_procedural_grain(mat, scale: float = 40.0, bump_strength: float = 0.035):
    """Add subtle procedural Noise + Bump to a PBR material for console-grade surface."""
    nt = mat.node_tree
    bsdf = nt.nodes.get("Principled BSDF")
    if bsdf is None:
        return
    tex_coord = nt.nodes.new("ShaderNodeTexCoord")
    noise = nt.nodes.new("ShaderNodeTexNoise")
    noise.inputs["Scale"].default_value = scale
    noise.inputs["Detail"].default_value = 6.0
    noise.inputs["Roughness"].default_value = 0.65

    bump = nt.nodes.new("ShaderNodeBump")
    bump.inputs["Strength"].default_value = bump_strength
    bump.inputs["Distance"].default_value = 0.01

    nt.links.new(tex_coord.outputs["Object"], noise.inputs["Vector"])
    nt.links.new(noise.outputs["Fac"], bump.inputs["Height"])
    nt.links.new(bump.outputs["Normal"], bsdf.inputs["Normal"])


def _add_ao_contact(mat, distance: float = 0.40, strength: float = 0.60):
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


def _apply_image_texture(mat, img_path: Path, uv_scale: float = 1.0, use_box: bool = True):
    """Plug an external PBR albedo image texture into a Principled BSDF."""
    if not img_path.exists():
        return
    nt = mat.node_tree
    bsdf = nt.nodes.get("Principled BSDF")
    if bsdf is None:
        return
    tc = nt.nodes.new("ShaderNodeTexCoord")
    mapping = nt.nodes.new("ShaderNodeMapping")
    mapping.inputs["Scale"].default_value = (uv_scale, uv_scale, uv_scale)
    tex = nt.nodes.new("ShaderNodeTexImage")
    tex.image = bpy.data.images.load(str(img_path), check_existing=True)
    if use_box:
        tex.projection = "BOX"
        tex.projection_blend = 0.25
        nt.links.new(tc.outputs["Object"], mapping.inputs["Vector"])
    else:
        nt.links.new(tc.outputs["UV"], mapping.inputs["Vector"])
    nt.links.new(mapping.outputs["Vector"], tex.inputs["Vector"])
    nt.links.new(tex.outputs["Color"], bsdf.inputs["Base Color"])


def _setup_midnight_gradient_world():
    """Deep midnight-blue studio gradient backdrop matching PartyTV luxury aesthetic."""
    scene = bpy.context.scene
    if scene.world is None:
        scene.world = bpy.data.worlds.new("MidnightWorld")
    scene.world.use_nodes = True
    nt = scene.world.node_tree
    nt.nodes.clear()
    out = nt.nodes.new("ShaderNodeOutputWorld")
    bg = nt.nodes.new("ShaderNodeBackground")
    bg.inputs["Strength"].default_value = 0.80
    tc = nt.nodes.new("ShaderNodeTexCoord")
    sep = nt.nodes.new("ShaderNodeSeparateXYZ")
    ramp = nt.nodes.new("ShaderNodeValToRGB")
    ramp.color_ramp.elements[0].position = 0.0
    ramp.color_ramp.elements[0].color = (0.008, 0.015, 0.036, 1.0)
    ramp.color_ramp.elements[1].position = 0.65
    ramp.color_ramp.elements[1].color = (0.002, 0.004, 0.014, 1.0)
    nt.links.new(tc.outputs["Generated"], sep.inputs["Vector"])
    nt.links.new(sep.outputs["Z"], ramp.inputs["Fac"])
    nt.links.new(ramp.outputs["Color"], bg.inputs["Color"])
    nt.links.new(bg.outputs["Background"], out.inputs["Surface"])


def _make_textured_plane(name: str, img_path: Path, size_x: float, size_y: float, loc, rot_z: float, roughness: float = 0.76, specular: float = 0.08):
    """Create a flat 2D printed illustration plane on top of a tile/panel (matte-satin anti-glare)."""
    bpy.ops.mesh.primitive_plane_add(size=1.0, location=loc)
    obj = bpy.context.active_object
    obj.name = name
    obj.scale = (size_x, size_y, 1.0)
    obj.rotation_euler = (0.0, 0.0, rot_z)
    bpy.ops.object.transform_apply(scale=True)

    mat = bpy.data.materials.new(name=f"Mat_{name}")
    mat.use_nodes = True
    nt = mat.node_tree
    bsdf = nt.nodes.get("Principled BSDF")
    if bsdf is not None and img_path.exists():
        tex = nt.nodes.new("ShaderNodeTexImage")
        tex.image = bpy.data.images.load(str(img_path), check_existing=True)
        nt.links.new(tex.outputs["Color"], bsdf.inputs["Base Color"])
        bsdf.inputs["Roughness"].default_value = roughness
        cr._set_bsdf_input(bsdf, ("Specular IOR Level", "Specular"), specular)
    obj.data.materials.append(mat)
    return obj


def _make_box(name: str, size_x: float, size_y: float, size_z: float, loc, mat, bevel=0.018):
    bpy.ops.mesh.primitive_cube_add(size=1.0, location=loc)
    obj = bpy.context.active_object
    obj.name = name
    obj.scale = (size_x, size_y, size_z)
    bpy.ops.object.transform_apply(scale=True)
    obj.data.materials.append(mat)
    if bevel > 0:
        cr.add_bevel_modifier(obj, width=bevel, segments=3)
    return obj


def _add_flat_text(
    name: str,
    body: str,
    location,
    rot_z: float,
    size: float,
    mat,
    extrude: float = 0.004,
    space_line: float = 1.15,
):
    curve = bpy.data.curves.new(name=f"{name}_curve", type="FONT")
    curve.body = body
    curve.align_x = "CENTER"
    curve.align_y = "CENTER"
    curve.size = size
    curve.space_line = space_line
    curve.extrude = extrude
    curve.materials.append(mat)

    obj = bpy.data.objects.new(name=name, object_data=curve)
    bpy.context.scene.collection.objects.link(obj)
    obj.location = location
    obj.rotation_euler = (0.0, 0.0, rot_z)
    return obj


def _compute_tile_transforms():
    """Return list of (x, y, w, h, rot_z) for all 52 tiles clockwise from Départ.
    rot_z orients the tile's local +Y toward the center of the board.
    """
    coords = []
    y_bot = -HALF_H
    y_top = HALF_H
    x_left = -HALF_W
    x_right = HALF_W

    coords.append((x_right, y_bot, CORNER_S, CORNER_S, 0.0))
    start_x = INNER_W / 2.0 - TILE_W / 2.0
    for i in range(COLS_INNER):
        cx = start_x - i * (TILE_W + GAP)
        coords.append((cx, y_bot, TILE_W, TILE_D, 0.0))

    coords.append((x_left, y_bot, CORNER_S, CORNER_S, 0.0))
    start_y = -INNER_H / 2.0 + TILE_W / 2.0
    for i in range(ROWS_INNER):
        cy = start_y + i * (TILE_W + GAP)
        coords.append((x_left, cy, TILE_D, TILE_W, -math.pi / 2.0))

    coords.append((x_left, y_top, CORNER_S, CORNER_S, math.pi))
    start_x_top = -INNER_W / 2.0 + TILE_W / 2.0
    for i in range(COLS_INNER):
        cx = start_x_top + i * (TILE_W + GAP)
        coords.append((cx, y_top, TILE_W, TILE_D, math.pi))

    coords.append((x_right, y_top, CORNER_S, CORNER_S, math.pi))
    start_y_right = INNER_H / 2.0 - TILE_W / 2.0
    for i in range(ROWS_INNER):
        cy = start_y_right - i * (TILE_W + GAP)
        coords.append((x_right, cy, TILE_D, TILE_W, math.pi / 2.0))

    return coords


def build_board():
    """Build the floating Drunkopoly Black Edition 3D board and return tile metadata."""
    cr.reset_scene()
    cr.configure_render(engine="CYCLES", width=1920, height=1080, samples=64, webp_quality=86)
    cr.setup_warm_studio_lighting(target=(0.0, 0.0, 0.0), scale=1.6, key_energy=1550.0, fill_energy=640.0, rim_energy=1050.0)
    _setup_midnight_gradient_world()

    # Warm golden-hour directional Sun for crisp 3D relief & grounded shadows without specular glare on rule panels
    sun_data = bpy.data.lights.new(name="GoldenHourSun", type="SUN")
    sun_data.energy = 1.65
    sun_data.color = (1.0, 0.89, 0.72)
    sun_data.angle = math.radians(14.0)
    sun_obj = bpy.data.objects.new(name="GoldenHourSun", object_data=sun_data)
    bpy.context.scene.collection.objects.link(sun_obj)
    sun_obj.rotation_euler = (math.radians(50.0), math.radians(-16.0), math.radians(-26.0))

    # Materials (anthracite slate frame + brushed antique brass #C59B43 + Nero Marquina marble + warm ivory cardstock)
    tex_dir = cr.ASSETS_GLB_DIR / "textures"
    mat_obsidian = cr.create_pbr_material("SlateAnthraciteFrame", (0.0061, 0.0080, 0.0130), roughness=0.49, metallic=0.22, specular=0.35)
    mat_brass = cr.create_pbr_material("BrushedBrassFrame", (0.558, 0.328, 0.056), roughness=0.28, metallic=0.90, specular=0.65)
    mat_slate_center = cr.create_pbr_material("NeroMarquinaCenter", (0.035, 0.036, 0.042), roughness=0.52, specular=0.22)
    _apply_image_texture(mat_slate_center, tex_dir / "drunkopoly_marble_black_gold.jpg", uv_scale=0.14, use_box=True)
    _add_ao_contact(mat_slate_center, distance=0.45, strength=0.65)

    mat_panel_inlay = cr.create_pbr_material("RulePanelInlay", (0.06, 0.065, 0.078), roughness=0.72, specular=0.10)
    mat_silver_logo = cr.create_pbr_material("SilverLogo", (0.90, 0.92, 0.95), roughness=0.18, metallic=0.90)
    mat_dark_ink = cr.create_pbr_material("DarkInk", (0.04, 0.04, 0.055), roughness=0.45)
    mat_gold_ink = cr.create_pbr_material("GoldInk", (0.96, 0.78, 0.34), roughness=0.30, metallic=0.55)
    _gold_bsdf = mat_gold_ink.node_tree.nodes.get("Principled BSDF")
    if _gold_bsdf is not None:
        _gold_bsdf.inputs["Emission Color"].default_value = (0.96, 0.78, 0.34, 1.0)
        _gold_bsdf.inputs["Emission Strength"].default_value = 0.28

    tile_mats = {
        k: cr.create_pbr_material(f"Tile_{k}", v, roughness=0.68 if k == "ivory" else (0.48 if k == "dark_card" else 0.38), specular=0.14 if k == "ivory" else 0.25)
        for k, v in PALETTE.items()
    }
    _apply_image_texture(tile_mats["ivory"], tex_dir / "drunkopoly_ivory_cardstock.jpg", uv_scale=0.65, use_box=True)
    _add_ao_contact(tile_mats["ivory"], distance=0.22, strength=0.42)

    # Add procedural console-grade grain (slate, cardstock, brushed brass)
    _add_procedural_grain(mat_obsidian, scale=28.0, bump_strength=0.045)
    _add_procedural_grain(mat_brass, scale=80.0, bump_strength=0.015)
    _add_procedural_grain(mat_slate_center, scale=35.0, bump_strength=0.025)
    _add_procedural_grain(tile_mats["ivory"], scale=55.0, bump_strength=0.012)
    _add_procedural_grain(tile_mats["dark_card"], scale=45.0, bump_strength=0.025)
    _add_procedural_grain(tile_mats["corner"], scale=40.0, bump_strength=0.025)

    # 1. Slim Dark Slate Base + Brushed Antique Brass Outer & Inner Trim
    _make_box("BoardBase", TOTAL_W + 0.32, TOTAL_H + 0.32, 0.24, (0.0, 0.0, -0.12), mat_obsidian, bevel=0.025)
    _make_box("BoardBrassTrim", TOTAL_W + 0.38, TOTAL_H + 0.38, 0.04, (0.0, 0.0, -0.028), mat_brass, bevel=0.012)

    # 2. Central Nero Marquina Marble Surface + Fine Inner Brass Inlay + 3 Large Readable Rule Panels
    _make_box("CenterSlate", INNER_W - 0.06, INNER_H - 0.06, 0.04, (0.0, 0.0, 0.02), mat_slate_center, bevel=0.01)
    inlay_x = INNER_W / 2.0 - 0.012
    inlay_y = INNER_H / 2.0 - 0.012
    for i_name, ix, iy, iw, ih in [
        ("BrassInner_S", 0.0, -inlay_y, INNER_W + 0.01, 0.026),
        ("BrassInner_N", 0.0, inlay_y, INNER_W + 0.01, 0.026),
        ("BrassInner_W", -inlay_x, 0.0, 0.026, INNER_H + 0.01),
        ("BrassInner_E", inlay_x, 0.0, 0.026, INNER_H + 0.01),
    ]:
        _make_box(i_name, iw, ih, 0.014, (ix, iy, 0.044), mat_brass, bevel=0.003)

    # 3 Large Rule Plaques back at their exact balanced original positions (4 marble corners now completely open!)
    _make_box("RuleFrameLeft", 4.02, 4.72, 0.014, (-4.10, 0.45, 0.044), mat_brass, bevel=0.005)
    _make_box("RulePanelLeft", 3.92, 4.62, 0.016, (-4.10, 0.45, 0.047), mat_panel_inlay, bevel=0.005)
    _make_box("RuleFrameRight", 4.02, 4.72, 0.014, (4.10, 0.45, 0.044), mat_brass, bevel=0.005)
    _make_box("RulePanelRight", 3.92, 4.62, 0.016, (4.10, 0.45, 0.047), mat_panel_inlay, bevel=0.005)
    _make_box("RuleFrameCenter", 3.12, 2.42, 0.014, (0.0, -0.32, 0.044), mat_brass, bevel=0.005)
    _make_box("RulePanelCenter", 3.02, 2.32, 0.016, (0.0, -0.32, 0.047), mat_panel_inlay, bevel=0.005)

    # Integrated Rule Textures on the 3 Center Panels (matte-satin anti-glare finish)
    if (tex_dir / "regle gauche.jpeg").exists():
        _make_textured_plane("RuleTexLeft", tex_dir / "regle gauche.jpeg", 3.86, 4.56, (-4.10, 0.45, 0.056), 0.0)
    if (tex_dir / "regle droite.jpeg").exists():
        _make_textured_plane("RuleTexRight", tex_dir / "regle droite.jpeg", 3.86, 4.56, (4.10, 0.45, 0.056), 0.0)
    if (tex_dir / "regle centre.jpeg").exists():
        _make_textured_plane("RuleTexCenter", tex_dir / "regle centre.jpeg", 2.96, 2.26, (0.0, -0.32, 0.056), 0.0)

    # 2B. Sculpted 3D Logo + 4 Corner 3D Dioramas placed directly on the outer half of the 4 sleek corner tiles
    drunk_3d_dir = cr.ASSETS_GLB_DIR / "drunkopoly_3d_opt"
    logo_glb = drunk_3d_dir / "logo_drunkopoly_3d.glb"
    if logo_glb.exists():
        logo_3d = cr.import_glb(logo_glb, location=(0.0, -2.96, 0.038), rotation=(0.0, 0.0, 0.0), target_height=1.28, name="Drunk_Logo3D")
        logo_3d.scale = (logo_3d.scale[0], logo_3d.scale[1], logo_3d.scale[2] * 0.42)
        bpy.context.view_layer.update()
        # Subtle warm grazing accent light for gleaming brushed gold letters
        l_data = bpy.data.lights.new(name="LogoWarmAccent", type="POINT")
        l_data.energy = 65.0
        l_data.color = (1.0, 0.87, 0.58)
        l_data.shadow_soft_size = 0.70
        l_obj = bpy.data.objects.new(name="LogoWarmAccent", object_data=l_data)
        bpy.context.scene.collection.objects.link(l_obj)
        l_obj.location = (0.0, -3.75, 1.15)

    # 4 Corner 3D Vignettes — hero-scale dioramas aligned with their corner squares (subtle angle for max presence & zero neighbor overlap)
    corner_3d_specs = [
        # Corner 0: DÉPART (+7.37, -4.70) — majestic Art Deco arch + champagne bucket filling corner width
        ("coin_depart_arche.glb", (7.42, -4.52, 0.048), 1.48, math.radians(-10.0)),
        # Corner 16: ALCOOLIQUES ANONYMES (-7.37, -4.70) — club armchairs + lamp rotated level so both chairs clear the front gold title
        ("coin_aa_fauteuils.glb", (-7.38, -4.56, 0.024), 0.92, math.radians(-18.0)),
        # Corner 26: BONNE DESCENTE (-7.37, +4.70) — grand spiral staircase anchored on corner tile + slate rim, front lip open for title
        ("coin_bonne_descente_escalier.glb", (-7.44, 4.98, 0.002), 1.28, math.radians(-6.0)),
        # Corner 42: BISTRO (+7.37, +4.70) — hero speakeasy bar counter anchored on corner tile + slate rim, front lip open for title
        ("coin_bistro_comptoir.glb", (7.44, 4.92, 0.012), 1.18, math.radians(6.0)),
    ]
    for c_idx, (c_fname, c_loc, c_h, c_rz) in enumerate(corner_3d_specs):
        c_path = drunk_3d_dir / c_fname
        if c_path.exists():
            cr.import_glb(c_path, location=c_loc, rotation=(0.0, 0.0, c_rz), target_height=c_h, name=f"Drunk_Corner3D_{c_idx}_{c_path.stem}")

    # 3. Central Card Deck (3D Sabot Art Déco + crisp matching card back on deck surface)
    sabot_glb = drunk_3d_dir / "sabot_cartes_art_deco.glb"
    card_back_tex = cr.ASSETS_GLB_DIR / "textures" / "dos de carte.jpeg"
    if sabot_glb.exists():
        cr.import_glb(sabot_glb, location=(0.0, 2.15, 0.052), rotation=(0.0, 0.0, 0.0), target_height=0.50, name="Drunk_SabotCartes3D")
        if card_back_tex.exists():
            _make_textured_plane("CenterDeckTopTex", card_back_tex, 0.98, 1.36, (0.0, 2.15, 0.548), math.pi / 2.0, roughness=0.55, specular=0.14)
    else:
        _make_box("CenterDeckTrayRim", 2.28, 1.68, 0.05, (0.0, 2.15, 0.06), mat_brass, bevel=0.012)
        _make_box("CenterCardDeckBase", 2.15, 1.55, 0.36, (0.0, 2.15, 0.22), tile_mats["ivory"], bevel=0.015)
        if card_back_tex.exists():
            _make_textured_plane("CenterDeckTopTex", card_back_tex, 1.50, 2.10, (0.0, 2.15, 0.402), math.pi / 2.0, roughness=0.58, specular=0.16)

    # 4. 52 Beveled Tiles + Thin Top Color Strips + Crisp Rule Text
    transforms = _compute_tile_transforms()
    tiles_data = []
    for idx, (cx, cy, tw, th, rot_z) in enumerate(transforms):
        tdef = TILE_DEFS[idx]
        base_key = "corner" if tdef["type"] == "corner" else ("dark_card" if tdef["type"] == "card" else "ivory")
        _make_box(f"Tile_{idx:02d}", tw, th, 0.06, (cx, cy, 0.03), tile_mats[base_key], bevel=0.015)

        # Thin color strip(s) at the top/inner edge of the tile (supports 1, 2, or 3 colors)
        accents = tdef.get("accents", [])
        if accents:
            n_acc = len(accents)
            strip_thick = 0.14
            # Local +Y is toward center of board
            local_y_offset = (TILE_D / 2.0 - strip_thick / 2.0 - 0.05) if tdef["type"] != "corner" else (CORNER_S / 2.0 - strip_thick / 2.0 - 0.06)
            span_w = (TILE_W * 0.84) if tdef["type"] != "corner" else (CORNER_S * 0.84)
            seg_w = (span_w - (n_acc - 1) * 0.03) / n_acc

            cos_r, sin_r = math.cos(rot_z), math.sin(rot_z)
            for a_i, color_key in enumerate(accents):
                local_x = -span_w / 2.0 + seg_w / 2.0 + a_i * (seg_w + 0.03)
                wx = cx + local_x * cos_r - local_y_offset * sin_r
                wy = cy + local_x * sin_r + local_y_offset * cos_r
                box_w = seg_w if abs(cos_r) > 0.5 else strip_thick
                box_h = strip_thick if abs(cos_r) > 0.5 else seg_w
                _make_box(
                    f"TileAccent_{idx:02d}_{a_i}",
                    box_w,
                    box_h,
                    0.010,
                    (wx, wy, 0.061),
                    tile_mats[color_key],
                    bevel=0.003,
                )

        # Crisp rule text on tile (sleek brass-framed dark marble corners host 3D dioramas on outer half + gold title on open edge)
        if tdef["type"] == "corner":
            # Replace busy 2D corner print with sleek dark marble top + fine brushed-brass perimeter border
            _make_box(f"CornerMarble_{idx:02d}", CORNER_S * 0.94, CORNER_S * 0.94, 0.006, (cx, cy, 0.060), mat_slate_center, bevel=0.002)
            half_c = CORNER_S * 0.45
            c_len = CORNER_S * 0.92
            for b_tag, bx, by, bw, bh in [
                ("S", cx, cy - half_c, c_len, 0.022),
                ("N", cx, cy + half_c, c_len, 0.022),
                ("W", cx - half_c, cy, 0.022, c_len),
                ("E", cx + half_c, cy, 0.022, c_len),
            ]:
                _make_box(f"CornerBrass_{idx:02d}_{b_tag}", bw, bh, 0.008, (bx, by, 0.061), mat_brass, bevel=0.002)

            # Position gold corner title on the clear front lip of each corner tile (above any recessed slab apron)
            corner_text_cfg = {
                0: ("DÉPART", (cx, cy - 0.50, 0.072), 0.0, 0.165, 1.05),
                16: ("ALCOOLIQUES\nANONYMES", (cx, cy - 0.52, 0.078), 0.0, 0.108, 0.98),
                26: ("BONNE\nDESCENTE", (cx, cy - 0.54, 0.074), 0.0, 0.115, 0.98),
                42: ("BISTRO", (cx, cy - 0.53, 0.074), 0.0, 0.160, 1.05),
            }
            c_body, c_tloc, c_trz, c_tsize, c_sline = corner_text_cfg[idx]
            _add_flat_text(f"TileText_{idx:02d}", c_body, c_tloc, c_trz, c_tsize, mat_gold_ink, extrude=0.004, space_line=c_sline)
            pawn_offset = {
                0: (cx - 0.35, cy - 0.38, 0.08),
                16: (cx + 0.32, cy - 0.42, 0.08),
                26: (cx + 0.32, cy - 0.44, 0.08),
                42: (cx - 0.32, cy - 0.44, 0.08),
            }[idx]
        else:
            ink_mat = mat_gold_ink if tdef["type"] == "card" else mat_dark_ink
            txt_size = 0.105
            txt_y_offset = -0.32 if tdef["type"] == "card" else 0.0
            cos_r, sin_r = math.cos(rot_z), math.sin(rot_z)
            tx = cx - txt_y_offset * sin_r
            ty = cy + txt_y_offset * cos_r
            _add_flat_text(
                f"TileText_{idx:02d}",
                tdef["name"],
                (tx, ty, 0.062),
                rot_z,
                txt_size,
                ink_mat,
                extrude=0.003,
            )
            if tdef["type"] == "card":
                _make_textured_plane(
                    f"CardTex_{idx:02d}",
                    tex_dir / "case carte.jpeg",
                    TILE_W * 0.94,
                    TILE_D * 0.94,
                    (cx, cy, 0.062),
                    rot_z,
                    roughness=0.68,
                    specular=0.12,
                )
            pawn_offset = (cx, cy, 0.07)

        tiles_data.append(
            {
                "id": idx,
                "name": tdef["name"].replace("\n", " "),
                "type": tdef["type"],
                "accents": accents,
                "world_pos": pawn_offset,
                "building_world_pos": pawn_offset,
            }
        )

    return tiles_data


def render_4_cameras_and_sprites(
    tiles_data,
    boards_only: bool = False,
    width: int = 3840,
    height: int = 2160,
    samples: int = 96,
):
    """Render 8 4K 2.5D views (4 sides + 4 corners) + JSON layouts (+ optional sprites)."""
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    SPRITES_DIR.mkdir(parents=True, exist_ok=True)
    desktop_dir = Path(r"C:\Users\hide\Desktop\drunkopoly_4k_8vues")
    desktop_dir.mkdir(parents=True, exist_ok=True)

    scene = bpy.context.scene
    scene.render.resolution_x = width
    scene.render.resolution_y = height
    scene.render.resolution_percentage = 100
    scene.cycles.samples = samples
    scene.cycles.use_adaptive_sampling = True
    scene.cycles.adaptive_threshold = 0.02
    scene.cycles.use_denoising = True

    camera_configs = [
        # 4 side-angled 2.5D views (framed to keep all 4 hero 3D corner dioramas cleanly inside 16:9)
        ("cam_0_bottom", (3.5, -16.5, 12.6), (0.0, -0.6, 0.0), 36.0),
        ("cam_1_left", (-18.8, -3.2, 13.0), (-0.8, 0.0, 0.0), 36.0),
        ("cam_2_top", (-3.5, 16.5, 12.6), (0.0, 0.6, 0.0), 36.0),
        ("cam_3_right", (18.8, 3.2, 13.0), (0.8, 0.0, 0.0), 36.0),
        # 4 corner 3/4 views (Départ, AA, Bonne Descente, Bistro)
        ("cam_4_depart", (13.8, -12.6, 10.2), (3.2, -2.0, 0.2), 36.0),
        ("cam_5_aa", (-13.8, -12.6, 10.2), (-3.2, -2.0, 0.2), 36.0),
        ("cam_6_bonne_descente", (-13.8, 12.6, 10.2), (-3.2, 2.0, 0.2), 36.0),
        ("cam_7_bistro", (13.8, 12.6, 10.2), (3.2, 2.0, 0.2), 36.0),
    ]

    cam0_obj = None
    for idx, (cam_name, loc, target, lens) in enumerate(camera_configs):
        cam = cr.setup_camera(location=loc, target=target, lens=lens, name=cam_name)
        if idx == 0:
            cam0_obj = cam
        layout_path = OUT_DIR / f"board_layout_cam_{idx}.json"
        webp_path = OUT_DIR / f"board_cam_{idx}.webp"
        cr.export_board_layout(tiles_data, layout_path, camera=cam)
        cr.render_board(webp_path, webp_quality=90, max_kb_warning=2500)
        shutil.copy2(webp_path, desktop_dir / webp_path.name)
        shutil.copy2(layout_path, desktop_dir / layout_path.name)
        print(f"[PartyTV] Exported [{idx+1}/8] {cam_name} -> {webp_path}", flush=True)

    if boards_only:
        return

    sprite_assets = [
        ("pawn_crown", cr.ASSETS_GLB_DIR / "pawns" / "Token_Crown.glb", 0.75),
        ("pawn_tophat", cr.ASSETS_GLB_DIR / "pawns" / "Token_TopHat.glb", 0.75),
        ("pawn_car", cr.ASSETS_GLB_DIR / "pawns" / "Token_MiniCar.glb", 0.65),
        ("pawn_wine", cr.ASSETS_GLB_DIR / "drinks" / "wine-red.glb", 0.85),
        ("pawn_soda_bottle", cr.ASSETS_GLB_DIR / "drinks" / "soda-bottle.glb", 0.85),
        ("pawn_soda_can", cr.ASSETS_GLB_DIR / "drinks" / "soda-can.glb", 0.65),
        ("dice_obsidian", cr.ASSETS_GLB_DIR / "dice" / "Prop_Die_Obsidian.glb", 0.60),
    ]

    for s_name, s_path, s_height in sprite_assets:
        if not s_path.exists():
            continue
        root = cr.import_glb(s_path, location=(0.0, -1.2, 0.1), target_height=s_height, name=f"Sprite_{s_name}")
        meshes = [obj for obj in bpy.data.objects if obj == root or obj.parent == root]
        cr.render_isolated_sprite(meshes, SPRITES_DIR / f"{s_name}.webp", camera=cam0_obj, webp_quality=90)
        for obj in meshes:
            bpy.data.objects.remove(obj, do_unlink=True)


if __name__ == "__main__":
    tiles = build_board()
    if "--preview" in sys.argv:
        scene = bpy.context.scene
        scene.render.film_transparent = False
        scene.render.image_settings.file_format = "PNG"
        scene.render.image_settings.color_mode = "RGB"
        # Full-board 3/4 preview showing all 52 tiles, 3 rule plaques, 3D logo & all 4 corner vignettes
        cr.setup_camera(location=(0.0, -18.8, 14.5), target=(0.0, -0.2, 0.0), lens=35.0, name="DrunkPreviewCam")
        out_full = Path(r"C:\Users\hide\Desktop\Drunkopoly_3D_Preview.png")
        scene.render.filepath = str(out_full)
        bpy.ops.render.render(write_still=True)
        print(f"[PartyTV] Saved Drunkopoly 3D preview: {out_full} ({out_full.stat().st_size / (1024*1024):.2f} MB)", flush=True)
        # Also render angled cam_0 matching in-game TV framing
        cr.setup_camera(location=(3.5, -16.5, 12.6), target=(0.0, -0.6, 0.0), lens=36.0, name="DrunkPreviewAngleCam")
        out_ang = Path(r"C:\Users\hide\Desktop\Drunkopoly_3D_Preview_Angle.png")
        scene.render.filepath = str(out_ang)
        bpy.ops.render.render(write_still=True)
        print(f"[PartyTV] Saved Drunkopoly 3D angled preview: {out_ang} ({out_ang.stat().st_size / (1024*1024):.2f} MB)", flush=True)
    else:
        render_4_cameras_and_sprites(tiles, boards_only=("--boards-only" in sys.argv))
        print("[PartyTV] Drunkopoly 4K 8-camera pack generated successfully.", flush=True)
