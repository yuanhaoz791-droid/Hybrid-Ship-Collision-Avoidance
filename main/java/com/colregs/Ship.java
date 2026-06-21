package com.colregs;

import com.colregs.utils.Vector2;

public class Ship {

    // --- Inherent & Static Properties ---
    private String id;
    private boolean isPowerDriven = true;
    private final double K = 0.12;
    private final double T = 160.0;
    private final double MAX_RUDDER_ANGLE = 35.0;
    private final double MAX_ACCELERATION_KPS = 0.05;
    private final double MAX_DECELERATION_KPS = 0.1;

    // --- Dynamic State Properties ---
    private double x, y, speed, course, heading, rateOfTurn, rudderAngle;
    private double currentTime = 0.0;
    private double integralError = 0.0;

    // --- Target State Properties ---
    private double targetCourse, targetSpeed;
    
    // 标记当前是否由 RL 直接控制舵角
    private boolean isUnderDirectControl = false;
    private double directRudderCommand = 0.0;

    // --- Situational Awareness ---
    private double distanceToTarget, relativeBearing, dcpa, tcpa, fuzzyRiskLevel;
    private boolean isManeuvering = false;

    public static class FutureState {
        public Vector2 position;
        public Vector2 velocity;
        public FutureState(Vector2 position, Vector2 velocity) { this.position = position; this.velocity = velocity; }
    }

    public Ship(String id, double x, double y, double speed, double course, double length) {
        this.id = id;
        this.x = x;
        this.y = y;
        this.speed = speed;
        this.course = course;
        this.heading = course;
        this.targetCourse = course;
        this.targetSpeed = speed;
        this.rateOfTurn = 0.0;
        this.rudderAngle = 0.0;
        this.fuzzyRiskLevel = 0.0;
    }

    public void setDirectRudderCommand(double rudderAngle) {
        this.isUnderDirectControl = true;
        this.directRudderCommand = Math.max(-MAX_RUDDER_ANGLE, Math.min(MAX_RUDDER_ANGLE, rudderAngle));
    }

    public void setTargetCourse(double targetCourse) { 
        this.isUnderDirectControl = false; 
        this.targetCourse = normalizeAngle360(targetCourse); 
        this.integralError = 0.0; 
    }

    public void updateState(double timeStep) {
        this.currentTime += timeStep;
        
        if (this.isUnderDirectControl) {
            double maxRudderRate = 5.0; 
            double rudderChange = this.directRudderCommand - this.rudderAngle;
            rudderChange = Math.max(-maxRudderRate * timeStep, Math.min(maxRudderRate * timeStep, rudderChange));
            this.rudderAngle += rudderChange;
        } else {
            updateRudderAnglePID(timeStep);
        }
        
        double rateOfTurn_dot = (K * this.rudderAngle - this.rateOfTurn) / T;
        this.rateOfTurn += rateOfTurn_dot * timeStep;
        this.course = normalizeAngle360(this.course + this.rateOfTurn * timeStep);
        this.heading = this.course;

        double speedDifference = this.targetSpeed - this.speed;
        if (speedDifference > 0) {
            this.speed += Math.min(MAX_ACCELERATION_KPS * timeStep, speedDifference);
        } else if (speedDifference < 0) {
            this.speed -= Math.min(MAX_DECELERATION_KPS * timeStep, -speedDifference);
        }

        double speedMps = this.speed * 0.514444;
        this.x += speedMps * Math.sin(Math.toRadians(this.course)) * timeStep;
        this.y += speedMps * Math.cos(Math.toRadians(this.course)) * timeStep;
    }

    private void updateRudderAnglePID(double timeStep) {
        double courseError = normalizeAngle180(this.targetCourse - this.course);
        double p_gain = 0.15;
        double i_gain = 0.0005;
        double d_gain = 15.0;
        double p_rudder = courseError * p_gain;
        this.integralError += courseError * timeStep;
        double maxIntegralError = 50.0;
        this.integralError = Math.max(-maxIntegralError, Math.min(maxIntegralError, this.integralError));
        double i_rudder = this.integralError * i_gain;
        double d_rudder = -this.rateOfTurn * d_gain;
        double desiredRudderAngle = p_rudder + i_rudder + d_rudder;
        
        double maxRudderRate = 5.0;
        double rudderChange = desiredRudderAngle - this.rudderAngle;
        rudderChange = Math.max(-maxRudderRate * timeStep, Math.min(maxRudderRate * timeStep, rudderChange));
        this.rudderAngle += rudderChange;
        this.rudderAngle = Math.max(-MAX_RUDDER_ANGLE, Math.min(MAX_RUDDER_ANGLE, this.rudderAngle));
    }

    public FutureState predictState(double targetCourseCmd, double targetSpeedCmd, double time) { double speedMps = targetSpeedCmd * 0.514444; double courseRad = Math.toRadians(targetCourseCmd); double vx = speedMps * Math.sin(courseRad); double vy = speedMps * Math.cos(courseRad); Vector2 velocity = new Vector2(vx, vy); double futureX = this.x + vx * time; double futureY = this.y + vy * time; Vector2 position = new Vector2(futureX, futureY); return new FutureState(position, velocity); }
    public String getShipType() { return this.isPowerDriven ? "Power-driven" : "Non-power-driven"; }
    private double normalizeAngle180(double angle) { while (angle <= -180) angle += 360; while (angle > 180) angle -= 360; return angle; }
    private double normalizeAngle360(double angle) { return (angle % 360 + 360) % 360; }
    public Vector2 getPositionVector() { return new Vector2(this.x, this.y); }
    public Vector2 getVelocityVector() { double speedMps = this.speed * 0.514444; double courseRad = Math.toRadians(this.course); return new Vector2(speedMps * Math.sin(courseRad), speedMps * Math.cos(courseRad)); }
    public double getCurrentTime() { return this.currentTime; }
    public boolean isManeuvering() { return isManeuvering; }
    public void setIsManeuvering(boolean isManeuvering) { this.isManeuvering = isManeuvering; }
    public void setTargetSpeed(double targetSpeed) { this.targetSpeed = Math.max(0, targetSpeed); }
    public String getId() { return id; }
    public double getX() { return x; }
    public double getY() { return y; }
    public double getSpeed() { return speed; }
    public double getCourse() { return course; }
    public void setFuzzyRiskLevel(double fuzzyRiskLevel) { this.fuzzyRiskLevel = fuzzyRiskLevel; }
    public void setDistanceToTarget(double d) { this.distanceToTarget = d; }
    public void setRelativeBearing(double b) { this.relativeBearing = b; }
    public void setDcpa(double d) { this.dcpa = d; }
    public void setTcpa(double t) { this.tcpa = t; }
    public double getHeading() { return heading; }
    public double getDistanceToTarget() { return distanceToTarget; }
    public double getRelativeBearing() { return relativeBearing; }
    public double getDcpa() { return dcpa; }
    public double getTcpa() { return tcpa; }
    public double getFuzzyRiskLevel() { return fuzzyRiskLevel; }
    public double getTargetCourse() { return targetCourse; }
    public double getTargetSpeed() { return targetSpeed; }
    public boolean isPowerDriven() { return isPowerDriven; }
    
    // ================== [补充 Getter] ==================
    public double getRudderAngle() { return rudderAngle; }
    public double getRateOfTurn() { return rateOfTurn; } // [新增]
}