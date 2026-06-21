package com.colregs;

public class MotionPlanner {

    public static class PlannerConstraint {
        public double preferredSafeDistance = 1852.0 * 1.5;
        public boolean penalizeSmallChanges = true;
        public boolean preferStarboardTurns = false;
    }
    
    public static class MotionCommand {
        // 传统的 PID 控制指令
        public double targetCourse;
        public double targetSpeed;
        
        // 强化学习 (RL) 直接控制指令
        public boolean useDirectRudderControl = false; 
        public double rudderAngle;                     
        
        // 调试/日志
        public String controlMode = "PID"; 

        // [新增] 标记本回合训练是否应该立即结束
        // 当从 RL 切换回 PID 时，我们认为 RL 任务已完成，通知主循环重置环境
        public boolean isEpisodeDone = false;
    }
}