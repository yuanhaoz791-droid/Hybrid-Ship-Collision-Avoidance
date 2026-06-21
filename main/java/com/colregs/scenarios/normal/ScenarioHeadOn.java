// 文件位置: src/main/java/com/colregs/scenarios/normal/ScenarioHeadOn.java (航迹修正版)
package com.colregs.scenarios.normal;

import com.colregs.Ship;
import com.colregs.scenarios.AbstractScenario;
import com.colregs.utils.Vector2;
import java.io.IOException;

public class ScenarioHeadOn extends AbstractScenario {

    private Vector2 ownShipDestination;
    private Vector2 targetShipDestination;

    @Override
    protected void setupScenario() {
        double farDistance = 50000.0; // 50公里，一个足够远的距离
        
        // --- 本船 ---
        Vector2 ownShipStart = new Vector2(0, -8000);
        double ownShipCourse = 0.0;
        this.ownShip = new Ship("OwnShip", ownShipStart.x, ownShipStart.y, 15.0, ownShipCourse, 150.0);
        // [核心修正] 根据本船的起点和初始航向计算终点
        double ownCourseRad = Math.toRadians(ownShipCourse);
        this.ownShipDestination = new Vector2(
            ownShipStart.x + farDistance * Math.sin(ownCourseRad),
            ownShipStart.y + farDistance * Math.cos(ownCourseRad)
        );

        // --- 目标船 ---
        Vector2 targetShipStart = new Vector2(200, 8000);
        double targetShipCourse = 180.0;
        this.targetShip = new Ship("TargetShip", targetShipStart.x, targetShipStart.y, 15.0, targetShipCourse, 150.0);
        // [核心修正] 根据目标船的起点和初始航向计算终点
        double targetCourseRad = Math.toRadians(targetShipCourse);
        this.targetShipDestination = new Vector2(
            targetShipStart.x + farDistance * Math.sin(targetCourseRad),
            targetShipStart.y + farDistance * Math.cos(targetCourseRad)
        );
    }

    @Override
    protected String getScenarioName() {
        return "Head-On (Dynamic Target)";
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
        return 3000.0;
    }

    public static void main(String[] args) throws IOException {
        new ScenarioHeadOn().run();
    }
}