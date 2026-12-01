"""Turn the traced brand SVG (docs/brand/odysseus-logo.svg) into Android VectorDrawables.

The SVG defines layers as <g id="oShip"> / <g id="oFig"> / <g id="oWaves"> holding
<path d="…" transform="translate(x,y)"/> in a 1760-unit space. Calm Sea (07) = ship + figure.
Usage: python -I tools/svg_to_vector.py docs/brand/odysseus-logo.svg <res-dir>
"""
import os, re, sys

def layer(svg, name):
    body = re.search(r'<g id="%s">(.*?)</g>' % name, svg, re.S).group(1)
    return re.findall(r'<path d="([^"]+)" transform="translate\(([-\d.]+),([-\d.]+)\)"/>', body)

def vector(paths, size_dp, viewport, scale, offset, color):
    out = ['<?xml version="1.0" encoding="utf-8"?>',
           '<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="%gdp" android:height="%gdp" android:viewportWidth="%g" android:viewportHeight="%g">' % (size_dp, size_dp, viewport, viewport),
           '  <group android:translateX="%g" android:translateY="%g" android:scaleX="%g" android:scaleY="%g">' % (offset, offset, scale, scale)]
    for d, x, y in paths:
        out.append('    <group android:translateX="%s" android:translateY="%s"><path android:fillColor="%s" android:pathData="%s"/></group>' % (x, y, color, d))
    out += ['  </group>', '</vector>', '']
    return '\n'.join(out)

def main(src, res):
    svg = open(src).read()
    art = layer(svg, 'oShip') + layer(svg, 'oFig')
    os.makedirs(os.path.join(res, 'drawable'), exist_ok=True)
    # Adaptive icon: 108dp canvas, art inside the 72dp-wide safe area (offset 18dp).
    open(os.path.join(res, 'drawable', 'ic_launcher_foreground.xml'), 'w').write(vector(art, 108, 108, 72 / 1760, 18, '#FFFFFFFF'))
    # In-app mark: full 1760 viewport, white, tinted where needed.
    open(os.path.join(res, 'drawable', 'logo_mark.xml'), 'w').write(vector(art, 96, 1760, 1, 0, '#FFFFFFFF'))
    print(len(art), 'paths')

if __name__ == '__main__':
    main(sys.argv[1], sys.argv[2])
