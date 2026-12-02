"""Builds every MabiGo logo file from one mark: the "M on two wheels".

    python -m pip install skia-pathops fonttools pillow
    python branding/build.py            (Google Chrome is used to draw the PNGs)

Writes the kit to branding/mabigo/ and copies what the web app and the Android apps use.
The wordmark outlines come from the original kit in assets/mabigo (never modified).
"""
import os, re, shutil, subprocess, sys, tempfile
from pathlib import Path

import pathops
from fontTools.pens.svgPathPen import SVGPathPen
from fontTools.ttLib import TTFont
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
OLD = ROOT / 'assets/mabigo/svg'
OUT = ROOT / 'branding/mabigo'
API = ROOT / 'mabigo-api'
DROID = ROOT / 'mabigo-android'
DS = DROID / 'core/designsystem/src/main/res'
CHROME = os.environ.get('CHROME', r'C:\Program Files\Google\Chrome\Application\chrome.exe')

NAVY, DEEP, PINK, BRIGHT, WHITE = '#0a1235', '#1b2760', '#d81b60', '#ff3d7f', '#ffffff'
GRAD = (90, 80, 430, 380)  # gradient vector in mark units

# ------------------------------------------------------------------ geometry (512 x 512 box)
STROKE, WHEEL_R, HUB_R, GAP, WHEELS = 76, 76, 29, 16, ((112, 374), (400, 374))
KAPPA = 0.5522847498


def circle(cx, cy, r):
    p, k = pathops.Path(), r * KAPPA
    p.moveTo(cx + r, cy)
    p.cubicTo(cx + r, cy + k, cx + k, cy + r, cx, cy + r)
    p.cubicTo(cx - k, cy + r, cx - r, cy + k, cx - r, cy)
    p.cubicTo(cx - r, cy - k, cx - k, cy - r, cx, cy - r)
    p.cubicTo(cx + k, cy - r, cx + r, cy - k, cx + r, cy)
    p.close()
    return p


def op(a, b, how):
    return pathops.op(a, b, how, fix_winding=True)


def d(path):
    """SVG path data, rounded."""
    n = lambda v: f'{v:.2f}'.rstrip('0').rstrip('.')
    out = []
    for verb, pts in path.segments:
        xy = [f'{n(x)} {n(y)}' for x, y in pts]
        if verb == 'moveTo': out.append('M' + xy[0])
        elif verb == 'lineTo': out.append('L' + xy[0])
        elif verb == 'curveTo': out.append('C' + ' '.join(xy))
        elif verb == 'qCurveTo':
            for i, (x, y) in enumerate(pts[:-1]):  # TrueType-style implied points
                ex, ey = pts[i + 1] if i == len(pts) - 2 else ((x + pts[i + 1][0]) / 2, (y + pts[i + 1][1]) / 2)
                out.append(f'Q{n(x)} {n(y)} {n(ex)} {n(ey)}')
        elif verb in ('closePath', 'endPath'): out.append('Z')
    return ''.join(out)


def build_mark():
    line = pathops.Path()
    line.moveTo(112, 340); line.lineTo(140, 136); line.lineTo(258, 280); line.lineTo(412, 136); line.lineTo(400, 340)
    line.stroke(STROKE, pathops.LineCap.ROUND_CAP, pathops.LineJoin.ROUND_JOIN, 4)
    line.convertConicsToQuads()
    line.simplify(fix_winding=True)
    wheels = pathops.Path()
    for x, y in WHEELS:
        line = op(line, circle(x, y, WHEEL_R + GAP), pathops.PathOp.DIFFERENCE)
        wheels = op(wheels, op(circle(x, y, WHEEL_R), circle(x, y, HUB_R), pathops.PathOp.DIFFERENCE), pathops.PathOp.UNION)
    return line, wheels


