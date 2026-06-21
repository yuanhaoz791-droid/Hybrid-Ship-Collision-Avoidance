package com.colregs.urgent;

import com.colregs.GuidanceController;
import com.colregs.MotionPlanner;
import com.colregs.Ship;
import com.colregs.strategies.NavigationStrategy;
import com.colregs.utils.Vector2;

public class UrgentStandOnHandler extends NavigationStrategy {

    private enum Stage {
        AVOIDING_PPO,   // 10节，PPO控制
        RETURNING_PID   // 15节，PID控制
    }
    
    private Stage currentStage = Stage.AVOIDING_PPO;
    private boolean isCompleted = false;
    private Vector2 rlGoalPoint = null;

    // 速度配置
    private static final double SPEED_SLOW = 10.0;
    private static final double SPEED_NORMAL = 15.0;

    @Override
    public Vector2 calculateTacticalWaypoint(Ship ownShip, Ship targetShip, GuidanceController context) {
        // PID 返航阶段
        if (currentStage == Stage.RETURNING_PID) {
            
            // 1. 立即加速回 15 节
            if (ownShip.getTargetSpeed() < SPEED_NORMAL) {
                ownShip.setTargetSpeed(SPEED_NORMAL);
            }

            // 2. 判定是否回到原航线，结束策略
            if (super.isCloseToOriginalTrack(ownShip, 150.0, context)) {
                isCompleted = true;
            }
            return super.calculateCourseLineInterceptWaypoint(ownShip, context);
        }
        return null;
    }

    @Override
    public boolean shouldUseRLControl() {
        return currentStage == Stage.AVOIDING_PPO;
    }

    @Override
    public Vector2 getRLGoalPoint(Ship ownShip, Ship targetShip, GuidanceController context) {
        
        if (rlGoalPoint == null) {
            initializeGeometry(targetShip);
        }

        // PPO 阶段：强制减速到 10 节
        if (ownShip.getTargetSpeed() > SPEED_SLOW) {
            ownShip.setTargetSpeed(SPEED_SLOW);
        }

        checkStageTransition(ownShip, targetShip);
        return rlGoalPoint;
    }

    private void initializeGeometry(Ship targetShip) {
        Vector2 targetPos = targetShip.getPositionVector();
        Vector2 targetVel = targetShip.getVelocityVector();
        Vector2 targetDir = Vector2.normalize(targetVel);
        
        // 目标点：目标船尾后 1.5 海里
        double distanceBehind = 1.5 * 1852.0;
        Vector2 sternDir = Vector2.negate(targetDir);
        this.rlGoalPoint = Vector2.add(targetPos, Vector2.multiply(sternDir, distanceBehind));
        
        System.out.println(">>> [URGENT STAND-ON] Strategy Initialized. Speed limit: 10 kts.");
    }

    private void checkStageTransition(Ship ownShip, Ship targetShip) {
        if (currentStage == Stage.AVOIDING_PPO) {
            
            // [核心修正]：几何穿越判定
            // 目标船大致在 Y=0 附近运动，本船从南往北。
            // 只要本船的 Y 坐标超过了目标船的 Y 坐标 (加上一点缓冲，比如50米)，
            // 就意味着我们已经成功"绕过"了目标船的航线。
            
            // 这里的判定非常干脆：越过线，立刻切换 PID。
            if (ownShip.getY() > targetShip.getY() + 50.0) {
                System.out.println(">>> [URGENT STAND-ON] Crossed Target Track (Geometry). IMMEDIATE SWITCH to PID.");
                currentStage = Stage.RETURNING_PID;
            }
        }
    }

    @Override
    public String getRewardConfigID() { return "REWARD_URGENT_STANDON"; }
    @Override
    public String getStrategyName() { return "PPO_Urgent_StandOn (" + currentStage.name() + ")"; }
    @Override
    public boolean isManeuverCompleted(Ship ownShip, Ship targetShip, GuidanceController context) { return isCompleted; }
    
    @Override
    public MotionPlanner.PlannerConstraint getPlannerConstraint(Ship ownShip, Ship targetShip, GuidanceController context) {
        MotionPlanner.PlannerConstraint constraint = new MotionPlanner.PlannerConstraint();
        constraint.penalizeSmallChanges = false;
        return constraint;
    }
}