"""把 Fashion Product Images 的 parquet 解包成分类目录。

按 masterCategory 映射到本项目的类别：
    Apparel / Footwear / Accessories -> 服饰鞋包
    Personal Care                    -> 美妆个护
    Sporting Goods                   -> 运动器材
    Home                             -> 生活用品
    Free Items                       -> 跳过

用法：
    python extract_fashion.py --parquet cache/fashion-00000.parquet --limit 300
"""
import argparse
import csv
import io
import json
from pathlib import Path

import pyarrow.parquet as pq
from PIL import Image

MAPPING = {
    "Apparel": "服饰鞋包",
    "Footwear": "服饰鞋包",
    "Accessories": "服饰鞋包",
    "Personal Care": "美妆个护",
    "Sporting Goods": "运动器材",
    "Home": "生活用品",
}


def main():
    p = argparse.ArgumentParser()
    p.add_argument("--parquet", required=True)
    p.add_argument("--limit", type=int, default=300, help="每个类别最多保存多少张")
    p.add_argument("--data", default="dataset")
    args = p.parse_args()

    root = Path(__file__).parent
    counts = {v: 0 for v in set(MAPPING.values())}
    rows = []
    skipped = 0

    pf = pq.ParquetFile(args.parquet)
    for batch in pf.iter_batches(batch_size=512,
                                 columns=["id", "masterCategory", "subCategory",
                                          "articleType", "baseColour", "productDisplayName", "image"]):
        for rec in batch.to_pylist():
            cls = MAPPING.get((rec.get("masterCategory") or "").strip())
            if not cls:
                continue
            if counts[cls] >= args.limit:
                continue
            img_field = rec.get("image") or {}
            raw = img_field.get("bytes") if isinstance(img_field, dict) else None
            if not raw:
                skipped += 1
                continue
            folder = root / args.data / cls
            folder.mkdir(parents=True, exist_ok=True)
            name = f"fashion_{rec['id']}.jpg"
            try:
                with Image.open(io.BytesIO(raw)) as img:
                    img.convert("RGB").save(folder / name, "JPEG", quality=90)
            except Exception:
                skipped += 1
                continue
            counts[cls] += 1
            rows.append([cls, name, rec.get("subCategory"), rec.get("articleType"),
                         rec.get("baseColour"), rec.get("productDisplayName")])
        if all(c >= args.limit for c in counts.values()):
            break

    out = root / args.data / "_fashion_labels.csv"
    with open(out, "w", newline="", encoding="utf-8-sig") as f:
        w = csv.writer(f)
        w.writerow(["类别", "文件", "子类", "品类", "颜色", "商品名"])
        w.writerows(rows)

    print(json.dumps(counts, ensure_ascii=False, indent=2))
    print(f"跳过 {skipped} 条，标签写入 {out}")


if __name__ == "__main__":
    main()
