"""Draws the logo: a chunk asleep under the moon. python3 art/logo.py"""
import os, random
from PIL import Image, ImageDraw

N = 64
random.seed(7)
img = Image.new("RGBA", (N, N), (0, 0, 0, 0))
d = ImageDraw.Draw(img)
d.rounded_rectangle((0, 0, N - 1, N - 1), 9, fill=(27, 32, 58))
for x, y in ((8, 9), (17, 5), (23, 14), (6, 24), (57, 27), (36, 5), (12, 17)):
    img.putpixel((x, y), (150, 160, 205, 255))

# moon
d.ellipse((43, 5, 57, 19), fill=(255, 226, 150))
d.ellipse((39, 3, 52, 16), fill=(27, 32, 58))

# chunk: a cube seen from a corner, 2 pixels across for 1 down
CX, TOP, R, H = 32, 20, 21, 17
def shade(c, k): return tuple(max(0, min(255, int(v * k))) for v in c) + (255,)
GRASS, DIRT, STONE = (104, 170, 84), (142, 102, 72), (120, 122, 134)
for x in range(CX - R, CX + R):
    off = abs(x + 0.5 - CX)
    y0, y1 = TOP + int(off / 2), TOP + R - int(off / 2) - 1
    for y in range(y0, y1 + 1):
        img.putpixel((x, y), shade(GRASS, random.choice((0.94, 1, 1, 1.07))))
    k = 0.86 if x < CX else 0.66
    edge = random.choice((2, 3, 3, 4))
    for i in range(H):
        c = GRASS if i < edge else DIRT if i < 11 + (x // 4) % 2 else STONE
        img.putpixel((x, y1 + 1 + i), shade(c, k * random.choice((0.93, 1, 1, 1.06))))

# closed eyes and a small mouth, on the left and right faces
INK = (38, 28, 34, 255)
def on_face(x, down): return TOP + R - int(abs(x + 0.5 - CX) / 2) + down
for a, side in ((17, 1), (39, -1)):
    for i in range(8):
        dip = (0, 1, 2, 2, 2, 2, 1, 0)[i]
        for t in range(2): img.putpixel((a + i, on_face(a + i, 6 + dip + t)), INK)
for x in range(29, 35): img.putpixel((x, on_face(x, 13)), INK)

# z z z
def z(x, y, s, c):
    d.line((x, y, x + s, y), fill=c); d.line((x, y + s, x + s, y + s), fill=c); d.line((x + s, y, x, y + s), fill=c)
z(34, 12, 4, (190, 200, 240)); z(27, 6, 3, (150, 160, 205))

here = os.path.dirname(os.path.abspath(__file__))
img.resize((512, 512), Image.NEAREST).save(os.path.join(here, "logo-512.png"))
img.resize((256, 256), Image.NEAREST).save(os.path.join(here, "../src/main/resources/chunkrest.png"))
