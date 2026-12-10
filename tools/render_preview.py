from __future__ import annotations

import io
import json
import math
import sys
import zipfile
from pathlib import Path

import numpy as np
import random

from PIL import Image, ImageDraw, ImageFilter

FOLDER = Path(__file__).resolve().parents[1] / 'src/main/resources/Common/UI/Custom/Crity'
TARGET = FOLDER / 'Preview/Target'
DUMMY = FOLDER / 'Preview/Dummy.png'
DUMMY_HEIGHT = 52
ZOOM = FOLDER / 'Preview/Zoom'
BACKDROP = FOLDER / 'Preview/Backdrop.png'
BACKDROP_SIZE = (330, 260)
VIEW_SIZE = (290, 130)
ZOOM_STEPS = (1, 1.5, 2, 2.5, 3, 4, 5, 6, 8, 10)
STANDING_FRAME = 9
MODEL = 'Server/Models/Human/Mannequin.json'
IDLE = 'Characters/Animations/Default/Idle.blockyanim'
HURT = 'Characters/Animations/Damage/Default/Hurt.blockyanim'
HEAVY = 'Characters/Animations/Damage/Default/Hurt2.blockyanim'

FPS = 10
BEAT = 10
HURT_FRAMES = 6
FRAME = 160
SUPERSAMPLE = 3
TICKS_PER_SECOND = 60
YAW, PITCH = 28.0, 8.0
BLEND_FRAMES = 2
FLASH = {0: .32, 1: .14}
CRIT_FLASH = {0: .45, 1: .25, 2: .1}

FACES = {
    'front': ((1, 5, 7, 3), (0, 0, 1)), 'back': ((4, 0, 2, 6), (0, 0, -1)), 'left': ((0, 1, 3, 2), (-1, 0, 0)),
    'right': ((5, 4, 6, 7), (1, 0, 0)), 'top': ((3, 7, 6, 2), (0, 1, 0)), 'bottom': ((0, 4, 5, 1), (0, -1, 0)),
}
FACE_SPAN = {'front': (0, 1), 'back': (0, 1), 'left': (2, 1), 'right': (2, 1), 'top': (0, 2), 'bottom': (0, 2)}
QUAD_AXES = {'+Z': ((1, 0, 0), (0, 1, 0), (0, 0, 1)), '-Z': ((-1, 0, 0), (0, 1, 0), (0, 0, -1)),
             '+X': ((0, 0, -1), (0, 1, 0), (1, 0, 0)), '-X': ((0, 0, 1), (0, 1, 0), (-1, 0, 0)),
             '+Y': ((1, 0, 0), (0, 0, -1), (0, 1, 0)), '-Y': ((1, 0, 0), (0, 0, 1), (0, -1, 0))}


def quaternion(q) -> np.ndarray:
    x, y, z, w = (float(q.get(k, 0 if k != 'w' else 1)) for k in ('x', 'y', 'z', 'w'))
    n = math.sqrt(x * x + y * y + z * z + w * w) or 1.0
    return np.array([x, y, z, w]) / n


def matrix(q: np.ndarray) -> np.ndarray:
    x, y, z, w = q
    return np.array([[1 - 2 * (y * y + z * z), 2 * (x * y - z * w), 2 * (x * z + y * w)],
                     [2 * (x * y + z * w), 1 - 2 * (x * x + z * z), 2 * (y * z - x * w)],
                     [2 * (x * z - y * w), 2 * (y * z + x * w), 1 - 2 * (x * x + y * y)]])


def slerp(a: np.ndarray, b: np.ndarray, t: float) -> np.ndarray:
    dot = float(np.dot(a, b))
    if dot < 0:
        b, dot = -b, -dot
    if dot > .9995:
        mixed = a + (b - a) * t
        return mixed / np.linalg.norm(mixed)
    angle = math.acos(dot)
    return (math.sin((1 - t) * angle) * a + math.sin(t * angle) * b) / math.sin(angle)


def vec(d, default=(0.0, 0.0, 0.0)) -> np.ndarray:
    if d is None:
        return np.array(default, dtype=float)
    return np.array([float(d.get(axis, default[i])) for i, axis in enumerate('xyz')])


class Assets:
    def __init__(self, path: Path):
        self.zip = zipfile.ZipFile(path)

    def json(self, name: str) -> dict:
        return json.loads(self.zip.read(name))

    def common(self, name: str) -> dict:
        return self.json('Common/' + name)

    def sheet(self, name: str) -> np.ndarray:
        return np.asarray(Image.open(io.BytesIO(self.zip.read('Common/' + name))).convert('RGBA'))


