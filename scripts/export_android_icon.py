#!/usr/bin/env python3
"""
Generates all 8 Owake app icons (4 Light porcelain-white + 4 Dark obsidian-glass):
  - coral_light (Default: Dawn Coral Light)
  - prism_light (Mind Prism Light)
  - aqua_light  (OSee Aqua Light)
  - dual_light  (Dual Glass Light)
  - coral_dark  (Dawn Coral Dark)
  - prism_dark  (Mind Prism Dark)
  - aqua_dark   (OSee Aqua Dark)
  - dual_dark   (Dual Glass Dark)

Exports for each variant:
  - mipmap-anydpi-v26/ic_launcher_<slug>.xml (Adaptive icon + monochrome vector)
  - mipmap-{mdpi,hdpi,xhdpi,xxhdpi,xxxhdpi}/ic_launcher_<slug>_{bg,fg}.png
  - mipmap-{mdpi,hdpi,xhdpi,xxhdpi,xxxhdpi}/ic_launcher_<slug>.png (legacy squircle)
  - drawable-nodpi/icon_preview_<slug>.png (192x192 squircle for Settings UI)
Also updates default ic_launcher / ic_launcher_round to coral_light and saves
assets/icon.png (512x512) for README.
"""

import os
import sys
import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from generate_owake_logos import (
    SIZE,
    composite_glassy_gradient_stroke,
    make_gradient_field,
    make_porcelain_white_bg,
    make_squircle_mask,
    render_svg_mask,
    svg_osee_corners_bold,
    svg_two_hands_bold,
)

ROOT_DIR = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES_DIR = os.path.join(ROOT_DIR, "app/src/main/res")
DOCS_LOGOS = os.path.join(ROOT_DIR, "docs/logos")
ASSETS_DIR = os.path.join(ROOT_DIR, "assets")

ADAPTIVE_SIZES = {
    "mdpi": 108,
    "hdpi": 162,
    "xhdpi": 216,
    "xxhdpi": 324,
    "xxxhdpi": 432,
}
LEGACY_SIZES = {
    "mdpi": 48,
    "hdpi": 72,
    "xhdpi": 96,
    "xxhdpi": 144,
    "xxxhdpi": 192,
}


def make_obsidian_dark_bg(
    top_rgb: tuple[int, int, int] = (30, 32, 40),
    bottom_rgb: tuple[int, int, int] = (12, 13, 18),
    ambient_glow: tuple[float, float, tuple[int, int, int], float] | None = None,
    size: int = SIZE,
) -> Image.Image:
    """ColorOS 17 deep obsidian-ceramic dark icon background with subtle optical depth."""
    y, x = np.mgrid[0:size, 0:size].astype(np.float32) / float(size - 1)
    t = y * y * (3.0 - 2.0 * y)
    rgb = np.zeros((size, size, 3), dtype=np.float32)
    for ch in range(3):
        rgb[:, :, ch] = top_rgb[ch] * (1.0 - t) + bottom_rgb[ch] * t

    if ambient_glow is not None:
        cx, cy, col, strength = ambient_glow
        d2 = ((x - cx) ** 2 + (y - cy) ** 2) / (0.58 * 0.58)
        w = np.exp(-d2 * 2.1) * strength
        for ch in range(3):
            rgb[:, :, ch] = rgb[:, :, ch] * (1.0 - w) + col[ch] * w

    rgb = np.clip(rgb, 0, 255).astype(np.uint8)
    alpha = np.full((size, size, 1), 255, dtype=np.uint8)
    return Image.fromarray(np.concatenate([rgb, alpha], axis=-1), mode="RGBA")


