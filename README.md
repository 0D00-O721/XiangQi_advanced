# snkdfheiretrjoiei
## Main Design
### Base
+ 游戏初始化
+ 多用户登录
+ 游戏存读档
+ 对局逻辑
+ 图形用户界面

### Advance
+ 计时器
+ 逐步记录 -> 回放、悔棋或棋谱导出与导入
+ 在线或局域网对战
+ 音效
+ 机器
  - Human vs **LLM** ( He )
  - Human vs **Searcher** ( Wang )

## UI
部分设计采取AI方案，后续考虑改为奇怪、稀有、简洁的界面

## DeepSeek Agent 对局

选择 **DeepSeek 对弈**，红方由玩家执棋，黑方由 DeepSeek 模型走棋。首次进入时程序会提示输入 API Key，并将其保存到本机配置文件。

### 获取 API Key

在 [DeepSeek 开放平台](https://platform.deepseek.com/api_keys) 创建 API Key。调用 API 需要有效 Key 和可用额度；DeepSeek 使用 Bearer 方式传入 Key。[官方 API 说明](https://api-docs.deepseek.com/api/deepseek-api/)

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
你是一个中国象棋 AI，执黑方。请根据棋盘选择合法走法。走法由四个数字表示：起始行、起始列、目标行、目标列，行列均从0开始；只能输出四位数字。
```

第二行是 API Key，第四行是发送给模型的角色提示词。程序读取第四行作为 `Character`；可以自行调整提示词，但需要保留模型按四位数字、0起始行列返回走法的要求。

### API 调用参数

当前实现使用 DeepSeek Chat Completions API：

- URL：`https://api.deepseek.com/chat/completions`
- 模型：`deepseek-flash`
- 认证：`Authorization: Bearer <API Key>`
- `max_tokens`：`64`
- 思考模式：关闭，走法任务只需要输出坐标
- `temperature`：`0.1`

程序会在后台发起请求，并校验模型给出的走法；连接失败或走法不合法时可在对局窗口点击“请求 DeepSeek”重试。行列坐标从0开始。DeepSeek 模型名称可能调整，当前模型列表和调用参数以[官方 API 文档](https://api-docs.deepseek.com/)为准。

## Codex Agent 对局与 MCP

程序同时支持 DeepSeek API 和 Codex Agent 两种对战方式。Codex 通过本机 MCP 工具读取棋盘并提交走法；MCP 服务默认在程序启动时开启，也可以在主菜单的“设置”中关闭或重新开启。

### Codex 配置

需要 JDK 17+、已登录的 Codex 桌面应用，并确保 `codex` 命令在 `PATH` 中可用。将下列内容加入 `%USERPROFILE%\.codex\config.toml`：

```toml
[mcp_servers.xiangqi]
url = "http://127.0.0.1:8765/mcp"
enabled = true

[mcp_servers.xiangqi.tools.get_board]
approval_mode = "approve"

[mcp_servers.xiangqi.tools.play_move]
approval_mode = "approve"
```

启动程序后选择 **Codex Agent 对弈**。玩家走红方，Codex 走黑方。玩家落子后，程序启动 `codex app-server --stdio`，Codex 会读取棋盘并通过 `play_move` 提交走法。MCP 地址为 `http://127.0.0.1:8765/mcp`，只监听本机回环接口。

若启动时提示找不到 `codex`，请将 Codex CLI 加入 `PATH`，或在 Java 启动参数中指定可执行文件：

```text
-Dxiangqi.codex.command="C:/完整路径/codex.exe"
```

若 MCP 服务无法启动，请检查本机 `8765` 端口是否被占用，并在主菜单“设置”中确认 MCP 服务已开启。

### MCP 棋盘数据

`get_board` 返回 `XQ1` 编码：一个版本 token、一个回合 token 和90个按行优先排列的棋格 token。`K/A/E/H/R/C/P` 分别表示帅/仕/相/马/车/炮/兵，大写为红方、小写为黑方，`.` 为空格。坐标 `a0` 位于左上角，`i9` 位于右下角。Codex 通过 `play_move` 提交 `from` 和 `to` 坐标，程序会在棋盘线程中校验并执行走法。
