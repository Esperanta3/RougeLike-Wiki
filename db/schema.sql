/* =============================================================================
 *  明日方舟 · 集成战略 Wiki —— 数据库结构脚本 v1.0
 *  DBMS : MySQL 8.0+    字符集 : utf8mb4 / utf8mb4_0900_ai_ci
 *  说明 : 16 张表（业务/用户相关 14 张 + 操作日志、数据字典 2 张辅助表）
 *         关系覆盖 1:1(user_profile)、1:N(theme→relic/event, event→option,
 *         user→edit_request→revision)、M:N(event↔relic, user↔relic)
 *
 *  执行 : mysql -u root -p < db/schema.sql
 *  注意 : 下方 DROP DATABASE 会清空同名库，仅用于初始化环境
 * ============================================================================= */

DROP DATABASE IF EXISTS arknights_wiki;
CREATE DATABASE arknights_wiki DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE arknights_wiki;

/* -----------------------------------------------------------------------------
 * 1. sys_user  用户表
 * -------------------------------------------------------------------------- */
CREATE TABLE sys_user (
  id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  username    VARCHAR(50)     NOT NULL                COMMENT '登录名',
  password    VARCHAR(100)    NOT NULL                COMMENT 'BCrypt 密文',
  nickname    VARCHAR(50)     DEFAULT NULL            COMMENT '昵称',
  email       VARCHAR(120)    DEFAULT NULL            COMMENT '邮箱',
  role        VARCHAR(16)     NOT NULL DEFAULT 'USER' COMMENT '角色 ADMIN / USER',
  status      TINYINT         NOT NULL DEFAULT 1      COMMENT '1-正常 0-禁用',
  create_time DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  deleted     TINYINT         NOT NULL DEFAULT 0      COMMENT '逻辑删除 0-未删 1-已删',
  PRIMARY KEY (id),
  UNIQUE KEY uk_username (username),
  KEY idx_role_status (role, status)
) ENGINE = InnoDB COMMENT = '用户表';

/* -----------------------------------------------------------------------------
 * 2. user_profile  用户扩展信息  与 sys_user 构成 1:1
 * -------------------------------------------------------------------------- */
CREATE TABLE user_profile (
  id               BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  user_id          BIGINT UNSIGNED NOT NULL               COMMENT '关联 sys_user.id',
  avatar           VARCHAR(255)    DEFAULT NULL           COMMENT '头像地址',
  bio              VARCHAR(200)    DEFAULT NULL           COMMENT '个人简介',
  contribution_score INT           NOT NULL DEFAULT 0     COMMENT '贡献分（审核通过累加）',
  title            VARCHAR(32)     NOT NULL DEFAULT '见习记录员' COMMENT '头衔',
  approved_count   INT             NOT NULL DEFAULT 0     COMMENT '累计通过申请数',
  rejected_count   INT             NOT NULL DEFAULT 0     COMMENT '累计被驳回数',
  last_login_time  DATETIME        DEFAULT NULL           COMMENT '最近登录时间',
  create_time      DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time      DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_user_id (user_id),
  CONSTRAINT fk_profile_user FOREIGN KEY (user_id) REFERENCES sys_user (id) ON DELETE CASCADE
) ENGINE = InnoDB COMMENT = '用户扩展信息（与 sys_user 1:1）';

/* -----------------------------------------------------------------------------
 * 3. is_theme  集成战略主题（期数）
 * -------------------------------------------------------------------------- */
CREATE TABLE is_theme (
  id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  code        VARCHAR(16)     NOT NULL                COMMENT '主题代号，如 IS2 / IS3',
  name        VARCHAR(64)     NOT NULL                COMMENT '主题名称',
  description TEXT                                    COMMENT '主题简介',
  cover_url   VARCHAR(255)    DEFAULT NULL            COMMENT '封面图',
  sort_order  INT             NOT NULL DEFAULT 0      COMMENT '排序值，越小越靠前',
  status      TINYINT         NOT NULL DEFAULT 1      COMMENT '1-开放 0-关闭',
  create_time DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_code (code)
) ENGINE = InnoDB COMMENT = '集成战略主题表';

/* -----------------------------------------------------------------------------
 * 3.1 is_theme_module  主题模块表（is_theme 1:N）
 *
 * 每个主题拥有的模块不同：界园是「收藏品 / 事件 / 通宝 / 岁时」，
 * 黑流树海是「收藏品 / 事件 / 零件 / 乌托邦 / 实托邦」。
 * 把模块做成数据而不是写死在代码里，以后加主题只加几行 INSERT。
 *
 * enabled=0 表示该类数据尚未接入，前端仍展示入口但提示「数据待接入」。
 * -------------------------------------------------------------------------- */