M, W = build_mark()
M_D, W_D, ALL_D = d(M), d(W), d(M) + d(W)
X0, Y0 = min(M.bounds[0], W.bounds[0]), min(M.bounds[1], W.bounds[1])
X1, Y1 = max(M.bounds[2], W.bounds[2]), max(M.bounds[3], W.bounds[3])
CX, CY = (X0 + X1) / 2, (Y0 + Y1) / 2


def centred(x, y, s):
    """translate/scale that puts the middle of the mark at (x, y)."""
    return round(x - CX * s, 2), round(y - CY * s, 2), s


def gradient(gid):
    return (f'<linearGradient id="{gid}" gradientUnits="userSpaceOnUse" x1="{GRAD[0]}" y1="{GRAD[1]}" x2="{GRAD[2]}" y2="{GRAD[3]}">'
            f'<stop offset="0" stop-color="{BRIGHT}"/><stop offset="1" stop-color="{PINK}"/></linearGradient>')


def mark(fill, wheels):
    return f'<path d="{ALL_D}" fill="{fill}"/>' if fill == wheels else f'<path d="{M_D}" fill="{fill}"/><path d="{W_D}" fill="{wheels}"/>'


def svg(w, h, body, defs=''):
    return f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {w} {h}" width="{w}" height="{h}">{"<defs>" + defs + "</defs>" if defs else ""}{body}</svg>\n'


def group(t, body):
    return f'<g transform="translate({t[0]},{t[1]}) scale({t[2]})">{body}</g>'


TILE = (f'<linearGradient id="tile" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="{DEEP}"/><stop offset="1" stop-color="{NAVY}"/></linearGradient>')


def tile(rx, scale):
    return svg(512, 512, f'<rect width="512" height="512" rx="{rx}" fill="url(#tile)"/>' + group(centred(256, 256, scale), mark('url(#g)', WHITE)), TILE + gradient('g'))


def text_path(text, size, cx, baseline):
    font = TTFont(API / 'node_modules/@fontsource/poppins/files/poppins-latin-700-normal.woff')
    glyphs, cmap, upm = font.getGlyphSet(), font.getBestCmap(), font['head'].unitsPerEm
    s = size / upm
    names = [cmap[ord(ch)] for ch in text]
    x = cx - sum(glyphs[n].width for n in names) * s / 2
    out = ''
    for n in names:
        pen = SVGPathPen(glyphs)
        glyphs[n].draw(pen)
        out += f'<path transform="translate({x:.2f},{baseline}) scale({s:.5f},{-s:.5f})" d="{pen.getCommands()}" fill="{WHITE}"/>'
        x += glyphs[n].width * s
    return out


def driver(k, bg, rx=0):
    """Driver icon: white mark on pink with a DRIVER badge. k scales the artwork around the centre."""
    art = group(centred(256, 214, 0.42), mark(WHITE, WHITE)) + f'<rect x="154" y="306" width="204" height="58" rx="29" fill="{NAVY}"/>' + text_path('DRIVER', 36, 256, 348)
    back = f'<rect width="512" height="512" rx="{rx}" fill="{PINK}"/>' if bg else ''
    return svg(512, 512, back + f'<g transform="translate({256 - 256 * k},{256 - 256 * k}) scale({k})">{art}</g>')


# ------------------------------------------------------------------ SVG kit
svgs = {
    'mabigo-mark-color': svg(512, 512, mark('url(#g)', NAVY), gradient('g')),
    'mabigo-mark-color-on-dark': svg(512, 512, mark('url(#g)', WHITE), gradient('g')),
    'mabigo-mark-navy': svg(512, 512, mark(NAVY, NAVY)),
    'mabigo-mark-pink': svg(512, 512, mark(PINK, PINK)),
    'mabigo-mark-white': svg(512, 512, mark(WHITE, WHITE)),
    'mabigo-mark-black': svg(512, 512, mark('#000000', '#000000')),
    'mabigo-app-icon': tile(112, 0.80),
    'mabigo-app-icon-square': tile(0, 0.74),
    'mabigo-favicon': tile(112, 0.94),
    'mabigo-adaptive-foreground': svg(512, 512, group(centred(256, 256, 0.54), mark('url(#g)', WHITE)), gradient('g')),
    'mabigo-driver-icon': driver(1.5, True, 112),
    'mabigo-driver-icon-square': driver(1.4, True),
    'mabigo-driver-adaptive-foreground': driver(1.0, False),
}

