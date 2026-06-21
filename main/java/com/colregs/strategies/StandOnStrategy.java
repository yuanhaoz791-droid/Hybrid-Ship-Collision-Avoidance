package com.colregs.strategies;

import com.colregs.GuidanceController;
import com.colregs.MotionPlanner;
import com.colregs.Ship;
import com.colregs.utils.Vector2;

public class StandOnStrategy implements IAvoidanceStrategy {

    @Override
    public Vector2 calculateTacticalWaypoint(Ship ownShip, Ship targetShip, GuidanceController context) {
        // 计算当前航向延伸线上的一个点，引导 PID 保持航向
        Vector2 currentCourseVector = new Vector2(Math.sin(Math.toRadians(ownShip.getCourse())), Math.cos(Math.toRadians(ownShip.getCourse())));
        Vector2 currentPos = ownShip.getPositionVector();
        return Vector2.add(currentPos, Vector2.multiply(currentCourseVector, 10000));
    }

    @Override
    public boolean isManeuverCompleted(Ship ownShip, Ship targetShip, GuidanceController context) {
        // 当风险完全解除时，策略结束
        return ownShip.getFuzzyRiskLevel() < 10.0;
    }

    @Override
    public String getStrategyName() {
        return "Crossing (Stand-On)";
    }
    
    @Override
    public MotionPlanner.PlannerConstraint getPlannerConstraint(Ship ownShip, Ship targetShip, GuidanceController context) {
        MotionPlanner.PlannerConstraint constraint = new MotionPlanner.PlannerConstraint();
        constraint.penalizeSmallChanges = true;
        return constraint;
    }

    @Override
    public double calculateCost(double sampledCourse, Ship ownShip, Vector2 waypoint, GuidanceController controller) {
        double courseError = Math.abs(normalizeAngle180(sampledCourse - ownShip.getCourse()));
        return (courseError / 180.0);
    }

    private double normalizeAngle180(double angle) {
        while (angle <= -180) angle += 360;
        while (angle > 180) angle -= 360;
        return angle;
    }

    // ================== [新增] 接口实现 (修复报错) ==================

    @Override
    public boolean shouldUseRLControl() {
        // 直航船的任务是"保速保向"，PID 控制器对此非常擅长且稳定。
        // 因此，对于直航策略，我们不使用 RL，而是让 PID 继续工作。
        return false; 
    }

    @Override
    public Vector2 getRLGoalPoint(Ship ownShip, Ship targetShip, GuidanceController context) {
        return null; // 不使用 RL，无需计算 RL 目标点
    }

    @Override
    public String getRewardConfigID() {
        return "REWARD_STAND_ON";
    }
}