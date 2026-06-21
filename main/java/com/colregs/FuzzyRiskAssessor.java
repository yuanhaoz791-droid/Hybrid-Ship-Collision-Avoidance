// 文件位置: src/main/java/com/colregs/FuzzyRiskAssessor.java (三维风险模型版)
package com.colregs;

import net.sourceforge.jFuzzyLogic.FIS;
import net.sourceforge.jFuzzyLogic.FunctionBlock;
import java.io.InputStream;

public class FuzzyRiskAssessor {
    private FIS fis;

    public FuzzyRiskAssessor(String fclFileResourcePath) {
        try {
            InputStream inputStream = FuzzyRiskAssessor.class.getClassLoader().getResourceAsStream(fclFileResourcePath);
            if (inputStream == null) {
                throw new RuntimeException("Cannot find FCL file: " + fclFileResourcePath);
            }
            fis = FIS.load(inputStream, true);
        } catch (Exception e) {
            System.err.println("Failed to load or parse FCL file: " + fclFileResourcePath);
            e.printStackTrace();
        }
    }

    /**
     * [核心修改]
     * 基于 DCPA, TCPA 和 当前距离 (Distance) 评估碰撞风险。
     * @param dcpa Distance at Closest Point of Approach in meters.
     * @param tcpa Time to Closest Point of Approach in seconds.
     * @param distance Current distance between ships in meters.
     * @return A risk level from 0 to 100.
     */
    public double assessRisk(double dcpa, double tcpa, double distance) {
        if (fis == null) {
            return 0.0;
        }
        
        // TCPA < 0 意味着最近点已过，但如果当前距离仍然很近，风险不能完全归零
        if (tcpa < 0 && distance > 5556) { // 3海里外才认为无风险
            return 0.0;
        }
        // 确保tcpa不会因为是负数而影响模糊逻辑的判断
        double effectiveTcpa = Math.max(0, tcpa);

        FunctionBlock functionBlock = fis.getFunctionBlock("CollisionRisk");
        functionBlock.setVariable("dcpa", dcpa);
        functionBlock.setVariable("tcpa", effectiveTcpa);
        // [新增] 设置第三个输入变量
        functionBlock.setVariable("distance", distance);
        
        functionBlock.evaluate();

        return functionBlock.getVariable("risk").getValue();
    }
}