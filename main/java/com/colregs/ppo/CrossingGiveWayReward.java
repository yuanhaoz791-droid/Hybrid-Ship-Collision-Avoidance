package com.colregs.ppo;

import com.colregs.Ship;
import com.colregs.utils.Vector2;

public class CrossingGiveWayReward implements IScenarioReward {

    // 漏斗宽度
    private static final double FUNNEL_WIDTH = 2500.0;

    @Override
    public double calculateRuleReward(Ship ownShip, Ship targetShip, Vector2 goalPoint) {
        double reward = 0.0;
        
        // 1. 基础生存压力
        reward -= 0.01;

        double currentX = ownShip.getX();
        double speedMps = ownShip.getSpeed() * 0.514444;
        double course = ownShip.getCourse(); 
        double rot = ownShip.getRateOfTurn();
        double rudder = ownShip.getRudderAngle();
        double courseRad = Math.toRadians(course);
        
        double velocityY = speedMps * Math.cos(courseRad); 
        // double velocityX = speedMps * Math.sin(courseRad); // 暂时移除，防止乱跑
        
        // [核心修正] 使用传入的 goalPoint.x 作为目标线，而不是硬编码的 8000.0
        // 这确保了奖励函数与 Strategy 的逻辑完全对齐
        double targetX = goalPoint.x; 
        double xError = targetX - currentX; 

        // --- 2. 绝对禁止左侧通行 (根据具体场景，如果是 Crossing Giveway，目标从右来，禁止向左抢船头) ---
        // 这里的阈值可以保留或适当放宽
        if (currentX < -500.0) {
            reward -= 2.0; 
        }

        // --- 3. 速度奖励权重重平衡 ---
        // 只奖励向北的速度，因为横向位移由漏斗势场(Funnel)来驱动
        // 移除 velocityX 的奖励，因为它会导致船无脑向右漂移
        reward += 0.4 * velocityY;

        // --- 4. 漏斗奖励 (Gaussian Funnel) ---
        // 引导船只向 targetX 收敛
        double funnelReward = 2.0 * Math.exp(-(xError * xError) / (2 * FUNNEL_WIDTH * FUNNEL_WIDTH));
        reward += funnelReward;

        // --- 5. 向量场航向引导 ---
        // 计算指向 (targetX, far_north) 的期望航向
        // 这里的逻辑可以简化：如果我们在左边，就往右偏一点；如果在右边，就往左偏一点；如果在中间，就0度。
        double desiredCourse;
        double angleScale = 0.01; // 比例系数
        double approachAngle = Math.min(45.0, Math.max(-45.0, xError * angleScale));
        
        // 如果误差很大，期望航向就是偏转角；如果误差小，期望航向趋近于0
        desiredCourse = approachAngle;

        double courseDiff = normalizeAngle180(course - desiredCourse);
        reward += 2.5 * Math.exp(-(courseDiff * courseDiff) / (2 * 20.0 * 20.0));

        // --- 6. 操纵阻尼 ---
        reward -= 2.0 * Math.abs(rot);       
        reward -= 0.3 * Math.abs(rudder);    

        // --- 7. 航向封顶 ---
        if (course > 80.0) {
            reward -= 3.0;
        }

        // --- 8. 熔断机制 ---
        double normalizedCourse = normalizeAngle180(course);
        if (normalizedCourse < -10) reward -= 2.0; // 稍作放宽，防止偶尔向左修正时惩罚过大
        if (Math.abs(normalizedCourse) > 90) reward -= 5.0;

        return reward;
    }

    private double normalizeAngle180(double angle) {
        while (angle <= -180) angle += 360;
        while (angle > 180) angle -= 360;
        return angle;
    }
}