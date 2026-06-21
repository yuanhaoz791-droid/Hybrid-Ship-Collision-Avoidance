// 文件位置: src/main/java/com/colregs/ReasoningLogger.java (FINAL CORRECTED VERSION)
package com.colregs;

import org.kie.api.event.rule.AfterMatchFiredEvent;
import org.kie.api.event.rule.DefaultAgendaEventListener;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.stream.Collectors;

/**
 * A custom Drools event listener that logs the reasoning process to a file.
 * It listens for rules being fired and records which rule was activated,
 * and what the state of the key objects was.
 */
public class ReasoningLogger extends DefaultAgendaEventListener {

    private PrintWriter writer;
    private static final DateTimeFormatter dtf = DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm:ss");
    private double currentTime; // To log the simulation time

    /**
     * Constructor. Creates or opens the specified log file.
     * @param logFilePath Path to the log file.
     * @throws IOException If the file cannot be opened.
     */
    public ReasoningLogger(String logFilePath) throws IOException {
        // 'false' means we overwrite the file for each new simulation run.
        this.writer = new PrintWriter(new FileWriter(logFilePath, false));
        writer.println("===================================================");
        writer.println("      Drools Reasoning Process Log");
        writer.println("===================================================");
        writer.println("Log started at: " + dtf.format(LocalDateTime.now()));
        writer.println();
        writer.flush();
    }
    
    /**
     * Sets the current simulation time to be included in log entries.
     * @param time The current time in the simulation (in seconds).
     */
    public void setCurrentTime(double time) {
        this.currentTime = time;
    }

    /**
     * This method is automatically called by the Drools engine right AFTER a rule is fired.
     * This is where we capture and log the reasoning step.
     * @param event The event object containing details about the fired rule.
     */
    @Override
    public void afterMatchFired(AfterMatchFiredEvent event) {
        String ruleName = event.getMatch().getRule().getName();

        // Get the objects (Facts) that triggered this rule.
        // This gives us context about the situation.
        String facts = event.getMatch().getObjects().stream()
                .map(obj -> {
                    if (obj instanceof Ship) {
                        // For Ship objects, provide more detailed information
                        Ship s = (Ship) obj;
                        return String.format("Ship[id=%s, risk=%.1f]", s.getId(), s.getFuzzyRiskLevel());
                    }
                    return obj.getClass().getSimpleName();
                })
                .collect(Collectors.joining(", "));

        // Find the ActionIntent created by the rule for detailed logging.
        String actionDetail = "N/A";
        for (Object obj : event.getMatch().getObjects()) {
            if (obj instanceof ActionIntent) {
                actionDetail = obj.toString();
                break;
            }
        }

        // Format the log entry in a clear, human-readable way.
        // This part is corrected to ensure format specifiers match the arguments.
        String logEntry = String.format(
            "---------------------------------------------------\n" +
            "[Sim Time: %.1fs] | [Real Time: %s]\n" +
            "RULE FIRED: '%s'\n\n" +
            "SITUATION:\n" +
            "  - The rule's conditions were met by the following facts: [%s]\n\n" +
            "CONCLUSION & ACTION:\n" +
            "  - The system has concluded that the appropriate action is: '%s'\n" +
            "  - This aligns with the 'early, large, clear' (早大宽清) principle for effective collision avoidance.\n" +
            "---------------------------------------------------\n",
            this.currentTime,                 // Corresponds to %.1fs
            dtf.format(LocalDateTime.now()), // Corresponds to the first %s (Real Time)
            ruleName,                        // Corresponds to the second %s (RULE FIRED)
            facts,                           // Corresponds to the third %s (facts)
            actionDetail                     // Corresponds to the fourth %s (action is)
        );

        System.out.print(logEntry); // Also print to console for real-time feedback
        writer.println(logEntry);
        writer.flush(); // Ensure the entry is written to the file immediately
    }

    /**
     * Closes the log file writer. This should be called at the end of the simulation.
     */
    public void close() {
        if (writer != null) {
            writer.println("Log finished at: " + dtf.format(LocalDateTime.now()));
            writer.println("==================== END OF LOG ====================");
            writer.close();
        }
    }
}