PIN = re.compile(r'<path d="M256 474[^>]*/>\s*<path d="M218 140[^>]*/>')
DEFS = re.compile(r'<linearGradient id="(gmabigo[^"]*|gcolor|gfg)".*?</linearGradient>', re.S)
PLACE = {'horizontal-notag': (99, 101, 0.375), 'horizontal-white': (99, 101, 0.375), 'horizontal': (99, 112, 0.385), 'stacked': (320, 190, 0.74), 'endorsed': (104, 108, 0.38), 'social': (99, 112, 0.385)}


def place(name):
    return centred(*PLACE[next(k for k in PLACE if k in name)])


for old in sorted(OLD.glob('mabigo-*logo*.svg')) + [OLD / 'mabigo-social-share-1200x630.svg']:
    s = old.read_text(encoding='utf-8')
    dark = any(k in old.stem for k in ('dark', 'white', 'social'))
    gid = DEFS.search(s).group(1)
    s = DEFS.sub(gradient(gid), s, 1)
    t = place(old.stem)
    s = re.sub(r'<g transform="[^"]*">(?=\s*<path d="M256 474)', f'<g transform="translate({t[0]},{t[1]}) scale({t[2]})">', s, count=1)
    s, n = PIN.subn(mark(f'url(#{gid})', WHITE if dark else NAVY), s)
    assert n == 1, old
    if dark:  # "Go" in bright pink: 5.6:1 on navy instead of 3.6:1
        # Only the first pink path: in the endorsed logo the next one is EAJ's own brand colour.
        s = re.sub(r'(<path d="[^"]{400,}" )fill="#d81b60"', rf'\1fill="{BRIGHT}"', s, count=1)
    svgs[old.stem] = s

(OUT / 'svg').mkdir(parents=True, exist_ok=True)
for name, s in svgs.items():
    (OUT / 'svg' / f'{name}.svg').write_text(s, encoding='utf-8', newline='\n')


# ------------------------------------------------------------------ PNGs (Chrome draws, Pillow resizes)
def render(svg_text, w, h):
    """Draws at w x h px (>= 600) with transparency."""
    with tempfile.TemporaryDirectory() as tmp:
        page, shot = Path(tmp) / 'p.html', Path(tmp) / 's.png'
        body = re.sub(r'(<svg [^>]*?)width="[^"]*" height="[^"]*"', rf'\1width="{w}" height="{h}"', svg_text, count=1)
        page.write_text(f'<html><body style="margin:0">{body}</body></html>', encoding='utf-8')
        subprocess.run([CHROME, '--headless=new', '--disable-gpu', '--hide-scrollbars', '--default-background-color=00000000', '--force-device-scale-factor=1',
                        f'--user-data-dir={tmp}/u', f'--window-size={w},{h + 200}', f'--screenshot={shot}', page.as_uri()], check=True, capture_output=True, timeout=90)
        return Image.open(shot).convert('RGBA').crop((0, 0, w, h)).copy()


def save(img, path, size=None, flat=None):
    path.parent.mkdir(parents=True, exist_ok=True)
    if size: img = img.resize(size if isinstance(size, tuple) else (size, size), Image.LANCZOS)
    if flat:
        base = Image.new('RGB', img.size, flat); base.paste(img, mask=img.split()[3]); img = base
    img.save(path, optimize=True)


R = {n: render(svgs[n], 1024, 1024) for n in svgs if 'logo' not in n and 'social' not in n}
for n in ('color', 'color-on-dark', 'navy', 'pink', 'white', 'black'):
    for z in (64, 128, 256, 512, 1024): save(R[f'mabigo-mark-{n}'], OUT / f'png/icons/mabigo-mark-{n}-{z}.png', z)
