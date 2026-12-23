"""Normalize, pre-optimize (decimate + texture cap), and render 768x768 EEVEE previews for Drunkopoly 3D GLBs."""
from __future__ import annotations

import shutil
import subprocess
import sys
from concurrent.futures import ThreadPoolExecutor, as_completed
from pathlib import Path

BLENDER_EXE = r"C:\Program Files\Blender Foundation\Blender 5.3\blender.exe"
PIPELINE_DIR = Path(__file__).resolve().parent
RAW_DIR = PIPELINE_DIR / "assets_glb" / "drunkopoly_3d"
OPT_DIR = PIPELINE_DIR / "assets_glb" / "drunkopoly_3d_opt"


def _run_worker(src_path: Path, opt_path: Path, preview_path: Path, target_polys: int) -> None:
    import math
    import bpy
    from mathutils import Vector

    bpy.ops.wm.read_factory_settings(use_empty=True)
    bpy.ops.import_scene.gltf(filepath=str(src_path))
    bpy.context.view_layer.update()

    meshes = [o for o in bpy.data.objects if o.type == "MESH" and o.data and len(o.data.vertices) > 0]
    if not meshes:
        raise RuntimeError(f"No mesh objects in {src_path}")

    # Flatten hierarchy & normalize origin to bottom-center (Z_min = 0)
    bpy.ops.object.select_all(action="DESELECT")
    for m in meshes:
        m.select_set(True)
    bpy.context.view_layer.objects.active = meshes[0]
    bpy.ops.object.parent_clear(type="CLEAR_KEEP_TRANSFORM")
    bpy.ops.object.transform_apply(location=True, rotation=True, scale=True)
    for o in list(bpy.data.objects):
        if o.type != "MESH":
            bpy.data.objects.remove(o, do_unlink=True)

    bpy.context.view_layer.update()
    pts = [m.matrix_world @ Vector(c) for m in meshes for c in m.bound_box]
    min_x, max_x = min(p.x for p in pts), max(p.x for p in pts)
    min_y, max_y = min(p.y for p in pts), max(p.y for p in pts)
    min_z, max_z = min(p.z for p in pts), max(p.z for p in pts)
    cx, cy = (min_x + max_x) / 2.0, (min_y + max_y) / 2.0

    for m in meshes:
        m.location.x -= cx
        m.location.y -= cy
        m.location.z -= min_z
    bpy.ops.object.select_all(action="DESELECT")
    for m in meshes:
        m.select_set(True)
    bpy.context.view_layer.objects.active = meshes[0]
    bpy.ops.object.transform_apply(location=True, rotation=True, scale=True)

    import bmesh
    before_polys = 0
    after_polys = 0
    for m in meshes:
        n_polys = len(m.data.polygons)
        before_polys += n_polys
        if n_polys > target_polys:
            bm = bmesh.new()
            bm.from_mesh(m.data)
            bmesh.ops.remove_doubles(bm, verts=bm.verts, dist=0.0002)
            bm.to_mesh(m.data)
            bm.free()
            m.data.update()
            ratio = max(0.06, min(1.0, target_polys / float(max(1, len(m.data.polygons)))))
            bpy.ops.object.select_all(action="DESELECT")
            m.select_set(True)
            bpy.context.view_layer.objects.active = m
            mod = m.modifiers.new(name="OptDecimate", type="DECIMATE")
            mod.decimate_type = "COLLAPSE"
            mod.ratio = ratio
            bpy.ops.object.modifier_apply(modifier=mod.name)
        after_polys += len(m.data.polygons)

    for img in bpy.data.images:
        w, h = img.size
        if w == 0 or h == 0:
            continue
        low = img.name.lower()
        max_dim = 512 if any(k in low for k in ("rough", "metal", "norm", "bump")) else 1024
        if max(w, h) > max_dim:
            s = max_dim / float(max(w, h))
            img.scale(max(1, int(w * s)), max(1, int(h * s)))
        try:
            img.pack()
        except RuntimeError:
            pass

    opt_path.parent.mkdir(parents=True, exist_ok=True)
    bpy.ops.export_scene.gltf(filepath=str(opt_path), export_format="GLB", export_apply=True)

    # Render 768x768 3/4 EEVEE preview
    sys.path.insert(0, str(PIPELINE_DIR))
    import core_renderer as cr

    cr.configure_render(engine="EEVEE", width=768, height=768, samples=16, use_gpu=False)
    bpy.context.view_layer.update()
    pts2 = [m.matrix_world @ Vector(c) for m in meshes for c in m.bound_box]
    wx = max(p.x for p in pts2) - min(p.x for p in pts2)
    wy = max(p.y for p in pts2) - min(p.y for p in pts2)
    wz = max(p.z for p in pts2) - min(p.z for p in pts2)
    radius = max(wx, wy, wz, 0.2)
    cr.setup_warm_studio_lighting(target=(0.0, 0.0, wz * 0.45), scale=max(0.5, radius), key_energy=1200.0, fill_energy=500.0, rim_energy=700.0)
    bg = bpy.context.scene.world.node_tree.nodes.get("Background")
    if bg is not None:
        bg.inputs[0].default_value = (0.14, 0.16, 0.20, 1.0)
        bg.inputs[1].default_value = 0.8
    dist = radius * 1.95
    cr.setup_camera(location=(dist * 0.72, -dist * 0.85, wz * 0.45 + dist * 0.62), target=(0.0, 0.0, wz * 0.45), lens=42.0, name="PrevCam")
    bpy.context.scene.render.image_settings.file_format = "PNG"
    bpy.context.scene.render.filepath = str(preview_path)
    bpy.ops.render.render(write_still=True)

    src_mb = src_path.stat().st_size / (1024 * 1024)
    opt_mb = opt_path.stat().st_size / (1024 * 1024)
    print(
        f"[DRUNK_OPT] {opt_path.name}: {before_polys:,} -> {after_polys:,} polys | "
        f"{src_mb:.1f} MB -> {opt_mb:.2f} MB | dims=({wx:.3f}, {wy:.3f}, {wz:.3f})",
        flush=True,
    )


