import socket
import numpy as np
import gymnasium as gym
from gymnasium import spaces
from stable_baselines3 import PPO
from stable_baselines3.common.monitor import Monitor
import time
import os
import subprocess
import atexit
import sys
# import shutil # 不再需要暴力删除文件夹
from datetime import datetime # [新增] 用于生成时间戳

# ==============================================================================
# 配置区域
# ==============================================================================
SCENARIO_NAME = "urgent_crossing_standon"
JAVA_MAIN_CLASS = "com.colregs.TrainingRunner"

if os.name == 'nt':
    SEPARATOR = ';'
    JAVA_CLASSPATH = f"target/classes{SEPARATOR}target/dependency/*"
else:
    SEPARATOR = ':'
    JAVA_CLASSPATH = f"target/classes{SEPARATOR}target/dependency/*"

# ==============================================================================
# 自定义环境类 (学术增强版)
# ==============================================================================
class ShipEnv(gym.Env):
    def __init__(self, host='localhost', port=5000):
        super(ShipEnv, self).__init__()
        # 动作空间：舵角归一化 [-1, 1]
        self.action_space = spaces.Box(low=-1.0, high=1.0, shape=(1,), dtype=np.float32)
        
        # 观测空间：13维 (坐标/速度归一化 + 航向Sin/Cos编码)
        self.observation_space = spaces.Box(low=-2.0, high=2.0, shape=(13,), dtype=np.float32)
        
        self.host = host
        self.port = port
        self.sock = None
        self.conn_file = None

    def connect(self):
        max_retries = 20
        for i in range(max_retries):
            try:
                self.sock = socket.socket(socket.AF_INET, socket.SOCK_STREAM)
                self.sock.connect((self.host, self.port))
                self.conn_file = self.sock.makefile('rw') 
                print(">>> Connected to Java Environment!")
                return
            except:
                time.sleep(2)
        raise TimeoutError("Java connection failed.")

    def _process_obs(self, raw_values):
        """核心：观测值归一化与特征工程"""
        obs = np.zeros(13, dtype=np.float32)
        # 1. 位置归一化
        obs[0] = raw_values[0] / 10000.0   # Own X
        obs[1] = raw_values[1] / 10000.0   # Own Y
        # 2. 速度归一化
        obs[2] = raw_values[2] / 20.0      
        # 3. 航向编码
        course_rad = np.radians(raw_values[3])
        obs[3] = np.sin(course_rad)
        obs[4] = np.cos(course_rad)
        # 4. 舵角归一化
        obs[5] = raw_values[4] / 35.0
        # 5. 目标船信息归一化
        obs[6] = raw_values[5] / 10000.0   # Target X
        obs[7] = raw_values[6] / 10000.0   # Target Y
        obs[8] = raw_values[7] / 20.0
        t_course_rad = np.radians(raw_values[8])
        obs[9] = np.sin(t_course_rad)
        obs[10] = np.cos(t_course_rad)
        # 6. 目标点归一化
        obs[11] = raw_values[9] / 10000.0  # Goal X
        obs[12] = raw_values[10] / 10000.0 # Goal Y
        return obs

    def reset(self, seed=None, options=None):
        super().reset(seed=seed)
        if self.sock is None: self.connect()
        obs_raw, _ = self._read_from_java()
        return self._process_obs(obs_raw), {}

    def step(self, action):
        rudder = np.clip(float(action[0]) * 35.0, -35.0, 35.0)
        try:
            self.conn_file.write(f"{rudder}\n")
            self.conn_file.flush()
        except:
            return self.reset()[0], 0, True, False, {}

        obs_raw, info = self._read_from_java()
        
        # 奖励限幅
        reward = np.clip(info['reward'], -15.0, 15.0)
        
        return self._process_obs(obs_raw), reward, info['done'], False, info

    def _read_from_java(self):
        try:
            line = self.conn_file.readline()
            if not line: return np.zeros(11), {'reward': 0, 'done': True}
            parts = line.strip().split(',')
            vals = [float(x) for x in parts[:13]]
            return np.array(vals[:11]), {'reward': vals[11], 'done': bool(vals[12] > 0.5)}
        except:
            return np.zeros(11), {'reward': 0, 'done': True}

    def close(self):
        if self.conn_file: self.conn_file.close()
        if self.sock: self.sock.close()
        self.sock = None

# ==============================================================================
# 进程管理与主训练逻辑
# ==============================================================================
java_process = None

def start_java():
    global java_process
    # 启动命令
    cmd = ["java", "-cp", JAVA_CLASSPATH, JAVA_MAIN_CLASS, SCENARIO_NAME]
    java_process = subprocess.Popen(cmd)
    time.sleep(8)

def cleanup():
    if java_process: java_process.terminate()

def main():
    atexit.register(cleanup)
    
    # ------------------------------------------------------------------
    # [修改开始]：创建带时间戳的独立保存文件夹，不再删除旧模型
    # ------------------------------------------------------------------
    
    # 1. 基础路径：./training_logs/Overtaking
    base_dir = f"./training_logs/{SCENARIO_NAME}"
    
    # 2. 生成时间戳：例如 "run_20231027_153022"
    timestamp = datetime.now().strftime("run_%Y%m%d_%H%M%S")
    
    # 3. 拼接当前次训练的专属路径：./training_logs/Overtaking/run_2023...
    current_run_dir = os.path.join(base_dir, timestamp)
    
    # 4. 创建文件夹 (exist_ok=True 只是为了保险，实际上因为有时间戳几乎不会重复)
    os.makedirs(current_run_dir, exist_ok=True)
    
    print(f">>> Log Directory Created: {current_run_dir}")
    # ------------------------------------------------------------------
    # [修改结束]
    # ------------------------------------------------------------------

    start_java()
    
    env = ShipEnv()
    # 将 Monitor (记录训练曲线csv) 指向当前次专属文件夹
    env = Monitor(env, current_run_dir)
    
    # PPO 超参数
    model = PPO(
        "MlpPolicy", 
        env, 
        verbose=1,
        learning_rate=1e-4,       
        n_steps=3048,
        batch_size=350,           
        n_epochs=10,
        gamma=0.99,               
        gae_lambda=0.95,
        clip_range=0.2,
        ent_coef=0.015,            
        tensorboard_log=current_run_dir # Tensorboard 日志也放在这里
    )
    
    print(f"--- Training Started: {SCENARIO_NAME} ---")
    try:
        model.learn(total_timesteps=1800000)
        # 保存模型到专属文件夹
        save_path = os.path.join(current_run_dir, f"ppo_model_{SCENARIO_NAME}")
        model.save(save_path)
        print(f">>> Model Saved to: {save_path}.zip")
    except KeyboardInterrupt:
        save_path = os.path.join(current_run_dir, "interrupted_model")
        model.save(save_path)
        print(f">>> Interrupted. Model Saved to: {save_path}.zip")
    finally:
        env.close()

if __name__ == "__main__":
    main()