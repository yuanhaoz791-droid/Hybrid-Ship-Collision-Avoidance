// 文件位置: src/main/java/com/colregs/scenarios/AbstractScenario.java (最终修改版)
package com.colregs.scenarios;

import com.colregs.*;
import com.colregs.strategies.ExpertHeadOnStrategy; // 确保 ExpertHeadOnStrategy 被导入
import com.colregs.strategies.IAvoidanceStrategy;
import com.colregs.strategies.NavigationStrategy;
import com.colregs.utils.Vector2;
import com.colregs.ppo.PPOAgent;
import org.kie.api.KieServices;
import org.kie.api.runtime.KieSession;
import org.kie.api.runtime.rule.FactHandle;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;

public abstract class AbstractScenario {

    protected static final double TIME_STEP = 1.0;
    protected Ship ownShip;
    protected Ship targetShip;
    
    protected boolean isTrainingMode = false; 
    protected int episodeCount = 0;

    public void setTrainingMode(boolean isTrainingMode) {
        this.isTrainingMode = isTrainingMode;
    }

    public void run() throws IOException {
        System.out.println("Starting Simulation Engine... (Mode: " + (isTrainingMode ? "TRAINING" : "SINGLE_RUN") + ")");

        KieServices ks = KieServices.Factory.get();
        FuzzyRiskAssessor riskAssessor = new FuzzyRiskAssessor("rules/collision_risk.fcl");
        
        PrintWriter dataWriter = null;
        if (!isTrainingMode) {
            dataWriter = new PrintWriter(new FileWriter(getCsvFileName()));
            dataWriter.println("time,ship_id,x,y,speed,course,fuzzy_risk,action,tcpa,dcpa,relative_bearing,distance,environment,ship_type");
        }

        try {
            while (true) {
                episodeCount++;
                if (isTrainingMode) {
                    System.out.println(">>> Starting Episode " + episodeCount);
                }

                setupScenario(); 
                Environment environment = new Environment(Environment.Visibility.GOOD);
                
                KieSession kSession = ks.getKieClasspathContainer().newKieSession("ksession-rules");
                ReasoningLogger logger = null;
                if (!isTrainingMode) {
                     logger = new ReasoningLogger(getLogFileName());
                     kSession.addEventListener(logger);
                }

                GuidanceController gcOwnShip = new GuidanceController(ownShip.getPositionVector(), getOwnShipDestination());
                Vector2 targetDest = getTargetShipDestination();
                GuidanceController gcTargetShip = (targetDest != null) ? new GuidanceController(targetShip.getPositionVector(), targetDest) : null;
                IAvoidanceStrategy targetShipStrategy = new NavigationStrategy();

                FactHandle ownShipHandle = kSession.insert(ownShip);
                FactHandle targetShipHandle = kSession.insert(targetShip);
                kSession.insert(environment);

                for (double t = 0; t < getSimulationDuration(); t += TIME_STEP) {
                    
                    CollisionAvoidanceHelper.updateSituationalAwareness(ownShip, targetShip);
                    CollisionAvoidanceHelper.updateSituationalAwareness(targetShip, ownShip);
                    double risk = riskAssessor.assessRisk(ownShip.getDcpa(), ownShip.getTcpa(), ownShip.getDistanceToTarget());
                    ownShip.setFuzzyRiskLevel(risk);
                    targetShip.setFuzzyRiskLevel(risk);
                    kSession.update(ownShipHandle, ownShip);
                    kSession.update(targetShipHandle, targetShip);
                    if (logger != null) logger.setCurrentTime(t);
                    kSession.fireAllRules();

                    boolean isCollision = ownShip.getDistanceToTarget() < 100.0;
                    boolean isTerminal = isCollision; 
                    if (t + TIME_STEP >= getSimulationDuration()) {
                        isTerminal = true;
                    }

                    // --- 本船决策与控制 ---
                    gcOwnShip.updateAndPlan(ownShip, targetShip, null, kSession, isTerminal);
                    
                    // --- 目标船行为 ---
                    if (gcTargetShip != null) {
                        
                        // [核心修复] 将 instanceof NavigationStrategy 改为 targetShipStrategy.getClass() == NavigationStrategy.class
                        // 这可以确保只有当策略是纯粹的 NavigationStrategy 时才进行切换，防止无限重置专家策略。
                        if (targetShipStrategy.getClass() == NavigationStrategy.class && risk > 30.0) {
                            
                            // 如果从目标船的视角看，构成了对遇局面，则为其激活专家对遇策略
                            if (CollisionAvoidanceHelper.isHeadOnSituation(targetShip, ownShip)) {
                                System.out.printf(">>> [SCENARIO] TargetShip (%s) is activating EXPERT HeadOn strategy.\n", targetShip.getId());
                                targetShipStrategy = new ExpertHeadOnStrategy();
                            }
                            // 你可以在这里为其他场景（如交叉）添加类似的专家策略
                            // else if ( ... isCrossingSituation for targetShip ... ) {
                            //     targetShipStrategy = new ExpertCrossingStrategy();
                            // }
                        }

                        // 如果目标船的专家策略已执行完毕，则切换回简单导航
                        if (targetShipStrategy.isManeuverCompleted(targetShip, ownShip, gcTargetShip)) {
                             System.out.printf(">>> [SCENARIO] TargetShip (%s) has completed its maneuver, returning to navigation.\n", targetShip.getId());
                             targetShipStrategy = new NavigationStrategy();
                        }

                        // 根据目标船当前策略（导航或专家）计算航点并下达指令
                        Vector2 targetShipWaypoint = targetShipStrategy.calculateTacticalWaypoint(targetShip, ownShip, gcTargetShip);
                        MotionPlanner.MotionCommand targetShipCommand = new MotionPlanner.MotionCommand();
                        if (targetShipWaypoint != null) {
                            double dx = targetShipWaypoint.x - targetShip.getX();
                            double dy = targetShipWaypoint.y - targetShip.getY();
                            targetShipCommand.targetCourse = (Math.toDegrees(Math.atan2(dx, dy)) + 360) % 360;
                        } else {
                            targetShipCommand.targetCourse = gcTargetShip.getOriginalCourseDegrees();
                        }
                        targetShipCommand.targetSpeed = targetShip.getTargetSpeed();
                        targetShip.setTargetCourse(targetShipCommand.targetCourse);
                        targetShip.setTargetSpeed(targetShipCommand.targetSpeed);
                    }

                    ownShip.updateState(TIME_STEP);
                    targetShip.updateState(TIME_STEP);

                    if (dataWriter != null) {
                        logData(dataWriter, t, environment, gcOwnShip, targetShipStrategy);
                    }

                    if (isTerminal) {
                        if (isTrainingMode) {
                            System.out.println("Episode " + episodeCount + " finished. (Collision: " + isCollision + ")");
                        }
                        break; 
                    }
                }

                kSession.dispose();
                if (logger != null) logger.close();
                
                if (!isTrainingMode) {
                    break;
                }
            }

        } finally {
            System.out.println("Simulation Engine Stopping...");
            if (isTrainingMode) {
                PPOAgent.getInstance().stopServer();
            }
            if (dataWriter != null) dataWriter.close();
        }
    }