def main() -> int:
    if "--worker" in sys.argv:
        wi = sys.argv.index("--worker")
        _run_worker(Path(sys.argv[wi + 1]), Path(sys.argv[wi + 2]), Path(sys.argv[wi + 3]), int(sys.argv[wi + 4]))
        return 0

    src_dir = Path(r"C:\Users\hide\Desktop\image en attente")
    RAW_DIR.mkdir(parents=True, exist_ok=True)
    OPT_DIR.mkdir(parents=True, exist_ok=True)

    mapping = [
        ("01_logo_drunkopoly_3d.glb", "logo_drunkopoly_3d", 450000),
        ("04_coin_depart_arche_champagne.glb", "coin_depart_arche", 350000),
        ("05_coin_aa_fauteuils_lampe.glb", "coin_aa_fauteuils", 350000),
        ("94f07452-58b1-4edb-b6e9-b2c0ba9385ac.glb", "coin_bonne_descente_escalier", 350000),
        ("07_coin_bistro_comptoir.glb", "coin_bistro_comptoir", 350000),
    ]

    jobs = []
    for src_name, clean_stem, target_polys in mapping:
        src_p = src_dir / src_name
        raw_p = RAW_DIR / f"{clean_stem}.glb"
        if src_p.exists():
            shutil.copy2(src_p, raw_p)
        if not raw_p.exists():
            print(f"[SKIP] Missing {raw_p}", flush=True)
            continue
        opt_p = OPT_DIR / f"{clean_stem}.glb"
        prev_p = RAW_DIR / f"{clean_stem}.png"
        jobs.append((raw_p, opt_p, prev_p, target_polys))

    def _run(item):
        raw_p, opt_p, prev_p, target_polys = item
        cmd = [BLENDER_EXE, "-b", "-P", str(Path(__file__).resolve()), "--", "--worker", str(raw_p), str(opt_p), str(prev_p), str(target_polys)]
        res = subprocess.run(cmd, capture_output=True, text=True, check=False)
        lines = [ln for ln in (res.stdout + "\n" + res.stderr).splitlines() if ln.startswith("[DRUNK_OPT]")]
        return opt_p.name, res.returncode, lines[-1] if lines else res.stderr[-300:]

    failures = 0
    with ThreadPoolExecutor(max_workers=5) as pool:
        futs = [pool.submit(_run, j) for j in jobs]
        for idx, fut in enumerate(as_completed(futs), 1):
            name, code, msg = fut.result()
            if code != 0:
                failures += 1
            print(f"[{idx}/{len(jobs)}] {name} (exit={code}): {msg}", flush=True)
    return 1 if failures else 0


if __name__ == "__main__":
    raise SystemExit(main())
