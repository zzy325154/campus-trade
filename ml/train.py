"""训练校园二手商品图像分类模型。

数据集目录按 ImageFolder 组织：
    dataset/
      教材书籍/
      数码配件/
      生活用品/
      ...
"""
import argparse
import csv
import json
import random
from collections import Counter
from pathlib import Path

import torch
import torch.nn as nn
from torch.utils.data import DataLoader, Dataset
from torchvision import datasets, models, transforms
from PIL import Image


class ListDataset(Dataset):
    """按 (path, label) 列表读图，支持空类别过滤后的标签重映射。"""

    def __init__(self, samples, transform):
        self.samples = samples
        self.transform = transform

    def __len__(self):
        return len(self.samples)

    def __getitem__(self, i):
        path, label = self.samples[i]
        with Image.open(path) as img:
            return self.transform(img.convert("RGB")), label


def build_model(arch: str, num_classes: int, pretrained: bool):
    weights = None
    if pretrained:
        weights = models.MobileNet_V3_Small_Weights.DEFAULT if arch == "mobilenet_v3_small" \
            else models.ResNet18_Weights.DEFAULT
    if arch == "mobilenet_v3_small":
        model = models.mobilenet_v3_small(weights=weights)
        in_features = model.classifier[3].in_features
        model.classifier[3] = nn.Linear(in_features, num_classes)
    elif arch == "resnet18":
        model = models.resnet18(weights=weights)
        model.fc = nn.Linear(model.fc.in_features, num_classes)
    else:
        raise SystemExit(f"不支持的模型: {arch}")
    return model


def split_indices(targets, val_ratio, seed):
    by_class = {}
    for idx, t in enumerate(targets):
        by_class.setdefault(t, []).append(idx)
    rng = random.Random(seed)
    train, val = [], []
    for idxs in by_class.values():
        rng.shuffle(idxs)
        cut = max(1, int(len(idxs) * val_ratio))
        val.extend(idxs[:cut])
        train.extend(idxs[cut:])
    return train, val


def evaluate(model, loader, device, topk=(1, 3)):
    model.eval()
    correct = {k: 0 for k in topk}
    total = 0
    n_classes = None
    confusion = None
    with torch.no_grad():
        for images, labels in loader:
            images, labels = images.to(device), labels.to(device)
            logits = model(images)
            if n_classes is None:
                n_classes = logits.size(1)
                confusion = torch.zeros(n_classes, n_classes, dtype=torch.long)
            max_k = max(topk)
            _, pred = logits.topk(min(max_k, logits.size(1)), dim=1)
            for k in topk:
                hit = pred[:, :k].eq(labels.view(-1, 1)).any(dim=1)
                correct[k] += hit.sum().item()
            for p, t in zip(pred[:, 0].cpu(), labels.cpu()):
                confusion[t.long(), p.long()] += 1
            total += labels.size(0)
    return {k: correct[k] / max(total, 1) for k in topk}, confusion