    protected abstract void setupScenario();
    protected abstract String getScenarioName();
    protected abstract Vector2 getOwnShipDestination();
    protected abstract Vector2 getTargetShipDestination();
    protected abstract double getSimulationDuration();
    
    protected void logData(PrintWriter writer, double time, Environment env, GuidanceController gcOwn, IAvoidanceStrategy stratTarget) {
        writer.printf("%.1f,%s,%.2f,%.2f,%.2f,%.2f,%.2f,%s,%.2f,%.2f,%.2f,%.2f,%s,%s\n",
            time, ownShip.getId(), ownShip.getX(), ownShip.getY(), ownShip.getSpeed(), ownShip.getCourse(),
            ownShip.getFuzzyRiskLevel(), gcOwn.getCurrentState(),
            ownShip.getTcpa(), ownShip.getDcpa(), ownShip.getRelativeBearing(), ownShip.getDistanceToTarget(),
            env.getVisibility(), ownShip.getShipType());

        writer.printf("%.1f,%s,%.2f,%.2f,%.2f,%.2f,%.2f,%s,%.2f,%.2f,%.2f,%.2f,%s,%s\n",
            time, targetShip.getId(), targetShip.getX(), targetShip.getY(), targetShip.getSpeed(), targetShip.getCourse(),
            targetShip.getFuzzyRiskLevel(), stratTarget.getStrategyName(),
            targetShip.getTcpa(), targetShip.getDcpa(), targetShip.getRelativeBearing(), targetShip.getDistanceToTarget(),
            env.getVisibility(), targetShip.getShipType());
    }

    protected String getCsvFileName() {
        return "simulation_data_" + getScenarioName().toLowerCase().replaceAll("[^a-z0-9]", "_") + ".csv";
    }

    protected String getLogFileName() {
        return "reasoning_log_" + getScenarioName().toLowerCase().replaceAll("[^a-z0-9]", "_") + ".txt";
    }
}