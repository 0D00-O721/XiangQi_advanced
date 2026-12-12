# 中国象棋_强化版 (Xiangqi) - CS109 大作业

本项目为CS109计算机课程的期末项目，实现了完整的中国象棋对战功能以及许多创意功能，采用 **MVC**
架构。

## 全部功能 (Features)

### 基础功能 (Basic Tasks)

- **完整对局逻辑**：支持红黑双方轮流走棋，严格校验 7 种棋子的合法走法（包括蹩马腿、塞象眼、炮翻山等）。
- **胜负判定**：实现将军、将死、困毙、飞将（将帅照面）的判定，以及送将拦截。
- **多用户系统**：支持注册/登录用户，登录后可以进行存档/读档操作。同时支持游客模式，游客模式无法存档/读档。
- **存读档功能**：支持用户保存当前对局（包含棋盘状态、回合、历史记录），并能检测损坏的存档文件防崩溃。
- **图形用户界面**：基于Swing实现的美观交互式棋盘，支持鼠标点击走棋、合法落点提示。

### 进阶与创意功能 (Advanced Features)

- **动态优势折线图**：根据当前局面双方优劣势，动态绘制线图。局面评估基于github开源项目Pikafish-HCE，由C++重构为Java的局面优势评估逻辑类
- **人机对战**：内置基于α-β剪枝+启发式搜索（走法排序）+迭代加深搜索，使用评估类作为搜索指标的本地对战机器人。有7个难度的可选模式（搜索限时不同）。
- **LLM拟人化对战**
  ：创新性地接入DeepSeek大模型API。允许你将自己的APIkey输入，与大模型进行在线对战。AI不仅会下棋，还会根据当前局势在屏幕上弹出“嘲讽”或“感叹”的对话气泡，带来前所未有的“活人感”和情绪价值。玩家可以自行配置AI人设，达到个性化效果。
- **走法记录**：基于历史走法，在右侧边栏显示双方的历史走法。
- **界面美化**：将界面进行了美化，统一了配色、增加了圆角等要素（由AI辅助完成）
- **走棋动画**：显示棋子的合法落点、高亮被选中的棋子、移动棋子播放动画、将军特效

### 环境要求

- JDK 17 或更高版本 (推荐 JDK 21)
- IntelliJ IDEA 或其他 Java IDE

### 启动步骤

1. 克隆本仓库到本地：
   ```bash
   git clone https://github.com/0D00-O721/XiangQi_advanced

## 注：DeepSeek 在线对局

选择 **DeepSeek 对弈**，红方由玩家执棋，黑方由 DeepSeek 模型走棋。首次进入时程序会提示输入 API Key，并将其保存到本机配置文件。

### 获取 API Key

在 [DeepSeek 开放平台](https://platform.deepseek.com/api_keys) 创建 API Key。调用 API 需要有效 Key 和可用额度；DeepSeek 使用
Bearer 方式传入 Key。[官方 API 说明](https://api-docs.deepseek.com/api/deepseek-api/)

不要把真实 API Key 提交到 Git 或公开分享。程序将 Key 以明文保存在本机配置文件中；需要更换时，重新输入 Key 或编辑该文件第二行。

### 本机配置文件

配置文件位置：

- Windows：`%USERPROFILE%\XiangQi_advanced\saves\DS_config.txt`
- macOS / Linux：`~/XiangQi_advanced/saves/DS_config.txt`

文件共四行，格式如下：

```text
API_key:
在此填写 DeepSeek API Key
Character
你是一个中国象棋玩家，与我对战并且进行一些轻松愉快的评价
```

第二行是 API Key，第四行是发送给模型的角色提示词。程序读取第四行作为 `Character`；可以自行调整提示词，但需要保留模型按四位数字、0起始行列返回走法的要求。

### API 调用参数

当前实现使用 DeepSeek Chat Completions API：

- URL：`https://api.deepseek.com/chat/completions`
- 模型：`deepseek-flash`
- 认证：`Authorization: Bearer <API Key>`
- `max_tokens`：`7500`
- 思考模式：开启

程序会在后台发起请求，并校验模型给出的走法；连接失败或走法不合法时可在对局窗口点击“请求 DeepSeek”重试。DeepSeek
模型名称可能调整，当前模型列表和调用参数以[官方 API 文档](https://api-docs.deepseek.com/)为准。

# Xiangqi (Chinese Chess) - Advanced Edition

This project is the final assignment for the CS109 Computer Programming course. It implements a complete Chinese Chess
gameplay experience along with numerous creative features, built using the **MVC** architecture.

## Features

### Basic Tasks

- **Full Gameplay Logic**: Supports alternating turns for Red and Black, with strict validation of legal moves for all 7
  piece types (including blocking the horse's leg, elephant's eye, and cannon jumping).
- **Win/Loss & Check Detection**: Implements detection for check, checkmate, stalemate, flying general (generals facing
  each other), and intercepts moves that leave the general in check.
- **Multi-User System**: Supports user registration and login for save/load features. Also supports guest mode (guests
  cannot save or load games).
- **Save/Load System**: Supports saving the current game (including board state, turn, and move history) with corruption
  and invalid format detection to prevent crashes.
- **Graphical User Interface**: A beautifully interactive Swing-based board that supports mouse-click movement and legal
  move highlighting.

### Advanced & Creative Features

- **Dynamic Advantage Chart**: Dynamically draws a line chart showing the advantage/disadvantage of both sides. The
  evaluation logic is based on the open-source *Pikafish-HCE* project, refactored from C++ to Java.
- **Human vs. AI**: A local AI engine using α-β pruning + heuristic search (move ordering) + iterative deepening search.
  Features 7 adjustable difficulty levels (based on different time limits).
- **LLM Anthropomorphic Match**: Innovatively integrates the DeepSeek API. Players can input their own API key to play
  against a large language model. The AI not only plays chess but also pops up speech bubbles on the screen to "taunt"
  or "sigh" based on the current situation, providing an unprecedented "human-like" experience. Players can customize
  the AI's persona.
- **Move History**: Displays the move records of both sides in the right sidebar.
- **UI Beautification**: Unified color scheme, rounded corners, and polished aesthetics.
- **Move Animations**: Highlights selected pieces, shows legal landing spots, plays moving animations, and triggers
  special effects for checks.

## Environment Requirements

- **JDK 17** or higher (JDK 21 recommended)
- **IntelliJ IDEA** or other Java IDEs

## Getting Started

1. Clone this repository to your local machine:
   ```bash
   git clone https://github.com/0D00-O721/XiangQi_advanced