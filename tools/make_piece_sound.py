#!/usr/bin/env python3
"""돌이 나무 장기판에 부딪히는 착수음을 만들어 res/raw/stone_*.wav 로 저장합니다.

소리의 모델
-----------
1) **딱** — 단단한 돌이 판에 닿는 순간(1ms 남짓)의 아주 짧고 센 잡음 과도.
   1.4kHz 아래를 걸러 내고 8.5kHz 위를 부드럽게 깎아, 쇠가 아닌 '돌'의 단단함만 남깁니다.
   그 위에 3.0·4.2·5.4kHz 의 아주 짧은(2~4ms) 고주파 울림을 겹칩니다.
2) **통** — 그 충격이 나무 판을 울리는 몸통 공명.
   198·352·620·980·1380·1860·2450·3200Hz 를 지수 감쇠하는 공명 모드로 겹쳐
   10~35ms 동안 '통' 하고 울립니다(중심은 1.4kHz 부근 — 나무 판을 때린 소리).
3) **무게** — 112Hz 의 아주 짧은 저음(돌이 판을 누르는 느낌).

만드는 소리
-----------
  stone_1.wav ~ stone_4.wav : 같은 타격을 조금씩 다르게(높이·톤·길이 변주) 4종
  stone_capture.wav         : 기물을 잡을 때 — 더 무겁고 단단하게(두 번 부딪히는 느낌)
  stone_pick.wav            : 알을 집어 들 때 — 더 가볍고 짧게

기존의 나무 장기알 소리(piece_1~4, piece_capture, piece_pick)는 예전에 실제 녹음에서
뽑아 둔 그대로 두고 손대지 않습니다. 앱 설정에서 '돌 소리'와 '나무 소리' 중 골라 씁니다.

출력: app/src/main/res/raw/stone_*.wav
      (44.1kHz · 모노 · 16bit — SoundPool 이 그대로 읽습니다)
"""
import os
import wave

import numpy as np

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT_DIR = os.path.join(ROOT, "app", "src", "main", "res", "raw")
SR = 44100


def _fft_filter(x: np.ndarray, fn) -> np.ndarray:
    """짧은 신호를 FFT 로 걸러 냅니다(원형 겹침이 없도록 두 배 길이로 계산)."""
    n = len(x)
    big = 1 << int(np.ceil(np.log2(max(2, n * 2))))
    spec = np.fft.rfft(x, big)
    f = np.fft.rfftfreq(big, 1.0 / SR)
    y = np.fft.irfft(spec * fn(f), big)[:n]
    return y.astype(np.float32)


def lowpass(x: np.ndarray, cutoff: float, order: float = 2.0) -> np.ndarray:
    return _fft_filter(x, lambda f: 1.0 / (1.0 + (f / cutoff) ** order))


def highpass(x: np.ndarray, cutoff: float, order: float = 1.8) -> np.ndarray:
    def fn(f):
        r = (f / cutoff) ** order
        return r / (1.0 + r)

    return _fft_filter(x, fn)


def _mode(t: np.ndarray, freq: float, decay: float, amp: float, phase: float = 0.0) -> np.ndarray:
    """지수 감쇠하는 공명 모드 하나."""
    return amp * np.exp(-t / decay) * np.sin(2.0 * np.pi * freq * t + phase)


def _stone_hit(
    seconds: float,
    pitch: float,
    body_gain: float,
    click_gain: float,
    decay_scale: float,
    brightness: float,
    seed: int,
) -> np.ndarray:
    """돌이 나무에 한 번 부딪히는 소리(한 덩어리)."""
    n = max(16, int(SR * seconds))
    t = np.arange(n) / SR
    rng = np.random.default_rng(seed)

    # 1) 딱 — 닿는 순간의 과도. 아주 짧은 잡음에서 낮은 쪽과 지나치게 높은 쪽을 덜어 냅니다.
    burst = rng.standard_normal(n).astype(np.float32) * np.exp(-t / 0.0009)
    click = lowpass(highpass(burst, 1400.0 * brightness, 1.8), 8500.0 * brightness, 2.0)
    click *= click_gain

    # 돌의 단단함 — 몇 밀리초만 남는 고주파 울림.
    stone_ring = np.zeros(n, dtype=np.float32)
    for i, (f, a, d) in enumerate(
        ((3000.0, 0.30, 0.0040), (4200.0, 0.22, 0.0030), (5400.0, 0.12, 0.0022))
    ):
        stone_ring += _mode(t, f * pitch * brightness, d, a * click_gain, i * 0.9)

    # 2) 통 — 나무 판의 몸통 공명. 낮은 것이 오래 울리고, 1.4kHz 부근이 가장 세게 '탁' 합니다.
    body = np.zeros(n, dtype=np.float32)
    for f, a, d in (
        (198.0, 0.10, 0.034),
        (352.0, 0.09, 0.028),
        (620.0, 0.12, 0.022),
        (980.0, 0.20, 0.017),
        (1380.0, 0.26, 0.014),
        (1860.0, 0.24, 0.011),
        (2450.0, 0.16, 0.009),
        (3200.0, 0.08, 0.007),
    ):
        body += _mode(t, f * pitch, d * decay_scale, a * body_gain, 0.0)
    body *= 1.0 - np.exp(-t / 0.00045)         # 어택을 아주 살짝 둥글게

    # 3) 무게 — 판을 누르는 아주 짧은 저음.
    weight = _mode(t, 112.0 * pitch, 0.012 * decay_scale, 0.07 * body_gain)

    return (click + stone_ring + body + weight).astype(np.float32)


