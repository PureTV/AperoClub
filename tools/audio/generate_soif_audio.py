"""Procedural studio audio synthesizer for Soif de Pouvoir (44.1 kHz WAV).

Generates dedicated SFX & Lounge Electro-Funk BGM loop in:
  app/src/main/assets/tv/soif_de_pouvoir/sfx/
Zero Drunkopoly assets reused.
"""

from __future__ import annotations

import math
import random
import struct
import wave
from pathlib import Path

SR = 44100
OUT_DIR = Path(__file__).resolve().parent.parent.parent / "app" / "src" / "main" / "assets" / "tv" / "soif_de_pouvoir" / "sfx"


def write_wav_mono(path: Path, samples: list[float]) -> None:
    peak = max((abs(s) for s in samples), default=1.0)
    norm = 0.92 / peak if peak > 0.92 else 1.0
    data = bytearray()
    for s in samples:
        v = max(-1.0, min(1.0, s * norm))
        data.extend(struct.pack("<h", int(v * 32767)))
    with wave.open(str(path), "wb") as wf:
        wf.setnchannels(1)
        wf.setsampwidth(2)
        wf.setframerate(SR)
        wf.writeframes(bytes(data))


def env_ad(t: float, a: float, d: float) -> float:
    if t < 0.0:
        return 0.0
    if t < a:
        return t / max(1e-5, a)
    return math.exp(-(t - a) / max(1e-5, d))


def synth_dice_roll() -> list[float]:
    dur = 0.62
    n = int(SR * dur)
    out = [0.0] * n
    rng = random.Random(42)
    hits = [0.02, 0.08, 0.145, 0.21, 0.27, 0.34, 0.42, 0.50]
    for idx, ht in enumerate(hits):
        start = int(ht * SR)
        f0 = 620.0 + rng.uniform(-140.0, 220.0)
        amp = 0.55 if idx in (0, 2, 5, 7) else 0.36
        for i in range(int(0.055 * SR)):
            if start + i >= n:
                break
            t = i / SR
            wood = math.sin(2 * math.pi * f0 * t) + 0.5 * math.sin(2 * math.pi * f0 * 2.38 * t)
            click = rng.uniform(-0.6, 0.6) * math.exp(-t / 0.004)
            out[start + i] += amp * (0.65 * wood * math.exp(-t / 0.014) + click)
    return out


def synth_pawn_hop() -> list[float]:
    dur = 0.14
    n = int(SR * dur)
    out = [0.0] * n
    for i in range(n):
        t = i / SR
        f = 523.25 * (1.0 + 0.18 * math.exp(-t / 0.02))
        s = math.sin(2 * math.pi * f * t) + 0.32 * math.sin(2 * math.pi * (f * 2.0) * t)
        out[i] = 0.8 * s * env_ad(t, 0.004, 0.042)
    return out


def synth_zap() -> list[float]:
    dur = 0.42
    n = int(SR * dur)
    out = [0.0] * n
    rng = random.Random(99)
    phase = 0.0
    for i in range(n):
        t = i / SR
        freq = 1650.0 * math.exp(-t / 0.16) + 210.0 + 90.0 * math.sin(2 * math.pi * 42.0 * t)
        phase += 2 * math.pi * freq / SR
        saw = (phase % (2 * math.pi)) / math.pi - 1.0
        buzz = 0.3 * rng.uniform(-1.0, 1.0) * math.exp(-t / 0.12)
        out[i] = (0.7 * math.sin(phase) + 0.35 * saw + buzz) * env_ad(t, 0.005, 0.16)
    return out


def synth_buy_chaching() -> list[float]:
    dur = 0.72
    n = int(SR * dur)
    out = [0.0] * n
    # Bright cash register drawer click + high metallic bells + cheerful major triad
    bell_freqs = [(0.04, 1567.98), (0.10, 2093.0), (0.16, 2637.02)]
    for bt, bf in bell_freqs:
        st = int(bt * SR)
        for i in range(int(0.45 * SR)):
            if st + i >= n:
                break
            t = i / SR
            ring = math.sin(2 * math.pi * bf * t) + 0.4 * math.sin(2 * math.pi * bf * 2.01 * t)
            out[st + i] += 0.42 * ring * env_ad(t, 0.002, 0.14)
    # Warm major chord shimmer
    for f in (523.25, 659.25, 783.99, 1046.5):
        st = int(0.18 * SR)
        for i in range(int(0.50 * SR)):
            if st + i >= n:
                break
            t = i / SR
            out[st + i] += 0.18 * math.sin(2 * math.pi * f * t) * env_ad(t, 0.015, 0.22)
    return out