def composite_dark_luminous_stroke(
    base: Image.Image,
    shape_svg: str,
    gradient_field: Image.Image,
    glass_opacity: float = 0.94,
    glow_alpha: float = 0.24,
    glow_blur: float = 34.0,
    inner_sheen_strength: float = 0.28,
    rim_width: float = 4.5,
) -> Image.Image:
    """Renders vibrant translucent optical-glass strokes with subtle luminous colored bloom on dark."""
    out = base.copy()
    mask_l = render_svg_mask(shape_svg).split()[3]
    mask_arr = np.array(mask_l, dtype=np.float32) / 255.0
    grad_rgb = np.array(gradient_field.convert("RGB"), dtype=np.float32)

    # 1. Subtle luminous colored outer bloom (replaces dark drop shadow on dark ceramic)
    if glow_alpha > 0:
        g_rgb = np.clip(grad_rgb * 1.05, 0, 255).astype(np.uint8)
        g_a = np.clip(mask_arr * glow_alpha * 255.0, 0, 255).astype(np.uint8)
        g_img = Image.fromarray(np.dstack([g_rgb, g_a]), "RGBA").filter(
            ImageFilter.GaussianBlur(glow_blur)
        )
        out = Image.alpha_composite(out, g_img)

    # 2. Translucent colorful glass body with glossy top specular lift
    dist_blur = np.array(mask_l.filter(ImageFilter.GaussianBlur(14)), dtype=np.float32) / 255.0
    shifted_up = Image.new("L", out.size, 0)
    shifted_up.paste(mask_l, (0, 14))
    top_band = np.clip(
        mask_arr - (np.array(shifted_up.filter(ImageFilter.GaussianBlur(10)), dtype=np.float32) / 255.0),
        0.0,
        1.0,
    )
    luminous_lift = dist_blur * 0.14 + top_band * inner_sheen_strength
    glass_rgb = np.clip(grad_rgb + (255.0 - grad_rgb) * luminous_lift[:, :, None], 0, 255).astype(np.uint8)
    glass_a = np.clip(mask_arr * glass_opacity * 255.0, 0, 255).astype(np.uint8)
    out = Image.alpha_composite(out, Image.fromarray(np.dstack([glass_rgb, glass_a]), "RGBA"))

    # 3. Delicate top-to-bottom specular rim
    if rim_width > 0:
        inner_r = max(1, int(round(rim_width)))
        eroded = mask_l.filter(ImageFilter.MinFilter(inner_r * 2 + 1))
        rim_m = np.clip(
            np.array(mask_l, dtype=np.int16) - np.array(eroded, dtype=np.int16), 0, 255
        ).astype(np.float32) / 255.0

        nonzero_y = np.where(np.array(mask_l).max(axis=1) > 10)[0]
        if len(nonzero_y) > 0:
            y0, y1 = float(nonzero_y[0]), float(nonzero_y[-1])
            norm_y = np.clip((np.arange(out.size[1], dtype=np.float32)[:, None] - y0) / max(y1 - y0, 1.0), 0.0, 1.0)
        else:
            norm_y = np.linspace(0.0, 1.0, out.size[1], dtype=np.float32)[:, None]
        rim_intensity = np.clip(
            0.16 + (1.0 - norm_y) ** 1.4 * 0.52 + np.clip((norm_y - 0.65) / 0.35, 0.0, 1.0) * 0.24,
            0.0,
            1.0,
        )
        rim_arr = np.zeros((out.size[1], out.size[0], 4), dtype=np.uint8)
        rim_arr[:, :, :3] = 255
        rim_arr[:, :, 3] = np.clip(rim_m * rim_intensity * 195.0, 0, 255).astype(np.uint8)
        out = Image.alpha_composite(out, Image.fromarray(rim_arr, "RGBA").filter(ImageFilter.GaussianBlur(0.8)))

    return out


def make_circle_mask(size: int) -> Image.Image:
    y, x = np.mgrid[0:size, 0:size].astype(np.float32)
    half = (size - 1) / 2.0
    dist = np.sqrt((x - half) ** 2 + (y - half) ** 2) / half
    aa = np.clip((1.0 - dist) * (half * 0.55) + 0.5, 0.0, 1.0)
    return Image.fromarray((aa * 255).astype(np.uint8), mode="L")


