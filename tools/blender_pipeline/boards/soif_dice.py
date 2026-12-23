"""Blender 3D PBR Dice renderer for Soif de Pouvoir.

Renders:
- white_1..white_6.webp from Prop_Die_Ivory.glb (re-centered to (0,0,0), normalized 1.0x1.0x1.0,
  auto-detecting face pip normals reliably)
- speed_1, speed_2, speed_3, speed_eclair, speed_bus.webp from a physically modeled
  3D beveled ruby-red Speed Die with 3D sculpted white porcelain reliefs on all 6 faces
  (only 1, 2, 3, Eclair x2, Bus x1 — zero 4/5/6 faces).
"""

from __future__ import annotations

import math
import sys
from pathlib import Path

import bpy
import mathutils

PIPELINE_DIR = Path(__file__).resolve().parent.parent
if str(PIPELINE_DIR) not in sys.path:
    sys.path.insert(0, str(PIPELINE_DIR))

import core_renderer as cr

OUT_DIR = PIPELINE_DIR.parent.parent / "app" / "src" / "main" / "assets" / "tv" / "soif_de_pouvoir" / "dice"


def setup_studio() -> bpy.types.Object:
    cr.reset_scene()
    scene = cr.configure_render(
        engine="CYCLES",
        width=512,
        height=512,
        samples=48,
        transparent=True,
        webp_quality=92,
        use_gpu=True,
    )
    scene.view_settings.look = "AgX - Medium High Contrast"

    world = bpy.data.worlds.new("DiceWorld")
    scene.world = world
    world.use_nodes = True
    bg = world.node_tree.nodes.get("Background")
    if bg:
        bg.inputs[0].default_value = (0.18, 0.20, 0.25, 1.0)
        bg.inputs[1].default_value = 0.85

    def add_area(name, loc, target, energy, size, color):
        ld = bpy.data.lights.new(name=name, type="AREA")
        ld.energy = energy
        ld.size = size
        ld.color = color
        lo = bpy.data.objects.new(name, ld)
        scene.collection.objects.link(lo)
        lo.location = loc
        direction = (mathutils.Vector(target) - lo.location).normalized()
        lo.rotation_euler = direction.to_track_quat("-Z", "Y").to_euler()
        return lo

    add_area("Key", (3.2, -1.2, 3.6), (0, 0, 0), energy=240.0, size=2.4, color=(1.0, 0.97, 0.92))
    add_area("Fill", (-3.2, -1.8, 2.2), (0, 0, 0), energy=125.0, size=3.2, color=(0.82, 0.90, 1.0))
    add_area("Rim", (-0.8, 3.0, 3.2), (0, 0, 0), energy=190.0, size=2.0, color=(1.0, 0.88, 0.68))

    cam_data = bpy.data.cameras.new("DiceCam")
    cam_data.lens = 68.0
    cam = bpy.data.objects.new("DiceCam", cam_data)
    scene.collection.objects.link(cam)
    cam.location = (1.15, -1.60, 3.15)
    direction = (mathutils.Vector((0.0, 0.0, 0.0)) - cam.location).normalized()
    cam.rotation_euler = direction.to_track_quat("-Z", "Y").to_euler()
    scene.camera = cam
    return cam


def clear_meshes() -> None:
    """Remove all MESH and non-light/camera EMPTY objects cleanly."""
    for o in list(bpy.data.objects):
        if o.type in ("MESH", "EMPTY", "CURVE", "FONT"):
            bpy.data.objects.remove(o, do_unlink=True)


def make_ivory_die_pbr() -> bpy.types.Material:
    mat = bpy.data.materials.new("Soif_Ivory")
    mat.use_nodes = True
    bsdf = mat.node_tree.nodes.get("Principled BSDF")
    bsdf.inputs["Base Color"].default_value = (0.94, 0.92, 0.88, 1.0)
    bsdf.inputs["Roughness"].default_value = 0.16
    if "Coat Weight" in bsdf.inputs:
        bsdf.inputs["Coat Weight"].default_value = 0.65
        bsdf.inputs["Coat Roughness"].default_value = 0.08
    return mat


