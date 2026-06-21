package com.colregs.ppo;

import com.colregs.Ship;
import com.colregs.utils.Vector2; // 确保导入

public interface IScenarioReward {
    
    /**
     * 计算特定于当前场景的规则奖励部分。
     * [修改] 增加 goalPoint 参数，以便奖励函数能与策略层的目标保持一致。
     * 
     * @param ownShip 本船
     * @param targetShip 目标船
     * @param goalPoint 当前策略的目标航点
     * @return 基于规则的奖励值
     */
    double calculateRuleReward(Ship ownShip, Ship targetShip, Vector2 goalPoint);
}