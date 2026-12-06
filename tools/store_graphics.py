#!/usr/bin/env python3
"""Render Play Store graphics (512px icon, 1024x500 feature graphic) from the launcher icon shapes.

Usage: python3 tools/store_graphics.py   (needs pycairo; writes into fastlane/metadata/android/*/images/)
"""
import math
import os
import cairo

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
META = os.path.join(ROOT, "fastlane", "metadata", "android")

BG = (0x2F, 0x4F, 0x3A)
BG_DARK = (0x1E, 0x35, 0x27)
SUN = (0xF6, 0xC4, 0x53)
RIDGE = (0x8F, 0xB5, 0x9A)
PEAK = (0xFF, 0xFF, 0xFF)
SHADOW = (0xD5, 0xE3, 0xD9)

def rgb(c, a=1.0):
    return (c[0] / 255, c[1] / 255, c[2] / 255, a)

def poly(ctx, pts, color):
    ctx.move_to(*pts[0])
    for p in pts[1:]:
        ctx.line_to(*p)
    ctx.close_path()
    ctx.set_source_rgba(*rgb(color))
    ctx.fill()

def artwork(ctx):
    """Same geometry as res/drawable/ic_launcher_foreground.xml (108x108 viewport)."""
    ctx.arc(64, 40, 9, 0, 2 * math.pi)
    ctx.set_source_rgba(*rgb(SUN))
    ctx.fill()
    poly(ctx, [(28, 72), (46, 46), (54, 56), (62, 48), (80, 72)], RIDGE)
    poly(ctx, [(34, 74), (52, 44), (70, 74)], PEAK)
    poly(ctx, [(52, 44), (70, 74), (56, 74), (54, 58)], SHADOW)

def icon(path, size=512):
    s = cairo.ImageSurface(cairo.FORMAT_ARGB32, size, size)
    ctx = cairo.Context(s)
    ctx.set_source_rgba(*rgb(BG))
    ctx.paint()
    # Play applies its own rounded mask and no safe-zone cropping, so zoom in on the artwork.
    ctx.scale(size / 108, size / 108)
    ctx.translate(54, 54)
    ctx.scale(1.4, 1.4)
    ctx.translate(-54, -53)
    artwork(ctx)
    s.write_to_png(path)

def feature(path, tagline):
    w, h = 1024, 500
    s = cairo.ImageSurface(cairo.FORMAT_RGB24, w, h)
    ctx = cairo.Context(s)
    g = cairo.LinearGradient(0, 0, w, h)
    g.add_color_stop_rgba(0, *rgb(BG))
    g.add_color_stop_rgba(1, *rgb(BG_DARK))
    ctx.set_source(g)
    ctx.paint()

    ctx.save()
    ctx.translate(40, 105)
    ctx.scale(5.0, 5.0)
    ctx.translate(-20, -24)
    artwork(ctx)
    ctx.restore()

    x = 470
    ctx.select_font_face("Adwaita Sans", cairo.FONT_SLANT_NORMAL, cairo.FONT_WEIGHT_BOLD)
    ctx.set_font_size(96)
    ctx.set_source_rgba(1, 1, 1, 1)
    ctx.move_to(x, 215)
    ctx.show_text("Montjoie")

    ctx.select_font_face("Adwaita Sans", cairo.FONT_SLANT_NORMAL, cairo.FONT_WEIGHT_NORMAL)
    ctx.set_font_size(30)
    ctx.set_source_rgba(*rgb(SHADOW))
    y = 280
    for line in tagline:
        ctx.move_to(x + 4, y)
        ctx.show_text(line)
        y += 44
    s.write_to_png(path)

TAGLINES = {
    "en-US": ["GPS, altitude, compass, summits,", "sun & moon times, night sky map.", "Offline. No ads. No tracking."],
    "fr-FR": ["GPS, altitude, boussole, sommets,", "soleil, lune et carte du ciel.", "Hors ligne. Sans pub. Privé."],
}

if __name__ == "__main__":
    for locale, tagline in TAGLINES.items():
        d = os.path.join(META, locale, "images")
        os.makedirs(d, exist_ok=True)
        icon(os.path.join(d, "icon.png"))
        feature(os.path.join(d, "featureGraphic.png"), tagline)
        print("wrote", os.path.relpath(d, ROOT))
