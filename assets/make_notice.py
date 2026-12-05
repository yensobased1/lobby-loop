"""Discontinued-notice banner for the README, same look as make_banners.py.
Run: python3 assets/make_notice.py   (needs cairosvg)"""
import os, sys
import cairosvg
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "..", "icons"))
from icons import ICONS

W, H = 1200, 360
BG1, BG2 = "#14103A", "#2A1A80"
RED, AMBER = "#FF5A6E", "#FFB347"
INK, MUTED = "#FFFFFF", "#B9B4E8"
TITLE = "Poppins, sans-serif"
BODY = "Inter, sans-serif"


def icon(name, x, y, size, color, stroke=2):
    s = size / 24
    body = ICONS[name].replace('fill="C"', f'fill="{color}"')
    return (f'<g transform="translate({x},{y}) scale({s})" fill="none" stroke="{color}" '
            f'stroke-width="{stroke}" stroke-linecap="round" stroke-linejoin="round">{body}</g>')


def stripes(x0, y0, w, h, gap=26):
    """Diagonal caution stripes clipped to a band."""
    out = [f'<clipPath id="band"><rect x="{x0}" y="{y0}" width="{w}" height="{h}"/></clipPath><g clip-path="url(#band)">']
    for i in range(-2, int(w / gap) + 4):
        x = x0 + i * gap * 2
        out.append(f'<path d="M{x} {y0 + h} L{x + h} {y0} L{x + h + gap} {y0} L{x + gap} {y0 + h}Z" fill="{AMBER}" fill-opacity=".9"/>')
    out.append("</g>")
    return "".join(out)


svg = f'''<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{H}" viewBox="0 0 {W} {H}">
<defs>
  <linearGradient id="bg" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="{BG1}"/><stop offset="1" stop-color="{BG2}"/></linearGradient>
  <radialGradient id="glowR" cx=".5" cy=".5" r=".5"><stop offset="0" stop-color="{RED}" stop-opacity=".45"/><stop offset="1" stop-color="{RED}" stop-opacity="0"/></radialGradient>
  <radialGradient id="glowV" cx=".5" cy=".5" r=".5"><stop offset="0" stop-color="#6B4BFF" stop-opacity=".5"/><stop offset="1" stop-color="#6B4BFF" stop-opacity="0"/></radialGradient>
  <linearGradient id="hot" x1="0" y1="0" x2="1" y2="0"><stop offset="0" stop-color="{RED}"/><stop offset="1" stop-color="{AMBER}"/></linearGradient>
  <pattern id="dots" width="22" height="22" patternUnits="userSpaceOnUse"><circle cx="2" cy="2" r="1.2" fill="#FFFFFF" fill-opacity=".06"/></pattern>
  <clipPath id="clip"><rect width="{W}" height="{H}" rx="28"/></clipPath>
</defs>
<g clip-path="url(#clip)">
  <rect width="{W}" height="{H}" fill="url(#bg)"/>
  <rect width="{W}" height="{H}" fill="url(#dots)"/>
  <circle cx="210" cy="190" r="260" fill="url(#glowR)"/>
  <circle cx="1060" cy="60" r="300" fill="url(#glowV)"/>
  {stripes(0, 0, W, 16)}
  {stripes(0, H - 16, W, 16)}

  <!-- badge -->
  <circle cx="210" cy="188" r="104" fill="#FFFFFF" fill-opacity=".05" stroke="url(#hot)" stroke-width="5"/>
  <circle cx="210" cy="188" r="82" fill="{RED}" fill-opacity=".14"/>
  {icon("pause", 162, 140, 96, INK, 2.2)}

  <!-- text -->
  <rect x="370" y="74" width="196" height="34" rx="17" fill="{RED}" fill-opacity=".18" stroke="{RED}" stroke-opacity=".7" stroke-width="1.5"/>
  <text x="468" y="97" text-anchor="middle" font-family="{BODY}" font-size="15" font-weight="700" letter-spacing="2" fill="{RED}">PROJECT NOTICE</text>
  <text x="368" y="178" font-family="{TITLE}" font-size="68" font-weight="800" fill="{INK}" letter-spacing="1">Discontinued</text>
  <text x="370" y="222" font-family="{TITLE}" font-size="27" font-weight="600" fill="url(#hot)">From 6 December 2026 · until further notice</text>
  <text x="370" y="266" font-family="{BODY}" font-size="19" fill="{MUTED}">No new versions, fixes or support. v8.2.3 is the last release.</text>
  <text x="370" y="294" font-family="{BODY}" font-size="19" fill="{MUTED}">Thanks to everyone who looped with us.</text>
</g>
<rect x="1" y="1" width="{W - 2}" height="{H - 2}" rx="27" fill="none" stroke="#FFFFFF" stroke-opacity=".10" stroke-width="2"/>
</svg>'''

