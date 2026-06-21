package com.colregs.ppo;

import java.util.HashMap;
import java.util.Map;

public class RewardStrategyFactory {

    private static final Map<String, IScenarioReward> registry = new HashMap<>();

    // 使用静态块来注册所有奖励策略，确保只创建一次实例
    static {
        // 1. 对遇局面奖励
        registry.put("REWARD_HEAD_ON", new HeadOnReward());
        
        // 2. 交叉相遇让路船局面奖励 (右交叉)
        registry.put("REWARD_CROSSING_GIVEWAY", new CrossingGiveWayReward());
        
        // 3. 追越局面奖励
        registry.put("REWARD_OVERTAKING", new OvertakingReward());
        
        // 4. [新增] 紧迫左交叉直航船避碰奖励 (左转、减速、绕船尾)
        // 对应 UrgentStandOnHandler 策略
        registry.put("REWARD_URGENT_STANDON", new CrossingStandOnReward());
    }

    /**
     * 根据配置ID获取对应的奖励计算器实例。
     * @param configID 奖励配置ID
     * @return 对应的奖励计算器；如果未找到，则返回null。
     */
    public static IScenarioReward getCalculator(String configID) {
        return registry.get(configID);
    }
}