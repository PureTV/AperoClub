"""
Automated Headless Blender Pipeline: GLB Asset Pack Splitter & Studio Previewer.

For every `.glb` file in the input directory (default: Desktop/asset 3d):
1. Imports the `.glb` into a clean empty scene (joins multi-node meshes cleanly after applying transforms).
2. Extracts topological loose components via fast edge Union-Find (equivalent to Separate > By Loose Parts,
   safe even on 5M+ poly Tripo3D meshes where Edit Mode O(N^2) object creation hangs).
3. Security fallback for invisible ground filaments/bridges: if a connected island spans multiple separated
   sub-objects connected only near Z-min, cuts through vertical empty-gap planes.
4. Clusters fragments/islands by 3D bounding-box proximity (so multi-part props like umbrella canopy + pole,
   or table + glasses/cocktails stay grouped into a single prop).
5. Cleans each isolated prop:
   - Places Origin at the bottom center of its 3D bounding box (min Z, center XY).
   - Applies Location / Rotation / Scale (resets transforms cleanly at world origin).
   - Renames cleanly as `<sanitized_filename>_part1`, `<sanitized_filename>_part2`, ... (sorted left-to-right).
6. Exports each isolated prop as `<name>.glb` into `<input_dir>/decoupes/`.
7. Renders a 768x768 3/4 isometric studio EEVEE preview `<name>.png` alongside each `.glb`.

Usage:
  blender -b -P split_glb_assets.py -- [--input-dir "..."] [--output-dir "..."] [--res 768]
"""

import argparse
import math
import pathlib
import re
import sys
import time
import bmesh
import bpy
import numpy as np
from mathutils import Vector

DEFAULT_INPUT_DIR = pathlib.Path(r"C:\Users\hide\Desktop\asset 3d")


def _sanitize_stem(stem: str) -> str:
    s = stem.lower().strip()
    s = re.sub(r"[^a-z0-9]+", "_", s)
    s = re.sub(r"_+", "_", s).strip("_")
    return s or "asset"


def _set_eevee_engine(scene) -> str:
    engines = [e.identifier for e in bpy.types.RenderSettings.bl_rna.properties["engine"].enum_items]
    for candidate in ("BLENDER_EEVEE_NEXT", "BLENDER_EEVEE"):
        if candidate in engines:
            scene.render.engine = candidate
            return candidate
    scene.render.engine = engines[0]
    return engines[0]


def _setup_studio_preview_scene(res: int = 768):
    scene = bpy.context.scene
    eng = _set_eevee_engine(scene)
    scene.render.resolution_x = res
    scene.render.resolution_y = res
    scene.render.resolution_percentage = 100
    scene.render.image_settings.file_format = "PNG"
    scene.render.image_settings.color_mode = "RGBA"
    scene.render.film_transparent = False

    if hasattr(scene, "eevee"):
        if hasattr(scene.eevee, "taa_render_samples"):
            scene.eevee.taa_render_samples = 24

    try:
        scene.view_settings.view_transform = "AgX"
        scene.view_settings.look = "Medium High Contrast"
    except Exception:
        scene.view_settings.view_transform = "Filmic"

    if scene.world is None:
        scene.world = bpy.data.worlds.new("StudioPreviewWorld")
    scene.world.use_nodes = True
    nt = scene.world.node_tree
    nt.nodes.clear()
    bg = nt.nodes.new("ShaderNodeBackground")
    bg.inputs["Color"].default_value = (0.84, 0.855, 0.88, 1.0)
    bg.inputs["Strength"].default_value = 0.72
    out = nt.nodes.new("ShaderNodeOutputWorld")
    nt.links.new(bg.outputs["Background"], out.inputs["Surface"])

    # Clean 3-point neutral studio lighting (updated dynamically per object bounding box)
    lights = {}
    for name, energy, color in [
        ("Studio_Key", 45.0, (1.0, 0.98, 0.95)),
        ("Studio_Fill", 22.0, (0.90, 0.94, 1.0)),
        ("Studio_Rim", 32.0, (1.0, 1.0, 1.0)),
    ]:
        ld = bpy.data.lights.new(name=name, type="AREA")
        ld.energy = energy
        ld.color = color
        lo = bpy.data.objects.new(name=name, object_data=ld)
        scene.collection.objects.link(lo)
        lights[name] = lo

    cam_data = bpy.data.cameras.new(name="PreviewCam")
    cam_data.lens = 50.0
    cam_obj = bpy.data.objects.new(name="PreviewCam", object_data=cam_data)
    scene.collection.objects.link(cam_obj)
    scene.camera = cam_obj
    return eng, cam_obj, lights


