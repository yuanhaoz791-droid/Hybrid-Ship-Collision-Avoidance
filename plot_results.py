import pandas as pd
import matplotlib.pyplot as plt
import os
import numpy as np

# 配置区域
TARGET_SCENARIO = "urgent_crossing_standon"

def plot_training_results():
    # 基础路径：./training_logs/Overtaking
    base_dir = os.path.join('./training_logs', TARGET_SCENARIO)
    
    if not os.path.exists(base_dir):
        print(f"错误: 找不到基础目录 {base_dir}")
        return

    # ---------------------------------------------------------
    # [新增逻辑] 自动寻找最新的 run_xxxx 子文件夹
    # ---------------------------------------------------------
    
    # 获取所有以 "run_" 开头的子目录
    all_subdirs = [d for d in os.listdir(base_dir) if os.path.isdir(os.path.join(base_dir, d)) and d.startswith("run_")]
    
    if all_subdirs:
        # 按名称降序排序（因为时间戳是 YYYYMMDD_HHMMSS 格式，字符串排序即时间排序）
        all_subdirs.sort(reverse=True)
        latest_run = all_subdirs[0]
        
        # 将日志文件夹指向最新的那个子文件夹
        log_folder = os.path.join(base_dir, latest_run)
        print(f">>> 检测到多条训练记录，自动选中最新记录: [{latest_run}]")
    else:
        # 如果没有子文件夹，回退到旧模式（直接读取 base_dir）
        log_folder = base_dir
        print(f">>> 未检测到时间戳子文件夹，尝试读取根目录: {log_folder}")

    # ---------------------------------------------------------

    file_path = os.path.join(log_folder, 'monitor.csv')
    
    if not os.path.exists(file_path):
        print(f"错误: 在 {log_folder} 中找不到 monitor.csv")
        return

    print(f"正在读取日志: {file_path} ...")
    try:
        data = pd.read_csv(file_path, skiprows=1)
    except Exception as e:
        print(f"读取 CSV 失败: {e}")
        return

    if data.empty:
        print("日志文件为空...")
        return

    rewards = data['r'].values
    episodes = np.arange(len(rewards))

    # 窗口平滑
    window_size = 5
    if len(rewards) >= window_size:
        rolling_mean = pd.Series(rewards).rolling(window=window_size).mean()
    else:
        rolling_mean = rewards

    plt.figure(figsize=(12, 6))
    
    # 绘制原始数据
    plt.plot(episodes, rewards, alpha=0.2, color='gray', label='Raw Reward')
    # 绘制平滑曲线
    plt.plot(episodes, rolling_mean, color='red', linewidth=2, label=f'Moving Avg (Window={window_size})')
    
    plt.title(f'Training Progress: {TARGET_SCENARIO}', fontsize=16)
    plt.xlabel('Episodes', fontsize=12)
    plt.ylabel('Total Reward', fontsize=12)
    plt.legend()
    plt.grid(True, which='both', linestyle='--', alpha=0.5)
    
    # 绘制最高分辅助线
    if len(rolling_mean) > window_size:
        max_avg_reward = np.nanmax(rolling_mean)
        plt.axhline(y=max_avg_reward, color='green', linestyle=':', label=f'Peak Avg: {max_avg_reward:.2f}')
        plt.legend()

    plt.tight_layout()
    
    # 图片保存在对应的子文件夹内，避免覆盖
    save_path = os.path.join(log_folder, 'training_curve.png')
    plt.savefig(save_path)
    print(f"曲线图已保存至: {save_path}")
    plt.show()

if __name__ == "__main__":
    plot_training_results()