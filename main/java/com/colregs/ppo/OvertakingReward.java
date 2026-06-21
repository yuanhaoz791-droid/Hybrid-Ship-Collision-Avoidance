package com.colregs.ppo;

import com.colregs.Ship;
import com.colregs.utils.Vector2;

public class OvertakingReward implements IScenarioReward {

    // 漏斗宽度
    private static final double FUNNEL_WIDTH = 2500.0;

    @Override
    public double calculateRuleReward(Ship ownShip, Ship targetShip, Vector2 goalPoint) {
        double reward = 0.0;
        
        // 1. 基础生存压力 (稍微加大一点，催促它跑完)
        reward -= 0.02;

        double currentX = ownShip.getX();
        double speedMps = ownShip.getSpeed() * 0.514444;
        double course = ownShip.getCourse(); 
        double rot = ownShip.getRateOfTurn();
        double rudder = ownShip.getRudderAngle();
        double courseRad = Math.toRadians(course);
        
        // 分解速度
        double velocityY = speedMps * Math.cos(courseRad); 
        double velocityX = speedMps * Math.sin(courseRad); 
        
        double targetX = goalPoint.x; 
        double xError = targetX - currentX; 

        // --- 2. 漏斗势场 (Position) ---
        // 只有到了位置才给分
        double funnelReward = 3.0 * Math.exp(-(xError * xError) / (2 * FUNNEL_WIDTH * FUNNEL_WIDTH));
        reward += funnelReward;

        // --- 3. 核心驱动力 (Key Change!) ---
        
        // A. 唯一的动力来源：向北跑！
        // 如果船头横过来 (90度)，Cos(90)=0，这个奖励就没了。
        // 这强迫 RL 必须保持船头大致向前，绝不敢大转弯。
        reward += 1.0 * velocityY;

        // B. 严禁掉速/倒车
        // 追越时速度不能低于 10节 (约5m/s)，否则说明方向错了或者在打转
        if (velocityY < 5.0) {
            reward -= 2.0;
        }

        // --- 4. 航向引导 (Steering) ---
        
        // 计算目标航向
        double dx = goalPoint.x - ownShip.getX();
        double dy = goalPoint.y - ownShip.getY();
        double desiredCourseRad = Math.atan2(dx, dy);
        double desiredCourseDeg = Math.toDegrees(desiredCourseRad);

        // [硬限制] 期望航向不得超过 35度。
        // 哪怕误差很大，也不能让船头转得太猛，必须慢慢切入。
        if (desiredCourseDeg > 35.0) desiredCourseDeg = 35.0;
        if (desiredCourseDeg < -10.0) desiredCourseDeg = -10.0; // 允许少量左舵修正

        // 计算航向误差
        double courseDiff = normalizeAngle180(course - desiredCourseDeg);
        
        // [修改] 奖励航向对齐
        reward += 3.0 * Math.exp(-(courseDiff * courseDiff) / (2 * 10.0 * 10.0));

        // --- 5. 防超调刹车 (Anti-Overshoot) ---
        
        // 如果到了避让线附近 (3500 ~ 4500)，任何向右的速度都要惩罚
        if (currentX >= 3500.0 && currentX <= 4500.0) {
            // "阻尼"：让船稳定下来
            reward -= 0.5 * Math.abs(velocityX);
        }

        // --- 6. 铜墙铁壁 (Walls) ---
        
        // 左墙：禁止去目标船左边
        if (currentX < 0.0) reward -= 10.0; 
        else if (currentX < 500.0) reward -= 2.0;

        // 右墙：绝对禁止超过 4200
        // 一旦超过，施加线性重罚，无论如何都要把它拉回来
        if (currentX > 4200.0) {
            double excess = currentX - 4200.0;
            reward -= 0.02 * excess; // 每超100米扣2分
        }

        // --- 7. 姿态熔断 (Circuit Breaker) ---
        
        // [关键] 只要航向超过 45度，视为任务失败级别的错误
        // 这能彻底杜绝转圈圈和向后跑
        if (Math.abs(normalizeAngle180(course)) > 45.0) {
            reward -= 5.0;
        }

        // 操纵阻尼
        reward -= 2.0 * Math.abs(rot);       
        reward -= 0.1 * Math.abs(rudder);    

        return reward;
    }

    private double normalizeAngle180(double angle) {
        while (angle <= -180) angle += 360;
        while (angle > 180) angle -= 360;
        return angle;
    }
}