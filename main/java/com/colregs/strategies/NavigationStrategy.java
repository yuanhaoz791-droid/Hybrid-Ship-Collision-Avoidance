package com.colregs.strategies;

import com.colregs.GuidanceController;
import com.colregs.MotionPlanner;
import com.colregs.Ship;
import com.colregs.utils.Vector2;

public class NavigationStrategy implements IAvoidanceStrategy {

    @Override
    public Vector2 calculateTacticalWaypoint(Ship ownShip, Ship targetShip, GuidanceController context) { return null; }
    @Override
    public boolean isManeuverCompleted(Ship ownShip, Ship targetShip, GuidanceController context) { return false; }
    @Override
    public String getStrategyName() { return "Navigation"; }
    @Override
    public MotionPlanner.PlannerConstraint getPlannerConstraint(Ship ownShip, Ship targetShip, GuidanceController context) { MotionPlanner.PlannerConstraint constraint = new MotionPlanner.PlannerConstraint(); constraint.penalizeSmallChanges = false; return constraint; }
    @Override
    public double calculateCost(double sampledCourse, Ship ownShip, Vector2 waypoint, GuidanceController controller) { if (waypoint == null) { double targetCourse = controller.getOriginalCourseDegrees(); double courseError = Math.abs(normalizeAngle180(sampledCourse - targetCourse)); return (courseError / 180.0); } double dx = waypoint.x - ownShip.getX(); double dy = waypoint.y - ownShip.getY(); double requiredAngleRad = Math.atan2(dx, dy); double requiredAngleDeg = Math.toDegrees(requiredAngleRad); double courseError = Math.abs(normalizeAngle180(sampledCourse - requiredAngleDeg)); return courseError / 180.0; }
    protected double normalizeAngle180(double angle) { while (angle <= -180) angle += 360; while (angle > 180) angle -= 360; return angle; }

    protected boolean isCloseToOriginalTrack(Ship ownShip, double threshold, GuidanceController context) { 
        Vector2 ownShipPos = ownShip.getPositionVector(); 
        Vector2 projection = findProjectionOnLine(ownShipPos, context.getOriginalTrackStart(), context.getOriginalTrackDirection()); 
        return Vector2.abs(Vector2.subtract(ownShipPos, projection)) < threshold; 
    }
    
    protected Vector2 calculateCourseLineInterceptWaypoint(Ship ownShip, GuidanceController context) { 
        Vector2 ownShipPos = ownShip.getPositionVector(); 
        Vector2 trackStart = context.getOriginalTrackStart(); 
        Vector2 trackDir = context.getOriginalTrackDirection(); 
        Vector2 projectionOnTrack = findProjectionOnLine(ownShipPos, trackStart, trackDir); 
        double crossTrackError = Vector2.abs(Vector2.subtract(ownShipPos, projectionOnTrack)); 
        double lookAheadDistance = Math.max(crossTrackError * 1.5, 2000.0); 
        return Vector2.add(projectionOnTrack, Vector2.multiply(trackDir, lookAheadDistance)); 
    }
    
    protected Vector2 calculateCourseLineInterceptWaypoint(Ship ownShip, GuidanceController context, double maxInterceptAngleDegrees) {
        return calculateCourseLineInterceptWaypoint(ownShip, context);
    }

    protected Vector2 findProjectionOnLine(Vector2 pointToProject, Vector2 linePoint, Vector2 lineDir) { 
        Vector2 vectorToProject = Vector2.subtract(pointToProject, linePoint); 
        double progress = Vector2.dot(vectorToProject, lineDir); 
        return Vector2.add(linePoint, Vector2.multiply(lineDir, progress)); 
    }

    // ================== [新增] 默认实现 ==================
    
    @Override
    public boolean shouldUseRLControl() {
        return false; // 默认导航模式下，使用 PID
    }

    @Override
    public Vector2 getRLGoalPoint(Ship ownShip, Ship targetShip, GuidanceController context) {
        return null; // 默认没有特殊的避碰目标点
    }
    
    @Override
    public String getRewardConfigID() {
        return "REWARD_NAVIGATION"; // 默认奖励配置
    }
}