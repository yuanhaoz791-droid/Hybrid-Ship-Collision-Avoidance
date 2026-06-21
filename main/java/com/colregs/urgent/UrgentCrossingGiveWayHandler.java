// 文件位置: src/main/java/com/colregs/urgent/UrgentCrossingGiveWayHandler.java (避碰点调整版)
package com.colregs.urgent;

import com.colregs.GuidanceController;
import com.colregs.MotionPlanner;
import com.colregs.Ship;
import com.colregs.strategies.NavigationStrategy;
import com.colregs.utils.Vector2;

public class UrgentCrossingGiveWayHandler extends NavigationStrategy {

    private enum Stage {
        FOLLOWING_ARC,
        HEADING_TO_AVOIDANCE_POINT,
        STABILIZING_ON_PATH,
        RETURNING_TO_COURSE
    }
    private Stage currentStage = Stage.FOLLOWING_ARC;
    private boolean isCompleted = false;

    private Vector2 fixedAvoidancePoint = null;
    private Vector2 interceptionTrackDirection = null;
    private Vector2 targetTrackPoint = null;
    private Vector2 targetTrackDirection = null;
    private double initialSideOfTargetTrack = 0;
    
    private Vector2 arcCenter;
    private double turningRadius;

    @Override
    public Vector2 calculateTacticalWaypoint(Ship ownShip, Ship targetShip, GuidanceController context) {
        
        if (arcCenter == null) {
            initializeManeuverGeometry(ownShip, targetShip, context);
        }

        updateStage(ownShip);

        switch (currentStage) {
            case FOLLOWING_ARC:
                return calculateLookAheadPointOnArc(ownShip);
            case HEADING_TO_AVOIDANCE_POINT:
                return this.fixedAvoidancePoint;
            case STABILIZING_ON_PATH:
                return calculateInterceptWaypointForTrack(ownShip, this.fixedAvoidancePoint, this.interceptionTrackDirection);
            case RETURNING_TO_COURSE:
                if (super.isCloseToOriginalTrack(ownShip, 150.0, context)) {
                    this.isCompleted = true;
                }
                return super.calculateCourseLineInterceptWaypoint(ownShip, context);
        }
        return null;
    }

    private void updateStage(Ship ownShip) {
        if (currentStage == Stage.FOLLOWING_ARC) {
            double currentCourse = ownShip.getCourse();
            if (currentCourse > 88 && currentCourse < 92) {
                 System.out.println("\n>>> STAGE TRANSITION: Course reached 90 degrees. Heading to fixed avoidance point. <<<\n");
                 currentStage = Stage.HEADING_TO_AVOIDANCE_POINT;
            }
        }
        
        if (currentStage == Stage.HEADING_TO_AVOIDANCE_POINT) {
            double distanceToPoint = Vector2.abs(Vector2.subtract(ownShip.getPositionVector(), this.fixedAvoidancePoint));
            if (distanceToPoint < 500) {
                System.out.println("\n>>> STAGE TRANSITION: Reached vicinity of avoidance point. Stabilizing on perpendicular track. <<<\n");
                currentStage = Stage.STABILIZING_ON_PATH;
            }
        }

        if (currentStage == Stage.STABILIZING_ON_PATH) {
            if (hasCrossedTargetTrack(ownShip)) {
                System.out.println("\n>>> STAGE TRANSITION: Crossed target track. Now returning to course. <<<\n");
                currentStage = Stage.RETURNING_TO_COURSE;
            }
        }
    }

    /**
     * 在策略首次启动时，计算并存储所有需要的固定几何信息。
     */
    private void initializeManeuverGeometry(Ship ownShip, Ship targetShip, GuidanceController context) {
        System.out.println("\n==========================================================");
        System.out.println("   URGENT STRATEGY: Initializing Maneuver (Target Stern Point)");
        
        this.turningRadius = 1000.0;
        Vector2 ownPos = ownShip.getPositionVector();
        this.arcCenter = new Vector2(ownPos.x - this.turningRadius, ownPos.y);
        System.out.printf("  - C-Shape Arc Center set at: (%.1f, %.1f) with Radius: %.1f m\n", this.arcCenter.x, this.arcCenter.y, this.turningRadius);

        Vector2 targetPos = targetShip.getPositionVector();
        Vector2 targetVelNorm = Vector2.normalize(targetShip.getVelocityVector());
        
        // [核心调整] 严格按照您的新指令：避碰点就是目标船在决策瞬间的位置
        this.fixedAvoidancePoint = targetPos;
        
        this.interceptionTrackDirection = context.getOriginalTrackDirection();
        System.out.printf("  - Fixed Avoidance Point set at Target's Initial Position: (%.1f, %.1f)\n", this.fixedAvoidancePoint.x, this.fixedAvoidancePoint.y);

        this.targetTrackPoint = targetShip.getPositionVector();
        this.targetTrackDirection = targetVelNorm;
        this.initialSideOfTargetTrack = getSideOfLine(this.targetTrackPoint, this.targetTrackDirection, ownShip.getPositionVector());
        System.out.println("==========================================================\n");
    }
    
    // ... (所有辅助函数保持不变) ...
    private Vector2 calculateLookAheadPointOnArc(Ship ownShip) { Vector2 ownPos = ownShip.getPositionVector(); Vector2 vectorFromCenter = Vector2.subtract(ownPos, this.arcCenter); Vector2 projectionOnArc = Vector2.add(this.arcCenter, Vector2.multiply(Vector2.normalize(vectorFromCenter), this.turningRadius)); Vector2 radiusVector = Vector2.normalize(Vector2.subtract(projectionOnArc, this.arcCenter)); Vector2 tangentVector = new Vector2(-radiusVector.y, radiusVector.x); double lookAheadDistance = 500.0; return Vector2.add(projectionOnArc, Vector2.multiply(tangentVector, lookAheadDistance)); }
    private Vector2 calculateInterceptWaypointForTrack(Ship ownShip, Vector2 trackAnchorPoint, Vector2 trackDirection) { Vector2 p = Vector2.subtract(ownShip.getPositionVector(), trackAnchorPoint); double projLen = Vector2.dot(p, trackDirection); Vector2 projPoint = Vector2.add(trackAnchorPoint, Vector2.multiply(trackDirection, projLen)); double cte = Vector2.abs(Vector2.subtract(ownShip.getPositionVector(), projPoint)); double lookAhead = Math.max(cte * 0.75, 1500.0); return Vector2.add(projPoint, Vector2.multiply(trackDirection, lookAhead)); }
    private boolean hasCrossedTargetTrack(Ship ownShip) { if(this.targetTrackPoint == null) return false; return (getSideOfLine(this.targetTrackPoint, this.targetTrackDirection, ownShip.getPositionVector()) * this.initialSideOfTargetTrack) < 0; }
    private double getSideOfLine(Vector2 linePoint, Vector2 lineDir, Vector2 point) { return Vector2.det(lineDir, Vector2.subtract(point, linePoint)); }

    @Override
    public boolean isManeuverCompleted(Ship ownShip, Ship targetShip, GuidanceController context) { return this.isCompleted; }

    @Override
    public String getStrategyName() { return "URGENT_C_SHAPE_MANEUVER (" + currentStage.name() + ")"; }

    @Override
    public MotionPlanner.PlannerConstraint getPlannerConstraint(Ship ownShip, Ship targetShip, GuidanceController context) { return new MotionPlanner.PlannerConstraint(); }
}