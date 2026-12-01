# 校园二手物品交易平台 接口说明

版本：v1（2027 届毕业设计）
服务地址：`http://localhost:8081`
所有接口前缀：`/api`

## 1. 通用约定

### 1.1 请求

- 请求体格式：`application/json`，字段名使用小驼峰
- 文件上传：`multipart/form-data`
- 鉴权：除 `/api/auth/**` 和 `/api/categories` 外，均需在请求头携带
  `Authorization: Bearer <token>`
- 管理员接口要求当前用户的 `role = 1`，否则返回 403

### 1.2 响应

HTTP 状态码统一为 200，业务结果由 `code` 表示：

```json
{
  "code": 0,
  "message": "ok",
  "data": {}
}
```

| code | 含义 |
|---|---|
| 0 | 成功 |
| 400 | 参数校验失败或业务规则不满足 |
| 401 | 未登录、token 失效、用户名或密码错误 |
| 403 | 无权限、账号被封禁、信用分不足 |
| 404 | 资源不存在 |
| 409 | 状态冲突（重复下单、订单状态已变化、重复评价） |
| 500 | 服务器内部错误 |

### 1.3 分页结构

分页接口的 `data` 为：

```json
{
  "records": [],
  "total": 100,
  "size": 20,
  "current": 1,
  "pages": 5
}
```

## 2. 认证

### 2.1 注册

`POST /api/auth/register`

| 字段 | 类型 | 必填 | 说明 |
|---|---|---|---|
| username | string | 是 | 4—32 位，唯一 |
| password | string | 是 | 6—64 位 |
| nickname | string | 是 | 昵称 |
| school | string | 否 | 学校 |
| campus | string | 否 | 校区 |

响应：`{ "userId": 1, "token": "..." }`

### 2.2 登录

`POST /api/auth/login`

| 字段 | 类型 | 必填 |
|---|---|---|
| username | string | 是 |
| password | string | 是 |

响应：

```json
{
  "userId": 1,
  "nickname": "张三",
  "creditScore": 100,
  "role": 0,
  "token": "eyJhbGciOi..."
}
```

`role` 为 0 学生、1 管理员，前端据此决定是否展示后台入口。

## 3. 商品

### 3.1 发布商品

`POST /api/products`（需登录）

| 字段 | 类型 | 必填 | 说明 |
|---|---|---|---|
| title | string | 是 | 标题，不超过 100 字 |
| description | string | 否 | 描述 |
| price | number | 是 | 售价，大于 0 |
| originalPrice | number | 否 | 原价 |
| categoryId | int | 否 | 分类，缺省 0 |
| conditionLevel | int | 否 | 成色 1—5 |
| campus | string | 否 | 校区 |
| tradeLocation | string | 否 | 交易地点 |
| stock | int | 否 | 库存，缺省 1 |
| images | string[] | 否 | 图片地址数组，顺序即展示顺序 |

信用分低于 60 返回 403。

响应：`data` 为商品 id。

### 3.2 商品列表

`GET /api/products`

| 参数 | 类型 | 默认 | 说明 |
|---|---|---|---|
| page | int | 1 | 页码 |
| size | int | 20 | 每页条数 |
| categoryId | int | — | 分类筛选 |
| keyword | string | — | 标题模糊搜索 |
| minPrice / maxPrice | number | — | 价格区间 |
| campus | string | — | 校区 |
| sort | string | — | `price_asc`、`price_desc`，缺省按发布时间倒序 |
| sellerId | long | — | 只看某个卖家发布的商品 |

只返回在售商品（status = 0）。每条记录附带 `cover` 字段（首图地址），无图时为 null。

### 3.3 商品详情

`GET /api/products/{id}`

详情走 Redis 缓存，缓存不可用时直接查库；每次请求浏览量加 1。

### 3.4 商品图片

`GET /api/products/{id}/images`

响应：`[{ "id": 1, "productId": 1, "url": "/uploads/xx.jpg", "sort": 0 }]`

### 3.5 图片分类推荐

`POST /api/products/{id}/recognize?imageUrl=/uploads/xx.jpg`

发布前预览（不绑定商品）：`POST /api/recognize?imageUrl=...`

响应：

