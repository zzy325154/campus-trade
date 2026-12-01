"""把手机拍的原始照片导入到某个类别目录。

- 统一转成 jpg
- 长边压到 1200px（保留细节，控制体积）
- 去掉 EXIF（避免泄露拍摄地点）
- 按 类别_0001.jpg 递增命名，不覆盖已有文件

用法：
    python import_photos.py --class 数码电子 --src D:/photos/2026-11-28
"""
import argparse
import json
from pathlib import Path

from PIL import Image, ImageOps

EXTS = {".jpg", ".jpeg", ".png", ".webp", ".heic", ".bmp"}
MAX_SIDE = 1200


def next_index(folder: Path, prefix: str) -> int:
    used = []
    for f in folder.iterdir():
        if f.suffix.lower() == ".jpg" and f.stem.startswith(prefix + "_"):
            tail = f.stem[len(prefix) + 1:]
            if tail.isdigit():
                used.append(int(tail))
    return max(used) + 1 if used else 1


def main():
    p = argparse.ArgumentParser()
    p.add_argument("--class", dest="cls", required=True)
    p.add_argument("--src", required=True)
    p.add_argument("--data", default="dataset")
    args = p.parse_args()

    root = Path(__file__).parent
    classes = json.loads((root / "classes.json").read_text(encoding="utf-8"))
    if args.cls not in classes:
        raise SystemExit(f"类别必须在 classes.json 中: {', '.join(classes)}")

    src = Path(args.src)
    if not src.exists():
        raise SystemExit(f"源目录不存在: {src}")

    folder = root / args.data / args.cls
    folder.mkdir(parents=True, exist_ok=True)
    idx = next_index(folder, args.cls)

    files = [f for f in src.rglob("*") if f.suffix.lower() in EXTS]
    if not files:
        raise SystemExit(f"{src} 里没有找到图片")

    saved, skipped = 0, 0
    for f in files:
        try:
            with Image.open(f) as img:
                img = ImageOps.exif_transpose(img).convert("RGB")
                img.thumbnail((MAX_SIDE, MAX_SIDE))
                out = folder / f"{args.cls}_{idx:04d}.jpg"
                img.save(out, "JPEG", quality=90)
                idx += 1
                saved += 1
        except Exception as e:
            skipped += 1
            print(f"跳过 {f.name}: {e}")

    print(f"导入 {saved} 张到 {folder}，跳过 {skipped} 张（HEIC 需要先装 pillow-heif）")


if __name__ == "__main__":
    main()
