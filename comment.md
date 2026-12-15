## 我们的项目仓库：https://github.com/0D00-O721/XiangQi_advanced

# Comment

### Third-Party Libraries and Frameworks

- (1)在“优势评估”计算具体分值的类中，使用了github的C++项目Pikafish-HCE的评估逻辑和部分参数。具体使用：评估逻辑、棋子的静态子力表、机动性加分表、子力配合加分表、阶段混合公式、rule60衰减公式。
- 该部分代码由小组成员手写，仅使用了项目内的逻辑和数据。
  项目仓库：https://github.com/skystarspython/Pikafish-HCE
- (2)在“DeepSeek对战模式”中，每次走棋会调用DeepSeek大语言模型对话官网url，用于发送请求、截取回复。
- url：https://api.deepseek.com/chat/completions

### AI-Assisted Code

在高级功能-界面美化与棋盘动画中使用了ChatGPT与Olmo.
具体使用：

- 1.使用AI参与制作了view/ModernUI类，制作了一系列美化界面、按钮、输入框的方法，并修改了其它类中对应用到这些方法的代码。
- 2.使用AI参与制作了棋盘动画，棋子高亮、提示（仅制作视觉部分，非检索逻辑）

# [In English]:

## Comments

### Third-Party Libraries and Frameworks

- In the classes responsible for calculating specific scores in the "advantage evaluation", we used the evaluation logic
  and some parameters from the GitHub C++ project Pikafish-HCE. Specifically, we used: evaluation logic, static piece
  value tables, mobility bonus tables, piece coordination bonus tables, phase mixing formulas, and rule60 decay
  formulas.

- The code for this part was handwritten by team members, only using the logic and data from the mentioned project.
  Project Repository: https://github.com/skystarspython/Pikafish-HCE

### AI-Assisted Code

- ChatGPT and Olmo were used in the advanced features - UI beautification and board animation.
  Specific usage:

- AI was used to assist in creating the view/ModernUI class, producing a series of methods to beautify the interface,
  buttons, and input fields, and modifying the code in other classes that apply to these methods.
- AI was used to assist in creating the board animations, piece highlighting, and hints (visual parts only, not the
  search logic).