CREATE TABLE is_theme_module (
  id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  theme_id    BIGINT UNSIGNED NOT NULL                COMMENT '所属主题 is_theme.id',
  module_code VARCHAR(16)     NOT NULL                COMMENT 'RELIC/EVENT/COIN/PART/UTOPIA/DYSTOPIA/SHISUI',
  module_name VARCHAR(32)     NOT NULL                COMMENT '展示名称，如「收藏品」「乌托邦」',
  sort_order  INT             NOT NULL DEFAULT 0      COMMENT '排序值，越小越靠前',
  enabled     TINYINT         NOT NULL DEFAULT 1      COMMENT '1-已接入 0-待接入',
  create_time DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_theme_module (theme_id, module_code),
  CONSTRAINT fk_module_theme FOREIGN KEY (theme_id) REFERENCES is_theme (id) ON DELETE CASCADE
) ENGINE = InnoDB COMMENT = '主题模块表（is_theme 1:N）';

/* -----------------------------------------------------------------------------
 * 4. is_relic  藏品表
 * -------------------------------------------------------------------------- */
CREATE TABLE is_relic (
  id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  theme_id    BIGINT UNSIGNED NOT NULL                COMMENT '所属主题 is_theme.id',
  code        VARCHAR(16)     DEFAULT NULL            COMMENT '藏品编号（各主题格式不同，如 001 / 1）',
  name        VARCHAR(64)     NOT NULL                COMMENT '藏品名称',
  description TEXT                                    COMMENT '藏品描述（界园数据源暂无此列，允许为空）',
  effect      TEXT                                    COMMENT '效果文本',
  rarity      VARCHAR(8)      DEFAULT NULL            COMMENT '稀有度档位 t0-t3；数据源未标注时为空',
  relic_type  VARCHAR(32)     NOT NULL DEFAULT '战术' COMMENT '藏品类目，如 多元奇物 / 斗争之物 / 巧用珍藏',
  price       INT             DEFAULT NULL            COMMENT '行商售价，单位源石锭（黑流「价值」/ 界园「诡异行商价值」）',
  trade_price INT             DEFAULT NULL            COMMENT '易与价格，单位生命值（仅界园，多数未标注）',
  tradeable   TINYINT         DEFAULT NULL            COMMENT '失与得可否交换 1-可 0-不可 NULL-未标注',
  remark      VARCHAR(255)    DEFAULT NULL            COMMENT '备注栏原文',
  source      VARCHAR(64)     DEFAULT NULL            COMMENT '出处（商店/事件/关卡/初始）',
  icon_url    VARCHAR(255)    DEFAULT NULL            COMMENT '图标',
  status      TINYINT         NOT NULL DEFAULT 1      COMMENT '1-已发布 0-草稿',
  version     INT             NOT NULL DEFAULT 0      COMMENT '乐观锁版本号',
  create_by   BIGINT UNSIGNED DEFAULT NULL            COMMENT '创建人',
  update_by   BIGINT UNSIGNED DEFAULT NULL            COMMENT '最后修改人',
  create_time DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted     TINYINT         NOT NULL DEFAULT 0      COMMENT '逻辑删除',
  PRIMARY KEY (id),
  UNIQUE KEY uk_theme_name (theme_id, name),
  UNIQUE KEY uk_theme_code (theme_id, code),
  KEY idx_rarity (theme_id, rarity),
  KEY idx_type (theme_id, relic_type),
  KEY idx_name (name),
  CONSTRAINT fk_relic_theme FOREIGN KEY (theme_id) REFERENCES is_theme (id)
) ENGINE = InnoDB COMMENT = '藏品表';

/* -----------------------------------------------------------------------------
 * 4.1 is_token  通宝 / 零件表
 *
 * 为什么通宝和零件共用一张表：
 *   两者字段完全同构（类别 / 名称 / 稀有度 / 描述 / 效果），
 *   只是一套类别词表属于界园（花/厉/衡），另一套属于黑流（自然物/加工品/概念体），
 *   且永远不同时出现在同一个主题里。用 kind 区分即可，不必写两套结构和两套 CRUD。
 *
 * 为什么不和 is_relic 合并：
 *   藏品有编号、行商价格、易与价格、能否交换等专属字段，
 *   且「类型」是品目（多元奇物/斗争之物），与这里的类别语义不同。
 * -------------------------------------------------------------------------- */
