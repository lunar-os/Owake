#!/usr/bin/env python3
"""
Procedural ColorOS 17 / Mind Pilot + OSee-inspired white-background glassy logo generator:
- Luminous porcelain-white squircle background
- Thicker, higher-radius 4 OSee corner brackets + 2 clean rounded clock hands (no circle, no center dot)
- Colorful translucent optical-glass gradient strokes with inner specular sheen & whisper-subtle tinted shadows
100% deterministic vector + NumPy/Pillow compositing. Zero AI image generation.
"""

import math
import os
import subprocess
import tempfile
import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT_DIR = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT_DIR = os.path.join(ROOT_DIR, "docs", "logos")
SIZE = 1024


def render_svg_mask(svg_body: str, size: int = SIZE) -> Image.Image:
    svg = (
        f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 1024 1024" '
        f'width="{size}" height="{size}">{svg_body}</svg>'
    )
    with tempfile.NamedTemporaryFile(suffix=".svg", mode="w", delete=False) as tf:
        tf.write(svg)
        svg_path = tf.name
    png_path = svg_path + ".png"
    try:
        subprocess.run(
            ["rsvg-convert", "-w", str(size), "-h", str(size), svg_path, "-o", png_path],
            check=True,
        )
        return Image.open(png_path).convert("RGBA")
    finally:
        for p in (svg_path, png_path):
            if os.path.exists(p):
                os.remove(p)


def make_squircle_mask(size: int = SIZE, exponent: float = 4.4, margin: int = 0) -> Image.Image:
    y, x = np.mgrid[0:size, 0:size].astype(np.float32)
    half = (size - 1) / 2.0
    r = half - margin
    nx = np.abs((x - half) / r)
    ny = np.abs((y - half) / r)
    dist = (nx ** exponent + ny ** exponent) ** (1.0 / exponent)
    aa = np.clip((1.0 - dist) * (r * 0.55) + 0.5, 0.0, 1.0)
    return Image.fromarray((aa * 255).astype(np.uint8), mode="L")


def make_gradient_field(
    stops_linear: list[tuple[float, tuple[int, int, int]]],
    angle_deg: float,
    orbs: list[tuple[float, float, float, tuple[int, int, int], float]] = (),
    size: int = SIZE,
) -> Image.Image:
    y, x = np.mgrid[0:size, 0:size].astype(np.float32) / float(size - 1)
    rad = math.radians(angle_deg)
    dx, dy = math.cos(rad), math.sin(rad)
    proj = (x - 0.5) * dx + (y - 0.5) * dy
    t = np.clip(proj + 0.5, 0.0, 1.0)

    rgb = np.zeros((size, size, 3), dtype=np.float32)
    for i in range(len(stops_linear) - 1):
        t0, c0 = stops_linear[i]
        t1, c1 = stops_linear[i + 1]
        mask = (t >= t0) & (t <= t1)
        if i == len(stops_linear) - 2:
            mask = (t >= t0) & (t <= 1.0)
        local = np.clip((t - t0) / max(t1 - t0, 1e-6), 0.0, 1.0)
        local = local * local * (3.0 - 2.0 * local)
        for ch in range(3):
            rgb[:, :, ch] = np.where(mask, c0[ch] * (1.0 - local) + c1[ch] * local, rgb[:, :, ch])

    for cx, cy, radius, color, strength in orbs:
        d2 = ((x - cx) ** 2 + (y - cy) ** 2) / (radius * radius)
        falloff = np.exp(-d2 * 2.2) * strength
        for ch in range(3):
            c_norm = color[ch] / 255.0
            base = rgb[:, :, ch] / 255.0
            blended = 1.0 - (1.0 - base) * (1.0 - c_norm * falloff)
            rgb[:, :, ch] = blended * 255.0

    rgb = np.clip(rgb, 0, 255).astype(np.uint8)
    alpha = np.full((size, size, 1), 255, dtype=np.uint8)
    return Image.fromarray(np.concatenate([rgb, alpha], axis=-1), mode="RGBA")


