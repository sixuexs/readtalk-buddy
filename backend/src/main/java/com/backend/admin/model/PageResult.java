package com.backend.admin.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 后台管理统一分页结果（仅 /api/admin/* 使用；小程序接口不受影响）。
 * page 从 1 起。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PageResult<T> {

    private List<T> list;
    private long total;
    private int page;
    private int size;

    public static <T> PageResult<T> of(List<T> list, long total, int page, int size) {
        return new PageResult<>(list, total, page, size);
    }

    /** 内存分页（演示级数据量）：对全量列表做过滤后截取。 */
    public static <T> PageResult<T> ofInMemory(List<T> all, int page, int size) {
        int p = Math.max(1, page);
        int s = Math.max(1, Math.min(size, 200));
        int from = Math.min((p - 1) * s, all.size());
        int to = Math.min(from + s, all.size());
        return new PageResult<>(all.subList(from, to), all.size(), p, s);
    }
}
