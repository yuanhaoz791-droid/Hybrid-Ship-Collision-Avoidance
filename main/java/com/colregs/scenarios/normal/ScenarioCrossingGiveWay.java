// 文件位置: src/main/java/com/colregs/scenarios/normal/ScenarioCrossingGiveWay.java (航迹修正版)
package com.colregs.scenarios.normal;

import com.colregs.Ship;
import com.colregs.scenarios.AbstractScenario;
import com.colregs.utils.Vector2;
import java.io.IOException;

public class ScenarioCrossingGiveWay extends AbstractScenario {

    private Vector2 ownShipDestination;

    @Override
    protected void setupScenario() {
        double ownShipSpeedKts = 15.0;
        double targetShipSpeedKts = 15.0;
        
        // 1. 定义本船的起点和初始航向
        Vector2 ownShipStart = new Vector2(0, 0);
        double ownShipCourse = 0.0;
        this.ownShip = new Ship("OwnShip", ownShipStart.x, ownShipStart.y, ownShipSpeedKts, ownShipCourse, 150.0);
        
        // [核心修正] 根据起点和初始航向动态计算一个遥远的终点，以定义一条射线航迹。
        // 这确保了计划航迹的方向与船舶的初始航向完全一致。
        double courseRad = Math.toRadians(ownShipCourse);
        double farDistance = 50000.0; // 50公里，一个足够远的距离
        this.ownShipDestination = new Vector2(
            ownShipStart.x + farDistance * Math.sin(courseRad),
            ownShipStart.y + farDistance * Math.cos(courseRad)
        );

        // 目标船的设置保持不变
        double timeToCollision = 8000.0 / (ownShipSpeedKts * 0.514444);
        double targetTravelDistance = targetShipSpeedKts * 0.514444 * timeToCollision;
        
        this.targetShip = new Ship("TargetShip", targetTravelDistance, 8000, targetShipSpeedKts, 270.0, 150.0);
    }

    @Override
    protected String getScenarioName() {
        return "Crossing Give-Way";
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
        return 3000.0;
    }

    public static void main(String[] args) throws IOException {
        new ScenarioCrossingGiveWay().run();
    }
}