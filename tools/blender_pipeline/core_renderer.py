"""Common Blender headless rendering and 3D-to-2D projection engine for PartyTV.

Designed for Blender 3.6 LTS and 4.x+ in headless mode (`blender -b -P ...`).
Produces 1920x1080 WebP board renders, transparent isolated sprites, and
pixel-accurate JSON layout coordinates via `world_to_camera_view`.
"""

from __future__ import annotations

import json
import os
from pathlib import Path
from typing import Any, Iterable, Optional, Sequence

import bpy
import bpy_extras.object_utils
import mathutils

PIPELINE_DIR = Path(__file__).resolve().parent
ASSETS_GLB_DIR = PIPELINE_DIR / "assets_glb"
BOARDS_DIR = PIPELINE_DIR / "boards"
OUTPUT_DIR = PIPELINE_DIR / "output"


def reset_scene() -> bpy.types.Scene:
    """Remove all objects and purge orphan data blocks from the active scene."""
    if bpy.context.object and bpy.context.object.mode != "OBJECT":
        bpy.ops.object.mode_set(mode="OBJECT")

    bpy.ops.object.select_all(action="SELECT")
    bpy.ops.object.delete(use_global=False)

    for block_collection in (
        bpy.data.meshes,
        bpy.data.materials,
        bpy.data.lights,
        bpy.data.cameras,
        bpy.data.images,
        bpy.data.textures,
    ):
        for block in list(block_collection):
            if block.users == 0:
                block_collection.remove(block)

    return bpy.context.scene


def _configure_cycles_gpu(scene: bpy.types.Scene) -> str:
    """Attempt to enable GPU rendering for Cycles; fall back to CPU safely."""
    try:
        prefs = bpy.context.preferences.addons["cycles"].preferences
        for compute_type in ("OPTIX", "CUDA", "HIP", "ONEAPI", "METAL"):
            try:
                prefs.compute_device_type = compute_type
                prefs.get_devices()
                devices = [d for d in prefs.devices if d.type != "CPU"]
                if devices:
                    for d in prefs.devices:
                        d.use = d.type != "CPU"
                    scene.cycles.device = "GPU"
                    return compute_type
            except Exception:
                continue
    except Exception:
        pass

    scene.cycles.device = "CPU"
    return "CPU"


def configure_render(
    engine: str = "CYCLES",
    width: int = 1920,
    height: int = 1080,
    samples: int = 64,
    transparent: bool = False,
    webp_quality: int = 85,
    use_gpu: bool = True,
) -> bpy.types.Scene:
    """Configure render engine, resolution, color management, and WebP output."""
    scene = bpy.context.scene
    render = scene.render

    if engine.upper() in ("EEVEE", "BLENDER_EEVEE", "BLENDER_EEVEE_NEXT"):
        available_engines = {
            item.identifier
            for item in bpy.types.RenderSettings.bl_rna.properties["engine"].enum_items
        }
        render.engine = (
            "BLENDER_EEVEE_NEXT"
            if "BLENDER_EEVEE_NEXT" in available_engines
            else "BLENDER_EEVEE"
        )
        if hasattr(scene, "eevee"):
            scene.eevee.taa_render_samples = samples
    else:
        render.engine = "CYCLES"
        scene.cycles.samples = samples
        scene.cycles.use_adaptive_sampling = True
        scene.cycles.use_denoising = True
        if hasattr(scene.cycles, "denoiser"):
            try:
                scene.cycles.denoiser = "OPENIMAGEDENOISE"
            except Exception:
                pass
        if use_gpu:
            _configure_cycles_gpu(scene)
        else:
            scene.cycles.device = "CPU"

    render.resolution_x = width
    render.resolution_y = height
    render.resolution_percentage = 100
    render.film_transparent = transparent

    # Color management: prefer AgX (Blender 4.x), fall back to Filmic (3.6)
    try:
        scene.view_settings.view_transform = "AgX"
        scene.view_settings.look = "AgX - Medium High Contrast"
    except Exception:
        try:
            scene.view_settings.view_transform = "Filmic"
            scene.view_settings.look = "Medium High Contrast"
        except Exception:
            pass

    render.image_settings.file_format = "WEBP"
    render.image_settings.color_mode = "RGBA" if transparent else "RGB"
    render.image_settings.quality = webp_quality

    return scene


