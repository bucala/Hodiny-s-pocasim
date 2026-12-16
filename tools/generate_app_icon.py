#!/usr/bin/env python3
"""Vygeneruje ikonu aplikácie (adaptive icon) zo zabaleného fontu Anton.

Štýl kopíruje predvolený jednoduchý dizajn hodín: úzke tučné číslice,
hodiny biele, minúty broskyňové, tmavé teplo-sivé pozadie s prechodom.

Výstup (prepíše sa pri každom spustení):
  app/src/main/res/drawable/ic_launcher_background.xml   – prechod
  app/src/main/res/drawable/ic_launcher_foreground.xml   – číslice ako vektor
  app/src/main/res/drawable/ic_launcher_monochrome.xml   – Android 13 „themed icons“
  app/src/main/res/mipmap-anydpi-v26/ic_launcher(_round).xml
  fastlane/metadata/android/*/images/icon.png            – 512×512 do obchodov
  docs/images/app_icon.png                               – náhľad do README

Potrebuje:  pip install fonttools pillow
Spustenie:  python3 tools/generate_app_icon.py [--hours 10 --minutes 08]
"""
from __future__ import annotations

import argparse
from pathlib import Path

from fontTools.pens.svgPathPen import SVGPathPen
from fontTools.pens.transformPen import TransformPen
from fontTools.ttLib import TTFont
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / "app/src/main/res"
FONT = RES / "font/anton_regular.ttf"

# Farby = WidgetSettings.WHITE / PEACH, pozadie podľa tmavého widgetu.
WHITE = "#FFFFFAF7"
PEACH = "#FFFFAD80"
BG_TOP = "#FF5E5249"
BG_BOTTOM = "#FF3D4148"
MONO = "#FF000000"

CANVAS = 108.0          # dp, adaptive icon
SAFE_RADIUS = 32.0      # dp, bezpečná zóna je kruh s r = 33 dp; necháme rezervu
GAP_EM = 0.0            # medzera medzi hodinami a minútami (v em)


def _num(v: float) -> str:
    s = f"{v:.2f}".rstrip("0").rstrip(".")
    return "0" if s in ("", "-0") else s


def glyph_layout(font: TTFont, text: str):
    cmap = font.getBestCmap()
    hmtx = font["hmtx"]
    x = 0
    out = []
    for ch in text:
        name = cmap[ord(ch)]
        out.append((name, x))
        x += hmtx[name][0]
    return out, x


def build(hours: str, minutes: str):
    font = TTFont(FONT)
    upm = font["head"].unitsPerEm
    glyphs = font.getGlyphSet()
    os2 = font["OS/2"]
    cap = getattr(os2, "sCapHeight", 0) or int(upm * 0.72)
    # Číslice v Antone majú výšku ≈ výška verzálok.
    digit_h = cap

    h_layout, h_w = glyph_layout(font, hours)
    m_layout, m_w = glyph_layout(font, minutes)
    gap = GAP_EM * upm
    total_w = h_w + gap + m_w

    # Mierka tak, aby obdĺžnik textu ležal v bezpečnom kruhu.
    half_diag_units = ((total_w / 2) ** 2 + (digit_h / 2) ** 2) ** 0.5
    scale = SAFE_RADIUS / half_diag_units
    x0 = (CANVAS - total_w * scale) / 2
    baseline = (CANVAS + digit_h * scale) / 2

    def paths(layout, offset):
        result = []
        for name, gx in layout:
            pen = SVGPathPen(glyphs, ntos=_num)
            # y v fonte rastie nahor → preklopiť
            t = (scale, 0, 0, -scale, x0 + (offset + gx) * scale, baseline)
            glyphs[name].draw(TransformPen(pen, t))
            d = pen.getCommands()
            if d:
                result.append(d)
        return " ".join(result)

    hours_d = paths(h_layout, 0)
    minutes_d = paths(m_layout, h_w + gap)
    layout = dict(scale=scale, x0=x0, baseline=baseline, upm=upm,
                  h_layout=h_layout, m_layout=m_layout, h_w=h_w, gap=gap)
    return hours_d, minutes_d, layout


def vector(paths: list[tuple[str, str]]) -> str:
    body = "\n".join(
        f'    <path\n        android:fillColor="{color}"\n        android:pathData="{d}" />'
        for color, d in paths
    )
    return f"""<?xml version="1.0" encoding="utf-8"?>
<!-- Vygenerované: tools/generate_app_icon.py (font Anton, SIL OFL). Neupravovať ručne. -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
{body}
</vector>
"""


