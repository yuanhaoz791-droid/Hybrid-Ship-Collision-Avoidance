package com.colregs.scenarios.special;

import com.colregs.Ship;
import com.colregs.scenarios.AbstractScenario;
import com.colregs.utils.Vector2;
import java.io.IOException;

public class ScenarioUrgentCrossingStandOn extends AbstractScenario {

    private Vector2 ownShipDestination;

    @Override
    protected void setupScenario() {
        double initialDistanceNm = 6.0;
        double initialDistanceMeters = initialDistanceNm * 1852.0;
        double shipSpeedKts = 15.0;
        double startOffset = initialDistanceMeters / Math.sqrt(2);
        
        // --- 本船 ---
        Vector2 ownShipStart = new Vector2(0, -startOffset);
        double ownShipCourse = 0.0;
        this.ownShip = new Ship("OwnShip", ownShipStart.x, ownShipStart.y, shipSpeedKts, ownShipCourse, 150.0);
        
        // [核心修正] 根据起点和初始航向计算一个遥远的终点
        double courseRad = Math.toRadians(ownShipCourse);
        double farDistance = 50000.0;
        this.ownShipDestination = new Vector2(
            ownShipStart.x + farDistance * Math.sin(courseRad),
            ownShipStart.y + farDistance * Math.cos(courseRad)
        );
        
        // --- 目标船 ---
        this.targetShip = new Ship("TargetShip", -startOffset, 0, shipSpeedKts, 90.0, 150.0);

        System.out.println("\n==========================================================");
        System.out.println("      URGENT SCENARIO SETUP: Crossing Stand-On (Non-compliant Target)");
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
        return "Urgent Crossing Stand-On";
    }

    @Override
    protected Vector2 getOwnShipDestination() {
        return this.ownShipDestination;
    }
    
    @Override
    protected Vector2 getTargetShipDestination() {
        return null;
    }

    @Override
    protected double getSimulationDuration() {
        return 5000.0;
    }

    public static void main(String[] args) throws IOException {
        new ScenarioUrgentCrossingStandOn().run();
    }
}