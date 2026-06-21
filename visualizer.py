import os
import sys
from pathlib import Path

import matplotlib
matplotlib.use('TkAgg')
import matplotlib.transforms as transforms
import pandas as pd
import matplotlib.pyplot as plt
import matplotlib.animation as animation
import matplotlib.patches as patches
from matplotlib.widgets import Slider
import matplotlib.gridspec as gridspec
import numpy as np

# ==========================================
# --- 1. 用户配置区域 (在此处修改文件名) ---
# ==========================================

# 在这里直接修改你要可视化的 CSV 文件名
CSV_FILE_NAME = 'simulation_data_urgent_head_on__non_compliant_target_.csv'

# 播放速度倍率 (默认 4)
PLAYBACK_SPEED = 4

# ==========================================
# --- 文件自动搜索函数 ---
# ==========================================

def collect_search_roots():
    """
    收集可能的搜索根目录：
    1. 当前脚本所在目录
    2. 当前工作目录
    3. 上述目录的若干级父目录
    去重后返回。
    """
    roots = []
    script_dir = Path(__file__).resolve().parent
    cwd = Path.cwd().resolve()

    candidates = [script_dir, cwd]

    # 将脚本目录和当前目录的上级目录也加入搜索范围
    for base in [script_dir, cwd]:
        current = base
        for _ in range(4):  # 向上找 4 层，避免搜太广
            candidates.append(current)
            if current.parent == current:
                break
            current = current.parent

    seen = set()
    for p in candidates:
        try:
            rp = p.resolve()
            if rp.exists() and rp.is_dir() and str(rp) not in seen:
                roots.append(rp)
                seen.add(str(rp))
        except Exception:
            continue

    return roots


def find_csv_file(file_name):
    """
    自动寻找 CSV 文件。
    返回:
        Path对象（找到时）
        None（找不到时）
    """
    if not file_name or not str(file_name).strip():
        return None

    input_path = Path(file_name)

    # 1) 如果用户直接写的是绝对路径，并且存在，直接返回
    if input_path.is_absolute() and input_path.exists():
        return input_path.resolve()

    search_roots = collect_search_roots()
    matched_files = []

    # 2) 先精确检查：根目录 / 相对路径
    for root in search_roots:
        try:
            candidate = (root / input_path).resolve()
            if candidate.exists() and candidate.is_file():
                matched_files.append(candidate)
        except Exception:
            pass

    # 3) 再按纯文件名递归搜索
    #    例如用户写的是 xxx.csv，则在多个目录下 rglob 搜索
    target_name = input_path.name

    if not matched_files:
        for root in search_roots:
            try:
                for p in root.rglob(target_name):
                    if p.is_file():
                        matched_files.append(p.resolve())
            except PermissionError:
                continue
            except Exception:
                continue

    # 去重
    unique_files = []
    seen = set()
    for p in matched_files:
        sp = str(p)
        if sp not in seen:
            unique_files.append(p)
            seen.add(sp)

    if not unique_files:
        return None

    # 4) 如果找到多个文件，优先选择离脚本目录最近的
    script_dir = Path(__file__).resolve().parent

    def sort_key(p):
        try:
            rel = p.relative_to(script_dir)
            depth = len(rel.parts)
        except ValueError:
            depth = 9999
        return (depth, len(str(p)))

    unique_files.sort(key=sort_key)

    print("\n[自动搜索] 找到以下匹配文件：")
    for i, p in enumerate(unique_files, 1):
        print(f"  {i}. {p}")

    print(f"\n[自动搜索] 将使用: {unique_files[0]}")
    return unique_files[0]


def read_csv_with_fallback(file_path):
    """
    尝试用多种编码读取 CSV。
    """
    encodings_to_try = ['utf-8', 'utf-8-sig', 'gbk', 'gb2312', 'latin1']
    last_error = None

    for enc in encodings_to_try:
        try:
            return pd.read_csv(file_path, encoding=enc)
        except UnicodeDecodeError as e:
            last_error = e
        except Exception as e:
            last_error = e

    raise last_error if last_error else Exception("Unknown error while reading CSV.")


# ==========================================
# --- 以下代码无需修改 ---
# ==========================================

print(f"Loading simulation data from: {CSV_FILE_NAME} ...")

