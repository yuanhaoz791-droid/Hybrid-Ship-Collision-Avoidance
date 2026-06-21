package com.colregs.strategies;

import com.colregs.GuidanceController;
import com.colregs.Ship;
import com.colregs.utils.Vector2;

public class CrossingGiveWayStrategy extends NavigationStrategy {

    private enum Stage { AVOIDING, RETURNING_TO_COURSE }
    private Stage currentStage = Stage.AVOIDING;
    private boolean isCompleted = false;
    private Double targetOffset = null; 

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
        
        // [核心修正 1] 计算避让目标线 X 坐标
        if (targetOffset == null) {
            Vector2 targetPos = targetShip.getPositionVector();
            
            // 计算目标船的反向航向向量 (即船尾方向)
            double tCourseRad = Math.toRadians(targetShip.getCourse()); // 270度 -> (-1, 0)
            Vector2 headVec = new Vector2(Math.sin(tCourseRad), Math.cos(tCourseRad));
            Vector2 sternVec = Vector2.negate(headVec); // 指向船尾方向 (1, 0)
            
            // 计算目标船位置后方 500米 的点
            // 局面判定成功瞬间，锁定该 X 坐标作为避让线
            Vector2 aimPoint = Vector2.add(targetPos, Vector2.multiply(sternVec, 500.0));
            
            this.targetOffset = aimPoint.x;
            
            System.out.println(">>> [CROSSING] Strategy Locked. Target X=" + targetPos.x + 
                               ", Avoidance Line X=" + String.format("%.2f", targetOffset) + " (500m behind)");
        }

        checkAndSwitchState(ownShip, targetShip);

        // 目标点设为：X=计算出的偏移量, Y=本船前方2000米 (引导船只平行向前)
        return new Vector2(targetOffset, ownShip.getY() + 2000.0);
    }

    private void checkAndSwitchState(Ship ownShip, Ship targetShip) {
        if (currentStage == Stage.AVOIDING) {
            
            // [核心修正 2] 切换逻辑修正
            // 严格遵守：只要本船越过目标船航线就返航
            // 移除原本的 hasMovedRight (X > 4000) 限制，这导致了不必要的右偏
            
            // 判定是否越过目标船航线 (增加 100m 缓冲)
            boolean passedTargetTrack = ownShip.getY() > (targetShip.getY() + 100.0);

            if (passedTargetTrack) {
                System.out.println(">>> [STRATEGY SWITCH] Crossed Target Track. Switching to PID (Returning).");
                currentStage = Stage.RETURNING_TO_COURSE;
            }
        }
    }

    @Override
    public String getRewardConfigID() { return "REWARD_CROSSING_GIVEWAY"; }
    @Override
    public String getStrategyName() { return "PPO_Crossing (" + currentStage.name() + ")"; }
    @Override
    public boolean isManeuverCompleted(Ship ownShip, Ship targetShip, GuidanceController context) { return isCompleted; }
    public double getTargetOffset() { return targetOffset != null ? targetOffset : 0.0; }
}