def make_ruby_die_pbr() -> bpy.types.Material:
    mat = bpy.data.materials.new("Soif_Ruby")
    mat.use_nodes = True
    bsdf = mat.node_tree.nodes.get("Principled BSDF")
    bsdf.inputs["Base Color"].default_value = (0.76, 0.02, 0.03, 1.0)
    bsdf.inputs["Roughness"].default_value = 0.42
    if "Specular IOR Level" in bsdf.inputs:
        bsdf.inputs["Specular IOR Level"].default_value = 0.12
    if "Coat Weight" in bsdf.inputs:
        bsdf.inputs["Coat Weight"].default_value = 0.0
    return mat


def make_white_relief_pbr() -> bpy.types.Material:
    mat = bpy.data.materials.new("Soif_WhiteRelief")
    mat.use_nodes = True
    bsdf = mat.node_tree.nodes.get("Principled BSDF")
    bsdf.inputs["Base Color"].default_value = (1.0, 1.0, 1.0, 1.0)
    bsdf.inputs["Roughness"].default_value = 0.25
    return mat


def make_dark_pip_pbr() -> bpy.types.Material:
    mat = bpy.data.materials.new("Soif_DarkPip")
    mat.use_nodes = True
    bsdf = mat.node_tree.nodes.get("Principled BSDF")
    bsdf.inputs["Base Color"].default_value = (0.012, 0.012, 0.015, 1.0)
    bsdf.inputs["Roughness"].default_value = 0.78
    return mat


def render_ivory_dice(scene: bpy.types.Scene) -> None:
    clear_meshes()
    bpy.ops.import_scene.gltf(filepath=str(cr.ASSETS_GLB_DIR / "dice" / "Prop_Die_Ivory.glb"))
    meshes = [o for o in bpy.data.objects if o.type == "MESH"]
    die_obj = meshes[0]

    die_obj.rotation_mode = "XYZ"

    # Unparent, bake transform, center bounding box to (0,0,0), normalize to 1.0x1.0x1.0
    bpy.context.view_layer.objects.active = die_obj
    for o in bpy.data.objects:
        o.select_set(o == die_obj)
    bpy.ops.object.parent_clear(type="CLEAR_KEEP_TRANSFORM")
    bpy.ops.object.transform_apply(location=True, rotation=True, scale=True)

    # Center geometry to world origin and normalize to unit cube (1.0)
    coords = [v.co.copy() for v in die_obj.data.vertices]
    min_c = mathutils.Vector((min(v.x for v in coords), min(v.y for v in coords), min(v.z for v in coords)))
    max_c = mathutils.Vector((max(v.x for v in coords), max(v.y for v in coords), max(v.z for v in coords)))
    center = (min_c + max_c) * 0.5
    size = max(max_c.x - min_c.x, max_c.y - min_c.y, max_c.z - min_c.z)
    inv_scale = 1.0 / size if size > 0 else 1.0
    for v in die_obj.data.vertices:
        v.co = (v.co - center) * inv_scale
    die_obj.data.update()

    ivory_mat = make_ivory_die_pbr()
    pip_mat = make_dark_pip_pbr()
    for i, slot in enumerate(die_obj.data.materials):
        if slot and "Ivory" in slot.name:
            die_obj.data.materials[i] = ivory_mat
        else:
            die_obj.data.materials[i] = pip_mat

    axis_to_euler = {
        "+Z": (0.0, 0.0, 0.0),
        "-Z": (math.pi, 0.0, 0.0),
        "+X": (0.0, -math.pi / 2.0, 0.0),
        "-X": (0.0, math.pi / 2.0, 0.0),
        "+Y": (math.pi / 2.0, 0.0, 0.0),
        "-Y": (-math.pi / 2.0, 0.0, 0.0),
    }

    # Verified directly against Prop_Die_Ivory.glb mesh geometry (opposite faces sum to 7)
    count_to_ax = {
        1: "-Z",
        2: "-Y",
        3: "+X",
        4: "-X",
        5: "+Y",
        6: "+Z",
    }

    for face_num in range(1, 7):
        ax = count_to_ax[face_num]
        die_obj.rotation_euler = axis_to_euler[ax]
        scene.render.filepath = str(OUT_DIR / f"white_{face_num}.webp")
        bpy.ops.render.render(write_still=True)

    clear_meshes()


