"""The hand that draws the bestiary: pen lines, washes of colour, old paper and leather. Everything works on small pictures, pixel by pixel."""
import numpy as np
from PIL import Image

INK = (52, 36, 26)
FADED = (150, 127, 96)
RED = (132, 46, 34)
PAPER = np.array([232, 217, 186.])
SIDES = ((1, 0), (-1, 0), (0, 1), (0, -1))


def noise(w, h, cell, seed):
    """Soft spots from 0 to 1, as large as the cell."""
    grid = np.random.default_rng(seed).random((h // cell + 3, w // cell + 3)).astype('f4')
    large = Image.fromarray((grid * 255).astype('u1')).resize(((w // cell + 3) * cell, (h // cell + 3) * cell), Image.BICUBIC)
    return np.asarray(large)[:h, :w] / 255.


def moved(a, dx, dy, fill):
    out = np.full_like(a, fill)
    h, w = a.shape[:2]
    out[max(dy, 0):h + min(dy, 0), max(dx, 0):w + min(dx, 0)] = a[max(-dy, 0):h - max(dy, 0), max(-dx, 0):w - max(dx, 0)]
    return out


def blend(a, b, t):
    return tuple(int(p * (1 - t) + q * t) for p, q in zip(a, b))


class Pose:
    """What is drawn after: a large picture from kit.Poses or scenes.py, as colour, faces and depth."""

    def __init__(self, file):
        self.colour, self.faces, self.depth = (np.asarray(Image.open(f'{file}_{part}.png')).astype(int) for part in ('colour', 'faces', 'depth'))

    def size_within(self, width, height):
        """How long its longer side can be."""
        h, w = self.colour.shape[:2]
        return max(w, h) * min((width - 6) / w, (height - 6) / h)

    def sample(self, size, shake, seed):
        """Each pixel of the small picture, seen through a slightly shaky hand."""
        H, W = self.colour.shape[:2]
        scale = size / max(W, H)
        w, h = int(W * scale) + 6, int(H * scale) + 6
        depth = self.depth[..., 0] * 65536 + self.depth[..., 1] * 256 + self.depth[..., 2]
        ys, xs = np.mgrid[0:h, 0:w].astype('f4')
        sx = (xs - 3 + (noise(w, h, 9, seed) - .5) * 2 * shake) / scale
        sy = (ys - 3 + (noise(w, h, 9, seed + 1) - .5) * 2 * shake) / scale
        count = colour = light = glow = 0
        fine = 4
        for a in range(fine):
            for b in range(fine):
                x, y = (sx + (a + .5) / fine / scale).astype(int), (sy + (b + .5) / fine / scale).astype(int)
                inside = (x >= 0) & (y >= 0) & (x < W) & (y < H)
                x, y = x.clip(0, W - 1), y.clip(0, H - 1)
                hit = inside & (self.colour[y, x, 3] > 0)
                count = count + hit
                colour = colour + self.colour[y, x, :3] * hit[..., None]
                light = light + self.faces[y, x, 2] * hit
                glow = glow + (self.faces[y, x, 0] > 127) * hit
                if a == b == 2:
                    away = np.where(hit, depth[y, x] / 400000., 99)
        k = np.maximum(count, 1)
        return dict(shape=count >= 7, colour=colour / k[..., None], light=light / k / 255, away=away, glow=glow / k > .5, w=w, h=h)


def ground(out, shape, seed, colour):
    """A few quick strokes under the feet."""
    h, w = shape.shape
    rng = np.random.default_rng(seed)
    low = np.where(shape.any(1))[0].max()
    feet = np.where(shape[low - 4:low + 1].any(0))[0]
    left, right = max(1, feet.min() - 9), min(w - 2, feet.max() + 12)
    for x in range(left, right):
        y = min(h - 2, low + 1 + (x // 17) % 2)
        if (x * 7 // 23) % 5 and out[y, x, 3] == 0:
            out[y, x] = (*colour, 255)


def rough(pose, size, seed=1, on_ground=True, fine=1.0):
    """A quick bare outline by somebody who only heard of the beast: shaky, broken, gone over twice, nothing filled in. With a smaller fine, lower edges are drawn too."""
    out = None
    for stroke, (shake, step, gaps, colour) in enumerate(((2.7, 9, .60, (150, 122, 92)), (1.9, .16, .20, (84, 62, 46)))):
        q = pose.sample(size, shake, seed + stroke * 31)
        shape, h, w = q['shape'], q['h'], q['w']
        if out is None:
            out = np.zeros((h, w, 4), 'u1')
        edge, fold = np.zeros_like(shape), np.zeros_like(shape)
        for dx, dy in SIDES:
            edge |= shape & ~moved(shape, dx, dy, False)
            behind = moved(q['away'], dx, dy, 0)
            fold |= shape & (behind - q['away'] > step * fine) & (behind < 90)
        # Only folds of some length, one pixel wide.
        fold &= sum(moved(fold, a, b, False).astype(int) for a in (-1, 0, 1) for b in (-1, 0, 1)) >= 3
        fold &= ~(moved(fold, 1, 0, False) & moved(fold, 0, 1, False))
        press = noise(w, h, 7, seed + stroke + 5)
        out[edge & (press > gaps * .55) | fold & (press > gaps * 1.5)] = (*colour, 255)
    if on_ground:
        ground(out, shape, seed, (120, 94, 70))
    return Image.fromarray(out)


def inked(pose, size, seed=1, on_ground=True, step=.07, clear=False, shake=1.0, thick=.80):
    """
    A finished drawing: ink lines, hatching on the sides that the sun doesn't reach, whatever their colour, and a wash of its own colours that runs over the lines a little.
    With clear, what glows gets no lines inside, so that signs on it can be read. What is small and straight, like a table, needs a hand that doesn't shake.
    The thicker the colour, the less paper shows through: black stays black.
    """
    q = pose.sample(size, shake, seed)
    shape, colour, h, w = q['shape'], q['colour'], q['h'], q['w']
    out = np.zeros((h, w, 4), 'u1')
    grey = (colour @ [.3, .59, .11]) / 255
    low, high = np.percentile(grey[shape], [3, 97])
    tone = ((grey - low) / (high - low + 1e-6)).clip(0, 1) * .62 + (q['light'] - .3).clip(0, .6) * .63
    edge, fold, side = np.zeros_like(shape), np.zeros_like(shape), np.zeros_like(shape)
    for dx, dy in SIDES:
        edge |= shape & ~moved(shape, dx, dy, False)
        fold |= shape & (moved(q['away'], dx, dy, 0) - q['away'] > step)
    for dx, dy in ((1, 0), (0, 1)):
        side |= shape & moved(shape, dx, dy, False) & (abs(moved(tone, dx, dy, 0) - tone) > .2)
    if clear:
        side &= ~q['glow']
    ys, xs = np.mgrid[0:h, 0:w]
    press = noise(w, h, 5, seed + 7)
    hatching = (q['light'] < .42) & ((xs + ys) % 4 == 0) | (q['light'] < .24) & ((xs + ys) % 4 < 2)
    lines = (edge | fold | side & (press > .35)) & ~((press > .86) & ~edge) | hatching & shape & ~q['glow']

    bright = (colour + (colour - colour.mean(-1, keepdims=True)) * .25).clip(0, 255)
    strength = thick + .22 * (noise(w, h, 7, seed + 3)[..., None] - .5)
    wash = ((PAPER * (1 - strength) + bright * strength * 1.10) / 14).round() * 14
    spill = moved(shape, 1, 1, False)
    out[spill, :3] = moved(wash, 1, 1, 0)[spill].clip(0, 255)
    out[spill, 3] = 235
    out[lines] = (*INK, 255)
    if on_ground:
        ground(out, shape, seed, INK)
    return Image.fromarray(out)


STAINS = np.array([(146, 116, 76), (176, 146, 101), (200, 173, 128), (216, 193, 150), (227, 207, 167), (234, 217, 181)], float)


def open_book(w, h, leather):
    """Leather, page edges, and two stained pages with worn rims."""
    from PIL import ImageDraw
    image = Image.new('RGBA', (w, h))
    draw = ImageDraw.Draw(image)
    draw.rounded_rectangle((0, 2, w - 1, h - 1), 3, fill=leather[0])
    draw.rounded_rectangle((1, 3, w - 2, h - 2), 3, fill=leather[1])
    draw.line((4, 4, w - 5, 4), fill=leather[2])
    a = np.asarray(image).copy()
    ys, xs = np.mgrid[0:h, 0:w]
    spots = .55 * noise(w, h, 23, 3) + .3 * noise(w, h, 7, 4) + .15 * np.random.default_rng(3).random((h, w))
    worn = noise(w, h, 4, 9) * 2.2
    top, bottom = 5, h - 7
    for left, right, is_left in ((6, w // 2 - 1, True), (w // 2, w - 7, False)):
        # The pages below this one show at the side and the foot.
        for k, edge in ((2, (158, 132, 92)), (1, (190, 165, 121))):
            a[top + k:bottom + k + 1, (left - k if is_left else left):(right + 1 if is_left else right + k + 1), :3] = edge
        rim = np.minimum(np.minimum(ys - top, bottom - ys), (xs - left) if is_left else (right - xs)).astype(float)
        fold = (right - xs) if is_left else (xs - left)
        page = (xs >= left) & (xs <= right) & (ys >= top) & (ys <= bottom) & ((rim >= (worn > 1.75) * 1) | (ys < top + 3))
        shade = 3.1 + spots * 2.6 - np.exp(-rim / 5.) * 2.0 * (.5 + noise(w, h, 11, 5)) - np.exp(-fold / 5.) * 2.6 + ((xs * 7 + ys * 13) % 5 == 0) * .25
        a[page, :3] = STAINS[shade.round().clip(0, 5).astype(int)][page]
        a[page, 3] = 255
        # Along the top the page bends away from the reader. Closed ribbons slide in behind it, through the dark gap above its edge.
        a[top, left:right + 1, :3] = (92, 66, 42)
        for k, (light, much) in enumerate((((250, 240, 214), .85), ((150, 120, 82), .45), ((150, 120, 82), .30), ((150, 120, 82), .18), ((150, 120, 82), .08))):
            row = a[top + 1 + k, left:right + 1, :3]
            a[top + 1 + k, left:right + 1, :3] = row * (1 - much) + np.array(light) * much
    image = Image.fromarray(a)
    draw = ImageDraw.Draw(image)
    for y in range(18, h - 18, 26):
        draw.line((w // 2 - 1, y, w // 2 - 1, y + 6), fill=(120, 92, 60))
    return image