for z in (192, 512, 1024):
    save(R['mabigo-app-icon'], OUT / f'png/icons/mabigo-app-icon-{z}.png', z)
    save(R['mabigo-driver-icon'], OUT / f'png/icons/mabigo-driver-icon-{z}.png', z)
for n, s in svgs.items():
    if 'logo' in n:
        w, h = (int(float(v)) for v in re.search(r'viewBox="0 0 ([\d.]+) ([\d.]+)"', s).groups())
        big = render(s, w * 3, h * 3)
        save(big, OUT / f'png/logos/{n}.png')
        save(big, OUT / f'png/logos/{n}-600.png', (600, round(600 * h / w)))
og = render(svgs['mabigo-social-share-1200x630'], 1200, 630)

# ------------------------------------------------------------------ web
web = OUT / 'web'
save(R['mabigo-app-icon-square'], web / 'apple-touch-icon.png', 180, NAVY)
save(R['mabigo-app-icon'], web / 'icon-192.png', 192)
save(R['mabigo-app-icon'], web / 'icon-512.png', 512)
save(og, web / 'og-image-1200x630.png', flat=NAVY)
(web / 'favicon.svg').write_text(svgs['mabigo-favicon'], encoding='utf-8', newline='\n')
R['mabigo-favicon'].resize((256, 256), Image.LANCZOS).save(web / 'favicon.ico', sizes=[(16, 16), (32, 32), (48, 48), (64, 64)])
for f in web.iterdir(): shutil.copy(f, API / 'public' / f.name)
for n in ('mabigo-logo-horizontal-notag', 'mabigo-logo-horizontal-white', 'mabigo-logo-stacked', 'mabigo-mark-color', 'mabigo-mark-color-on-dark', 'mabigo-mark-white'):
    shutil.copy(OUT / f'svg/{n}.svg', API / f'public/images/mabigo/{n}.svg')

# ------------------------------------------------------------------ Android launcher icons
MIP = {'mdpi': 1, 'hdpi': 1.5, 'xhdpi': 2, 'xxhdpi': 3, 'xxxhdpi': 4}


def rounded(img):
    from PIL import ImageDraw
    m = Image.new('L', img.size, 0); ImageDraw.Draw(m).ellipse((0, 0, img.size[0] - 1, img.size[1] - 1), fill=255)
    out = Image.new('RGBA', img.size); out.paste(img, mask=m); return out


round_p = rounded(render(tile(0, 0.66), 1024, 1024))
round_d = rounded(render(driver(1.25, True), 1024, 1024))
for dens, k in MIP.items():
    for app, sq, rd in (('app-passenger', R['mabigo-app-icon'], round_p), ('app-driver', R['mabigo-driver-icon'], round_d)):
        res = DROID / app / f'src/main/res/mipmap-{dens}'
        save(sq, res / 'ic_launcher.png', int(48 * k)); save(rd, res / 'ic_launcher_round.png', int(48 * k))
        save(sq, OUT / f'android/{app}/mipmap-{dens}/ic_launcher.png', int(48 * k))
    save(R['mabigo-driver-adaptive-foreground'], DROID / f'app-driver/src/main/res/mipmap-{dens}/ic_launcher_foreground.png', int(108 * k))
save(R['mabigo-app-icon-square'], DROID / 'app-passenger/src/main/ic_launcher-playstore.png', 512, NAVY)
save(R['mabigo-driver-icon-square'], DROID / 'app-driver/src/main/ic_launcher-playstore.png', 512, PINK)
save(R['mabigo-app-icon-square'], OUT / 'android/app-passenger/playstore-icon-512.png', 512, NAVY)
save(R['mabigo-driver-icon-square'], OUT / 'android/app-driver/playstore-icon-512.png', 512, PINK)

# ------------------------------------------------------------------ Android vectors
HEAD = '<?xml version="1.0" encoding="utf-8"?>\n<!-- Generated by branding/build.py. Do not edit by hand. -->\n'
NS = '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n    xmlns:aapt="http://schemas.android.com/aapt"\n'
argb = lambda c: '#FF' + c[1:].upper()


