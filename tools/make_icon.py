"""Draws the Chalkbites launcher icon once, then writes it as an SVG preview and as Android vector drawables.

Adaptive icon canvas: 108 x 108, with the safe zone a 66-unit circle in the middle.
"""
import math
import random
import sys

BOARD = "#233D31"
CHALK = "#F2EFE6"
CX, CY, R = 54.0, 55.0, 27.5
rnd = random.Random(5)

shapes = []  # (d, fill, stroke, stroke_width, opacity)


def add(d, fill=None, stroke=None, sw=0.0, op=1.0):
    shapes.append((d, fill, stroke, sw, op))


def wobbly_ring(cx, cy, r, wob, n=40, seed=0):
    g = random.Random(seed)
    pts = []
    for i in range(n):
        a = 2 * math.pi * i / n
        rr = r + g.uniform(-wob, wob)
        pts.append((cx + rr * math.cos(a), cy + rr * math.sin(a)))
    d = f"M{pts[0][0]:.2f},{pts[0][1]:.2f}"
    for i in range(1, n + 1):
        p0 = pts[i % n]
        p1 = pts[(i + 1) % n]
        mx, my = (p0[0] + p1[0]) / 2, (p0[1] + p1[1]) / 2
        d += f" Q{p0[0]:.2f},{p0[1]:.2f} {mx:.2f},{my:.2f}"
    return d + "Z"


def circle(cx, cy, r):
    return f"M{cx - r:.2f},{cy:.2f}a{r:.2f},{r:.2f} 0 1,0 {2 * r:.2f},0a{r:.2f},{r:.2f} 0 1,0 {-2 * r:.2f},0Z"


def ellipse(cx, cy, rx, ry):
    return f"M{cx - rx:.2f},{cy:.2f}a{rx:.2f},{ry:.2f} 0 1,0 {2 * rx:.2f},0a{rx:.2f},{ry:.2f} 0 1,0 {-2 * rx:.2f},0Z"


# --- bowl contents (drawn first, the bite cuts through everything) ---
# broth hatching
BR = R - 4.5  # keep the hatching inside the inner rim
for k in range(-5, 6):
    t = k * 3.7
    h = math.sqrt(max(BR * BR - t * t, 0))
    nx, ny = t / math.sqrt(2), t / math.sqrt(2)
    ux, uy = 1 / math.sqrt(2), -1 / math.sqrt(2)
    x1, y1 = CX + nx - h * ux, CY + ny - h * uy
    x2, y2 = CX + nx + h * ux, CY + ny + h * uy
    add(f"M{x1:.2f},{y1:.2f}L{x2:.2f},{y2:.2f}", stroke="#C99A5E", sw=1.1, op=0.5)
# noodles: wavy cream lines
for j, yy in enumerate([CY - 4, CY + 1, CY + 6]):
    d = f"M{CX - 15:.1f},{yy:.1f}"
    x = CX - 15
    for s in range(6):
        nx = x + 5.2
        d += f" q2.6,{-2.2 if s % 2 == 0 else 2.2} 5.2,0"
        x = nx
    add(d, stroke="#F6EAD0", sw=2.0)
# greens
add("M37,46 q6,-8 13,-2 q-6,8 -13,2Z", fill="#5FA046", stroke="#7CC36A", sw=1.2)
add("M35,53 q2,-8 10,-7 q-1,8 -10,7Z", fill="#3E7D32", stroke="#7CC36A", sw=1.2)
# beef slice
add("M56,66 q8,-5 15,1 q-4,5 -15,-1Z", fill="#8A5038", stroke="#E6A08A", sw=1.2)
# egg
add(ellipse(45, 65, 8, 6.6), fill=CHALK, stroke="#FFFFFF", sw=0.8)
add(circle(46, 65, 3.2), fill="#FFD34D", stroke="#F2B320", sw=0.9)
# scallion dots
for (x, y) in [(52, 48), (60, 52), (40, 60), (64, 60)]:
    add(f"M{x},{y}l0.8,0.8", stroke="#9FE07A", sw=1.6)

# --- the bowl: two wobbly chalk rings ---
add(wobbly_ring(CX, CY, R, 0.6, seed=1), stroke=CHALK, sw=2.6)
add(wobbly_ring(CX, CY, R - 4, 0.5, seed=2), stroke=CHALK, sw=1.1, op=0.7)

