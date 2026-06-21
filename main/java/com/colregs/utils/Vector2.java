// 文件位置: src/main/java/orca/Vector2.java
package com.colregs.utils;

public class Vector2 {
    public double x;
    public double y;

    public Vector2() {
        this.x = 0.0;
        this.y = 0.0;
    }

    public Vector2(double x, double y) {
        this.x = x;
        this.y = y;
    }

    public static Vector2 subtract(Vector2 a, Vector2 b) {
        return new Vector2(a.x - b.x, a.y - b.y);
    }

    public static Vector2 add(Vector2 a, Vector2 b) {
        return new Vector2(a.x + b.x, a.y + b.y);
    }

    public static Vector2 multiply(Vector2 a, double s) {
        return new Vector2(a.x * s, a.y * s);
    }
    
    public static Vector2 multiply(double s, Vector2 a) {
        return new Vector2(a.x * s, a.y * s);
    }

    public static Vector2 negate(Vector2 a) {
        return new Vector2(-a.x, -a.y);
    }
    
    public static double absSq(Vector2 a) {
        return a.x * a.x + a.y * a.y;
    }
    
    public static double abs(Vector2 a) {
        return Math.sqrt(absSq(a));
    }
    
    public static double det(Vector2 a, Vector2 b) {
        return a.x * b.y - a.y * b.x;
    }

    public static Vector2 normalize(Vector2 a) {
        double mag = abs(a);
        if (mag > 0) {
            return new Vector2(a.x / mag, a.y / mag);
        }
        return new Vector2(0, 0);
    }

    public static double dot(Vector2 a, Vector2 b) {
        return a.x * b.x + a.y * b.y;
    }

    @Override
    public String toString() {
        return String.format("Vector2(x=%.2f, y=%.2f)", x, y);
    }
}