try:
    found_csv_path = find_csv_file(CSV_FILE_NAME)

    if found_csv_path is None:
        print(f"Error: The file '{CSV_FILE_NAME}' was not found.")
        print("已尝试自动搜索以下位置及其子目录：")
        for root in collect_search_roots():
            print(f"  - {root}")
        print("请检查文件名是否正确。若文件名无误，也可直接把 CSV_FILE_NAME 改成完整绝对路径。")
        sys.exit(1)

    df = read_csv_with_fallback(found_csv_path)

    if df.empty:
        raise pd.errors.EmptyDataError

except pd.errors.EmptyDataError:
    print(f"Error: The file '{CSV_FILE_NAME}' is empty or contains no data.")
    sys.exit(1)
except Exception as e:
    print(f"An error occurred while reading the CSV file: {e}")
    sys.exit(1)

# --- 2. 数据处理 ---
required_columns = [
    'ship_id', 'time', 'x', 'y', 'speed', 'course', 'action',
    'distance', 'tcpa', 'dcpa', 'fuzzy_risk',
    'relative_bearing', 'environment', 'ship_type'
]

missing_columns = [col for col in required_columns if col not in df.columns]
if missing_columns:
    print("Error: CSV 文件缺少以下必要字段：")
    for col in missing_columns:
        print(f"  - {col}")
    sys.exit(1)

own_ship_data = df[df['ship_id'] == 'OwnShip'].sort_values(by='time').reset_index(drop=True)
target_ship_data = df[df['ship_id'] == 'TargetShip'].sort_values(by='time').reset_index(drop=True)

if own_ship_data.empty:
    print("Error: 未在 CSV 中找到 ship_id == 'OwnShip' 的数据。")
    sys.exit(1)

if target_ship_data.empty:
    print("Error: 未在 CSV 中找到 ship_id == 'TargetShip' 的数据。")
    sys.exit(1)

# 确保两船数据长度一致
min_len = min(len(own_ship_data), len(target_ship_data))
own_ship_data = own_ship_data.iloc[:min_len].reset_index(drop=True)
target_ship_data = target_ship_data.iloc[:min_len].reset_index(drop=True)
timesteps = own_ship_data['time'].unique()

if len(timesteps) == 0:
    print("Error: 没有可用的时间步数据。")
    sys.exit(1)

# --- 3. 可视化设置 ---
ship_length, ship_width = 250, 40
ship_vertices = np.array([
    [-ship_width/2, -ship_length/2],
    [ ship_width/2, -ship_length/2],
    [ ship_width/2,  ship_length/4],
    [0,              ship_length/2],
    [-ship_width/2,  ship_length/4],
])

fig = plt.figure(figsize=(18, 10))
fig.set_facecolor('#1e1e1e')

# --- 3.1 布局重构 ---
gs_main = gridspec.GridSpec(1, 2, figure=fig, width_ratios=[2.5, 1], wspace=0.15)
ax = fig.add_subplot(gs_main[0, 0])

# 创建一个嵌套的GridSpec来容纳右侧的三个信息框
gs_info = gridspec.GridSpecFromSubplotSpec(3, 1, subplot_spec=gs_main[0, 1], hspace=0.3)

ax_red = fig.add_subplot(gs_info[0, 0])
ax_yellow = fig.add_subplot(gs_info[1, 0])

# 为绿色框和它的滚动条创建又一个嵌套的GridSpec
gs_green_container = gridspec.GridSpecFromSubplotSpec(
    1, 2, subplot_spec=gs_info[2, 0], width_ratios=[0.95, 0.05], wspace=0.05
)
ax_green = fig.add_subplot(gs_green_container[0, 0])
ax_slider_green = fig.add_subplot(gs_green_container[0, 1])

# --- 3.2 样式化信息框 ---
def style_info_ax(ax_info):
    ax_info.set_facecolor('#2a2a2a')
    ax_info.tick_params(
        axis='both', which='both',
        bottom=False, top=False, left=False, right=False,
        labelbottom=False, labelleft=False
    )
    for spine in ax_info.spines.values():
        spine.set_linestyle('--')
        spine.set_edgecolor('gray')
        spine.set_linewidth(1)

for info_ax in [ax_red, ax_yellow, ax_green]:
    style_info_ax(info_ax)