def _aim_object(obj, target: Vector):
    direction = target - obj.location
    obj.rotation_euler = direction.to_track_quat("-Z", "Y").to_euler()


def _frame_and_render_preview(target_obj, cam_obj, lights, out_png: pathlib.Path):
    # Compute evaluated world AABB of target_obj (origin is already bottom-center, transforms applied)
    bb = [target_obj.matrix_world @ Vector(c) for c in target_obj.bound_box]
    mn = Vector((min(v.x for v in bb), min(v.y for v in bb), min(v.z for v in bb)))
    mx = Vector((max(v.x for v in bb), max(v.y for v in bb), max(v.z for v in bb)))
    center = (mn + mx) * 0.5
    size = mx - mn
    radius = max(size.length * 0.5, 0.05)

    # 3/4 isometric view looking toward origin-centered object
    iso_dir = Vector((0.72, -0.78, 0.54)).normalized()
    # Fit sphere of radius inside 50mm square sensor (FOV ~ 39.6 deg) with safe padding
    half_fov = math.radians(17.5)
    dist = (radius / math.sin(half_fov)) * 1.12
    cam_obj.location = center + iso_dir * dist
    cam_obj.data.clip_start = max(0.001, dist * 0.02)
    cam_obj.data.clip_end = max(50.0, dist * 10.0)
    _aim_object(cam_obj, center)

    # Scale studio area lights proportionally to object size
    s2 = max(dist * dist, 0.05)
    key_pos = center + Vector((1.2, -1.1, 1.4)).normalized() * dist * 1.15
    fill_pos = center + Vector((-1.3, -0.8, 0.65)).normalized() * dist * 1.25
    rim_pos = center + Vector((-0.6, 1.3, 1.1)).normalized() * dist * 1.25

    for lname, pos, mult in [
        ("Studio_Key", key_pos, 18.0),
        ("Studio_Fill", fill_pos, 9.0),
        ("Studio_Rim", rim_pos, 13.0),
    ]:
        lo = lights[lname]
        lo.location = pos
        lo.data.size = radius * 1.6
        lo.data.energy = mult * s2
        _aim_object(lo, center)

    bpy.context.scene.render.filepath = str(out_png)
    bpy.ops.render.render(write_still=True)


def _import_and_unify_glb(glb_path: pathlib.Path):
    bpy.ops.wm.read_factory_settings(use_empty=True)
    bpy.ops.import_scene.gltf(filepath=str(glb_path))

    meshes = [o for o in bpy.context.scene.objects if o.type == "MESH" and len(o.data.vertices) > 0]
    if not meshes:
        raise RuntimeError(f"No mesh objects found in {glb_path.name}")

    # Clear parenting keeping world transforms, then apply transforms & join into one working mesh
    bpy.ops.object.select_all(action="DESELECT")
    for m in meshes:
        m.select_set(True)
    bpy.context.view_layer.objects.active = meshes[0]
    bpy.ops.object.parent_clear(type="CLEAR_KEEP_TRANSFORM")
    bpy.ops.object.transform_apply(location=True, rotation=True, scale=True)
    if len(meshes) > 1:
        bpy.ops.object.join()

    # Delete non-mesh empties/lights/cameras imported from GLB
    main_obj = bpy.context.view_layer.objects.active
    for obj in list(bpy.context.scene.objects):
        if obj != main_obj:
            bpy.data.objects.remove(obj, do_unlink=True)
    return main_obj


def _union_find_components(n_v: int, edges_np: np.ndarray) -> np.ndarray:
    parent = list(range(n_v))

    def find(x: int) -> int:
        while parent[x] != x:
            parent[x] = parent[parent[x]]
            x = parent[x]
        return x

    for u, v in edges_np.tolist():
        ru, rv = find(u), find(v)
        if ru != rv:
            if ru < rv:
                parent[rv] = ru
            else:
                parent[ru] = rv

    return np.fromiter((find(i) for i in range(n_v)), dtype=np.int32, count=n_v)


