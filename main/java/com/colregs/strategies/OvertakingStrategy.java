package com.colregs.strategies;

import com.colregs.GuidanceController;
import com.colregs.MotionPlanner;
import com.colregs.Ship;
import com.colregs.utils.Vector2;

public class OvertakingStrategy extends NavigationStrategy {

    private enum Stage { AVOIDING, RETURNING_TO_COURSE }
    private Stage currentStage = Stage.AVOIDING;
    private boolean isCompleted = false;
    private Double targetOffset = null; 

    // 2海里 = 3704米
    private static final double OVERTAKE_LINE_X = 3704.0;
    private static final double SAFE_RETURN_DIST = 7408.0;

    @Override
    public Vector2 calculateTacticalWaypoint(Ship ownShip, Ship targetShip, GuidanceController context) {
        if (currentStage == Stage.RETURNING_TO_COURSE) {
            if (super.isCloseToOriginalTrack(ownShip, 150.0, context)) {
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
        if (targetOffset == null) {
            this.targetOffset = OVERTAKE_LINE_X;
            System.out.println(">>> [OVERTAKING] Strategy Locked. Overtake Line X = " + OVERTAKE_LINE_X);
        }

        checkAndSwitchState(ownShip, targetShip);

        // [修改] 缩短前视距离到 2000m。
        // 在起始点 X=200, Y=0 时，目标是 X=3704, Y=2000。
        // 这会产生一个约 60度的向右引导角，迫使本船立即大幅右转。
        return new Vector2(OVERTAKE_LINE_X, ownShip.getY() + 2000.0);
    }

    private void checkAndSwitchState(Ship ownShip, Ship targetShip) {
        if (currentStage == Stage.AVOIDING) {
            double distancePassed = ownShip.getY() - targetShip.getY();
            if (distancePassed > SAFE_RETURN_DIST) {
                System.out.println(">>> [STRATEGY SWITCH] Overtake Complete. Switching to PID Return.");
                currentStage = Stage.RETURNING_TO_COURSE;
            }
        }
    }

    @Override
    public String getRewardConfigID() { return "REWARD_OVERTAKING"; }
    @Override
    public String getStrategyName() { return "PPO_Overtaking (" + currentStage.name() + ")"; }
    @Override
    public boolean isManeuverCompleted(Ship ownShip, Ship targetShip, GuidanceController context) { return isCompleted; }

    @Override
    public MotionPlanner.PlannerConstraint getPlannerConstraint(Ship ownShip, Ship targetShip, GuidanceController context) {
        MotionPlanner.PlannerConstraint constraint = new MotionPlanner.PlannerConstraint();
        if (currentStage == Stage.AVOIDING) {
            constraint.preferStarboardTurns = true;
            constraint.preferredSafeDistance = OVERTAKE_LINE_X;
        } else {
            constraint.preferStarboardTurns = false;
        }
        return constraint;
    }
}