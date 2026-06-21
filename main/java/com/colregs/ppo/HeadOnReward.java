package com.colregs.ppo;

import com.colregs.Ship;
import com.colregs.utils.Vector2;

public class HeadOnReward implements IScenarioReward {

    // 漏斗宽度：控制船只向目标航道收敛的“宽容度”
    // 设为 2500m，这意味着如果船在目标线 2500m 范围内，都能获得不错的奖励，引导其平滑入轨
    private static final double FUNNEL_WIDTH = 2500.0;

    @Override
    public double calculateRuleReward(Ship ownShip, Ship targetShip, Vector2 goalPoint) {
        double reward = 0.0;

        // --- 1. 基础时间惩罚 ---
        // 鼓励尽快完成任务
        reward -= 0.01;

        // 获取状态
        double currentX = ownShip.getX();
        double speedMps = ownShip.getSpeed() * 0.514444;
        double course = ownShip.getCourse();
        double rot = ownShip.getRateOfTurn();
        double rudder = ownShip.getRudderAngle();
        double courseRad = Math.toRadians(course);

        // 分解速度向量
        double velocityY = speedMps * Math.cos(courseRad); // 向北速度 (主航向)
        // double velocityX = speedMps * Math.sin(courseRad); // 向东速度

        // --- 2. 目标航道引导 (Gaussian Funnel) ---
        // HeadOnStrategy 已经计算了 goalPoint，其 X 坐标约为 4630.0 (原航线右侧 2.5海里)
        // 我们利用这个 goalPoint.x 建立一个势能场，吸引船只过去。
        double targetX = goalPoint.x;
        double xError = targetX - currentX;

        // 高斯奖励函数：当 currentX 接近 targetX 时，奖励最大
        double funnelReward = 2.0 * Math.exp(-(xError * xError) / (2 * FUNNEL_WIDTH * FUNNEL_WIDTH));
        reward += funnelReward;

        // --- 3. 纵向进速奖励 (主要任务) ---
        // 无论是在避让还是赶路，船的主要目的是向北航行
        reward += 0.4 * velocityY;

        // --- 4. COLREGs 规则 14: 对遇局面 (Head-on) ---
        // 必须各自向右转向 (Alter course to starboard)，也就是从左舷互过 (Pass port-to-port)。
        // 这意味着本船绝对不能去原航线的左侧 (X < 0)。
        
        // 如果跑到左边去了 (X < -200)，给予重罚
        if (currentX < -200.0) {
            reward -= 3.0;
        }

        // --- 5. 航向引导 (Heading Guidance) ---
        // 计算从当前位置指向 goalPoint 的理想航向
        double dx = goalPoint.x - ownShip.getX();
        double dy = goalPoint.y - ownShip.getY();
        double desiredCourseRad = Math.atan2(dx, dy);
        double desiredCourseDeg = Math.toDegrees(desiredCourseRad);
        
        // 限制最大期望航向，防止掉头
        // 在 HeadOn 中，不需要像 Crossing 那样大幅度转向，通常 30-45 度足够
        if (desiredCourseDeg > 60.0) desiredCourseDeg = 60.0;
        if (desiredCourseDeg < -10.0) desiredCourseDeg = -10.0; // 允许微调回正，但不许大幅左转

        double courseDiff = normalizeAngle180(course - desiredCourseDeg);
        
        // 奖励航向对齐 (sigma = 20度)
        reward += 2.0 * Math.exp(-(courseDiff * courseDiff) / (2 * 20.0 * 20.0));

        // --- 6. 操纵稳定性 ---
        // 惩罚急舵和过大的转首率，保持航行平滑
        reward -= 2.0 * Math.abs(rot);
        reward -= 0.2 * Math.abs(rudder);

        // --- 7. 熔断与边界限制 ---
        // 绝对禁止大幅度左转 (规则禁止)
        if (normalizeAngle180(course) < -20.0) {
            reward -= 1.0;
        }
        // 禁止掉头或横向漂移过度
        if (Math.abs(course) > 90.0) {
            reward -= 5.0;
        }

        return reward;
    }

    // 辅助方法：将角度归一化到 [-180, 180]
    private double normalizeAngle180(double angle) {
        while (angle <= -180) angle += 360;
        while (angle > 180) angle -= 360;
        return angle;
    }
}