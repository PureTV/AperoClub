"""Slice and remove white backgrounds from PartyTV cards_kit sprite sheets.

Run via Blender headless:
  & "C:\\Program Files\\Blender Foundation\\Blender 5.3\\blender.exe" -b -P tools\\blender_pipeline\\slice_cards_kit.py
"""

from __future__ import annotations

from pathlib import Path
import bpy
import numpy as np

PIPELINE_DIR = Path(__file__).resolve().parent
KIT_DIR = PIPELINE_DIR / "assets_glb" / "cards_kit"
OUT_DIR = PIPELINE_DIR / "output" / "cards_kit" / "sprites"


def _load_rgba(path: Path) -> np.ndarray:
    img = bpy.data.images.load(str(path))
    w, h = img.size
    px = np.array(img.pixels[:], dtype=np.float32).reshape((h, w, 4))
    bpy.data.images.remove(img)
    return px


def _save_rgba(px: np.ndarray, out_path: Path) -> None:
    out_path.parent.mkdir(parents=True, exist_ok=True)
    h, w, _ = px.shape
    img = bpy.data.images.new(out_path.stem, width=w, height=h, alpha=True)
    img.pixels.foreach_set(px.ravel())
    img.filepath_raw = str(out_path)
    img.file_format = "PNG"
    img.save()
    bpy.data.images.remove(img)


def _remove_white_bg(px: np.ndarray, threshold: float = 0.90, erode_px: int = 1) -> np.ndarray:
    """Convert near-white pixels to transparent and erode alpha by 1-2px to kill white halos."""
    out = px.copy()
    is_white = (out[:, :, 0] > threshold) & (out[:, :, 1] > threshold) & (out[:, :, 2] > threshold)
    out[is_white, 3] = 0.0

    # 3x3 minimum filter erosion on alpha channel
    for _ in range(erode_px):
        a = out[:, :, 3]
        padded = np.pad(a, 1, mode="constant", constant_values=0.0)
        eroded = np.minimum.reduce([
            padded[:-2, :-2], padded[:-2, 1:-1], padded[:-2, 2:],
            padded[1:-1, :-2], padded[1:-1, 1:-1], padded[1:-1, 2:],
            padded[2:, :-2], padded[2:, 1:-1], padded[2:, 2:],
        ])
        out[:, :, 3] = eroded
    return out


def _trim_alpha(px: np.ndarray, pad: int = 4) -> np.ndarray:
    ys, xs = np.where(px[:, :, 3] > 0.05)
    if len(xs) == 0 or len(ys) == 0:
        return px
    y0, y1 = max(0, ys.min() - pad), min(px.shape[0], ys.max() + 1 + pad)
    x0, x1 = max(0, xs.min() - pad), min(px.shape[1], xs.max() + 1 + pad)
    return px[y0:y1, x0:x1]


def slice_all() -> None:
    OUT_DIR.mkdir(parents=True, exist_ok=True)

    # 1. carte_base_vierge.png
    bg = _load_rgba(KIT_DIR / "carte vierge.jpeg")
    _save_rgba(bg, OUT_DIR / "carte_base_vierge.png")

    # 2. symboles_enseignes.png (2x2: Blender Y=0 is bottom!)
    suits_px = _remove_white_bg(_load_rgba(KIT_DIR / "planche enseigne.png"))
    sh, sw, _ = suits_px.shape
    mh, mw = sh // 2, sw // 2
    suit_slices = {
        "suit_pique": suits_px[mh:, :mw],
        "suit_coeur": suits_px[mh:, mw:],
        "suit_carreau": suits_px[:mh, :mw],
        "suit_trefle": suits_px[:mh, mw:],
    }
    for name, sub in suit_slices.items():
        _save_rgba(_trim_alpha(sub), OUT_DIR / f"{name}.png")

    # 3. indices_coins.png (15 glyphs: 1..10, V, D, R, A, J)
    ranks_px = _remove_white_bg(_load_rgba(KIT_DIR / "chiffre.png"))
    alpha_cols = ranks_px[:, :, 3].max(axis=0) > 0.05
    segs = []
    in_seg, start = False, 0
    for x in range(ranks_px.shape[1]):
        if alpha_cols[x] and not in_seg:
            in_seg, start = True, x
        elif not alpha_cols[x] and in_seg:
            in_seg = False
            if x - start > 5:
                segs.append((start, x))
    if in_seg:
        segs.append((start, ranks_px.shape[1]))

    rank_names = ["1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "V", "D", "R", "A", "J"]
    for idx, rname in enumerate(rank_names):
        if idx < len(segs):
            x0, x1 = segs[idx]
            _save_rgba(_trim_alpha(ranks_px[:, x0:x1]), OUT_DIR / f"rank_{rname}.png")

    # 4. roi_debout.png
    roi_px = _remove_white_bg(_load_rgba(KIT_DIR / "roi.png"))
    _save_rgba(_trim_alpha(roi_px), OUT_DIR / "char_roi.png")

    # 5. dame_valet_joker.png (3 horizontal characters)
    dvj_px = _remove_white_bg(_load_rgba(KIT_DIR / "dame valet joker.png"))
    dw = dvj_px.shape[1] // 3
    for idx, cname in enumerate(["char_dame", "char_valet", "char_joker"]):
        _save_rgba(_trim_alpha(dvj_px[:, idx * dw : (idx + 1) * dw]), OUT_DIR / f"{cname}.png")

    print(f"[PartyTV] Sliced all card sprites into {OUT_DIR}")


if __name__ == "__main__":
    slice_all()