# --- the bite, top right: board-colored scallops cut through, then a chalk edge ---
bite = [(-64, 6.8), (-43, 7.4), (-22, 6.6)]
centers = []
for ang, br in bite:
    a = math.radians(ang)
    bx, by = CX + (R + 2.5) * math.cos(a), CY + (R + 2.5) * math.sin(a)
    centers.append((bx, by, br))
    add(circle(bx, by, br), fill=BOARD)
# The visible bite edge: points on each scallop that are inside the bowl and not inside a neighbouring scallop.
for i, (bx, by, br) in enumerate(centers):
    run = []
    for k in range(121):
        a = 2 * math.pi * k / 120
        x, y = bx + br * math.cos(a), by + br * math.sin(a)
        inside_bowl = math.hypot(x - CX, y - CY) < R + 0.3
        in_other = any(math.hypot(x - ox, y - oy) < orr - 0.05 for j, (ox, oy, orr) in enumerate(centers) if j != i)
        if inside_bowl and not in_other:
            run.append((x, y))
        elif run:
            if len(run) > 2:
                add("M" + " L".join(f"{px:.2f},{py:.2f}" for px, py in run), stroke=CHALK, sw=1.9)
            run = []
    if len(run) > 2:
        add("M" + " L".join(f"{px:.2f},{py:.2f}" for px, py in run), stroke=CHALK, sw=1.9)

# --- chalk grain: tiny board-colored specks over the drawing ---
grain = []
for _ in range(300):
    a = rnd.uniform(0, 2 * math.pi)
    rr = math.sqrt(rnd.random()) * (R + 3)
    grain.append(circle(CX + rr * math.cos(a), CY + rr * math.sin(a), rnd.uniform(0.18, 0.34)))
GRAIN = "".join(grain)


def svg(size=432, with_bg=True, grainy=True, mask_circle=True):
    out = [f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 108 108" width="{size}" height="{size}">']
    if mask_circle:
        out.append('<clipPath id="c"><circle cx="54" cy="54" r="54"/></clipPath><g clip-path="url(#c)">')
    if with_bg:
        out.append(f'<rect width="108" height="108" fill="{BOARD}"/>')
    for d, fill, stroke, sw, op in shapes:
        attrs = f'fill="{fill or "none"}"'
        if stroke:
            attrs += f' stroke="{stroke}" stroke-width="{sw}" stroke-linecap="round" stroke-linejoin="round"'
        if op != 1:
            attrs += f' opacity="{op}"'
        out.append(f'<path d="{d}" {attrs}/>')
    if grainy:
        out.append(f'<path d="{GRAIN}" fill="{BOARD}"/>')
    if mask_circle:
        out.append("</g>")
    out.append("</svg>")
    return "".join(out)


def vector(grainy=True, mono=False):
    items = []
    for d, fill, stroke, sw, op in shapes:
        if mono and fill == BOARD:
            continue  # handled by drawing the bite as a gap below
        a = [f'android:pathData="{d}"']
        if fill:
            a.append(f'android:fillColor="{("#FFFFFF" if mono else fill)}"')
        if stroke:
            a += [f'android:strokeColor="{("#FFFFFF" if mono else stroke)}"', f'android:strokeWidth="{sw}"',
                  'android:strokeLineCap="round"', 'android:strokeLineJoin="round"']
        if op != 1:
            if fill:
                a.append(f'android:fillAlpha="{op}"')
            if stroke:
                a.append(f'android:strokeAlpha="{op}"')
        items.append("    <path " + "\n        ".join(a) + " />")
    if grainy:
        items.append(f'    <path android:fillColor="{BOARD}" android:pathData="{GRAIN}" />')
    return ('<?xml version="1.0" encoding="utf-8"?>\n<!-- Chalkbites: a chalk ramen bowl with a bite out of the rim. Generated by make_icon.py -->\n'
            '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n    android:width="108dp"\n    android:height="108dp"\n'
            '    android:viewportWidth="108"\n    android:viewportHeight="108">\n' + "\n".join(items) + "\n</vector>\n")


if __name__ == "__main__":
    out_dir = sys.argv[1]
    open(f"{out_dir}/preview.svg", "w").write(svg())
    open(f"{out_dir}/ic_launcher_foreground.xml", "w").write(vector())
    # Themed (monochrome) icons use only the shape's alpha, so: a plain outline drawing, no grain or cut-outs.
    open(f"{out_dir}/ic_launcher_monochrome.xml", "w").write(vector(grainy=False, mono=True))