def _split_mesh_by_ground_filament_gaps(wco: np.ndarray, vert_groups: np.ndarray) -> np.ndarray:
    """
    Safety step: if a large topological island spans multiple objects connected only by a thin
    low-Z ground bridge/filament, detect empty vertical gaps above 5% height along X or Y
    and split the island cleanly across those vertical planes.
    """
    updated = vert_groups.copy()
    uniq, counts = np.unique(updated, return_counts=True)
    total_v = len(wco)
    next_id = int(updated.max()) + 1

    scene_mn = wco.min(axis=0)
    scene_mx = wco.max(axis=0)
    scene_span = np.maximum(scene_mx - scene_mn, 1e-4)

    for grp_id, cnt in zip(uniq, counts):
        if cnt < max(5000, int(0.45 * total_v)):
            continue
        mask = updated == grp_id
        pts = wco[mask]
        mn, mx = pts.min(axis=0), pts.max(axis=0)
        span = mx - mn
        # Only inspect if this single component covers most of the scene footprint (>70% X or Y)
        if span[0] < 0.70 * scene_span[0] and span[1] < 0.70 * scene_span[1]:
            continue

        z_cut = float(mn[2] + 0.04 * (mx[2] - mn[2]))
        upper = pts[pts[:, 2] > z_cut]
        if len(upper) < 200:
            continue

        # Check X then Y for empty bands where at least two substantial vertical clusters exist
        for axis in (0, 1):
            if span[axis] < 0.50 * scene_span[axis]:
                continue
            hist, edges = np.histogram(upper[:, axis], bins=64, range=(float(mn[axis]), float(mx[axis])))
            empty = hist == 0
            # Find runs of consecutive empty bins strictly interior (not touching ends)
            cut_planes = []
            i = 1
            while i < len(empty) - 1:
                if empty[i]:
                    j = i
                    while j < len(empty) - 1 and empty[j]:
                        j += 1
                    left_mass = int(hist[:i].sum())
                    right_mass = int(hist[j:].sum())
                    if (j - i) >= 2 and left_mass > 500 and right_mass > 500:
                        cut_planes.append(0.5 * (float(edges[i]) + float(edges[j])))
                    i = j
                else:
                    i += 1
            if cut_planes:
                coords_ax = wco[mask, axis]
                # Bucket vertices into plane intervals (and ignore tiny bridge floor inside the gap)
                bin_idx = np.digitize(coords_ax, cut_planes)
                new_labels = np.array([next_id + int(b) for b in bin_idx], dtype=np.int32)
                updated[mask] = new_labels
                next_id += len(cut_planes) + 1
                break
    return updated