def setup_camera(
    location: Sequence[float],
    target: Sequence[float] = (0.0, 0.0, 0.0),
    lens: float = 50.0,
    ortho: bool = False,
    ortho_scale: float = 15.0,
    dof_fstop: Optional[float] = None,
    name: str = "MainCamera",
) -> bpy.types.Object:
    """Create and orient the active scene camera toward `target`."""
    scene = bpy.context.scene
    cam_data = bpy.data.cameras.new(name=name)
    cam_data.type = "ORTHO" if ortho else "PERSP"
    if ortho:
        cam_data.ortho_scale = ortho_scale
    else:
        cam_data.lens = lens

    if dof_fstop is not None:
        cam_data.dof.use_dof = True
        cam_data.dof.aperture_fstop = dof_fstop
        cam_data.dof.focus_distance = (
            mathutils.Vector(target) - mathutils.Vector(location)
        ).length

    cam_obj = bpy.data.objects.new(name=name, object_data=cam_data)
    scene.collection.objects.link(cam_obj)

    loc_vec = mathutils.Vector(location)
    target_vec = mathutils.Vector(target)
    cam_obj.location = loc_vec
    direction = target_vec - loc_vec
    cam_obj.rotation_euler = direction.to_track_quat("-Z", "Y").to_euler()

    scene.camera = cam_obj
    return cam_obj


def _add_area_light(
    name: str,
    location: Sequence[float],
    target: Sequence[float],
    energy: float,
    color: Sequence[float],
    size: float,
) -> bpy.types.Object:
    """Create an area light aimed at `target`."""
    scene = bpy.context.scene
    light_data = bpy.data.lights.new(name=name, type="AREA")
    light_data.energy = energy
    light_data.color = color
    light_data.size = size

    light_obj = bpy.data.objects.new(name=name, object_data=light_data)
    scene.collection.objects.link(light_obj)

    loc_vec = mathutils.Vector(location)
    light_obj.location = loc_vec
    direction = mathutils.Vector(target) - loc_vec
    light_obj.rotation_euler = direction.to_track_quat("-Z", "Y").to_euler()
    return light_obj


def setup_warm_studio_lighting(
    target: Sequence[float] = (0.0, 0.0, 0.0),
    scale: float = 1.0,
    key_energy: float = 1800.0,
    fill_energy: float = 600.0,
    rim_energy: float = 900.0,
) -> dict[str, bpy.types.Object]:
    """Set up a warm 3-point studio area-light rig and subtle ambient world."""
    tx, ty, tz = target
    key = _add_area_light(
        "StudioKeyLight",
        location=(tx + 8.0 * scale, ty - 7.0 * scale, tz + 10.0 * scale),
        target=target,
        energy=key_energy,
        color=(1.0, 0.92, 0.82),
        size=4.5 * scale,
    )
    fill = _add_area_light(
        "StudioFillLight",
        location=(tx - 9.0 * scale, ty - 4.0 * scale, tz + 6.0 * scale),
        target=target,
        energy=fill_energy,
        color=(0.82, 0.90, 1.0),
        size=7.0 * scale,
    )
    rim = _add_area_light(
        "StudioRimLight",
        location=(tx - 2.0 * scale, ty + 9.0 * scale, tz + 7.5 * scale),
        target=target,
        energy=rim_energy,
        color=(1.0, 0.85, 0.65),
        size=3.5 * scale,
    )

    scene = bpy.context.scene
    if scene.world is None:
        scene.world = bpy.data.worlds.new("PartyTVWorld")
    scene.world.use_nodes = True
    bg = scene.world.node_tree.nodes.get("Background")
    if bg is not None:
        bg.inputs[0].default_value = (0.06, 0.045, 0.035, 1.0)
        bg.inputs[1].default_value = 0.65

    return {"key": key, "fill": fill, "rim": rim}


