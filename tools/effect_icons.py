from __future__ import annotations

import math
from pathlib import Path

from PIL import Image, ImageChops, ImageDraw, ImageFilter

FOLDER = Path(__file__).resolve().parents[1] / 'src/main/resources/Common/UI/Custom/Crity/Effects'
DRAWN = 512
SIZE = 64
OUTLINE = (18, 20, 26, 255)


def shade(color: tuple[int, int, int], factor: float) -> tuple[int, int, int, int]:
    return tuple(max(0, min(255, round(channel * factor))) for channel in color) + (255,)


def two_tone(draw_shape, color: tuple[int, int, int], outline: int = 26) -> Image.Image:
    mask = Image.new('L', (DRAWN, DRAWN), 0)
    draw_shape(ImageDraw.Draw(mask), 255)
    grown = mask.copy()
    for _ in range(outline // 2):
        grown = grown.filter(ImageFilter.MaxFilter(3))
    image = Image.new('RGBA', (DRAWN, DRAWN), (0, 0, 0, 0))
    image.paste(OUTLINE, (0, 0), grown)
    image.paste(shade(color, 1.0), (0, 0), mask)
    right = Image.new('L', (DRAWN, DRAWN), 0)
    ImageDraw.Draw(right).polygon([(DRAWN // 2, 0), (DRAWN, 0), (DRAWN, DRAWN), (DRAWN // 2 - 40, DRAWN)], fill=255)
    image.paste(shade(color, 0.78), (0, 0), ImageChops.multiply(mask, right))
    return image


def star(cx: float, cy: float, outer: float, inner: float, turn: float = -90) -> list[tuple[float, float]]:
    points = []
    for i in range(10):
        radius = outer if i % 2 == 0 else inner
        angle = math.radians(turn + i * 36)
        points.append((cx + math.cos(angle) * radius, cy + math.sin(angle) * radius))
    return points


def stun() -> Image.Image:
    def shape(pen, fill):
        pen.polygon(star(256, 270, 190, 82), fill=fill)
    image = two_tone(shape, (255, 214, 64))
    small = two_tone(lambda pen, fill: [pen.polygon(star(86, 100, 70, 30), fill=fill), pen.polygon(star(430, 96, 56, 24), fill=fill)], (255, 240, 150), 18)
    image.alpha_composite(small)
    return image


def root() -> Image.Image:
    def shape(pen, fill):
        pen.polygon([(220, 40), (292, 40), (300, 250), (430, 420), (380, 460), (276, 330), (256, 470), (196, 470), (210, 330),
                     (120, 460), (70, 420), (212, 250)], fill=fill)
    image = two_tone(shape, (150, 98, 54))
    leaves = two_tone(lambda pen, fill: [pen.ellipse((300, 90, 440, 170), fill=fill), pen.ellipse((70, 150, 210, 230), fill=fill)], (96, 196, 84), 18)
    image.alpha_composite(leaves)
    return image


def freeze() -> Image.Image:
    def shape(pen, fill):
        for arm in range(6):
            angle = math.radians(arm * 60 - 90)
            x, y = 256 + math.cos(angle) * 200, 256 + math.sin(angle) * 200
            pen.line((256, 256, x, y), fill=fill, width=58)
            for side in (-1, 1):
                branch = angle + side * math.radians(45)
                bx, by = 256 + math.cos(angle) * 120, 256 + math.sin(angle) * 120
                pen.line((bx, by, bx + math.cos(branch) * 80, by + math.sin(branch) * 80), fill=fill, width=40)
        pen.ellipse((196, 196, 316, 316), fill=fill)
    return two_tone(shape, (120, 214, 255))


def slow() -> Image.Image:
    def shape(pen, fill):
        pen.polygon([(110, 50), (402, 50), (402, 110), (290, 256), (402, 402), (402, 462), (110, 462), (110, 402), (222, 256), (110, 110)], fill=fill)
    image = two_tone(shape, (96, 150, 255))
    sand = Image.new('RGBA', (DRAWN, DRAWN), (0, 0, 0, 0))
    ImageDraw.Draw(sand).polygon([(170, 410), (342, 410), (256, 320)], fill=(255, 226, 140, 255))
    ImageDraw.Draw(sand).polygon([(176, 120), (336, 120), (256, 210)], fill=(255, 226, 140, 255))
    image.alpha_composite(sand)
    return image


def shield(pen, fill) -> None:
    pen.polygon([(256, 40), (440, 100), (420, 300), (256, 470), (92, 300), (72, 100)], fill=fill)


def vulnerable() -> Image.Image:
    image = two_tone(shield, (232, 72, 72))
    crack = Image.new('RGBA', (DRAWN, DRAWN), (0, 0, 0, 0))
    ImageDraw.Draw(crack).line([(250, 60), (210, 180), (290, 250), (220, 340), (262, 450)], fill=OUTLINE, width=34)
    image.alpha_composite(crack)
    return image


def immune() -> Image.Image:
    image = two_tone(shield, (255, 196, 64))
    inner = two_tone(lambda pen, fill: pen.polygon([(256, 130), (350, 165), (338, 290), (256, 380), (174, 290), (162, 165)], fill=fill), (255, 236, 170), 0)
    image.alpha_composite(inner)
    return image


def flame() -> Image.Image:
    def shape(pen, fill):
        pen.polygon([(256, 30), (330, 160), (400, 120), (430, 300), (360, 440), (256, 480), (152, 440), (82, 300), (130, 170), (190, 210)], fill=fill)
    image = two_tone(shape, (255, 112, 32))
    core = two_tone(lambda pen, fill: pen.polygon([(256, 220), (320, 330), (300, 420), (256, 440), (212, 420), (192, 330)], fill=fill), (255, 214, 80), 0)
    image.alpha_composite(core)
    return image


def poison() -> Image.Image:
    def shape(pen, fill):
        pen.polygon([(256, 40), (380, 240), (400, 330), (360, 430), (256, 470), (152, 430), (112, 330), (132, 240)], fill=fill)
    image = two_tone(shape, (150, 230, 60))
    bubbles = Image.new('RGBA', (DRAWN, DRAWN), (0, 0, 0, 0))
    pen = ImageDraw.Draw(bubbles)
    pen.ellipse((190, 300, 250, 360), fill=OUTLINE)
    pen.ellipse((270, 250, 310, 290), fill=OUTLINE)
    image.alpha_composite(bubbles)
    return image


def bleed() -> Image.Image:
    def shape(pen, fill):
        pen.polygon([(256, 40), (360, 230), (390, 330), (350, 430), (256, 470), (162, 430), (122, 330), (152, 230)], fill=fill)
    return two_tone(shape, (200, 30, 48))


def heart(pen, fill) -> None:
    pen.ellipse((70, 80, 270, 280), fill=fill)
    pen.ellipse((242, 80, 442, 280), fill=fill)
    pen.polygon([(80, 220), (432, 220), (256, 450)], fill=fill)


def plus(image: Image.Image, color: tuple[int, int, int]) -> Image.Image:
    cross = two_tone(lambda pen, fill: [pen.rectangle((330, 250, 390, 460), fill=fill), pen.rectangle((255, 325, 465, 385), fill=fill)], color, 22)
    image.alpha_composite(cross)
    return image


def regen() -> Image.Image:
    return plus(two_tone(heart, (226, 46, 100)), (80, 210, 120))


def stamina() -> Image.Image:
    def shape(pen, fill):
        pen.polygon([(300, 30), (140, 280), (250, 280), (190, 480), (380, 210), (270, 210), (330, 30)], fill=fill)
    return two_tone(shape, (244, 182, 64))


def mana() -> Image.Image:
    def shape(pen, fill):
        pen.polygon([(256, 40), (420, 256), (256, 470), (92, 256)], fill=fill)
    return two_tone(shape, (90, 140, 255))


def chevrons(color: tuple[int, int, int], up: bool) -> Image.Image:
    def shape(pen, fill):
        for top in (90, 230):
            tip, base = (top, top + 120) if up else (top + 120, top)
            pen.polygon([(256, tip), (430, base), (430, base + (70 if up else -70)), (256, tip + (70 if up else -70)), (82, base + (70 if up else -70)), (82, base)], fill=fill)
    return two_tone(shape, color)


def lock() -> Image.Image:
    image = Image.new('RGBA', (DRAWN, DRAWN), (0, 0, 0, 0))
    shackle = ImageDraw.Draw(image)
    shackle.arc((140, 50, 372, 300), 180, 360, fill=OUTLINE, width=70)
    shackle.arc((158, 68, 354, 282), 180, 360, fill=shade((214, 222, 230), 1.0), width=34)
    shackle.rectangle((140, 170, 176, 240), fill=OUTLINE)
    shackle.rectangle((336, 170, 372, 240), fill=OUTLINE)
    body = two_tone(lambda pen, fill: pen.rounded_rectangle((96, 220, 416, 470), radius=40, fill=fill), (242, 193, 78))
    image.alpha_composite(body)
    ImageDraw.Draw(image).ellipse((226, 300, 286, 360), fill=OUTLINE)
    ImageDraw.Draw(image).rectangle((246, 340, 266, 410), fill=OUTLINE)
    return image


ICONS = {
    'Stun': stun,
    'Root': root,
    'Freeze': freeze,
    'Slow': slow,
    'Vulnerable': vulnerable,
    'Immune': immune,
    'Burn': flame,
    'Poison': poison,
    'Bleed': bleed,
    'Regen': regen,
    'Stamina': stamina,
    'Mana': mana,
    'Buff': lambda: chevrons((90, 210, 110), True),
    'Debuff': lambda: chevrons((214, 70, 90), False),
}

DOCUMENT = '''Group {{
  Anchor: (Width: 30, Height: 40, Right: 4);
  LayoutMode: Top;
  Group #Icon {{ Anchor: (Width: 26, Height: 26); Background: (TexturePath: "{name}.png"); }}
  Label #Time {{ Anchor: (Height: 14); Text: ""; Style: (FontSize: 11, TextColor: #ffffff, Alignment: Center, RenderBold: true); }}
}}
'''


def main() -> None:
    FOLDER.mkdir(parents=True, exist_ok=True)
    for name, draw in ICONS.items():
        draw().resize((SIZE, SIZE), Image.LANCZOS).save(FOLDER / f'{name}.png', optimize=True)
        (FOLDER / f'{name}.ui').write_text(DOCUMENT.format(name=name))
    lock().resize((SIZE, SIZE), Image.LANCZOS).save(FOLDER.parent / 'Lock.png', optimize=True)
    print(f'{len(ICONS)} effect icons in {FOLDER}, and the lock')


if __name__ == '__main__':
    main()