def synth_stone(
    pitch: float = 1.0,
    decay_scale: float = 1.0,
    body_gain: float = 1.0,
    click_gain: float = 1.0,
    brightness: float = 1.0,
    seconds: float = 0.085,
    seed: int = 1,
    second_hit: float = 0.0,
) -> np.ndarray:
    """돌 소리 한 종. second_hit>0 이면 조금 뒤에 한 번 더 부딪힙니다(기물 잡기)."""
    y = _stone_hit(seconds, pitch, body_gain, click_gain, decay_scale, brightness, seed)
    if second_hit > 0.0:
        gap = int(0.0105 * SR)
        hit2 = _stone_hit(
            seconds - gap / SR,
            pitch * 1.07,
            body_gain * 0.75,
            click_gain * 0.85,
            decay_scale * 0.9,
            brightness,
            seed + 7,
        )
        y[gap:gap + len(hit2)] += second_hit * hit2
    # 아주 살짝 부드럽게 다듬고 뒤쪽을 조용히 닫습니다.
    y = lowpass(y, 15000.0, 2.0)
    y -= float(y.mean())
    n = len(y)
    fade = min(n, int(0.012 * SR))
    y[-fade:] *= np.linspace(1.0, 0.0, fade, dtype=np.float32) ** 2
    return y


def normalize(x: np.ndarray, peak_db: float) -> np.ndarray:
    peak = float(np.abs(x).max())
    if peak <= 0:
        return x
    target = 10 ** (peak_db / 20.0)
    return np.clip(x * (target / peak), -1.0, 1.0).astype(np.float32)


def save(x: np.ndarray, name: str) -> None:
    path = os.path.join(OUT_DIR, name)
    data = (np.clip(x, -1.0, 1.0) * 32767.0).astype(np.int16)
    with wave.open(path, "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes(data.tobytes())

    peak = float(np.abs(x).max())
    rms = float(np.sqrt((x.astype(np.float64) ** 2).mean()))
    spec = np.abs(np.fft.rfft(x))
    freqs = np.fft.rfftfreq(len(x), 1.0 / SR)
    centroid = float((spec * freqs).sum() / max(1e-9, spec.sum()))
    print(
        f"{name:18s} {len(x) / SR * 1000:6.1f}ms  peak {20 * np.log10(max(peak, 1e-9)):5.1f}dBFS"
        f"  rms {20 * np.log10(max(rms, 1e-9)):5.1f}dB  centroid {centroid:6.0f}Hz"
        f"  {os.path.getsize(path)} bytes"
    )


def main() -> None:
    os.makedirs(OUT_DIR, exist_ok=True)
    # 네 가지 착수음 — 같은 판, 같은 돌이라도 매번 조금씩 다르게.
    variants = {
        "stone_1.wav": (synth_stone(pitch=1.000, seed=11), -1.0),
        "stone_2.wav": (
            synth_stone(pitch=1.035, decay_scale=0.94, brightness=1.04, seed=23),
            -1.0,
        ),
        "stone_3.wav": (
            synth_stone(pitch=0.965, decay_scale=1.12, body_gain=1.08, brightness=0.97, seed=37),
            -1.0,
        ),
        "stone_4.wav": (
            synth_stone(pitch=1.070, decay_scale=0.88, click_gain=1.08, brightness=1.05, seed=41),
            -1.0,
        ),
        # 기물 잡기 — 더 무겁고 단단하게, 기물이 부딪히는 두 번째 소리를 조금 더함.
        "stone_capture.wav": (
            synth_stone(
                pitch=0.905,
                decay_scale=1.45,
                body_gain=1.25,
                click_gain=1.15,
                brightness=0.95,
                seconds=0.115,
                seed=53,
                second_hit=0.55,
            ),
            -0.8,
        ),
        # 알을 집어 들 때 — 더 가볍고 짧게.
        "stone_pick.wav": (
            synth_stone(
                pitch=1.100,
                decay_scale=0.52,
                body_gain=0.50,
                click_gain=0.85,
                brightness=1.08,
                seconds=0.055,
                seed=67,
            ),
            -5.0,
        ),
    }
    for name, (sig, peak_db) in variants.items():
        save(normalize(sig, peak_db), name)
    print("done →", OUT_DIR)


if __name__ == "__main__":
    main()
