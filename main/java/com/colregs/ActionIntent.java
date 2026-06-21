// 文件位置: src/main/java/com/colregs/ActionIntent.java
package com.colregs;

public class ActionIntent {

    public enum ActionType {
        ALTER_COURSE,
        REDUCE_SPEED,
        MAINTAIN,
        
    }

    public enum ActionParameter {
        STARBOARD,
        PORT,
        SLOW,
        STOP,
        NONE
    }

    private String targetShipId;
    private ActionType type;
    private ActionParameter parameter;
    private int priority;
    private double intensity;

    public ActionIntent(String targetShipId, ActionType type, ActionParameter parameter, int priority, double intensity) {
        this.targetShipId = targetShipId;
        this.type = type;
        this.parameter = parameter;
        this.priority = priority;
        this.intensity = intensity;
    }

    public String getTargetShipId() { return targetShipId; }
    public ActionType getType() { return type; }
    public ActionParameter getParameter() { return parameter; }
    public int getPriority() { return priority; }
    public double getIntensity() { return intensity; }

    @Override
    public String toString() {
        return String.format("Intent for %s: %s %s (Priority: %d, Intensity: %.2f)", targetShipId, type, parameter, priority, intensity);
    }
}