#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
차(車)가 잡힐 때 나는 전용 효과음 "헉!" 생성기 (외부 음원 없이 순수 합성).

구성 (약 0.95초):
  1) 0.00~0.09s  충격 — 낮게 꺼지는 울림(80→55Hz) + 판이 부서지는 짧은 잡음 클릭
  2) 0.05~0.36s  들이켜는 숨 — 1.1~2.6kHz 대역의 잡음이 빠르게 부풀었다 잦아듦
  3) 0.28~0.80s  "헉" — 성대 진동(150→96Hz)에 'ㅓ' 포먼트(F1 520·F2 980·F3 2450)를 얹은
                 짧고 탁한 탄식, 끝에 숨이 새는 잔향
  4) 0.30~0.95s  낮은 배경 울림 — 드라마틱한 무게감

사용: python3 gasp_gen.py <출력폴더>   (예: app/src/main/res/raw)
"""
import math
import os
import sys
import wave

import numpy as np

SR = 44100


def write_wav(path, data, sr):
    data = np.asarray(data, dtype=np.float64)
    peak = float(np.max(np.abs(data))) if data.size else 0.0
    if peak > 0:
        data = data / peak * 0.92
    pcm = np.clip(data * 32767.0, -32768, 32767).astype("<i2")
    with wave.open(path, "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(sr)
        w.writeframes(pcm.tobytes())
    return len(pcm) / sr


def env_adsr(n, a, d, s_level, r, sr=SR):
    """아주 단순한 ADSR (초 단위)."""
    a_n = max(1, int(a * sr))
    d_n = max(1, int(d * sr))
    r_n = max(1, int(r * sr))
    s_n = max(0, n - a_n - d_n - r_n)
    return np.concatenate([
        np.linspace(0.0, 1.0, a_n, endpoint=False),
        np.linspace(1.0, s_level, d_n, endpoint=False),
        np.full(s_n, s_level),
        np.linspace(s_level, 0.0, r_n)
    ])[:n]


def bandpass_noise(n, lo, hi, sr=SR, seed=0):
    """FFT 로 잡음을 원하는 대역만 남깁니다(스펙트럼 모양은 부드러운 종형)."""
    rng = np.random.default_rng(seed)
    x = rng.standard_normal(n)
    spec = np.fft.rfft(x)
    freqs = np.fft.rfftfreq(n, 1.0 / sr)
    center = math.sqrt(lo * hi)
    width = max(1.0, (hi - lo) / 2.4)
    shape = np.exp(-0.5 * ((freqs - center) / width) ** 2)
    # 아주 낮은 주파수는 걷어 냅니다(웅웅거림 방지).
    shape *= np.clip((freqs - 60.0) / 160.0, 0.0, 1.0)
    y = np.fft.irfft(spec * shape, n)
    m = np.max(np.abs(y))
    return y / m if m > 0 else y


def formant_gain(freqs, formants):
    """포먼트(중심·대역폭·세기) 로 주파수별 소리 크기를 만듭니다."""
    g = np.zeros_like(freqs)
    for (f, bw, amp) in formants:
        g += amp * np.exp(-0.5 * ((freqs - f) / bw) ** 2)
    return g


def voiced_vowel(dur, f_start, f_end, formants, sr=SR, harmonics=34, seed=7):
    """성대 진동(톱니 대신 고조파 합) + 포먼트 — '헉' 의 탁한 목소리."""
    n = int(dur * sr)
    t = np.arange(n) / sr
    # pitch: 빠르게 떨어졌다가 조금 흔들립니다(사람이 놀랄 때).
    pitch = f_end + (f_start - f_end) * np.exp(-t * 9.0)
    pitch *= 1.0 + 0.02 * np.sin(2 * math.pi * 7.0 * t)
    phase = 2 * math.pi * np.cumsum(pitch) / sr

    rng = np.random.default_rng(seed)
    out = np.zeros(n)
    for k in range(1, harmonics + 1):
        f = k * pitch
        amp = formant_gain(f, formants) / (k ** 0.55)
        # 아주 높은 고조파는 부드럽게 감쇠
        amp *= np.clip((6000.0 - f) / 2600.0, 0.0, 1.0)
        out += amp * np.sin(k * phase + rng.uniform(0, 2 * math.pi) * 0.15)
    return out


def build():
    total = 0.95
    n = int(total * SR)
    mix = np.zeros(n)

    t = np.arange(n) / SR

    # 1) 충격 — 낮은 울림 + 부서지는 잡음
    thud_f = 78.0 * np.exp(-t * 6.0) + 46.0
    thud_phase = 2 * math.pi * np.cumsum(thud_f) / SR
    thud = np.sin(thud_phase) * np.exp(-t * 11.0)
    thud += 0.35 * np.sin(2 * thud_phase) * np.exp(-t * 16.0)
    click = bandpass_noise(n, 900, 6000, seed=3) * np.exp(-t * 90.0) * 0.55
    impact = (thud * 0.9 + click) * np.clip(t / 0.004, 0.0, 1.0)
    mix += impact

    # 2) 들이켜는 숨 — 빠르게 부풀었다 잦아드는 잡음
    inh_n = int(0.34 * SR)
    inh = bandpass_noise(inh_n, 1100, 2700, seed=11)
    tt = np.arange(inh_n) / SR
    inh_env = np.exp(-((tt - 0.085) / 0.075) ** 2)
    inh_env *= np.clip(tt / 0.012, 0.0, 1.0)
    inh = inh * inh_env * 0.42
    start = int(0.045 * SR)
    mix[start:start + inh_n] += inh[:max(0, min(inh_n, n - start))]

    # 3) "헉" — 성대 진동 + 'ㅓ' 포먼트
    vow_n = int(0.58 * SR)
    vowel = voiced_vowel(0.58, 152.0, 96.0, [(520, 110, 1.0), (980, 150, 0.62), (2450, 260, 0.24)])
    vt = np.arange(vow_n) / SR
    v_env = np.exp(-vt * 5.2) * np.clip(vt / 0.010, 0.0, 1.0)
    v_env *= (1.0 - np.exp(-vt * 60.0))
    vowel = vowel * v_env * 0.62
    start = int(0.275 * SR)
    mix[start:start + vow_n] += vowel[:max(0, min(vow_n, n - start))]

    # 숨이 새는 잔향(같은 자리에서 아주 옅게)
    breath = bandpass_noise(vow_n, 700, 3200, seed=17) * np.exp(-vt * 4.2) * 0.10
    mix[start:start + vow_n] += breath[:max(0, min(vow_n, n - start))]

    # 4) 낮은 배경 울림 — 무게감
    low_f = 62.0 * np.exp(-t * 3.0) + 40.0
    low = np.sin(2 * math.pi * np.cumsum(low_f) / SR) * np.exp(-t * 3.4) * 0.30
    mix += low

    # 끝을 부드럽게 닫습니다(딱 끊기지 않게).
    tail = int(0.12 * SR)
    mix[-tail:] *= np.linspace(1.0, 0.0, tail)
    mix[:int(0.002 * SR)] *= np.linspace(0.0, 1.0, int(0.002 * SR))

    # 살짝 포화시켜 '탁' 하는 질감을 살립니다.
    mix = np.tanh(mix * 1.25)
    return mix


def main():
    out_dir = sys.argv[1] if len(sys.argv) > 1 else "."
    os.makedirs(out_dir, exist_ok=True)
    data = build()
    path = os.path.join(out_dir, "chariot_gasp.wav")
    dur = write_wav(path, data, SR)
    print(f"wrote {path}  {dur:.2f}s  peak={np.max(np.abs(data)):.3f}  rms={np.sqrt(np.mean(data ** 2)):.3f}")


if __name__ == "__main__":
    main()