def main():
    p = argparse.ArgumentParser()
    p.add_argument("--data", required=True, help="ImageFolder 根目录")
    p.add_argument("--arch", default="mobilenet_v3_small",
                   choices=["mobilenet_v3_small", "resnet18"])
    p.add_argument("--epochs", type=int, default=15)
    p.add_argument("--batch", type=int, default=32)
    p.add_argument("--lr", type=float, default=1e-4)
    p.add_argument("--val-ratio", type=float, default=0.2)
    p.add_argument("--seed", type=int, default=42)
    p.add_argument("--pretrained", action="store_true", help="使用 ImageNet 预训练权重")
    p.add_argument("--min-per-class", type=int, default=20,
                   help="少于该数量的类别自动跳过")
    p.add_argument("--out", default="runs/model.pt")
    args = p.parse_args()

    torch.manual_seed(args.seed)
    random.seed(args.seed)
    device = torch.device("cuda" if torch.cuda.is_available() else "cpu")
    print(f"设备: {device}" + (f" ({torch.cuda.get_device_name(0)})" if device.type == "cuda" else ""))

    train_tf = transforms.Compose([
        transforms.RandomResizedCrop(224, scale=(0.7, 1.0)),
        transforms.RandomHorizontalFlip(),
        transforms.ColorJitter(0.2, 0.2, 0.2),
        transforms.ToTensor(),
        transforms.Normalize([0.485, 0.456, 0.406], [0.229, 0.224, 0.225]),
    ])
    val_tf = transforms.Compose([
        transforms.Resize(256),
        transforms.CenterCrop(224),
        transforms.ToTensor(),
        transforms.Normalize([0.485, 0.456, 0.406], [0.229, 0.224, 0.225]),
    ])

    full = datasets.ImageFolder(args.data, allow_empty=True)
    counts = Counter(full.targets)
    keep = [i for i in range(len(full.classes)) if counts[i] >= args.min_per_class]
    skipped = [full.classes[i] for i in range(len(full.classes)) if i not in keep]
    if not keep:
        raise SystemExit(f"没有类别达到 {args.min_per_class} 张，无法训练")
    classes = [full.classes[i] for i in keep]
    remap = {old: new for new, old in enumerate(keep)}
    samples = [(p, remap[t]) for p, t in full.samples if t in remap]
    print(f"类别 {len(classes)} 个: {', '.join(classes)}")
    if skipped:
        print(f"跳过样本不足的类别: {', '.join(skipped)}")

    train_idx, val_idx = split_indices([t for _, t in samples], args.val_ratio, args.seed)
    train_dataset = ListDataset([samples[i] for i in train_idx], train_tf)
    val_dataset = ListDataset([samples[i] for i in val_idx], val_tf)
    train_loader = DataLoader(train_dataset, batch_size=args.batch, shuffle=True, num_workers=0)
    val_loader = DataLoader(val_dataset, batch_size=args.batch, num_workers=0)

    model = build_model(args.arch, len(classes), args.pretrained).to(device)
    criterion = nn.CrossEntropyLoss()
    optimizer = torch.optim.AdamW(model.parameters(), lr=args.lr, weight_decay=1e-4)
    scheduler = torch.optim.lr_scheduler.CosineAnnealingLR(optimizer, T_max=args.epochs)

    best_top1 = 0.0
    out_path = Path(args.out)
    out_path.parent.mkdir(parents=True, exist_ok=True)

    for epoch in range(1, args.epochs + 1):
        model.train()
        running = 0.0
        for images, labels in train_loader:
            images, labels = images.to(device), labels.to(device)
            optimizer.zero_grad()
            loss = criterion(model(images), labels)
            loss.backward()
            optimizer.step()
            running += loss.item() * labels.size(0)
        scheduler.step()

        acc, confusion = evaluate(model, val_loader, device)
        print(f"epoch {epoch:02d} loss {running / max(len(train_idx), 1):.4f} "
              f"top1 {acc[1]:.4f} top3 {acc[3]:.4f}")

        if acc[1] >= best_top1:
            best_top1 = acc[1]
            torch.save({
                "state_dict": model.state_dict(),
                "arch": args.arch,
                "classes": classes,
                "input_size": 224,
                "top1": acc[1],
                "top3": acc[3],
            }, out_path)

    # 用最佳权重再跑一次验证集，输出混淆矩阵
    ckpt = torch.load(out_path, map_location=device)
    model.load_state_dict(ckpt["state_dict"])
    acc, confusion = evaluate(model, val_loader, device)
    print(f"best top1 {acc[1]:.4f} top3 {acc[3]:.4f}")

    matrix_path = out_path.with_suffix(".confusion.csv")
    with open(matrix_path, "w", newline="", encoding="utf-8") as f:
        writer = csv.writer(f)
        writer.writerow(["actual\\pred"] + classes)
        for i, name in enumerate(classes):
            writer.writerow([name] + confusion[i].tolist())

    meta = {"arch": args.arch, "classes": classes,
            "top1": round(acc[1], 4), "top3": round(acc[3], 4),
            "val_size": len(val_idx)}
    out_path.with_suffix(".json").write_text(json.dumps(meta, ensure_ascii=False, indent=2), encoding="utf-8")
    print(f"模型已保存: {out_path}")
    print(f"混淆矩阵: {matrix_path}")


if __name__ == "__main__":
    main()