# --- 3.3 创建文本和滚动条对象 ---
info_text_red = ax_red.text(
    0.05, 0.95, '', color='white', fontsize=11,
    verticalalignment='top', transform=ax_red.transAxes, linespacing=1.5
)
info_text_yellow = ax_yellow.text(
    0.05, 0.95, '', color='white', fontsize=11,
    verticalalignment='top', transform=ax_yellow.transAxes, linespacing=1.5
)
# 绿色框的文本使用数据坐标，以便滚动
info_text_green = ax_green.text(
    0.05, 0.95, '', color='white', fontsize=11,
    verticalalignment='top', transform=ax_green.transData, linespacing=1.5
)
ax_green.set_ylim(0, 1)  # 初始化Y轴范围

# 创建垂直滚动条
slider_green = Slider(
    ax=ax_slider_green, label='',
    valmin=0, valmax=1, valinit=1,
    orientation='vertical'
)
slider_green.valtext.set_visible(False)  # 隐藏滑块的数值显示

# --- 3.4 态势图设置 ---
ax.set_facecolor('#000033')
ax.set_aspect('equal', adjustable='box')

all_x = pd.concat([own_ship_data['x'], target_ship_data['x']])
all_y = pd.concat([own_ship_data['y'], target_ship_data['y']])

x_min, x_max = all_x.min(), all_x.max()
y_min, y_max = all_y.min(), all_y.max()
x_center = (x_min + x_max) / 2
y_center = (y_min + y_max) / 2
max_range = max(x_max - x_min, y_max - y_min) * 1.1 if not np.isnan(x_max) else 10000

ax.set_xlim(x_center - max_range / 2, x_center + max_range / 2)
ax.set_ylim(y_center - max_range / 2, y_center + max_range / 2)

# --- 3.5 绘制对象 ---
class RotatedTranslatedPolygon(object):
    def __init__(self, vertices, **kwargs):
        self.patch = patches.Polygon(vertices, **kwargs)

    def set_transform(self, angle_deg, x, y, axis):
        tr = transforms.Affine2D().rotate_deg(angle_deg).translate(x, y)
        self.patch.set_transform(tr + axis.transData)

own_ship_shape = RotatedTranslatedPolygon(ship_vertices, closed=True, fc='cyan', ec='white', lw=1.5)
target_ship_shape = RotatedTranslatedPolygon(ship_vertices, closed=True, fc='magenta', ec='white', lw=1.5)

ax.add_patch(own_ship_shape.patch)
ax.add_patch(target_ship_shape.patch)

ax.plot(
    own_ship_data['x'], own_ship_data['y'],
    color='cyan', linestyle='--', linewidth=1, alpha=0.4, zorder=1
)
ax.plot(
    target_ship_data['x'], target_ship_data['y'],
    color='magenta', linestyle='--', linewidth=1, alpha=0.4, zorder=1
)

own_ship_traj, = ax.plot([], [], color='cyan', alpha=0.6, lw=2)
target_ship_traj, = ax.plot([], [], color='magenta', alpha=0.6, lw=2)

first_decision_idx = own_ship_data[~own_ship_data['action'].astype(str).str.contains('Navigation', na=False)].index.min()
decision_data = None
if pd.notna(first_decision_idx):
    decision_data = own_ship_data.iloc[first_decision_idx]

action_history = []
last_action_type = "Navigation"

NAUTICAL_MILE = 1852.0
INNER_RADIUS_METERS = 3 * NAUTICAL_MILE
OUTER_RADIUS_METERS = 5 * NAUTICAL_MILE
HEAD_ON_ANGLE_DEG = 15

inner_circle = patches.Circle(
    (0, 0), radius=INNER_RADIUS_METERS,
    linestyle='--', edgecolor='gray', facecolor='none',
    linewidth=1, alpha=0.7, zorder=2
)
ax.add_patch(inner_circle)

diameter_outer = 2 * OUTER_RADIUS_METERS
arc_green = patches.Arc(
    (0, 0), diameter_outer, diameter_outer,
    angle=0, theta1=0, theta2=0,
    edgecolor='#2CFC03', linestyle='--',
    linewidth=1.5, alpha=0.8, zorder=3
)
arc_red = patches.Arc(
    (0, 0), diameter_outer, diameter_outer,
    angle=0, theta1=0, theta2=0,
    edgecolor='#FC2C03', linestyle='--',
    linewidth=1.5, alpha=0.8, zorder=3
)
arc_white = patches.Arc(
    (0, 0), diameter_outer, diameter_outer,
    angle=0, theta1=0, theta2=0,
    edgecolor='white', linestyle='--',
    linewidth=2, zorder=4
)

