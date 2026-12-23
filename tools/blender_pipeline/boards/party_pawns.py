"""PartyTV Universal Selfie-Medallion Pawns — 6 colors x 4 camera angles.

Generates transparent RGBA `.webp` pawn sprites with a hollow circular
medallion window so Jetpack Compose can composite the player's selfie
pixel-perfectly inside the 3D frame.

Run headless with Blender:
  & "C:\\Program Files\\Blender Foundation\\Blender 5.3\\blender.exe" -b -P tools\\blender_pipeline\\boards\\party_pawns.py
"""

from __future__ import annotations

import json
import math
import sys
from pathlib import Path

import bpy
import mathutils

PIPELINE_DIR = Path(__file__).resolve().parents[1]
if str(PIPELINE_DIR) not in sys.path:
    sys.path.insert(0, str(PIPELINE_DIR))

import core_renderer as cr  # noqa: E402

OUT_DIR = cr.OUTPUT_DIR / "pawns"

PAWN_COLORS = {
    "purple": (0.42, 0.14, 0.68, 1.0),
    "yellow": (0.92, 0.72, 0.10, 1.0),
    "red": (0.78, 0.10, 0.12, 1.0),
    "blue": (0.12, 0.38, 0.85, 1.0),
    "green": (0.12, 0.60, 0.24, 1.0),
    "white": (0.86, 0.88, 0.90, 1.0),
}

# Selfie window center in 3D world space (when pawn sits at origin)
WINDOW_CENTER_3D = (0.0, 0.0, 0.78)
WINDOW_RADIUS_3D = 0.37


def _build_pawn_mesh(mat_body, mat_trim):
    """Build a sculpted metallic pedestal + circular medallion frame with hollow center."""
    objs = []

    # 1. Compact Pedestal base (shorter so the selfie medallion dominates)
    profile_pts = [
        (0.38, 0.0, 0.0),
        (0.39, 0.0, 0.035),
        (0.34, 0.0, 0.07),
        (0.28, 0.0, 0.12),
        (0.18, 0.0, 0.20),
        (0.14, 0.0, 0.28),
        (0.18, 0.0, 0.33),
        (0.14, 0.0, 0.36),
        (0.0, 0.0, 0.36),
    ]
    mesh = bpy.data.meshes.new("PawnPedestalMesh")
    mesh.from_pydata(profile_pts, [(i, i + 1) for i in range(len(profile_pts) - 1)], [])
    pedestal = bpy.data.objects.new("PawnPedestal", mesh)
    bpy.context.scene.collection.objects.link(pedestal)

    screw = pedestal.modifiers.new("Screw", "SCREW")
    screw.axis = "Z"
    screw.steps = 48
    screw.render_steps = 48
    pedestal.data.materials.append(mat_body)
    for poly in pedestal.data.polygons:
        poly.use_smooth = True
    objs.append(pedestal)

    # 2. Gold/Silver trim rings on pedestal
    for idx, (z_pos, rad, thick) in enumerate([(0.05, 0.37, 0.020), (0.16, 0.24, 0.018), (0.32, 0.185, 0.020)]):
        bpy.ops.mesh.primitive_torus_add(
            major_radius=rad,
            minor_radius=thick,
            major_segments=48,
            minor_segments=16,
            location=(0.0, 0.0, z_pos),
        )
        ring = bpy.context.active_object
        ring.name = f"PawnTrimRing_{idx}"
        ring.data.materials.append(mat_trim)
        for poly in ring.data.polygons:
            poly.use_smooth = True
        objs.append(ring)

    # 3. Large Circular Medallion Frame (hollow center for selfie)
    bpy.ops.mesh.primitive_torus_add(
        major_radius=0.42,
        minor_radius=0.052,
        major_segments=64,
        minor_segments=20,
        location=WINDOW_CENTER_3D,
        rotation=(math.pi / 2.0, 0.0, 0.0),
    )
    medallion = bpy.context.active_object
    medallion.name = "PawnMedallion"
    medallion.data.materials.append(mat_body)
    for poly in medallion.data.polygons:
        poly.use_smooth = True
    objs.append(medallion)

    # Inner gold/silver bezel ring
    bpy.ops.mesh.primitive_torus_add(
        major_radius=0.375,
        minor_radius=0.020,
        major_segments=64,
        minor_segments=16,
        location=WINDOW_CENTER_3D,
        rotation=(math.pi / 2.0, 0.0, 0.0),
    )
    bezel = bpy.context.active_object
    bezel.name = "PawnBezel"
    bezel.data.materials.append(mat_trim)
    for poly in bezel.data.polygons:
        poly.use_smooth = True
    objs.append(bezel)

    # Outer gold/silver bezel ring
    bpy.ops.mesh.primitive_torus_add(
        major_radius=0.465,
        minor_radius=0.018,
        major_segments=64,
        minor_segments=16,
        location=WINDOW_CENTER_3D,
        rotation=(math.pi / 2.0, 0.0, 0.0),
    )
    outer_bezel = bpy.context.active_object
    outer_bezel.name = "PawnOuterBezel"
    outer_bezel.data.materials.append(mat_trim)
    for poly in outer_bezel.data.polygons:
        poly.use_smooth = True
    objs.append(outer_bezel)

    return objs


