"""并发下单防超卖验证。

用法：先启动服务，再运行
    python tests/concurrency_check.py
"""
import random
import string
import sys
import time
import uuid
from concurrent.futures import ThreadPoolExecutor

import httpx

BASE = "http://127.0.0.1:8081"


def rand_name(prefix):
    return prefix + "".join(random.choices(string.ascii_lowercase + string.digits, k=8))


def register(client, prefix):
    r = client.post(f"{BASE}/api/auth/register", json={
        "username": rand_name(prefix),
        "password": "123456",
        "nickname": prefix,
        "campus": "主校区",
    }).json()
    assert r["code"] == 0, r
    return r["data"]


def main(stock=10, buyers=200):
    client = httpx.Client(timeout=30)

    seller = register(client, "seller")
    hs = {"Authorization": "Bearer " + seller["token"]}
    pid = client.post(f"{BASE}/api/products", headers=hs, json={
        "title": f"压测商品-stock{stock}",
        "price": 1.00,
        "categoryId": 1,
        "stock": stock,
        "campus": "主校区",
    }).json()["data"]

    users = [register(client, "buyer") for _ in range(min(buyers, 50))]
    print(f"准备完成：商品 {pid}，库存 {stock}，买家 {len(users)}，并发请求 {buyers}")

    def buy(i):
        u = users[i % len(users)]
        h = {"Authorization": "Bearer " + u["token"]}
        body = {"productId": pid, "idempotentToken": uuid.uuid4().hex}
        try:
            r = client.post(f"{BASE}/api/orders", headers=h, json=body).json()
            return r["code"], r.get("message", "")
        except Exception as e:
            return -1, str(e)

    t0 = time.time()
    with ThreadPoolExecutor(max_workers=buyers) as pool:
        results = list(pool.map(buy, range(buyers)))
    cost = time.time() - t0

    ok = sum(1 for code, _ in results if code == 0)
    conflict = sum(1 for code, _ in results if code == 409)
    other = len(results) - ok - conflict

    print(f"耗时 {cost:.2f}s，QPS≈{buyers / cost:.0f}")
    print(f"成功下单 {ok}，库存不足 {conflict}，其他失败 {other}")

    detail = client.get(f"{BASE}/api/products/{pid}", headers=hs).json()["data"]
    print(f"商品最终库存 = {detail['stock']}，状态 = {detail['status']}")

    passed = ok == stock and detail["stock"] == 0
    print("结果:", "PASS 无超卖" if passed else "FAIL 出现超卖或库存异常")
    return 0 if passed else 1


if __name__ == "__main__":
    sys.exit(main())
