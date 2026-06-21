// 同样，包名必须是 com.colregs.ship
package com.colregs;

/**
 * Represents the environmental conditions of the simulation.
 * This is also a "Fact" for the Drools engine. It allows rules to check,
 * for example, if visibility is restricted.
 */
public class Environment {

    /**
     * An 'enum' is a special Java type that represents a group of constants.
     * Using an enum for visibility is much safer than using a String, as it prevents typos.
     * (枚举是一种特殊的Java类型，它代表一组常量。用它来表示能见度比用字符串更安全，因为它能防止拼写错误)
     */
    public enum Visibility {
        GOOD,           // Good visibility, COLREGs Section II applies (互见中的规则适用)
        RESTRICTED      // Restricted visibility, COLREGs Section III applies (能见度不良时的规则适用)
    }

    private Visibility visibility; // The current visibility condition.

    /**
     * Constructor to create an Environment object.
     * @param visibility The initial visibility for the simulation.
     */
    public Environment(Visibility visibility) {
        this.visibility = visibility;
    }

    // --- Getters and Setters ---
    public Visibility getVisibility() {
        return visibility;
    }

    public void setVisibility(Visibility visibility) {
        this.visibility = visibility;
    }
}