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

程序会在后台发起请求，并校验模型给出的走法；连接失败或走法不合法时可在对局窗口点击“请求 DeepSeek”重试。DeepSeek 模型名称可能调整，当前模型列表和调用参数以[官方 API 文档](https://api-docs.deepseek.com/)为准。
