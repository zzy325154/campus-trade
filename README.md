# 校园二手交易平台

![Docker Build](https://github.com/zzy325154/campus-trade/actions/workflows/docker-build.yml/badge.svg)

面向高校闲置物品流转的二手交易系统。Spring Boot 后端 + Vue 3 前端，支持商品发布与检索、下单交易、站内消息、信用分体系，并集成了图片分类推荐。

个人独立开发，从数据库设计到容器化部署的完整链路。

## 功能

| 模块 | 说明 |
|---|---|
| 用户 | 注册登录（BCrypt 加密 + JWT）、资料维护、角色区分（学生 / 管理员） |
| 商品 | 发布、多条件检索（分类 / 关键词 / 价格区间 / 校区 / 排序）、上下架、多图上传 |
| 订单 | 下单、取消、完成交易，状态机流转 |
| 信用分 | 完成交易加分、取消订单扣分、举报成立扣分，0–150 分区间，全程流水记录 |
| 消息 | 买卖双方会话、系统通知 |
| 收藏 / 评价 / 举报 | 收藏列表、交易后互评、商品与用户举报 |
| 图片识别 | 发布时调用分类模型，返回 Top-3 推荐分类，模型不可用时回退手动选择 |
| 管理后台 | 用户管理、内容审核、举报处理、平台统计、操作日志 |

## 技术栈

**后端**：Java 21 · Spring Boot 3.3.5 · MyBatis-Plus 3.5.9 · MySQL 8 · Redis · JWT · BCrypt
**前端**：Vue 3 · Vite · Pinia · Vue Router
**模型**：Python · ONNX Runtime（商品图像分类）
**工程**：Docker 多阶段构建 · GitHub Actions · JUnit

## 核心设计

### 1. 下单并发控制：不靠锁，靠一条 SQL

判断库存和扣减放在同一条 UPDATE 里，由 InnoDB 行锁保证原子性：

```sql
UPDATE t_product
SET status = IF(stock = 1, 1, 0), stock = stock - 1, version = version + 1
WHERE id = ? AND stock > 0 AND status = 0
```

返回行数为 0 说明没抢到，直接返回 409。

**实测**：库存 10 件、200 并发请求，成功 10 单，库存归零，**零超卖**。

### 2. 幂等：令牌 + 唯一索引双保险

客户端生成 `idempotentToken` 随请求提交，`t_order` 上建唯一索引。重复提交时：

- 先查 token 是否已有订单 → 有就直接返回原订单
- 并发情况下去重靠唯一索引兜底，触发 `DuplicateKeyException` 时事务回滚，不会重复扣库存

### 3. 缓存降级

商品详情走 Redis 缓存（TTL 10 分钟）。**Redis 不可用时自动降级直查数据库**，不影响主流程：

```java
try {
    Object cached = redisTemplate.opsForValue().get(key);
    if (cached != null) return (Product) cached;
} catch (Exception e) {
    log.debug("redis unavailable, fallback to db");
}
```

下单、取消、完成交易时主动清除对应缓存。

### 4. 状态机

订单三态流转，非法流转直接拒绝：

```
待交易(0) ──完成──→ 已完成(1)
    └────取消────→ 已取消(2)
```

已完成 / 已取消的订单不能再变更，商品状态随之回滚或置为已售。

## 实测数据

| 指标 | 结果 | 方式 |
|---|---|---|
| 并发下单 | 200 并发 / 库存 10 → 成功 10 单，零超卖 | `tests/concurrency_check.py` |
| 商品列表 QPS | 361（P50 88ms） | `tests/load_test.py`，50 并发 × 10s |
| 分类接口 QPS | 742（P50 45ms） | 同上 |
| 接口自动化测试 | 37 项全部通过 | JUnit + Spring Boot Test |
| 镜像构建 | 457 MB（压缩 154 MB） | GitHub Actions |
| 容器冷启动 | 3.18 秒 | GitHub Actions |

> QPS 由 Python 客户端压测得出，是应用侧的下限估计，非极限值。

## 快速开始

### 本地运行

需要 JDK 21、MySQL 8、Redis。

```bash
# 1. 建库建表
mysql -uroot -p -e "CREATE DATABASE campus_trade DEFAULT CHARSET utf8mb4"
mysql -uroot -p campus_trade < src/main/resources/db/schema.sql

# 2. 启动后端（默认 8081）
./mvnw spring-boot:run

# 3. 启动前端
cd frontend && npm install && npm run dev
```

数据库连接通过环境变量覆盖：`DB_USER` / `DB_PASSWORD` / `REDIS_HOST` / `REDIS_PORT`。

### Docker

```bash
docker build -t campus-trade .
docker run -d -p 8081:8081 \
  -e SPRING_DATASOURCE_URL="jdbc:mysql://host:3306/campus_trade?..." \
  -e SPRING_DATA_REDIS_HOST=host \
  campus-trade
```

CI 流程见 [.github/workflows/docker-build.yml](.github/workflows/docker-build.yml)：构建镜像 → 起 MySQL/Redis → 启动容器 → 冒烟测试。

## 项目结构

```
campus-trade/
├── src/main/java/com/zzy/campustrade/
│   ├── controller/     11 个接口控制器
│   ├── service/        业务逻辑
│   ├── mapper/         MyBatis-Plus 数据访问
│   ├── entity/         实体
│   ├── config/         JWT、拦截器、Redis、MyBatis 配置
│   └── common/         统一响应、异常处理
├── src/main/resources/db/schema.sql   建表脚本（12 张表）
├── src/test/java/      JUnit 测试
├── frontend/           Vue 3 前端
├── ml/                 商品图像分类（Python + ONNX）
├── tests/              并发压测与负载测试脚本
└── docs/api.md         接口文档
```

## 测试

```bash
# 接口自动化测试
./mvnw test

# 并发防超卖验证（需先启动服务）
python tests/concurrency_check.py

# 接口压测
python tests/load_test.py 50 10
```

## 接口文档

完整接口说明见 [docs/api.md](docs/api.md)。

统一响应格式：

```json
{ "code": 0, "message": "ok", "data": {} }
```

`code = 0` 表示成功，非 0 为业务错误码（400 参数错误 / 401 未登录 / 403 无权限 / 404 不存在 / 409 状态冲突）。