cairosvg.svg2png(bytestring=svg.encode(), write_to=os.path.join(HERE, "banner_discontinued.png"), output_width=W * 2)
print("made banner_discontinued")


# ---- farewell: hope you got the good stuff ----
GOLD1, GOLD2, NEON = "#FFE27A", "#E8A417", "#F2F542"


def sparkle(x, y, r, color=GOLD1, op=1):
    return (f'<path transform="translate({x},{y})" fill="{color}" fill-opacity="{op}" '
            f'd="M0 {-r} C{r*.18} {-r*.18} {r*.18} {-r*.18} {r} 0 C{r*.18} {r*.18} {r*.18} {r*.18} 0 {r} '
            f'C{-r*.18} {r*.18} {-r*.18} {r*.18} {-r} 0 C{-r*.18} {-r*.18} {-r*.18} {-r*.18} 0 {-r}Z"/>')


def chip(x, y, ic, label, w):
    return (f'<rect x="{x}" y="{y}" width="{w}" height="46" rx="23" fill="#FFFFFF" fill-opacity=".07" stroke="{GOLD1}" stroke-opacity=".45" stroke-width="1.5"/>'
            f'{icon(ic, x + 16, y + 11, 24, GOLD1, 2)}'
            f'<text x="{x + 50}" y="{y + 30}" font-family="{BODY}" font-size="18" font-weight="600" fill="{INK}">{label}</text>')


coins = "".join(
    f'<circle cx="{cx}" cy="{cy}" r="{r}" fill="url(#coin)" stroke="#B8790E" stroke-width="2"/>'
    f'<circle cx="{cx}" cy="{cy}" r="{r*.62}" fill="none" stroke="#FFF3B0" stroke-opacity=".7" stroke-width="2"/>'
    for cx, cy, r in [(120, 300, 22), (318, 292, 18), (262, 318, 15), (150, 262, 13)])

