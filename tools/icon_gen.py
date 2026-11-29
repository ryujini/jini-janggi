#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
지니장기 앱 아이콘 생성기 — 초(楚) 진영의 진한 청록 車 팔각 장기알.

- 안드로이드 Adaptive Icon 규격(108dp 캔버스, 중앙 72dp 안전 영역)에 맞춰
  장기알을 정확히 정중앙에 놓습니다.
- 레거시 런처 아이콘과 스토어용 512×512 아이콘도 같은 그림으로 만듭니다.
- 미리보기 이미지(둥근 마스크·안전 영역 안내 포함)도 함께 만듭니다.

사용: python3 icon_gen.py <레포 app/src/main/res 폴더> <512 아이콘 출력 경로> [미리보기 출력 경로]
"""
import math
import os
import sys

from PIL import Image, ImageDraw, ImageFilter, ImageFont

FONT_CANDIDATES = [
    "/usr/share/fonts/truetype/fonts-japanese-gothic.ttf",
    "/usr/share/fonts/opentype/ipafont-gothic/ipagp.ttf",
    "/usr/share/fonts/opentype/ipafont-gothic/ipag.ttf",
    "/usr/share/fonts/truetype/nanum/NanumGothicBold.ttf",
    "/usr/share/fonts/truetype/wqy/wqy-zenhei.ttc",
]

# 초 진영 — 진한 청록/파랑
PIECE_FACE = (20, 74, 92)       # 윗면 가운데 (진한 청록)
PIECE_EDGE = (8, 30, 44)        # 윗면 가장자리 (거의 검푸름)
PIECE_WALL = (6, 22, 30)        # 옆면 두께
PIECE_WALL_TOP = (16, 52, 64)
PIECE_RIM = (214, 181, 120)     # 금빛 테
PIECE_TEXT = (246, 240, 222)    # 상아색 車

BG_TOP = (18, 44, 44)           # 어두운 원목 + 에메랄드
BG_BOTTOM = (7, 20, 19)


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


def draw_piece(size, r_ratio=0.27, with_glow=True, glyph="車"):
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
                   fill=(88, 196, 176, 46))
        glow = glow.filter(ImageFilter.GaussianBlur(S * 0.05))
        canvas.alpha_composite(glow)

    # 2) 바닥 그림자
    shadow = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    sd = ImageDraw.Draw(shadow)
    sd.ellipse([cx - r * 1.10, cy + r * 0.60, cx + r * 1.10, cy + r * 1.28],
               fill=(0, 0, 0, 160))
    shadow = shadow.filter(ImageFilter.GaussianBlur(S * 0.012))
    canvas.alpha_composite(shadow)

    # 3) 옆면(두께)
    wall = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    wd = ImageDraw.Draw(wall)
    wd.polygon(octagon_points(cx, cy, r, dy=thick), fill=PIECE_WALL + (255,))
    wd.polygon(octagon_points(cx, cy, r * 0.995, dy=thick * 0.45), fill=PIECE_WALL_TOP + (255,))
    canvas.alpha_composite(wall)

    # 4) 윗면 — 진한 청록 그라데이션
    face = radial_face(int(r * 2.06), r=r, center_color=PIECE_FACE, edge_color=PIECE_EDGE)
    canvas.alpha_composite(face, (int(cx - r * 1.03), int(cy - r * 1.03)))

    d = ImageDraw.Draw(canvas)

    # 5) 테두리 — 금빛 가는 테와 안쪽 홈
    d.polygon(octagon_points(cx, cy, r * 0.995), outline=PIECE_RIM + (255,),
              width=max(2, int(r * 0.030)))
    d.polygon(octagon_points(cx, cy, r * 0.855), outline=(230, 205, 160, 120),
              width=max(1, int(r * 0.012)))

    # 6) 윗면 결 — 아주 옅은 밝은 띠
    sheen = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    shd = ImageDraw.Draw(sheen)
    shd.polygon(octagon_points(cx, cy - r * 0.34, r * 0.72), fill=(255, 255, 245, 22))
    sheen = sheen.filter(ImageFilter.GaussianBlur(S * 0.02))
    canvas.alpha_composite(sheen)

    # 7) 한자 車 — 마스크로 그려 색을 확실히 고정한다(음각 느낌)
    font = load_font(int(r * 1.02))
    text = glyph
    bbox = d.textbbox((0, 0), text, font=font)
    tx = cx - (bbox[0] + bbox[2]) / 2.0
    ty = cy - (bbox[1] + bbox[3]) / 2.0

    loco = Image.new("L", (S, S), 0)
    ImageDraw.Draw(loco).text((tx, ty), text, font=font, fill=255)
    loco = loco.filter(ImageFilter.MaxFilter(3))  # 획을 살짝 두껍게

    # 아래로 살짝 내려간 어두운 그림자
    soft = loco.filter(ImageFilter.GaussianBlur(S * 0.005))
    shadow = Image.new("RGBA", (S, S), (0, 6, 10, 255))
    shadow.putalpha(soft.point(lambda v: int(v * 0.55)))
    canvas.alpha_composite(shadow, (0, int(r * 0.045)))

    # 상아색 글자
    face_text = Image.new("RGBA", (S, S), PIECE_TEXT + (255,))
    face_text.putalpha(loco)
    canvas.alpha_composite(face_text)

    return canvas.resize((size, size), Image.LANCZOS)


def icon_full(size, piece_ratio=0.33, rounded=0.0, bg=True):
    """런처용(레거시) 아이콘: 배경까지 포함한 정사각 PNG."""
    if bg:
        base = vertical_gradient(size, BG_TOP, BG_BOTTOM).convert("RGBA")
        # 은은한 중앙 광 + 청록 번짐
        halo = Image.new("RGBA", (size, size), (0, 0, 0, 0))
        hd = ImageDraw.Draw(halo)
        hd.ellipse([size * 0.10, size * 0.10, size * 0.90, size * 0.90],
                   fill=(64, 168, 150, 38))
        halo = halo.filter(ImageFilter.GaussianBlur(size * 0.10))
        base.alpha_composite(halo)
    else:
        base = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    piece = draw_piece(size, r_ratio=piece_ratio, with_glow=False)
    base.alpha_composite(piece)
    if rounded > 0:
        mask = Image.new("L", (size, size), 0)
        ImageDraw.Draw(mask).rounded_rectangle([0, 0, size - 1, size - 1],
                                               radius=int(size * rounded), fill=255)
        base.putalpha(mask)
    return base


def label_font(size):
    """미리보기 설명글용 한글 폰트."""
    for path in [
        "/workspace/downloads/fonts/NanumGothic.ttf",
        "/usr/share/fonts/truetype/nanum/NanumGothicBold.ttf",
        "/usr/share/fonts/truetype/wqy/wqy-zenhei.ttc",
    ]:
        if os.path.isfile(path):
            return ImageFont.truetype(path, size)
    return load_font(size)


def build_preview(store_img, fg_img, out_path):
    """보고용 미리보기: 스토어 아이콘 / 둥근 마스크 / 적응형 안전 영역."""
    W, H = 1500, 620
    board = Image.new("RGBA", (W, H), (12, 22, 20, 255))
    d = ImageDraw.Draw(board)
    for i in range(6):
        r = 460 - i * 60
        d.ellipse([-r // 2, H // 2 - r, r * 2, H // 2 + r],
                  fill=(18 + i * 3, 52 + i * 5, 48 + i * 4, 255))

    big = store_img.resize((380, 380), Image.LANCZOS)
    board.alpha_composite(big, (60, 80))
    d.text((60, 480), "스토어 512px 아이콘", font=label_font(26), fill=(243, 231, 205, 255))
    d.text((60, 516), "초(楚) 진영 진한 청록 車 팔각 장기알", font=label_font(19), fill=(157, 176, 162, 255))

    rnd = big.convert("RGBA")
    mask = Image.new("L", big.size, 0)
    ImageDraw.Draw(mask).ellipse([0, 0, big.size[0] - 1, big.size[1] - 1], fill=255)
    rnd.putalpha(mask)
    board.alpha_composite(rnd, (560, 80))
    d.text((560, 480), "둥근 런처 마스크", font=label_font(26), fill=(243, 231, 205, 255))
    d.text((560, 516), "적응형 아이콘 잘림 확인", font=label_font(19), fill=(157, 176, 162, 255))

    sz = 380
    safe = Image.new("RGBA", (sz, sz), (26, 39, 32, 255))
    safe.alpha_composite(fg_img.resize((sz, sz), Image.LANCZOS))
    sd = ImageDraw.Draw(safe)
    sd.rectangle([0, 0, sz - 1, sz - 1], outline=(217, 181, 110, 255), width=3)
    inset = int(sz * 18 / 108)
    sd.rectangle([inset, inset, sz - inset, sz - inset], outline=(111, 224, 192, 220), width=2)
    board.alpha_composite(safe, (1060, 80))
    d.text((1060, 480), "적응형 108dp", font=label_font(26), fill=(243, 231, 205, 255))
    d.text((1060, 516), "안전 영역(초록 테) 안에 알 중앙", font=label_font(19), fill=(157, 176, 162, 255))

    board.convert("RGB").save(out_path, quality=92)
    print("preview", out_path)


def main(res_dir, store_path, preview_path=None):
    # 1) Adaptive icon foreground — 108dp 캔버스, 안전 영역(72dp) 안에 알
    fg_sizes = {"mdpi": 108, "hdpi": 162, "xhdpi": 216, "xxhdpi": 324, "xxxhdpi": 432}
    for dpi, px in fg_sizes.items():
        folder = os.path.join(res_dir, f"mipmap-{dpi}")
        os.makedirs(folder, exist_ok=True)
        img = draw_piece(px, r_ratio=0.245)
        path = os.path.join(folder, "ic_launcher_foreground.png")
        img.save(path, optimize=True)
        print("foreground", path, img.size)

    # 2) 레거시 아이콘(안드로이드 8.0 미만·일부 런처)
    legacy = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}
    for dpi, px in legacy.items():
        folder = os.path.join(res_dir, f"mipmap-{dpi}")
        os.makedirs(folder, exist_ok=True)
        img = icon_full(px, piece_ratio=0.34)
        path = os.path.join(folder, "ic_launcher.png")
        img.save(path, optimize=True)
        print("legacy", path, img.size)

    # 3) 스토어용 512×512
    store = icon_full(512, piece_ratio=0.33)
    store.convert("RGB").save(store_path, optimize=True)
    print("store", store_path, store.size)

    # 4) 보고용 미리보기
    if preview_path:
        fg = draw_piece(432, r_ratio=0.245)
        build_preview(store, fg, preview_path)
        store.save(preview_path.replace(".png", "-512.png"), optimize=True)


if __name__ == "__main__":
    main(*sys.argv[1:])