```json
[
  { "category": "教材书籍", "confidence": 0.93 },
  { "category": "文具", "confidence": 0.04 }
]
```

模型未配置时返回空数组，前端应回退为手动选择分类。

### 3.6 分类列表

`GET /api/categories`（免登录）

### 3.7 我的发布

`GET /api/products/mine?page=1&size=20`

返回当前用户发布的全部商品（含已售、已下架），字段与商品列表一致。

### 3.8 卖家下架

`POST /api/products/{id}/offline`

只能下架自己发布的、状态为在售的商品；已预订的商品返回 409。

### 3.9 卖家重新上架

`POST /api/products/{id}/online`

只能上架自己已下架且库存大于 0 的商品。

## 3A. 用户简要信息

`GET /api/users/{id}/brief`

```json
{
  "id": 7,
  "nickname": "演示同学",
  "campus": "龙泉校区",
  "creditScore": 104,
  "level": "优秀"
}
```

用于商品详情展示卖家、会话列表展示对方昵称。

## 4. 图片上传

`POST /api/upload`（需登录，`multipart/form-data`）

| 参数 | 类型 | 说明 |
|---|---|---|
| file | file | 单张不超过 5MB，仅 jpg/jpeg/png/webp |

响应：`{ "url": "/uploads/3f2a....jpg" }`

上传后的地址可直接用于发布商品，展示地址为 `http://localhost:8081/uploads/xxx.jpg`。

## 5. 收藏

| 接口 | 方法 | 说明 |
|---|---|---|
| `/api/favorites/{productId}` | POST | 收藏，重复收藏不报错 |
| `/api/favorites/{productId}` | DELETE | 取消收藏 |
| `/api/favorites` | GET | 我的收藏，参数 page、size |

## 6. 订单

### 6.1 下单

`POST /api/orders`

| 字段 | 类型 | 必填 | 说明 |
|---|---|---|---|
| productId | long | 是 | 商品 id |
| idempotentToken | string | 是 | 客户端生成的幂等令牌，重试须复用同一个值 |

- 同一令牌重复提交返回同一订单
- 商品被他人抢先下单返回 409
- 不能购买自己发布的商品，返回 400

### 6.2 订单状态流转

| 接口 | 方法 | 说明 |
|---|---|---|
| `/api/orders/{id}/finish` | POST | 完成交易，买家或卖家均可操作；商品置为已售，双方信用重算 |
| `/api/orders/{id}/cancel` | POST | 取消订单，参数 reason 可选；库存归还，买家信用重算 |
| `/api/orders/bought` | GET | 我买到的订单列表 |
| `/api/orders/sold` | GET | 我卖出的订单列表 |

订单状态：`0 待交易`、`1 已完成`、`2 已取消`。状态不合法或版本冲突时返回 409。

订单列表额外返回 `productTitle`，便于前端直接展示商品名。

## 7. 评价

### 7.1 评价订单

`POST /api/orders/{orderId}/reviews`

| 字段 | 类型 | 必填 | 说明 |
|---|---|---|---|
| rating | int | 是 | 1—5 星 |
| content | string | 否 | 不超过 500 字 |

- 仅订单完成后可评价
- 买家评卖家、卖家评买家，评价对象由系统判定
- 同一订单同一人重复评价返回 409

### 7.2 用户收到的评价

`GET /api/users/{userId}/reviews?page=1&size=20`

## 8. 站内消息

### 8.1 发送消息

`POST /api/messages`

| 字段 | 类型 | 必填 | 说明 |
|---|---|---|---|
| toUserId | long | 是 | 接收人 |
| productId | long | 否 | 关联商品 |
| content | string | 是 | 不超过 1000 字 |

不能给自己发消息；对方封禁或自己信用分低于 60 返回 403。

### 8.2 会话列表

`GET /api/conversations`

响应：`[{ "conversationId": "1:2", "lastTime": "...", "messageCount": 12 }]`

会话 id 由双方用户 id 升序拼接，前端原样回传即可。

### 8.3 会话消息

`GET /api/conversations/{conversationId}/messages?page=1&size=30`

非会话参与方访问返回 403。

## 9. 举报

`POST /api/reports`

