#!/usr/bin/env python3
"""Crop the status and navigation bars off a phone screenshot, in place.

Play rejects screenshots whose long side is over twice the short side, and the status bar
would show the real clock and notifications. Usage: crop_screenshot.py TOP BOTTOM FILE...
(TOP = status bar height, BOTTOM = y where the navigation bar starts, in pixels).
"""
import sys
import cairo

top, bottom = int(sys.argv[1]), int(sys.argv[2])
for path in sys.argv[3:]:
    src = cairo.ImageSurface.create_from_png(path)
    out = cairo.ImageSurface(cairo.FORMAT_RGB24, src.get_width(), bottom - top)
    ctx = cairo.Context(out)
    ctx.set_source_surface(src, 0, -top)
    ctx.paint()
    out.write_to_png(path)
