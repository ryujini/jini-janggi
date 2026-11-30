#!/usr/bin/env python3
"""실제 장기알 착수음(원음)을 뽑아 res/raw/piece_*.wav 로 만듭니다.

원본 : attachments/2026-11-30/820-addab8deb41943e4a79708abda13e1cf.mp4
       (사용자가 폰으로 직접 녹음한 실제 장기알 "탁!" 소리)

원본 확인(1ms RMS):
  0.04~0.21s, 0.24~0.45s : 사람 목소라
  0.45~0.60s             : 거의 무음
  0.6045~0.609s          : 장기알이 판에 닿는 순간(피크 0.217)
  0.61~0.62s             : 나무 알의 짧은 잔향, 이후 잡음 바닥
  0.68s                  : 다른 소리(작은 딸깍) — 쓰지 않음
따라서 목소리는 완전히 버리고 **0.58~0.72초** 창의 "탁!" 만 씀니다.

처리:
  1) 창 안에서 어택 탐지 → 앞 무음 트림(3ms 프리롤만)
  2) 어택이 잡음 바닥으로 처음 떨어지는 지점까지 자르고 뒤 무음 트림
  3) 앞·뒤 페이드, 잡음 게이트, DC 제거 — 피크는 건드리지 않음
  4) 피크 정규화 -1 dBFS
  5) 원음의 주 공명(≈2kHz)을 원음 자신을 여진(excitation)으로 한
     아주 짧은 공명 여운으로만 살짝 이어 줌 (새 소리를 합성하지 않음)
  6) 단조롭지 않게 미세 피치/톤 변주 4종(piece_1~4)
     + 기물을 잡을 때 쓰는 조금 더 묵직한 1종(piece_capture)

출력: app/src/main/res/raw/piece_1.wav ... piece_4.wav, piece_capture.wav
      (44.1kHz · 모노 · 16bit — SoundPool 이 그대로 읽습니다)
"""
import os
import subprocess
import sys
import wave

import numpy as np

try:
    import imageio_ffmpeg
except ImportError:  # pragma: no cover
    sys.exit("imageio-ffmpeg 가 필요합니다: pip install imageio-ffmpeg")

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.join(os.path.dirname(os.path.dirname(ROOT)), "attachments", "2026-11-30",
                   "820-addab8deb41943e4a79708abda13e1cf.mp4")
OUT_DIR = os.path.join(ROOT, "app", "src", "main", "res", "raw")
WORK = os.path.join(ROOT, "build", "audio-work")
SR = 44100
WINDOW = (0.58, 0.72)          # 초 — 목소리가 전혀 없는 순수 착수음 구간
TARGET_PEAK_DB = -1.0


def decode(src: str) -> np.ndarray:
    """mp4 오디오를 44.1kHz 모노 float 로 풉니다."""
    os.makedirs(WORK, exist_ok=True)
    wav_path = os.path.join(WORK, "source.wav")
    exe = imageio_ffmpeg.get_ffmpeg_exe()
    subprocess.run(
        [exe, "-y", "-i", src, "-vn", "-ac", "1", "-ar", str(SR), wav_path],
        check=True, capture_output=True,
    )
    with wave.open(wav_path) as w:
        data = np.frombuffer(w.readframes(w.getnframes()), dtype=np.int16)
    return data.astype(np.float32) / 32768.0