BACKGROUND = f"""<?xml version="1.0" encoding="utf-8"?>
<!-- Vygenerované: tools/generate_app_icon.py. Neupravovať ručne. -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:aapt="http://schemas.android.com/aapt"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <path android:pathData="M0,0h108v108h-108z">
        <aapt:attr name="android:fillColor">
            <gradient
                android:type="linear"
                android:startX="54"
                android:startY="0"
                android:endX="54"
                android:endY="108">
                <item android:offset="0" android:color="{BG_TOP}" />
                <item android:offset="1" android:color="{BG_BOTTOM}" />
            </gradient>
        </aapt:attr>
    </path>
</vector>
"""

ADAPTIVE = """<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@drawable/ic_launcher_background" />
    <foreground android:drawable="@drawable/ic_launcher_foreground" />
    <monochrome android:drawable="@drawable/ic_launcher_monochrome" />
</adaptive-icon>
"""


def argb_to_rgba(c: str):
    c = c.lstrip("#")
    a, r, g, b = (int(c[i:i + 2], 16) for i in (0, 2, 4, 6))
    return (r, g, b, a)


def render_png(size: int, layout: dict, hours: str, minutes: str, rounded: bool) -> Image.Image:
    """Rastrová verzia (obchody, README). Plné pozadie bez masky = ako Play ikona."""
    ss = 4
    px = size * ss
    k = px / CANVAS
    img = Image.new("RGBA", (px, px))
    top, bottom = argb_to_rgba(BG_TOP), argb_to_rgba(BG_BOTTOM)
    grad = ImageDraw.Draw(img)
    for y in range(px):
        t = y / (px - 1)
        grad.line([(0, y), (px, y)], fill=tuple(round(a + (b - a) * t) for a, b in zip(top, bottom)))

    # Ikona v obchode nemá orezanie adaptívnej masky → číslice zväčšíme na plochu 108 → 72 dp viditeľného.
    zoom = 108 / 72
    cx = px / 2
    font_px = layout["scale"] * layout["upm"] * k * zoom
    pil_font = ImageFont.truetype(str(FONT), round(font_px))
    draw = ImageDraw.Draw(img)

    def place(layout_list, offset, color):
        for name, gx in layout_list:
            ch = {"zero": "0", "one": "1", "two": "2", "three": "3", "four": "4", "five": "5",
                  "six": "6", "seven": "7", "eight": "8", "nine": "9"}.get(name, name)
            x = (layout["x0"] + (offset + gx) * layout["scale"]) * k
            x = cx + (x - cx) * zoom
            y = cx + (layout["baseline"] * k - cx) * zoom
            draw.text((x, y), ch, font=pil_font, fill=argb_to_rgba(color), anchor="ls")

    place(layout["h_layout"], 0, WHITE)
    place(layout["m_layout"], layout["h_w"] + layout["gap"], PEACH)

    if rounded:
        mask = Image.new("L", (px, px), 0)
        ImageDraw.Draw(mask).rounded_rectangle([0, 0, px - 1, px - 1], radius=px * 0.22, fill=255)
        img.putalpha(mask)
    return img.resize((size, size), Image.LANCZOS)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--hours", default="10")
    ap.add_argument("--minutes", default="08")
    args = ap.parse_args()

    hours_d, minutes_d, layout = build(args.hours, args.minutes)

    drawable = RES / "drawable"
    (drawable / "ic_launcher_background.xml").write_text(BACKGROUND)
    (drawable / "ic_launcher_foreground.xml").write_text(vector([(WHITE, hours_d), (PEACH, minutes_d)]))
    (drawable / "ic_launcher_monochrome.xml").write_text(vector([(MONO, hours_d + " " + minutes_d)]))

    anydpi = RES / "mipmap-anydpi-v26"
    anydpi.mkdir(exist_ok=True)
    (anydpi / "ic_launcher.xml").write_text(ADAPTIVE)
    (anydpi / "ic_launcher_round.xml").write_text(ADAPTIVE)

    store = render_png(512, layout, args.hours, args.minutes, rounded=False)
    for locale in ("sk-SK", "en-US"):
        out = ROOT / f"fastlane/metadata/android/{locale}/images"
        out.mkdir(parents=True, exist_ok=True)
        store.save(out / "icon.png", optimize=True)

    docs = ROOT / "docs/images"
    docs.mkdir(parents=True, exist_ok=True)
    render_png(256, layout, args.hours, args.minutes, rounded=True).save(docs / "app_icon.png", optimize=True)
    print(f"Ikona {args.hours}{args.minutes} vygenerovaná (mierka {layout['scale']:.4f} dp/unit).")


if __name__ == "__main__":
    main()
