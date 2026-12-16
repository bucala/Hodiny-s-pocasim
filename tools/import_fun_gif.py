#!/usr/bin/env python3
"""
Importuje GIF pre hodinové prekvapenie na widgete.

- každú snímku zloží do RGBA (Pillow rieši disposal),
- odstráni biele pozadie: iba biele/takmer biele pixely spojené s okrajom obrázka
  (biele časti postavy vo vnútri ostanú), a zjemní biely lem na hrane,
- oreže všetky snímky na spoločný obdĺžnik a zmenší na výšku --height,
- zníži počet snímok na interval --frame-ms (widget prepína snímky pevným intervalom),
- zapíše app/src/main/res/drawable-nodpi/fun_frame_NNN.png a res/values/fun_animation.xml.

Použitie z koreňa repozitára:
    python3 tools/import_fun_gif.py cesta/k/animacii.gif [--height 240] [--frame-ms 100]
"""
import argparse
from collections import deque
from pathlib import Path

from PIL import Image, ImageSequence

ROOT = Path(__file__).resolve().parent.parent
DRAWABLE = ROOT / "app/src/main/res/drawable-nodpi"
VALUES = ROOT / "app/src/main/res/values/fun_animation.xml"
WHITE = 232  # minimum každého kanála, od ktorého je pixel „biele pozadie"
FRINGE = 200  # lem: svetlé pixely pri odstránenom pozadí dostanú čiastočnú priehľadnosť


def remove_white_background(img: Image.Image) -> Image.Image:
    img = img.convert("RGBA")
    w, h = img.size
    px = img.load()

    def whiteish(x, y):
        r, g, b, a = px[x, y]
        return a > 0 and min(r, g, b) >= WHITE

    seen = bytearray(w * h)
    queue = deque()
    for x in range(w):
        for y in (0, h - 1):
            queue.append((x, y))
    for y in range(h):
        for x in (0, w - 1):
            queue.append((x, y))
    background = []
    while queue:
        x, y = queue.popleft()
        i = y * w + x
        if seen[i]:
            continue
        seen[i] = 1
        r, g, b, a = px[x, y]
        # Priehľadné pixely tiež patria pozadiu a vedú výplň ďalej.
        if a != 0 and not whiteish(x, y):
            continue
        background.append((x, y))
        for nx, ny in ((x + 1, y), (x - 1, y), (x, y + 1), (x, y - 1)):
            if 0 <= nx < w and 0 <= ny < h and not seen[ny * w + nx]:
                queue.append((nx, ny))
    for x, y in background:
        r, g, b, _ = px[x, y]
        px[x, y] = (r, g, b, 0)
    # Lem: svetlé pixely susediace s pozadím → priehľadnosť podľa jasu.
    bg = set(background)
    for x, y in background:
        for nx, ny in ((x + 1, y), (x - 1, y), (x, y + 1), (x, y - 1)):
            if 0 <= nx < w and 0 <= ny < h and (nx, ny) not in bg:
                r, g, b, a = px[nx, ny]
                lo = min(r, g, b)
                if a > 0 and lo >= FRINGE:
                    keep = (WHITE - lo) / (WHITE - FRINGE)
                    px[nx, ny] = (r, g, b, int(a * max(0.0, min(1.0, keep))))
    return img


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("gif")
    ap.add_argument("--height", type=int, default=240)
    ap.add_argument("--frame-ms", type=int, default=100)
    args = ap.parse_args()

    src = Image.open(args.gif)
    frames, durations = [], []
    for f in ImageSequence.Iterator(src):
        frames.append(remove_white_background(f.copy()))
        durations.append(f.info.get("duration", src.info.get("duration", 100)) or 100)

    box = None
    for f in frames:
        b = f.getbbox()
        if b:
            box = b if box is None else (min(box[0], b[0]), min(box[1], b[1]), max(box[2], b[2]), max(box[3], b[3]))
    frames = [f.crop(box) for f in frames]
    scale = args.height / frames[0].height
    size = (max(1, round(frames[0].width * scale)), args.height)
    frames = [f.resize(size, Image.LANCZOS) for f in frames]

    # Prevzorkovanie na pevný interval (čas cyklu ostane rovnaký).
    cycle = sum(durations)
    count = max(1, round(cycle / args.frame_ms))
    starts, t = [], 0
    for d in durations:
        starts.append(t)
        t += d
    picked = []
    for k in range(count):
        at = k * cycle / count
        idx = max(i for i, s in enumerate(starts) if s <= at)
        picked.append(frames[idx])
    frame_ms = round(cycle / count)

    DRAWABLE.mkdir(parents=True, exist_ok=True)
    for old in DRAWABLE.glob("fun_frame_*.png"):
        old.unlink()
    names = []
    for k, f in enumerate(picked):
        name = f"fun_frame_{k:03d}"
        f.save(DRAWABLE / f"{name}.png", optimize=True)
        names.append(name)

    items = "\n".join(f"        <item>@drawable/{n}</item>" for n in names)
    VALUES.write_text(
        '<?xml version="1.0" encoding="utf-8"?>\n'
        "<!-- Generované: tools/import_fun_gif.py – needitovať ručne. -->\n"
        "<resources>\n"
        f'    <integer name="fun_frame_ms">{frame_ms}</integer>\n'
        f'    <array name="fun_frames">\n{items}\n    </array>\n'
        "</resources>\n",
        encoding="utf-8",
    )
    print(f"ok: {len(names)} snímok {size[0]}×{size[1]} px, {frame_ms} ms, cyklus {cycle} ms")


if __name__ == "__main__":
    main()
