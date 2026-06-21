package com.colregs;

import com.colregs.strategies.IAvoidanceStrategy;
import com.colregs.strategies.NavigationStrategy;
import com.colregs.strategies.CrossingGiveWayStrategy;
import com.colregs.ppo.PPOAgent;
import com.colregs.ppo.RewardCalculator;
import org.kie.api.runtime.KieSession;
import org.kie.api.runtime.rule.FactHandle;
import org.kie.api.runtime.ClassObjectFilter;
import com.colregs.utils.Vector2;
import java.util.Collections;
import java.util.Comparator;

public class GuidanceController {

    private final Vector2 originalTrackStart;
    private final Vector2 originalTrackDestination;
    private final Vector2 originalTrackDirection;
    private final IAvoidanceStrategy defaultStrategy = new NavigationStrategy();
    
    private IAvoidanceStrategy currentStrategy;
    private KieSession kSession;
    
    // 标记是否已经完成了 RL 任务并切换到了 PID
    // 用于控制一次性的状态切换逻辑（如打印日志、发放一次性奖励等）
    private boolean hasSwitchedToPID = false;

    public GuidanceController(Vector2 startPoint, Vector2 destinationWaypoint) {
        this.originalTrackStart = startPoint;
        this.originalTrackDestination = destinationWaypoint;
        this.originalTrackDirection = Vector2.normalize(Vector2.subtract(destinationWaypoint, startPoint));
        this.currentStrategy = defaultStrategy; 
    }

    public MotionPlanner.MotionCommand updateAndPlan(Ship ownShip, Ship targetShip, MotionPlanner motionPlanner, KieSession kSession, boolean isTerminal) {
        this.kSession = kSession;
        
        // 1. 专家知识驱动的局面识别与策略选择
        Situation highestPrioritySituation = kSession.getObjects(new ClassObjectFilter(Situation.class))
            .stream()
            .map(Situation.class::cast)
            .max(Comparator.comparing(Situation::getPriority))
            .orElse(null);

        IAvoidanceStrategy requiredStrategy;
        if (highestPrioritySituation == null) {
            requiredStrategy = defaultStrategy;
        } else {
            requiredStrategy = StrategyFactory.createStrategy(Collections.singletonList(highestPrioritySituation));
            if (requiredStrategy == null) requiredStrategy = defaultStrategy;
        }
        
        // 策略实例管理
        if (currentStrategy.getClass() != requiredStrategy.getClass()) {
            currentStrategy = requiredStrategy;
            // 策略改变时重置 PID 切换标志
            hasSwitchedToPID = false;
        }

        // 判定避碰策略是否已由其内部逻辑完成（如PID已将船导回原航线）
        if (currentStrategy != defaultStrategy && currentStrategy.isManeuverCompleted(ownShip, targetShip, this)) {
            for (FactHandle handle : this.kSession.getFactHandles(obj -> obj instanceof Situation || obj instanceof ManeuverDecision)) {
                this.kSession.delete(handle);
            }
            currentStrategy = defaultStrategy;
            hasSwitchedToPID = false;
        }
        
        MotionPlanner.MotionCommand command = new MotionPlanner.MotionCommand();
        
        boolean isRLActive = currentStrategy.shouldUseRLControl();
        double targetCourse = getOriginalCourseDegrees();
        
        // 获取当前策略推荐的目标点 (RL阶段用策略点，PID阶段用原终点)
        Vector2 currentGoal = isRLActive ? currentStrategy.getRLGoalPoint(ownShip, targetShip, this) : originalTrackDestination;

        // [状态切换检测]
        // 如果之前是 RL (CrossingGiveWayStrategy)，现在 shouldUseRLControl() 返回 false 了
        // 说明刚刚完成了避让阶段，进入了 PID 返航阶段
        if (!isRLActive && !hasSwitchedToPID && currentStrategy instanceof CrossingGiveWayStrategy) {
            hasSwitchedToPID = true;
            System.out.println(">>> [CONTROLLER] Maneuver Completed. Switching to PID for Return Phase.");
        }

        if (isRLActive) {
            // --- [模式 A: RL 控制阶段] ---
            String rewardConfig = currentStrategy.getRewardConfigID();
            
            // 计算步奖励
            double stepReward = RewardCalculator.calculateStepReward(ownShip, targetShip, currentGoal, rewardConfig, targetCourse);
            PPOAgent.getInstance().reportReward(stepReward);

            // 向 Python 请求动作
            // 注意：这里 isTerminal 仅由 Scenario 的时间或碰撞决定，不再由策略切换决定
            double ppoRudderAction = PPOAgent.getInstance().getAction(ownShip, targetShip, currentGoal, rewardConfig, isTerminal);
            
            command.useDirectRudderControl = true;
            command.rudderAngle = ppoRudderAction;
            command.targetSpeed = ownShip.getTargetSpeed();
            command.controlMode = String.format("RL | R: %.2f", stepReward);
            
        } else {
            // --- [模式 B: PID 控制阶段 (包括返航)] ---
            
            // 1. 计算 PID 动作 (这是实际要执行的)
            Vector2 tacticalWaypoint = currentStrategy.calculateTacticalWaypoint(ownShip, targetShip, this);
            if (tacticalWaypoint != null) {
                double dx = tacticalWaypoint.x - ownShip.getX();
                double dy = tacticalWaypoint.y - ownShip.getY();
                command.targetCourse = (Math.toDegrees(Math.atan2(dx, dy)) + 360) % 360;
            } else {
                command.targetCourse = targetCourse;
            }
            command.useDirectRudderControl = false;
            command.targetSpeed = ownShip.getTargetSpeed();
            command.controlMode = "PID";

            // 2. 影子同步 (Shadow Sync)
            // 即使在 PID 阶段，只要 Python 连接着，就持续发送状态数据。
            // 这样 Python 的可视化界面就能画出返航的轨迹，而不是突然断开。
            if (PPOAgent.getInstance().isConnected()) {
                
                // 在 PID 阶段，给一个微小的正奖励，表示“活着就是胜利”
                double reward = 0.0;
                
                // 如果是刚切换的那一帧，可以给个额外奖励 (可选)
                // 但为了不干扰训练曲线，通常保持平稳即可
                
                PPOAgent.getInstance().reportReward(reward);
                
                // [核心]：发送状态给 Python，但忽略返回的动作。
                // isTerminal 依然由 Scenario 控制 (比如时间到了 4000秒)。
                // 这样仿真就能一直跑到时间结束。
                PPOAgent.getInstance().getAction(ownShip, targetShip, originalTrackDestination, "REWARD_IDLE", isTerminal);
            }
        }
        
        // 应用指令到船舶
        if (command.useDirectRudderControl) {
            ownShip.setDirectRudderCommand(command.rudderAngle);
        } else {
            ownShip.setTargetCourse(command.targetCourse);
        }
        ownShip.setTargetSpeed(command.targetSpeed);

        return command;
    }
    
    public String getCurrentState() { return currentStrategy.getStrategyName(); }
    public Vector2 getOriginalTrackStart() { return originalTrackStart; }
    public Vector2 getOriginalTrackDirection() { return originalTrackDirection; }
    public Vector2 getOriginalTrackDestination() { return originalTrackDestination; }
    public double getOriginalCourseDegrees() { 
        double angleRad = Math.atan2(this.originalTrackDirection.x, this.originalTrackDirection.y); 
        return (Math.toDegrees(angleRad) + 360) % 360; 
    }
}