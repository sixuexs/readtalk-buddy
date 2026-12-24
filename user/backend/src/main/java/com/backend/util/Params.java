package com.backend.util;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

// 参数解析 / 文本规则 / 通用小工具
public final class Params {

    private Params() {
    }

    public static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    public static boolean notBlank(String s) {
        return !isBlank(s);
    }

    public static String str(Object value, String defaultValue) {
        if (value == null) {
            return defaultValue;
        }
        String s = String.valueOf(value);
        return s.isBlank() ? defaultValue : s;
    }

    public static String strOrNull(Object value) {
        if (value == null) {
            return null;
        }
        String s = String.valueOf(value).trim();
        return s.isEmpty() ? null : s;
    }

    public static int intOf(Object value, int defaultValue) {
        if (value instanceof Number n) {
            return n.intValue();
        }
        if (value != null) {
            try {
                return (int) Math.round(Double.parseDouble(String.valueOf(value).trim()));
            } catch (Exception ignored) {
                // 非数字返回默认值
            }
        }
        return defaultValue;
    }

    public static List<String> strList(Object value) {
        List<String> out = new ArrayList<>();
        if (value instanceof Collection<?> c) {
            for (Object o : c) {
                if (o == null) {
                    continue;
                }
                String s = String.valueOf(o).trim();
                if (!s.isEmpty()) {
                    out.add(s);
                }
            }
        } else if (value instanceof String s && !s.isBlank()) {
            out.add(s.trim());
        }
        return out;
    }

    public static String shortUuid() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 8);
    }

    public static String iso(long epochMillis) {
        return Instant.ofEpochMilli(epochMillis).toString();
    }

    public static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    public static String truncate(String text, int max) {
        if (text == null) {
            return "";
        }
        String s = text.trim();
        return s.length() <= max ? s : s.substring(0, max) + "…";
    }

    public static int countOccurrences(String text, String token) {
        if (text == null || token == null || token.isEmpty()) {
            return 0;
        }
        int count = 0;
        int idx = 0;
        while ((idx = text.indexOf(token, idx)) >= 0) {
            count++;
            idx += token.length();
        }
        return count;
    }

    public static int countAny(String text, List<String> tokens) {
        if (text == null || tokens == null) {
            return 0;
        }
        int total = 0;
        for (String token : tokens) {
            total += countOccurrences(text, token);
        }
        return total;
    }

    public static boolean containsAny(String text, List<String> tokens) {
        if (text == null || tokens == null) {
            return false;
        }
        for (String token : tokens) {
            if (text.contains(token)) {
                return true;
            }
        }
        return false;
    }

    public static String firstMatch(String text, List<String> tokens) {
        if (text == null || tokens == null) {
            return null;
        }
        int bestIdx = Integer.MAX_VALUE;
        String best = null;
        for (String token : tokens) {
            int idx = text.indexOf(token);
            if (idx >= 0 && idx < bestIdx) {
                bestIdx = idx;
                best = token;
            }
        }
        return best;
    }

    public static String removeWords(String text, List<String> tokens) {
        if (text == null) {
            return "";
        }
        String result = text;
        for (String token : tokens) {
            result = result.replace(token, "");
        }
        // 清理删词后残留的重复标点
        result = result.replaceAll("[，,]{2,}", "，").replaceAll("……+", "……");
        result = result.replaceAll("^[，,、\\s]+", "").trim();
        return result.isEmpty() ? text : result;
    }
}
