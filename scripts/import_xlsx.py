# -*- coding: utf-8 -*-
"""
把两份真实数据表（xlsx）转换成 db/real_data.sql。

用法：
    python scripts/import_xlsx.py
    mysql -u wiki -p arknights_wiki < db/real_data.sql

设计要点：
1. 「待补充」「null」「-」这类占位符一律转成 NULL，不入库——
   否则以后按稀有度筛选、做统计时满库假值。
2. 事件表是合并单元格（类型/名称/层数只在每组首行有值），
   这里做向下填充，否则 5 个事件会变成 1 个 + 4 个空名。
3. 「区域III至区域V」解析成 floor_min/floor_max 数字，
   界面再渲染回「区域 III–V」。
"""

import re
import sys
from pathlib import Path

import openpyxl

ROOT = Path(__file__).resolve().parent.parent
SRC_DIR = ROOT / "db" / "source"
OUT_FILE = ROOT / "db" / "real_data.sql"

FILE_JY = "藏品表（岁的界园志异）.xlsx"
FILE_BL = "藏品表（沉沦者的黑流树海）.xlsx"

# 主题 id 与 db/seed.sql 中保持一致
THEME_JY = 1
THEME_BL = 2

PLACEHOLDER = {"待补充", "待补充。", "null", "NULL", "None", "-", "—", "/", ""}

ROMAN = {"I": 1, "II": 2, "III": 3, "IV": 4, "V": 5, "VI": 6, "VII": 7}


def clean(value):
    """把占位符统一成 None。"""
    if value is None:
        return None
    text = str(value).strip()
    return None if text in PLACEHOLDER else text


def to_int(value):
    text = clean(value)
    if text is None:
        return None
    match = re.search(r"-?\d+", text)
    return int(match.group()) if match else None


def sql_str(value):
    if value is None:
        return "NULL"
    escaped = str(value).replace("\\", "\\\\").replace("'", "''")
    return "'" + escaped + "'"


def sql_num(value):
    return "NULL" if value is None else str(value)


def load_sheet(filename, sheet):
    workbook = openpyxl.load_workbook(SRC_DIR / filename, data_only=True)
    rows = list(workbook[sheet].iter_rows(values_only=True))
    if not rows:
        return []
    body = [r for r in rows[1:] if any(clean(c) is not None for c in r)]
    return body


def load_rows(filename, sheet):
    """读取包含表头的全部行。"""
    workbook = openpyxl.load_workbook(SRC_DIR / filename, data_only=True)
    return list(workbook[sheet].iter_rows(values_only=True))


def norm_relic_name(value):
    """藏品名归一化：去引号、书名号、空白，用于事件文本与藏品表互相匹配。"""
    if value is None:
        return ""
    text = str(value)
    for ch in '“”"《》「」『』 ':
        text = text.replace(ch, "")
    return text.strip()


# 源表中个别错别字，按其归一化后的名称映射到真实藏品名
RELIC_ALIASES = {
    (THEME_JY, norm_relic_name("四时丹青亳")): norm_relic_name("四时丹青毫"),
}


def parse_repeatable(text):
    if text in ("能", "是"):
        return 1
    if text in ("否", "不能"):
        return 0
    return None


def parse_floor(text):
    """「区域II至区域V」-> (2, 5)；「区域IV」-> (4, 4)；「岁兽残识」-> (0, 0)。"""
    if not text:
        return 1, 1
    raw = str(text)
    if "岁兽残识" in raw:
        return 0, 0
    romans = [ROMAN[m] for m in re.findall(r"[IVX]+", raw) if m in ROMAN]
    if romans:
        return min(romans), max(romans)
    number = to_int(raw)
    if number is not None:
        return number, number
    return 1, 1


# ---------------------------------------------------------------------------
# 解析
# ---------------------------------------------------------------------------