svg2 = f'''<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{H}" viewBox="0 0 {W} {H}">
<defs>
  <linearGradient id="bg" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="{BG1}"/><stop offset="1" stop-color="{BG2}"/></linearGradient>
  <radialGradient id="glowG" cx=".5" cy=".5" r=".5"><stop offset="0" stop-color="{GOLD1}" stop-opacity=".5"/><stop offset="1" stop-color="{GOLD1}" stop-opacity="0"/></radialGradient>
  <radialGradient id="glowV" cx=".5" cy=".5" r=".5"><stop offset="0" stop-color="#6B4BFF" stop-opacity=".5"/><stop offset="1" stop-color="#6B4BFF" stop-opacity="0"/></radialGradient>
  <linearGradient id="gold" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="{GOLD1}"/><stop offset="1" stop-color="{GOLD2}"/></linearGradient>
  <linearGradient id="goldT" x1="0" y1="0" x2="1" y2="0"><stop offset="0" stop-color="{GOLD1}"/><stop offset="1" stop-color="{NEON}"/></linearGradient>
  <radialGradient id="coin" cx=".35" cy=".35" r=".8"><stop offset="0" stop-color="#FFF3B0"/><stop offset=".5" stop-color="{GOLD1}"/><stop offset="1" stop-color="{GOLD2}"/></radialGradient>
  <pattern id="dots" width="22" height="22" patternUnits="userSpaceOnUse"><circle cx="2" cy="2" r="1.2" fill="#FFFFFF" fill-opacity=".06"/></pattern>
  <clipPath id="clip"><rect width="{W}" height="{H}" rx="28"/></clipPath>
</defs>
<g clip-path="url(#clip)">
  <rect width="{W}" height="{H}" fill="url(#bg)"/>
  <rect width="{W}" height="{H}" fill="url(#dots)"/>
  <circle cx="210" cy="190" r="250" fill="url(#glowG)"/>
  <circle cx="1080" cy="320" r="280" fill="url(#glowV)"/>

  <!-- treasure chest, drawn -->
  <g transform="translate(110,96)">
    <path d="M0 78 Q0 6 100 6 Q200 6 200 78 Z" fill="url(#gold)" stroke="#8A5A08" stroke-width="4"/>
    <path d="M30 78 Q30 26 100 26 Q170 26 170 78" fill="none" stroke="#8A5A08" stroke-opacity=".55" stroke-width="3"/>
    <rect x="0" y="78" width="200" height="108" rx="10" fill="#7A3E12" stroke="#4A230A" stroke-width="4"/>
    <rect x="0" y="78" width="200" height="22" fill="url(#gold)" stroke="#8A5A08" stroke-width="3"/>
    <rect x="22" y="78" width="16" height="108" fill="url(#gold)" opacity=".9"/>
    <rect x="162" y="78" width="16" height="108" fill="url(#gold)" opacity=".9"/>
    <rect x="82" y="88" width="36" height="44" rx="7" fill="url(#gold)" stroke="#8A5A08" stroke-width="3"/>
    <circle cx="100" cy="106" r="6" fill="#4A230A"/><rect x="97" y="108" width="6" height="12" rx="2" fill="#4A230A"/>
  </g>
  <path d="M140 92 L118 44 M210 88 L210 30 M280 92 L302 44" stroke="{GOLD1}" stroke-opacity=".5" stroke-width="6" stroke-linecap="round"/>
  {coins}
  {sparkle(92, 70, 16)}{sparkle(340, 92, 13)}{sparkle(250, 40, 10, NEON)}{sparkle(60, 190, 9, "#FFFFFF", .8)}{sparkle(355, 205, 8, "#FFFFFF", .7)}

  <!-- text -->
  <text x="430" y="104" font-family="{BODY}" font-size="15" font-weight="700" letter-spacing="2.5" fill="{GOLD1}">BEFORE WE GO</text>
  <text x="428" y="166" font-family="{TITLE}" font-size="52" font-weight="800" fill="{INK}">Hope you got the loot</text>
  <text x="430" y="206" font-family="{TITLE}" font-size="23" font-weight="600" fill="url(#goldT)">The token, the gold skins, the cars: whatever you farmed.</text>
  {chip(430, 238, "key", "Pirate Shop Access", 232)}
  {chip(676, 238, "sparkle", "Gold outfits", 168)}
  {chip(858, 238, "gem", "Gold vehicles", 182)}
  <text x="430" y="322" font-family="{BODY}" font-size="17" fill="{MUTED}">GG, and thanks for every match your squad farmed for you.</text>
</g>
<rect x="1" y="1" width="{W - 2}" height="{H - 2}" rx="27" fill="none" stroke="#FFFFFF" stroke-opacity=".10" stroke-width="2"/>
</svg>'''

cairosvg.svg2png(bytestring=svg2.encode(), write_to=os.path.join(HERE, "banner_farewell.png"), output_width=W * 2)
print("made banner_farewell")