def make_porcelain_white_bg(
    bottom_tint: tuple[int, int, int] = (242, 246, 255),
    corner_glow: tuple[float, float, tuple[int, int, int], float] | None = None,
    size: int = SIZE,
) -> Image.Image:
    """Clean luminous ColorOS 17 white ceramic icon surface with subtle optical depth."""
    y, x = np.mgrid[0:size, 0:size].astype(np.float32) / float(size - 1)
    rgb = np.zeros((size, size, 3), dtype=np.float32)
    top = (255, 255, 255)
    t = y * y * (3.0 - 2.0 * y)
    for ch in range(3):
        rgb[:, :, ch] = top[ch] * (1.0 - t) + bottom_tint[ch] * t

    if corner_glow is not None:
        cx, cy, col, strength = corner_glow
        d2 = ((x - cx) ** 2 + (y - cy) ** 2) / (0.62 * 0.62)
        w = np.exp(-d2 * 2.0) * strength
        for ch in range(3):
            rgb[:, :, ch] = rgb[:, :, ch] * (1.0 - w) + col[ch] * w

    rgb = np.clip(rgb, 0, 255).astype(np.uint8)
    alpha = np.full((size, size, 1), 255, dtype=np.uint8)
    return Image.fromarray(np.concatenate([rgb, alpha], axis=-1), mode="RGBA")


def composite_glassy_gradient_stroke(
    base: Image.Image,
    shape_svg: str,
    gradient_field: Image.Image,
    glass_opacity: float = 0.86,
    inner_sheen_strength: float = 0.34,
    rim_width: float = 4.5,
    shadow_alpha: float = 0.14,
    shadow_blur: float = 24.0,
    shadow_offset: tuple[int, int] = (0, 10),
) -> Image.Image:
    """
    Renders a vibrant ColorOS 17 / Mind Pilot translucent colorful-glass stroke over white:
      1. Whisper-subtle color-tinted ambient shadow (colored by the gradient itself!)
      2. Translucent colorful gradient fill (lets luminous white shine subtly through!)
      3. Soft glossy inner specular highlight (upper-edge glass depth)
      4. Crisp delicate top-to-bottom specular rim
    """
    out = base.copy()
    mask_l = render_svg_mask(shape_svg).split()[3]
    mask_arr = np.array(mask_l, dtype=np.float32) / 255.0

    # 1. Ultra-subtle color-tinted ambient shadow (matches Mind Pilot floating-glass feel)
    if shadow_alpha > 0:
        sh_rgb = np.array(gradient_field.convert("RGB"), dtype=np.float32)
        # Slightly deepen the pigment for a clean soft colored cast shadow
        sh_rgb = np.clip(sh_rgb * 0.72, 0, 255).astype(np.uint8)
        sh_a = np.clip(mask_arr * shadow_alpha * 255.0, 0, 255).astype(np.uint8)
        sh_img = Image.fromarray(np.dstack([sh_rgb, sh_a]), "RGBA").filter(
            ImageFilter.GaussianBlur(shadow_blur)
        )
        shifted = Image.new("RGBA", out.size, (0, 0, 0, 0))
        shifted.paste(sh_img, shadow_offset)
        out = Image.alpha_composite(out, shifted)

    # 2. Translucent colorful gradient glass fill
    # Blend slightly blurred backdrop + rich gradient at `glass_opacity` so strokes feel translucent & glassy!
    grad_rgb = np.array(gradient_field.convert("RGB"), dtype=np.float32)

    # Compute smooth distance-from-edge interior map for realistic glossy glass volume
    dist_blur = np.array(mask_l.filter(ImageFilter.GaussianBlur(14)), dtype=np.float32) / 255.0
    # Upper-shifted mask for soft top-lit specular glass sheen inside each stroke!
    shifted_up = Image.new("L", out.size, 0)
    shifted_up.paste(mask_l, (0, 14))
    top_band = np.clip(mask_arr - (np.array(shifted_up.filter(ImageFilter.GaussianBlur(10)), dtype=np.float32) / 255.0), 0.0, 1.0)

    # Soft glossy sheen + subtle center-translucent luminous lift
    luminous_lift = (dist_blur * 0.12 + top_band * inner_sheen_strength)
    glass_rgb = np.clip(grad_rgb + (255.0 - grad_rgb) * luminous_lift[:, :, None], 0, 255).astype(np.uint8)
    glass_a = np.clip(mask_arr * glass_opacity * 255.0, 0, 255).astype(np.uint8)
    glass_layer = Image.fromarray(np.dstack([glass_rgb, glass_a]), "RGBA")
    out = Image.alpha_composite(out, glass_layer)

    # 3. Delicate vertical top-to-bottom white specular glass rim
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
        rim_intensity = np.clip(0.18 + (1.0 - norm_y) ** 1.4 * 0.55 + np.clip((norm_y - 0.65) / 0.35, 0.0, 1.0) * 0.25, 0.0, 1.0)

        rim_arr = np.zeros((out.size[1], out.size[0], 4), dtype=np.uint8)
        rim_arr[:, :, :3] = 255
        rim_arr[:, :, 3] = np.clip(rim_m * rim_intensity * 215.0, 0, 255).astype(np.uint8)
        rim_img = Image.fromarray(rim_arr, "RGBA").filter(ImageFilter.GaussianBlur(0.8))
        out = Image.alpha_composite(out, rim_img)

    return out