def synth_rent_ouch() -> list[float]:
    dur = 0.78
    n = int(SR * dur)
    out = [0.0] * n
    # Comical descending brass "Womp-womp"
    notes = [(0.0, 246.94, 0.22), (0.26, 220.0, 0.46)]
    for nt, f0, nd in notes:
        st = int(nt * SR)
        phase = 0.0
        for i in range(int(nd * SR)):
            if st + i >= n:
                break
            t = i / SR
            bend = f0 * (1.0 - 0.14 * (t / nd))
            phase += 2 * math.pi * bend / SR
            brass = math.sin(phase) + 0.55 * math.sin(2 * phase) + 0.28 * math.sin(3 * phase)
            out[st + i] += 0.45 * brass * env_ad(t, 0.02, nd * 0.65)
    return out


def synth_jail_slam() -> list[float]:
    dur = 0.75
    n = int(SR * dur)
    out = [0.0] * n
    rng = random.Random(17)
    # Sharp whistle trill (0..0.28s) + metallic slam at 0.32s
    for i in range(int(0.28 * SR)):
        t = i / SR
        trill = 2900.0 + 180.0 * math.sin(2 * math.pi * 34.0 * t)
        out[i] += 0.55 * math.sin(2 * math.pi * trill * t) * env_ad(t, 0.01, 0.14)
    st = int(0.32 * SR)
    for i in range(int(0.42 * SR)):
        if st + i >= n:
            break
        t = i / SR
        clang = (
            math.sin(2 * math.pi * 118.0 * t)
            + 0.7 * math.sin(2 * math.pi * 312.0 * t)
            + 0.5 * math.sin(2 * math.pi * 685.0 * t)
            + 0.6 * rng.uniform(-1.0, 1.0) * math.exp(-t / 0.02)
        )
        out[st + i] += 0.75 * clang * env_ad(t, 0.002, 0.11)
    return out


def synth_auction_bell() -> list[float]:
    dur = 0.58
    n = int(SR * dur)
    out = [0.0] * n
    for i in range(n):
        t = i / SR
        bell = (
            math.sin(2 * math.pi * 1180.0 * t)
            + 0.6 * math.sin(2 * math.pi * 2375.0 * t)
            + 0.35 * math.sin(2 * math.pi * 3560.0 * t)
        )
        out[i] = 0.75 * bell * env_ad(t, 0.002, 0.18)
    return out


def synth_auction_tick() -> list[float]:
    dur = 0.09
    n = int(SR * dur)
    out = [0.0] * n
    for i in range(n):
        t = i / SR
        out[i] = 0.7 * math.sin(2 * math.pi * 920.0 * t) * math.exp(-t / 0.012)
    return out


def synth_auction_gavel() -> list[float]:
    dur = 0.38
    n = int(SR * dur)
    out = [0.0] * n
    rng = random.Random(77)
    for k, dt in enumerate((0.0, 0.14)):
        st = int(dt * SR)
        for i in range(int(0.18 * SR)):
            if st + i >= n:
                break
            t = i / SR
            thud = math.sin(2 * math.pi * 135.0 * math.exp(-t / 0.03) * t) + 0.5 * math.sin(2 * math.pi * 310.0 * t)
            snap = rng.uniform(-0.7, 0.7) * math.exp(-t / 0.006)
            out[st + i] += (0.85 if k == 0 else 0.7) * (thud * math.exp(-t / 0.045) + snap)
    return out