def v_path(data, fill, ind, grad=False):
    if not grad: return f'{ind}<path\n{ind}    android:pathData="{data}"\n{ind}    android:fillColor="{argb(fill)}" />\n'
    return (f'{ind}<path\n{ind}    android:pathData="{data}">\n{ind}    <aapt:attr name="android:fillColor">\n'
            f'{ind}        <gradient android:type="linear" android:startX="{GRAD[0]}" android:startY="{GRAD[1]}" android:endX="{GRAD[2]}" android:endY="{GRAD[3]}">\n'
            f'{ind}            <item android:offset="0" android:color="{argb(BRIGHT)}" />\n{ind}            <item android:offset="1" android:color="{argb(PINK)}" />\n'
            f'{ind}        </gradient>\n{ind}    </aapt:attr>\n{ind}</path>\n')


def v_mark(fill, wheels, ind, grad=False):
    if fill == wheels and not grad: return v_path(ALL_D, fill, ind)
    return v_path(M_D, fill, ind, grad) + v_path(W_D, wheels, ind)


def v_group(t, body):
    return f'    <group android:translateX="{t[0]}" android:translateY="{t[1]}" android:scaleX="{t[2]}" android:scaleY="{t[2]}">\n{body}    </group>\n'


def vector(dp, body, note=''):
    return HEAD + note + NS + f'    android:width="{dp}dp"\n    android:height="{dp}dp"\n    android:viewportWidth="512"\n    android:viewportHeight="512">\n{body}</vector>\n'


def put(path, text):
    path.write_text(text, encoding='utf-8', newline='\n')


for folder, grad in (('drawable', False), ('drawable-v24', True)):
    put(DS / folder / 'mabigo_mark_color.xml', vector(48, v_mark(PINK, NAVY, '    ', grad)))
    put(DS / folder / 'mabigo_splash_icon.xml', vector(288, v_group(centred(256, 256, 0.60), v_mark(PINK, WHITE, '        ', grad)), '<!-- Splash icon: inside the 192dp safe circle of a 288dp canvas. -->\n'))
    put(DROID / f'app-passenger/src/main/res/{folder}/ic_launcher_foreground.xml', vector(108, v_group(centred(256, 256, 0.54), v_mark(PINK, WHITE, '        ', grad))))
    for f in (DS / folder).glob('mabigo_logo_*.xml'):
        s = f.read_text(encoding='utf-8').replace('\r\n', '\n')
        dark = any(k in f.stem for k in ('dark', 'white'))
        t = place(f.stem.replace('_', '-'))
        block = re.compile(r'    <group android:translateX="[^"]*" android:translateY="[^"]*" android:scaleX="[^"]*" android:scaleY="[^"]*">\n.*?    </group>\n', re.S)
        s, n = block.subn(lambda _: v_group(t, v_mark(PINK, WHITE if dark else NAVY, '        ', grad)), s, 1)
        assert n == 1, f
        if dark:
            head, tail = s.split('    </group>\n', 1)
            s = head + '    </group>\n' + tail.replace(argb(PINK), argb(BRIGHT))
        put(f, re.sub(r'<!-- Generated from the MabiGo logo kit.*?-->', '<!-- Generated by branding/build.py. Do not edit by hand. -->', s))
for name, c in (('navy', NAVY), ('pink', PINK), ('white', WHITE)):
    put(DS / f'drawable/mabigo_mark_{name}.xml', vector(48, v_mark(c, c, '    ')))
for app in ('app-passenger', 'app-driver'):
    put(DROID / app / 'src/main/res/drawable/ic_launcher_monochrome.xml', vector(108, v_group(centred(256, 256, 0.54), v_mark(WHITE, WHITE, '        ')), '<!-- Themed-icon layer (API 33+). -->\n'))

print('mark bounds', [round(v) for v in (X0, Y0, X1, Y1)], '| svg', len(svgs), '| M path', len(M_D), 'chars')