def svg_osee_corners_bold(
    inset: float = 186.0,
    arm: float = 176.0,
    corner: float = 140.0,
    stroke: float = 84.0,
) -> str:
    """
    OSee-proportioned 4 chunky rounded corners with a generous sweeping arc radius
    (`corner = 140` out of `arm = 176` creates that unmistakable soft ColorOS squircle frame).
    """
    lo = inset
    hi = 1024.0 - inset
    return f"""
    <g fill="none" stroke="#FFFFFF" stroke-width="{stroke}"
       stroke-linecap="round" stroke-linejoin="round">
      <path d="M {lo} {lo+arm} L {lo} {lo+corner} Q {lo} {lo} {lo+corner} {lo} L {lo+arm} {lo}"/>
      <path d="M {hi-arm} {lo} L {hi-corner} {lo} Q {hi} {lo} {hi} {lo+corner} L {hi} {lo+arm}"/>
      <path d="M {hi} {hi-arm} L {hi} {hi-corner} Q {hi} {hi} {hi-corner} {hi} L {hi-arm} {hi}"/>
      <path d="M {lo+arm} {hi} L {lo+corner} {hi} Q {lo} {hi} {lo} {hi-corner} L {lo} {hi-arm}"/>
    </g>
    """


def svg_two_hands_bold(
    cx: float = 512.0,
    cy: float = 528.0,
    minute_len: float = 178.0,
    hour_len: float = 138.0,
    hour_angle_deg: float = 142.0,
    stroke: float = 80.0,
) -> str:
    """Pure 2 bold rounded clock hands meeting cleanly at center — NO circle, NO center dot."""
    rad = math.radians(hour_angle_deg)
    hx = cx + math.cos(rad) * hour_len
    hy = cy + math.sin(rad) * hour_len
    return f"""
    <g fill="none" stroke="#FFFFFF" stroke-width="{stroke}"
       stroke-linecap="round" stroke-linejoin="round">
      <path d="M {cx:.1f} {cy - minute_len:.1f} L {cx:.1f} {cy:.1f} L {hx:.1f} {hy:.1f}"/>
    </g>
    """


