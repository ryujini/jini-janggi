#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
지니장기 v1.0.3 — 참고 사진과 같은 팔각 장기알 스프라이트 + 나무판 텍스처 생성기.

사진(attachments/2026-11-30/711-aa3688939e4a4e0bbdadd93095f756b8.jpg)을 보고
색감·비율·입체감을 맞춰 고해상도 PNG 로 그립니다. 앱은 이 PNG 를 그대로 그리므로
어떤 폰에서도 같은 모양이 나옵니다.

만들어지는 파일
  app/src/main/res/drawable-nodpi/piece_{cho|han}_{kind}.png   14장 (알)
  app/src/main/res/drawable-nodpi/board_wood.png                나무판(격자 없음)

사용: python3 piece_gen.py <레포의 app/src/main/res 폴더> [미리보기 PNG 경로]
"""
import math
import os
import random
import sys

from PIL import Image, ImageDraw, ImageFilter, ImageFont

# ---------------------------------------------------------------- 규격

SPRITE_W = 400           # 스프라이트 한 변(px). 알 지름은 이 중 SPRITE_PIECE_FRACTION
R = 140.0                # 알 반지름(px, 최종 크기 기준)
SPRITE_PIECE_FRACTION = (R * 2.0) / SPRITE_W   # = 0.70 — Kotlin 쪽 상수와 같아야 합니다
SS = 3                   # 슈퍼샘플 배수(부드러운 곡선·글자)

BOARD_W, BOARD_H = 1080, 1200

OCT_K = 0.42             # 팔각 모서리 깊이(0.5 = 정팔각형)

# 색 — 사진에서 뽑은 값
FACE_TOP = (250, 251, 252)
FACE_BOTTOM = (223, 227, 231)
BEVEL_TOP = (211, 216, 220)
BEVEL_BOTTOM = (166, 172, 178)
OUTLINE = (106, 112, 118)
WALL_TOP = (198, 202, 206)
WALL_BOTTOM = (126, 132, 138)
WALL_EDGE = (96, 101, 106)
HAN_INK = (196, 28, 22)      # 한(漢) — 진빨강
CHO_INK = (20, 46, 158)      # 초(楚) — 진파랑

FONT_CANDIDATES = [
    "/usr/share/fonts/pickle-hwp/NotoSerifCJKkr-Regular.otf",
    "/usr/share/fonts/opentype/noto/NotoSerifCJK-Regular.ttc",
    "/usr/share/fonts/truetype/noto/NotoSerifCJK-Regular.ttc",
    "/usr/share/fonts/opentype/ipafont-gothic/ipagp.ttf",
    "/usr/share/fonts/truetype/fonts-japanese-gothic.ttf",
]

PIECES = [
    ("chariot", "車"),
    ("cannon", "包"),
    ("horse", "馬"),
    ("elephant", "象"),
    ("advisor", "士"),
    ("general", None),      # 초=楚, 한=漢
    ("soldier", None),      # 초=卒, 한=兵
]


def load_font():
    for path in FONT_CANDIDATES:
        if os.path.isfile(path):
            return path
    raise SystemExit("한자를 그릴 명조 폰트를 찾지 못했습니다")


def octagon(cx, cy, r, k=OCT_K):
    """안드로이드 octagon() 과 같은 모양 — 위·아래·좌·우가 평평한 팔각형."""
    return [
        (cx + r, cy - r * k),
        (cx + r, cy + r * k),
        (cx + r * k, cy + r),
        (cx - r * k, cy + r),
        (cx - r, cy + r * k),
        (cx - r, cy - r * k),
        (cx - r * k, cy - r),
        (cx + r * k, cy - r),
    ]


def vertical_gradient(size, top, bottom):
    w, h = size
    img = Image.new("RGB", (1, h))
    px = img.load()
    for y in range(h):
        t = y / max(1, h - 1)
        px[0, y] = tuple(int(top[i] + (bottom[i] - top[i]) * t) for i in range(3))
    return img.resize((w, h), Image.BILINEAR)


def fill_polygon_gradient(base, points, top, bottom, mask=None):
    """points 안쪽만 세로 그라데이션으로 채웁니다."""
    w, h = base.size
    grad = vertical_gradient((w, h), top, bottom)
    layer = Image.new("L", (w, h), 0)
    ImageDraw.Draw(layer).polygon(points, fill=255)
    if mask is not None:
        layer = Image.composite(layer, Image.new("L", (w, h), 0), mask)
    base.paste(grad, (0, 0), layer)


def stroke_polygon(base, points, color, width, alpha=255):
    layer = Image.new("RGBA", base.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    d.line(points + [points[0]], fill=color + (alpha,), width=int(round(width)), joint="curve")
    base.alpha_composite(layer)


def font_for_ink(path, text, target_w, stroke):
    """글자 잉크 상자가 target_w 가 되도록 폰트 크기를 맞춥니다."""
    probe = ImageDraw.Draw(Image.new("L", (8, 8)))
    lo, hi = 4, int(target_w * 3)
    best = None
    for _ in range(28):
        mid = (lo + hi) // 2
        font = ImageFont.truetype(path, mid)
        box = probe.textbbox((0, 0), text, font=font, stroke_width=stroke)
        w = box[2] - box[0]
        if w < target_w:
            lo = mid
            best = (font, box)
        else:
            hi = mid
        if hi - lo <= 1:
            break
    font = ImageFont.truetype(path, lo)
    box = probe.textbbox((0, 0), text, font=font, stroke_width=stroke)
    return font, box


def draw_piece(side, kind, hanja, font_path):
    """알 하나를 SPRITE_W 크기 RGBA 로 그립니다."""
    S = SPRITE_W * SS
    r = R * SS
    canvas = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    cx = cy = S / 2.0

    thick = r * 0.105     # 알 두께(옆면)

    # 1) 바닥 그림자 — 아래·오른쪽으로 살짝 번진 부드러운 그림자
    shadow = Image.new("L", (S, S), 0)
    sd = ImageDraw.Draw(shadow)
    sw, sh = r * 2.10, r * 0.62
    sd.ellipse(
        [cx - sw / 2 + r * 0.05, cy + thick + r * 0.34 - sh / 2,
         cx + sw / 2 + r * 0.05, cy + thick + r * 0.34 + sh / 2],
        fill=96,
    )
    shadow = shadow.filter(ImageFilter.GaussianBlur(r * 0.11))
    canvas.paste(Image.new("RGBA", (S, S), (62, 48, 30, 255)), (0, 0), shadow)

    # 2) 옆면(두께) — 아래로 내려 그린 회색 단면
    body = octagon(cx, cy + thick, r)
    fill_polygon_gradient(canvas, body, WALL_TOP, WALL_BOTTOM)
    stroke_polygon(canvas, body, WALL_EDGE, r * 0.016, alpha=190)

    # 3) 윗면 테두리(베벨) — 위는 밝고 아래는 어두운 회색 테
    top = octagon(cx, cy, r)
    fill_polygon_gradient(canvas, top, BEVEL_TOP, BEVEL_BOTTOM)

    # 4) 안쪽 면 — 거의 흰 상아색
    face = octagon(cx, cy, r * 0.845)
    face_layer = Image.new("L", (S, S), 0)
    ImageDraw.Draw(face_layer).polygon(face, fill=255)
    fill_polygon_gradient(canvas, face, FACE_TOP, FACE_BOTTOM)

    # 면과 베벨 사이의 얕은 골
    stroke_polygon(canvas, octagon(cx, cy, r * 0.845), (150, 156, 162), r * 0.018, alpha=120)

    # 윗면 왼쪽 위 하이라이트
    hi = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    hd = ImageDraw.Draw(hi)
    hd.polygon(octagon(cx - r * 0.02, cy - r * 0.02, r * 0.80), fill=(255, 255, 255, 26))
    hi = hi.filter(ImageFilter.GaussianBlur(r * 0.05))
    canvas.alpha_composite(hi)

    # 5) 바깥 테두리선
    stroke_polygon(canvas, top, OUTLINE, r * 0.017, alpha=225)

    # 6) 한자 — 명조 굵은 글씨로 알 안을 꽉 채웁니다
    ink = HAN_INK if side == "han" else CHO_INK
    stroke = max(1, int(round(r * 0.028)))
    font, box = font_for_ink(font_path, hanja, target_w=r * 1.24, stroke=stroke)
    bw, bh = box[2] - box[0], box[3] - box[1]
    if bh > r * 1.30:                      # 세로로 긴 글자는 높이에 맞춰 줄입니다
        font, box = font_for_ink(font_path, hanja, target_w=r * 1.24 * (r * 1.30 / bh), stroke=stroke)
        bw, bh = box[2] - box[0], box[3] - box[1]

    tx = cx - (box[0] + box[2]) / 2.0
    ty = cy - (box[1] + box[3]) / 2.0
    # 글자 아래 얕은 그림자로 도톰하게
    sh_layer = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    ImageDraw.Draw(sh_layer).text(
        (tx, ty + r * 0.022), hanja, font=font, fill=(60, 40, 30, 70),
        stroke_width=stroke, stroke_fill=(60, 40, 30, 70),
    )
    canvas.alpha_composite(sh_layer.filter(ImageFilter.GaussianBlur(r * 0.012)))
    ImageDraw.Draw(canvas).text(
        (tx, ty), hanja, font=font, fill=ink + (255,),
        stroke_width=stroke, stroke_fill=ink + (255,),
    )

    return canvas.resize((SPRITE_W, SPRITE_W), Image.LANCZOS)


def draw_wood(seed=20261130):
    """따뜻한 황금빛 원목 — 세로 나뭇결. 격자선은 앱이 그립니다."""
    rnd = random.Random(seed)
    W, H = BOARD_W, BOARD_H
    base = Image.new("RGB", (W, H), (219, 187, 106))

    # 위아래로 아주 완만한 밝기 변화
    grad = Image.new("L", (1, H))
    gpx = grad.load()
    for y in range(H):
        t = y / (H - 1)
        gpx[0, y] = int(255 * (1.0 - 0.18 * abs(t - 0.45)))
    grad = grad.resize((W, H), Image.BILINEAR)
    warm = Image.new("RGB", (W, H), (232, 201, 120))
    base = Image.composite(warm, base, grad.point(lambda v: int(v * 0.45)))

    # 넓은 결 띠 — 세로로 길게
    bands = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    bd = ImageDraw.Draw(bands)
    x = -int(rnd.random() * 80)
    while x < W:
        w = rnd.randint(18, 130)
        light = rnd.random() < 0.5
        color = (246, 221, 152, 112) if light else (178, 141, 58, 86)
        bd.rectangle([x, 0, x + w, H], fill=color)
        x += w + rnd.randint(4, 60)
    bands = bands.filter(ImageFilter.GaussianBlur(4))
    base = Image.alpha_composite(base.convert("RGBA"), bands)

    # 가는 세로 결선
    lines = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    ld = ImageDraw.Draw(lines)
    for _ in range(470):
        sx = rnd.uniform(-20, W + 20)
        amp = rnd.uniform(1.0, 6.0)
        phase = rnd.uniform(0, math.tau)
        freq = rnd.uniform(0.6, 2.4)
        width = rnd.choice([1, 1, 1, 2, 2, 3])
        dark = rnd.random() < 0.6
        color = (138, 100, 34) if dark else (248, 226, 166)
        alpha = rnd.randint(26, 78) if dark else rnd.randint(22, 62)
        pts = []
        for y in range(0, H + 8, 6):
            pts.append((sx + math.sin(phase + y / H * math.tau * freq) * amp, y))
        ld.line(pts, fill=color + (alpha,), width=width, joint="curve")
    lines = lines.filter(ImageFilter.GaussianBlur(1.1))
    base = Image.alpha_composite(base, lines)

    # 아주 미세한 결 얼룩
    noise = Image.effect_noise((W, H), 9).convert("L")
    noise_rgba = Image.merge("RGBA", (noise, noise, noise, noise.point(lambda v: 16)))
    base = Image.alpha_composite(base, noise_rgba)

    # 가장자리 — 판 테두리 쪽이 살짝 가라앉고, 맨 끝은 어둡게
    edge = Image.new("L", (W, H), 0)
    ed = ImageDraw.Draw(edge)
    m = 26
    ed.rectangle([0, 0, W, H], fill=90)
    ed.rectangle([m, m, W - m, H - m], fill=0)
    edge = edge.filter(ImageFilter.GaussianBlur(22))
    base = Image.composite(Image.new("RGBA", (W, H), (74, 52, 22, 255)), base, edge)
    rim = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    ImageDraw.Draw(rim).rectangle([0, 0, W - 1, H - 1], outline=(46, 30, 12, 235), width=5)
    base = Image.alpha_composite(base, rim)

    return base.convert("RGB")


def main():
    if len(sys.argv) < 2:
        raise SystemExit(__doc__)
    res_dir = sys.argv[1]
    preview = sys.argv[2] if len(sys.argv) > 2 else None
    out_dir = os.path.join(res_dir, "drawable-nodpi")
    os.makedirs(out_dir, exist_ok=True)
    font_path = load_font()

    made = []
    for side in ("cho", "han"):
        for kind, hanja in PIECES:
            if kind == "general":
                text = "楚" if side == "cho" else "漢"
            elif kind == "soldier":
                text = "卒" if side == "cho" else "兵"
            else:
                text = hanja
            img = draw_piece(side, kind, text, font_path)
            path = os.path.join(out_dir, f"piece_{side}_{kind}.png")
            img.save(path, optimize=True)
            made.append((path, text, img))

    wood = draw_wood()
    wood_path = os.path.join(out_dir, "board_wood.png")
    wood.save(wood_path, optimize=True)

    print(f"스프라이트 {len(made)}장 + 나무판 1장 → {out_dir}")
    for path, text, _ in made:
        print("  ", os.path.basename(path), text, os.path.getsize(path), "bytes")

    if preview:
        sheet = Image.new("RGB", (BOARD_W, BOARD_H), (236, 232, 224))
        sheet.paste(wood, (0, 0))
        cols = 7
        for i, (path, text, img) in enumerate(made):
            side = "cho" if i < 7 else "han"
            kind = PIECES[i % 7][0]
            scale = 1.05 if kind == "general" else 0.98
            size = int(R * 2 / SPRITE_PIECE_FRACTION * 0.62 * scale)
            small = img.resize((size, size), Image.LANCZOS)
            cxp = 40 + (i % cols) * 140
            cyp = 80 + (i // cols) * 200
            sheet.paste(small, (cxp, cyp), small)
        sheet.save(preview)
        print("미리보기 →", preview)


if __name__ == "__main__":
    main()
