package com.colregs.ppo;

import com.colregs.Ship;
import com.colregs.utils.Vector2;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.ServerSocket;
import java.net.Socket;

public class PPOAgent {

    private static PPOAgent instance;
    private double lastStepReward = 0.0;
    
    private ServerSocket serverSocket;
    private Socket clientSocket;
    private PrintWriter out;
    private BufferedReader in;
    private static final int PORT = 5000;
    private boolean isConnected = false;

    private PPOAgent() {}

    public static PPOAgent getInstance() {
        if (instance == null) {
            instance = new PPOAgent();
        }
        return instance;
    }

    public boolean isConnected() {
        return isConnected;
    }

    public void reportReward(double reward) {
        this.lastStepReward = reward;
    }
    
    public double getLastStepReward() {
        return this.lastStepReward;
    }

    /**
     * 获取强化学习动作的核心方法。
     * [修正逻辑]：增加了在回合结束时对 RewardCalculator 的重置。
     */
    public double getAction(Ship ownShip, Ship targetShip, Vector2 goalPoint, String rewardConfigID, boolean isTerminal) {
        
        if (!isConnected) {
            initServer();
        }

        if (!isConnected) {
            return getDummyFallbackAction(ownShip, goalPoint);
        }

        try {
            // 1. 发送状态给 Python
            String stateMsg = buildStateString(ownShip, targetShip, goalPoint, rewardConfigID, isTerminal);
            out.println(stateMsg);
            
            // [核心修正]：如果是终止状态，通知 Java 端重置奖励计算器的记忆
            // 这样下一回合开始时，第一步的位移奖励不会因为跨回合的坐标差而爆炸
            if (isTerminal) {
                RewardCalculator.reset(); 
                // System.out.println(">>> PPOAgent: Episode Terminal. RewardCalculator state reset.");
                return 0.0; // 终止状态不需要接收动作，直接返回
            }
            
            // 2. 接收 Python 返回的舵角动作 (仅在非终止状态下等待)
            String actionStr = in.readLine();
            
            if (actionStr == null) {
                System.out.println("Connection closed by Python client.");
                stopServer();
                return getDummyFallbackAction(ownShip, goalPoint);
            }

            return Double.parseDouble(actionStr);

        } catch (Exception e) {
            System.err.println("Error during PPO communication: " + e.getMessage());
            stopServer();
            return getDummyFallbackAction(ownShip, goalPoint);
        }
    }

    private void initServer() {
        try {
            System.out.println(">>> PPOAgent: Waiting for Python client on port " + PORT + "...");
            serverSocket = new ServerSocket(PORT);
            clientSocket = serverSocket.accept();
            out = new PrintWriter(clientSocket.getOutputStream(), true);
            in = new BufferedReader(new InputStreamReader(clientSocket.getInputStream()));
            isConnected = true;
            System.out.println(">>> PPOAgent: Python client connected!");
        } catch (IOException e) {
            System.err.println(">>> PPOAgent: Failed to start server. " + e.getMessage());
            isConnected = false;
        }
    }

    public void stopServer() {
        try {
            if (out != null) out.close();
            if (in != null) in.close();
            if (clientSocket != null) clientSocket.close();
            if (serverSocket != null) serverSocket.close();
        } catch (IOException e) {
            e.printStackTrace();
        } finally {
            isConnected = false;
            serverSocket = null;
            clientSocket = null;
            System.out.println(">>> PPOAgent: Server stopped.");
        }
    }

    private String buildStateString(Ship own, Ship target, Vector2 goal, String configID, boolean isTerminal) {
        StringBuilder sb = new StringBuilder();
        sb.append(own.getX()).append(",");
        sb.append(own.getY()).append(",");
        sb.append(own.getSpeed()).append(",");
        sb.append(own.getCourse()).append(",");
        sb.append(own.getRudderAngle()).append(",");
        sb.append(target.getX()).append(",");
        sb.append(target.getY()).append(",");
        sb.append(target.getSpeed()).append(",");
        sb.append(target.getCourse()).append(",");
        sb.append(goal.x).append(",");
        sb.append(goal.y).append(",");
        sb.append(this.lastStepReward).append(",");
        sb.append(isTerminal ? 1.0 : 0.0).append(",");
        sb.append(configID); 
        return sb.toString();
    }

    private double getDummyFallbackAction(Ship ownShip, Vector2 goalPoint) {
        double dx = goalPoint.x - ownShip.getX();
        double dy = goalPoint.y - ownShip.getY();
        double targetCourse = (Math.toDegrees(Math.atan2(dx, dy)) + 360) % 360;
        double currentCourse = ownShip.getCourse();
        double error = targetCourse - currentCourse;
        while (error <= -180) error += 360;
        while (error > 180) error -= 360;
        double simulatedRudder = error * 1.5; 
        return Math.max(-35.0, Math.min(35.0, simulatedRudder));
    }
}