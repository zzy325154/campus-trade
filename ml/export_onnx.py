"""把训练好的 .pt 导出为 ONNX，供 Java 端 ONNX Runtime 推理。"""
import argparse

import torch

from train import build_model


def main():
    p = argparse.ArgumentParser()
    p.add_argument("--model", default="runs/model.pt")
    p.add_argument("--out", default="runs/model.onnx")
    args = p.parse_args()

    ckpt = torch.load(args.model, map_location="cpu")
    model = build_model(ckpt["arch"], len(ckpt["classes"]), pretrained=False)
    model.load_state_dict(ckpt["state_dict"])
    model.eval()

    dummy = torch.randn(1, 3, ckpt["input_size"], ckpt["input_size"])
    torch.onnx.export(
        model, dummy, args.out,
        input_names=["input"], output_names=["logits"],
        dynamic_axes={"input": {0: "batch"}, "logits": {0: "batch"}},
        opset_version=17,
    )
    print(f"ONNX 已导出: {args.out}，类别数 {len(ckpt['classes'])}")


if __name__ == "__main__":
    main()
