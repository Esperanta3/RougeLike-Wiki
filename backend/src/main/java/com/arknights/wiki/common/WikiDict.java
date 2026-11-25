package com.arknights.wiki.common;

/**
 * 项目内的固定字典。
 *
 * <p>稀有度、头衔这类“少量且稳定”的枚举直接写在代码里，比查字典表更直观；
 * 字典表 sys_dict 留给运营期可能变化的项。</p>
 */
public final class WikiDict {

    /** 每次审核通过获得的贡献分 */
    public static final int SCORE_PER_APPROVAL = 10;

    /** 每次被驳回扣除的贡献分（不会扣成负数） */
    public static final int SCORE_PER_REJECTION = 2;

    public static final String ROLE_ADMIN = "ADMIN";
    public static final String ROLE_USER = "USER";

    public static final String TARGET_RELIC = "RELIC";
    public static final String TARGET_EVENT = "EVENT";

    public static final String ACTION_CREATE = "CREATE";
    public static final String ACTION_UPDATE = "UPDATE";
    public static final String ACTION_DELETE = "DELETE";

    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_APPROVED = "APPROVED";
    public static final String STATUS_REJECTED = "REJECTED";

    private WikiDict() {
    }

    /**
     * 稀有度中文名。
     */
    public static String rarityLabel(Integer rarity) {
        if (rarity == null) {
            return "未知";
        }
        return switch (rarity) {
            case 1 -> "普通";
            case 2 -> "稀有";
            case 3 -> "超稀有";
            default -> "未知";
        };
    }

    /**
     * 贡献分换算头衔。
     */
    public static String titleOf(int score) {
        if (score >= 200) {
            return "编年史学者";
        }
        if (score >= 50) {
            return "档案管理员";
        }
        return "见习记录员";
    }

    /**
     * 获取方式中文名。
     */
    public static String acquireTypeLabel(String acquireType) {
        if (acquireType == null) {
            return "";
        }
        return switch (acquireType) {
            case "DROP" -> "掉落";
            case "BUY" -> "购买";
            case "REWARD" -> "奖励";
            default -> acquireType;
        };
    }
}
