# 图像分类模块

## 目录

```
ml/
  train.py                 训练脚本（迁移学习，输出 Top-1 / Top-3 与混淆矩阵）
  export_onnx.py           导出 ONNX
  serve.py                 推理服务（FastAPI，供 Spring Boot 调用）
  make_sample_dataset.py   合成样例数据，仅用于打通链路
  sample_dataset/          样例数据（自动生成）
  runs/                    训练产物（model.pt / model.onnx / model.json）
```

## 数据集

真实数据按 ImageFolder 组织，每个类别一个目录：

```
dataset/
  教材书籍/  xxx.png ...
  数码配件/  xxx.png ...
  生活用品/  xxx.png ...
  衣物服饰/  xxx.png ...
  运动器材/  xxx.png ...
  小家电/    xxx.png ...
```

建议每类 250—300 张，总计 4000 张左右；类别控制在十余个粗粒度类目，粒度太细准确率上不去。

> `sample_dataset/` 是脚本生成的合成图案，**只能验证链路是否打通**，论文中的准确率必须来自自采数据。

## 环境

CPU 版：

```bash
pip install -r requirements.txt
```

GPU 版（CUDA 12.6 / 13.0 二选一，需与显卡驱动匹配，从阿里镜像装）：

```bash
pip install "torch==2.14.1+cu130" "torchvision==0.29.1+cu130" \
    --find-links https://mirrors.aliyun.com/pytorch-wheels/cu130/ \
    -i https://mirrors.aliyun.com/pypi/simple
```

注意 torch 与 torchvision 必须成对，版本不匹配会报 `operator torchvision::nms does not exist`。

## 训练与导出

```bash
python make_sample_dataset.py                 # 没有真实数据时先用它跑通
python train.py --data sample_dataset --arch mobilenet_v3_small --epochs 8 --out runs/model.pt
python export_onnx.py --model runs/model.pt --out runs/model.onnx
```

使用真实数据时加 `--pretrained` 加载 ImageNet 预训练权重，训练轮数设为 20—30，学习率 1e-4。

训练结束会打印 best Top-1 / Top-3，并在 `runs/` 下生成：

- `model.pt` 权重
- `model.json` 类别列表与指标
- `model.confusion.csv` 混淆矩阵，用于分析易混类别

## 推理服务

```bash
python serve.py --model runs/model.onnx --meta runs/model.json --port 8000
```

接口：

```
POST /predict  {"imageUrl": "/uploads/xxx.png"}
-> {"results": [{"category": "教材书籍", "confidence": 0.93}, ...]}
```

服务会按 `--backend`（默认 `http://localhost:8081`）拼接图片地址去后端取图。

## 合成数据上的验证结果

用 `make_sample_dataset.py` 生成 6 类共 480 张图，RTX 4060 上训练 15 轮：

```
设备: cuda (NVIDIA GeForce RTX 4060 Laptop GPU)
epoch 01 loss 0.5209 top1 1.0000 top3 1.0000
...
best top1 1.0000 top3 1.0000
```

合成图案区分度太高，100% 只说明训练、导出、推理、后端调用这条链路是通的，**不能作为论文准确率**。真实数据的预期目标是 Top-1 ≥ 75%、Top-3 ≥ 90%。

## 与后端对接

启动后端时指定分类服务地址：

```bash
export CLASSIFIER_URL=http://localhost:8000/predict
```

后端 `RecognitionService` 会调用该地址，取回 Top-3 写入 `t_image_recognition`，并随商品发布接口返回给前端。分类服务不可用时返回空列表，发布流程降级为手动选择分类。