CREATE TABLE is_token (
  id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  theme_id    BIGINT UNSIGNED NOT NULL                COMMENT '所属主题 is_theme.id',
  kind        VARCHAR(8)      NOT NULL                COMMENT 'COIN-通宝 PART-零件',
  category    VARCHAR(16)     NOT NULL                COMMENT '类别：通宝 花/厉/衡；零件 自然物/加工品/概念体',
  name        VARCHAR(64)     NOT NULL                COMMENT '名称（通宝不含「花-」这类前缀）',
  rarity      VARCHAR(8)      DEFAULT NULL            COMMENT '稀有度档位 t0-t3',
  description TEXT                                    COMMENT '描述',
  effect      TEXT                                    COMMENT '效果',
  status      TINYINT         NOT NULL DEFAULT 1      COMMENT '1-已发布 0-草稿',
  version     INT             NOT NULL DEFAULT 0      COMMENT '乐观锁版本号',
  create_by   BIGINT UNSIGNED DEFAULT NULL,
  update_by   BIGINT UNSIGNED DEFAULT NULL,
  create_time DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted     TINYINT         NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_theme_kind_name (theme_id, kind, name),
  KEY idx_kind_category (theme_id, kind, category),
  KEY idx_rarity (theme_id, rarity),
  CONSTRAINT fk_token_theme FOREIGN KEY (theme_id) REFERENCES is_theme (id)
) ENGINE = InnoDB COMMENT = '通宝/零件表（与 is_relic 并列）';

/* -----------------------------------------------------------------------------
 * 4.2 is_modifier  主题环境词条表（乌托邦 / 实托邦 / 岁时）
 * -------------------------------------------------------------------------- */
CREATE TABLE is_modifier (
  id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  theme_id    BIGINT UNSIGNED NOT NULL                COMMENT '所属主题 is_theme.id',
  kind        VARCHAR(16)     NOT NULL                COMMENT 'UTOPIA-乌托邦 DYSTOPIA-实托邦 SHISUI-岁时',
  name        VARCHAR(64)     NOT NULL                COMMENT '名称',
  description TEXT                                    COMMENT '描述',
  status      TINYINT         NOT NULL DEFAULT 1      COMMENT '1-已发布 0-草稿',
  version     INT             NOT NULL DEFAULT 0      COMMENT '乐观锁版本号',
  create_by   BIGINT UNSIGNED DEFAULT NULL,
  update_by   BIGINT UNSIGNED DEFAULT NULL,
  create_time DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted     TINYINT         NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_theme_kind_name (theme_id, kind, name),
  KEY idx_theme_kind (theme_id, kind),
  CONSTRAINT fk_modifier_theme FOREIGN KEY (theme_id) REFERENCES is_theme (id)
) ENGINE = InnoDB COMMENT = '主题环境词条表（乌托邦/实托邦/岁时）';

/* -----------------------------------------------------------------------------
 * 4.3 is_modifier_stage  词条阶段效果表（is_modifier 1:N）
 *
 * 乌托邦只有一个「效果」，实托邦分早期/中期/晚期，岁时分朦胧/真切/入髓/醒觉。
 * 统一成阶段子表后，三类词条用同一个模型，前端也只需一套渲染。
 * -------------------------------------------------------------------------- */
CREATE TABLE is_modifier_stage (
  id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  modifier_id BIGINT UNSIGNED NOT NULL                COMMENT '所属词条 is_modifier.id',
  stage_order INT             NOT NULL DEFAULT 1      COMMENT '阶段顺序，从 1 开始',
  stage_name  VARCHAR(16)     NOT NULL                COMMENT '阶段名称：效果 / 早期·中期·晚期 / 朦胧·真切·入髓·醒觉',
  effect      TEXT                                    COMMENT '该阶段效果',
  create_time DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_modifier_stage (modifier_id, stage_order),
  KEY idx_modifier (modifier_id),
  CONSTRAINT fk_stage_modifier FOREIGN KEY (modifier_id) REFERENCES is_modifier (id) ON DELETE CASCADE
) ENGINE = InnoDB COMMENT = '词条阶段效果表（is_modifier 1:N）';

/* -----------------------------------------------------------------------------
 * 5. is_event  事件节点表
 * -------------------------------------------------------------------------- */
