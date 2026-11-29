#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
지니장기 앱 아이콘 생성기 — 붉은 한(漢)나라 왕 팔각 장기알.

안드로이드 Adaptive Icon 규격(108dp 캔버스, 중앙 72dp 안전 영역)에 맞춰
장기알을 정중앙에 놓습니다. 스토어용 512×512 아이콘도 같은 그림으로 만듭니다.

사용: python3 icon_gen.py <레포 app/src/main/res 폴더> <512 아이콘 출력 경로>
"""
import math
import os
import sys

from PIL import Image, ImageDraw, ImageFilter, ImageFont

FONT_CANDIDATES = [
    "/usr/share/fonts/opentype/ipafont-gothic/ipagp.ttf",
    "/usr/share/fonts/opentype/ipafont-gothic/ipag.ttf",
    "/usr/share/fonts/truetype/nanum/NanumGothicBold.ttf",
]

BG_TOP = (24, 40, 31)
BG_BOTTOM = (10, 17, 13)


def load_font(size):
    for path in FONT_CANDIDATES:
        if os.path.isfile(path):
            return ImageFont.truetype(path, size)
    raise SystemExit("한자를 그릴 폰트를 찾지 못했습니다")


def octagon_points(cx, cy, r, k=0.42, dy=0.0):
    """팔각형 꼭짓점. k가 작을수록 정사각형에 가깝습니다."""
    return [
        (cx + r, cy - r * k + dy),
        (cx + r, cy + r * k + dy),
        (cx + r * k, cy + r + dy),
        (cx - r * k, cy + r + dy),
        (cx - r, cy + r * k + dy),
        (cx - r, cy - r * k + dy),
        (cx - r * k, cy - r + dy),
        (cx + r * k, cy - r + dy),
    ]


def vertical_gradient(size, top, bottom):
    img = Image.new("RGB", (1, size), top)
    px = img.load()
    for y in range(size):
        f = y / max(1, size - 1)
        px[0, y] = tuple(int(top[i] + (bottom[i] - top[i]) * f) for i in range(3))
    return img.resize((size, size))


def radial_face(size, r, center_color, edge_color, light=(-0.35, -0.4)):
    """장기알 윗면의 둥근 결. 왼쪽 위에서 빛이 든다."""
    img = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    px = img.load()
    cx = cy = size / 2.0
    lx = cx + light[0] * size
    ly = cy + light[1] * size
    maxd = math.hypot(size, size) * 0.62
    for y in range(size):
        for x in range(size):
            d = math.hypot(x - lx, y - ly) / maxd
            f = min(1.0, d) ** 1.35
            col = tuple(int(center_color[i] + (edge_color[i] - center_color[i]) * f) for i in range(3))
            px[x, y] = (col[0], col[1], col[2], 255)
    mask = Image.new("L", (size, size), 0)
    ImageDraw.Draw(mask).polygon(octagon_points(cx, cy, r), fill=255)
    img.putalpha(mask)
    return img


def draw_piece(size, r_ratio=0.27, with_glow=True):
    """투명 배경 위에 팔각 장기알을 그립니다. size는 캔버스 한 변."""
    ss = 4  # 슈퍼샘플링
    S = size * ss
    canvas = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    r = S * r_ratio
    thick = r * 0.17
    cx = S / 2.0
    cy = S / 2.0 - thick * 0.55

    # 1) 뒤쪽 확산광 — 런처 배경 위에서 알이 떠 보이게
    if with_glow:
        glow = Image.new("RGBA", (S, S), (0, 0, 0, 0))
        gd = ImageDraw.Draw(glow)
        gd.ellipse([cx - r * 1.62, cy - r * 1.62, cx + r * 1.62, cy + r * 1.62],
                   fill=(233, 196, 128, 40))
        glow = glow.filter(ImageFilter.GaussianBlur(S * 0.05))
        canvas.alpha_composite(glow)

    # 2) 바닥 그림자
    shadow = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    sd = ImageDraw.Draw(shadow)
    sd.ellipse([cx - r * 1.10, cy + r * 0.60, cx + r * 1.10, cy + r * 1.28],
               fill=(0, 0, 0, 150))
    shadow = shadow.filter(ImageFilter.GaussianBlur(S * 0.012))
    canvas.alpha_composite(shadow)

    # 3) 옆면(두께) — 아래로 살짝 내려 그린 어두운 붉은 면
    wall = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    wd = ImageDraw.Draw(wall)
    wd.polygon(octagon_points(cx, cy, r, dy=thick), fill=(96, 20, 16, 255))
    wd.polygon(octagon_points(cx, cy, r * 0.995, dy=thick * 0.45), fill=(140, 33, 26, 255))
    canvas.alpha_composite(wall)

    # 4) 윗면 — 붉은 옻칠 그라데이션
    face = radial_face(int(r * 2.06), r=r, center_color=(228, 96, 78),
                       edge_color=(132, 28, 24))
    canvas.alpha_composite(face, (int(cx - r * 1.03), int(cy - r * 1.03)))

    d = ImageDraw.Draw(canvas)

    # 5) 테두리 — 금빛 가는 테와 안쪽 홈
    d.polygon(octagon_points(cx, cy, r * 0.995), outline=(226, 190, 120, 255),
              width=max(2, int(r * 0.035)))
    d.polygon(octagon_points(cx, cy, r * 0.855), outline=(120, 22, 18, 190),
              width=max(2, int(r * 0.018)))

    # 6) 윗면 결 — 아주 옅은 밝은 띠
    sheen = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    shd = ImageDraw.Draw(sheen)
    shd.polygon(octagon_points(cx, cy - r * 0.34, r * 0.72), fill=(255, 236, 214, 26))
    sheen = sheen.filter(ImageFilter.GaussianBlur(S * 0.02))
    canvas.alpha_composite(sheen)

    # 7) 한자 漢 — 마스크로 그려 색을 확실히 고정한다(음각 느낌)
    font = load_font(int(r * 1.02))
    text = "漢"
    bbox = d.textbbox((0, 0), text, font=font)
    tx = cx - (bbox[0] + bbox[2]) / 2.0
    ty = cy - (bbox[1] + bbox[3]) / 2.0

    glyph = Image.new("L", (S, S), 0)
    ImageDraw.Draw(glyph).text((tx, ty), text, font=font, fill=255)
    glyph = glyph.filter(ImageFilter.MaxFilter(3))  # 획을 살짝 두껍게

    # 아래로 살짝 내려간 어두운 그림자
    soft = glyph.filter(ImageFilter.GaussianBlur(S * 0.006))
    shadow = Image.new("RGBA", (S, S), (54, 8, 6, 255))
    shadow.putalpha(soft.point(lambda v: int(v * 0.55)))
    canvas.alpha_composite(shadow, (0, int(r * 0.045)))

    # 상아색 글자
    face_text = Image.new("RGBA", (S, S), (250, 234, 202, 255))
    face_text.putalpha(glyph)
    canvas.alpha_composite(face_text)

    return canvas.resize((size, size), Image.LANCZOS)


def icon_full(size, piece_ratio=0.33, rounded=0.0):
    """런처용(레거시) 아이콘: 배경까지 포함한 정사각 PNG."""
    bg = vertical_gradient(size, BG_TOP, BG_BOTTOM).convert("RGBA")
    # 은은한 중앙 광
    halo = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    ImageDraw.Draw(halo).ellipse(
        [size * 0.14, size * 0.14, size * 0.86, size * 0.86],
        fill=(226, 190, 122, 34))
    halo = halo.filter(ImageFilter.GaussianBlur(size * 0.09))
    bg.alpha_composite(halo)
    piece = draw_piece(size, r_ratio=piece_ratio, with_glow=False)
    bg.alpha_composite(piece)
    if rounded > 0:
        mask = Image.new("L", (size, size), 0)
        ImageDraw.Draw(mask).rounded_rectangle([0, 0, size - 1, size - 1],
                                               radius=int(size * rounded), fill=255)
        bg.putalpha(mask)
    return bg


def main(res_dir, store_path):
    # 1) Adaptive icon foreground — 108dp 캔버스, 안전 영역(72dp) 안에 알
    fg_sizes = {"mdpi": 108, "hdpi": 162, "xhdpi": 216, "xxhdpi": 324, "xxxhdpi": 432}
    for dpi, px in fg_sizes.items():
        folder = os.path.join(res_dir, f"mipmap-{dpi}")
        os.makedirs(folder, exist_ok=True)
        img = draw_piece(px, r_ratio=0.245)
        path = os.path.join(folder, "ic_launcher_foreground.png")
        img.save(path, optimize=True)
        print("foreground", path, img.size)

    # 2) 레거시 아이콘(안드로이드 8.0 미만·일부 런처, 스토어 미리보기)
    legacy = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}
    for dpi, px in legacy.items():
        folder = os.path.join(res_dir, f"mipmap-{dpi}")
        os.makedirs(folder, exist_ok=True)
        img = icon_full(px, piece_ratio=0.34)
        path = os.path.join(folder, "ic_launcher.png")
        img.save(path, optimize=True)
        print("legacy", path, img.size)

    # 3) 스토어용 512×512
    store = icon_full(512, piece_ratio=0.32)
    store.convert("RGB").save(store_path, optimize=True)
    print("store", store_path, store.size)


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])
