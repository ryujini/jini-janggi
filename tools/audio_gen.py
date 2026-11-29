#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
지니장기 음원 생성기 (외부 음원 없이 순수 합성).

1) 장기알 효과음 4종 — 나무 장기알을 판에 놓는 소리를 감쇠 정현파(모드 합성)와
   짧은 노이즈 타격으로 만듭니다. 저작권 있는 샘플을 쓰지 않습니다.
2) 배경음악 3곡 — 퍼블릭 도메인 클래식(바흐 G선상의 아리아, 사티 짐노페디 1번,
   파헬벨 캐논)의 선율을 직접 코딩해 피아노/현악 느낌으로 합성합니다. 악보는
   작곡자 사후 70년이 지나 퍼블릭 도메인이므로 저작인접권 문제가 없습니다.

사용: python3 audio_gen.py <출력폴더>
"""
import math
import os
import struct
import sys
import wave

import numpy as np

SR_EFX = 44100
SR_BGM = 22050


# ---------------------------------------------------------------- WAV 쓰기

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


def soft_clip(x, drive=1.4):
    return np.tanh(x * drive) / math.tanh(drive)


def lowpass(x, cutoff, sr):
    """1차 IIR 저역 통과. 목재의 둔탁한 느낌을 만든다."""
    a = math.exp(-2.0 * math.pi * cutoff / sr)
    y = np.empty_like(x)
    prev = 0.0
    for i, v in enumerate(x):
        prev = (1 - a) * v + a * prev
        y[i] = prev
    return y


def highpass(x, cutoff, sr):
    return x - lowpass(x, cutoff, sr)


def presence(x, amount=0.22, cutoff=1300.0, sr=SR_BGM):
    """멜로디가 묻히지 않게 1.3kHz 위를 살짝 들어 올린다."""
    return x + amount * highpass(x, cutoff, sr)


def fade(x, sr, fade_in=0.002, fade_out=0.02):
    n = len(x)
    a = min(int(fade_in * sr), n // 2)
    b = min(int(fade_out * sr), n // 2)
    if a > 0:
        x[:a] *= np.linspace(0.0, 1.0, a)
    if b > 0:
        x[-b:] *= np.linspace(1.0, 0.0, b)
    return x


# ------------------------------------------------------- 나무 장기알 소리

def wood_impact(sr=SR_EFX, dur=0.42, modes=None, click=0.85, thump=0.18,
                brightness=1.0, seed=7):
    """
    나무판 위에 팔각 장기알을 '딱' 놓는 소리.
    - 아주 짧은 노이즈 타격(딱 하는 마찰/접촉음)
    - 나무 몸통의 감쇠 정현파 모드(약 400~3kHz, 서로 살짝 어긋난 배음)
    - 낮은 '툭' 하는 판 울림
    """
    rng = np.random.default_rng(seed)
    n = int(dur * sr)
    t = np.arange(n) / sr

    if modes is None:
        modes = [
            # (주파수, 진폭, 감쇠시간) — 팔각 나무알이 판에 닿는 '딱' 소리의 몸통
            (640.0, 0.60, 0.070),
            (1035.0, 0.52, 0.052),
            (1520.0, 0.40, 0.038),
            (2180.0, 0.30, 0.026),
            (2980.0, 0.22, 0.018),
            (3860.0, 0.14, 0.012),
        ]
    body = np.zeros(n)
    for i, (f, a, dec) in enumerate(modes):
        # 나무는 완전 배음이 아니라 살짝 비화성으로 울린다.
        ff = f * (1.0 + 0.0025 * i) * (1.0 + rng.normal(0, 0.0015))
        ph = rng.uniform(0, 2 * math.pi)
        body += a * np.exp(-t / dec) * np.sin(2 * math.pi * ff * t + ph)

    # 접촉 노이즈: 아주 짧고 밝은 클릭
    noise = rng.normal(0, 1, n)
    click_env = np.exp(-t / 0.0035)
    click_sig = highpass(noise * click_env, 900, sr) * click
    click_sig = lowpass(click_sig, 9000 * brightness, sr)

    # 판 울림(낮은 툭)
    thump_sig = thump * np.exp(-t / 0.028) * np.sin(2 * math.pi * 165.0 * t)

    sig = body + click_sig + thump_sig
    # 나무 특유의 살짝 뭉근한 질감
    sig = lowpass(sig, 11000, sr)
    sig = soft_clip(sig, 1.2)
    sig = fade(sig, sr, 0.0008, min(0.08, dur * 0.4))
    return sig


def efx_pick(sr=SR_EFX):
    """알을 집어 드는 가벼운 소리."""
    n = int(0.16 * sr)
    t = np.arange(n) / sr
    rng = np.random.default_rng(21)
    modes = [(1200.0, 0.5, 0.018), (2050.0, 0.3, 0.012), (3300.0, 0.2, 0.008)]
    sig = np.zeros(n)
    for i, (f, a, dec) in enumerate(modes):
        sig += a * np.exp(-t / dec) * np.sin(2 * math.pi * f * (1 + 0.003 * i) * t)
    sig += highpass(rng.normal(0, 1, n) * np.exp(-t / 0.0022), 1500, sr) * 0.35
    return fade(lowpass(sig, 8000, sr), sr, 0.0005, 0.05)


def efx_capture(sr=SR_EFX):
    """기물을 잡을 때: 알 두 개가 부딪는 더 단단하고 날카로운 '짝'."""
    a = wood_impact(sr=sr, dur=0.5, click=1.2, thump=0.3, brightness=1.3, seed=33,
                    modes=[(720.0, 0.58, 0.062), (1180.0, 0.52, 0.046),
                           (1760.0, 0.42, 0.032), (2480.0, 0.32, 0.022),
                           (3300.0, 0.24, 0.015), (4300.0, 0.16, 0.010)])
    # 두 번째 타격(맞부딪는 느낌)을 아주 살짝 뒤에
    delay = int(0.028 * sr)
    b = wood_impact(sr=sr, dur=0.42, click=0.7, thump=0.1, brightness=1.5, seed=34,
                    modes=[(1450.0, 0.5, 0.028), (2300.0, 0.34, 0.018), (3400.0, 0.2, 0.011)])
    if delay + len(b) > len(a):
        a = np.concatenate([a, np.zeros(delay + len(b) - len(a))])
    a[delay:delay + len(b)] += b * 0.45
    return a


def efx_check(sr=SR_EFX):
    """장군 알림: 낮게 두 번 울리는 나무 소리."""
    one = wood_impact(sr=sr, dur=0.34, click=0.4, thump=0.45, brightness=0.9, seed=41,
                      modes=[(480.0, 0.7, 0.09), (790.0, 0.5, 0.065), (1230.0, 0.34, 0.045)])
    gap = int(0.13 * sr)
    out = np.zeros(len(one) + gap + len(one))
    out[:len(one)] += one
    out[gap:gap + len(one)] += one * 0.8
    return out


# ------------------------------------------------------------ 악기 합성

def note_freq(name):
    """'F#5', 'Bb3' 같은 음이름을 주파수로."""
    names = {"C": 0, "C#": 1, "Db": 1, "D": 2, "D#": 3, "Eb": 3, "E": 4, "F": 5,
             "F#": 6, "Gb": 6, "G": 7, "G#": 8, "Ab": 8, "A": 9, "A#": 10,
             "Bb": 10, "B": 11}
    pitch = name[:-1]
    octave = int(name[-1])
    midi = 12 * (octave + 1) + names[pitch]
    return 440.0 * 2 ** ((midi - 69) / 12.0)


def piano(freq, dur, sr, amp=0.5):
    n = int(dur * sr)
    t = np.arange(n) / sr
    sig = np.zeros(n)
    for h in range(1, 9):
        a = 1.0 / (h ** 1.75)
        dec = 0.9 + 0.55 * h
        sig += a * np.exp(-t / dec) * np.sin(2 * math.pi * freq * h * (1 + 0.0004 * h * h) * t + 0.7 * h)
    atk = max(1, int(0.004 * sr))
    sig[:atk] *= np.linspace(0.0, 1.0, atk)
    rel = max(1, int(min(0.12, dur * 0.25) * sr))
    sig[-rel:] *= np.linspace(1.0, 0.0, rel)
    return amp * sig / 2.4


def strings(freq, dur, sr, amp=0.3, attack=0.32):
    n = int(dur * sr)
    t = np.arange(n) / sr
    sig = np.zeros(n)
    detunes = [(1.0, 1.0, 0.0), (0.5, 1.0022, 0.3), (0.33, 0.9979, -0.4),
               (0.22, 1.0041, 0.6), (0.13, 0.9958, -0.7), (0.08, 1.0072, 0.9)]
    for a, det, ph in detunes:
        vib = 1.0 + 0.0032 * np.sin(2 * math.pi * 4.7 * t + ph * 3)
        sig += a * np.sin(2 * math.pi * freq * det * vib * t + ph)
    atk = max(1, int(attack * sr))
    env = np.ones(n)
    env[:atk] = np.linspace(0.0, 1.0, atk) ** 1.6
    rel = max(1, int(min(0.5, dur * 0.3) * sr))
    env[-rel:] *= np.linspace(1.0, 0.0, rel)
    return amp * sig * env / 2.6


class Mixer:
    def __init__(self, seconds, sr):
        self.buf = np.zeros(int(seconds * sr) + sr, dtype=np.float64)
        self.sr = sr

    def add(self, sig, at):
        i = int(at * self.sr)
        j = min(len(self.buf), i + len(sig))
        if i < len(self.buf):
            self.buf[i:j] += sig[: j - i]

    def trim(self, seconds):
        self.buf = self.buf[: int(seconds * self.sr)]
        return self.buf


def reverb(x, sr, wet=0.22, delay_ms=95, tail=1.1, seed=5):
    """간단한 콤/올패스 대신, 흩어진 반사음을 몇 개 더해 홀 느낌만 준다."""
    rng = np.random.default_rng(seed)
    out = x.copy()
    for k in range(1, 5):
        d = int(delay_ms * k / 1500 * sr * (1.0 + rng.uniform(-0.1, 0.1)) * 1.4)
        g = wet * (0.62 ** k)
        shifted = np.zeros_like(x)
        if d < len(x):
            shifted[d:] = x[: len(x) - d] * g
        out += shifted
    return out


# ------------------------------------------------------------- 1. G선상의 아리아
# 바흐 Orchestral Suite No.3 BWV1068 중 Air (D 장조) 의 선율을 아주 느리게.
# 저음 걸음(D-A-B-F#-G-D-G-A) 위에 선율을 얹는다.

def build_air(sr=SR_BGM, bars=1):
    bpm = 54.0
    beat = 60.0 / bpm
    bar = 4 * beat
    total = bar * 8 * bars
    mx = Mixer(total + 1.0, sr)

    # (마디, 박, 길이(박), 음)
    bass = ["D2", "A2", "B2", "F#2", "G2", "D2", "G2", "A2"]
    for b in range(bars):
        for i, nm in enumerate(bass):
            t = b * 8 * bar + i * bar
            mx.add(strings(note_freq(nm), bar * 1.15, sr, amp=0.24, attack=0.22), t)
            mx.add(piano(note_freq(nm), bar * 1.1, sr, amp=0.21), t)
            # 부드러운 화음(3도 위)
            third = {"D2": "F#3", "A2": "C#4", "B2": "D4", "F#2": "A3",
                     "G2": "B3"}[nm]
            mx.add(strings(note_freq(third), bar * 1.1, sr, amp=0.13, attack=0.3), t)

    melody = [
        (0, 0, 3.0, "F#5"), (0, 3, 1.0, "E5"),
        (1, 0, 1.0, "D5"), (1, 1, 1.0, "C#5"), (1, 2, 2.0, "B4"),
        (2, 0, 2.0, "A4"), (2, 2, 1.0, "B4"), (2, 3, 1.0, "C#5"),
        (3, 0, 3.0, "D5"), (3, 3, 1.0, "E5"),
        (4, 0, 2.0, "F#5"), (4, 2, 2.0, "E5"),
        (5, 0, 2.0, "D5"), (5, 2, 2.0, "C#5"),
        (6, 0, 2.0, "B4"), (6, 2, 1.0, "A4"), (6, 3, 1.0, "B4"),
        (7, 0, 4.0, "A4"),
    ]
    for b in range(bars):
        for (bi, beat_at, length, nm) in melody:
            t = (b * 8 + bi) * bar + beat_at * beat
            f = note_freq(nm)
            mx.add(strings(f, length * beat * 1.06, sr, amp=0.34, attack=0.16), t)
            mx.add(piano(f, length * beat * 1.1, sr, amp=0.38), t)

    out = mx.trim(total)
    out = reverb(out, sr, wet=0.26, delay_ms=110)
    out = lowpass(out, 8800, sr)
    out = presence(out, 0.28, 1200.0, sr)
    return fade(out, sr, 0.35, 1.2)


# ------------------------------------------------------------ 2. 짐노페디 1번
# 사티 Gymnopédie No.1: 3/4, 아주 느림. 왼손은 낮은 베이스 + 늦게 오는 화음.

def build_gymnopedie(sr=SR_BGM, rounds=2):
    bpm = 56.0
    beat = 60.0 / bpm
    bar = 3 * beat
    total = bar * 4 * rounds
    mx = Mixer(total + 1.0, sr)

    prog = [
        ("G2", ["G3", "B3", "D4", "F#4"]),
        ("D2", ["D3", "F#3", "A3", "C#4"]),
        ("G2", ["G3", "B3", "D4", "F#4"]),
        ("D2", ["D3", "F#3", "A3", "C#4"]),
    ]
    for r in range(rounds):
        for i, (bass, chord) in enumerate(prog):
            t = (r * 4 + i) * bar
            mx.add(piano(note_freq(bass), bar * 1.4, sr, amp=0.42), t)
            mx.add(strings(note_freq(bass), bar * 1.3, sr, amp=0.16, attack=0.25), t)
            for k, nm in enumerate(chord):
                mx.add(piano(note_freq(nm), bar * 1.15, sr, amp=0.24 - 0.03 * k), t + beat)
                mx.add(strings(note_freq(nm), bar * 0.95, sr, amp=0.09, attack=0.18), t + beat)

    melody = [
        (0, 0, 2.6, "A5"),
        (1, 0, 2.4, "F#5"),
        (2, 0, 1.2, "G5"), (2, 1.2, 1.2, "F#5"), (2, 2.4, 0.6, "E5"),
        (3, 0, 3.0, "D5"),
        (4, 0, 2.6, "B5"),
        (5, 0, 2.4, "A5"),
        (6, 0, 1.2, "G5"), (6, 1.2, 1.2, "F#5"), (6, 2.4, 0.6, "E5"),
        (7, 0, 3.0, "D5"),
    ]
    for r in range(rounds):
        for (bi, beat_at, length, nm) in melody:
            t = (r * 8 + bi) * bar + beat_at * beat
            f = note_freq(nm)
            mx.add(piano(f, length * beat * 1.08, sr, amp=0.34), t)
            mx.add(strings(f, length * beat * 1.0, sr, amp=0.12, attack=0.2), t)

    out = mx.trim(total)
    out = reverb(out, sr, wet=0.3, delay_ms=120)
    out = lowpass(out, 8200, sr)
    out = presence(out, 0.24, 1400.0, sr)
    return fade(out, sr, 0.4, 1.4)


# ------------------------------------------------------------ 3. 캐논 (D 장조)
def build_canon(sr=SR_BGM, rounds=3):
    bpm = 62.0
    beat = 60.0 / bpm
    total = beat * 16 * rounds
    mx = Mixer(total + 1.0, sr)

    chords = [("D3", ["D4", "F#4", "A4"]), ("A2", ["C#4", "E4", "A4"]),
              ("B2", ["D4", "F#4", "B4"]), ("F#2", ["C#4", "F#4", "A4"]),
              ("G2", ["D4", "G4", "B4"]), ("D3", ["D4", "F#4", "A4"]),
              ("G2", ["D4", "G4", "B4"]), ("A2", ["C#4", "E4", "A4"])]
    for r in range(rounds):
        for i, (bass, chord) in enumerate(chords):
            t = (r * 8 + i) * 2 * beat
            mx.add(piano(note_freq(bass), beat * 2.2, sr, amp=0.40), t)
            mx.add(strings(note_freq(bass), beat * 2.0, sr, amp=0.2, attack=0.15), t)
            for k, nm in enumerate(chord):
                mx.add(piano(note_freq(nm), beat * 1.6, sr, amp=0.2 - 0.03 * k), t + beat * (0.5 + 0.28 * k))
                mx.add(strings(note_freq(nm), beat * 1.75, sr, amp=0.10, attack=0.12), t)

    melody = [
        (0, 2.0, "F#5"), (1, 2.0, "E5"), (2, 2.0, "D5"), (3, 2.0, "C#5"),
        (4, 2.0, "B4"), (5, 2.0, "A4"), (6, 2.0, "B4"), (7, 2.0, "C#5"),
    ]
    for r in range(rounds):
        for (chord_i, length, nm) in melody:
            t = (r * 8 + chord_i) * 2 * beat
            f = note_freq(nm)
            mx.add(piano(f, length * beat * 1.1, sr, amp=0.30), t)
            mx.add(strings(f, length * beat * 1.05, sr, amp=0.14, attack=0.1), t)
        # 마지막 화음에서 한 옥타브 위 반짝임
        if r == rounds - 1:
            mx.add(piano(note_freq("D6"), beat * 2.2, sr, amp=0.2), 7 * 2 * beat + beat)

    out = mx.trim(total)
    out = reverb(out, sr, wet=0.24, delay_ms=100)
    out = lowpass(out, 9000, sr)
    out = presence(out, 0.26, 1200.0, sr)
    return fade(out, sr, 0.25, 1.0)


# ---------------------------------------------------------------- main

def main(out_dir):
    raw = os.path.join(out_dir, "raw")
    os.makedirs(raw, exist_ok=True)

    jobs = [
        ("piece_pick", efx_pick(), SR_EFX),
        ("piece_place", wood_impact(), SR_EFX),
        ("piece_capture", efx_capture(), SR_EFX),
        ("piece_check", efx_check(), SR_EFX),
        ("bgm_air", build_air(), SR_BGM),
        ("bgm_gymnopedie", build_gymnopedie(), SR_BGM),
        ("bgm_canon", build_canon(), SR_BGM),
    ]
    for name, data, sr in jobs:
        path = os.path.join(raw, name + ".wav")
        secs = write_wav(path, data, sr)
        size = os.path.getsize(path)
        peak = float(np.max(np.abs(data)))
        rms = float(np.sqrt(np.mean(np.square(data))))
        print(f"{name:16s} {secs:6.2f}s  {sr}Hz  {size/1024:8.1f}KB  peak={peak:.3f} rms={rms:.4f}  -> {path}")


if __name__ == "__main__":
    main(sys.argv[1] if len(sys.argv) > 1 else ".")
