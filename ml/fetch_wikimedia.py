"""从维基共享资源抓取 CC 授权图片，作为链路演练用的临时数据。

论文正式实验必须使用自采校园商品照片；本脚本抓取的图片需在论文中注明来源与许可证。
每个类别会写一份 _sources.csv，记录文件名、来源页、作者、许可证。

用法：
    python fetch_wikimedia.py --class 数码电子 --limit 15
    python fetch_wikimedia.py --all --limit 15
"""
import argparse
import csv
import json
import time
import urllib.parse
import urllib.request
from pathlib import Path

from PIL import Image

API = "https://commons.wikimedia.org/w/api.php"
UA = {"User-Agent": "campus-trade-thesis/1.0 (student project)"}

TERMS = {
    "数码电子": ["headphones", "smartphone", "laptop computer", "power bank",
                 "usb cable", "computer keyboard", "wireless mouse"],
    "图书教材": ["textbook", "books", "novel book", "dictionary book", "paperback book"],
    "生活用品": ["water bottle", "umbrella", "laundry basket", "clothes hanger",
                 "towel", "mug cup"],
    "服饰鞋包": ["sneakers", "jacket clothing", "handbag", "backpack", "baseball cap"],
    "运动器材": ["dumbbell", "football ball", "badminton racket", "skipping rope",
                 "skateboard", "basketball ball"],
    "美妆个护": ["cosmetics", "shampoo bottle", "hair dryer", "perfume bottle",
                 "skin care cream"],
    "宿舍家具": ["desk lamp", "office chair", "bookshelf", "storage box", "bedside table"],
    "文具办公": ["stationery", "notebook paper", "ballpoint pen", "pencil case",
                 "scissors office"],
    "厨房小电": ["electric kettle", "rice cooker", "blender", "toaster",
                 "microwave oven"],
    "乐器玩具": ["guitar", "ukulele", "violin", "plush toy", "toy blocks"],
    "其他": [],
}


def api(params):
    url = API + "?" + urllib.parse.urlencode(params)
    req = urllib.request.Request(url, headers=UA)
    with urllib.request.urlopen(req, timeout=20) as r:
        return json.loads(r.read().decode("utf-8"))


def search(term, limit):
    data = api({
        "action": "query", "format": "json",
        "generator": "search",
        "gsrsearch": f"filetype:bitmap {term}",
        "gsrnamespace": "6", "gsrlimit": str(limit),
        "prop": "imageinfo", "iiprop": "url|extmetadata",
        "iiurlwidth": "900",
    })
    return list((data.get("query") or {}).get("pages", {}).values())


def main():
    p = argparse.ArgumentParser()
    p.add_argument("--class", dest="cls")
    p.add_argument("--all", action="store_true")
    p.add_argument("--limit", type=int, default=15)
    p.add_argument("--data", default="dataset")
    args = p.parse_args()

    root = Path(__file__).parent
    classes = json.loads((root / "classes.json").read_text(encoding="utf-8"))
    targets = classes if args.all else [args.cls]
    if not targets or targets[0] not in classes:
        raise SystemExit("请用 --class <类别> 或 --all")

    for cls in targets:
        folder = root / args.data / cls
        folder.mkdir(parents=True, exist_ok=True)
        rows, saved = [], 0
        for term in TERMS.get(cls, []):
            need = args.limit - saved
            if need <= 0:
                break
            try:
                pages = search(term, need)
            except Exception as e:
                print(f"  搜索 {term} 失败: {e}")
                continue
            for page in pages:
                if saved >= args.limit:
                    break
                info = (page.get("imageinfo") or [{}])[0]
                url = info.get("thumburl") or info.get("url")
                if not url:
                    continue
                name = f"{cls}_wiki_{saved + 1:03d}.jpg"
                dest = folder / name
                try:
                    req = urllib.request.Request(url, headers=UA)
                    with urllib.request.urlopen(req, timeout=25) as r:
                        dest.write_bytes(r.read())
                    with Image.open(dest) as img:
                        if min(img.size) < 300:
                            dest.unlink()
                            continue
                except Exception as e:
                    print(f"  下载失败 {page.get('title')}: {e}")
                    dest.unlink(missing_ok=True)
                    continue
                meta = info.get("extmetadata") or {}
                rows.append([
                    name,
                    page.get("title", ""),
                    (meta.get("Artist") or {}).get("value", "").replace("\n", " ")[:120],
                    (meta.get("LicenseShortName") or {}).get("value", ""),
                    info.get("descriptionurl", ""),
                ])
                saved += 1
            time.sleep(0.5)
        if rows:
            with open(folder / "_sources.csv", "w", newline="", encoding="utf-8-sig") as f:
                w = csv.writer(f)
                w.writerow(["文件", "原始页面", "作者", "许可证", "说明页"])
                w.writerows(rows)
        print(f"{cls}: 下载 {saved} 张")


if __name__ == "__main__":
    main()