ax.add_patch(arc_green)
ax.add_patch(arc_red)
ax.add_patch(arc_white)

# --- 4. 滚动条回调函数 ---
TOTAL_CONTENT_HEIGHT = 1.0
VISIBLE_HEIGHT = 1.0

def update_green_scroll(val):
    if TOTAL_CONTENT_HEIGHT > VISIBLE_HEIGHT:
        scroll_range = TOTAL_CONTENT_HEIGHT - VISIBLE_HEIGHT
        y_bottom = (1 - val) * scroll_range
        ax_green.set_ylim(y_bottom, y_bottom + VISIBLE_HEIGHT)
        fig.canvas.draw_idle()

slider_green.on_changed(update_green_scroll)

# --- 5. 更新函数 ---
def map_action_to_english(action_str):
    action_str = str(action_str)
    if 'Navigation' in action_str:
        return "Navigation"
    if 'AVOIDING' in action_str:
        return "Avoiding"
    if 'RETURNING' in action_str:
        return "Returning"
    if any(s in action_str for s in ['BUFFER', 'STABILIZING', 'TRANSITION']):
        return "Transition"
    return action_str

def get_situation_english(action_str):
    action_str = str(action_str)
    if 'HeadOn' in action_str:
        return "Head-on"
    if 'CrossingGiveWay' in action_str:
        return "Crossing (Give-way)"
    if 'CrossingStandOn' in action_str:
        return "Crossing (Stand-on)"
    if 'Overtaking' in action_str:
        return "Overtaking"
    if 'URGENT' in action_str:
        return "Urgent Situation"
    return "Open Waters"

def update(frame):
    global last_action_type, action_history, TOTAL_CONTENT_HEIGHT

    frame = int(frame)
    if frame >= len(timesteps):
        return

    os_now = own_ship_data.iloc[frame]
    ts_now = target_ship_data.iloc[frame]
    own_ship_pos = (os_now['x'], os_now['y'])

    # 更新态势图
    own_ship_shape.set_transform(-os_now['course'], os_now['x'], os_now['y'], ax)
    target_ship_shape.set_transform(-ts_now['course'], ts_now['x'], ts_now['y'], ax)

    own_ship_traj.set_data(own_ship_data['x'][:frame+1], own_ship_data['y'][:frame+1])
    target_ship_traj.set_data(target_ship_data['x'][:frame+1], target_ship_data['y'][:frame+1])

    inner_circle.set_center(own_ship_pos)
    for arc in [arc_green, arc_red, arc_white]:
        arc.center = own_ship_pos

    base_angle_deg = 90 - os_now['course']
    arc_white.theta1, arc_white.theta2 = base_angle_deg - HEAD_ON_ANGLE_DEG, base_angle_deg + HEAD_ON_ANGLE_DEG
    arc_green.theta1, arc_green.theta2 = base_angle_deg - 180, base_angle_deg - HEAD_ON_ANGLE_DEG
    arc_red.theta1, arc_red.theta2 = base_angle_deg + HEAD_ON_ANGLE_DEG, base_angle_deg + 180

    # --- 更新红色框内容 ---
    time_str = f"{int(os_now['time']//60):02d}:{int(os_now['time']%60):02d} min"
    red_content = (
        f"Time: {time_str}\n\n"
        f"Own Ship:\n"
        f"  - Speed: {os_now['speed']:.2f} kts\n"
        f"  - Course: {os_now['course']:.1f}°\n\n"
        f"Target Ship:\n"
        f"  - Speed: {ts_now['speed']:.2f} kts\n"
        f"  - Course: {ts_now['course']:.1f}°"
    )
    info_text_red.set_text(red_content)

    # --- 更新黄色框内容 ---
    if decision_data is not None:
        dist_str = f"{os_now['distance']:.0f} m / {decision_data['distance']:.0f} m"
        tcpa_str = f"{os_now['tcpa']:.1f} s / {decision_data['tcpa']:.1f} s"
        dcpa_str = f"{os_now['dcpa']:.1f} m / {decision_data['dcpa']:.1f} m"
        risk_str = f"{os_now['fuzzy_risk']:.1f} / {decision_data['fuzzy_risk']:.1f}"
    else:
        dist_str = f"{os_now['distance']:.0f} m"
        tcpa_str = f"{os_now['tcpa']:.1f} s"
        dcpa_str = f"{os_now['dcpa']:.1f} m"
        risk_str = f"{os_now['fuzzy_risk']:.1f}"

    yellow_content = (
        f"Situation Analysis:\n"
        f"  - Distance: {dist_str}\n"
        f"  - TCPA: {tcpa_str}\n"
        f"  - DCPA: {dcpa_str}\n"
        f"  - Fuzzy Risk: {risk_str}\n"
        f"  - Target Bearing: {os_now['relative_bearing']:.1f}°\n"
        f"  - Environment: {os_now['environment']}\n"
        f"  - Ship Type: {os_now['ship_type']}"
    )
    info_text_yellow.set_text(yellow_content)

    # --- 更新绿色框内容 ---
    current_action_type = map_action_to_english(os_now['action'])

    if frame == 0:
        action_history.clear()
        last_action_type = "Navigation"

    if current_action_type != last_action_type and current_action_type != "Navigation":
        time_str = f"{int(os_now['time']//60):02d}:{int(os_now['time']%60):02d}"
        action_history.append(f"  - [{time_str}] {current_action_type}")

    last_action_type = current_action_type
    principle = "Good Seamanship" if current_action_type != "Navigation" else "N/A"
    history_str = "\n".join(action_history)

    green_content = (
        f"Avoidance Measures:\n"
        f"  - Situation: {get_situation_english(os_now['action'])}\n"
        f"  - Action: {current_action_type}\n"
        f"  - Principle: {principle}\n\n"
        f"  Action History:\n{history_str}"
    )
    info_text_green.set_text(green_content)

    # 动态调整绿色框的Y轴范围以适应内容
    num_lines = green_content.count('\n') + 1
    TOTAL_CONTENT_HEIGHT = num_lines * 0.15
    info_text_green.set_position((0.05, TOTAL_CONTENT_HEIGHT - 0.05))

    # 更新滚动条状态
    if TOTAL_CONTENT_HEIGHT > VISIBLE_HEIGHT:
        slider_green.ax.set_visible(True)
        update_green_scroll(slider_green.val)
    else:
        slider_green.ax.set_visible(False)
        ax_green.set_ylim(0, VISIBLE_HEIGHT)

    fig.canvas.draw_idle()