def get_palettes():
    grad_prism = make_gradient_field(
        stops_linear=[
            (0.0, (14, 184, 238)),
            (0.38, (48, 108, 255)),
            (0.72, (138, 72, 246)),
            (1.0, (236, 78, 164)),
        ],
        angle_deg=135,
        orbs=[(0.28, 0.25, 0.45, (120, 240, 255), 0.35)],
    )
    grad_aqua = make_gradient_field(
        stops_linear=[
            (0.0, (16, 212, 224)),
            (0.45, (28, 146, 255)),
            (1.0, (98, 78, 248)),
        ],
        angle_deg=132,
        orbs=[(0.22, 0.24, 0.48, (110, 250, 242), 0.36)],
    )
    grad_coral = make_gradient_field(
        stops_linear=[
            (0.0, (255, 168, 76)),
            (0.42, (255, 92, 114)),
            (0.78, (226, 86, 164)),
            (1.0, (148, 92, 242)),
        ],
        angle_deg=138,
        orbs=[(0.25, 0.22, 0.45, (255, 210, 128), 0.32)],
    )
    grad_dual_corners = make_gradient_field(
        stops_linear=[
            (0.0, (18, 204, 238)),
            (0.50, (54, 116, 255)),
            (1.0, (136, 82, 248)),
        ],
        angle_deg=135,
    )
    grad_dual_hands = make_gradient_field(
        stops_linear=[
            (0.0, (255, 134, 92)),
            (0.55, (244, 78, 126)),
            (1.0, (186, 76, 218)),
        ],
        angle_deg=140,
    )

    return [
        # (slug, label, is_dark, bg_img, corners_grad, hands_grad)
        (
            "coral_light",
            "Coral · Light",
            False,
            make_porcelain_white_bg(bottom_tint=(255, 246, 248), corner_glow=(0.24, 0.20, (255, 238, 222), 0.30)),
            grad_coral,
            grad_coral,
        ),
        (
            "prism_light",
            "Prism · Light",
            False,
            make_porcelain_white_bg(bottom_tint=(244, 246, 255), corner_glow=(0.22, 0.22, (224, 245, 255), 0.28)),
            grad_prism,
            grad_prism,
        ),
        (
            "aqua_light",
            "Aqua · Light",
            False,
            make_porcelain_white_bg(bottom_tint=(241, 248, 255), corner_glow=(0.78, 0.80, (232, 234, 255), 0.26)),
            grad_aqua,
            grad_aqua,
        ),
        (
            "dual_light",
            "Dual · Light",
            False,
            make_porcelain_white_bg(bottom_tint=(244, 246, 253), corner_glow=(0.50, 0.50, (255, 242, 248), 0.22)),
            grad_dual_corners,
            grad_dual_hands,
        ),
        (
            "coral_dark",
            "Coral · Dark",
            True,
            make_obsidian_dark_bg(top_rgb=(32, 26, 32), bottom_rgb=(13, 12, 16), ambient_glow=(0.30, 0.25, (92, 42, 54), 0.28)),
            grad_coral,
            grad_coral,
        ),
        (
            "prism_dark",
            "Prism · Dark",
            True,
            make_obsidian_dark_bg(top_rgb=(24, 28, 40), bottom_rgb=(11, 13, 19), ambient_glow=(0.28, 0.25, (34, 62, 112), 0.28)),
            grad_prism,
            grad_prism,
        ),
        (
            "aqua_dark",
            "Aqua · Dark",
            True,
            make_obsidian_dark_bg(top_rgb=(20, 30, 38), bottom_rgb=(10, 14, 19), ambient_glow=(0.26, 0.26, (22, 82, 98), 0.28)),
            grad_aqua,
            grad_aqua,
        ),
        (
            "dual_dark",
            "Dual · Dark",
            True,
            make_obsidian_dark_bg(top_rgb=(26, 28, 38), bottom_rgb=(12, 13, 18), ambient_glow=(0.50, 0.50, (74, 42, 86), 0.26)),
            grad_dual_corners,
            grad_dual_hands,
        ),
    ]


def build_variant_layers(is_dark: bool, bg_108: Image.Image, grad_c: Image.Image, grad_h: Image.Image):
    corners_svg = svg_osee_corners_bold()
    hands_svg = svg_two_hands_bold()
    transparent = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))

    if is_dark:
        full_72 = composite_dark_luminous_stroke(bg_108, corners_svg, grad_c, glass_opacity=0.92, glow_alpha=0.22)
        full_72 = composite_dark_luminous_stroke(full_72, hands_svg, grad_h, glass_opacity=0.96, glow_alpha=0.26)
        fg_art = composite_dark_luminous_stroke(transparent, corners_svg, grad_c, glass_opacity=0.92, glow_alpha=0.22)
        fg_art = composite_dark_luminous_stroke(fg_art, hands_svg, grad_h, glass_opacity=0.96, glow_alpha=0.26)
    else:
        full_72 = composite_glassy_gradient_stroke(bg_108, corners_svg, grad_c, glass_opacity=0.85, shadow_alpha=0.12)
        full_72 = composite_glassy_gradient_stroke(full_72, hands_svg, grad_h, glass_opacity=0.92, shadow_alpha=0.14)
        fg_art = composite_glassy_gradient_stroke(transparent, corners_svg, grad_c, glass_opacity=0.86, shadow_alpha=0.12)
        fg_art = composite_glassy_gradient_stroke(fg_art, hands_svg, grad_h, glass_opacity=0.93, shadow_alpha=0.14)

    inner_px = int(round(SIZE * (72.0 / 108.0)))
    fg_scaled = fg_art.resize((inner_px, inner_px), Image.LANCZOS)
    fg_108 = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    offset = (SIZE - inner_px) // 2
    fg_108.paste(fg_scaled, (offset, offset), fg_scaled)
    return bg_108, fg_108, full_72


def write_adaptive_xml(path: str, bg_name: str, fg_name: str):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    xml = f"""<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@mipmap/{bg_name}" />
    <foreground android:drawable="@mipmap/{fg_name}" />
    <monochrome android:drawable="@drawable/ic_launcher_monochrome" />
</adaptive-icon>
"""
    with open(path, "w") as f:
        f.write(xml)


