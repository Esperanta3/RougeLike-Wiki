/* =============================================================================
 *  明日方舟 · 集成战略 Wiki —— 初始化数据（基础数据）
 *
 *  这里只放「主题 / 账号 / 字典」这类基础数据。
 *  藏品、通宝、事件等业务数据来自真实数据表，由脚本导入：
 *      python scripts/import_xlsx.py          # 生成 db/real_data.sql
 *      mysql -u wiki -p < db/real_data.sql
 *
 *  账号：admin / admin123        （管理员）
 *        chronicler / 123456     （普通用户）
 *        kuranta / 123456        （普通用户）
 *        sarkaz_momo / 123456    （普通用户）
 * ============================================================================= */

USE arknights_wiki;

/* -----------------------------------------------------------------------------
 * 主题：当前只开放两个已录入数据的主题
 *   岁的界园志异  —— 藏品 294 件 + 通宝 40 枚
 *   沉沦者的黑流树海 —— 藏品 96 件 + 事件 5 个
 * -------------------------------------------------------------------------- */
INSERT INTO is_theme (id, code, name, description, cover_url, sort_order, status) VALUES
(1, 'IS6', '岁的界园志异', '百灶城边，依山傍水处，游人流连忘返。如今已清退旁人，严阵以待。
你打开大门，眺望山巅，镇抚仪式由此开始。', '/themes/jieyuan.jpg', 1, 1),
(2, 'IS7', '沉沦者的黑流树海', '黑流之下，树海之中，埋藏着不止一个秘密。阴谋家和探险者恣意出入，侵扰此地，沉沦其中。保持清醒，否则你也将永远成为其中一员。', '/themes/blackflow.jpg', 2, 1);

/* -----------------------------------------------------------------------------
 * 主题模块：每个主题拥有的模块不同，由这张表决定导航结构
 *   enabled=0 表示该类数据尚未接入，前端展示入口但提示「数据待接入」
 * -------------------------------------------------------------------------- */
INSERT INTO is_theme_module (theme_id, module_code, module_name, sort_order, enabled) VALUES
-- 岁的界园志异
(1, 'RELIC', '收藏品', 1, 1),
(1, 'EVENT', '事件',   2, 1),
(1, 'COIN',  '通宝',   3, 1),
(1, 'SHISUI', '岁时',  4, 1),
-- 沉沦者的黑流树海
(2, 'RELIC', '收藏品',  1, 1),
(2, 'EVENT', '事件',    2, 1),
(2, 'PART',  '零件',    3, 1),
(2, 'UTOPIA', '乌托邦', 4, 1),
(2, 'DYSTOPIA', '实托邦', 5, 1);

/* -----------------------------------------------------------------------------
 * 用户（密码均为 BCrypt 密文）
 * -------------------------------------------------------------------------- */
INSERT INTO sys_user (id, username, password, nickname, email, role, status) VALUES
(1, 'admin', '$2a$10$ikoCRutc1sKtr5nhv4fZC.wrPQ9ddHDrvlEjsz.5uG.kbJMPTSAoi', '档案室主任', 'admin@arkwiki.local', 'ADMIN', 1),
(2, 'chronicler', '$2a$10$mAXxcLUZZ/mNCaRS/Cvo6uJG3Dv10sq1VzsIWQSAkekVW9fuu768m', '夜航的记录员', 'chronicler@arkwiki.local', 'USER', 1),
(3, 'kuranta', '$2a$10$mAXxcLUZZ/mNCaRS/Cvo6uJG3Dv10sq1VzsIWQSAkekVW9fuu768m', '库兰塔', NULL, 'USER', 1),
(4, 'sarkaz_momo', '$2a$10$mAXxcLUZZ/mNCaRS/Cvo6uJG3Dv10sq1VzsIWQSAkekVW9fuu768m', '萨卡兹的墨墨', NULL, 'USER', 1);

INSERT INTO user_profile (user_id, avatar, bio, contribution_score, title, approved_count, rejected_count, last_login_time) VALUES
(1, NULL, '负责审核与数据录入。', 300, '编年史学者', 30, 0, '2026-12-12 20:10:00'),
(2, NULL, '只写自己走过的路线。', 60, '档案管理员', 6, 1, '2026-12-12 19:32:00'),
(3, NULL, '傀影与猩红孤钻爱好者。', 20, '见习记录员', 2, 0, '2026-12-11 21:05:00'),
(4, NULL, '新人，请多指教。', 0, '见习记录员', 0, 0, '2026-12-12 12:00:00');

/* -----------------------------------------------------------------------------
 * 数据字典
 *   稀有度 t0-t3 原样存库、原样展示，不猜测其游戏内含义
 * -------------------------------------------------------------------------- */
INSERT INTO sys_dict (dict_type, dict_code, dict_label, sort_order) VALUES
('token_kind', 'COIN', '通宝', 1),
('token_kind', 'PART', '零件', 2),
('event_type', '作战', '作战', 1),
('event_type', '不期而遇', '不期而遇', 2),
('event_type', '安全屋', '安全屋', 3),
('event_type', '诡意行商', '诡意行商', 4),
('event_type', '命运所指', '命运所指', 5),
('edit_status', 'PENDING', '待审核', 1),
('edit_status', 'APPROVED', '已通过', 2),
('edit_status', 'REJECTED', '已驳回', 3);