def parse_relics_jy():
    relics = []
    for row in load_sheet(FILE_JY, "收藏品"):
        name = clean(row[1])
        if not name:
            continue
        tradeable_raw = clean(row[4])
        tradeable = None
        if tradeable_raw == "可交换":
            tradeable = 1
        elif tradeable_raw == "不可交换":
            tradeable = 0
        relics.append({
            "theme_id": THEME_JY,
            "code": clean(row[0]),
            "name": name,
            "description": None,          # 界园数据源没有描述列
            "effect": clean(row[6]),
            "rarity": clean(row[7]),      # 全为「待补充」-> None
            "relic_type": clean(row[8]) or "未分类",
            "price": to_int(row[2]),
            "trade_price": to_int(row[3]),
            "tradeable": tradeable,
            "remark": clean(row[5]),
        })
    return relics


def parse_relics_bl():
    relics = []
    for row in load_sheet(FILE_BL, "收藏品"):
        name = clean(row[0])
        if not name:
            continue
        relics.append({
            "theme_id": THEME_BL,
            "code": clean(row[7]),
            "name": name,
            "description": clean(row[4]),   # 源数据整列「待补充」-> None
            "effect": clean(row[3]),
            "rarity": clean(row[6]),
            "relic_type": clean(row[5]) or "未分类",
            "price": to_int(row[1]),
            "trade_price": None,
            "tradeable": None,
            "remark": clean(row[2]),
        })
    return relics


def parse_coins():
    """通宝：界园独有，类别为 花/厉/衡。"""
    coins = []
    for row in load_sheet(FILE_JY, "通宝"):
        raw_name = clean(row[1])
        if not raw_name:
            continue
        category = clean(row[0]) or "花"
        name = raw_name
        # 「花-分久必合」-> 类别=花, 名称=分久必合
        # 通宝只有 花 / 厉 / 衡 三类
        match = re.match(r"^([花厉衡])\s*[-－—]\s*(.+)$", raw_name)
        if match:
            category = match.group(1)
            name = match.group(2).strip()
        coins.append({
            "theme_id": THEME_JY,
            "kind": "COIN",
            "category": category,
            "name": name,
            "rarity": clean(row[2]),
            "description": clean(row[3]),
            "effect": clean(row[4]),
        })
    return coins


def parse_parts():
    """零件：黑流树海独有，类别为 自然物/加工品/概念体。"""
    parts = []
    for row in load_sheet(FILE_BL, "零件"):
        name = clean(row[0])
        if not name:
            continue
        parts.append({
            "theme_id": THEME_BL,
            "kind": "PART",
            "category": clean(row[1]) or "未分类",
            "name": name,
            "rarity": clean(row[2]),
            "description": clean(row[3]),
            "effect": clean(row[4]),
        })
    return parts


def parse_modifiers():
    """环境词条：乌托邦（单效果）、实托邦（早期/中期/晚期）、岁时（朦胧/真切/入髓/醒觉）。

    三张表的结构一致：第一列名称、第二列描述、后面的列是阶段效果，
    阶段名直接取表头，所以统一成 is_modifier + is_modifier_stage 模型。
    """
    sheets = [
        (FILE_BL, "乌托邦", THEME_BL, "UTOPIA"),
        (FILE_BL, "实托邦", THEME_BL, "DYSTOPIA"),
        (FILE_JY, "岁时", THEME_JY, "SHISUI"),
    ]
    modifiers = []
    for filename, sheet, theme_id, kind in sheets:
        workbook = openpyxl.load_workbook(SRC_DIR / filename, data_only=True)
        rows = list(workbook[sheet].iter_rows(values_only=True))
        if len(rows) < 2:
            continue
        header = rows[0]
        stage_names = [clean(h) for h in header[2:]]
        for row in rows[1:]:
            name = clean(row[0])
            if not name:
                continue
            stages = []
            for index, stage_name in enumerate(stage_names):
                if not stage_name:
                    continue
                value = clean(row[2 + index]) if 2 + index < len(row) else None
                stages.append({
                    "stage_order": len(stages) + 1,
                    "stage_name": stage_name,
                    "effect": value,
                })
            modifiers.append({
                "theme_id": theme_id,
                "kind": kind,
                "name": name,
                "description": clean(row[1]),
                "stages": stages,
            })
    return modifiers


