#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
지니장기 배경음악 내려받기 — 저작권 없는(퍼블릭 도메인) 실제 클래식 연주 녹음.

합성음 대신 Wikimedia Commons 에 올라온 **퍼블릭 도메인** 연주를 받아,
1~2분으로 잘라 페이드 인/아웃하고 음량을 정규화한 뒤 Ogg Vorbis 로 압축해
app/src/main/res/raw 에 넣습니다(곡당 1MB 안팎).

원본과 라이선스(모두 Wikimedia Commons 에서 License: Public domain 으로 표시):

1) 에릭 사티 — 짐노페디 1번 (Gymnopédies, la 1ère. lent et douloureux)
   연주 Robin Alciatore (2008, Musopen)
   https://commons.wikimedia.org/wiki/File:Erik_Satie_-_gymnopedies_-_la_1_ere._lent_et_douloureux.ogg
   License: Public domain

2) 클로드 드뷔시 — 달빛 (Clair de lune, Suite bergamasque)
   연주 Laurens Goedhart (2011)
   https://commons.wikimedia.org/wiki/File:Clair_de_lune_(Claude_Debussy)_Suite_bergamasque.ogg
   License: Public domain

3) 요한 제바스티안 바흐 — G선상의 아리아 (관현악 모음곡 3번 중 Air)
   연주 United States Air Force Band, Air Force Strings (2000)
   https://commons.wikimedia.org/wiki/File:Air_-_Air_Force_Strings_-_United_States_Air_Force_Band.mp3
   License: Public domain (미국 정부 저작물)

사용: python3 tools/fetch_bgm.py [출력폴더]     (기본값: app/src/main/res/raw)
필요: imageio-ffmpeg (ffmpeg 실행 파일을 제공) — pip install imageio-ffmpeg
"""
import os
import subprocess
import sys
import urllib.request

UA = "JiniJanggiApp/1.0 (+https://github.com/ryujini/jini-janggi)"

# (결과 파일, 원본 URL, 시작(초), 길이(초))
TRACKS = [
    (
        "bgm_gymnopedie.ogg",
        "https://upload.wikimedia.org/wikipedia/commons/9/90/"
        "Erik_Satie_-_gymnopedies_-_la_1_ere._lent_et_douloureux.ogg",
        0, 115,
    ),
    (
        "bgm_clair_de_lune.ogg",
        "https://upload.wikimedia.org/wikipedia/commons/b/be/"
        "Clair_de_lune_%28Claude_Debussy%29_Suite_bergamasque.ogg",
        20, 110,
    ),
    (
        "bgm_bach_air.ogg",
        "https://upload.wikimedia.org/wikipedia/commons/e/ec/"
        "Air_-_Air_Force_Strings_-_United_States_Air_Force_Band.mp3",
        0, 110,
    ),
]


def ffmpeg_exe():
    try:
        import imageio_ffmpeg
        return imageio_ffmpeg.get_ffmpeg_exe()
    except Exception:
        return "ffmpeg"


def download(url, path):
    req = urllib.request.Request(url, headers={"User-Agent": UA})
    with urllib.request.urlopen(req, timeout=180) as r, open(path, "wb") as f:
        f.write(r.read())


def main(out_dir):
    os.makedirs(out_dir, exist_ok=True)
    cache = os.path.join(out_dir, "_bgm_source")
    os.makedirs(cache, exist_ok=True)
    ff = ffmpeg_exe()

    for name, url, start, dur in TRACKS:
        src = os.path.join(cache, os.path.basename(url.split("?")[0]))
        if not os.path.exists(src):
            print("내려받는 중:", url)
            download(url, src)
        dst = os.path.join(out_dir, name)
        fade_out_at = max(1.0, dur - 2.0)
        af = (
            f"afade=t=in:st=0:d=1.5,"
            f"afade=t=out:st={fade_out_at:.1f}:d=2,"
            "loudnorm=I=-17:TP=-1.5:LRA=11"
        )
        cmd = [
            ff, "-hide_banner", "-loglevel", "error", "-y",
            "-i", src, "-ss", str(start), "-t", str(dur),
            "-af", af, "-c:a", "libvorbis", "-q:a", "2",
            "-ar", "44100", "-ac", "2", dst,
        ]
        subprocess.run(cmd, check=True)
        print(f"{name:24s} {os.path.getsize(dst)/1024:8.1f}KB")


if __name__ == "__main__":
    main(sys.argv[1] if len(sys.argv) > 1 else "app/src/main/res/raw")