# Variant A: Mind Pilot Prism (Electric Cobalt -> Cyan -> Violet -> Rose on White)
def build_variant_a() -> Image.Image:
    bg = make_porcelain_white_bg(bottom_tint=(244, 246, 255), corner_glow=(0.22, 0.22, (224, 245, 255), 0.28))
    grad = make_gradient_field(
        stops_linear=[
            (0.0, (14, 184, 238)),
            (0.38, (48, 108, 255)),
            (0.72, (138, 72, 246)),
            (1.0, (236, 78, 164)),
        ],
        angle_deg=135,
        orbs=[(0.28, 0.25, 0.45, (120, 240, 255), 0.35)],
    )
    img = composite_glassy_gradient_stroke(bg, svg_osee_corners_bold(), grad, glass_opacity=0.84, shadow_alpha=0.12)
    img = composite_glassy_gradient_stroke(img, svg_two_hands_bold(), grad, glass_opacity=0.92, shadow_alpha=0.14)
    return img


# Variant B: OSee Aqua-Sapphire (Vibrant Cyan -> Sky -> Royal Blue -> Violet on White)
def build_variant_b() -> Image.Image:
    bg = make_porcelain_white_bg(bottom_tint=(241, 248, 255), corner_glow=(0.78, 0.80, (232, 234, 255), 0.26))
    grad = make_gradient_field(
        stops_linear=[
            (0.0, (16, 212, 224)),
            (0.45, (28, 146, 255)),
            (1.0, (98, 78, 248)),
        ],
        angle_deg=132,
        orbs=[(0.22, 0.24, 0.48, (110, 250, 242), 0.36)],
    )
    img = composite_glassy_gradient_stroke(bg, svg_osee_corners_bold(), grad, glass_opacity=0.85, shadow_alpha=0.12)
    img = composite_glassy_gradient_stroke(img, svg_two_hands_bold(), grad, glass_opacity=0.93, shadow_alpha=0.14)
    return img


# Variant C: Dawn Glass (Vibrant Sunrise Coral -> Warm Peach -> Rose -> Violet on Warm White)
def build_variant_c() -> Image.Image:
    bg = make_porcelain_white_bg(bottom_tint=(255, 246, 248), corner_glow=(0.24, 0.20, (255, 238, 222), 0.30))
    grad = make_gradient_field(
        stops_linear=[
            (0.0, (255, 168, 76)),
            (0.42, (255, 92, 114)),
            (0.78, (226, 86, 164)),
            (1.0, (148, 92, 242)),
        ],
        angle_deg=138,
        orbs=[(0.25, 0.22, 0.45, (255, 210, 128), 0.32)],
    )
    img = composite_glassy_gradient_stroke(bg, svg_osee_corners_bold(), grad, glass_opacity=0.85, shadow_alpha=0.12)
    img = composite_glassy_gradient_stroke(img, svg_two_hands_bold(), grad, glass_opacity=0.92, shadow_alpha=0.14)
    return img


# Variant D: Mind Pilot Dual-Glass (Cool Sapphire-Cyan-Violet Corners + Warm Coral-Rose Hands on White)
def build_variant_d() -> Image.Image:
    bg = make_porcelain_white_bg(bottom_tint=(244, 246, 253), corner_glow=(0.50, 0.50, (255, 242, 248), 0.22))
    grad_corners = make_gradient_field(
        stops_linear=[
            (0.0, (18, 204, 238)),
            (0.50, (54, 116, 255)),
            (1.0, (136, 82, 248)),
        ],
        angle_deg=135,
    )
    grad_hands = make_gradient_field(
        stops_linear=[
            (0.0, (255, 134, 92)),
            (0.55, (244, 78, 126)),
            (1.0, (186, 76, 218)),
        ],
        angle_deg=140,
    )
    img = composite_glassy_gradient_stroke(bg, svg_osee_corners_bold(), grad_corners, glass_opacity=0.84, shadow_alpha=0.11)
    img = composite_glassy_gradient_stroke(img, svg_two_hands_bold(), grad_hands, glass_opacity=0.90, shadow_alpha=0.13)
    return img


