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


def parse_floor(text):
    """「区域II至区域V」-> (2, 5)；「区域IV」-> (4, 4)。"""
    if not text:
        return 1, 1
    pattern = r"区域\s*([IVX]+)\s*(?:至\s*区域?\s*([IVX]+))?"
    match = re.search(pattern, str(text))
    if not match:
        number = to_int(text)
        return (number or 1), (number or 1)
    start = ROMAN.get(match.group(1), 1)
    end = ROMAN.get(match.group(2), start) if match.group(2) else start
    return start, max(start, end)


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


def parse_events():
    """事件表是合并单元格：类型/名称/层数/能否重复只在每组首行出现。"""
    events = []
    current = None
    for row in load_sheet(FILE_BL, "事件"):
        name = clean(row[1])
        if name:
            floor_min, floor_max = parse_floor(clean(row[2]))
            repeatable = None
            if clean(row[3]) == "能":
                repeatable = 1
            elif clean(row[3]) == "否":
                repeatable = 0
            current = {
                "theme_id": THEME_BL,
                "name": name,
                "event_type": clean(row[0]) or "不期而遇",
                "description": None,
                "floor_min": floor_min,
                "floor_max": floor_max,
                "repeatable": repeatable,
                "options": [],
            }
            events.append(current)
        if current is None:
            continue
        option = clean(row[4])
        if option:
            current["options"].append({
                "content": option,
                "result_text": clean(row[5]),
            })
    return events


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
    events = parse_events()

    # 同一主题 + 同一类别下重名会被唯一键拦下，先自查
    for label, items in (("藏品", relics), ("通宝", coins), ("零件", parts)):
        seen = {}
        for item in items:
            key = (item["theme_id"], item["name"])
            if key in seen:
                print(f"[重复] {label}：{item['name']}（主题 {item['theme_id']}）")
            seen[key] = True

    lines = []
    lines.append("/* ============================================================")
    lines.append(" *  真实业务数据（由 scripts/import_xlsx.py 生成，请勿手改）")
    lines.append(" *  来源：藏品的黑流树海 / 岁的界园志异 两份数据表")
    lines.append(f" *  藏品 {len(relics)} 件 / 通宝 {len(coins)} 枚 / 零件 {len(parts)} 件 / 事件 {len(events)} 个")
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
    lines.append("")
    lines.append("/* 数据完整性提示：")
    lines.append(" *   界园藏品源表没有「描述」列，全部为 NULL；")
    lines.append(" *   界园藏品「藏品等级」整列为待补充，rarity 全部为 NULL；")
    lines.append(" *   黑流藏品「藏品描述」整列为待补充，description 全部为 NULL。")
    lines.append(" *   前端对 NULL 统一渲染为「待补充」。 */")

    OUT_FILE.write_text("\n".join(lines) + "\n", encoding="utf-8")

    print(f"藏品 {len(relics)} 件（界园 {len(parse_relics_jy())} / 黑流 {len(parse_relics_bl())}）")
    print(f"通宝 {len(coins)} 枚 / 零件 {len(parts)} 件（合并写入 is_token）")
    print(f"环境词条 {len(modifiers)} 条（乌托邦/实托邦/岁时），"
          f"阶段效果 {sum(len(m['stages']) for m in modifiers)} 条")
    print(f"事件 {len(events)} 个，选项 {sum(len(e['options']) for e in events)} 条")
    print(f"已写出：{OUT_FILE}")


if __name__ == "__main__":
    main()