class Animation:
    def __init__(self, data: dict):
        self.tracks = data.get('nodeAnimations', {})

    @staticmethod
    def sample(keys: list, tick: float, blend, rest):
        if not keys:
            return rest
        if tick <= keys[0]['time']:
            return blend(keys[0], keys[0], 0)
        for left, right in zip(keys, keys[1:]):
            if left['time'] <= tick <= right['time']:
                span = right['time'] - left['time']
                return blend(left, right, 0 if span == 0 else (tick - left['time']) / span)
        return blend(keys[-1], keys[-1], 0)

    def at(self, tick: float) -> 'Pose':
        return Pose(self, tick)

    def pose(self, name: str, tick: float):
        track = self.tracks.get(name, {})
        turn = self.sample(track.get('orientation', []), tick,
                           lambda a, b, t: slerp(quaternion(a['delta']), quaternion(b['delta']), t), np.array([0, 0, 0, 1.0]))
        shift = self.sample(track.get('position', []), tick, lambda a, b, t: vec(a['delta']) + (vec(b['delta']) - vec(a['delta'])) * t,
                            np.zeros(3))
        return turn, shift


class Pose:
    def __init__(self, animation: Animation, tick: float, toward: 'Pose | None' = None, weight: float = 0.0):
        self.animation, self.tick, self.toward, self.weight = animation, tick, toward, weight

    def blend(self, toward: 'Pose', weight: float) -> 'Pose':
        return Pose(self.animation, self.tick, toward, weight)

    def get(self, name: str):
        turn, shift = self.animation.pose(name, self.tick)
        if self.toward is None or self.weight <= 0:
            return turn, shift
        other_turn, other_shift = self.toward.get(name)
        return slerp(turn, other_turn, self.weight), shift + (other_shift - shift) * self.weight


def corner(angle: int, u: int, v: int, read_w: int, read_h: int) -> tuple:
    if angle == 90:
        return u - read_w, v
    if angle == 180:
        return u - read_w, v - read_h
    if angle == 270:
        return u, v - read_h
    return u, v


