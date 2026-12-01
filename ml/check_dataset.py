"""检查数据集进度：每类张数、尺寸过小的图片、近似重复图片。

用法：
    python check_dataset.py --data dataset --target 250
"""
import argparse
import json
from pathlib import Path

import numpy as np
from PIL import Image

EXTS = {".jpg", ".jpeg", ".png", ".webp", ".bmp"}


def ahash(path: Path, size: int = 8):
    img = Image.open(path).convert("L").resize((size, size), Image.BILINEAR)
    arr = np.asarray(img, dtype=np.float32)
    bits = arr > arr.mean()
    value = 0
    for b in bits.flatten():
        value = (value << 1) | int(b)
    return value


def hamming(a: int, b: int) -> int:
    return bin(a ^ b).count("1")


def main():
    p = argparse.ArgumentParser()
    p.add_argument("--data", default="dataset")
    p.add_argument("--classes", default="classes.json")
    p.add_argument("--target", type=int, default=250, help="每类目标张数")
    p.add_argument("--min-side", type=int, default=200)
    args = p.parse_args()

    root = Path(args.data)
    classes = json.loads(Path(args.classes).read_text(encoding="utf-8"))
    print(f"{'类别':<8}{'张数':>6}{'进度':>8}  状态")
    print("-" * 46)

    total = 0
    missing = []
    for name in classes:
        folder = root / name
        if not folder.exists():
            missing.append(name)
            print(f"{name:<8}{0:>6}{'0%':>8}  目录不存在")
            continue
        files = [f for f in folder.iterdir() if f.suffix.lower() in EXTS]
        count = len(files)
        total += count
        pct = min(100, round(count / args.target * 100))
        bar = "#" * (pct // 10) + "-" * (10 - pct // 10)
        status = "达标" if count >= args.target else f"缺 {args.target - count} 张"
        print(f"{name:<8}{count:>6}{pct:>7}%  [{bar}] {status}")

    print("-" * 46)
    print(f"合计 {total} 张，目标 {args.target * len(classes)} 张，完成度 "
          f"{round(total / (args.target * len(classes)) * 100)}%")
    if missing:
        print(f"缺少目录（运行 init_dataset.py 创建）: {', '.join(missing)}")

    small, hashes = [], []
    for name in classes:
        folder = root / name
        if not folder.exists():
            continue
        for f in folder.iterdir():
            if f.suffix.lower() not in EXTS:
                continue
            try:
                with Image.open(f) as img:
                    if min(img.size) < args.min_side:
                        small.append((str(f), img.size))
            except Exception:
                small.append((str(f), "无法打开"))
                continue
            hashes.append((f, ahash(f), name))

    if small:
        print(f"\n尺寸过小或无法打开的图片 {len(small)} 张（建议删除或替换）:")
        for path, size in small[:10]:
            print(f"  {path} {size}")
        if len(small) > 10:
            print(f"  ... 另有 {len(small) - 10} 张")

    dups = []
    for i in range(len(hashes)):
        for j in range(i + 1, len(hashes)):
            if hamming(hashes[i][1], hashes[j][1]) <= 2:
                dups.append((hashes[i][0], hashes[j][0]))
    if dups:
        print(f"\n近似重复图片 {len(dups)} 组（同一物品多角度可保留，完全重复建议删一张）:")
        for a, b in dups[:10]:
            print(f"  {a.name}  <->  {b.name}")
        if len(dups) > 10:
            print(f"  ... 另有 {len(dups) - 10} 组")


if __name__ == "__main__":
    main()
