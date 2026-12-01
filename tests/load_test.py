"""接口压测：统计 QPS 与延迟分位。

用法：
    python tests/load_test.py [并发数] [持续秒数]
"""
import asyncio
import random
import statistics
import string
import sys
import time

import httpx

BASE = "http://127.0.0.1:8081"


def rand_name(prefix):
    return prefix + "".join(random.choices(string.ascii_lowercase + string.digits, k=8))


async def prepare(client):
    r = (await client.post(f"{BASE}/api/auth/register", json={
        "username": rand_name("lt"),
        "password": "123456",
        "nickname": "lt",
    })).json()
    token = r["data"]["token"]
    headers = {"Authorization": "Bearer " + token}
    await client.post(f"{BASE}/api/products", headers=headers, json={
        "title": "压测商品", "price": 9.99, "categoryId": 1, "stock": 100000,
    })
    return headers


async def bench(client, headers, path, concurrency, seconds):
    latencies = []
    errors = 0
    stop_at = time.time() + seconds

    async def worker():
        nonlocal errors
        while time.time() < stop_at:
            t0 = time.perf_counter()
            try:
                r = await client.get(BASE + path, headers=headers)
                if r.status_code != 200:
                    errors += 1
            except Exception:
                errors += 1
            latencies.append((time.perf_counter() - t0) * 1000)

    await asyncio.gather(*[worker() for _ in range(concurrency)])
    total = len(latencies)
    latencies.sort()
    p50 = latencies[int(total * 0.5)]
    p95 = latencies[int(total * 0.95)]
    p99 = latencies[int(total * 0.99)] if total > 100 else latencies[-1]
    print(f"{path:28s} 并发{concurrency:4d}  请求{total:6d}  "
          f"QPS {total / seconds:7.0f}  平均 {statistics.mean(latencies):6.2f}ms  "
          f"P50 {p50:6.2f}  P95 {p95:6.2f}  P99 {p99:6.2f}  错误 {errors}")
    return total / seconds


async def main(concurrency=50, seconds=10):
    async with httpx.AsyncClient(timeout=20, limits=httpx.Limits(max_connections=concurrency * 2)) as client:
        headers = await prepare(client)
        print(f"压测配置：并发 {concurrency}，持续 {seconds}s\n")
        await bench(client, headers, "/api/products?page=1&size=20", concurrency, seconds)
        await bench(client, headers, "/api/categories", concurrency, seconds)


if __name__ == "__main__":
    c = int(sys.argv[1]) if len(sys.argv) > 1 else 50
    s = int(sys.argv[2]) if len(sys.argv) > 2 else 10
    asyncio.run(main(c, s))
