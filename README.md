# COLREGs-Guided Ship Collision Avoidance with Drools and PPO

A hybrid ship collision-avoidance simulation and training framework that combines:

- **Java-based maritime simulation**
- **Drools rule reasoning** for COLREGs-related decision logic
- **Fuzzy risk assessment** through jFuzzyLogic
- **Proximal Policy Optimization (PPO)** for continuous rudder control
- **Python visualization tools** for training curves and navigation trajectories

The Java simulation and the Python reinforcement-learning agent communicate through a TCP socket. The simulator sends vessel states and rewards, while the PPO agent returns the rudder command.

> This repository is a research prototype. Before using it in a real navigation system, additional validation, safety constraints, and engineering verification are required.

---

## 1. System Architecture

```text
Java Simulation Environment
├── Ship motion and encounter scenarios
├── COLREGs/Drools rule reasoning
├── Fuzzy collision-risk assessment
└── Reward and terminal-state calculation
               │
               │ TCP socket: localhost:5000
               ▼
Python Reinforcement-Learning Module
├── Gymnasium environment wrapper
├── Observation preprocessing
├── PPO training and inference
└── Model and training-log management
               │
               ▼
Visualization and Evaluation
├── Training reward curves
└── Dynamic ship-trajectory visualization
```

The current Python interface uses a **13-dimensional observation vector** and a **one-dimensional continuous action**:

- Own-ship position, speed, course, and rudder angle
- Target-ship position, speed, and course
- Navigation goal position
- Continuous rudder action normalized to `[-1, 1]`, corresponding to `[-35°, 35°]`

---

## 2. Main Features

- Java–Python co-simulation through TCP communication
- PPO-based continuous rudder control
- Drools-based rule reasoning
- Fuzzy collision-risk evaluation
- Support for normal and urgent encounter scenarios
- Automatic timestamped training directories
- Automatic loading of the latest trained model
- Training-reward curve generation
- Animated visualization of vessel trajectories, DCPA, TCPA, risk, and avoidance actions

---

## 3. Supported Scenarios

The current Python scripts contain mappings for the following scenarios:

| Scenario key | Java scenario class |
|---|---|
| `headon` | `com.colregs.scenarios.normal.ScenarioHeadOn` |
| `crossing_giveway` | `com.colregs.scenarios.normal.ScenarioCrossingGiveWay` |
| `overtaking` | `com.colregs.scenarios.normal.ScenarioOvertaking` |
| `crossing_standon` | `com.colregs.scenarios.normal.ScenarioCrossingStandOn` |
| `urgent_headon` | `com.colregs.scenarios.special.ScenarioUrgentHeadOn` |
| `urgent_crossing_standon` | `com.colregs.scenarios.special.ScenarioUrgentCrossingStandOn` |

Before training or inference, ensure that the same scenario name is used in the relevant Python and Java configurations.

---

## 4. Recommended Project Structure

```text
ship-avoidance/
├── pom.xml
├── README.md
├── lib/
│   └── jFuzzyLogic-3.0.jar
├── src/
│   └── main/
│       ├── java/
│       │   └── com/colregs/
│       │       ├── TrainingRunner.java
│       │       └── scenarios/
│       │           ├── normal/
│       │           └── special/
│       └── resources/
│           └── ...
├── train_ppo.py
├── run_simulation.py
├── plot_results.py
├── visualizer.py
├── training_logs/
│   └── <scenario_name>/
│       └── run_YYYYMMDD_HHMMSS/
│           ├── monitor.csv
│           ├── training_curve.png
│           ├── PPO_*/
│           └── ppo_model_<scenario_name>.zip
└── simulation_results/
    └── *.csv
```

The original visualization script may be named `visualizer(1).py`. Renaming it to `visualizer.py` is recommended for easier command-line use.

---

## 5. Requirements

### Java

- JDK 8
- Apache Maven
- Drools `7.74.1.Final`
- jFuzzyLogic `3.0`

Place the jFuzzyLogic JAR at:

```text
lib/jFuzzyLogic-3.0.jar
```

The Maven configuration references this file through a local `systemPath`, so the project cannot compile if the JAR is missing or placed elsewhere.

### Python

Install the required Python packages:

```bash
pip install numpy pandas matplotlib gymnasium stable-baselines3 tensorboard
```

For the Tk-based animation window, some Linux systems may also require Tkinter:

```bash
sudo apt-get install python3-tk
```

---

## 6. Build the Java Project

From the repository root, run:

```bash
mvn clean package
```

The Maven build will:

1. Compile the Java source code into `target/classes`.
2. Copy runtime dependencies into `target/dependency`.
3. Create an assembled JAR containing project dependencies.

The Python scripts use the following classpath:

```text
Windows: target/classes;target/dependency/*
Linux/macOS: target/classes:target/dependency/*
```

---

## 7. Train a PPO Model

Open `train_ppo.py` and set the scenario:

```python
SCENARIO_NAME = "urgent_crossing_standon"
```

Then start training:

```bash
python train_ppo.py
```

The script will:

1. Start `com.colregs.TrainingRunner`.
2. Connect to the Java environment through `localhost:5000`.
3. Create a Gymnasium environment.
4. Train a PPO policy.
5. Save the model and logs in a timestamped directory.

Example output directory:

```text
training_logs/urgent_crossing_standon/run_20260621_153000/
```

