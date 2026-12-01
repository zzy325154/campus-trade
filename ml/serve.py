"""图像分类推理服务。

启动：
    python serve.py --model runs/model.onnx --port 8000 --backend http://localhost:8081

接口与后端 RecognitionService 的约定一致：
    POST /predict  {"imageUrl": "/uploads/xxx.jpg"}
    -> {"results": [{"category": "教材书籍", "confidence": 0.93}, ...]}
"""
import argparse
import io
import json
import urllib.request
from pathlib import Path

import numpy as np
import onnxruntime as ort
from fastapi import FastAPI, Request
from fastapi.responses import JSONResponse
from PIL import Image

MEAN = np.array([0.485, 0.456, 0.406], dtype=np.float32)
STD = np.array([0.229, 0.224, 0.225], dtype=np.float32)

app = FastAPI(title="Campus Trade Image Classifier")
session = None
classes = []
input_size = 224
backend_base = "http://localhost:8081"


def load_model(model_path: str, meta_path: str | None):
    global session, classes, input_size
    session = ort.InferenceSession(model_path, providers=["CPUExecutionProvider"])
    meta = json.loads(Path(meta_path).read_text(encoding="utf-8")) if meta_path and Path(meta_path).exists() else {}
    if meta:
        classes = meta.get("classes", [])
        input_size = meta.get("input_size", 224)


def fetch_image(url: str) -> Image.Image:
    full = url if url.startswith("http") else backend_base.rstrip("/") + "/" + url.lstrip("/")
    with urllib.request.urlopen(full, timeout=5) as resp:
        return Image.open(io.BytesIO(resp.read())).convert("RGB")


def preprocess(img: Image.Image) -> np.ndarray:
    img = img.resize((input_size, input_size))
    arr = np.asarray(img, dtype=np.float32) / 255.0
    arr = (arr - MEAN) / STD
    return np.transpose(arr, (2, 0, 1))[None, ...].astype(np.float32)


@app.get("/health")
def health():
    return {"status": "ok" if session is not None else "model_missing", "classes": len(classes)}


@app.post("/predict")
async def predict(request: Request):
    if session is None:
        return JSONResponse(status_code=503, content={"results": [], "message": "模型未加载"})
    body = await request.json()
    url = body.get("imageUrl") or body.get("url")
    if not url:
        return JSONResponse(status_code=400, content={"results": [], "message": "缺少 imageUrl"})
    try:
        img = fetch_image(url)
    except Exception as e:
        return JSONResponse(status_code=400, content={"results": [], "message": f"图片读取失败: {e}"})

    logits = session.run(None, {"input": preprocess(img)})[0][0]
    exp = np.exp(logits - logits.max())
    probs = exp / exp.sum()
    order = np.argsort(-probs)[:3]
    results = [{"category": classes[i], "confidence": round(float(probs[i]), 4)} for i in order]
    return {"results": results}


def main():
    global backend_base
    p = argparse.ArgumentParser()
    p.add_argument("--model", default="runs/model.onnx")
    p.add_argument("--meta", default="runs/model.json")
    p.add_argument("--backend", default="http://localhost:8081")
    p.add_argument("--host", default="127.0.0.1")
    p.add_argument("--port", type=int, default=8000)
    args = p.parse_args()

    backend_base = args.backend
    load_model(args.model, args.meta)

    import uvicorn
    uvicorn.run(app, host=args.host, port=args.port)


if __name__ == "__main__":
    main()
