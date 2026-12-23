"""Parallel pre-optimizer for Soif de Pouvoir GLBs (decimation + packed texture downscale).

Leaves original high-res GLBs in `assets_glb/soif_buildings/` untouched and writes
VRAM-friendly lightweight GLBs to `assets_glb/soif_buildings_opt/` using 6 parallel Blender workers.
"""
from __future__ import annotations

import os
import sys
from concurrent.futures import ThreadPoolExecutor, as_completed
from pathlib import Path
import subprocess

BLENDER_EXE = r"C:\Program Files\Blender Foundation\Blender 5.3\blender.exe"
SRC_DIR = Path(__file__).resolve().parent / "assets_glb" / "soif_buildings"
OPT_DIR = Path(__file__).resolve().parent / "assets_glb" / "soif_buildings_opt"


def _target_polys_for(name: str) -> int:
    if name == "logo_soif_de_pouvoir.glb":
        return 60000
    if name.startswith("prop_") or name in ("veh_scooter_vespa.glb", "veh_velo_vintage.glb"):
        return 8000
    return 36000


def _run_worker(src_path: Path, dst_path: Path, target_polys: int) -> None:
    import bpy

    bpy.ops.wm.read_factory_settings(use_empty=True)
    bpy.ops.import_scene.gltf(filepath=str(src_path))

    before_polys = 0
    after_polys = 0
    for obj in list(bpy.data.objects):
        if obj.type != "MESH" or not obj.data:
            continue
        n_polys = len(obj.data.polygons)
        before_polys += n_polys
        if n_polys > target_polys:
            ratio = max(0.03, min(1.0, target_polys / float(n_polys)))
            bpy.ops.object.select_all(action="DESELECT")
            obj.select_set(True)
            bpy.context.view_layer.objects.active = obj
            mod = obj.modifiers.new(name="OptDecimate", type="DECIMATE")
            mod.decimate_type = "COLLAPSE"
            mod.ratio = ratio
            bpy.ops.object.modifier_apply(modifier=mod.name)
        after_polys += len(obj.data.polygons)

    for img in bpy.data.images:
        w, h = img.size
        if w == 0 or h == 0:
            continue
        low = img.name.lower()
        max_dim = 512 if any(k in low for k in ("rough", "metal", "norm", "bump")) else 768
        if max(w, h) > max_dim:
            s = max_dim / float(max(w, h))
            img.scale(max(1, int(w * s)), max(1, int(h * s)))
        try:
            img.pack()
        except RuntimeError:
            pass

    dst_path.parent.mkdir(parents=True, exist_ok=True)
    bpy.ops.export_scene.gltf(
        filepath=str(dst_path),
        export_format="GLB",
        export_apply=True,
    )
    src_mb = src_path.stat().st_size / (1024 * 1024)
    dst_mb = dst_path.stat().st_size / (1024 * 1024)
    print(f"[OPT] {src_path.name}: {before_polys:,} -> {after_polys:,} polys | {src_mb:.1f} MB -> {dst_mb:.2f} MB", flush=True)


def _launch_parallel() -> int:
    OPT_DIR.mkdir(parents=True, exist_ok=True)
    glbs = sorted(SRC_DIR.glob("*.glb"))
    todo = []
    for src in glbs:
        dst = OPT_DIR / src.name
        if not dst.exists() or dst.stat().st_mtime < src.stat().st_mtime or dst.stat().st_size < 1024:
            todo.append((src, dst, _target_polys_for(src.name)))

    print(f"[OPT] Found {len(glbs)} GLBs ({len(todo)} to optimize) using 6 workers...", flush=True)
    if not todo:
        return 0

    def _job(item):
        src, dst, target = item
        cmd = [BLENDER_EXE, "-b", "-P", str(Path(__file__).resolve()), "--", "--worker", str(src), str(dst), str(target)]
        res = subprocess.run(cmd, capture_output=True, text=True, check=False)
        lines = [ln for ln in (res.stdout + "\n" + res.stderr).splitlines() if ln.startswith("[OPT]")]
        return src.name, res.returncode, lines[-1] if lines else res.stderr[-200:]

    failures = 0
    with ThreadPoolExecutor(max_workers=6) as pool:
        futs = [pool.submit(_job, item) for item in todo]
        for idx, fut in enumerate(as_completed(futs), 1):
            name, code, msg = fut.result()
            if code != 0:
                failures += 1
            print(f"[{idx}/{len(todo)}] {name} (exit={code}): {msg}", flush=True)
    return 1 if failures else 0


if __name__ == "__main__":
    if "--worker" in sys.argv:
        wi = sys.argv.index("--worker")
        _run_worker(Path(sys.argv[wi + 1]), Path(sys.argv[wi + 2]), int(sys.argv[wi + 3]))
    else:
        raise SystemExit(_launch_parallel())
