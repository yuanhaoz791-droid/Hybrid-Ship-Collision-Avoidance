package com.colregs.scenarios.special;

import com.colregs.Ship;
import com.colregs.scenarios.AbstractScenario;
import com.colregs.utils.Vector2;
import java.io.IOException;

public class ScenarioUrgentCrossing extends AbstractScenario {

    private Vector2 ownShipDestination;

    @Override
    protected void setupScenario() {
        double ownShipSpeedKts = 15.0;
        double targetShipSpeedKts = 15.0;
        
        // --- 本船 ---
        Vector2 ownShipStart = new Vector2(0, 0);
        double ownShipCourse = 0.0;
        this.ownShip = new Ship("OwnShip", ownShipStart.x, ownShipStart.y, ownShipSpeedKts, ownShipCourse, 150.0);
        
        // [核心修正] 根据起点和初始航向计算一个遥远的终点，以定义一条射线航迹
        double courseRad = Math.toRadians(ownShipCourse);
        double farDistance = 50000.0; // 50公里，足够远
        this.ownShipDestination = new Vector2(
            ownShipStart.x + farDistance * Math.sin(courseRad),
            ownShipStart.y + farDistance * Math.cos(courseRad)
        );

        // --- 目标船 ---
        double initialDistance = 0.7 * 1852.0;
        double targetY = 500.0;
        double targetX = Math.sqrt(Math.pow(initialDistance, 2) - Math.pow(targetY, 2));
        this.targetShip = new Ship("TargetShip", targetX, targetY, targetShipSpeedKts, 330.0, 150.0);
        
        System.out.println("======================================================");
        System.out.println("      URGENT SCENARIO SETUP (Y-Coordinate Fixed)");
        System.out.println("======================================================");
        System.out.printf("  - Target Y coordinate fixed at: %.1f m\n", targetY);
        System.out.printf("  - Calculated Target X coordinate: %.1f m\n", targetX);
        System.out.printf("  - Verifying initial distance: %.1f m (Expected: %.1f m)\n", 
                          Math.sqrt(targetX*targetX + targetY*targetY), initialDistance);
        System.out.println("======================================================");
    }

    @Override
    protected String getScenarioName() {
        return "Urgent Crossing Give-Way (Y=500)";
    }

    @Override
    protected Vector2 getOwnShipDestination() {
        return this.ownShipDestination;
    }
    
    @Override
    protected Vector2 getTargetShipDestination() {
        return null; // 在这个场景中，目标船没有智能行为，因此没有目的地
    }
    
    @Override
    protected double getSimulationDuration() {
        return 5000.0;
    }

    public static void main(String[] args) throws IOException {
        new ScenarioUrgentCrossing().run();
    }
}