CREATE TABLE is_event (
  id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  theme_id    BIGINT UNSIGNED NOT NULL                COMMENT '所属主题 is_theme.id',
  name        VARCHAR(64)     NOT NULL                COMMENT '事件名称',
  event_type  VARCHAR(32)     NOT NULL DEFAULT '不期而遇' COMMENT '作战/不期而遇/安全屋/诡意行商/命运所指',
  description TEXT                                    COMMENT '剧情描述',
  floor_min   TINYINT         NOT NULL DEFAULT 1      COMMENT '出现层数-下限（界面显示为「区域 I-VI」）',
  floor_max   TINYINT         NOT NULL DEFAULT 1      COMMENT '出现层数-上限',
  repeatable  TINYINT         DEFAULT NULL            COMMENT '能否重复出现 1-能 0-否 NULL-未标注',
  image_url   VARCHAR(255)    DEFAULT NULL            COMMENT '事件插图',
  status      TINYINT         NOT NULL DEFAULT 1      COMMENT '1-已发布 0-草稿',
  version     INT             NOT NULL DEFAULT 0      COMMENT '乐观锁版本号',
  create_by   BIGINT UNSIGNED DEFAULT NULL,
  update_by   BIGINT UNSIGNED DEFAULT NULL,
  create_time DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted     TINYINT         NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_theme_event_name (theme_id, event_type, name),
  KEY idx_event_type (event_type),
  KEY idx_floor (floor_min, floor_max),
  CONSTRAINT fk_event_theme FOREIGN KEY (theme_id) REFERENCES is_theme (id)
) ENGINE = InnoDB COMMENT = '事件节点表';

/* -----------------------------------------------------------------------------
 * 6. is_event_option  事件选项表  is_event 1:N
 * -------------------------------------------------------------------------- */
CREATE TABLE is_event_option (
  id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  event_id    BIGINT UNSIGNED NOT NULL                COMMENT '所属事件 is_event.id',
  option_order TINYINT        NOT NULL DEFAULT 1      COMMENT '选项序号',
  content     VARCHAR(255)    NOT NULL                COMMENT '选项文本',
  result_text TEXT                                    COMMENT '选择结果描述',
  requirement VARCHAR(255)    DEFAULT NULL            COMMENT '前置条件（如需某藏品/某职业）',
  create_time DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_event (event_id),
  CONSTRAINT fk_option_event FOREIGN KEY (event_id) REFERENCES is_event (id) ON DELETE CASCADE
) ENGINE = InnoDB COMMENT = '事件选项表（is_event 1:N）';

/* -----------------------------------------------------------------------------
 * 7. event_relic  事件-藏品关联表  M:N
 * -------------------------------------------------------------------------- */
CREATE TABLE event_relic (
  id           BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  event_id     BIGINT UNSIGNED NOT NULL               COMMENT '事件 is_event.id',
  relic_id     BIGINT UNSIGNED NOT NULL               COMMENT '藏品 is_relic.id',
  acquire_type VARCHAR(16)     NOT NULL DEFAULT 'DROP' COMMENT '获取方式 DROP-掉落 BUY-购买 REWARD-奖励',
  probability  DECIMAL(5,2)    DEFAULT NULL           COMMENT '掉落概率（百分比）',
  condition_text VARCHAR(255)  DEFAULT NULL           COMMENT '触发条件说明',
  create_time  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_event_relic (event_id, relic_id),
  KEY idx_relic (relic_id),
  CONSTRAINT fk_er_event FOREIGN KEY (event_id) REFERENCES is_event (id) ON DELETE CASCADE,
  CONSTRAINT fk_er_relic FOREIGN KEY (relic_id) REFERENCES is_relic (id) ON DELETE CASCADE
) ENGINE = InnoDB COMMENT = '事件-藏品关联表（M:N）';

/* -----------------------------------------------------------------------------
 * 8. is_edit_request  用户修改申请表  sys_user 1:N
 * -------------------------------------------------------------------------- */
CREATE TABLE is_edit_request (
  id           BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  user_id      BIGINT UNSIGNED NOT NULL               COMMENT '提交人 sys_user.id',
  target_type  VARCHAR(16)     NOT NULL               COMMENT '修改目标类型 RELIC / EVENT / COIN / PART / MODIFIER',
  target_id    BIGINT UNSIGNED DEFAULT NULL           COMMENT '目标记录 id（新增申请时为空）',
  target_name  VARCHAR(64)     NOT NULL               COMMENT '冗余目标名称，便于列表展示',
  action       VARCHAR(16)     NOT NULL DEFAULT 'UPDATE' COMMENT 'CREATE / UPDATE / DELETE',
  before_json  JSON            DEFAULT NULL           COMMENT '修改前快照',
  after_json   JSON            DEFAULT NULL           COMMENT '修改后快照',
  reason       VARCHAR(255)    DEFAULT NULL           COMMENT '修改理由',
  status       VARCHAR(16)     NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING / APPROVED / REJECTED',
  reviewer_id  BIGINT UNSIGNED DEFAULT NULL           COMMENT '审核人',
  review_comment VARCHAR(255)  DEFAULT NULL           COMMENT '审核意见',
  review_time  DATETIME        DEFAULT NULL           COMMENT '审核时间',
  create_time  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_user_status (user_id, status),
  KEY idx_target (target_type, target_id),
  KEY idx_status_time (status, create_time),
  CONSTRAINT fk_edit_user FOREIGN KEY (user_id) REFERENCES sys_user (id),
  CONSTRAINT fk_edit_reviewer FOREIGN KEY (reviewer_id) REFERENCES sys_user (id)
) ENGINE = InnoDB COMMENT = '用户修改申请表（sys_user 1:N）';

