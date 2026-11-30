#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
지니장기 음원 생성기 (효과음 — 외부 음원 없이 순수 합성).

1) 착수음 piece_1~4 — 원목 장판 위에 두꺼운 나무·상아 장기알을 '탁' 내려놓는 소리.
   접촉 클릭 + 나무 몸통 공명 + 상아 알의 짧은 울림 + 판이 울리는 저음 + 짧은 방 반사.
2) 장군 check — 징과 북이 함께 울리는 묵직한 타격.
3) 승리 win — 팡파르(밝은 금관 화음 + 징), 패배 lose — 낮게 가라앉는 선율.
4) 초읽기 tick — 나무 딱딱이 초침.
5) (예전) 배경음악 3곡 — v1.0.4 부터는 저작권 없는 실제 클래식 연주 녹음을
   tools/fetch_bgm.py 로 받아 res/raw 에 넣습니다(NOTICE 참고). 합성 곡 함수는 기록용으로 남깁니다.

사용: python3 audio_gen.py <출력폴더> [--sfx-only]
"""
import math
import os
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


def bandpass(x, lo, hi, sr):
    return highpass(lowpass(x, hi, sr), lo, sr)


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


# ------------------------------------------------------- 사실적인 나무 착수음
def room_tail(x, sr, wet=0.16, decay=0.055, seed=3, cutoff=4800.0):
    """
    짧은 방 반사. 0.28초짜리 지수 감쇠 잡음 임펄스 응답을 신호에 섞어,
    판 위 좁은 방에서 울리는 자연스러운 잔향을 만든다.
    """
    rng = np.random.default_rng(seed)
    n_ir = int(0.28 * sr)
    t = np.arange(n_ir) / sr
    ir = rng.normal(0, 1, n_ir) * np.exp(-t / decay)
    ir = lowpass(ir, cutoff, sr)
    ir[0] += 6.0                    # 직접음
    ir[1] += 2.5
    ir[int(0.004 * sr)] += 1.6      # 첫 반사(판 → 벽)
    ir[int(0.011 * sr)] += 0.9
    ir /= np.max(np.abs(ir))
    tail = np.convolve(x, ir)[: len(x)]
    return x * (1.0 - wet * 0.35) + tail * wet


def piece_strike(sr=SR_EFX, dur=0.36, f0=205.0, seed=1,
                 click=0.85, body=0.90, ring=0.26, thud=0.55):
    """
    원목판 위에 두꺼운 나무·상아 장기알을 내려놓는 소리.

    - 접촉 클릭: 단단한 '탁' (0.8~7kHz, 2~3ms)
    - 몸통 공명: 180~900Hz 의 비화성 배음이 30~90ms 동안 '퉁'
    - 상아 울림: 1.2~2.6kHz 의 아주 짧은 '깍'
    - 판 울림: 70~145Hz 의 낮은 '툭' (100~150ms)
    - 방 반사: 0.28초 잔향
    """
    rng = np.random.default_rng(seed)
    n = int(dur * sr)
    t = np.arange(n) / sr

    # 1) 접촉 클릭 — 알이 판에 닿는 순간의 단단한 소리
    click_sig = bandpass(rng.normal(0, 1, n) * np.exp(-t / 0.0024), 700, 6800, sr)
    click_sig += highpass(rng.normal(0, 1, n) * np.exp(-t / 0.0011), 4200, sr) * 0.55

    # 2) 나무 몸통 공명 — 180~900Hz 대의 비화성 모드. 알의 두께가 만드는 '퉁'.
    body_sig = np.zeros(n)
    modes = [
        (1.00, 0.62, 0.088),   # 알 몸통 기본
        (1.52, 0.48, 0.062),   # 비화성 2번째(나무 특유)
        (2.19, 0.33, 0.042),
        (2.93, 0.24, 0.030),
        (3.86, 0.15, 0.020),
        (5.10, 0.09, 0.013),
    ]
    for i, (ratio, amp, dec) in enumerate(modes):
        f = f0 * ratio * (1.0 + 0.0018 * i) * (1.0 + rng.normal(0, 0.0015))
        ph = rng.uniform(0, 2 * math.pi)
        # 닿는 순간 살짝 음이 내려앉는 느낌(나무가 눌리며 울림)
        glide = 1.0 - 0.018 * (1.0 - np.exp(-t / 0.030))
        body_sig += amp * np.exp(-t / dec) * np.sin(2 * math.pi * f * glide * t + ph)

    # 3) 상아 알의 짧은 울림 — 알 자체가 내는 맑은 '깍'
    ring_sig = np.zeros(n)
    for f, a, dec in ((1280.0, 0.55, 0.013), (1830.0, 0.38, 0.0095),
                      (2470.0, 0.24, 0.0068), (3180.0, 0.14, 0.0048)):
        ring_sig += a * np.exp(-t / dec) * np.sin(
            2 * math.pi * f * (1 + rng.normal(0, 0.004)) * t + rng.uniform(0, 6.28))

    # 4) 판이 울리는 저음 — 두꺼운 원목 판 전체가 받아 주는 '툭'
    thud_sig = np.zeros(n)
    for f, a, dec in ((72.0, 0.45, 0.115), (101.0, 0.34, 0.085), (143.0, 0.24, 0.055)):
        thud_sig += a * np.exp(-t / dec) * np.sin(
            2 * math.pi * f * t + rng.uniform(0, 6.28))
    thud_sig += 0.16 * np.exp(-t / 0.045) * np.sin(2 * math.pi * 52.0 * t)
    thud_sig *= thud

    # 5) 맞붙는 순간의 아주 짧은 목재 마찰(자글)
    grit = bandpass(rng.normal(0, 1, n) * np.exp(-t / 0.0075), 900, 2600, sr) * 0.28

    sig = (
        click_sig * click * 4.20
        + body_sig * body * 0.78
        + ring_sig * ring * 1.80
        + thud_sig * 0.26
        + grit
    )
    sig = lowpass(sig, 9500, sr)
    sig = soft_clip(sig, 1.18)
    sig = room_tail(sig, sr, wet=0.12, decay=0.035, seed=seed + 500)
    sig = fade(sig, sr, 0.0004, min(0.16, dur * 0.5))
    return sig


def efx_piece(index):
    """
    착수음 4종.

    같은 소리가 반복되지 않도록 알의 크기(음높이)·접촉 강도·잔향을 조금씩 달리합니다.
    (작은 알은 조금 높고 짧게, 큰 알은 낮고 묵직하게)
    """
    cfg = [
        dict(f0=186.0, click=0.85, body=0.95, ring=0.26, thud=0.60, seed=101),
        dict(f0=205.0, click=1.10, body=0.86, ring=0.42, thud=0.50, seed=211),
        dict(f0=176.0, click=0.80, body=1.00, ring=0.24, thud=0.66, seed=307),
        dict(f0=214.0, click=0.95, body=0.80, ring=0.34, thud=0.46, seed=409),
    ][index % 4]
    return piece_strike(**cfg)


def efx_pick(sr=SR_EFX):
    """알을 집어 드는 가벼운 소리 — 아주 짧은 나무 마찰."""
    n = int(0.14 * sr)
    t = np.arange(n) / sr
    rng = np.random.default_rng(21)
    sig = np.zeros(n)
    for i, (f, a, dec) in enumerate([(520.0, 0.5, 0.020), (880.0, 0.28, 0.014), (1450.0, 0.14, 0.009)]):
        sig += a * np.exp(-t / dec) * np.sin(2 * math.pi * f * (1 + 0.003 * i) * t)
    sig += lowpass(rng.normal(0, 1, n) * np.exp(-t / 0.003), 2600, sr) * 0.3
    return fade(lowpass(sig, 4200, sr), sr, 0.0005, 0.05)


def efx_capture(sr=SR_EFX):
    """
    기물을 잡을 때: 알 두 개가 부딪히는 더 단단한 '짝!'.

    첫 알이 내려앉는 소리 + 24ms 뒤 잡히는 알이 튕겨 나가며 내는 높은 '깍',
    그리고 두 충격이 판을 두 번 울리는 소리를 겹칩니다.
    """
    a = piece_strike(sr=sr, dur=0.40, f0=182.0, seed=331,
                     click=1.00, body=1.00, ring=0.34, thud=0.60)
    delay = int(0.024 * sr)
    b = piece_strike(sr=sr, dur=0.30, f0=238.0, seed=332,
                     click=0.95, body=0.72, ring=0.48, thud=0.30)
    if delay + len(b) > len(a):
        a = np.concatenate([a, np.zeros(delay + len(b) - len(a))])
    a[delay:delay + len(b)] += b * 0.62
    # 알끼리 맞붙는 아주 짧은 고음 '칙'
    n = len(a)
    t = np.arange(n) / sr
    rng = np.random.default_rng(333)
    tick = bandpass(rng.normal(0, 1, n) * np.exp(-t / 0.0020), 2200, 9000, sr) * 0.30
    shift = int(0.026 * sr)
    tick[shift:] = tick[: n - shift]
    tick[:shift] = 0.0
    a = a + tick
    return fade(a, sr, 0.0004, 0.10)


def efx_check(sr=SR_EFX):
    """장군! — 징(꽈앙)과 북(둥)이 함께 울리는 묵직한 타격."""
    dur = 2.6
    n = int(dur * sr)
    t = np.arange(n) / sr
    rng = np.random.default_rng(41)
    sig = np.zeros(n)

    # 징: 비화성 배음이 길게 남는다.
    for ratio, amp, dec in [
        (1.0, 0.55, 1.15), (1.51, 0.34, 0.95), (2.13, 0.26, 0.75),
        (2.71, 0.19, 0.60), (3.44, 0.14, 0.45), (4.38, 0.10, 0.34),
        (5.62, 0.07, 0.26),
    ]:
        f = 196.0 * ratio * (1 + rng.normal(0, 0.002))
        sig += amp * np.exp(-t / dec) * np.sin(2 * math.pi * f * t + rng.uniform(0, 6.28))

    # 북: 낮은 둥 + 짧은 가죽 타격
    drum = np.zeros(n)
    for f, a, dec in ((58.0, 1.0, 0.32), (92.0, 0.55, 0.20), (146.0, 0.30, 0.12)):
        drum += a * np.exp(-t / dec) * np.sin(2 * math.pi * f * t)
    skin = bandpass(rng.normal(0, 1, n) * np.exp(-t / 0.02), 180, 1800, sr) * 0.45
    sig += drum * 0.85 + skin

    # 징의 금속 반짝임(아주 짧게)
    shimmer = highpass(rng.normal(0, 1, n) * np.exp(-t / 0.09), 3200, sr) * 0.10
    sig += shimmer

    sig = lowpass(sig, 9000, sr)
    sig = soft_clip(sig, 1.25)
    return fade(sig, sr, 0.002, 0.5)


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


def gayageum(freq, dur, sr, amp=0.5, bend=0.0, seed=0):
    """
    가야금: 맑게 튕기는 줄 소리.
    손끝으로 튕긴 직후 살짝 음이 올라갔다(농현) 자리 잡고, 줄이 길게 여운을 남긴다.
    """
    rng = np.random.default_rng(1000 + seed)
    n = max(1, int(dur * sr))
    t = np.arange(n) / sr
    sig = np.zeros(n)
    for h in range(1, 11):
        a = 1.0 / (h ** 1.05)
        dec = 1.6 / (0.75 + 0.30 * h) + dur * 0.25
        # 줄의 살짝 어긋난 배음
        f = freq * h * (1 + 0.0012 * h)
        sig += a * np.exp(-t / dec) * np.sin(2 * math.pi * f * t + rng.uniform(0, 6.28))
    # 농현(음 올렸다 내리기)
    vib_depth = 0.010 + bend
    vib = 1.0 + vib_depth * np.sin(2 * math.pi * 5.2 * t + 0.5) * np.clip(t / 0.12, 0, 1)
    sig = sig * vib
    # 튕기는 순간의 짧은 잡음
    pluck = bandpass(rng.normal(0, 1, n) * np.exp(-t / 0.006), 900, 5200, sr) * 0.22
    sig += pluck
    atk = max(1, int(0.0035 * sr))
    sig[:atk] *= np.linspace(0.0, 1.0, atk)
    rel = max(1, int(min(0.10, dur * 0.2) * sr))
    sig[-rel:] *= np.linspace(1.0, 0.0, rel)
    return amp * sig / 3.0


def daegeum(freq, dur, sr, amp=0.30, seed=0):
    """
    대금: 숨소리가 섞인 맑은 대나무 피리. 느린 취법(숨을 밀어 올림)과 깊은 요성.
    """
    rng = np.random.default_rng(2000 + seed)
    n = max(1, int(dur * sr))
    t = np.arange(n) / sr
    sig = np.zeros(n)
    for h, a in ((1, 1.0), (2, 0.34), (3, 0.16), (4, 0.07)):
        sig += a * np.sin(2 * math.pi * freq * h * t + rng.uniform(0, 6.28) * 0.2)
    # 깊은 요성(끝으로 갈수록 넓어짐)
    vib = 1.0 + (0.004 + 0.006 * np.clip(t / max(dur, 0.01), 0, 1)) * np.sin(
        2 * math.pi * 4.6 * t)
    sig = sig * vib
    # 숨소리
    breath = bandpass(rng.normal(0, 1, n), freq * 1.2, min(sr * 0.45, freq * 6 + 1800), sr)
    env = np.clip(t / 0.09, 0, 1) * np.exp(-t / max(0.25, dur * 0.9))
    sig = sig * (0.35 + 0.65 * env) + breath * 0.22 * env
    atk = max(1, int(0.06 * sr))
    sig[:atk] *= np.linspace(0.0, 1.0, atk) ** 1.3
    rel = max(1, int(min(0.22, dur * 0.35) * sr))
    sig[-rel:] *= np.linspace(1.0, 0.0, rel)
    return amp * sig / 2.2


def janggu(kind, sr, amp=0.6, seed=0):
    """장구: 궁편(북)과 채편(작은 북)의 몇 가지 장단 소리."""
    rng = np.random.default_rng(3000 + seed)
    if kind in ("gung", "deong"):
        dur = 0.55
        n = int(dur * sr)
        t = np.arange(n) / sr
        f0 = 84.0 if kind == "gung" else 104.0
        sig = np.zeros(n)
        for f, a, dec in ((f0, 1.0, 0.30), (f0 * 1.58, 0.5, 0.16), (f0 * 2.4, 0.22, 0.09)):
            sig += a * np.exp(-t / dec) * np.sin(2 * math.pi * f * t)
        skin = lowpass(rng.normal(0, 1, n) * np.exp(-t / 0.018), 1400, sr) * 0.5
        return amp * (sig * 0.9 + skin) / 2.0
    else:  # 'deok' 채편 — 단단하고 짧다
        dur = 0.16
        n = int(dur * sr)
        t = np.arange(n) / sr
        sig = np.zeros(n)
        for f, a, dec in ((430.0, 1.0, 0.045), (720.0, 0.55, 0.030), (1180.0, 0.3, 0.018)):
            sig += a * np.exp(-t / dec) * np.sin(2 * math.pi * f * t)
        sig += bandpass(rng.normal(0, 1, n) * np.exp(-t / 0.004), 800, 4000, sr) * 0.32
        return amp * sig / 2.2


class Mixer:
    def __init__(self, seconds, sr):
        self.buf = np.zeros(int(seconds * sr) + sr, dtype=np.float64)
        self.sr = sr

    def add(self, sig, at, gain=1.0):
        i = int(at * self.sr)
        if i >= len(self.buf):
            return
        j = min(len(self.buf), i + len(sig))
        self.buf[i:j] += sig[: j - i] * gain

    def trim(self, seconds):
        self.buf = self.buf[: int(seconds * self.sr)]
        return self.buf


def reverb(x, sr, wet=0.24, delay_ms=105, seed=5):
    """홀/방 안의 반사음을 몇 개 더해 공간감만 준다."""
    rng = np.random.default_rng(seed)
    out = x.copy()
    for k in range(1, 5):
        d = int(delay_ms * k / 1500 * sr * (1.0 + rng.uniform(-0.1, 0.1)) * 1.4)
        g = wet * (0.62 ** k)
        if d < len(x):
            shifted = np.zeros_like(x)
            shifted[d:] = x[: len(x) - d] * g
            out += shifted
    return out


def note(mx, nm, dur, at, instrument, amp=0.4, sr=SR_BGM, seed=0, gain=1.0):
    f = note_freq(nm)
    if instrument == "gayageum":
        sig = gayageum(f, dur, sr, amp=amp, bend=0.004, seed=seed)
    elif instrument == "daegeum":
        sig = daegeum(f, dur, sr, amp=amp, seed=seed)
    elif instrument == "geomungo":
        sig = gayageum(f * 0.5, dur, sr, amp=amp * 1.1, bend=0.002, seed=seed)
        sig = lowpass(sig, 2600, sr)
    else:
        sig = gayageum(f, dur, sr, amp=amp, seed=seed)
    mx.add(sig, at, gain)


# --------------------------------------------------- 1. 아리랑 변주 (가야금 중심)
def build_arirang(sr=SR_BGM, rounds=2):
    """경기 아리랑의 선율을 가야금으로 변주하고 대금이 받는다. 4/4, ♩=66."""
    bpm = 66.0
    beat = 60.0 / bpm
    bar = 4 * beat
    bars_per_round = 8
    total = bar * bars_per_round * rounds
    mx = Mixer(total + 1.0, sr)

    # 아리랑 (계면조 5음: G A B D E)
    # (마디, 박, 길이(박), 음)
    melody = [
        (0, 0, 1.0, "G4"), (0, 1, 1.0, "A4"), (0, 2, 2.0, "B4"),
        (1, 0, 1.0, "A4"), (1, 1, 1.0, "G4"), (1, 2, 2.0, "E4"),
        (2, 0, 1.0, "G4"), (2, 1, 1.0, "A4"), (2, 2, 2.0, "B4"),
        (3, 0, 2.0, "D5"), (3, 2, 1.0, "B4"), (3, 3, 1.0, "A4"),
        (4, 0, 1.0, "G4"), (4, 1, 1.0, "A4"), (4, 2, 2.0, "B4"),
        (5, 0, 2.0, "A4"), (5, 2, 2.0, "G4"),
        (6, 0, 1.0, "E4"), (6, 1, 1.0, "G4"), (6, 2, 2.0, "A4"),
        (7, 0, 4.0, "G4"),
    ]
    bass = ["G2", "D3", "G2", "D3", "G2", "D3", "C3", "G2"]
    for r in range(rounds):
        base = r * bars_per_round * bar
        for i, nm in enumerate(bass):
            at = base + i * bar
            note(mx, nm, bar * 1.3, at, "geomungo", 0.30, sr, seed=i * 7 + r)
            # 네 번째 박에 가야금 아르페지오
            for k, tup in enumerate(("G4", "B4", "D5")):
                note(mx, tup, beat * 1.6, at + beat * (2 + k * 0.5), "gayageum", 0.17,
                     sr, seed=k + i * 3 + r * 11)
        for (bi, beat_at, length, nm) in melody:
            at = base + bi * bar + beat_at * beat
            if r == 0:
                note(mx, nm, length * beat * 1.15, at, "daegeum", 0.30, sr, seed=bi + beat_at)
                note(mx, nm, length * beat * 1.0, at, "gayageum", 0.22, sr, seed=bi + beat_at + 5)
            else:
                # 두 번째 바퀴는 가야금이 선율을 맡고 대금이 한 옥타브 위에서 옅게
                note(mx, nm, length * beat * 1.1, at, "gayageum", 0.34, sr, seed=bi + beat_at + 9)
                note(mx, nm, length * beat * 1.2, at + beat * 0.06, "daegeum", 0.20,
                     sr, seed=bi + beat_at + 13, gain=0.9)

    # 장구 장단: 덩 - 덕 - 덕덕 | 덩 - 덕 - 덕
    for b in range(bars_per_round * rounds):
        at = b * bar
        mx.add(janggu("deong", sr), at)
        mx.add(janggu("deok", sr), at + beat * 1.0, 0.8)
        mx.add(janggu("deok", sr), at + beat * 2.0, 0.7)
        mx.add(janggu("deok", sr), at + beat * 2.5, 0.5)
        mx.add(janggu("gung", sr), at + beat * 3.0, 0.6)

    out = mx.trim(total)
    out = reverb(out, sr, wet=0.26, delay_ms=100)
    out = lowpass(out, 7800, sr)
    out = presence(out, 0.24, 1100.0, sr)
    return fade(out, sr, 0.5, 1.4)


# ------------------------------------------------ 2. 도라지타령풍 민요 (3/4)
def build_doraji(sr=SR_BGM, rounds=2):
    """도라지타령을 닮은 흥겨운 3/4 민요 선율. 대금이 앞장서고 가야금이 받는다."""
    bpm = 92.0
    beat = 60.0 / bpm
    bar = 3 * beat
    bars_per_round = 8
    total = bar * bars_per_round * rounds
    mx = Mixer(total + 1.0, sr)

    # 평조 5음(도레미솔라 = G A B D E) 기반 민요풍
    melody = [
        (0, 0, 1.0, "D5"), (0, 1, 1.0, "B4"), (0, 2, 1.0, "D5"),
        (1, 0, 2.0, "E5"), (1, 2, 1.0, "D5"),
        (2, 0, 1.0, "B4"), (2, 1, 1.0, "A4"), (2, 2, 1.0, "B4"),
        (3, 0, 3.0, "G4"),
        (4, 0, 1.0, "D5"), (4, 1, 1.0, "E5"), (4, 2, 1.0, "G5"),
        (5, 0, 2.0, "E5"), (5, 2, 1.0, "D5"),
        (6, 0, 1.0, "B4"), (6, 1, 1.0, "A4"), (6, 2, 1.0, "G4"),
        (7, 0, 3.0, "A4"),
    ]
    chords = [("G2", ["G4", "B4", "D5"]), ("D3", ["A4", "D5", "F#5"]),
              ("G2", ["G4", "B4", "D5"]), ("D3", ["A4", "B4", "D5"])]
    for r in range(rounds):
        base = r * bars_per_round * bar
        for i in range(0, bars_per_round, 2):
            bass, chord = chords[(i // 2) % 4]
            note(mx, bass, bar * 1.6, base + i * bar, "geomungo", 0.30, sr, seed=i + r)
            for k, nm in enumerate(chord):
                note(mx, nm, beat * 1.2, base + i * bar + beat * (0.5 + 0.5 * k), "gayageum",
                     0.15, sr, seed=i * 3 + k + r * 5)
        for (bi, beat_at, length, nm) in melody:
            at = base + bi * bar + beat_at * beat
            inst = "daegeum" if (r == 0 or bi % 2 == 0) else "gayageum"
            note(mx, nm, length * beat * 1.08, at, inst, 0.33, sr, seed=bi * 2 + beat_at + r)
            if inst == "daegeum":
                note(mx, nm, length * beat * 0.95, at, "gayageum", 0.16, sr,
                     seed=bi + beat_at + 3)

    # 장구: 세 박마다 덩·덕·덕, 마디 끝에 궁
    for b in range(bars_per_round * rounds):
        at = b * bar
        mx.add(janggu("deong", sr), at, 0.9)
        mx.add(janggu("deok", sr), at + beat, 0.75)
        mx.add(janggu("deok", sr), at + beat * 2, 0.6)
        if b % 2 == 1:
            mx.add(janggu("gung", sr), at + beat * 2.5, 0.45)

    out = mx.trim(total)
    out = reverb(out, sr, wet=0.22, delay_ms=90)
    out = lowpass(out, 8200, sr)
    out = presence(out, 0.26, 1200.0, sr)
    return fade(out, sr, 0.4, 1.2)


# ----------------------------------------- 3. 궁중 평조풍 (느리고 장엄한 정악)
def build_pyeongjo(sr=SR_BGM, rounds=2):
    """궁중 음악(정악) 평조풍 — 느린 대금 선율 위에 가야금과 장구가 깊게 받친다."""
    bpm = 46.0
    beat = 60.0 / bpm
    bar = 4 * beat
    bars_per_round = 6
    total = bar * bars_per_round * rounds
    mx = Mixer(total + 1.0, sr)

    # (마디, 박, 길이, 음) — 길게 끄는 평조 선율
    melody = [
        (0, 0, 2.0, "D4"), (0, 2, 2.0, "E4"),
        (1, 0, 3.0, "G4"), (1, 3, 1.0, "A4"),
        (2, 0, 2.0, "B4"), (2, 2, 2.0, "A4"),
        (3, 0, 4.0, "G4"),
        (4, 0, 2.0, "E4"), (4, 2, 2.0, "D4"),
        (5, 0, 4.0, "D4"),
    ]
    drones = ["D3", "D3", "G3", "G3", "D3", "D3"]
    for r in range(rounds):
        base = r * bars_per_round * bar
        for i, nm in enumerate(drones):
            at = base + i * bar
            note(mx, nm, bar * 1.7, at, "geomungo", 0.26, sr, seed=i + r * 3)
            note(mx, "D4" if i % 2 == 0 else "G4", bar * 1.4, at + beat * 0.5,
                 "gayageum", 0.13, sr, seed=i + r * 7)
        for (bi, beat_at, length, nm) in melody:
            at = base + bi * bar + beat_at * beat
            note(mx, nm, length * beat * 1.25, at, "daegeum", 0.34, sr,
                 seed=bi * 3 + beat_at + r * 5)
            note(mx, nm, length * beat * 1.05, at + beat * 0.04, "gayageum", 0.15, sr,
                 seed=bi + beat_at + 2)

    # 장구: 아주 느린 정악 장단
    for b in range(bars_per_round * rounds):
        at = b * bar
        mx.add(janggu("gung", sr), at, 0.7)
        mx.add(janggu("deong", sr), at + beat * 2, 0.45)
        mx.add(janggu("deok", sr), at + beat * 3, 0.35)

    out = mx.trim(total)
    out = reverb(out, sr, wet=0.32, delay_ms=130)
    out = lowpass(out, 6800, sr)
    out = presence(out, 0.20, 1000.0, sr)
    return fade(out, sr, 0.8, 1.8)


# ------------------------------------------------------ 승리 / 패배 / 초읽기
def efx_win(sr=SR_EFX):
    """승리 팡파르: 밝은 금관 화음이 올라가고 마지막에 징이 크게 울린다."""
    beat = 0.155
    total = 2.9
    n = int(total * sr)
    mx = Mixer(total + 0.2, sr)
    rng = np.random.default_rng(71)

    def brass(freq, dur, amp=0.4):
        n2 = int(dur * sr)
        t = np.arange(n2) / sr
        sig = np.zeros(n2)
        for h in range(1, 9):
            a = 1.0 / (h ** 1.35)
            sig += a * np.sin(2 * math.pi * freq * h * t + 0.2 * h)
        # 취주악기 특유의 살짝 밀어 올리는 시작
        sig *= 1.0 + 0.004 * np.sin(2 * math.pi * 5.5 * t)
        atk = max(1, int(0.035 * sr))
        env = np.ones(n2)
        env[:atk] = np.linspace(0, 1, atk) ** 0.8
        rel = max(1, int(min(0.18, dur * 0.4) * sr))
        env[-rel:] *= np.linspace(1, 0, rel)
        return amp * sig * env / 3.0

    # G장조 팡파르: G4 B4 D5 → G5 화음
    seq = [(0.00, "G4", 0.16), (0.15, "B4", 0.16), (0.30, "D5", 0.16),
           (0.45, "G5", 0.75)]
    for at, nm, d in seq:
        f = note_freq(nm)
        mx.add(brass(f, d, 0.42), at)
        mx.add(brass(f * 0.5, d, 0.16), at)
    # 마지막 화음(G5 + B5 + D6)
    for nm, amp in (("G5", 0.40), ("B5", 0.30), ("D6", 0.22)):
        mx.add(brass(note_freq(nm), 1.6, amp), 0.62)
    # 징
    n3 = int(1.9 * sr)
    t3 = np.arange(n3) / sr
    gong = np.zeros(n3)
    for ratio, amp, dec in ((1.0, 0.5, 1.2), (1.52, 0.3, 0.9), (2.2, 0.2, 0.6),
                            (3.1, 0.12, 0.42)):
        gong += amp * np.exp(-t3 / dec) * np.sin(
            2 * math.pi * 262.0 * ratio * t3 + rng.uniform(0, 6.28))
    mx.add(gong, 0.60, 0.9)
    # 반짝이는 심벌
    cym = highpass(rng.normal(0, 1, n3) * np.exp(-t3 / 0.35), 4500, sr) * 0.16
    mx.add(cym, 0.60)

    out = mx.trim(total)
    out = reverb(out, sr, wet=0.24, delay_ms=90)
    return fade(out, sr, 0.003, 0.35)


def efx_lose(sr=SR_EFX):
    """패배: 낮게 가라앉는 단조 선율(가야금·대금)과 무거운 북소리."""
    beat = 0.42
    total = 3.2
    mx = Mixer(total + 0.3, sr)
    # 내림 단조: A3 G3 F3 E3
    seq = [(0.00, "A3", 1.0), (0.42, "G3", 1.0), (0.86, "F3", 1.2), (1.34, "E3", 1.8)]
    for at, nm, d in seq:
        note(mx, nm, d * beat, at, "daegeum", 0.46, sr, seed=int(at * 100))
        note(mx, nm, d * beat * 1.3, at + 0.02, "geomungo", 0.18, sr, seed=int(at * 70))
    for at, nm in ((1.34, "A2"), (1.34, "E3")):
        note(mx, nm, 1.6, at, "geomungo", 0.16, sr, seed=9)
    mx.add(janggu("gung", sr), 0.0, 0.5)
    mx.add(janggu("gung", sr), 1.30, 0.42)

    out = mx.trim(total)
    out = reverb(out, sr, wet=0.3, delay_ms=120)
    out = lowpass(out, 5200, sr)
    return fade(out, sr, 0.01, 0.6)


def efx_tick(sr=SR_EFX):
    """초읽기: 나무 딱딱이 짧은 초침 소리."""
    n = int(0.09 * sr)
    t = np.arange(n) / sr
    rng = np.random.default_rng(51)
    sig = np.zeros(n)
    for f, a, dec in ((1500.0, 0.7, 0.012), (2400.0, 0.4, 0.008), (3100.0, 0.2, 0.005)):
        sig += a * np.exp(-t / dec) * np.sin(2 * math.pi * f * t)
    sig += bandpass(rng.normal(0, 1, n) * np.exp(-t / 0.0018), 1200, 6000, sr) * 0.3
    return fade(sig, sr, 0.0004, 0.02)


# ---------------------------------------------------------------- main
def main(out_dir, sfx_only=False):
    raw = os.path.join(out_dir, "raw")
    os.makedirs(raw, exist_ok=True)

    jobs = [
        ("piece_1", efx_piece(0), SR_EFX),
        ("piece_2", efx_piece(1), SR_EFX),
        ("piece_3", efx_piece(2), SR_EFX),
        ("piece_4", efx_piece(3), SR_EFX),
        ("piece_pick", efx_pick(), SR_EFX),
        ("piece_capture", efx_capture(), SR_EFX),
        ("check", efx_check(), SR_EFX),
        ("win", efx_win(), SR_EFX),
        ("lose", efx_lose(), SR_EFX),
        ("tick", efx_tick(), SR_EFX),
    ]
    if not sfx_only:
        jobs += [
            ("bgm_arirang", build_arirang(), SR_BGM),
            ("bgm_doraji", build_doraji(), SR_BGM),
            ("bgm_pyeongjo", build_pyeongjo(), SR_BGM),
        ]
    for name, data, sr in jobs:
        path = os.path.join(raw, name + ".wav")
        secs = write_wav(path, data, sr)
        size = os.path.getsize(path)
        peak = float(np.max(np.abs(data)))
        rms = float(np.sqrt(np.mean(np.square(data))))
        print(f"{name:14s} {secs:6.2f}s  {sr}Hz  {size/1024:8.1f}KB  peak={peak:.3f} rms={rms:.4f}  -> {path}")


if __name__ == "__main__":
    positional = [a for a in sys.argv[1:] if not a.startswith("--")]
    main(positional[0] if positional else ".", sfx_only="--sfx-only" in sys.argv)
