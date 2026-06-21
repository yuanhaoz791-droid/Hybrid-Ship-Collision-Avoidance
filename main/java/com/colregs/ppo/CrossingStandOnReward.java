package com.colregs.ppo;

import com.colregs.Ship;
import com.colregs.utils.Vector2;

public class CrossingStandOnReward implements IScenarioReward {

    private double prevDistance = -1.0;
    private double prevRudder = 0.0; 

    @Override
    public double calculateRuleReward(Ship ownShip, Ship targetShip, Vector2 goalPoint) {
        double reward = 0.0;
        
        Vector2 ownPos = ownShip.getPositionVector();
        double currentDist = Vector2.abs(Vector2.subtract(ownPos, goalPoint));
        
        // 归一化舵角
        double currentRudderNormal = ownShip.getRudderAngle() / 35.0; 
        double prevRudderNormal = prevRudder / 35.0;

        // 初始化距离
        if (prevDistance < 0) prevDistance = currentDist;

        // --- 1. 距离势能 (基础驱动) ---
        double distDelta = prevDistance - currentDist;
        reward += 2.0 * distDelta;
        prevDistance = currentDist;

        // --- 2. [新增] 强力鼓励向左 (Westward Bonus) ---
        // 只要船在往左跑 (Velocity X < -0.5 m/s)，就给奖励。
        // 这会鼓励船"先往左，再往北"，符合你的要求。
        double velX = ownShip.getVelocityVector().x;
        if (velX < -0.5) {
            // 速度越往左，奖励越高，最高 0.5
            reward += Math.min(0.5, Math.abs(velX) * 0.1);
        }

        // --- 3. 航向引导 ---
        double dx = goalPoint.x - ownShip.getX();
        double dy = goalPoint.y - ownShip.getY();
        double targetHeadingRad = Math.atan2(dx, dy);
        double ownHeadingRad = Math.toRadians(ownShip.getCourse());
        
        // 对准奖励
        double headingAlignment = Math.cos(targetHeadingRad - ownHeadingRad);
        reward += 0.3 * headingAlignment; // 稍微降低权重，避免为了微调航向而频繁打舵

        // --- 4. 允许回正逻辑 (防止转圈) ---
        double rot = ownShip.getRateOfTurn();
        if (rot > 0.5) { 
            // 正在产生向右的转动惯量 -> 罚
            reward -= 1.0; 
        }

        // --- 5. [核心修正] 严厉的平滑性惩罚 (Anti-Jitter) ---
        // 惩罚舵角变化率：大幅提高系数到 0.5
        // 这意味着：如果这一帧改了舵角，你得确保这个改变非常值，否则就别动。
        double rudderChange = Math.abs(currentRudderNormal - prevRudderNormal);
        if (rudderChange > 0.01) {
            reward -= 0.5 * rudderChange; 
        }

        prevRudder = ownShip.getRudderAngle();

        // --- 6. 严禁右舵 (除回正外) ---
        // 如果舵角向右打，并且没有明显的回正需求(ROT不为负)，那就是在乱搞
        if (ownShip.getRudderAngle() > 1.0 && rot > 0.0) {
            reward -= 1.0;
        }
        
        // --- 7. 生存消耗 ---
        reward -= 0.005;

        return reward;
    }
}