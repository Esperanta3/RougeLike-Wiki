"""
接口冒烟测试（不依赖第三方库，直接用 urllib 跑）。

用法：本地启动后端后执行
    python scripts/smoke_test.py

覆盖：公开查询与筛选 → 登录鉴权 → 401/403 边界 → 藏品修改申请与审核落库
      → 字段白名单与可空字段清空 → 版本快照 → 版本 diff 所需快照 → 管理员回滚
      → 通宝/零件/词条修改申请 → 重复审核与乐观锁冲突。

注意：脚本会真实修改藏品、通宝、零件、词条，并生成审核申请和版本快照；
      建议在独立测试库运行。跑完想恢复初始数据请重新执行 db/real_data.sql
      （会清空审核申请与版本记录）。
"""

import json
import os
import sys
import time
import urllib.error
import urllib.parse
import urllib.request

try:
    sys.stdout.reconfigure(encoding="utf-8")
except Exception:
    pass

# 默认连本地 8080；换端口调试时可用 WIKI_API_BASE 覆盖
BASE = os.environ.get("WIKI_API_BASE", "http://127.0.0.1:8080/api")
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
            if call("GET", "/themes").get("code") == 200:
                print(f"后端已就绪（{time.time() - start:.1f}s）\n")
                return True
        except Exception:
            pass
        time.sleep(1.5)
    print("后端启动超时")
    return False


def q(text):
    return urllib.parse.quote(text)


