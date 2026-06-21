// 文件位置: src/main/java/com/colregs/ManeuverDecision.java
package com.colregs;

import com.colregs.ActionIntent.ActionType;
import com.colregs.ActionIntent.ActionParameter;

public class ManeuverDecision {

    private ActionType primaryAction;
    private ActionParameter primaryParameter;
    private ActionType secondaryAction;
    private ActionParameter secondaryParameter;

    public ManeuverDecision(ActionType primaryAction, ActionParameter primaryParameter) {
        this.primaryAction = primaryAction;
        this.primaryParameter = primaryParameter;
        this.secondaryAction = null;
        this.secondaryParameter = null;
    }

    public ManeuverDecision(ActionType primaryAction, ActionParameter primaryParameter, ActionType secondaryAction, ActionParameter secondaryParameter) {
        this.primaryAction = primaryAction;
        this.primaryParameter = primaryParameter;
        this.secondaryAction = secondaryAction;
        this.secondaryParameter = secondaryParameter;
    }

    public ActionType getPrimaryAction() { return primaryAction; }
    public ActionParameter getPrimaryParameter() { return primaryParameter; }
    public ActionType getSecondaryAction() { return secondaryAction; }
    public ActionParameter getSecondaryParameter() { return secondaryParameter; }
    public boolean hasSecondaryAction() { return secondaryAction != null; }

    /**
     * [新增] 辅助方法，优先返回主动作的参数，以简化调用。
     */
    public ActionParameter getParameter() {
        return this.primaryParameter;
    }

    @Override
    public String toString() {
        String decision = "Decision: " + primaryAction + " " + primaryParameter;
        if (hasSecondaryAction()) {
            decision += " AND " + secondaryAction + " " + secondaryParameter;
        }
        return decision;
    }
}