def _cluster_and_extract_vertex_masks(mesh, gap_factor: float = 0.006) -> list[tuple[np.ndarray, np.ndarray]]:
    """
    Replicates Separate > By Loose Parts + Bounding-Box XY/3D Proximity Clustering
    in pure NumPy (avoiding Edit Mode multi-thousand-object stalls), returning a list of
    (boolean vertex mask, cluster AABB center_xy_min_z) sorted left-to-right.
    """
    n_v = len(mesh.vertices)
    co = np.empty(n_v * 3, dtype=np.float32)
    mesh.vertices.foreach_get("co", co)
    wco = co.reshape(-1, 3)

    n_e = len(mesh.edges)
    edges = np.empty(n_e * 2, dtype=np.int32)
    mesh.edges.foreach_get("vertices", edges)
    edges = edges.reshape(-1, 2)

    roots = _union_find_components(n_v, edges)
    roots = _split_mesh_by_ground_filament_gaps(wco, roots)

    order = np.argsort(roots)
    s_roots = roots[order]
    s_wco = wco[order]
    u_vals, start_idx, u_counts = np.unique(s_roots, return_index=True, return_counts=True)

    scene_mn = wco.min(axis=0)
    scene_mx = wco.max(axis=0)
    scene_diag = float(np.linalg.norm(scene_mx - scene_mn))

    # Major loose pieces (>= 50 verts) drive object clustering; tiny micro-fragments attach cleanly afterwards
    min_major = max(30, min(80, n_v // 20000))
    major_boxes = []
    minor_boxes = []
    for ui, st, cnt in zip(u_vals, start_idx, u_counts):
        pts = s_wco[st : st + cnt]
        mn = pts.min(axis=0)
        mx = pts.max(axis=0)
        item = (int(ui), int(cnt), mn, mx)
        if cnt >= min_major:
            major_boxes.append(item)
        else:
            minor_boxes.append(item)

    if not major_boxes:
        major_boxes = minor_boxes
        minor_boxes = []

    # Cluster major boxes by 3D bounding-box gap distance (merges multi-part props like parasol or table+glasses)
    gap_tol = max(0.004, gap_factor * scene_diag)
    n_b = len(major_boxes)
    bp = list(range(n_b))

    def bfind(x: int) -> int:
        while bp[x] != x:
            bp[x] = bp[bp[x]]
            x = bp[x]
        return x

    for i in range(n_b):
        _, _, mn_i, mx_i = major_boxes[i]
        for j in range(i + 1, n_b):
            _, _, mn_j, mx_j = major_boxes[j]
            gap_3d = np.maximum(0.0, np.maximum(mn_i - mx_j, mn_j - mx_i))
            if float(np.linalg.norm(gap_3d)) <= gap_tol:
                ri, rj = bfind(i), bfind(j)
                if ri != rj:
                    bp[rj] = ri

    cluster_map: dict[int, list] = {}
    for i, item in enumerate(major_boxes):
        cluster_map.setdefault(bfind(i), []).append(item)

    # Discard ultra-tiny noise clusters (< 0.2% of vertices and < 500 verts), keep real props
    min_cluster_verts = max(500, int(0.002 * n_v))
    kept_clusters = []
    for items in cluster_map.values():
        tot = sum(x[1] for x in items)
        if tot >= min_cluster_verts:
            mn = np.min([x[2] for x in items], axis=0)
            mx = np.max([x[3] for x in items], axis=0)
            kept_clusters.append(([x[0] for x in items], mn, mx, tot))

    if not kept_clusters:
        kept_clusters = [([x[0] for x in major_boxes], scene_mn, scene_mx, n_v)]

    # Assign all minor disconnected micro-slivers to their nearest kept cluster AABB
    root_to_cluster: dict[int, int] = {}
    for c_idx, (root_ids, _, _, _) in enumerate(kept_clusters):
        for rid in root_ids:
            root_to_cluster[rid] = c_idx

    c_bounds = [(mn, mx) for (_, mn, mx, _) in kept_clusters]
    for rid, _, mn_m, mx_m in minor_boxes:
        best_c = 0
        best_d = 1e9
        for c_idx, (mn_c, mx_c) in enumerate(c_bounds):
            gap = np.maximum(0.0, np.maximum(mn_m - mx_c, mn_c - mx_m))
            d = float(np.linalg.norm(gap))
            if d < best_d:
                best_d = d
                best_c = c_idx
        if best_d <= gap_tol * 2.5:
            root_to_cluster[rid] = best_c

    # Sort clusters left-to-right by X center (tie-break Y) for predictable _part1.._partN numbering
    sorted_indices = sorted(
        range(len(kept_clusters)),
        key=lambda idx: (
            round(float(0.5 * (kept_clusters[idx][1][0] + kept_clusters[idx][2][0])), 3),
            float(0.5 * (kept_clusters[idx][1][1] + kept_clusters[idx][2][1])),
        ),
    )

    cluster_lut = np.full(int(roots.max()) + 1, -1, dtype=np.int32)
    remap = {old_idx: new_idx for new_idx, old_idx in enumerate(sorted_indices)}
    for rid, old_c in root_to_cluster.items():
        if rid < len(cluster_lut):
            cluster_lut[rid] = remap[old_c]

    vert_cluster_ids = cluster_lut[roots]
    results = []
    for new_idx in range(len(sorted_indices)):
        mask = vert_cluster_ids == new_idx
        pts = wco[mask]
        mn = pts.min(axis=0)
        mx = pts.max(axis=0)
        results.append((mask, mn, mx))
    return results


def _isolate_and_clean_part(src_obj, vert_mask: np.ndarray, mn: np.ndarray, mx: np.ndarray, part_name: str):
    """
    Create a clean isolated object copy keeping only vertices in `vert_mask`,
    preserving materials/UVs/textures, setting Origin to base center (center X, center Y, min Z),
    and zeroing Location/Rotation/Scale transforms.
    """
    part_obj = src_obj.copy()
    part_obj.data = src_obj.data.copy()
    part_obj.name = part_name
    part_obj.data.name = f"{part_name}_mesh"
    part_obj.hide_render = False
    part_obj.hide_viewport = False
    bpy.context.scene.collection.objects.link(part_obj)
    part_obj.hide_set(False)

    bm = bmesh.new()
    bm.from_mesh(part_obj.data)
    bm.verts.ensure_lookup_table()
    verts_to_del = [v for i, v in enumerate(bm.verts) if not bool(vert_mask[i])]
    if verts_to_del:
        bmesh.ops.delete(bm, geom=verts_to_del, context="VERTS")

    # Shift vertices directly so Origin = bottom center (center_x, center_y, min_z)
    base_center = Vector((float(0.5 * (mn[0] + mx[0])), float(0.5 * (mn[1] + mx[1])), float(mn[2])))
    bmesh.ops.translate(bm, verts=bm.verts, vec=-base_center)
    bm.to_mesh(part_obj.data)
    part_obj.data.update()
    bm.free()

    part_obj.location = (0.0, 0.0, 0.0)
    part_obj.rotation_euler = (0.0, 0.0, 0.0)
    part_obj.scale = (1.0, 1.0, 1.0)
    bpy.context.view_layer.objects.active = part_obj
    bpy.ops.object.select_all(action="DESELECT")
    part_obj.select_set(True)
    bpy.ops.object.transform_apply(location=True, rotation=True, scale=True)
    return part_obj


def process_glb_file(glb_path: pathlib.Path, out_dir: pathlib.Path, res: int = 768, gap_factor: float = 0.006) -> list[dict]:
    t_start = time.time()
    stem = _sanitize_stem(glb_path.stem)
    main_obj = _import_and_unify_glb(glb_path)
    clusters = _cluster_and_extract_vertex_masks(main_obj.data, gap_factor=gap_factor)
    print(f"[SplitGLB] {glb_path.name}: detected {len(clusters)} isolated prop(s) in {time.time() - t_start:.1f}s")

    generated = []
    for idx, (vert_mask, mn, mx) in enumerate(clusters, start=1):
        part_name = f"{stem}_part{idx}"
        out_glb = out_dir / f"{part_name}.glb"
        out_png = out_dir / f"{part_name}.png"

        # Hide main_obj so preview & selection only see the active isolated part
        main_obj.hide_render = True
        main_obj.hide_viewport = True

        part_obj = _isolate_and_clean_part(main_obj, vert_mask, mn, mx, part_name)

        # Export clean .glb (only selected isolated object)
        bpy.ops.object.select_all(action="DESELECT")
        part_obj.select_set(True)
        bpy.context.view_layer.objects.active = part_obj
        bpy.ops.export_scene.gltf(
            filepath=str(out_glb),
            export_format="GLB",
            use_selection=True,
            export_apply=True,
            export_materials="EXPORT",
            export_image_format="AUTO",
        )

        # Render 3/4 isometric studio preview via EEVEE
        _, cam_obj, lights = _setup_studio_preview_scene(res=res)
        _frame_and_render_preview(part_obj, cam_obj, lights, out_png)

        dims = [round(float(mx[k] - mn[k]), 3) for k in range(3)]
        verts_count = int(vert_mask.sum())
        generated.append(
            {
                "part_name": part_name,
                "glb": str(out_glb),
                "png": str(out_png),
                "verts": verts_count,
                "dims_xyz": dims,
            }
        )
        print(f"  -> {part_name}: verts={verts_count} dims={dims} | GLB={out_glb.name} PNG={out_png.name}")

        # Clean up temporary preview cam/lights and isolated part before next part
        bpy.data.objects.remove(part_obj, do_unlink=True)
        bpy.data.objects.remove(cam_obj, do_unlink=True)
        for lo in lights.values():
            bpy.data.objects.remove(lo, do_unlink=True)
        for mesh_block in list(bpy.data.meshes):
            if mesh_block.users == 0:
                bpy.data.meshes.remove(mesh_block)

    return generated


def main():
    argv = sys.argv[sys.argv.index("--") + 1 :] if "--" in sys.argv else []
    parser = argparse.ArgumentParser(description="Automated headless Blender GLB splitter & previewer.")
    parser.add_argument("--input-dir", type=pathlib.Path, default=DEFAULT_INPUT_DIR)
    parser.add_argument("--output-dir", type=pathlib.Path, default=None)
    parser.add_argument("--res", type=int, default=768)
    parser.add_argument("--gap-factor", type=float, default=0.006)
    parser.add_argument("--only", nargs="*", default=None)
    args = parser.parse_args(argv)

    in_dir: pathlib.Path = args.input_dir
    out_dir: pathlib.Path = args.output_dir or (in_dir / "decoupes")
    out_dir.mkdir(parents=True, exist_ok=True)

    glb_files = sorted(p for p in in_dir.glob("*.glb") if p.is_file())
    if args.only:
        glb_files = [p for p in glb_files if any(pat in p.name for pat in args.only)]
    if not glb_files:
        print(f"[SplitGLB] No .glb files found in {in_dir}")
        return

    summary = []
    for glb_path in glb_files:
        parts = process_glb_file(glb_path, out_dir, res=args.res, gap_factor=args.gap_factor)
        summary.append((glb_path, parts))

    print("\n=== SPLIT SUMMARY ===")
    for src, parts in summary:
        print(f"Source: {src.name} -> {len(parts)} object(s)")
        for p in parts:
            print(f"  - {p['part_name']}: {p['glb']} | {p['png']} (verts={p['verts']}, dims={p['dims_xyz']})")


if __name__ == "__main__":
    main()
