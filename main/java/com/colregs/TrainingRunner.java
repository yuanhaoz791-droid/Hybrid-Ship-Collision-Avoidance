// 文件位置: src/main/java/com/colregs/TrainingRunner.java
package com.colregs;

import com.colregs.scenarios.AbstractScenario;
import com.colregs.scenarios.normal.ScenarioCrossingGiveWay;
import com.colregs.scenarios.normal.ScenarioCrossingStandOn;
import com.colregs.scenarios.normal.ScenarioHeadOn;
import com.colregs.scenarios.normal.ScenarioOvertaking;
import com.colregs.scenarios.special.ScenarioUrgentCrossing;
import com.colregs.scenarios.special.ScenarioUrgentHeadOn;
// [新增] 导入新的紧迫直航场景类
import com.colregs.scenarios.special.ScenarioUrgentCrossingStandOn; 

import java.io.IOException;

/**
 * 统一训练入口。
 * 用法: java com.colregs.TrainingRunner [scenario_name]
 */
public class TrainingRunner {

    public static void main(String[] args) {
        // 默认场景
        String scenarioName = "headon";
        
        // 如果有命令行参数，则使用参数指定的场景
        if (args.length > 0) {
            scenarioName = args[0].toLowerCase();
        }

        System.out.println(">>> Training Runner Started. Target Scenario: " + scenarioName);

        AbstractScenario scenario = null;

        // 根据名称选择场景工厂
        switch (scenarioName) {
            // --- 正常局面 ---
            case "headon":
                scenario = new ScenarioHeadOn();
                break;
            case "crossing_giveway":
            case "crossing": // 别名
                scenario = new ScenarioCrossingGiveWay();
                break;
            case "crossing_standon":
                scenario = new ScenarioCrossingStandOn();
                break;
            case "overtaking":
                scenario = new ScenarioOvertaking();
                break;
            
            // --- 紧迫/特殊局面 ---
            case "urgent_headon":
                scenario = new ScenarioUrgentHeadOn();
                break;
            case "urgent_crossing":
                scenario = new ScenarioUrgentCrossing();
                break;
            
            // [新增] 必须与 train_ppo.py 中的 SCENARIO_NAME 一致
            case "urgent_crossing_standon":
                scenario = new ScenarioUrgentCrossingStandOn();
                break;
                
            default:
                System.err.println("Error: Unknown scenario name '" + scenarioName + "'");
                System.err.println("Available: headon, crossing, crossing_standon, overtaking, urgent_headon, urgent_crossing, urgent_crossing_standon");
                System.exit(1);
        }

        if (scenario != null) {
            try {
                // 显式开启训练模式 (无限循环 + Socket 通信)
                scenario.setTrainingMode(true);
                scenario.run();
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }
}