def extract_click(x: np.ndarray) -> np.ndarray:
    """0.58~0.72초 창에서 목소리 없이 '탁' 한 번만 남깁니다."""
    a, b = int(WINDOW[0] * SR), int(WINDOW[1] * SR)
    seg = x[a:b].copy()
    peak = float(np.abs(seg).max())
    if peak <= 0:
        raise SystemExit("0.58~0.72초 구간에 소리가 없습니다")

    # 1) 어택
    onset = int(np.argmax(np.abs(seg) > peak * 0.06))
    pre = int(0.003 * SR)                      # 3ms 프리롤
    start = max(0, onset - pre)

    # 2) 어택이 잡음 바닥으로 '처음' 떨어지는 지점 (뒤쪽 다른 소리는 버림)
    pre_zone = seg[:max(1, onset - pre)]
    noise = float(np.median(np.abs(pre_zone))) if pre_zone.size else 0.0
    floor = max(peak * 10 ** (-34 / 20), noise * 1.8)
    win = max(1, int(0.001 * SR))
    env = np.convolve(np.abs(seg), np.ones(win) / win, mode="same")
    tail_end = onset
    for i in range(onset, len(seg)):
        if env[i] < floor:
            tail_end = i
            break
    end = min(len(seg), tail_end + int(0.007 * SR))   # 7ms 자연 감쇠

    click = seg[start:end].copy()

    # 3) 잡음 게이트·페이드 (피크는 건드리지 않음)
    gate = max(peak * 10 ** (-60 / 20), noise * 1.2)
    click[np.abs(click) < gate] = 0.0
    fin = min(len(click), int(0.0006 * SR))
    if fin > 0:
        click[:fin] *= np.linspace(0.0, 1.0, fin, dtype=np.float32) ** 2
    fout = min(len(click) // 4, int(0.006 * SR))
    if fout > 0:
        click[-fout:] *= np.linspace(1.0, 0.0, fout, dtype=np.float32) ** 1.5

    click -= float(click.mean())               # DC 제거
    return click.astype(np.float32)


def resample_pitch(x: np.ndarray, factor: float) -> np.ndarray:
    """피치 변주 — 재생 속도를 바꿔 같은 타격을 조금 높거나 낮게 만듭니다."""
    if abs(factor - 1.0) < 1e-6:
        return x.copy()
    n = max(8, int(round(len(x) / factor)))
    idx = np.arange(n, dtype=np.float64) * factor
    return np.interp(idx, np.arange(len(x)), x).astype(np.float32)


def shelf(x: np.ndarray, freq: float, gain_db: float, high: bool) -> np.ndarray:
    """아주 완만한 하이/로우 셸프 — 톤만 살짝 바꿉니다."""
    if abs(gain_db) < 1e-6:
        return x
    spec = np.fft.rfft(x)
    f = np.fft.rfftfreq(len(x), 1.0 / SR)
    lo, hi = freq / 1.6, freq * 1.6
    t = np.clip((f - lo) / max(1e-9, hi - lo), 0.0, 1.0)
    t = t * t * (3.0 - 2.0 * t)
    g = 10 ** (gain_db / 20.0)
    mult = 1.0 + (g - 1.0) * (t if high else (1.0 - t))
    return np.fft.irfft(spec * mult, len(x)).astype(np.float32)


def lowpass(x: np.ndarray, cutoff: float, order: float = 4.0) -> np.ndarray:
    spec = np.fft.rfft(x)
    f = np.fft.rfftfreq(len(x), 1.0 / SR)
    return np.fft.irfft(spec / (1.0 + (f / cutoff) ** order), len(x)).astype(np.float32)


def dominant_freq(x: np.ndarray, lo: float = 900.0, hi: float = 4500.0) -> float:
    n = 8192
    spec = np.abs(np.fft.rfft(x, n=n))
    f = np.fft.rfftfreq(n, 1.0 / SR)
    band = (f > lo) & (f < hi)
    return float(f[band][int(np.argmax(spec[band]))])


def resonator(x: np.ndarray, freq: float, decay: float, wet: float) -> np.ndarray:
    """원음 타격을 여진으로 한 짧은 공명 여운.

    원본 타격은 15ms 남짓으로 아주 짧아, 그대로 자르면 '딱' 하고 끊깁니다.
    원음의 실제 공명 주파수를 같은 소리의 지수 감쇠로만 이어 주므로
    음색은 원음 그대로이고 여운만 자연스럽게 남습니다.
    """
    t = np.arange(int(decay * 6 * SR)) / SR
    h = np.exp(-t / decay) * np.sin(2 * np.pi * freq * t)
    h = h / max(1e-9, float(np.abs(h).max()))
    y = np.convolve(x, h.astype(np.float32))[: len(x) + len(h) // 2]
    y = lowpass(y.astype(np.float32), 7000.0)
    y = y / max(1e-9, float(np.abs(y).max()))
    out = np.zeros(len(y), dtype=np.float32)
    out[: len(x)] += x
    out += wet * float(np.abs(x).max()) * y
    return out


def fade_out(x: np.ndarray, seconds: float) -> np.ndarray:
    y = x.copy()
    n = min(len(y), int(seconds * SR))
    if n > 0:
        y[-n:] *= (np.linspace(1.0, 0.0, n, dtype=np.float32) ** 2)
    return y


def normalize(x: np.ndarray) -> np.ndarray:
    peak = float(np.abs(x).max())
    if peak <= 0:
        return x
    target = 10 ** (TARGET_PEAK_DB / 20.0)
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
    rms = float(np.sqrt((x ** 2).mean()))
    spec = np.abs(np.fft.rfft(x))
    freqs = np.fft.rfftfreq(len(x), 1.0 / SR)
    centroid = float((spec * freqs).sum() / max(1e-9, spec.sum()))
    print(f"{name:18s} {len(x)/SR*1000:6.1f}ms  peak {20*np.log10(max(peak,1e-9)):5.1f}dBFS"
          f"  rms {20*np.log10(max(rms,1e-9)):5.1f}dB  centroid {centroid:6.0f}Hz"
          f"  {os.path.getsize(path)} bytes")


def main() -> None:
    if not os.path.isfile(SRC):
        sys.exit(f"원본이 없습니다: {SRC}")
    x = decode(SRC)
    click = extract_click(x)
    peak = float(np.abs(click).max())
    freq = dominant_freq(click)
    print(f"원음 창 {WINDOW[0]}~{WINDOW[1]}s → 순수 타격 {len(click)/SR*1000:.1f}ms, "
          f"어택 피크 {20*np.log10(peak):.1f}dBFS, 주 공명 {freq:.0f}Hz")

    variants = {
        # 같은 타격을 조금씩 다른 높이·톤으로 — 반복돼도 같은 소리가 안 나게
        "piece_1.wav": resonator(resample_pitch(click, 1.000), freq, 0.024, 0.20),
        "piece_2.wav": resonator(shelf(resample_pitch(click, 1.045), 2600.0, -1.5, high=True),
                                 freq * 1.045, 0.022, 0.18),
        "piece_3.wav": resonator(shelf(resample_pitch(click, 0.962), 240.0, 1.8, high=False),
                                 freq * 0.962, 0.028, 0.22),
        "piece_4.wav": resonator(shelf(resample_pitch(click, 1.092), 3000.0, -2.5, high=True),
                                 freq * 1.092, 0.018, 0.15),
        # 기물 잡기 — 조금 낮고 묵직하게: 낮은 통울림을 아주 조금 더함
        "piece_capture.wav": resonator(
            resonator(shelf(resample_pitch(click, 0.866), 220.0, 3.0, high=False),
                      0.866 * 300.0, 0.030, 0.22),
            freq * 0.866, 0.026, 0.18),
    }
    for name, sig in variants.items():
        save(normalize(fade_out(sig, 0.040)), name)
    print("done →", OUT_DIR)


if __name__ == "__main__":
    main()
