"""
接口冒烟测试（不依赖第三方库，直接用 urllib 跑）。

用途：本地启动后端后执行一次，确认核心链路可用，并把结果贴进报告。
    python scripts/smoke_test.py

覆盖：公开查询 → 登录 → 鉴权失败 → 藏品筛选 → 事件详情 → 提交修改申请 →
      管理员审核落库 → 版本快照 → 乐观锁冲突。
"""

import json
import sys
import time
import urllib.error
import urllib.parse
import urllib.request

# Windows 控制台默认不是 UTF-8，统一一下避免中文断言输出乱码
try:
    sys.stdout.reconfigure(encoding="utf-8")
except Exception:
    pass

BASE = "http://127.0.0.1:8080/api"
PASS, FAIL = [], []


def call(method, path, body=None, token=None):
    url = BASE + path
    data = json.dumps(body).encode("utf-8") if body is not None else None
    req = urllib.request.Request(url, data=data, method=method)
    req.add_header("Content-Type", "application/json")
    if token:
        req.add_header("Authorization", "Bearer " + token)
    try:
        with urllib.request.urlopen(req, timeout=15) as resp:
            return json.loads(resp.read().decode("utf-8"))
    except urllib.error.HTTPError as e:
        return json.loads(e.read().decode("utf-8"))


def check(name, ok, detail=""):
    (PASS if ok else FAIL).append(name)
    print(("  [PASS] " if ok else "  [FAIL] ") + name + (f"  -> {detail}" if detail else ""))


def wait_ready(timeout=120):
    print("等待后端启动 ...")
    start = time.time()
    while time.time() - start < timeout:
        try:
            res = call("GET", "/themes")
            if res.get("code") == 200:
                print(f"后端已就绪（{time.time() - start:.1f}s）\n")
                return True
        except Exception:
            pass
        time.sleep(1.5)
    print("后端启动超时")
    return False


def main():
    if not wait_ready():
        sys.exit(1)

    print("== 1. 公开接口 ==")
    themes = call("GET", "/themes")
    check("获取主题列表", themes["code"] == 200 and len(themes["data"]) == 6,
          f'{len(themes.get("data", []))} 个主题')

    relics = call("GET", "/relics?size=5&rarity=3")
    check("藏品池按稀有度筛选", relics["code"] == 200 and relics["data"]["total"] == 5,
          f'总命中 {relics["data"]["total"]} 条')

    keyword = call("GET", "/relics?size=5&keyword=" + urllib.parse.quote("剧团"))
    check("藏品关键词搜索", keyword["code"] == 200 and keyword["data"]["total"] >= 2,
          f'命中 {keyword["data"]["total"]} 条')

    event = call("GET", "/events/1")
    check("事件详情含选项", event["code"] == 200 and len(event["data"]["options"]) == 2)
    check("事件详情含关联藏品", len(event["data"]["relics"]) == 3,
          f'{len(event["data"]["relics"])} 件藏品')

    floor = call("GET", "/events?floor=6&size=20")
    check("按层数筛选事件", floor["code"] == 200 and floor["data"]["total"] >= 2,
          f'第 6 层命中 {floor["data"]["total"]} 个事件')

    print("\n== 2. 鉴权 ==")
    no_token = call("GET", "/profile")
    check("未登录访问受保护接口返回 401", no_token["code"] == 401, no_token["message"])

    bad = call("POST", "/auth/login", {"username": "admin", "password": "wrong"})
    check("错误密码被拒绝", bad["code"] == 400, bad["message"])

    admin = call("POST", "/auth/login", {"username": "admin", "password": "admin123"})
    check("管理员登录", admin["code"] == 200 and admin["data"]["user"]["role"] == "ADMIN")
    admin_token = admin["data"]["token"]

    user = call("POST", "/auth/login", {"username": "kuranta", "password": "123456"})
    check("普通用户登录", user["code"] == 200 and user["data"]["user"]["role"] == "USER")
    user_token = user["data"]["token"]

    forbidden = call("GET", "/edit-requests/pending", token=user_token)
    check("普通用户访问管理接口返回 403", forbidden["code"] == 403, forbidden["message"])

    print("\n== 3. 协同编辑闭环 ==")
    before = call("GET", "/relics/8", token=user_token)
    old_effect = before["data"]["effect"]
    old_version = before["data"]["version"]

    submitted = call("POST", "/edit-requests", {
        "targetType": "RELIC",
        "targetId": 8,
        "action": "UPDATE",
        "after": {"effect": "术师干员攻击力 +10%（实测校准）"},
        "reason": "冒烟测试：验证审核落库链路"
    }, token=user_token)
    check("提交修改申请", submitted["code"] == 200, f'申请 id={submitted.get("data")}')
    request_id = submitted["data"]

    dup = call("POST", "/edit-requests", {
        "targetType": "RELIC", "targetId": 8, "action": "UPDATE",
        "after": {"effect": "重复提交"}, "reason": "重复"
    }, token=user_token)
    check("同一目标重复提交被拦截", dup["code"] == 400, dup["message"])

    pending = call("GET", "/edit-requests/pending", token=admin_token)
    check("管理员看到待审核申请", pending["code"] == 200 and pending["data"]["total"] >= 1,
          f'{pending["data"]["total"]} 条待审')
    item = next((r for r in pending["data"]["records"] if r["id"] == request_id), None)
    check("待审列表回填了提交人昵称", item is not None and item.get("userNickname") is not None,
          item.get("userNickname") if item else "未找到")

    reviewed = call("POST", f"/edit-requests/{request_id}/review",
                    {"approved": True, "comment": "冒烟测试通过"}, token=admin_token)
    check("审核通过", reviewed["code"] == 200, reviewed["message"])

    after = call("GET", "/relics/8", token=user_token)
    check("修改已落库", after["data"]["effect"].endswith("（实测校准）"), after["data"]["effect"])
    check("版本号 +1（乐观锁生效）", after["data"]["version"] == old_version + 1,
          f'{old_version} -> {after["data"]["version"]}')

    revisions = call("GET", "/edit-requests/revisions?targetType=RELIC&targetId=8")
    check("生成了版本快照", revisions["code"] == 200 and len(revisions["data"]) == 1,
          f'v{revisions["data"][0]["versionNo"]}' if revisions["data"] else "无")

    again = call("POST", f"/edit-requests/{request_id}/review",
                 {"approved": True, "comment": "重复审核"}, token=admin_token)
    check("重复审核被拦截（409）", again["code"] == 409, again["message"])

    stale = call("PUT", "/relics/8", {
        "id": 8, "themeId": 3, "name": "珊瑚碎屑", "rarity": 1, "relicType": "战术",
        "version": old_version  # 故意用过期的版本号
    }, token=admin_token)
    check("管理员用过期版本号修改返回 409", stale["code"] == 409, stale["message"])

    print("\n" + "=" * 56)
    print(f"通过 {len(PASS)} 项，失败 {len(FAIL)} 项")
    if FAIL:
        print("失败用例：" + "、".join(FAIL))
        sys.exit(1)


if __name__ == "__main__":
    main()