def parse_events(filename, theme_id):
    """解析一个主题的事件表。

    事件表的合并单元格只把「事件类型 / 名称 / 层数 / 能否重复」写在每组首行，
    这里做向下填充；选项同样可能跨多行（选项列为空表示延续上一个选项），
    这时把结果拼到上一个选项上。
    """
    events = []
    current = None
    current_option = None
    last_type = "不期而遇"
    for row in load_rows(filename, "事件")[1:]:
        values = list(row) + [None] * max(0, 7 - len(row))
        if not any(clean(c) is not None for c in values):
            continue
        event_type = clean(values[0])
        name = clean(values[1])
        floor_text = clean(values[2])
        repeat_text = clean(values[3])
        option = clean(values[4])
        result = clean(values[5])
        relic_text = clean(values[6])

        if event_type:
            last_type = event_type
        if name:
            floor_min, floor_max = parse_floor(floor_text)
            current = {
                "theme_id": theme_id,
                "name": name,
                "event_type": last_type,
                "description": None,
                "floor_min": floor_min,
                "floor_max": floor_max,
                "repeatable": parse_repeatable(repeat_text),
                "options": [],
                "relic_rows": [],
            }
            events.append(current)
            current_option = None
        if current is None:
            continue
        if option:
            current_option = {"content": option, "result_text": result}
            current["options"].append(current_option)
        elif result and current_option:
            if current_option["result_text"]:
                current_option["result_text"] += "\n" + result
            else:
                current_option["result_text"] = result
        if relic_text:
            current["relic_rows"].append({
                "option": current_option["content"] if current_option else None,
                "result": result,
                "relic_text": relic_text,
            })
    return events


def split_relic_tokens(text):
    """从「获取藏品」列中拆出藏品名：去掉说明前缀，按顿号/逗号/分号/斜杠拆分。"""
    if not text:
        return []
    raw = str(text)
    if "：" in raw:
        raw = raw.split("：", 1)[1]
    tokens = []
    for token in re.split(r"[、，,;；/\n]+", raw):
        token = token.strip()
        token = re.sub(r"^(获得收藏品|收藏品|获得)", "", token).strip()
        if token:
            tokens.append(token)
    return tokens


def build_relic_lookup(relics):
    """(theme_id, 归一化藏品名) -> 藏品在 relics 列表中的序号（从 1 开始）。"""
    lookup = {}
    for index, relic in enumerate(relics, start=1):
        lookup[(relic["theme_id"], norm_relic_name(relic["name"]))] = index
    return lookup


def resolve_event_links(events, relics):
    """根据事件表「获取藏品」列生成事件-藏品关联。"""
    lookup = build_relic_lookup(relics)
    links = []
    seen = set()
    unmatched = []
    for event_index, event in enumerate(events, start=1):
        theme_id = event["theme_id"]
        for row in event["relic_rows"]:
            for token in split_relic_tokens(row["relic_text"]):
                key = norm_relic_name(token)
                key = RELIC_ALIASES.get((theme_id, key), key)
                relic_index = lookup.get((theme_id, key))
                if relic_index is None:
                    unmatched.append((theme_id, event["name"], token))
                    continue
                pair = (event_index, relic_index)
                if pair in seen:
                    continue
                seen.add(pair)
                condition = row["option"] or row["result"] or "事件获取"
                links.append({
                    "event_index": event_index,
                    "relic_index": relic_index,
                    "acquire_type": "DROP",
                    "condition_text": condition[:255],
                })
    return links, unmatched