def patch(sheet: np.ndarray, layout: dict | None, width: int, height: int) -> np.ndarray | None:
    if layout is None:
        return None
    angle = int(layout.get('angle', 0)) % 360
    read_w, read_h = (height, width) if angle in (90, 270) else (width, height)
    u, v = int(layout.get('offset', {}).get('x', 0)), int(layout.get('offset', {}).get('y', 0))
    u, v = corner(angle, u, v, read_w, read_h)
    rows = np.clip(np.arange(v, v + max(read_h, 1)), 0, sheet.shape[0] - 1)
    cols = np.clip(np.arange(u, u + max(read_w, 1)), 0, sheet.shape[1] - 1)
    block = sheet[np.ix_(rows, cols)]
    if angle:
        block = np.rot90(block, k=angle // 90)
    mirror = layout.get('mirror', {})
    if mirror.get('x'):
        block = block[:, ::-1]
    if mirror.get('y'):
        block = block[::-1, :]
    return block


def emit(shape: dict, turn: np.ndarray, at: np.ndarray, sheet: np.ndarray, out: list) -> None:
    settings = shape.get('settings', {})
    stretch = vec(shape.get('stretch'), (1, 1, 1))
    shift = vec(shape.get('offset'))
    layouts = shape.get('textureLayout', {}) or {}
    if shape.get('type') == 'box':
        texels = vec(settings.get('size'), (1, 1, 1))
        corners = np.array([[(i >> 2 & 1) - .5, (i >> 1 & 1) - .5, (i & 1) - .5] for i in range(8)]) * texels * stretch + shift
        world = (turn @ corners.T).T + at
        for name, (index, normal) in FACES.items():
            wide, tall = (int(round(texels[a])) for a in FACE_SPAN[name])
            texture = patch(sheet, layouts.get(name), max(wide, 1), max(tall, 1))
            if texture is not None:
                out.append((world[list(index)], turn @ np.array(normal, dtype=float), texture))
    elif shape.get('type') == 'quad':
        size = settings.get('size', {})
        wide, tall = float(size.get('x', 1)), float(size.get('y', 1))
        right, up, normal = (np.array(v, dtype=float) for v in QUAD_AXES.get(settings.get('normal', '+Z'), QUAD_AXES['+Z']))
        right, up = right * wide * stretch[0], up * tall * stretch[1]
        base = shift - right / 2 - up / 2
        world = (turn @ np.array([base, base + right, base + right + up, base + up]).T).T + at
        texture = patch(sheet, layouts.get('front') or next(iter(layouts.values()), None), max(int(round(wide)), 1), max(int(round(tall)), 1))
        if texture is not None:
            out.append((world, turn @ normal, texture))


def walk(nodes: list, parent_turn, parent_at, sheet, pose: Pose, bones: dict, out: list, attached: bool) -> None:
    for node in nodes:
        name = node.get('name', '')
        if attached and name in bones:
            turn, at, centre = bones[name]
        else:
            delta_turn, delta_shift = pose.get(name)
            turn = parent_turn @ matrix(quaternion(node.get('orientation', {}))) @ matrix(delta_turn)
            at = parent_at + parent_turn @ (vec(node.get('position')) + delta_shift)
            centre = at + turn @ vec((node.get('shape') or {}).get('offset'))
            if not attached:
                bones[name] = (turn, at, centre)
        shape = node.get('shape')
        if shape and shape.get('visible', True):
            emit(shape, turn, at, sheet, out)
        walk(node.get('children', []), turn, centre, sheet, pose, bones, out, attached)


def faces_at(assets: Assets, model: dict, pose: Pose) -> list:
    out: list = []
    bones: dict = {}
    base = assets.common(model['Model'])
    walk(base['nodes'], np.eye(3), np.zeros(3), assets.sheet(model['Texture']), pose, bones, out, False)
    for part in model['Attachments']:
        walk(assets.common(part['Model'])['nodes'], np.eye(3), np.zeros(3), assets.sheet(part['Texture']), pose, bones, out, True)
    return out


def view_matrix() -> np.ndarray:
    cy, sy = math.cos(math.radians(YAW)), math.sin(math.radians(YAW))
    cp, sp = math.cos(math.radians(PITCH)), math.sin(math.radians(PITCH))
    return np.array([[1, 0, 0], [0, cp, sp], [0, -sp, cp]]) @ np.array([[cy, 0, -sy], [0, 1, 0], [sy, 0, cy]])


def bounds(frames: list) -> tuple:
    view = view_matrix()
    points = np.concatenate([(view @ corners.T).T for faces in frames for corners, _, _ in faces])
    return points[:, :2].min(0), points[:, :2].max(0)


def draw(faces: list, low, high, flash: float) -> Image.Image:
    view = view_matrix()
    light = np.array([.35, .8, .5]) / np.linalg.norm([.35, .8, .5])
    canvas = FRAME * SUPERSAMPLE
    span = float((high - low).max())
    scale = canvas * .9 / span
    centre = (low + high) / 2
    image = Image.new('RGBA', (canvas, canvas), (0, 0, 0, 0))
    pen = ImageDraw.Draw(image)

    def screen(point):
        return canvas / 2 + (point[0] - centre[0]) * scale, canvas / 2 - (point[1] - centre[1]) * scale

    placed = []
    for corners, normal, texture in faces:
        seen = (view @ corners.T).T
        placed.append((float(seen[:, 2].mean()), seen, texture, .55 + .45 * max(0.0, float(np.dot(view @ normal, light)))))
    for _, seen, texture, shade in sorted(placed, key=lambda f: f[0]):
        rows, cols = texture.shape[:2]
        a, b, c, d = seen
        for row in range(rows):
            t0, t1 = 1 - row / rows, 1 - (row + 1) / rows
            for col in range(cols):
                colour = texture[row, col]
                if colour[3] == 0:
                    continue
                s0, s1 = col / cols, (col + 1) / cols
                quad = []
                for s, t in ((s0, t0), (s1, t0), (s1, t1), (s0, t1)):
                    bottom, top = a + (b - a) * s, d + (c - d) * s
                    quad.append(screen(bottom + (top - bottom) * t))
                rgb = np.array(colour[:3], dtype=float) * shade
                rgb = rgb + (np.array([255.0, 60.0, 50.0]) - rgb) * flash
                pen.polygon(quad, fill=tuple(int(min(255, v)) for v in rgb) + (int(colour[3]),))
    return image.resize((FRAME, FRAME), Image.Resampling.LANCZOS)


def timeline(animations: dict) -> list:
    idle = animations[IDLE]
    frames = []
    for hit, hurt in enumerate((animations[HURT], animations[HURT], animations[HEAVY])):
        flashes = CRIT_FLASH if hit == 2 else FLASH
        for step in range(BEAT):
            calm = idle.at((hit * BEAT + step) * TICKS_PER_SECOND / FPS)
            if step == 0:
                pose = calm.blend(hurt.at(0), .5)
            elif step < HURT_FRAMES:
                pose = hurt.at(step * TICKS_PER_SECOND / FPS)
            elif step < HURT_FRAMES + BLEND_FRAMES:
                settle = (step - HURT_FRAMES + 1) / (BLEND_FRAMES + 1)
                pose = hurt.at((HURT_FRAMES - 1) * TICKS_PER_SECOND / FPS).blend(calm, settle)
            else:
                pose = calm
            frames.append((pose, flashes.get(step, 0.0)))
    return frames


def backdrop(width: int, height: int, ground: float = 0.62) -> Image.Image:
    horizon = int(height * ground)
    image = Image.new('RGB', (width, height))
    pen = ImageDraw.Draw(image, 'RGBA')
    for y in range(height):
        if y < horizon:
            k = y / horizon
            colour = tuple(int(a + (b - a) * k) for a, b in zip((22, 34, 46), (38, 52, 58)))
        else:
            k = (y - horizon) / max(1, height - horizon)
            colour = tuple(int(a + (b - a) * k) for a, b in zip((38, 48, 42), (24, 30, 24)))
        pen.line([(0, y), (width, y)], fill=colour)
    dice = random.Random(4)
    for _ in range(9):
        x = dice.uniform(-0.15, 1.0) * width
        peak = dice.uniform(0.15, 0.35) * height
        spread = dice.uniform(0.12, 0.2) * width
        pen.polygon([(x, horizon), (x + spread, horizon - peak), (x + spread * 2, horizon)], fill=(26, 40, 48, 120))
    for _ in range(width // 6):
        x = dice.uniform(0, width)
        y = dice.uniform(horizon + 4, height)
        pen.line([(x, y), (x + dice.uniform(0.01, 0.04) * width, y)], fill=(60, 72, 54, 90))
    image = image.filter(ImageFilter.GaussianBlur(max(1.0, width / 275)))
    fade = Image.new('L', (width, height), 0)
    ImageDraw.Draw(fade).ellipse([-width * 0.2, -height * 0.2, width * 1.2, height * 1.2], fill=255)
    fade = fade.filter(ImageFilter.GaussianBlur(min(width, height) / 6))
    return Image.composite(image, Image.new('RGB', (width, height), (8, 10, 14)), fade)


def scenes() -> None:
    backdrop(*BACKDROP_SIZE).save(BACKDROP, optimize=True)
    largest = ZOOM_STEPS[-1]
    width, height = int(VIEW_SIZE[0] * largest), int(VIEW_SIZE[1] * largest)
    tall = int(VIEW_SIZE[1] * 0.92)
    feet = height // 2 + int(tall * 0.42)
    world = backdrop(width, height, feet / height)
    target = Image.open(TARGET / f'{STANDING_FRAME}.png').resize((tall, tall), Image.Resampling.LANCZOS)
    world.paste(target, ((width - tall) // 2, feet - int(tall * 0.92)), target)
    ZOOM.mkdir(parents=True, exist_ok=True)
    for index, factor in enumerate(ZOOM_STEPS):
        w, h = width / factor, height / factor
        box = (int((width - w) / 2), int((height - h) / 2), int((width + w) / 2), int((height + h) / 2))
        world.crop(box).resize(VIEW_SIZE, Image.Resampling.LANCZOS).save(ZOOM / f'{index}.png', optimize=True)


def standing() -> None:
    frame = Image.open(TARGET / f'{STANDING_FRAME}.png')
    body = frame.crop(frame.getbbox())
    width = max(1, round(body.width * DUMMY_HEIGHT / body.height))
    body.resize((width, DUMMY_HEIGHT), Image.Resampling.LANCZOS).save(DUMMY, optimize=True)


def main(argv: list[str]) -> int:
    if len(argv) != 1:
        print('usage: python3 tools/render_preview.py /path/to/Assets.zip')
        return 2
    assets = Assets(Path(argv[0]))
    model = assets.json(MODEL)
    model = {'Model': model['Model'], 'Texture': model['Texture'], 'Attachments': model.get('DefaultAttachments', [])}
    animations = {name: Animation(assets.common(name)) for name in (IDLE, HURT, HEAVY)}
    plan = timeline(animations)
    posed = [faces_at(assets, model, pose) for pose, _ in plan]
    low, high = bounds(posed)
    TARGET.mkdir(parents=True, exist_ok=True)
    for index, (faces, (_, flash)) in enumerate(zip(posed, plan)):
        draw(faces, low, high, flash).save(TARGET / f'{index}.png', optimize=True)
    scenes()
    standing()
    print(f'{len(plan)} frames at {FPS} fps, {FRAME} px; {len(ZOOM_STEPS)} zoom views')
    return 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
