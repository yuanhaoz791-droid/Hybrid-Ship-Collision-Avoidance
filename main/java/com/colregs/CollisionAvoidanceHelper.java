package com.colregs;

import com.colregs.utils.Vector2;

public class CollisionAvoidanceHelper {

    private static final double KNOTS_TO_MPS = 0.514444;

    public static void updateSituationalAwareness(Ship ownShip, Ship targetShip) {
        // ... (此方法代码不变，故省略)
        double vo = ownShip.getSpeed() * KNOTS_TO_MPS;
        double vt = targetShip.getSpeed() * KNOTS_TO_MPS;
        double vox = vo * Math.sin(Math.toRadians(ownShip.getCourse()));
        double voy = vo * Math.cos(Math.toRadians(ownShip.getCourse()));
        double vtx = vt * Math.sin(Math.toRadians(targetShip.getCourse()));
        double vty = vt * Math.cos(Math.toRadians(targetShip.getCourse()));
        double rpx = targetShip.getX() - ownShip.getX();
        double rpy = targetShip.getY() - ownShip.getY();
        double rvx = vtx - vox;
        double rvy = vty - voy;
        double distance = Math.sqrt(rpx * rpx + rpy * rpy);
        ownShip.setDistanceToTarget(distance);
        targetShip.setDistanceToTarget(distance);
        double trueBearing = Math.toDegrees(Math.atan2(rpx, rpy));
        if (trueBearing < 0) {
            trueBearing += 360;
        }
        double relativeBearing = trueBearing - ownShip.getHeading();
        if (relativeBearing < -180) {
            relativeBearing += 360;
        }
        if (relativeBearing > 180) {
            relativeBearing -= 360;
        }
        ownShip.setRelativeBearing(relativeBearing);
        double rv_squared = rvx * rvx + rvy * rvy;
        if (rv_squared < 0.001) {
            ownShip.setTcpa(Double.POSITIVE_INFINITY);
            ownShip.setDcpa(distance);
        } else {
            double tcpa = -(rpx * rvx + rpy * rvy) / rv_squared;
            ownShip.setTcpa(tcpa);
            double dcpa_x = rpx + rvx * tcpa;
            double dcpa_y = rpy + rvy * tcpa;
            double dcpa = Math.sqrt(dcpa_x * dcpa_x + dcpa_y * dcpa_y);
            ownShip.setDcpa(dcpa);
        }
        targetShip.setDcpa(ownShip.getDcpa());
        targetShip.setTcpa(ownShip.getTcpa());
    }

    private static double angleBetween(Vector2 v1, Vector2 v2) {
        // ... (此方法代码不变，故省略)
        double dot = Vector2.dot(v1, v2);
        double mag = Vector2.abs(v1) * Vector2.abs(v2);
        if (mag < 1e-6) return 0;
        return Math.toDegrees(Math.acos(Math.max(-1.0, Math.min(1.0, dot / mag))));
    }

    public static boolean isHeadOnSituation(Ship ownShip, Ship targetShip) {
        // ... (此方法代码不变，故省略)
        Vector2 ownVel = ownShip.getVelocityVector();
        Vector2 targetVel = targetShip.getVelocityVector();
        Vector2 relPos = Vector2.subtract(targetShip.getPositionVector(), ownShip.getPositionVector());
        if (angleBetween(ownVel, Vector2.negate(targetVel)) > 30) return false;
        double angleOwnToTarget = angleBetween(ownVel, relPos);
        double angleTargetToOwn = angleBetween(targetVel, Vector2.negate(relPos));
        return angleOwnToTarget < 15 && angleTargetToOwn < 15;
    }

    // ========================= [核心修正] =========================
    /**
     * [重构] 判断本船（ownShip）是否正在追越目标船（targetShip）。
     * 此版本修复了旧逻辑的缺陷，严格按照COLREGs的定义进行判断。
     * @param ownShip   追越船
     * @param targetShip 被追越船
     * @return 如果是追越局面，则返回 true
     */
    public static boolean isOvertakingSituation(Ship ownShip, Ship targetShip) {
        // 条件1: 追越船的速度必须显著快于被追越船
        if (ownShip.getSpeed() <= targetShip.getSpeed() + 2.0) {
            return false;
        }

        // 条件2: 从被追越船（targetShip）的视角看，追越船（ownShip）必须在其船尾135度的扇区内。
        // 该扇区由船尾向两侧各延伸 67.5 度。
        // (180 - 67.5 = 112.5度, 180 + 67.5 = 247.5度)

        // 2a. 计算从 targetShip 指向 ownShip 的向量
        Vector2 relPosVec = Vector2.subtract(ownShip.getPositionVector(), targetShip.getPositionVector());

        // 2b. 计算 ownShip 相对于 targetShip 的真方位
        double trueBearingOfOwnShip = (Math.toDegrees(Math.atan2(relPosVec.x, relPosVec.y)) + 360) % 360;

        // 2c. 计算 ownShip 相对于 targetShip 航向的相对方位
        double relativeBearingFromTarget = (trueBearingOfOwnShip - targetShip.getCourse() + 360) % 360;

        // 2d. 检查相对方位是否落在 (112.5, 247.5) 这个区间内
        return relativeBearingFromTarget > 112.5 && relativeBearingFromTarget < 247.5;
    }
    // =============================================================
    
    public static double predictFutureDcpa(Vector2 ownShipPos, Vector2 ownShipVel, Vector2 targetShipPos, Vector2 targetShipVel) {
        // ... (此方法代码不变，故省略)
        Vector2 rPos = Vector2.subtract(targetShipPos, ownShipPos);
        Vector2 rVel = Vector2.subtract(targetShipVel, ownShipVel);
        double rVelSq = Vector2.absSq(rVel);
        if (rVelSq < 1e-6) {
            return Vector2.abs(rPos);
        }
        double tcpa = -Vector2.dot(rPos, rVel) / rVelSq;
        if (tcpa < 0) {
            return Double.POSITIVE_INFINITY;
        }
        Vector2 futureRPos = Vector2.add(rPos, Vector2.multiply(rVel, tcpa));
        return Vector2.abs(futureRPos);
    }

    public static double predictFutureTcpa(Vector2 ownShipPos, Vector2 ownShipVel, Vector2 targetShipPos, Vector2 targetShipVel) {
        // ... (此方法代码不变，故省略)
        Vector2 rPos = Vector2.subtract(targetShipPos, ownShipPos);
        Vector2 rVel = Vector2.subtract(targetShipVel, ownShipVel);
        double rVelSq = Vector2.absSq(rVel);
        if (rVelSq < 1e-6) {
            return Double.POSITIVE_INFINITY;
        }
        return -Vector2.dot(rPos, rVel) / rVelSq;
    }
}