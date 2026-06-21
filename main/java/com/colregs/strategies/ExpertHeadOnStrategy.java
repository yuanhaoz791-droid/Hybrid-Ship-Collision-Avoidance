// 文件位置: src/main/java/com/colregs/strategies/ExpertHeadOnStrategy.java (稳定版)
package com.colregs.strategies;

import com.colregs.GuidanceController;
import com.colregs.MotionPlanner;
import com.colregs.Ship;
import com.colregs.utils.Vector2;

public class ExpertHeadOnStrategy extends NavigationStrategy {

    private enum Stage { AVOIDING, RETURNING_TO_COURSE }
    private Stage currentStage = Stage.AVOIDING;
    private static final double SAFE_PASSING_DISTANCE = 1852.0 * 1.5;
    private boolean isCompleted = false;

    // [核心新增] 为专家策略也添加稳定的检查点逻辑
    private Vector2 fixedAvoidanceCheckpoint = null;

    @Override
    public Vector2 calculateTacticalWaypoint(Ship ownShip, Ship targetShip, GuidanceController context) {
        
        if (this.fixedAvoidanceCheckpoint == null) {
            initializeCheckpoint(ownShip, targetShip, context);
        }

        if (currentStage == Stage.AVOIDING && hasPassedAvoidanceCheckpoint(ownShip, context)) {
            System.out.printf(">>> [EXPERT STRATEGY] (%s): Passed avoidance checkpoint. Returning to course.\n", ownShip.getId());
            currentStage = Stage.RETURNING_TO_COURSE;
        }
        
        if (currentStage == Stage.RETURNING_TO_COURSE) {
            if (super.isCloseToOriginalTrack(ownShip, 100.0, context)) {
                isCompleted = true;
            }
            return super.calculateCourseLineInterceptWaypoint(ownShip, context);
        } else {
            Vector2 trackStart = context.getOriginalTrackStart();
            Vector2 trackDir = context.getOriginalTrackDirection();
            Vector2 starboardDir = new Vector2(trackDir.y, -trackDir.x);
            Vector2 offsetTrackAnchor = Vector2.add(trackStart, Vector2.multiply(starboardDir, SAFE_PASSING_DISTANCE));
            
            return calculateInterceptWaypointForTrack(ownShip, offsetTrackAnchor, trackDir);
        }
    }
    
    private void initializeCheckpoint(Ship ownShip, Ship targetShip, GuidanceController context) {
        Vector2 trackDir = context.getOriginalTrackDirection();
        Vector2 starboardDir = new Vector2(trackDir.y, -trackDir.x);
        Vector2 offsetTrackAnchor = Vector2.add(context.getOriginalTrackStart(), Vector2.multiply(starboardDir, SAFE_PASSING_DISTANCE));
        this.fixedAvoidanceCheckpoint = findProjectionOnLine(targetShip.getPositionVector(), offsetTrackAnchor, trackDir);
        System.out.printf(">>> [EXPERT STRATEGY] (%s): Checkpoint Locked at: (%.1f, %.1f)\n", ownShip.getId(), this.fixedAvoidanceCheckpoint.x, this.fixedAvoidanceCheckpoint.y);
    }

    private boolean hasPassedAvoidanceCheckpoint(Ship ownShip, GuidanceController context) {
        if (this.fixedAvoidanceCheckpoint == null) return false;
        Vector2 trackDir = context.getOriginalTrackDirection();
        double checkpointProgress = Vector2.dot(this.fixedAvoidanceCheckpoint, trackDir);
        double ownShipProgress = Vector2.dot(ownShip.getPositionVector(), trackDir);
        return ownShipProgress > checkpointProgress && ownShip.getFuzzyRiskLevel() < 15.0;
    }

    private Vector2 calculateInterceptWaypointForTrack(Ship ownShip, Vector2 trackAnchorPoint, Vector2 trackDirection) {
        Vector2 shipToTrackVector = Vector2.subtract(ownShip.getPositionVector(), trackAnchorPoint);
        double projectionLength = Vector2.dot(shipToTrackVector, trackDirection);
        Vector2 projectionPoint = Vector2.add(trackAnchorPoint, Vector2.multiply(trackDirection, projectionLength));
        double crossTrackError = Vector2.abs(Vector2.subtract(ownShip.getPositionVector(), projectionPoint));
        double lookAheadDistance = Math.max(crossTrackError * 1.0, 2000.0);
        return Vector2.add(projectionPoint, Vector2.multiply(trackDirection, lookAheadDistance));
    }

    @Override
    public boolean isManeuverCompleted(Ship ownShip, Ship targetShip, GuidanceController context) {
        return isCompleted;
    }

    @Override
    public String getStrategyName() {
        return "ExpertHeadOn (" + currentStage.name() + ")";
    }

    @Override
    public MotionPlanner.PlannerConstraint getPlannerConstraint(Ship ownShip, Ship targetShip, GuidanceController context) {
        MotionPlanner.PlannerConstraint constraint = new MotionPlanner.PlannerConstraint();
        constraint.preferStarboardTurns = true;
        constraint.preferredSafeDistance = SAFE_PASSING_DISTANCE * 1.2;
        constraint.penalizeSmallChanges = true;
        return constraint;
    }
}