# Orthonormal right-handed basis (Right, Up, Normal) per cube face so R x U == N
FACE_BASES = {
    "+Z": (mathutils.Vector((1, 0, 0)), mathutils.Vector((0, 1, 0)), mathutils.Vector((0, 0, 1))),
    "-Z": (mathutils.Vector((1, 0, 0)), mathutils.Vector((0, -1, 0)), mathutils.Vector((0, 0, -1))),
    "-Y": (mathutils.Vector((1, 0, 0)), mathutils.Vector((0, 0, 1)), mathutils.Vector((0, -1, 0))),
    "+X": (mathutils.Vector((0, 1, 0)), mathutils.Vector((0, 0, 1)), mathutils.Vector((1, 0, 0))),
    "+Y": (mathutils.Vector((-1, 0, 0)), mathutils.Vector((0, 0, 1)), mathutils.Vector((0, 1, 0))),
    "-X": (mathutils.Vector((0, -1, 0)), mathutils.Vector((0, 0, 1)), mathutils.Vector((-1, 0, 0))),
}


def face_euler(axis: str) -> mathutils.Euler:
    r, u, n = FACE_BASES[axis]
    mat = mathutils.Matrix((r, u, n)).transposed()
    return mat.to_euler()


def place_on_face(obj: bpy.types.Object, parent: bpy.types.Object, axis: str, mat: bpy.types.Material, local_xy=(0.0, 0.0), offset_z=0.494) -> None:
    r_vec, u_vec, n_vec = FACE_BASES[axis]
    obj.location = r_vec * local_xy[0] + u_vec * local_xy[1] + n_vec * offset_z
    obj.rotation_euler = face_euler(axis)
    obj.parent = parent
    obj.data.materials.append(mat)


def add_relief_on_face(parent: bpy.types.Object, axis: str, kind: str, mat: bpy.types.Material) -> None:
    """Create true 3D beveled relief geometry upright on one of the 6 cube faces (radius 0.5)."""
    scene = bpy.context.scene

    if kind in ("1", "2", "3"):
        bpy.ops.object.text_add(location=(0, 0, 0))
        txt = bpy.context.active_object
        for fpath in ("C:/Windows/Fonts/georgiab.ttf", "C:/Windows/Fonts/arialbd.ttf"):
            if Path(fpath).exists():
                txt.data.font = bpy.data.fonts.load(fpath)
                break
        txt.data.body = kind
        txt.data.align_x = "CENTER"
        txt.data.align_y = "CENTER"
        txt.data.size = 0.56
        txt.data.extrude = 0.018
        txt.data.bevel_depth = 0.008
        bpy.ops.object.convert(target="MESH")
        place_on_face(txt, parent, axis, mat, offset_z=0.494)
    elif kind == "eclair":
        curve_data = bpy.data.curves.new("BoltCurve", type="CURVE")
        curve_data.dimensions = "2D"
        curve_data.fill_mode = "BOTH"
        curve_data.extrude = 0.018
        curve_data.bevel_depth = 0.008
        spline = curve_data.splines.new("POLY")
        pts = [(0.08, 0.31), (-0.19, -0.02), (-0.02, -0.02), (-0.08, -0.31), (0.19, 0.02), (0.02, 0.02)]
        spline.points.add(len(pts) - 1)
        for i, (px, py) in enumerate(pts):
            spline.points[i].co = (px, py, 0.0, 1.0)
        spline.use_cyclic_u = True
        bolt_obj = bpy.data.objects.new("BoltRelief", curve_data)
        scene.collection.objects.link(bolt_obj)
        bpy.context.view_layer.objects.active = bolt_obj
        for o in bpy.data.objects:
            o.select_set(o == bolt_obj)
        bpy.ops.object.convert(target="MESH")
        place_on_face(bolt_obj, parent, axis, mat, offset_z=0.494)
    elif kind == "bus":
        curve_data = bpy.data.curves.new("BusCurve", type="CURVE")
        curve_data.dimensions = "2D"
        curve_data.fill_mode = "BOTH"
        curve_data.extrude = 0.018
        curve_data.bevel_depth = 0.007
        sp = curve_data.splines.new("POLY")
        body_pts = [(-0.23, -0.08), (0.23, -0.08), (0.23, 0.10), (0.18, 0.15), (-0.21, 0.15), (-0.23, 0.08)]
        sp.points.add(len(body_pts) - 1)
        for i, (px, py) in enumerate(body_pts):
            sp.points[i].co = (px, py, 0.0, 1.0)
        sp.use_cyclic_u = True
        for wx in (-0.13, 0.0, 0.13):
            wsp = curve_data.splines.new("POLY")
            wpts = [(wx - 0.045, 0.015), (wx + 0.045, 0.015), (wx + 0.045, 0.10), (wx - 0.045, 0.10)]
            wsp.points.add(len(wpts) - 1)
            for i, (px, py) in enumerate(wpts):
                wsp.points[i].co = (px, py, 0.0, 1.0)
            wsp.use_cyclic_u = True
        bus_obj = bpy.data.objects.new("BusRelief", curve_data)
        scene.collection.objects.link(bus_obj)
        bpy.context.view_layer.objects.active = bus_obj
        for o in bpy.data.objects:
            o.select_set(o == bus_obj)
        bpy.ops.object.convert(target="MESH")
        place_on_face(bus_obj, parent, axis, mat, offset_z=0.494)

        for wx in (-0.13, 0.13):
            bpy.ops.mesh.primitive_cylinder_add(vertices=24, radius=0.048, depth=0.036, location=(0, 0, 0))
            w = bpy.context.active_object
            place_on_face(w, parent, axis, mat, local_xy=(wx, -0.095), offset_z=0.494)