A completed run normally contains:

```text
monitor.csv
ppo_model_urgent_crossing_standon.zip
PPO_*/
```

### Current PPO Configuration

| Parameter | Value |
|---|---:|
| Policy | `MlpPolicy` |
| Learning rate | `1e-4` |
| Rollout steps | `3048` |
| Batch size | `350` |
| Epochs per update | `10` |
| Discount factor | `0.99` |
| GAE lambda | `0.95` |
| PPO clip range | `0.2` |
| Entropy coefficient | `0.015` |
| Total timesteps | `1,800,000` |
| Reward clipping | `[-15, 15]` |

These values are research settings and may require adjustment for different encounter scenarios.

---

## 8. Run a Trained Model

Open `run_simulation.py` and set:

```python
SCENARIO_NAME = "urgent_crossing_standon"
```

Then run:

```bash
python run_simulation.py
```

The script automatically:

- Searches the corresponding `training_logs/<scenario_name>/` directory
- Selects the newest `run_YYYYMMDD_HHMMSS` folder
- Loads `ppo_model_<scenario_name>.zip`
- Starts the matching Java scenario class
- Sends PPO-generated rudder commands to the simulator

Make sure that:

- The Java project has already been built.
- The selected scenario exists in `JAVA_MAIN_CLASS_MAP`.
- A trained model exists in the expected log directory.
- TCP port `5000` is available.

---

## 9. Plot the Training Curve

Open `plot_results.py` and set:

```python
TARGET_SCENARIO = "urgent_crossing_standon"
```

Run:

```bash
python plot_results.py
```

The script searches for the latest timestamped run, reads `monitor.csv`, and generates:

```text
training_curve.png
```

The plot includes:

- Raw episode rewards
- Moving-average rewards
- Peak moving-average reward

---

## 10. Visualize Simulation Results

Rename `visualizer(1).py` to `visualizer.py` if necessary, then edit:

```python
CSV_FILE_NAME = "simulation_data_urgent_head_on__non_compliant_target_.csv"
PLAYBACK_SPEED = 4
```

Run:

```bash
python visualizer.py
```

The visualizer automatically searches nearby directories for the specified CSV file and displays:

- Own-ship and target-ship trajectories
- Vessel speed and course
- Relative distance
- TCPA and DCPA
- Fuzzy collision risk
- Relative bearing
- Current avoidance action
- Action-transition history

The CSV file must contain the following columns:

```text
ship_id,time,x,y,speed,course,action,distance,tcpa,dcpa,
fuzzy_risk,relative_bearing,environment,ship_type
```

The expected vessel identifiers are:

```text
OwnShip
TargetShip
```

---

## 11. Socket Communication Protocol

The Python client connects to:

```text
Host: localhost
Port: 5000
```

For each simulation step, Java sends comma-separated numerical values containing:

1. Own-ship X coordinate
2. Own-ship Y coordinate
3. Own-ship speed
4. Own-ship course
5. Current rudder angle
6. Target-ship X coordinate
7. Target-ship Y coordinate
8. Target-ship speed
9. Target-ship course
10. Goal X coordinate
11. Goal Y coordinate
12. Reward
13. Terminal flag

Python returns one line containing the rudder command in degrees:

```text
<rudder_angle>\n
```

---

## 12. Common Problems

### Java process cannot start

Check that:

- Java is installed and available through the `java` command.
- `mvn clean package` completed successfully.
- `target/classes` and `target/dependency` exist.
- The configured Java main class exists.

### `jFuzzyLogic-3.0.jar` cannot be found

Place the JAR in:

```text
lib/jFuzzyLogic-3.0.jar
```

Then rebuild the project.

### Python cannot connect to Java

Check that:

- Port `5000` is not occupied by another program.
- The Java simulator is running correctly.
- The Java server and Python client use the same host and port.
- Firewall rules are not blocking the local connection.

### The trained model cannot be found

Expected model path:

```text
training_logs/<scenario_name>/run_YYYYMMDD_HHMMSS/
ppo_model_<scenario_name>.zip
```

Confirm that the scenario name used during inference matches the scenario used during training.

### The visualization window does not open

The script currently uses:

```python
matplotlib.use("TkAgg")
```

Install Tkinter or change the Matplotlib backend when running in a headless environment.

---

## 13. Reproducibility Notes

For reproducible experiments, record the following information for every run:

- Random seed
- Python package versions
- Java and Maven versions
- Scenario configuration
- PPO hyperparameters
- Reward-function configuration
- Drools rules and fuzzy-rule files
- Training timesteps
- Evaluation criteria

It is also recommended to save a copy of each experiment configuration inside the corresponding timestamped training directory.

---

## 14. Safety and Research Disclaimer

This software is intended for simulation and academic research only. It has not been certified for operational maritime navigation. Outputs from the model must not be treated as substitutes for COLREGs-compliant professional judgment, approved navigation equipment, or qualified bridge personnel.

---

## 15. Citation

If this repository supports an academic publication, replace the placeholder below with the final BibTeX record:

```bibtex
@article{your_paper_key,
  title   = {Your Paper Title},
  author  = {Author One and Author Two},
  journal = {Journal or Conference Name},
  year    = {2026}
}
```

---

## 16. License

No open-source license is currently specified. Before publishing the repository, add a `LICENSE` file and select a license that is compatible with the project dependencies and your research-release requirements.
