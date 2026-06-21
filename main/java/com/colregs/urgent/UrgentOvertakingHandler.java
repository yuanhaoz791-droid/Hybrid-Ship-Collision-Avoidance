package com.colregs.urgent;

import com.colregs.GuidanceController;
import com.colregs.MotionPlanner;
import com.colregs.Ship;
import com.colregs.strategies.NavigationStrategy;
import com.colregs.utils.Vector2;

/**
 * [向左避让调整版] 紧急追越避碰策略。
 * 当从左后方接近时，此策略被激活，执行一个向左侧避让的机动。
 * 1. AVOIDING_ON_OFFSET_TRACK: 强制船舶转向左侧，拦截并跟随一条与目标船航迹平行的安全偏移航迹。
 * 2. RETURNING_TO_COURSE: 在确认已完全超越并拉开安全距离后，返回原始航线。
 */
public class UrgentOvertakingHandler extends NavigationStrategy {

    private enum Stage {
        AVOIDING_ON_OFFSET_TRACK,
        RETURNING_TO_COURSE
    }
    private Stage currentStage = Stage.AVOIDING_ON_OFFSET_TRACK;
    private boolean isCompleted = false;

    private static final double OFFSET_DISTANCE = 1852.0 * 2.0; // 保持2海里的横向安全距离
    private static final double LEAD_DISTANCE_FOR_RETURN = 1852.0 * 1.0; // 超越1海里后才允许返航

    // [核心] 新增两个几何信息变量，以支持新的避碰逻辑
    private Vector2 offsetTrackAnchorPoint = null;
    private Vector2 offsetTrackDirection = null;


    @Override
    public Vector2 calculateTacticalWaypoint(Ship ownShip, Ship targetShip, GuidanceController context) {

        // 如果几何信息未初始化，则在第一个时间步进行计算和锁定
        if (offsetTrackAnchorPoint == null) {
            initializeManeuverGeometry(ownShip, targetShip, context);
        }
        
        // 在每个时间步更新当前所处阶段
        updateStage(ownShip, targetShip, context); // [核心] 将context传入

        switch (currentStage) {
            case AVOIDING_ON_OFFSET_TRACK:
                // 阶段一：拦截并跟随左侧的安全偏移航迹
                return calculateAggressiveInterceptWaypoint(ownShip, this.offsetTrackAnchorPoint, this.offsetTrackDirection);

            case RETURNING_TO_COURSE:
                // 阶段二：返回原始航线
                if (super.isCloseToOriginalTrack(ownShip, 150.0, context)) {
                    this.isCompleted = true;
                }
                return super.calculateCourseLineInterceptWaypoint(ownShip, context);
        }
        return null;
    }
    
    /**
     * 在策略首次启动时，计算并存储所有需要的固定几何信息。
     */
    private void initializeManeuverGeometry(Ship ownShip, Ship targetShip, GuidanceController context) {
        System.out.println("\n==========================================================");
        System.out.println("   URGENT OVERTAKING STRATEGY: Initializing Portside Avoidance Track");

        // 1. 确定偏移航迹的方向：与本船的“原始”航线平行
        this.offsetTrackDirection = context.getOriginalTrackDirection();
        System.out.printf("  - Offset Track Direction: (%.2f, %.2f) (Parallel to own original course)\n",
            this.offsetTrackDirection.x, this.offsetTrackDirection.y);

        // 2. 确定偏移航迹的位置
        Vector2 ownPos = ownShip.getPositionVector();
        
        // [核心修正] 计算原始航向“左侧”90度的方向向量
        // 右侧向量是 (direction.y, -direction.x)
        // 左侧向量是 (-direction.y, direction.x)
        Vector2 portsideDir = new Vector2(-this.offsetTrackDirection.y, this.offsetTrackDirection.x);
        
        // 偏移航迹将通过这个点：本船当前位置向左偏移2海里
        this.offsetTrackAnchorPoint = Vector2.add(ownPos, Vector2.multiply(portsideDir, OFFSET_DISTANCE));
        System.out.printf("  - Offset Track Anchor Point: (%.1f, %.1f) (2.0 NM portside of current position)\n",
            this.offsetTrackAnchorPoint.x, this.offsetTrackAnchorPoint.y);
        System.out.println("==========================================================\n");
    }

    /**
     * [核心修正] 状态机更新逻辑现在需要 context 来获取原始航迹信息
     */
    private void updateStage(Ship ownShip, Ship targetShip, GuidanceController context) {
        if (currentStage == Stage.AVOIDING_ON_OFFSET_TRACK) {
            // 切换条件：本船必须在航行方向上领先目标船至少1海里
            // 使用本船的原始航向作为判断基准
            Vector2 vectorTargetToOwn = Vector2.subtract(ownShip.getPositionVector(), targetShip.getPositionVector());
            Vector2 ownOriginalTrackDir = context.getOriginalTrackDirection();
            
            // 计算本船在本船原始航行方向上领先的距离
            double leadDistance = Vector2.dot(vectorTargetToOwn, ownOriginalTrackDir);

            if (leadDistance > LEAD_DISTANCE_FOR_RETURN) {
                 System.out.printf("\n>>> URGENT OVERTAKING: STAGE TRANSITION -> RETURNING_TO_COURSE (Lead distance: %.1f m)\n\n", leadDistance);
                 currentStage = Stage.RETURNING_TO_COURSE;
            }
        }
    }

    /**
     * 计算一个用于激进拦截目标航迹的航点。
     */
    private Vector2 calculateAggressiveInterceptWaypoint(Ship ownShip, Vector2 trackAnchorPoint, Vector2 trackDirection) {
        Vector2 shipToTrackVector = Vector2.subtract(ownShip.getPositionVector(), trackAnchorPoint);
        double projectionLength = Vector2.dot(shipToTrackVector, trackDirection);
        Vector2 projectionPoint = Vector2.add(trackAnchorPoint, Vector2.multiply(trackDirection, projectionLength));
        double crossTrackError = Vector2.abs(Vector2.subtract(ownShip.getPositionVector(), projectionPoint));
        double lookAheadDistance = Math.max(crossTrackError * 0.75, 1500.0);
        return Vector2.add(projectionPoint, Vector2.multiply(trackDirection, lookAheadDistance));
    }

    @Override
    public boolean isManeuverCompleted(Ship ownShip, Ship targetShip, GuidanceController context) {
        return this.isCompleted;
    }

    @Override
    public String getStrategyName() {
        return "URGENT_OVERTAKING (" + currentStage.name() + ")";
    }

    @Override
    public MotionPlanner.PlannerConstraint getPlannerConstraint(Ship ownShip, Ship targetShip, GuidanceController context) {
        MotionPlanner.PlannerConstraint constraint = new MotionPlanner.PlannerConstraint();
        constraint.penalizeSmallChanges = true;
        // [核心修正] 由于我们现在是从左侧避让，不再强制要求右转
        constraint.preferStarboardTurns = false; 
        return constraint;
    }
}