| 字段 | 类型 | 必填 | 说明 |
|---|---|---|---|
| targetType | int | 是 | 1 商品、2 用户 |
| targetId | long | 是 | 被举报对象 id |
| reason | string | 是 | 不超过 255 字 |

不能举报自己发布的商品或自己本人。

## 10. 信用

### 10.1 我的信用

`GET /api/credit/me`

```json
{
  "score": 104,
  "level": "优秀",
  "indicators": {
    "completionRate": 0.75,
    "reviewScore": 0.85,
    "reportScore": 1.0,
    "activity": 0.316
  }
}
```

等级：≥90 优秀、80—89 良好、70—79 中等、60—69 较差、<60 差。

### 10.2 他人信用

`GET /api/credit/users/{id}`，结构同上。

### 10.3 权重

`GET /api/credit/weights`

```json
{
  "ahp": [0.4668, 0.2776, 0.1603, 0.0953],
  "combined": [0.4668, 0.2776, 0.1603, 0.0953],
  "consistencyRatio": 0.0115
}
```

权重计算方式见 `docs/credit-rules.md`。

### 10.4 信用变动流水

`GET /api/credit/logs?page=1&size=10`

返回当前用户的信用分变动记录，按时间倒序，字段含 `delta`、`reason`、`balance`、`createdAt`。

## 11. 后台管理（需管理员）

| 接口 | 方法 | 参数 | 说明 |
|---|---|---|---|
| `/api/admin/users` | GET | keyword、page、size | 用户列表，密码字段已清空 |
| `/api/admin/users/{id}/status` | PUT | status（0 封禁、1 正常） | 封禁或解封 |
| `/api/admin/products` | GET | status、keyword、page、size | 商品列表 |
| `/api/admin/products/{id}/status` | PUT | status（0 上架、3 下架） | 商品审核 |
| `/api/admin/reports` | GET | status、page、size | 举报列表，0 待处理；每条附带 `targetLabel`（商品标题或用户昵称） |
| `/api/admin/reports/{id}/handle` | PUT | result（1 成立、2 驳回） | 处理举报，成立时下架商品并重算信用 |
| `/api/admin/logs` | GET | action、page、size | 操作日志，action 可取 USER_STATUS、PRODUCT_AUDIT、REPORT_HANDLE |

## 12. 统计分析（需管理员）

| 接口 | 说明 |
|---|---|
| `/api/admin/stats/overview` | 用户数、在售商品数、订单数、完成订单数、待处理举报数 |
| `/api/admin/stats/trend` | 近 30 天每日订单量 |
| `/api/admin/stats/categories` | 在售商品品类分布 Top 10 |
| `/api/admin/stats/active-sellers` | 成交笔数最多的卖家 Top 10 |

## 13. 典型调用流程

**发布商品**

1. `POST /api/upload` 上传图片，拿到 `url`
2. `POST /api/products/{id}/recognize`（可选）获取分类推荐
3. `POST /api/products` 提交商品信息与图片地址

**交易**

1. 买家 `GET /api/products` 浏览，`GET /api/products/{id}` 查看详情
2. `POST /api/favorites/{productId}` 收藏，`GET /api/conversations` 与卖家沟通
3. `POST /api/orders` 下单（携带幂等令牌）
4. 见面交易后 `POST /api/orders/{id}/finish` 完成
5. 双方 `POST /api/orders/{orderId}/reviews` 互评，信用分自动重算

## 14. 数据模型摘要

| 表 | 关键字段 |
|---|---|
| t_user | id、username、nickname、campus、real_name_verified、credit_score、status、role |
| t_product | id、seller_id、category_id、title、price、condition_level、campus、stock、status、version |
| t_product_image | id、product_id、url、sort |
| t_order | id、order_no、buyer_id、seller_id、product_id、amount、status、idempotent_token、version |
| t_review | id、order_id、reviewer_id、reviewee_id、rating、content |
| t_message | id、conversation_id、from_user_id、to_user_id、product_id、content |
| t_report | id、reporter_id、target_type、target_id、reason、status |
| t_image_recognition | id、product_id、image_url、top1_category、top1_confidence、top3_json |
| t_credit_log | id、user_id、delta、reason、balance |
| t_sys_log | id、user_id、action、detail |
