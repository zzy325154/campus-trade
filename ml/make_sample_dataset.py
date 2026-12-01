"""生成合成样例数据集，仅用于打通训练→导出→推理→后端联调链路。

真实论文实验必须使用自采的校园二手商品照片，生成数据的准确率没有参考价值。
"""
import math
import random
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter

SIZE = 256
PER_CLASS = 80


def draw_book(d, rng):
    for i in range(rng.randint(2, 4)):
        x = rng.randint(20, 80) + i * 40
        y = rng.randint(30, 90)
        d.rectangle([x, y, x + 34, y + 140], fill=(rng.randint(30, 90), rng.randint(70, 130), 200))


def draw_gadget(d, rng):
    for _ in range(rng.randint(3, 6)):
        x, y = rng.randint(40, 190), rng.randint(40, 190)
        r = rng.randint(18, 34)
        d.ellipse([x - r, y - r, x + r, y + r], fill=(180, 180, 190), outline=(60, 60, 70), width=3)


def draw_life(d, rng):
    for _ in range(rng.randint(4, 7)):
        x, y = rng.randint(50, 200), rng.randint(50, 200)
        r = rng.randint(20, 40)
        d.ellipse([x - r, y - r, x + r, y + r], fill=(60, rng.randint(140, 190), 90))


def draw_cloth(d, rng):
    for y in range(0, SIZE, 18):
        d.rectangle([0, y, SIZE, y + 9], fill=(200, rng.randint(50, 90), 70))


def draw_sport(d, rng):
    for _ in range(rng.randint(2, 4)):
        x, y = rng.randint(70, 180), rng.randint(70, 180)
        r = rng.randint(30, 55)
        d.ellipse([x - r, y - r, x + r, y + r], outline=(230, 140, 40), width=rng.randint(6, 12))


def draw_appliance(d, rng):
    step = rng.randint(28, 40)
    for x in range(0, SIZE, step):
        d.line([x, 0, x, SIZE], fill=(120, 90, 200), width=3)
    for y in range(0, SIZE, step):
        d.line([0, y, SIZE, y], fill=(120, 90, 200), width=3)


CLASSES = {
    "教材书籍": (draw_book, (240, 240, 235)),
    "数码配件": (draw_gadget, (40, 45, 55)),
    "生活用品": (draw_life, (235, 245, 230)),
    "衣物服饰": (draw_cloth, (245, 240, 235)),
    "运动器材": (draw_sport, (245, 245, 240)),
    "小家电": (draw_appliance, (240, 235, 245)),
}


def main():
    out = Path(__file__).parent / "sample_dataset"
    rng = random.Random(2026)
    for name, (fn, bg) in CLASSES.items():
        folder = out / name
        folder.mkdir(parents=True, exist_ok=True)
        for i in range(PER_CLASS):
            img = Image.new("RGB", (SIZE, SIZE), bg)
            draw = ImageDraw.Draw(img)
            fn(draw, rng)
            if rng.random() < 0.5:
                img = img.rotate(rng.uniform(-12, 12), expand=False)
            img = img.filter(ImageFilter.GaussianBlur(rng.uniform(0, 1.2)))
            img.save(folder / f"{name}_{i:03d}.png")
        print(f"{name}: {PER_CLASS} 张")
    print(f"输出目录: {out}")


if __name__ == "__main__":
    main()
