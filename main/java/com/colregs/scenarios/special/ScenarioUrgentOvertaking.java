package com.colregs.scenarios.special;

import com.colregs.Ship;
import com.colregs.scenarios.AbstractScenario;
import com.colregs.utils.Vector2;
import java.io.IOException;

/**
 * [航迹修正版] 紧迫追越局面。
 */
public class ScenarioUrgentOvertaking extends AbstractScenario {

    private Vector2 ownShipDestination;

    @Override
    protected void setupScenario() {
        // --- 目标船 ---
        // 目标船位置不动，保持在原点 (0, 0)
        this.targetShip = new Ship("TargetShip", 0, 0, 5.0, 0.0, 150.0);

        //！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！
        // START: 【修改的代码】调整本船初始位置
        //！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！
        // 原始Y坐标是 -2000.0。向正后方移动5海里（9260米）。
        // 新的Y坐标 = -2000.0 - 9260.0 = -11260.0
        double initialY = -11260.0;
        double initialX = -3464.0; // X坐标保持不变
        
        this.ownShip = new Ship("OwnShip", initialX, initialY, 20.0, 0.0, 150.0);
        
        System.out.println("\n==========================================================");
        System.out.println("      URGENT SCENARIO SETUP: Overtaking (Extended Distance)");
        System.out.printf("  - Own Ship original Y was -2000, moved back by 5 NM (9260m).\n");
        System.out.printf("  - Own Ship new start position: (%.1f, %.1f)\n", ownShip.getX(), ownShip.getY());
        System.out.println("==========================================================\n");
        //！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！
        // END: 【修改的代码】
        //！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！！

        // [核心修正] 确保目的地与初始航向（0.0度）完全一致。
        // 既然初始航向是0度，那么计划航迹就必须是一条X坐标不变的垂直线。
        // 因此，终点的X坐标必须与起点的X坐标相同。
        this.ownShipDestination = new Vector2(initialX, 25000); // 从 (0, 25000) 修改为 (initialX, 25000)
    }

    @Override
    protected String getScenarioName() {
        return "Urgent Overtaking";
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
        return 6000.0;
    }

    public static void main(String[] args) throws IOException {
        new ScenarioUrgentOvertaking().run();
    }
}