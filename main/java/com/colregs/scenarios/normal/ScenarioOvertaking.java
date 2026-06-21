// 文件位置: src/main/java/com/colregs/scenarios/normal/ScenarioOvertaking.java (航迹修正版)
package com.colregs.scenarios.normal;

import com.colregs.Ship;
import com.colregs.scenarios.AbstractScenario;
import com.colregs.utils.Vector2;
import java.io.IOException;

public class ScenarioOvertaking extends AbstractScenario {

    private Vector2 ownShipDestination;

    @Override
    protected void setupScenario() {
        //！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！
        // START: 【修改的代码】调整本船初始位置
        //！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！
        // --- 本船 ---
        // 原始Y坐标是 -2000.0。向正后方移动5海里（9260米）。
        // 新的Y坐标 = -2000.0 - 9260.0 = -11260.0
        Vector2 ownShipStart = new Vector2(200, -11260.0);
        double ownShipCourse = 0.0;
        this.ownShip = new Ship("OwnShip", ownShipStart.x, ownShipStart.y, 20.0, ownShipCourse, 150.0);
        
        System.out.println("\n==========================================================");
        System.out.println("      SCENARIO SETUP: Overtaking (Extended Distance)");
        System.out.printf("  - Own Ship original Y was -2000, moved back by 5 NM (9260m).\n");
        System.out.printf("  - Own Ship new start position: (%.1f, %.1f)\n", ownShip.getX(), ownShip.getY());
        System.out.println("==========================================================\n");
        //！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！
        // END: 【修改的代码】
        //！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！
        
        // [核心修正] 根据本船的起点和初始航向计算终点
        double ownCourseRad = Math.toRadians(ownShipCourse);
        double farDistance = 50000.0; // 50公里，一个足够远的距离
        this.ownShipDestination = new Vector2(
            ownShipStart.x + farDistance * Math.sin(ownCourseRad),
            ownShipStart.y + farDistance * Math.cos(ownCourseRad)
        );
        
        // --- 目标船 (无目的的) ---
        // 目标船位置不动，保持在原点 (0, 0)
        this.targetShip = new Ship("TargetShip", 0, 0, 5.0, 0.0, 150.0);
    }

    @Override
    protected String getScenarioName() {
        return "Overtaking";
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
        new ScenarioOvertaking().run();
    }
}