def synth_lounge_electro_funk_bgm() -> list[float]:
    """Seamless 8-bar 112 BPM Lounge Electro-Funk loop (~17.14s)."""
    bpm = 112.0
    beat = 60.0 / bpm
    bar = 4.0 * beat
    total_bars = 8
    dur = total_bars * bar
    n = int(round(SR * dur))
    out = [0.0] * n
    rng = random.Random(2026)

    # 8-bar chord progression (warm Fmaj7 -> Dm9 -> Gm9 -> C13)
    chords = [
        [174.61, 220.00, 261.63, 329.63],  # Fmaj7
        [146.83, 220.00, 261.63, 329.63],  # Dm9
        [196.00, 233.08, 293.66, 349.23],  # Gm7
        [130.81, 233.08, 293.66, 329.63],  # C9
    ]
    bass_roots = [87.31, 73.42, 98.00, 65.41]  # F2, D2, G2, C2

    # Warm Fender Rhodes pad/stabs per bar
    for b in range(total_bars):
        ch = chords[b % 4]
        for stab_off, stab_amp in ((0.0, 0.24), (1.5 * beat, 0.17), (2.75 * beat, 0.19)):
            st = int((b * bar + stab_off) * SR)
            for freq in ch:
                for i in range(int(1.25 * beat * SR)):
                    idx = (st + i) % n
                    t = i / SR
                    rhodes = math.sin(2 * math.pi * freq * t) + 0.18 * math.sin(2 * math.pi * freq * 2.0 * t) * math.exp(-t / 0.12)
                    out[idx] += stab_amp * 0.25 * rhodes * env_ad(t, 0.012, 0.45)

        # Funky octave slap bass groove on 16th steps
        f0 = bass_roots[b % 4]
        bass_pat = [
            (0.0, 1.0, 0.36), (0.75 * beat, 1.0, 0.24), (1.5 * beat, 2.0, 0.30),
            (2.0 * beat, 1.0, 0.34), (2.75 * beat, 1.5, 0.25), (3.5 * beat, 2.0, 0.28),
        ]
        for off, mul, amp in bass_pat:
            st = int((b * bar + off) * SR)
            bf = f0 * mul
            for i in range(int(0.45 * beat * SR)):
                idx = (st + i) % n
                t = i / SR
                slap = math.sin(2 * math.pi * bf * t) + 0.45 * math.sin(2 * math.pi * 2 * bf * t) * math.exp(-t / 0.06)
                out[idx] += amp * slap * env_ad(t, 0.004, 0.14)

        # Tight electro-funk drums (kick 1 & 3, crisp snare 2 & 4, 16th shaker hats)
        for beat_i in range(4):
            st = int((b * bar + beat_i * beat) * SR)
            if beat_i in (0, 2):
                for i in range(int(0.16 * SR)):
                    idx = (st + i) % n
                    t = i / SR
                    kf = 118.0 * math.exp(-t / 0.032) + 48.0
                    out[idx] += 0.48 * math.sin(2 * math.pi * kf * t) * math.exp(-t / 0.075)
            else:
                for i in range(int(0.13 * SR)):
                    idx = (st + i) % n
                    t = i / SR
                    sn = 0.32 * math.sin(2 * math.pi * 195.0 * t) * math.exp(-t / 0.03) + 0.25 * rng.uniform(-1.0, 1.0) * math.exp(-t / 0.045)
                    out[idx] += sn

        for h in range(16):
            st = int((b * bar + h * (beat * 0.25)) * SR)
            h_amp = 0.12 if (h % 2 == 0) else 0.06
            for i in range(int(0.025 * SR)):
                idx = (st + i) % n
                t = i / SR
                out[idx] += h_amp * rng.uniform(-1.0, 1.0) * math.exp(-t / 0.008)

    return out


def main() -> None:
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    clips = {
        "soif_dice_roll.wav": synth_dice_roll(),
        "soif_pawn_hop.wav": synth_pawn_hop(),
        "soif_zap.wav": synth_zap(),
        "soif_buy_chaching.wav": synth_buy_chaching(),
        "soif_rent_ouch.wav": synth_rent_ouch(),
        "soif_jail_slam.wav": synth_jail_slam(),
        "soif_auction_bell.wav": synth_auction_bell(),
        "soif_auction_tick.wav": synth_auction_tick(),
        "soif_auction_gavel.wav": synth_auction_gavel(),
        "soif_lounge_bgm.wav": synth_lounge_electro_funk_bgm(),
    }
    for name, buf in clips.items():
        p = OUT_DIR / name
        write_wav_mono(p, buf)
        print(f"Generated {p.name} ({len(buf)/SR:.2f}s, {p.stat().st_size} bytes)")


if __name__ == "__main__":
    main()