def _set_bsdf_input(
    bsdf: bpy.types.Node, names: Sequence[str], value: Any
) -> None:
    """Set the first matching input socket name on a Principled BSDF node."""
    for name in names:
        sock = bsdf.inputs.get(name)
        if sock is not None:
            sock.default_value = value
            return


def create_pbr_material(
    name: str,
    base_color: Sequence[float],
    roughness: float = 0.45,
    metallic: float = 0.0,
    specular: float = 0.5,
    coat_weight: float = 0.0,
    emission_color: Optional[Sequence[float]] = None,
    emission_strength: float = 0.0,
) -> bpy.types.Material:
    """Create a Principled BSDF PBR material compatible with Blender 3.x and 4.x."""
    mat = bpy.data.materials.new(name=name)
    mat.use_nodes = True
    bsdf = mat.node_tree.nodes.get("Principled BSDF")
    if bsdf is None:
        return mat

    rgba = (
        tuple(base_color)
        if len(base_color) == 4
        else (base_color[0], base_color[1], base_color[2], 1.0)
    )
    _set_bsdf_input(bsdf, ("Base Color",), rgba)
    _set_bsdf_input(bsdf, ("Roughness",), roughness)
    _set_bsdf_input(bsdf, ("Metallic",), metallic)
    _set_bsdf_input(bsdf, ("Specular IOR Level", "Specular"), specular)
    _set_bsdf_input(bsdf, ("Coat Weight", "Clearcoat"), coat_weight)

    if emission_color is not None and emission_strength > 0.0:
        em_rgba = (
            tuple(emission_color)
            if len(emission_color) == 4
            else (emission_color[0], emission_color[1], emission_color[2], 1.0)
        )
        _set_bsdf_input(bsdf, ("Emission Color", "Emission"), em_rgba)
        _set_bsdf_input(bsdf, ("Emission Strength",), emission_strength)

    return mat


def add_bevel_modifier(
    obj: bpy.types.Object, width: float = 0.02, segments: int = 3
) -> bpy.types.Modifier:
    """Add a Bevel modifier and enable smooth shading on a mesh object."""
    mod = obj.modifiers.new(name="Bevel", type="BEVEL")
    mod.width = width
    mod.segments = segments
    mod.limit_method = "ANGLE"

    if obj.type == "MESH" and obj.data is not None:
        for poly in obj.data.polygons:
            poly.use_smooth = True
    return mod


