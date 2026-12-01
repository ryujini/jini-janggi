#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
지니장기 v1.0.9 — 크리스마스 캐럴 생성기.

크리스마스 이브·크리스마스(12/24~25)에 배경음악 대신 흐르는 캐럴을 만듭니다.
곡은 퍼블릭 도메인(저작권 만료)인 *Jingle Bells* 와 *We Wish You a Merry Christmas* 를
오르골·벨·따뜻한 패드로 직접 합성한 것입니다(외부 음원을 쓰지 않습니다).

만들어지는 파일
  app/src/main/res/raw/christmas_carol.wav

사용: python3 tools/christmas_carol_gen.py [출력 wav 경로]
"""
import math
import os
import sys

import numpy as np

SR = 22050          # 표본율 — 작게 유지해 APK 를 가볍게
BPM = 148
BEAT = 60.0 / BPM   # 한 박(4분음표) 길이(초)

# 음이름 → 주파수(12평균율, A4=440)
NOTE_BASE = {"C": 0, "C#": 1, "D": 2, "D#": 3, "E": 4, "F": 5,
             "F#": 6, "G": 7, "G#": 8, "A": 9, "A#": 10, "B": 11}


def freq(name):
    if name == "-":
        return 0.0
    degree = NOTE_BASE[name[:-1]]
    octave = int(name[-1])
    midi = 12 * (octave + 1) + degree
    return 440.0 * (2.0 ** ((midi - 69) / 12.0))


# ---------------------------------------------------------------- 악기

def bell(f, dur, amp=1.0):
    """오르골·벨 — 배음이 서로 다른 속도로 사라지는 맑은 소리."""
    n = int(dur * SR)
    if n <= 0 or f <= 0:
        return np.zeros(max(n, 0))
    t = np.arange(n) / SR
    out = np.zeros(n)
    partials = [(1.0, 1.00, 1.0), (2.0, 0.42, 1.6), (3.01, 0.22, 2.3),
                (4.17, 0.13, 3.1), (5.43, 0.07, 3.9), (6.79, 0.04, 4.7)]
    for mult, level, decay in partials:
        out += level * np.sin(2 * math.pi * f * mult * t) * np.exp(-t * decay)
    # 살짝 흔들리는 맛(비브라토 아님, 아주 미세한 코러스)
    out += 0.18 * np.sin(2 * math.pi * f * 1.002 * t) * np.exp(-t * 1.1)
    attack = int(0.006 * SR)
    if attack > 0:
        out[:attack] *= np.linspace(0.0, 1.0, attack)
    tail = min(n, int(0.05 * SR))
    if tail > 0:
        out[-tail:] *= np.linspace(1.0, 0.0, tail)
    return amp * out


def pad(f, dur, amp=1.0):
    """따뜻한 패드 — 부드럽게 열렸다가 사라지는 저음."""
    n = int(dur * SR)
    if n <= 0 or f <= 0:
        return np.zeros(max(n, 0))
    t = np.arange(n) / SR
    env = np.minimum(t / 0.10, 1.0) * np.minimum((dur - t) / 0.30, 1.0).clip(0, 1)
    tone = (np.sin(2 * math.pi * f * t) +
            0.45 * np.sin(2 * math.pi * f * 2 * t) +
            0.18 * np.sin(2 * math.pi * f * 3 * t))
    return amp * tone * env


def sleigh_bell(dur=0.16, amp=0.5):
    """썰매 방울 — 짧게 흩어지는 맑은 소리."""
    n = int(dur * SR)
    t = np.arange(n) / SR
    rnd = np.random.RandomState(7)
    noise = rnd.randn(n) * np.exp(-t * 26)
    shimmer = sum(
        np.sin(2 * math.pi * f * t) * np.exp(-t * 18)
        for f in (3150, 4210, 5380, 6620)
    ) / 4.0
    return amp * (0.55 * noise + 0.75 * shimmer)


# ---------------------------------------------------------------- 곡

# (음이름, 박 수) — '-' 는 쉼
JINGLE = [
    ("E4", 1), ("E4", 1), ("E4", 1), ("-", 1),
    ("E4", 1), ("E4", 1), ("E4", 1), ("-", 1),
    ("E4", 1), ("G4", 1), ("C4", 1), ("D4", 1), ("E4", 3), ("-", 1),
    ("F4", 1), ("F4", 1), ("F4", 1), ("F4", 1),
    ("F4", 1), ("E4", 1), ("E4", 1), ("E4", 1),
    ("E4", 1), ("D4", 1), ("D4", 1), ("E4", 1), ("D4", 3), ("G4", 2),
    ("E4", 1), ("E4", 1), ("E4", 1), ("-", 1),
    ("E4", 1), ("E4", 1), ("E4", 1), ("-", 1),
    ("E4", 1), ("G4", 1), ("C4", 1), ("D4", 1), ("E4", 3), ("-", 1),
    ("F4", 1), ("F4", 1), ("F4", 1), ("F4", 1),
    ("F4", 1), ("E4", 1), ("E4", 1), ("E4", 1),
    ("G4", 1), ("G4", 1), ("F4", 1), ("D4", 1), ("C4", 4),
]

WISH = [
    ("D4", 1), ("G4", 1), ("G4", 1), ("A4", 1), ("G4", 1), ("F#4", 1), ("E4", 2),
    ("E4", 1), ("A4", 1), ("A4", 1), ("B4", 1), ("A4", 1), ("G4", 1), ("F#4", 2),
    ("D4", 1), ("B4", 1), ("B4", 1), ("C5", 1), ("B4", 1), ("A4", 1), ("G4", 2),
    ("E4", 1), ("A4", 1), ("F#4", 1), ("G4", 1), ("A4", 1), ("B4", 1), ("A4", 1), ("G4", 1),
    ("E4", 1), ("A4", 1), ("F#4", 1), ("G4", 1), ("A4", 1), ("B4", 1), ("C5", 2),
    ("D5", 1), ("B4", 1), ("B4", 1), ("C5", 1), ("B4", 1), ("A4", 1), ("G4", 2),
    ("E4", 1), ("A4", 1), ("F#4", 1), ("G4", 1), ("A4", 1), ("B4", 1), ("G4", 2),
    ("G4", 1), ("F#4", 1), ("E4", 1), ("D4", 1), ("G4", 4),
]

# 마디마다의 화음(낮은 패드) — 두 곡 모두 듣기 좋은 진행으로
CHORDS_JINGLE = ["C3", "C3", "C3", "C3", "F3", "F3", "G3", "C3",
                 "C3", "C3", "C3", "C3", "F3", "F3", "G3", "C3"]
CHORDS_WISH = ["G2", "D3", "G2", "D3", "G2", "C3", "D3", "G2"]


def render(melody, chords):
    total_beats = sum(b for _, b in melody)
    total = int(total_beats * BEAT * SR) + SR * 3
    mix = np.zeros(total)
    pos = 0.0
    beat_index = 0
    for name, beats in melody:
        start = int(pos * BEAT * SR)
        dur = beats * BEAT
        f = freq(name)
        if f > 0:
            tone = bell(f, dur + 0.55, amp=0.50)
            end = min(total, start + len(tone))
            mix[start:end] += tone[:end - start]
            # 한 옥타브 위의 아주 옅은 배음 — 오르골 느낌
            high = bell(f * 2, dur + 0.35, amp=0.14)
            end2 = min(total, start + len(high))
            mix[start:end2] += high[:end2 - start]
            # 썰매 방울 — 박마다 살짝
            sb = sleigh_bell(amp=0.17)
            end3 = min(total, start + len(sb))
            mix[start:end3] += sb[:end3 - start]
        pos += beats
        beat_index += beats

    # 패드 화음 — 마디(4박)마다 하나
    bars = int(math.ceil(total_beats / 4.0))
    for b in range(bars):
        name = chords[b % len(chords)]
        start = int(b * 4 * BEAT * SR)
        dur = 4 * BEAT
        f = freq(name)
        if f <= 0:
            continue
        tone = pad(f, dur + 0.2, amp=0.16) + pad(f * 2, dur + 0.2, amp=0.05)
        end = min(total, start + len(tone))
        mix[start:end] += tone[:end - start]
    return mix


def reverb(x, amount=0.24):
    """아주 간단한 방 울림 — 지수적으로 사라지는 잡음 임펄스와 FFT 합성곱."""
    rnd = np.random.RandomState(11)
    ir_len = int(0.9 * SR)
    t = np.arange(ir_len) / SR
    ir = rnd.randn(ir_len) * np.exp(-t * 4.2)
    ir[: int(0.012 * SR)] *= np.linspace(0, 1, int(0.012 * SR))
    ir /= np.sqrt(np.sum(ir ** 2)) + 1e-9
    n = len(x) + ir_len - 1
    size = 1 << (n - 1).bit_length()
    wet = np.fft.irfft(np.fft.rfft(x, size) * np.fft.rfft(ir, size))[: len(x)]
    return (1.0 - amount) * x + amount * wet * 6.0


def main():
    out = sys.argv[1] if len(sys.argv) > 1 else \
        os.path.join("app", "src", "main", "res", "raw", "christmas_carol.wav")

    a = render(JINGLE, CHORDS_JINGLE)
    b = render(WISH, CHORDS_WISH)
    # 두 곡 사이 짧은 숨
    gap = np.zeros(int(0.5 * SR))
    song = np.concatenate([a, gap, b, gap * 0.6])

    song = reverb(song)
    # 부드러운 저역 정리(한 번 미분 계열 필터) + 살짝 따뜻하게
    song = np.convolve(song, np.array([0.62, 0.38]), mode="same")

    # 끝을 부드럽게 (이어 듣기 좋게 0.8초 페이드)
    fade = int(0.8 * SR)
    song[-fade:] *= np.linspace(1.0, 0.0, fade)
    song[: int(0.02 * SR)] *= np.linspace(0.0, 1.0, int(0.02 * SR))

    peak = np.max(np.abs(song)) + 1e-9
    song = song / peak * 0.88
    pcm = (song * 32767.0).astype("<i2")

    os.makedirs(os.path.dirname(out), exist_ok=True)
    import wave
    with wave.open(out, "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes(pcm.tobytes())

    print(f"캐럴 → {out}  {len(pcm) / SR:.1f}초  {os.path.getsize(out) / 1024:.0f}KB")


if __name__ == "__main__":
    main()
