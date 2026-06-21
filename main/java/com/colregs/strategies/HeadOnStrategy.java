package com.colregs.strategies;

import com.colregs.GuidanceController;
import com.colregs.MotionPlanner;
import com.colregs.Ship;
import com.colregs.utils.Vector2;

public class HeadOnStrategy extends NavigationStrategy {

    private enum Stage { AVOIDING, RETURNING_TO_COURSE }
    private Stage currentStage = Stage.AVOIDING;
    private boolean isCompleted = false;

    // 2.5 海里 = 4630m
    private static final double TARGET_OFFSET_DIST = 4630.0;

    @Override
    public Vector2 calculateTacticalWaypoint(Ship ownShip, Ship targetShip, GuidanceController context) {
        if (currentStage == Stage.RETURNING_TO_COURSE) {
            if (super.isCloseToOriginalTrack(ownShip, 100.0, context)) {
                isCompleted = true;
            }
            return super.calculateCourseLineInterceptWaypoint(ownShip, context);
        }
        return null;
    }

    @Override
    public boolean shouldUseRLControl() {
        return currentStage == Stage.AVOIDING;
    }

    @Override
    public Vector2 getRLGoalPoint(Ship ownShip, Ship targetShip, GuidanceController context) {
        
        // 检查状态切换
        checkAndSwitchState(ownShip, targetShip);

        Vector2 trackStart = context.getOriginalTrackStart();
        Vector2 trackDir = context.getOriginalTrackDirection();
        Vector2 starboardDir = new Vector2(trackDir.y, -trackDir.x);
        Vector2 offsetTrackAnchor = Vector2.add(trackStart, Vector2.multiply(starboardDir, TARGET_OFFSET_DIST));
        Vector2 projection = super.findProjectionOnLine(ownShip.getPositionVector(), offsetTrackAnchor, trackDir);
        return Vector2.add(projection, Vector2.multiply(trackDir, 4000.0));
    }

    private void checkAndSwitchState(Ship ownShip, Ship targetShip) {
        if (currentStage == Stage.AVOIDING) {
            
            // [核心修改] 纯 Y 轴判断，忽略船头朝向
            // 逻辑：本船 Y 坐标 > 目标船 Y 坐标 + 安全余量 (800米)
            // 只有物理位置真的“超过”了，才允许返航。
            
            // 前置条件：必须曾经接近过 (防止仿真刚开始时距离很远被误判)
            // 对遇场景中，两者相向而行，距离会先减小。
            // 我们加一个简单的距离保护：只有距离小于 10000米 后才开始检测 Y 轴超越。
            boolean isInEncounterZone = ownShip.getDistanceToTarget() < 12000.0; 
            
            if (isInEncounterZone) {
                boolean passedByY = ownShip.getY() > (targetShip.getY() + 200.0);

                if (passedByY) {
                    System.out.println(">>> [STRATEGY SWITCH] Target passed by Y-Axis check. FORCING PID RETURN.");
                    currentStage = Stage.RETURNING_TO_COURSE;
                }
            }
        }
    }

    @Override
    public String getRewardConfigID() { return "REWARD_HEAD_ON"; }

    @Override
    public MotionPlanner.PlannerConstraint getPlannerConstraint(Ship ownShip, Ship targetShip, GuidanceController context) {
        MotionPlanner.PlannerConstraint constraint = new MotionPlanner.PlannerConstraint();
        if (currentStage == Stage.RETURNING_TO_COURSE) {
            constraint.preferStarboardTurns = false; 
            constraint.penalizeSmallChanges = false; 
        } else {
            constraint.preferStarboardTurns = true;
            constraint.preferredSafeDistance = TARGET_OFFSET_DIST;
            constraint.penalizeSmallChanges = true;
        }
        return constraint;
    }

    @Override
    public boolean isManeuverCompleted(Ship ownShip, Ship targetShip, GuidanceController context) {
        return isCompleted;
    }

    @Override
    public String getStrategyName() {
        return "PPO_HeadOn (" + currentStage.name() + ")";
    }
}