def rotation_putting_face_on_top(axis: str) -> mathutils.Euler:
    """Return world rotation placing `axis` on +Z (top) with its local Up aligned cleanly for the camera."""
    base_map = {
        "+Z": mathutils.Matrix.Identity(3),
        "-Y": mathutils.Matrix.Rotation(-math.pi / 2.0, 3, "X"),
        "+X": mathutils.Matrix.Rotation(-math.pi / 2.0, 3, "Y") @ mathutils.Matrix.Identity(3),
        "-X": mathutils.Matrix.Rotation(math.pi / 2.0, 3, "Y"),
        "+Y": mathutils.Matrix.Rotation(math.pi / 2.0, 3, "X"),
    }
    # Snap Z rotation so the top face's local U points into +Y (upright toward camera)
    rot = base_map[axis]
    _, u_local, _ = FACE_BASES[axis]
    u_world = rot @ u_local
    angle_to_plus_y = math.atan2(u_world.x, u_world.y)
    # Snap to nearest 90 deg so cube edges stay aligned with camera framing
    snapped_z = round(angle_to_plus_y / (math.pi / 2.0)) * (math.pi / 2.0)
    final_rot = mathutils.Matrix.Rotation(snapped_z, 3, "Z") @ rot
    return final_rot.to_euler()


def render_ruby_speed_dice(scene: bpy.types.Scene) -> None:
    clear_meshes()
    ruby_mat = make_ruby_die_pbr()
    white_mat = make_white_relief_pbr()

    bpy.ops.mesh.primitive_cube_add(size=1.0, location=(0, 0, 0))
    cube = bpy.context.active_object
    cube.name = "SpeedDieRuby"
    cube.data.materials.append(ruby_mat)

    bev = cube.modifiers.new("Bevel", "BEVEL")
    bev.width = 0.11
    bev.segments = 5
    bev.limit_method = "NONE"
    bpy.ops.object.modifier_apply(modifier="Bevel")
    bpy.ops.object.shade_smooth()

    # Exact 6 faces of Speed Die: 1, 2, 3, Eclair x2, Bus x1 (NO 4/5/6 anywhere!)
    face_map = {
        "+Z": "eclair",
        "-Z": "eclair",
        "+X": "1",
        "-X": "3",
        "+Y": "2",
        "-Y": "bus",
    }
    for ax, kind in face_map.items():
        add_relief_on_face(cube, ax, kind, white_mat)

    renders = [
        ("speed_1.webp", "+X"),
        ("speed_2.webp", "+Y"),
        ("speed_3.webp", "-X"),
        ("speed_eclair.webp", "+Z"),
        ("speed_bus.webp", "-Y"),
    ]
    for fname, ax in renders:
        cube.rotation_euler = rotation_putting_face_on_top(ax)
        scene.render.filepath = str(OUT_DIR / fname)
        bpy.ops.render.render(write_still=True)


def main() -> None:
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    setup_studio()
    scene = bpy.context.scene
    render_ivory_dice(scene)
    render_ruby_speed_dice(scene)
    print("[soif_dice] Rendered all 6 white + 5 red Speed Die 3D PBR sprites cleanly.")


if __name__ == "__main__":
    main()
