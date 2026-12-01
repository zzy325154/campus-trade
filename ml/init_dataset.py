"""按 classes.json 创建数据集目录，已存在的跳过。"""
import json
from pathlib import Path

ROOT = Path(__file__).parent
classes = json.loads((ROOT / "classes.json").read_text(encoding="utf-8"))
base = ROOT / "dataset"
for name in classes:
    (base / name).mkdir(parents=True, exist_ok=True)
print(f"已准备 {len(classes)} 个类别目录: {base}")
