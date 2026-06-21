import socket
import numpy as np
from stable_baselines3 import PPO
import time
import os
import subprocess
import atexit
import sys

# ==============================================================================
# 配置区域
# ==============================================================================
# [修改] 目标场景名称
SCENARIO_NAME = "urgent_crossing_standon" 

# 自动寻找模型逻辑
BASE_LOG_DIR = os.path.join("training_logs", SCENARIO_NAME)
MODEL_FILENAME = f"ppo_model_{SCENARIO_NAME}.zip"

if not os.path.exists(BASE_LOG_DIR):
    print(f"[错误] 找不到训练日志目录: {BASE_LOG_DIR}")
    MODEL_PATH = os.path.join(BASE_LOG_DIR, MODEL_FILENAME)
else:
    subdirs = [d for d in os.listdir(BASE_LOG_DIR) if os.path.isdir(os.path.join(BASE_LOG_DIR, d)) and d.startswith("run_")]
    if subdirs:
        subdirs.sort(reverse=True)
        latest_run_dir = os.path.join(BASE_LOG_DIR, subdirs[0])
        MODEL_PATH = os.path.join(latest_run_dir, MODEL_FILENAME)
        print(f">>> 自动定位到最新模型: {latest_run_dir}")
    else:
        MODEL_PATH = os.path.join(BASE_LOG_DIR, MODEL_FILENAME)
        print(f">>> 未发现时间戳文件夹，尝试加载根目录模型: {BASE_LOG_DIR}")

# [修改] 类映射字典，添加新场景
JAVA_MAIN_CLASS_MAP = {
    "headon": "com.colregs.scenarios.normal.ScenarioHeadOn",
    "crossing_giveway": "com.colregs.scenarios.normal.ScenarioCrossingGiveWay",
    "overtaking": "com.colregs.scenarios.normal.ScenarioOvertaking",
    "crossing_standon": "com.colregs.scenarios.normal.ScenarioCrossingStandOn",
    "urgent_headon": "com.colregs.scenarios.special.ScenarioUrgentHeadOn",
    # [新增] 紧迫左交叉直航船映射
    "urgent_crossing_standon": "com.colregs.scenarios.special.ScenarioUrgentCrossingStandOn",
}

if os.name == 'nt':
    SEPARATOR = ';'
    JAVA_CLASSPATH = f"target/classes{SEPARATOR}target/dependency/*"
else:
    SEPARATOR = ':'
    JAVA_CLASSPATH = f"target/classes{SEPARATOR}target/dependency/*"

# ==============================================================================
# 辅助函数
# ==============================================================================
def process_observation(raw_values):
    obs = np.zeros(13, dtype=np.float32)
    obs[0] = raw_values[0] / 10000.0   # Own X
    obs[1] = raw_values[1] / 10000.0   # Own Y
    obs[2] = raw_values[2] / 20.0      # Speed
    
    course_rad = np.radians(raw_values[3])
    obs[3] = np.sin(course_rad)
    obs[4] = np.cos(course_rad)
    
    obs[5] = raw_values[4] / 35.0      # Rudder
    obs[6] = raw_values[5] / 10000.0   # Target X
    obs[7] = raw_values[6] / 10000.0   # Target Y
    obs[8] = raw_values[7] / 20.0      # Target Speed
    
    t_course_rad = np.radians(raw_values[8])
    obs[9] = np.sin(t_course_rad)
    obs[10] = np.cos(t_course_rad)
    
    obs[11] = raw_values[9] / 10000.0  # Goal X
    obs[12] = raw_values[10] / 10000.0 # Goal Y
    return obs

# ==============================================================================
# 进程管理
# ==============================================================================
java_process = None
sock = None
conn_file = None

def start_java_simulation():
    global java_process
    scenario_key = SCENARIO_NAME.lower()
    
    if scenario_key not in JAVA_MAIN_CLASS_MAP:
        print(f"错误: 未知的场景名称 '{scenario_key}'")
        sys.exit(1)
        
    java_main_class = JAVA_MAIN_CLASS_MAP[scenario_key]
    print(f"\n--- 启动Java仿真场景: {java_main_class} ---")
    
    cmd = ["java", "-cp", JAVA_CLASSPATH, java_main_class, SCENARIO_NAME]
    try:
        java_process = subprocess.Popen(cmd)
        time.sleep(5) 
    except Exception as e:
        print(f"启动Java失败: {e}")
        sys.exit(1)

def cleanup_processes():
    global java_process, sock, conn_file
    if conn_file: conn_file.close()
    if sock: sock.close()
    if java_process and java_process.poll() is None:
        java_process.terminate()

# ==============================================================================
# 主循环
# ==============================================================================
def main():
    global sock, conn_file
    atexit.register(cleanup_processes)

    if not os.path.exists(MODEL_PATH):
        print(f"[错误] 找不到模型文件: {MODEL_PATH}")
        print("请检查是否已完成训练。")
        return

    print(f"--- 加载 13 维观测模型进行推理: {MODEL_PATH} ---")
    try:
        model = PPO.load(MODEL_PATH)
    except Exception as e:
        print(f"加载模型失败: {e}")
        return

    start_java_simulation()

    host, port = 'localhost', 5000
    try:
        sock = socket.socket(socket.AF_INET, socket.SOCK_STREAM)
        sock.connect((host, port))
        conn_file = sock.makefile('rw')
        print("连接成功！")
    except Exception as e:
        print(f"连接失败: {e}")
        return

    print("--- 仿真开始 ---")
    try:
        while True:
            line = conn_file.readline()
            if not line: break
            
            parts = line.strip().split(',')
            raw_values = [float(x) for x in parts[:11]]
            is_terminal = float(parts[12]) > 0.5
            
            if is_terminal:
                print("接收到终止信号，仿真正常结束。")
                break
            
            observation = process_observation(raw_values)
            action, _ = model.predict(observation, deterministic=True)
            rudder_angle = np.clip(float(action[0]) * 35.0, -35.0, 35.0)

            conn_file.write(f"{rudder_angle}\n")
            conn_file.flush()

    except Exception as e:
        print(f"仿真循环中发生错误: {e}")

    print("--- 仿真结束 ---")

if __name__ == "__main__":
    main()