def import_glb(
    filepath_or_name: str | Path,
    location: Sequence[float] = (0.0, 0.0, 0.0),
    rotation: Sequence[float] = (0.0, 0.0, 0.0),
    scale: float = 1.0,
    target_height: Optional[float] = None,
    normalize_base_z: bool = True,
    name: Optional[str] = None,
    collection: Optional[bpy.types.Collection] = None,
) -> bpy.types.Object:
    """Import a `.glb`/`.gltf` asset from `assets_glb/` or an explicit path.

    Returns an Empty parent object controlling the imported hierarchy.
    """
    path = Path(filepath_or_name)
    if not path.is_absolute() and not path.exists():
        path = ASSETS_GLB_DIR / path
    if not path.exists():
        raise FileNotFoundError(f"GLB asset not found: {path}")

    scene = bpy.context.scene
    before = set(bpy.data.objects)
    bpy.ops.import_scene.gltf(filepath=str(path))
    imported = [obj for obj in bpy.data.objects if obj not in before]

    root_name = name or path.stem
    root = bpy.data.objects.new(name=root_name, object_data=None)
    target_col = collection or scene.collection
    target_col.objects.link(root)

    top_level = [obj for obj in imported if obj.parent is None]
    for obj in top_level:
        obj.parent = root

    bpy.context.view_layer.update()

    if normalize_base_z or target_height is not None:
        meshes = [obj for obj in imported if obj.type == "MESH"]
        if meshes:
            min_z = float("inf")
            max_z = float("-inf")
            for m in meshes:
                for corner in m.bound_box:
                    world_pt = m.matrix_world @ mathutils.Vector(corner)
                    min_z = min(min_z, world_pt.z)
                    max_z = max(max_z, world_pt.z)

            height = max(max_z - min_z, 1e-6)
            if target_height is not None:
                factor = target_height / height
                root.scale = (factor, factor, factor)
                bpy.context.view_layer.update()
                min_z *= factor
            if normalize_base_z:
                for obj in top_level:
                    obj.location.z -= min_z

    if target_height is None and scale != 1.0:
        root.scale = (scale, scale, scale)

    root.location = tuple(location)
    root.rotation_euler = tuple(rotation)
    bpy.context.view_layer.update()
    return root


def project_world_to_pixel(
    world_pos: Sequence[float] | mathutils.Vector,
    scene: Optional[bpy.types.Scene] = None,
    camera: Optional[bpy.types.Object] = None,
) -> dict[str, Any]:
    """Project a 3D world coordinate into 2D top-left Android/Compose pixels."""
    scene = scene or bpy.context.scene
    camera = camera or scene.camera
    if camera is None:
        raise RuntimeError("No active camera in scene for projection.")

    bpy.context.view_layer.update()

    width = scene.render.resolution_x
    height = scene.render.resolution_y
    co_2d = bpy_extras.object_utils.world_to_camera_view(
        scene, camera, mathutils.Vector(world_pos)
    )

    px_x = round(co_2d.x * width, 2)
    px_y = round((1.0 - co_2d.y) * height, 2)
    depth = round(co_2d.z, 4)
    in_frame = 0.0 <= co_2d.x <= 1.0 and 0.0 <= co_2d.y <= 1.0 and co_2d.z > 0.0

    return {"x": px_x, "y": px_y, "depth": depth, "in_frame": in_frame}


def export_board_layout(
    tiles_data: Sequence[dict[str, Any]],
    output_path: str | Path,
    scene: Optional[bpy.types.Scene] = None,
    camera: Optional[bpy.types.Object] = None,
) -> Path:
    """Project board tiles and optional building slots into `board_layout.json`."""
    scene = scene or bpy.context.scene
    camera = camera or scene.camera
    if camera is None:
        raise RuntimeError("No active camera in scene for layout export.")

    projected_tiles: list[dict[str, Any]] = []
    for idx, tile in enumerate(tiles_data):
        tile_id = tile.get("id", idx)
        if "world_pos" in tile:
            world_pos = tile["world_pos"]
        elif "object" in tile:
            world_pos = tile["object"].matrix_world.translation
        else:
            raise KeyError(f"Tile {tile_id} must define 'world_pos' or 'object'.")

        proj = project_world_to_pixel(world_pos, scene=scene, camera=camera)

        entry: dict[str, Any] = {
            "id": tile_id,
            "x": proj["x"],
            "y": proj["y"],
            "depth": proj["depth"],
            "in_frame": proj["in_frame"],
        }

        if "building_world_pos" in tile or "building_object" in tile:
            b_pos = (
                tile["building_world_pos"]
                if "building_world_pos" in tile
                else tile["building_object"].matrix_world.translation
            )
            b_proj = project_world_to_pixel(b_pos, scene=scene, camera=camera)
            entry["building_slot"] = {"x": b_proj["x"], "y": b_proj["y"]}
        else:
            entry["building_slot"] = {"x": proj["x"], "y": proj["y"]}

        for key, val in tile.items():
            if key not in (
                "id",
                "world_pos",
                "object",
                "building_world_pos",
                "building_object",
            ):
                entry[key] = val

        projected_tiles.append(entry)

    # Larger depth = farther from camera = lower z_order
    sorted_by_depth = sorted(
        range(len(projected_tiles)),
        key=lambda i: projected_tiles[i]["depth"],
        reverse=True,
    )
    for z_idx, tile_idx in enumerate(sorted_by_depth):
        projected_tiles[tile_idx]["z_order"] = z_idx

    payload = {
        "resolution": {
            "width": scene.render.resolution_x,
            "height": scene.render.resolution_y,
        },
        "camera": {
            "name": camera.name,
            "location": [round(v, 4) for v in camera.location],
            "type": camera.data.type,
        },
        "tiles": projected_tiles,
    }

    out_path = Path(output_path)
    out_path.parent.mkdir(parents=True, exist_ok=True)
    out_path.write_text(json.dumps(payload, indent=2, ensure_ascii=False), encoding="utf-8")
    return out_path