def main():
    os.makedirs(DOCS_LOGOS, exist_ok=True)
    os.makedirs(ASSETS_DIR, exist_ok=True)
    preview_dir = os.path.join(RES_DIR, "drawable-nodpi")
    os.makedirs(preview_dir, exist_ok=True)
    anydpi_dir = os.path.join(RES_DIR, "mipmap-anydpi-v26")
    os.makedirs(anydpi_dir, exist_ok=True)

    sq_mask_full = make_squircle_mask(SIZE, exponent=4.4, margin=0)
    sq_mask_legacy = make_squircle_mask(SIZE, exponent=4.4, margin=24)
    circ_mask = make_circle_mask(SIZE)

    previews_for_board = []

    for slug, label, is_dark, bg_img, grad_c, grad_h in get_palettes():
        bg_108, fg_108, full_72 = build_variant_layers(is_dark, bg_img, grad_c, grad_h)

        # Save squircle preview for Settings UI (192x192)
        sq_full = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
        sq_full.paste(full_72, (0, 0), sq_mask_full)
        sq_full.resize((192, 192), Image.LANCZOS).save(os.path.join(preview_dir, f"icon_preview_{slug}.png"))

        # Save README hero icon for default coral_light
        if slug == "coral_light":
            sq_full.resize((512, 512), Image.LANCZOS).save(os.path.join(ASSETS_DIR, "icon.png"))

        # Adaptive XML
        write_adaptive_xml(
            os.path.join(anydpi_dir, f"ic_launcher_{slug}.xml"),
            f"ic_launcher_{slug}_bg",
            f"ic_launcher_{slug}_fg",
        )

        # Adaptive mipmap densities
        for density, px in ADAPTIVE_SIZES.items():
            d_dir = os.path.join(RES_DIR, f"mipmap-{density}")
            os.makedirs(d_dir, exist_ok=True)
            bg_108.resize((px, px), Image.LANCZOS).save(os.path.join(d_dir, f"ic_launcher_{slug}_bg.png"))
            fg_108.resize((px, px), Image.LANCZOS).save(os.path.join(d_dir, f"ic_launcher_{slug}_fg.png"))
            if slug == "coral_light":
                bg_108.resize((px, px), Image.LANCZOS).save(os.path.join(d_dir, "ic_launcher_background.png"))
                fg_108.resize((px, px), Image.LANCZOS).save(os.path.join(d_dir, "ic_launcher_foreground.png"))

        # Legacy mipmap densities
        legacy_sq = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
        legacy_sq.paste(full_72, (0, 0), sq_mask_legacy)
        legacy_rd = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
        legacy_rd.paste(full_72, (0, 0), circ_mask)
        for density, px in LEGACY_SIZES.items():
            d_dir = os.path.join(RES_DIR, f"mipmap-{density}")
            os.makedirs(d_dir, exist_ok=True)
            legacy_sq.resize((px, px), Image.LANCZOS).save(os.path.join(d_dir, f"ic_launcher_{slug}.png"))
            if slug == "coral_light":
                legacy_sq.resize((px, px), Image.LANCZOS).save(os.path.join(d_dir, "ic_launcher.png"))
                legacy_rd.resize((px, px), Image.LANCZOS).save(os.path.join(d_dir, "ic_launcher_round.png"))

        previews_for_board.append((label, sq_full))
        print(f"Exported icon set: {slug}")

    # Default ic_launcher / ic_launcher_round point to coral_light
    write_adaptive_xml(os.path.join(anydpi_dir, "ic_launcher.xml"), "ic_launcher_background", "ic_launcher_foreground")
    write_adaptive_xml(os.path.join(anydpi_dir, "ic_launcher_round.xml"), "ic_launcher_background", "ic_launcher_foreground")

    # Render a 4x2 comparison sheet to docs/logos for visual verification
    W, H = 1480, 820
    board = Image.new("RGBA", (W, H), (26, 28, 35, 255))
    draw = ImageDraw.Draw(board)
    try:
        font = ImageFont.truetype("/usr/share/fonts/TTF/DejaVuSans-Bold.ttf", 22)
    except Exception:
        font = ImageFont.load_default()
    for idx, (label, sq_img) in enumerate(previews_for_board):
        row, col = divmod(idx, 4)
        x = 60 + col * 350
        y = 50 + row * 380
        icon_s = sq_img.resize((270, 270), Image.LANCZOS)
        board.alpha_composite(icon_s, (x, y))
        draw.text((x + 64, y + 290), label, fill=(235, 238, 245, 255), font=font)
    out_board = os.path.join(DOCS_LOGOS, "owake_8_icons_preview.png")
    board.convert("RGB").save(out_board, quality=94)
    print(f"Saved preview board: {out_board}")


if __name__ == "__main__":
    main()