/* -----------------------------------------------------------------------------
 * 9. is_revision  版本快照表  审核通过后归档，支持 diff 与回滚
 * -------------------------------------------------------------------------- */
CREATE TABLE is_revision (
  id              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  target_type     VARCHAR(16)     NOT NULL            COMMENT 'RELIC / EVENT / COIN / PART / MODIFIER',
  target_id       BIGINT UNSIGNED NOT NULL            COMMENT '目标记录 id',
  version_no      INT             NOT NULL            COMMENT '版本号，从 1 递增',
  snapshot_json   JSON            NOT NULL            COMMENT '该版本的完整数据快照',
  change_summary  VARCHAR(255)    DEFAULT NULL        COMMENT '变更摘要',
  edit_request_id BIGINT UNSIGNED DEFAULT NULL        COMMENT '来源申请单',
  operator_id     BIGINT UNSIGNED NOT NULL            COMMENT '操作人',
  create_time     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_target_version (target_type, target_id, version_no),
  KEY idx_edit_request (edit_request_id),
  CONSTRAINT fk_rev_request FOREIGN KEY (edit_request_id) REFERENCES is_edit_request (id) ON DELETE SET NULL
) ENGINE = InnoDB COMMENT = '版本快照表';

/* -----------------------------------------------------------------------------
 * 10. is_favorite  用户收藏藏品表  M:N
 * -------------------------------------------------------------------------- */
CREATE TABLE is_favorite (
  id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  user_id     BIGINT UNSIGNED NOT NULL,
  relic_id    BIGINT UNSIGNED NOT NULL,
  create_time DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_user_relic (user_id, relic_id),
  KEY idx_relic (relic_id),
  CONSTRAINT fk_fav_user FOREIGN KEY (user_id) REFERENCES sys_user (id) ON DELETE CASCADE,
  CONSTRAINT fk_fav_relic FOREIGN KEY (relic_id) REFERENCES is_relic (id) ON DELETE CASCADE
) ENGINE = InnoDB COMMENT = '用户收藏表（M:N）';

/* -----------------------------------------------------------------------------
 * 11. sys_operation_log  操作日志（辅助表，不计入核心表数量）
 * -------------------------------------------------------------------------- */
CREATE TABLE sys_operation_log (
  id            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  user_id       BIGINT UNSIGNED DEFAULT NULL,
  username      VARCHAR(50)     DEFAULT NULL,
  module        VARCHAR(50)     DEFAULT NULL          COMMENT '模块',
  operation     VARCHAR(100)    DEFAULT NULL          COMMENT '操作描述',
  method        VARCHAR(10)     DEFAULT NULL          COMMENT 'HTTP 方法',
  request_uri   VARCHAR(255)    DEFAULT NULL,
  request_param TEXT,
  ip            VARCHAR(64)     DEFAULT NULL,
  cost_ms       BIGINT          DEFAULT NULL          COMMENT '耗时毫秒',
  success       TINYINT         NOT NULL DEFAULT 1,
  error_msg     VARCHAR(500)    DEFAULT NULL,
  create_time   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_user_time (user_id, create_time),
  KEY idx_module (module)
) ENGINE = InnoDB COMMENT = '操作日志表（辅助）';

/* -----------------------------------------------------------------------------
 * 12. sys_dict  数据字典（辅助表）
 * -------------------------------------------------------------------------- */
CREATE TABLE sys_dict (
  id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  dict_type   VARCHAR(50)     NOT NULL                COMMENT '字典类型，如 relic_rarity',
  dict_code   VARCHAR(50)     NOT NULL                COMMENT '字典值',
  dict_label  VARCHAR(100)    NOT NULL                COMMENT '显示文本',
  sort_order  INT             NOT NULL DEFAULT 0,
  remark      VARCHAR(255)    DEFAULT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_type_code (dict_type, dict_code)
) ENGINE = InnoDB COMMENT = '数据字典表（辅助）';
