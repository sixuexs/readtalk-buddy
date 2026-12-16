package com.backend.constant;

import java.util.List;

/**
 * 情景模拟默认选项（原 SimulationService.getConfig 硬编码值的唯一参数源）。
 *
 * <p>后台可在 simulation_config 集合中编辑主题/性格；配置缺失或读取失败时
 * getConfig 回退到此处默认值，保证小程序契约不变。
 */
public final class SimulationDefaults {

    private SimulationDefaults() { /* constants only */ }

    public static final List<String> THEMES =
            List.of("书友初识", "读书交流", "读后感分享", "书友论道", "茶歇闲聊");

    public static final List<String> PERSONALITIES =
            List.of("乐观开朗自来熟", "不善交际慢热", "幽默风趣社牛", "沉稳内敛观察者");
}