def main():
    if not wait_ready():
        sys.exit(1)

    print("== 1. 公开查询 ==")
    themes = call("GET", "/themes")
    check("主题列表", themes["code"] == 200 and len(themes["data"]) == 2,
          "、".join(t["name"] for t in themes["data"]))

    theme_jy = call("GET", "/themes/1")
    codes_jy = [m["code"] for m in theme_jy["data"]["modules"]]
    check("界园的模块由数据决定", codes_jy == ["RELIC", "EVENT", "COIN", "SHISUI"], "、".join(codes_jy))
    event_module = next(m for m in theme_jy["data"]["modules"] if m["code"] == "EVENT")
    check("界园事件条目数准确", event_module["count"] == 39, f'事件 {event_module["count"]} 个')
    relic_module = next(m for m in theme_jy["data"]["modules"] if m["code"] == "RELIC")
    check("模块条目数准确", relic_module["count"] == 294, f'收藏品 {relic_module["count"]} 件')
    shisui = next(m for m in theme_jy["data"]["modules"] if m["code"] == "SHISUI")
    check("岁时条目数准确", shisui["count"] == 12, f'岁时 {shisui["count"]} 条')

    theme_bl = call("GET", "/themes/2")
    codes_bl = [m["code"] for m in theme_bl["data"]["modules"]]
    check("黑流的模块由数据决定",
          codes_bl == ["RELIC", "EVENT", "PART", "UTOPIA", "DYSTOPIA"], "、".join(codes_bl))
    check("乌托邦/实托邦条目数准确",
          next(m for m in theme_bl["data"]["modules"] if m["code"] == "UTOPIA")["count"] == 8
          and next(m for m in theme_bl["data"]["modules"] if m["code"] == "DYSTOPIA")["count"] == 10)

    print("\n== 词条（乌托邦 / 实托邦 / 岁时）==")
    utopia = call("GET", "/modifiers?kind=UTOPIA")
    check("乌托邦总量", utopia["code"] == 200 and utopia["data"]["total"] == 8,
          f'{utopia["data"]["total"]} 条')
    check("乌托邦为单阶段", len(utopia["data"]["records"][0]["stages"]) == 1,
          utopia["data"]["records"][0]["stages"][0]["stageName"])

    dystopia = call("GET", "/modifiers?kind=DYSTOPIA")
    check("实托邦总量", dystopia["code"] == 200 and dystopia["data"]["total"] == 10,
          f'{dystopia["data"]["total"]} 条')
    stage_names = [s["stageName"] for s in dystopia["data"]["records"][0]["stages"]]
    check("实托邦阶段为 早期/中期/晚期", stage_names == ["早期", "中期", "晚期"], "、".join(stage_names))

    shisui_list = call("GET", "/modifiers?kind=SHISUI")
    check("岁时总量", shisui_list["code"] == 200 and shisui_list["data"]["total"] == 12,
          f'{shisui_list["data"]["total"]} 条')
    shisui_stages = [s["stageName"] for s in shisui_list["data"]["records"][0]["stages"]]
    check("岁时阶段为 朦胧/真切/入髓/醒觉",
          shisui_stages == ["朦胧", "真切", "入髓", "醒觉"], "、".join(shisui_stages))
    modifier_id = shisui_list["data"]["records"][0]["id"]

    relics = call("GET", "/relics?size=1")
    check("藏品池总量", relics["code"] == 200 and relics["data"]["total"] == 407,
          f'{relics["data"]["total"]} 件')
    relic_id = relics["data"]["records"][0]["id"]

    t0 = call("GET", "/relics?size=50&rarity=t0")
    check("按稀有度档位筛选 t0",
          t0["code"] == 200 and t0["data"]["total"] > 0
          and all(row.get("rarity") == "t0" for row in t0["data"]["records"]),
          f'命中 {t0["data"]["total"]} 件')

    unlabeled = call("GET", "/relics?size=50&rarity=NONE")
    check("筛选「未标注」藏品",
          unlabeled["code"] == 200 and unlabeled["data"]["total"] > 0
          and all(not row.get("rarity") for row in unlabeled["data"]["records"]),
          f'命中 {unlabeled["data"]["total"]} 件')

    keyword = call("GET", "/relics?size=5&keyword=" + q("攻击"))
    check("藏品关键词搜索", keyword["code"] == 200 and keyword["data"]["total"] >= 5,
          f'命中 {keyword["data"]["total"]} 件')

    coins = call("GET", "/tokens?size=1&kind=COIN")
    check("通宝总量", coins["code"] == 200 and coins["data"]["total"] == 40,
          f'{coins["data"]["total"]} 枚')

    coin_categories = call("GET", "/tokens/categories?kind=COIN")
    check("通宝类别只有 花/厉/衡",
          coin_categories["code"] == 200 and sorted(coin_categories["data"]) == sorted(["花", "厉", "衡"]),
          "、".join(coin_categories["data"]))

    hua = call("GET", "/tokens?size=1&kind=COIN&category=" + q("花"))
    check("按通宝类别筛选", hua["code"] == 200 and hua["data"]["total"] == 15,
          f'花 类 {hua["data"]["total"]} 枚')
    coin_id = hua["data"]["records"][0]["id"]

    parts = call("GET", "/tokens?size=1&kind=PART")
    check("零件总量", parts["code"] == 200 and parts["data"]["total"] == 20,
          f'{parts["data"]["total"]} 件')

    part_categories = call("GET", "/tokens/categories?kind=PART")
    check("零件种类为 自然物/加工品/概念体",
          part_categories["code"] == 200
          and sorted(part_categories["data"]) == sorted(["自然物", "加工品", "概念体"]),
          "、".join(part_categories["data"]))

    part_id = parts["data"]["records"][0]["id"]
    part_detail = call("GET", f"/tokens/{part_id}")
    check("零件详情字段完整", part_detail["code"] == 200 and part_detail["data"]["kind"] == "PART",
          part_detail["data"]["name"])

    check("通宝与零件共用一张表但互不串号",
          call("GET", f"/tokens/{coin_id}")["data"]["kind"] == "COIN")

    events = call("GET", "/events?size=1")
    check("事件总量", events["code"] == 200 and events["data"]["total"] == 66,
          f'{events["data"]["total"]} 个')
    event_id = events["data"]["records"][0]["id"]

    event_detail = call("GET", f"/events/{event_id}")
    check("事件详情含选项", event_detail["code"] == 200 and len(event_detail["data"]["options"]) >= 2,
          f'{len(event_detail["data"]["options"])} 个选项')
    check("事件详情带「能否重复」字段", "repeatable" in event_detail["data"],
          f'repeatable={event_detail["data"].get("repeatable")}')

    floor = call("GET", "/events?size=20&floor=6")
    check("按区域筛选事件", floor["code"] == 200 and floor["data"]["total"] >= 1,
          f'区域 VI 命中 {floor["data"]["total"]} 个')

    special = call("GET", "/events?size=20&floor=0")
    check("岁兽残识事件可筛选", special["code"] == 200 and special["data"]["total"] >= 10,
          f'命中 {special["data"]["total"]} 个')

    chart = call("GET", "/events?size=20&keyword=" + q("制图桌"))
    chart_detail = call("GET", f"/events/{chart['data']['records'][0]['id']}")
    check("事件详情含关联藏品", chart_detail["code"] == 200
          and len(chart_detail["data"].get("relics", [])) >= 10,
          f'{len(chart_detail["data"].get("relics", []))} 件藏品')
    chart_relic_id = chart_detail["data"]["relics"][0]["relicId"]
    chart_relic = call("GET", f"/relics/{chart_relic_id}")
    check("藏品详情反查相关事件", chart_relic["code"] == 200
          and len(chart_relic["data"].get("relatedEvents", [])) >= 1,
          f'{len(chart_relic["data"].get("relatedEvents", []))} 个事件')

    lone = call("GET", "/events?size=20&keyword=" + q("独活"))
    lone_detail = call("GET", f"/events/{lone['data']['records'][0]['id']}")
    check("同行者已关联到独活事件", any(r["name"] == "同行者" for r in lone_detail["data"].get("relics", [])),
          f'{len(lone_detail["data"].get("relics", []))} 件关联藏品')

    print("\n== 2. 鉴权 ==")
    check("未登录访问受保护接口返回 401", call("GET", "/profile")["code"] == 401)
    bad = call("POST", "/auth/login", {"username": "admin", "password": "wrong"})
    check("错误密码被拒绝", bad["code"] == 400, bad["message"])

    admin = call("POST", "/auth/login", {"username": "admin", "password": "admin123"})
    check("管理员登录", admin["code"] == 200 and admin["data"]["user"]["role"] == "ADMIN")
    admin_token = admin["data"]["token"]

    user = call("POST", "/auth/login", {"username": "kuranta", "password": "123456"})
    check("普通用户登录", user["code"] == 200 and user["data"]["user"]["role"] == "USER")
    user_token = user["data"]["token"]

    check("普通用户访问管理接口返回 403",
          call("GET", "/edit-requests/pending", token=user_token)["code"] == 403)

    print("\n== 3. 藏品修改申请 → 审核落库 ==")
    before = call("GET", f"/relics/{relic_id}", token=user_token)
    old_effect = before["data"]["effect"] or ""
    old_version = before["data"]["version"]

    submitted = call("POST", "/edit-requests", {
        "targetType": "RELIC",
        "targetId": relic_id,
        "action": "UPDATE",
        "after": {"effect": (old_effect + "（冒烟测试校准）")},
        "reason": "冒烟测试：验证审核落库链路"
    }, token=user_token)
    check("提交藏品修改申请", submitted["code"] == 200, f'申请 id={submitted.get("data")}')
    request_id = submitted["data"]

    dup = call("POST", "/edit-requests", {
        "targetType": "RELIC", "targetId": relic_id, "action": "UPDATE",
        "after": {"effect": "重复提交"}, "reason": "重复"
    }, token=user_token)
    check("同一目标重复提交被拦截", dup["code"] == 400, dup["message"])

    pending = call("GET", "/edit-requests/pending", token=admin_token)
    item = next((r for r in pending["data"]["records"] if r["id"] == request_id), None)
    check("待审列表回填提交人昵称", item is not None and item.get("userNickname") is not None,
          item.get("userNickname") if item else "未找到")

    reviewed = call("POST", f"/edit-requests/{request_id}/review",
                    {"approved": True, "comment": "冒烟测试通过"}, token=admin_token)
    check("审核通过", reviewed["code"] == 200, reviewed["message"])

    after = call("GET", f"/relics/{relic_id}", token=user_token)
    check("修改已落库", "（冒烟测试校准）" in (after["data"]["effect"] or ""))
    check("版本号 +1（乐观锁生效）", after["data"]["version"] == old_version + 1,
          f'{old_version} -> {after["data"]["version"]}')
    check("未提交的字段不会被清空",
          all(after["data"].get(key) == before["data"].get(key)
              for key in ["name", "code", "rarity", "relicType", "price", "tradePrice", "tradeable", "remark"]))

    revisions = call("GET", f"/edit-requests/revisions?targetType=RELIC&targetId={relic_id}")
    check("生成了版本快照", revisions["code"] == 200 and len(revisions["data"]) == 1,
          f'v{revisions["data"][0]["versionNo"]}' if revisions["data"] else "无")

    new_code = "T" + str(relic_id)
    forbidden_theme = 1 if before["data"]["themeId"] == 2 else 2
    second = call("POST", "/edit-requests", {
        "targetType": "RELIC",
        "targetId": relic_id,
        "action": "UPDATE",
        "after": {
            "effect": after["data"]["effect"] + "（冒烟测试第二版）",
            "code": new_code,
            "rarity": "t1",
            "relicType": "冒烟测试类型",
            "price": 77,
            "tradePrice": 88,
            "tradeable": 0,
            "remark": "冒烟测试备注",
            # 下面这些字段不能由普通用户通过修改申请提交
            "id": 999999,
            "themeId": forbidden_theme,
            "version": 999,
            "status": 0,
            "deleted": 1
        },
        "reason": "冒烟测试：生成第二个历史版本"
    }, token=user_token)
    check("提交藏品第二版修改申请", second["code"] == 200, f'申请 id={second.get("data")}')

    pending2 = call("GET", "/edit-requests/pending?size=50", token=admin_token)
    item2 = next((r for r in pending2["data"]["records"] if r["id"] == second["data"]), None)
    after2 = json.loads(item2["afterJson"]) if item2 and item2.get("afterJson") else {}
    check("修改申请只保留白名单字段",
          all(key not in after2 for key in ["id", "themeId", "version", "status", "deleted"])
          and "price" in after2 and "tradePrice" in after2)

    second_review = call("POST", f'/edit-requests/{second["data"]}/review',
                         {"approved": True, "comment": "第二版通过"}, token=admin_token)
    check("藏品第二版审核通过", second_review["code"] == 200, second_review["message"])

    second_after = call("GET", f"/relics/{relic_id}", token=user_token)
    check("第二版内容已落库", "（冒烟测试第二版）" in (second_after["data"]["effect"] or ""))
    check("编号/稀有度/类型等字段可经审核修改",
          second_after["data"].get("code") == new_code
          and second_after["data"].get("rarity") == "t1"
          and second_after["data"].get("relicType") == "冒烟测试类型")
    check("价格/交换/备注可经审核修改",
          second_after["data"].get("price") == 77
          and second_after["data"].get("tradePrice") == 88
          and second_after["data"].get("tradeable") == 0
          and second_after["data"].get("remark") == "冒烟测试备注")
    check("越权字段不会落库",
          second_after["data"]["id"] == relic_id
          and second_after["data"]["themeId"] == before["data"]["themeId"]
          and second_after["data"]["version"] == old_version + 2)

    revisions = call("GET", f"/edit-requests/revisions?targetType=RELIC&targetId={relic_id}")
    check("藏品生成了两个版本快照",
          revisions["code"] == 200 and len(revisions["data"]) == 2
          and [r["versionNo"] for r in revisions["data"]] == [2, 1])
    check("历史版本回填操作人昵称",
          all(r.get("operatorName") for r in revisions["data"]))
    check("两份快照保留了不同的修改内容",
          "冒烟测试第二版" in revisions["data"][0]["snapshotJson"]
          and "冒烟测试第二版" not in revisions["data"][1]["snapshotJson"])

    v1 = next((r for r in revisions["data"] if r["versionNo"] == 1), {"id": 0})
    denied_rollback = call("POST", f'/edit-requests/revisions/{v1["id"]}/rollback', token=user_token)
    check("普通用户回滚历史版本返回 403", denied_rollback["code"] == 403, denied_rollback["message"])

    missing_rollback = call("POST", "/edit-requests/revisions/99999999/rollback", token=admin_token)
    check("回滚不存在的版本返回 404", missing_rollback["code"] == 404, missing_rollback["message"])

    rolled = call("POST", f'/edit-requests/revisions/{v1["id"]}/rollback', token=admin_token)
    check("管理员回滚成功并追加新版本",
          rolled["code"] == 200 and rolled["data"]["versionNo"] == 3,
          f'生成 v{rolled["data"]["versionNo"]}' if rolled["code"] == 200 else rolled["message"])

    rolled_after = call("GET", f"/relics/{relic_id}", token=user_token)
    check("回滚恢复第一版内容",
          "冒烟测试第二版" not in (rolled_after["data"]["effect"] or "")
          and "（冒烟测试校准）" in (rolled_after["data"]["effect"] or ""))
    check("回滚恢复编号/稀有度/价格等字段",
          rolled_after["data"].get("code") == before["data"].get("code")
          and rolled_after["data"].get("rarity") == before["data"].get("rarity")
          and rolled_after["data"].get("relicType") == before["data"].get("relicType")
          and rolled_after["data"].get("price") == before["data"].get("price")
          and rolled_after["data"].get("tradePrice") == before["data"].get("tradePrice")
          and rolled_after["data"].get("tradeable") == before["data"].get("tradeable")
          and rolled_after["data"].get("remark") == before["data"].get("remark"))
    check("回滚使实体版本号继续递增",
          rolled_after["data"]["version"] == second_after["data"]["version"] + 1,
          f'{second_after["data"]["version"]} -> {rolled_after["data"]["version"]}')

    rolled_history = call("GET", f"/edit-requests/revisions?targetType=RELIC&targetId={relic_id}")
    check("回滚后历史版本只增不减",
          rolled_history["code"] == 200 and len(rolled_history["data"]) == 3
          and [r["versionNo"] for r in rolled_history["data"]] == [3, 2, 1]
          and "回滚至 v1" in (rolled_history["data"][0].get("changeSummary") or ""))

    again = call("POST", f"/edit-requests/{request_id}/review",
                 {"approved": True, "comment": "重复审核"}, token=admin_token)
    check("重复审核被拦截（409）", again["code"] == 409, again["message"])

    stale = call("PUT", f"/relics/{relic_id}", {
        "id": relic_id, "themeId": before["data"]["themeId"], "name": before["data"]["name"],
        "rarity": before["data"]["rarity"], "relicType": before["data"]["relicType"],
        "version": old_version
    }, token=admin_token)
    check("管理员用过期版本号修改返回 409", stale["code"] == 409, stale["message"])

    clear_submitted = call("POST", "/edit-requests", {
        "targetType": "RELIC",
        "targetId": relic_id,
        "action": "UPDATE",
        "after": {"rarity": None, "price": None, "tradePrice": None, "tradeable": None, "code": ""},
        "reason": "冒烟测试：验证可空字段能被清空"
    }, token=user_token)
    check("提交清空可空字段申请", clear_submitted["code"] == 200,
          f'申请 id={clear_submitted.get("data")}')

    clear_review = call("POST", f'/edit-requests/{clear_submitted["data"]}/review',
                        {"approved": True, "comment": "清空通过"}, token=admin_token)
    check("清空申请审核通过", clear_review["code"] == 200, clear_review["message"])

    cleared = call("GET", f"/relics/{relic_id}", token=user_token)
    check("可空字段可以被申请清空",
          cleared["data"].get("rarity") is None
          and cleared["data"].get("price") is None
          and cleared["data"].get("tradePrice") is None
          and cleared["data"].get("tradeable") is None
          and cleared["data"].get("code") is None,
          f'rarity={cleared["data"].get("rarity")}, price={cleared["data"].get("price")}')

    print("\n== 4. 通宝修改申请 → 审核落库 ==")
    coin_before = call("GET", f"/tokens/{coin_id}")
    old_desc = coin_before["data"]["description"] or ""

    coin_submitted = call("POST", "/edit-requests", {
        "targetType": "COIN",
        "targetId": coin_id,
        "action": "UPDATE",
        "after": {"description": old_desc + "（冒烟测试补充）"},
        "reason": "冒烟测试：验证通宝也能走审核链路"
    }, token=user_token)
    check("提交通宝修改申请", coin_submitted["code"] == 200, f'申请 id={coin_submitted.get("data")}')

    coin_review = call("POST", f'/edit-requests/{coin_submitted["data"]}/review',
                       {"approved": True, "comment": "通宝通过"}, token=admin_token)
    check("通宝审核通过", coin_review["code"] == 200, coin_review["message"])

    coin_after = call("GET", f"/tokens/{coin_id}")
    check("通宝修改已落库", "（冒烟测试补充）" in (coin_after["data"]["description"] or ""))
    check("通宝版本号 +1", coin_after["data"]["version"] == coin_before["data"]["version"] + 1,
          f'{coin_before["data"]["version"]} -> {coin_after["data"]["version"]}')

    print("\n== 5. 零件修改申请（共用 is_token，独立审核）==")
    part_before = call("GET", f"/tokens/{part_id}")
    part_submitted = call("POST", "/edit-requests", {
        "targetType": "PART",
        "targetId": part_id,
        "action": "UPDATE",
        "after": {"effect": (part_before["data"]["effect"] or "") + "（冒烟测试校准）"},
        "reason": "冒烟测试：验证零件与通宝共用表但审核独立"
    }, token=user_token)
    check("提交零件修改申请", part_submitted["code"] == 200, f'申请 id={part_submitted.get("data")}')

    part_review = call("POST", f'/edit-requests/{part_submitted["data"]}/review',
                       {"approved": True, "comment": "零件通过"}, token=admin_token)
    check("零件审核通过", part_review["code"] == 200, part_review["message"])

    part_after = call("GET", f"/tokens/{part_id}")
    check("零件修改已落库", "（冒烟测试校准）" in (part_after["data"]["effect"] or ""))
    check("零件版本号 +1", part_after["data"]["version"] == part_before["data"]["version"] + 1,
          f'{part_before["data"]["version"]} -> {part_after["data"]["version"]}')

    revisions = call("GET", f"/edit-requests/revisions?targetType=PART&targetId={part_id}")
    check("零件生成了独立版本快照", revisions["code"] == 200 and len(revisions["data"]) == 1)

    print("\n== 6. 环境词条修改申请 → 审核落库 ==")
    mod_before = call("GET", f"/modifiers/{modifier_id}")
    old_stages = mod_before["data"]["stages"]
    new_stages = [
        {
            "stageOrder": s["stageOrder"],
            "stageName": s["stageName"],
            "effect": (s["effect"] or "") + ("（冒烟测试）" if i == 0 else ""),
        }
        for i, s in enumerate(old_stages)
    ]
    mod_submitted = call("POST", "/edit-requests", {
        "targetType": "MODIFIER",
        "targetId": modifier_id,
        "action": "UPDATE",
        "after": {
            "description": (mod_before["data"]["description"] or "") + "（冒烟测试补充）",
            "stages": new_stages,
        },
        "reason": "冒烟测试：验证词条与阶段效果审核落库"
    }, token=user_token)
    check("提交词条修改申请", mod_submitted["code"] == 200, f'申请 id={mod_submitted.get("data")}')

    mod_review = call("POST", f'/edit-requests/{mod_submitted["data"]}/review',
                      {"approved": True, "comment": "词条通过"}, token=admin_token)
    check("词条审核通过", mod_review["code"] == 200, mod_review["message"])

    mod_after = call("GET", f"/modifiers/{modifier_id}")
    check("词条修改已落库", "（冒烟测试补充）" in (mod_after["data"]["description"] or ""))
    check("阶段效果已落库", "（冒烟测试）" in (mod_after["data"]["stages"][0]["effect"] or ""))
    check("阶段数量未丢失", len(mod_after["data"]["stages"]) == len(old_stages),
          f'{len(old_stages)} 个阶段')
    check("词条版本号 +1", mod_after["data"]["version"] == mod_before["data"]["version"] + 1)

    mod_revisions = call("GET", f"/edit-requests/revisions?targetType=MODIFIER&targetId={modifier_id}")
    check("词条版本快照包含阶段效果",
          mod_revisions["code"] == 200 and len(mod_revisions["data"]) == 1
          and '"stages"' in mod_revisions["data"][0]["snapshotJson"])

    mod_second_stages = [
        {
            "stageOrder": s["stageOrder"],
            "stageName": s["stageName"],
            "effect": ((s["effect"] or "") + "（第二版）") if i == 0 else s["effect"],
        }
        for i, s in enumerate(mod_after["data"]["stages"])
    ]
    mod_second = call("POST", "/edit-requests", {
        "targetType": "MODIFIER",
        "targetId": modifier_id,
        "action": "UPDATE",
        "after": {
            "description": (mod_after["data"]["description"] or "") + "（第二版）",
            "stages": mod_second_stages,
        },
        "reason": "冒烟测试：生成词条第二个历史版本"
    }, token=user_token)
    check("提交词条第二版修改申请", mod_second["code"] == 200, f'申请 id={mod_second.get("data")}')

    mod_second_review = call("POST", f'/edit-requests/{mod_second["data"]}/review',
                             {"approved": True, "comment": "词条第二版通过"}, token=admin_token)
    check("词条第二版审核通过", mod_second_review["code"] == 200, mod_second_review["message"])

    mod_second_after = call("GET", f"/modifiers/{modifier_id}")
    check("词条第二版阶段已落库",
          "（第二版）" in (mod_second_after["data"]["stages"][0]["effect"] or ""),
          mod_second_after["data"]["stages"][0]["stageName"])

    mod_second_revisions = call(
        "GET", f"/edit-requests/revisions?targetType=MODIFIER&targetId={modifier_id}")
    check("词条生成了两个历史版本",
          mod_second_revisions["code"] == 200 and len(mod_second_revisions["data"]) == 2)

    mod_v1 = next((r for r in mod_second_revisions["data"] if r["versionNo"] == 1), {"id": 0})
    mod_rolled = call("POST", f'/edit-requests/revisions/{mod_v1["id"]}/rollback', token=admin_token)
    check("管理员回滚词条成功",
          mod_rolled["code"] == 200 and mod_rolled["data"]["versionNo"] == 3,
          mod_rolled["message"])

    mod_rolled_after = call("GET", f"/modifiers/{modifier_id}")
    check("词条回滚恢复描述与阶段效果",
          "（第二版）" not in (mod_rolled_after["data"]["description"] or "")
          and "（第二版）" not in (mod_rolled_after["data"]["stages"][0]["effect"] or "")
          and "（冒烟测试）" in (mod_rolled_after["data"]["stages"][0]["effect"] or "")
          and len(mod_rolled_after["data"]["stages"]) == len(old_stages),
          f'{len(mod_rolled_after["data"]["stages"])} 个阶段')

    mod_rolled_revisions = call(
        "GET", f"/edit-requests/revisions?targetType=MODIFIER&targetId={modifier_id}")
    check("词条回滚后生成第三个版本",
          mod_rolled_revisions["code"] == 200
          and [r["versionNo"] for r in mod_rolled_revisions["data"]] == [3, 2, 1])

    print("\n== 7. 环境词条管理员 CRUD ==")
    created = call("POST", "/modifiers", {
        "themeId": 2,
        "kind": "UTOPIA",
        "name": "冒烟测试词条",
        "description": "临时数据",
        "stages": [{"stageName": "效果", "effect": "测试效果"}]
    }, token=admin_token)
    check("管理员录入词条", created["code"] == 200, f'id={created.get("data")}')
    created_id = created["data"]
    created_detail = call("GET", f"/modifiers/{created_id}")
    check("录入时一并写入阶段", len(created_detail["data"]["stages"]) == 1)

    updated = call("PUT", f"/modifiers/{created_id}", {
        "themeId": 2, "kind": "UTOPIA", "name": "冒烟测试词条",
        "description": "改过的描述", "version": created_detail["data"]["version"],
        "stages": [{"stageName": "效果", "effect": "改过的效果"}]
    }, token=admin_token)
    check("管理员修改词条", updated["code"] == 200)
    check("修改后阶段已替换",
          call("GET", f"/modifiers/{created_id}")["data"]["stages"][0]["effect"] == "改过的效果")

    deleted = call("DELETE", f"/modifiers/{created_id}", token=admin_token)
    check("管理员删除词条", deleted["code"] == 200)
    check("删除后详情返回 404", call("GET", f"/modifiers/{created_id}")["code"] == 404)

    print("\n== 8. 操作日志 ==")
    logs = call("GET", "/operation-logs?page=1&size=5", token=admin_token)
    check("管理员可分页查询操作日志",
          logs["code"] == 200 and logs["data"]["total"] > 0
          and 0 < len(logs["data"]["records"]) <= 5)
    check("操作日志包含请求上下文",
          any(row.get("username") and row.get("module") and row.get("method")
              and row.get("requestUri") and row.get("costMs") is not None
              for row in logs["data"]["records"]))
    check("普通用户访问日志管理接口返回 403",
          call("GET", "/operation-logs", token=user_token)["code"] == 403)

    failed_logs = call("GET", "/operation-logs?page=1&size=50&success=0", token=admin_token)
    check("操作日志可按失败状态筛选",
          failed_logs["code"] == 200 and failed_logs["data"]["total"] > 0
          and all(row["success"] == 0 for row in failed_logs["data"]["records"]))

    keyword_logs = call("GET", "/operation-logs?page=1&size=50&keyword=" + q("审核修改申请"),
                        token=admin_token)
    check("操作日志支持关键词筛选",
          keyword_logs["code"] == 200 and keyword_logs["data"]["total"] > 0
          and any(row["operation"] == "审核修改申请"
                  for row in keyword_logs["data"]["records"]))

    recent_logs = call("GET", "/operation-logs/recent?limit=3", token=user_token)
    check("最近动态接口保持可用",
          recent_logs["code"] == 200 and 0 < len(recent_logs["data"]) <= 3)

    print("\n" + "=" * 56)
    print(f"通过 {len(PASS)} 项，失败 {len(FAIL)} 项")
    if FAIL:
        print("失败用例：" + "、".join(FAIL))
        sys.exit(1)


if __name__ == "__main__":
    main()