# --- 6. 主动画和滑块设置 ---
ax_slider_time = fig.add_axes([0.1, 0.02, 0.5, 0.03])
slider_time = Slider(
    ax=ax_slider_time,
    label='Time',
    valmin=0,
    valmax=len(timesteps)-1,
    valinit=0,
    valstep=1
)

ani = animation.FuncAnimation(
    fig,
    update,
    frames=range(0, len(timesteps), PLAYBACK_SPEED),
    interval=50,
    repeat=False,
    blit=False
)

def slider_time_update(val):
    ani.event_source.stop()

    global last_action_type, action_history
    action_history.clear()
    last_action_type = "Navigation"

    for i in range(int(val) + 1):
        action_now = own_ship_data.iloc[i]['action']
        time_now = own_ship_data.iloc[i]['time']
        mapped_action = map_action_to_english(action_now)

        if mapped_action != last_action_type and mapped_action != "Navigation":
            time_str = f"{int(time_now//60):02d}:{int(time_now%60):02d}"
            action_history.append(f"  - [{time_str}] {mapped_action}")

        last_action_type = mapped_action

    update(slider_time.val)

slider_time.on_changed(slider_time_update)

fig.suptitle(
    f"Dynamic Ship Collision Avoidance Simulation\nScenario: {found_csv_path.name}",
    color='white',
    fontsize=16
)
ax.set_title("Navigational Situation Map", color='white')
ax.set_xlabel("X-coordinate (meters)", color='white')
ax.set_ylabel("Y-coordinate (meters)", color='white')
ax.tick_params(axis='x', colors='white')
ax.tick_params(axis='y', colors='white')
ax.grid(True, linestyle=':', color='gray', alpha=0.5)

legend_patches = [
    patches.Patch(color='cyan', label='Own Ship'),
    patches.Patch(color='magenta', label='Target Ship')
]
ax.legend(
    handles=legend_patches,
    loc='upper left',
    frameon=True,
    facecolor='black',
    edgecolor='white',
    labelcolor='white'
)

plt.show()