def generate_pawns():
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    cr.reset_scene()
    cr.configure_render(engine="CYCLES", width=512, height=640, samples=48, transparent=True, webp_quality=92)
    cr.setup_warm_studio_lighting(target=(0.0, 0.0, 0.65), scale=0.35, key_energy=450.0, fill_energy=180.0, rim_energy=260.0)

    # 4 camera angles matching the 4 board perspectives (front, left-3/4, back, right-3/4)
    cam_angles = [
        ("cam_0", (0.0, -2.6, 1.35)),
        ("cam_1", (-1.1, -2.35, 1.35)),
        ("cam_2", (0.0, 2.6, 1.35)),
        ("cam_3", (1.1, -2.35, 1.35)),
    ]

    meta = {"sprite_size": {"width": 512, "height": 640}, "cameras": {}, "colors": list(PAWN_COLORS.keys())}

    for cam_name, loc in cam_angles:
        cam = cr.setup_camera(location=loc, target=(0.0, 0.0, 0.65), lens=50.0, name=cam_name)
        center_px = cr.project_world_to_pixel(WINDOW_CENTER_3D, camera=cam)
        edge_px = cr.project_world_to_pixel(
            (WINDOW_CENTER_3D[0] + WINDOW_RADIUS_3D, WINDOW_CENTER_3D[1], WINDOW_CENTER_3D[2]),
            camera=cam,
        )
        radius_px = round(math.hypot(edge_px["x"] - center_px["x"], edge_px["y"] - center_px["y"]), 2)
        meta["cameras"][cam_name] = {
            "selfie_center": {"x": center_px["x"], "y": center_px["y"]},
            "selfie_radius_px": radius_px,
        }

    (OUT_DIR / "pawn_layout.json").write_text(json.dumps(meta, indent=2), encoding="utf-8")

    mat_trim_gold = cr.create_pbr_material("PawnTrimGold", (0.88, 0.70, 0.26), roughness=0.22, metallic=0.92)

    for color_name, rgba in PAWN_COLORS.items():
        mat_body = cr.create_pbr_material(f"PawnBody_{color_name}", rgba, roughness=0.20, metallic=0.75, coat_weight=0.4)
        pawn_objs = _build_pawn_mesh(mat_body, mat_trim_gold)

        for cam_name, _loc in cam_angles:
            cam = bpy.data.objects[cam_name]
            cr.render_isolated_sprite(
                pawn_objs,
                OUT_DIR / f"pawn_{color_name}_{cam_name}.webp",
                camera=cam,
                webp_quality=92,
            )

        for obj in pawn_objs:
            bpy.data.objects.remove(obj, do_unlink=True)

    print("[PartyTV] Generated 24 universal selfie-medallion pawn sprites (6 colors x 4 angles).")


if __name__ == "__main__":
    generate_pawns()