def resolve_mapping_sheet_links(events, relics):
    """《事件_藏品表》里「获取渠道（节点、事件）」的补充关联。

    只取「xxx（不期而遇事件）」这种事件渠道；「诡意行商（节点）」等
    节点渠道不是事件表里的事件，跳过。
    """
    lookup = build_relic_lookup(relics)
    event_by_name = {}
    for index, event in enumerate(events, start=1):
        event_by_name.setdefault((event["theme_id"], norm_relic_name(event["name"])), []).append(index)

    workbook = openpyxl.load_workbook(SRC_DIR / FILE_BL, data_only=True)
    # 该 sheet 是可选的：用户可能尚未整理完而删除，删除时只依赖事件表的「获取藏品」列
    if "事件_藏品表" not in workbook.sheetnames:
        return [], set()
    rows = list(workbook["事件_藏品表"].iter_rows(values_only=True))
    links = []
    seen = set()
    skipped = set()
    for row in rows[1:]:
        values = list(row) + [None] * max(0, 3 - len(row))
        relic_name = clean(values[1])
        channels = clean(values[2])
        if not relic_name or not channels:
            continue
        relic_key = norm_relic_name(relic_name)
        relic_key = RELIC_ALIASES.get((THEME_BL, relic_key), relic_key)
        relic_index = lookup.get((THEME_BL, relic_key))
        if relic_index is None:
            skipped.add(relic_name)
            continue
        for token in re.split(r"[、，,;；/\n]+", str(channels)):
            token = token.strip()
            if not token:
                continue
            match = re.match(r"^(.+?)[（(](.+?)[）)]$", token)
            if not match:
                skipped.add(token)
                continue
            channel_name = match.group(1).strip()
            channel_desc = match.group(2).strip()
            if "事件" not in channel_desc:
                skipped.add(token)
                continue
            event_type = channel_desc.replace("事件", "").strip()
            candidates = event_by_name.get((THEME_BL, norm_relic_name(channel_name)), [])
            if event_type:
                typed = [i for i in candidates if events[i - 1]["event_type"] == event_type]
                candidates = typed or candidates
            if not candidates:
                skipped.add(token)
                continue
            event_index = candidates[0]
            pair = (event_index, relic_index)
            if pair in seen:
                continue
            seen.add(pair)
            links.append({
                "event_index": event_index,
                "relic_index": relic_index,
                "acquire_type": "DROP",
                "condition_text": "获取渠道记录",
            })
    return links, skipped


# ---------------------------------------------------------------------------
# 输出
# ---------------------------------------------------------------------------

