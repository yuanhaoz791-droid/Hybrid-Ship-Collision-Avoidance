// 文件位置: src/main/java/com/colregs/scenarios/normal/ScenarioCrossingStandOn.java (航迹修正版)
package com.colregs.scenarios.normal;

import com.colregs.Ship;
import com.colregs.scenarios.AbstractScenario;
import com.colregs.utils.Vector2;
import java.io.IOException;

public class ScenarioCrossingStandOn extends AbstractScenario {

    private Vector2 ownShipDestination;
    private Vector2 targetShipDestination;

    @Override
    protected void setupScenario() {
        double initialDistanceNm = 6.0;
        double initialDistanceMeters = initialDistanceNm * 1852.0;
        double shipSpeedKts = 15.0;
        double startOffset = initialDistanceMeters / Math.sqrt(2);
        double farDistance = 50000.0; // 50公里，一个足够远的距离

        // --- 本船 ---
        Vector2 ownShipStart = new Vector2(0, -startOffset);
        double ownShipCourse = 0.0;
        this.ownShip = new Ship("OwnShip", ownShipStart.x, ownShipStart.y, shipSpeedKts, ownShipCourse, 150.0);
        // [核心修正] 根据本船的起点和初始航向计算终点
        double ownCourseRad = Math.toRadians(ownShipCourse);
        this.ownShipDestination = new Vector2(
            ownShipStart.x + farDistance * Math.sin(ownCourseRad),
            ownShipStart.y + farDistance * Math.cos(ownCourseRad)
        );
        
        // --- 目标船 ---
        Vector2 targetShipStart = new Vector2(-startOffset, 0);
        double targetShipCourse = 90.0;
        this.targetShip = new Ship("TargetShip", targetShipStart.x, targetShipStart.y, shipSpeedKts, targetShipCourse, 150.0);
        // [核心修正] 根据目标船的起点和初始航向计算终点
        double targetCourseRad = Math.toRadians(targetShipCourse);
        this.targetShipDestination = new Vector2(
            targetShipStart.x + farDistance * Math.sin(targetCourseRad),
            targetShipStart.y + farDistance * Math.cos(targetCourseRad)
        );
        
        System.out.println("\n==========================================================");
        System.out.println("      DYNAMIC SCENARIO SETUP: Crossing Stand-On");
        System.out.println("==========================================================");
        System.out.printf("  - Own Ship Start: (%.1f, %.1f), Course: %.1f deg\n", ownShip.getX(), ownShip.getY(), ownShip.getCourse());
        System.out.printf("  - Target Ship Start: (%.1f, %.1f), Course: %.1f deg\n", targetShip.getX(), targetShip.getY(), targetShip.getCourse());
        System.out.printf("  - Verifying initial distance: %.1f m (Expected: %.1f m)\n", 
                          Vector2.abs(Vector2.subtract(ownShip.getPositionVector(), targetShip.getPositionVector())), 
                          initialDistanceMeters);
        System.out.println("==========================================================\n");
    }

    @Override
    protected String getScenarioName() {
        return "Crossing Stand-On (Dynamic Target)";
    }

    @Override
    protected Vector2 getOwnShipDestination() {
        return this.ownShipDestination;
    }
    
    @Override
    protected Vector2 getTargetShipDestination() {
        return this.targetShipDestination;
    }

    @Override
    protected double getSimulationDuration() {
        return 5000.0;
    }

    public static void main(String[] args) throws IOException {
        new ScenarioCrossingStandOn().run();
    }
}