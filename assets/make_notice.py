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
  <text x="370" y="266" font-family="{BODY}" font-size="19" fill="{MUTED}">No new versions, fixes or support. v8.2.2 is the last release.</text>
  <text x="370" y="294" font-family="{BODY}" font-size="19" fill="{MUTED}">Thanks to everyone who looped with us.</text>
</g>
<rect x="1" y="1" width="{W - 2}" height="{H - 2}" rx="27" fill="none" stroke="#FFFFFF" stroke-opacity=".10" stroke-width="2"/>
</svg>'''

cairosvg.svg2png(bytestring=svg.encode(), write_to=os.path.join(HERE, "banner_discontinued.png"), output_width=W * 2)
print("made banner_discontinued")
