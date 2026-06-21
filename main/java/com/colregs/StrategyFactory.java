// 文件位置: src/main/java/com/colregs/StrategyFactory.java (日志清理版)
package com.colregs;

import com.colregs.strategies.*;
import com.colregs.urgent.UrgentCrossingGiveWayHandler;
import com.colregs.urgent.UrgentHeadOnHandler;
import com.colregs.urgent.UrgentOvertakingHandler;
import com.colregs.urgent.UrgentStandOnHandler;
import java.util.Collection;
import java.util.Comparator;

public class StrategyFactory {

    public static IAvoidanceStrategy createStrategy(Collection<Situation> situations) {
        if (situations == null || situations.isEmpty()) {
            return null;
        }

        Situation highestPrioritySituation = situations.stream()
            .max(Comparator.comparing(Situation::getPriority))
            .orElse(null);

        if (highestPrioritySituation == null) {
            return null;
        }
        
        if (highestPrioritySituation.getPriority() >= 500) {
            // [核心修正 3] 移除此处重复打印的日志语句
            // System.out.println("STRATEGY FACTORY: Highest priority is an URGENT situation. Creating emergency strategy for " + highestPrioritySituation.getType());
            
            switch (highestPrioritySituation.getType()) {
                case CROSSING_GIVE_WAY:
                    return new UrgentCrossingGiveWayHandler();
                case HEAD_ON: 
                    return new UrgentHeadOnHandler();
                case OVERTAKING:
                    return new UrgentOvertakingHandler();
                case CROSSING_STAND_ON:
                    return new UrgentStandOnHandler();
                default:
                    return new UrgentHeadOnHandler();
            }
        }

        switch (highestPrioritySituation.getType()) {
            case HEAD_ON:
                return new HeadOnStrategy();
            case CROSSING_GIVE_WAY:
                return new CrossingGiveWayStrategy();
            case OVERTAKING:
                return new OvertakingStrategy();
            case CROSSING_STAND_ON:
                return new StandOnStrategy();
            default:
                return null;
        }
    }
}