def render_board(
    output_path: str | Path,
    scene: Optional[bpy.types.Scene] = None,
    webp_quality: int = 85,
    max_kb_warning: int = 400,
) -> Path:
    """Render the full 1080p opaque board to WebP and report file size."""
    scene = scene or bpy.context.scene
    out_path = Path(output_path)
    out_path.parent.mkdir(parents=True, exist_ok=True)

    scene.render.film_transparent = False
    scene.render.image_settings.file_format = "WEBP"
    scene.render.image_settings.color_mode = "RGB"
    scene.render.image_settings.quality = webp_quality
    scene.render.filepath = str(out_path)

    bpy.ops.render.render(write_still=True)

    if out_path.exists():
        size_kb = out_path.stat().st_size / 1024.0
        print(f"[PartyTV] Rendered {out_path.name}: {size_kb:.1f} KB")
        if size_kb > max_kb_warning:
            print(
                f"[PartyTV] WARNING: {out_path.name} ({size_kb:.1f} KB) exceeds "
                f"{max_kb_warning} KB target for Fire TV Stick."
            )
    return out_path


def render_isolated_sprite(
    objects_to_show: Iterable[bpy.types.Object],
    output_path: str | Path,
    scene: Optional[bpy.types.Scene] = None,
    camera: Optional[bpy.types.Object] = None,
    webp_quality: int = 90,
) -> Path:
    """Render specific objects with transparent background using the same camera."""
    scene = scene or bpy.context.scene
    if camera is not None:
        scene.camera = camera

    show_set = set(objects_to_show)
    prev_hide = {obj: obj.hide_render for obj in bpy.data.objects}
    prev_transparent = scene.render.film_transparent
    prev_format = scene.render.image_settings.file_format
    prev_color_mode = scene.render.image_settings.color_mode
    prev_quality = scene.render.image_settings.quality

    out_path = Path(output_path)
    out_path.parent.mkdir(parents=True, exist_ok=True)

    try:
        for obj in bpy.data.objects:
            if obj.type in ("LIGHT", "CAMERA"):
                continue
            obj.hide_render = obj not in show_set

        scene.render.film_transparent = True
        scene.render.image_settings.file_format = (
            "PNG" if out_path.suffix.lower() == ".png" else "WEBP"
        )
        scene.render.image_settings.color_mode = "RGBA"
        scene.render.image_settings.quality = webp_quality
        scene.render.filepath = str(out_path)

        bpy.ops.render.render(write_still=True)
    finally:
        for obj, hidden in prev_hide.items():
            obj.hide_render = hidden
        scene.render.film_transparent = prev_transparent
        scene.render.image_settings.file_format = prev_format
        scene.render.image_settings.color_mode = prev_color_mode
        scene.render.image_settings.quality = prev_quality

    return out_path
