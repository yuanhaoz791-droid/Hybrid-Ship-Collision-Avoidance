package com.colregs.urgent;

import com.colregs.GuidanceController;
import com.colregs.MotionPlanner;
import com.colregs.Ship;
import com.colregs.strategies.NavigationStrategy;
import com.colregs.utils.Vector2;

/**
 * [重构] 紧急对遇避碰策略。
 * 该策略采用状态机模式，在检测到对方无避让意图后接管并执行一个更果断的避碰机动。
 * 1. AVOIDING_ON_OFFSET_TRACK: 拦截一条位于本船右侧1.5海里、与原航线平行的安全航迹。
 * 2. RETURNING_TO_COURSE: 在确认目标船已安全通过后，返回原始航线。
 */
public class UrgentHeadOnHandler extends NavigationStrategy {

    private enum Stage {
        AVOIDING_ON_OFFSET_TRACK,
        RETURNING_TO_COURSE
    }
    private Stage currentStage = Stage.AVOIDING_ON_OFFSET_TRACK;
    private boolean isCompleted = false;

    // --- 几何信息，在策略启动时计算一次并锁定 ---
    private Vector2 offsetTrackAnchorPoint = null;
    private Vector2 offsetTrackDirection = null;

    @Override
    public Vector2 calculateTacticalWaypoint(Ship ownShip, Ship targetShip, GuidanceController context) {

        // 如果几何信息未初始化，则在第一个时间步进行计算和锁定
        if (offsetTrackAnchorPoint == null) {
            initializeManeuverGeometry(ownShip, context);
        }

        // 在每个时间步更新当前所处阶段
        updateStage(ownShip, targetShip);

        // 根据当前阶段计算战术航点
        switch (currentStage) {
            case AVOIDING_ON_OFFSET_TRACK:
                // 阶段一：使用激进的拦截算法追随右侧的安全偏移航迹
                return calculateAggressiveInterceptWaypoint(ownShip, this.offsetTrackAnchorPoint, this.offsetTrackDirection);

            case RETURNING_TO_COURSE:
                // 阶段二：返回原始航线
                if (super.isCloseToOriginalTrack(ownShip, 150.0, context)) {
                    this.isCompleted = true; // 标记整个策略完成
                }
                return super.calculateCourseLineInterceptWaypoint(ownShip, context);
        }
        return null;
    }

    /**
     * 状态机核心：根据条件判断是否需要切换阶段。
     */
    private void updateStage(Ship ownShip, Ship targetShip) {
        if (currentStage == Stage.AVOIDING_ON_OFFSET_TRACK) {
            // 切换条件：当目标船已经位于本船正横后方，并且风险等级显著下降时，认为已安全通过
            boolean targetIsSafelyPast = Math.abs(ownShip.getRelativeBearing()) > 115.0 && ownShip.getFuzzyRiskLevel() < 10.0;
            
            if (targetIsSafelyPast) {
                System.out.println("\n>>> URGENT HEAD-ON: STAGE TRANSITION -> RETURNING_TO_COURSE <<<\n");
                currentStage = Stage.RETURNING_TO_COURSE;
            }
        }
    }

    /**
     * 在策略首次启动时，计算并存储所有需要的固定几何信息。
     */
    private void initializeManeuverGeometry(Ship ownShip, GuidanceController context) {
        System.out.println("\n==========================================================");
        System.out.println("   URGENT HEAD-ON STRATEGY: Initializing Offset Track Maneuver");

        // 1. 确定偏移航迹的方向：与本船的“原始”航线平行
        this.offsetTrackDirection = context.getOriginalTrackDirection();
        System.out.printf("  - Offset Track Direction: (%.2f, %.2f) (Parallel to original course)\n",
            this.offsetTrackDirection.x, this.offsetTrackDirection.y);

        // 2. 确定偏移航迹的位置：在本船“当前”位置的右侧1.5海里处
        double offsetDistance = 1.5 * 1852.0;
        Vector2 ownPos = ownShip.getPositionVector();
        
        // 计算原始航向右侧90度的方向向量
        Vector2 starboardDir = new Vector2(this.offsetTrackDirection.y, -this.offsetTrackDirection.x);
        
        // 偏移航迹将通过这个点
        this.offsetTrackAnchorPoint = Vector2.add(ownPos, Vector2.multiply(starboardDir, offsetDistance));
        System.out.printf("  - Offset Track Anchor Point: (%.1f, %.1f) (1.5 NM starboard of current position)\n",
            this.offsetTrackAnchorPoint.x, this.offsetTrackAnchorPoint.y);
        System.out.println("==========================================================\n");
    }

    /**
     * 计算一个用于激进拦截目标航迹的航点。
     * 使用较小的 lookAhead 乘数来实现更快的转向。
     */
    private Vector2 calculateAggressiveInterceptWaypoint(Ship ownShip, Vector2 trackAnchorPoint, Vector2 trackDirection) {
        Vector2 shipToTrackVector = Vector2.subtract(ownShip.getPositionVector(), trackAnchorPoint);
        double projectionLength = Vector2.dot(shipToTrackVector, trackDirection);
        Vector2 projectionPoint = Vector2.add(trackAnchorPoint, Vector2.multiply(trackDirection, projectionLength));
        double crossTrackError = Vector2.abs(Vector2.subtract(ownShip.getPositionVector(), projectionPoint));
        
        // 较小的乘数（例如0.5）和最小前瞻距离，使拦截更“激进”
        double lookAheadDistance = Math.max(crossTrackError * 0.5, 1000.0); 
        return Vector2.add(projectionPoint, Vector2.multiply(trackDirection, lookAheadDistance));
    }

    @Override
    public boolean isManeuverCompleted(Ship ownShip, Ship targetShip, GuidanceController context) {
        return this.isCompleted;
    }

    @Override
    public String getStrategyName() {
        return "URGENT_HEAD_ON_OFFSET (" + currentStage.name() + ")";
    }

    @Override
    public MotionPlanner.PlannerConstraint getPlannerConstraint(Ship ownShip, Ship targetShip, GuidanceController context) {
        MotionPlanner.PlannerConstraint constraint = new MotionPlanner.PlannerConstraint();
        constraint.penalizeSmallChanges = true; // 鼓励大角度的、果断的转向
        constraint.preferStarboardTurns = true;
        return constraint;
    }
}