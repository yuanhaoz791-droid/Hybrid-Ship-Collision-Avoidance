// 文件位置: src/main/java/com/colregs/Situation.java (修正后)
package com.colregs;

public class Situation {
    public enum EncounterType {
        NONE,
        HEAD_ON,
        CROSSING_GIVE_WAY,
        CROSSING_STAND_ON,
        OVERTAKING,
        URGENT_SITUATION // [新增] 紧迫局面类型
    }

    private EncounterType type;
    private int priority;

    public Situation(EncounterType type, int priority) {
        this.type = type;
        this.priority = priority;
    }

    public EncounterType getType() { return type; }
    public int getPriority() { return priority; }

    // ================== [核心修正] 添加 Setter 方法 ==================
    /**
     * 为 Drools 的 'modify' 语句提供必要的 setter 方法。
     * @param priority 新的优先级
     */
    public void setPriority(int priority) {
        this.priority = priority;
    }
    // =============================================================

    @Override
    public String toString() {
        return "Situation: " + type + " (Priority: " + priority + ")";
    }
}