def main():
    if not SRC_DIR.exists():
        print(f"找不到数据目录：{SRC_DIR}")
        sys.exit(1)

    relics = parse_relics_jy() + parse_relics_bl()
    coins = parse_coins()
    parts = parse_parts()
    modifiers = parse_modifiers()
    events = parse_events(FILE_JY, THEME_JY) + parse_events(FILE_BL, THEME_BL)

    event_links, unmatched_relics = resolve_event_links(events, relics)
    mapping_links, skipped_channels = resolve_mapping_sheet_links(events, relics)
    links = []
    link_seen = set()
    for link in event_links + mapping_links:
        pair = (link["event_index"], link["relic_index"])
        if pair in link_seen:
            continue
        link_seen.add(pair)
        links.append(link)

    # 同一主题 + 同一类别下重名会被唯一键拦下，先自查
    for label, items in (("藏品", relics), ("通宝", coins), ("零件", parts)):
        seen = {}
        for item in items:
            key = (item["theme_id"], item["name"])
            if key in seen:
                print(f"[重复] {label}：{item['name']}（主题 {item['theme_id']}）")
            seen[key] = True
    seen_events = {}
    for item in events:
        key = (item["theme_id"], item["event_type"], item["name"])
        if key in seen_events:
            print(f"[重复] 事件：{item['name']}（{item['event_type']}，主题 {item['theme_id']}）")
        seen_events[key] = True

    lines = []
    lines.append("/* ============================================================")
    lines.append(" *  真实业务数据（由 scripts/import_xlsx.py 生成，请勿手改）")
    lines.append(" *  来源：藏品的黑流树海 / 岁的界园志异 两份数据表")
    lines.append(f" *  藏品 {len(relics)} 件 / 通宝 {len(coins)} 枚 / 零件 {len(parts)} 件 / 事件 {len(events)} 个")
    lines.append(f" *  事件-藏品关联 {len(links)} 条")
    lines.append(f" *  环境词条 {len(modifiers)} 条（乌托邦 {sum(1 for m in modifiers if m['kind'] == 'UTOPIA')} / "
                 f"实托邦 {sum(1 for m in modifiers if m['kind'] == 'DYSTOPIA')} / "
                 f"岁时 {sum(1 for m in modifiers if m['kind'] == 'SHISUI')}）")
    lines.append(" * ============================================================ */")
    lines.append("USE arknights_wiki;")
    lines.append("")
    lines.append("SET FOREIGN_KEY_CHECKS = 0;")
    lines.append("TRUNCATE TABLE event_relic;")
    lines.append("TRUNCATE TABLE is_favorite;")
    # 申请单与版本快照指向被重建的业务数据，一并清掉，避免留下悬空引用
    lines.append("TRUNCATE TABLE is_revision;")
    lines.append("TRUNCATE TABLE is_edit_request;")
    lines.append("TRUNCATE TABLE is_event_option;")
    lines.append("TRUNCATE TABLE is_event;")
    lines.append("TRUNCATE TABLE is_relic;")
    lines.append("TRUNCATE TABLE is_token;")
    lines.append("TRUNCATE TABLE is_modifier_stage;")
    lines.append("TRUNCATE TABLE is_modifier;")
    lines.append("SET FOREIGN_KEY_CHECKS = 1;")
    lines.append("")

    # ---- 藏品 ----
    lines.append(f"-- 藏品 {len(relics)} 件")
    columns = ("theme_id, code, name, description, effect, rarity, relic_type, "
               "price, trade_price, tradeable, remark")
    for index, relic in enumerate(relics, start=1):
        values = ", ".join([
            str(relic["theme_id"]),
            sql_str(relic["code"]),
            sql_str(relic["name"]),
            sql_str(relic["description"]),
            sql_str(relic["effect"]),
            sql_str(relic["rarity"]),
            sql_str(relic["relic_type"]),
            sql_num(relic["price"]),
            sql_num(relic["trade_price"]),
            sql_num(relic["tradeable"]),
            sql_str(relic["remark"]),
        ])
        lines.append(f"INSERT INTO is_relic (id, {columns}) VALUES ({index}, {values});")
    lines.append(f"ALTER TABLE is_relic AUTO_INCREMENT = {len(relics) + 1};")
    lines.append("")

    # ---- 通宝 + 零件（共用 is_token，用 kind 区分）----
    lines.append(f"-- 通宝 {len(coins)} 枚 + 零件 {len(parts)} 件（共用 is_token）")
    for index, token in enumerate(coins + parts, start=1):
        values = ", ".join([
            str(token["theme_id"]),
            sql_str(token["kind"]),
            sql_str(token["category"]),
            sql_str(token["name"]),
            sql_str(token["rarity"]),
            sql_str(token["description"]),
            sql_str(token["effect"]),
        ])
        lines.append(
            f"INSERT INTO is_token (id, theme_id, kind, category, name, rarity, description, effect) "
            f"VALUES ({index}, {values});")
    lines.append(f"ALTER TABLE is_token AUTO_INCREMENT = {len(coins) + len(parts) + 1};")
    lines.append("")

    # ---- 环境词条 + 阶段效果 ----
    lines.append(f"-- 环境词条 {len(modifiers)} 条（乌托邦/实托邦/岁时）")
    stage_id = 0
    for index, modifier in enumerate(modifiers, start=1):
        values = ", ".join([
            str(modifier["theme_id"]),
            sql_str(modifier["kind"]),
            sql_str(modifier["name"]),
            sql_str(modifier["description"]),
        ])
        lines.append(
            f"INSERT INTO is_modifier (id, theme_id, kind, name, description) "
            f"VALUES ({index}, {values});")
        for stage in modifier["stages"]:
            stage_id += 1
            lines.append(
                f"INSERT INTO is_modifier_stage (id, modifier_id, stage_order, stage_name, effect) "
                f"VALUES ({stage_id}, {index}, {stage['stage_order']}, "
                f"{sql_str(stage['stage_name'])}, {sql_str(stage['effect'])});")
    lines.append(f"ALTER TABLE is_modifier AUTO_INCREMENT = {len(modifiers) + 1};")
    lines.append(f"ALTER TABLE is_modifier_stage AUTO_INCREMENT = {stage_id + 1};")
    lines.append("")

    # ---- 事件 + 选项 ----
    lines.append(f"-- 事件 {len(events)} 个")
    option_id = 0
    for index, event in enumerate(events, start=1):
        values = ", ".join([
            str(event["theme_id"]),
            sql_str(event["name"]),
            sql_str(event["event_type"]),
            sql_str(event["description"]),
            str(event["floor_min"]),
            str(event["floor_max"]),
            sql_num(event["repeatable"]),
        ])
        lines.append(
            f"INSERT INTO is_event (id, theme_id, name, event_type, description, floor_min, floor_max, repeatable) "
            f"VALUES ({index}, {values});")
        for order, option in enumerate(event["options"], start=1):
            option_id += 1
            lines.append(
                f"INSERT INTO is_event_option (id, event_id, option_order, content, result_text) "
                f"VALUES ({option_id}, {index}, {order}, {sql_str(option['content'])}, "
                f"{sql_str(option['result_text'])});")
    lines.append(f"ALTER TABLE is_event AUTO_INCREMENT = {len(events) + 1};")
    lines.append(f"ALTER TABLE is_event_option AUTO_INCREMENT = {option_id + 1};")
    lines.append("")

    # ---- 事件-藏品关联（M:N）----
    lines.append(f"-- 事件-藏品关联 {len(links)} 条")
    for link in links:
        values = ", ".join([
            str(link["event_index"]),
            str(link["relic_index"]),
            sql_str(link["acquire_type"]),
            sql_str(link["condition_text"]),
        ])
        lines.append(
            f"INSERT INTO event_relic (event_id, relic_id, acquire_type, condition_text) "
            f"VALUES ({values});")
    lines.append("")
    lines.append("/* 数据完整性提示：")
    lines.append(" *   界园藏品源表没有「描述」列，全部为 NULL；")
    lines.append(" *   界园藏品「藏品等级」整列为待补充，rarity 全部为 NULL；")
    lines.append(" *   黑流藏品「藏品描述」整列为待补充，description 全部为 NULL。")
    lines.append(" *   前端对 NULL 统一渲染为「待补充」。 */")
    lines.append("/* 未匹配到收藏品表的名称（请核对源表）：")
    for theme_id, event_name, token in unmatched_relics:
        lines.append(f" *   主题 {theme_id} / 事件「{event_name}」：{token}")
    lines.append(" */")
    lines.append("/* 获取渠道中跳过的节点/未识别渠道：")
    for item in sorted(skipped_channels):
        lines.append(f" *   {item}")
    lines.append(" */")

    OUT_FILE.write_text("\n".join(lines) + "\n", encoding="utf-8")

    print(f"藏品 {len(relics)} 件（界园 {len(parse_relics_jy())} / 黑流 {len(parse_relics_bl())}）")
    print(f"通宝 {len(coins)} 枚 / 零件 {len(parts)} 件（合并写入 is_token）")
    print(f"环境词条 {len(modifiers)} 条（乌托邦/实托邦/岁时），"
          f"阶段效果 {sum(len(m['stages']) for m in modifiers)} 条")
    print(f"事件 {len(events)} 个，选项 {sum(len(e['options']) for e in events)} 条")
    print(f"事件-藏品关联 {len(links)} 条（渠道补充 {len(mapping_links)} 条，去重后合计）")
    if unmatched_relics:
        print("未匹配到的藏品名：")
        for theme_id, event_name, token in unmatched_relics:
            print(f"  主题 {theme_id} / {event_name}：{token}")
    if skipped_channels:
        print("跳过的节点/未识别渠道：", "、".join(sorted(skipped_channels)))
    print(f"已写出：{OUT_FILE}")


if __name__ == "__main__":
    main()
