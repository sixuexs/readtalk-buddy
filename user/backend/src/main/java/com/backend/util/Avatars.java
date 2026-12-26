package com.backend.util;

import java.util.List;
import java.util.Map;

// 头像映射：规则与前端 simulation.vue 保持一致（静态资源在纯英文路径 /static/avatars/ 下）
public final class Avatars {

    private Avatars() {
    }

    public static final String SELF = "/static/avatars/self.jpg";
    private static final String SUNNY = "/static/avatars/avatar-sunny.jpg";
    private static final String SHY = "/static/avatars/avatar-shy.jpg";
    private static final String HUMOR = "/static/avatars/avatar-humor.jpg";
    private static final String CALM = "/static/avatars/avatar-calm.jpg";
    private static final String DEFAULT_OTHER = SUNNY;

    private static final Map<String, String> EXACT = Map.of(
            "乐观开朗自来熟", SUNNY,
            "不善交际慢热", SHY,
            "幽默风趣社牛", HUMOR,
            "沉稳内敛观察者", CALM
    );

    private static final List<String> ALL = List.of(SUNNY, SHY, HUMOR, CALM);

    public static String selfAvatar() {
        return SELF;
    }

    /** 按性格匹配对话人头像：精确匹配 → 关键词 → 自定义名称哈希稳定分配 */
    public static String otherAvatar(String personality) {
        String key = personality == null ? "" : personality.trim();
        String exact = EXACT.get(key);
        if (exact != null) {
            return exact;
        }
        if (key.matches(".*(乐观|开朗|自来熟|阳光|热情).*")) {
            return SUNNY;
        }
        if (key.matches(".*(慢热|害羞|腼腆|不善|内向).*")) {
            return SHY;
        }
        if (key.matches(".*(幽默|社牛|风趣|搞笑).*")) {
            return HUMOR;
        }
        if (key.matches(".*(沉稳|内敛|观察|冷静|安静).*")) {
            return CALM;
        }
        if (key.isEmpty()) {
            return DEFAULT_OTHER;
        }
        int hash = 0;
        for (int i = 0; i < key.length(); i++) {
            hash = (hash * 31 + key.charAt(i)) & 0x7fffffff;
        }
        return ALL.get(hash % ALL.size());
    }
}
