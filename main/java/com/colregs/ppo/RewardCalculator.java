package com.colregs.ppo;

import com.colregs.Ship;
import com.colregs.utils.Vector2;

public class RewardCalculator {

    private static final double COLLISION_PENALTY = -2000.0;
    private static final double REACH_GOAL_REWARD = 1000.0; 
    private static final double COLLISION_DISTANCE = 200.0;
    
    private static double prevDistToGoal = -1.0;

    public static double calculateStepReward(Ship ownShip, Ship targetShip, Vector2 goalPoint, String configID, double targetCourse) {
        
        // 1. 碰撞判定
        if (ownShip.getDistanceToTarget() < COLLISION_DISTANCE) {
            reset(); 
            return COLLISION_PENALTY;
        }

        double currentDistToGoal = Vector2.abs(Vector2.subtract(ownShip.getPositionVector(), goalPoint));
        double reward = 0.0;

        // 2. 势能增量奖励
        if (prevDistToGoal > 0) {
            double deltaDist = prevDistToGoal - currentDistToGoal;
            reward += 0.005 * deltaDist; 
        }
        prevDistToGoal = currentDistToGoal;

        // 3. 到达判定
        if (currentDistToGoal < 500.0) {
            reset();
            return REACH_GOAL_REWARD;
        }

        // 4. 调用场景规则奖励 [修改: 传入 goalPoint]
        IScenarioReward scenarioCalculator = RewardStrategyFactory.getCalculator(configID);
        if (scenarioCalculator != null) {
            reward += scenarioCalculator.calculateRuleReward(ownShip, targetShip, goalPoint);
        }

        return reward;
    }

    public static void reset() {
        prevDistToGoal = -1.0;
    }
}