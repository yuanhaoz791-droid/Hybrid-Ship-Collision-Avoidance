package com.colregs.strategies;

import com.colregs.GuidanceController;
import com.colregs.MotionPlanner;
import com.colregs.Ship;
import com.colregs.utils.Vector2;

public interface IAvoidanceStrategy {

    // 传统的 PID 航点计算 (用于返航或简单导航)
    Vector2 calculateTacticalWaypoint(Ship ownShip, Ship targetShip, GuidanceController context);

    boolean isManeuverCompleted(Ship ownShip, Ship targetShip, GuidanceController context);
    
    String getStrategyName();

    MotionPlanner.PlannerConstraint getPlannerConstraint(Ship ownShip, Ship targetShip, GuidanceController context);

    double calculateCost(double sampledCourse, Ship ownShip, Vector2 waypoint, GuidanceController controller);

    // ================== [新增] 强化学习 (RL) 支持接口 ==================
    
    /**
     * 判断当前阶段是否应该将控制权移交给 RL (PPO) 算法。
     * 通常在 "AVOIDING" (避让) 阶段为 true，在 "RETURNING" (返航) 阶段为 false。
     */
    boolean shouldUseRLControl();

    /**
     * 获取 RL 算法的“目标避碰点”。
     * 这个点将作为 RL 观测空间的一部分 (Goal State)。
     * 不同的策略会根据 DROOLS 判断的局面计算不同的点。
     */
    Vector2 getRLGoalPoint(Ship ownShip, Ship targetShip, GuidanceController context);
    
    /**
     * 获取当前策略对应的奖励函数配置 ID。
     * 用于通知 PPO 算法当前应该最大化什么奖励 (例如: "REWARD_HEAD_ON", "REWARD_CROSSING")。
     */
    String getRewardConfigID();
}