def make_showcase(variants: list[tuple[str, str, Image.Image]]) -> Image.Image:
    sq_mask = make_squircle_mask(SIZE, exponent=4.4, margin=8)
    card_w, card_h = 540, 600
    pad = 44
    W = pad * 3 + card_w * 2
    H = 120 + pad * 3 + card_h * 2
    # Neutral ColorOS dark slate presentation background so white squircles pop crisply
    board = Image.new("RGBA", (W, H), (16, 17, 22, 255))
    draw = ImageDraw.Draw(board)

    try:
        font_title = ImageFont.truetype("/usr/share/fonts/TTF/DejaVuSans-Bold.ttf", 36)
        font_label = ImageFont.truetype("/usr/share/fonts/TTF/DejaVuSans-Bold.ttf", 24)
        font_sub = ImageFont.truetype("/usr/share/fonts/TTF/DejaVuSans.ttf", 18)
    except Exception:
        font_title = ImageFont.load_default()
        font_label = ImageFont.load_default()
        font_sub = ImageFont.load_default()

    draw.text((pad, 38), "Owake — Mind Pilot × OSee White Glass Logos", fill=(242, 244, 248, 255), font=font_title)
    draw.text((pad, 84), "Porcelain white + thicker high-radius OSee corners & glassy colorful hands", fill=(154, 160, 174, 255), font=font_sub)

    for idx, (title, subtitle, full_img) in enumerate(variants):
        row, col = divmod(idx, 2)
        x0 = pad + col * (card_w + pad)
        y0 = 126 + pad + row * (card_h + pad)

        draw.rounded_rectangle([x0, y0, x0 + card_w, y0 + card_h], radius=38, fill=(28, 30, 38, 255), outline=(60, 64, 76, 255), width=1)

        icon_sq = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
        icon_sq.paste(full_img, (0, 0), sq_mask)
        icon_small = icon_sq.resize((420, 420), Image.LANCZOS)

        sh = Image.new("RGBA", (420, 420), (0, 0, 0, 0))
        sh.putalpha(icon_small.split()[3].point(lambda a: int(a * 0.35)))
        sh = sh.filter(ImageFilter.GaussianBlur(18))
        ix = x0 + (card_w - 420) // 2
        iy = y0 + 44
        board.alpha_composite(sh, (ix, iy + 14))
        board.alpha_composite(icon_small, (ix, iy))

        draw.text((x0 + 36, y0 + 494), title, fill=(244, 246, 250, 255), font=font_label)
        draw.text((x0 + 36, y0 + 530), subtitle, fill=(164, 170, 184, 255), font=font_sub)

    return board.convert("RGB")


def main():
    os.makedirs(OUT_DIR, exist_ok=True)
    sq_mask = make_squircle_mask(SIZE, exponent=4.4, margin=0)

    specs = [
        ("owake_white_a_mind_prism", "A · Mind Pilot Prism", "Cyan -> cobalt -> violet -> rose glassy gradient on white", build_variant_a),
        ("owake_white_b_osee_aqua", "B · OSee Aqua-Blue", "Aqua -> sky -> sapphire-violet glassy gradient on white", build_variant_b),
        ("owake_white_c_dawn_coral", "C · Dawn Sunrise", "Amber -> coral -> rose -> violet glassy gradient on white", build_variant_c),
        ("owake_white_d_dual_glass", "D · Dual-Glass Split", "Cool OSee scanner corners + warm sunrise clock hands", build_variant_d),
    ]

    rendered = []
    for slug, title, sub, fn in specs:
        full_img = fn()
        full_path = os.path.join(OUT_DIR, f"{slug}.png")
        full_img.save(full_path)

        sq_img = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
        sq_img.paste(full_img, (0, 0), sq_mask)
        sq_path = os.path.join(OUT_DIR, f"{slug}_squircle.png")
        sq_img.save(sq_path)

        rendered.append((title, sub, full_img))
        print(f"Saved: {full_path}")

    board = make_showcase(rendered)
    board_path = os.path.join(OUT_DIR, "owake_white_glass_showcase.png")
    board.save(board_path, quality=95)
    print(f"Saved showcase: {board_path}")


if __name__ == "__main__":
    main()
