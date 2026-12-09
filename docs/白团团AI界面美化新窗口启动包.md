# 白团团 AI 界面美化新窗口启动包

> 新窗口开始工作时，请先完整阅读本文件，再根据“下一窗口任务”继续，不要重复实现已经完成的 AI 配置和聊天基础功能。

## 1. 项目位置与工作区约定

- Android 工程：`F:\全新桌宠项目区域\android`
- 工作区：`F:\全新桌宠项目区域`
- 包名：`com.baituantuan.pet`
- 最低 Android 版本：API 26
- JDK 17：`F:\全新桌宠项目区域\tools\jdk17\jdk-17.0.21.1+2`
- Gradle 缓存：`F:\全新桌宠项目区域\.gradle-user-home`
- 本地 Gradle 前必须设置：`GRADLE_USER_HOME=F:\全新桌宠项目区域\.gradle-user-home`
- 所有下载、依赖和构建缓存放在 F 盘，不要写入 C 盘用户目录。

## 2. 产品视觉方向

白团团是住在用户手机里的男孩子白色云朵桌宠。界面整体使用“云朵小客厅”方向：

- 粉色、浅蓝、淡紫为主色。
- 白色云朵卡片、柔和渐变、圆角和轻阴影。
- 视觉要可爱但不能堆满装饰，优先保证信息层级和可读性。
- 团团语气温柔、轻微撒娇、简短口语化，不说教、不制造用户负担。

已有视觉参考：

- 当前版参考 HTML：`F:\全新桌宠项目区域\白团团AI界面当前版参考.html`
- 原始萌系 HTML 原型：`F:\全新桌宠项目区域\白团团AI对话界面_萌系版.html`

当前版参考 HTML 包含三个可切换状态：

1. 和团团聊天
2. AI 连接设置
3. 长按状态面板

它主要用于帮助其他 AI 理解页面结构、色彩、信息层级和交互方向，不要把 HTML 直接嵌入 Android App。

## 3. 本轮已经完成并验证的功能

### AI 配置

- `AiConfig` 已加入本地配置模型。
- 支持 Base URL、API Key、模型、用户称呼、团团人设。
- 支持 OpenAI 兼容接口的 `GET /models`。
- 支持 Base URL 末尾斜杠和误填 `/models`、`/chat/completions` 的规范化。
- API Key 没有写入代码、资源文件、日志或 Git 提交。

### AI 聊天

- 已加入“和团团聊天”入口。
- 已实现 `POST /chat/completions`。
- 聊天请求携带团团人设、用户称呼和最近对话上下文。
- 已有空状态、思考状态、消息气泡、清空聊天。
- 长按团团回复支持重 roll、删除和短暂撤销。
- AI 未配置或网络失败时回退到本地陪伴语料。

### 明确的功能边界

- 普通“戳一戳”不接入 AI API。
- 普通“戳一戳”继续由 `LocalSpeechEngine` 从本地语料回复。
- AI API 只在聊天页面中使用。

## 4. 本轮测试结论

- 用户已完成本轮新增功能测试，反馈为“基本没问题”。
- AI 配置、聊天入口、聊天交互和本地回退基本正常。
- 第二阶段提交：`68d138b Add Tuantuan AI chat screen`。
- GitHub Actions Android CI #50 已成功，APK 正常构建。
- 本地构建受依赖缓存和网络条件影响，远程 GitHub Actions 是当前可靠的构建验证方式。

详细记录：

- `docs\白团团AI对话本轮修改与测试记录.md`

## 5. 当前用户提出的下一步需求

用户认为以下界面还不够美观：

1. AI 连接设置界面需要更精致、更有层次。
2. 和团团聊天界面需要更有团团特色，空状态、气泡、输入区和快捷入口需要继续优化。
3. 长按团团出现的状态面板中增加“和团团聊聊”区域，让用户可以更快进入聊天。

普通戳一戳不需要修改为 AI 回复。

## 6. 关键代码文件

### AI 设置页

`app/src/main/java/com/baituantuan/pet/ui/SettingsScreen.kt`

负责 AI 连接设置卡片、输入框、按钮、模型选择、连接状态提示和人设设置的 Compose UI。

### 聊天页

`app/src/main/java/com/baituantuan/pet/ui/AiChatScreen.kt`

负责聊天页背景、顶部栏、空状态、快捷话题、用户/团团气泡、输入区、思考状态和长按菜单。

### 主页面路由与状态

`app/src/main/java/com/baituantuan/pet/MainActivity.kt`

负责：

- AI 配置状态加载和保存回调。
- “和团团聊天”入口。
- `showChat` 页面状态。
- 聊天页打开后的本地回退逻辑。
- 后续接收悬浮窗快捷入口 Intent 并打开聊天页。

### 长按悬浮状态面板

`app/src/main/java/com/baituantuan/pet/overlay/PetOverlayView.kt`

负责长按团团后显示的原生悬浮面板 UI。新增“和团团聊聊”按钮和视觉调整主要在这里完成。

### 悬浮服务跳转逻辑

`app/src/main/java/com/baituantuan/pet/overlay/PetOverlayService.kt`

负责长按状态面板的回调、悬浮窗事件和启动 `MainActivity` 的 Intent。新增快捷聊天按钮时，需要和 `PetOverlayView` 的回调一起修改。

## 7. 下一窗口任务顺序

### 第一阶段：先美化 AI 设置页

- 先阅读 `SettingsScreen.kt` 当前结构和 HTML 参考。
- 保留现有数据绑定、模型获取、连接测试、保存逻辑。
- 只调整视觉层：卡片层级、标题、副标题、输入框、密码输入、模型选择、按钮、错误提示和成功提示。
- 统一颜色、圆角、阴影、间距和字体层级。
- 注意 API Key 不能出现在日志、错误文本或预览截图中。

### 第二阶段：美化聊天页

- 保留现有 API 请求和本地回退逻辑。
- 优先调整顶部团团信息区、空状态插画/云朵构图、快捷话题、气泡形状、输入区和发送按钮。
- 长按操作必须继续可用。
- 网络失败时继续给出明确状态，并展示本地陪伴语料。
- 不要把聊天页改成普通通用客服 UI，要保留白团团的云朵陪伴感。

### 第三阶段：长按面板快捷聊天

- 在 `PetOverlayView.kt` 的状态面板中加入醒目的“和团团聊聊”按钮或卡片区域。
- 点击后关闭状态面板，并通过 `PetOverlayService.kt` 启动或唤起 `MainActivity`。
- 在 `MainActivity.kt` 增加新的 Intent Extra，例如 `EXTRA_OPEN_CHAT`。
- App 打开后直接设置 `showChat = true`。
- 复用现有 `AiChatScreen`，不要复制聊天页面逻辑。
- 启动失败时不能影响悬浮窗和普通戳一戳功能。

## 8. 当前未提交文件，必须保护

不要使用 `git reset --hard`、`git checkout --` 或其他破坏性命令覆盖以下文件：

- `app/src/main/AndroidManifest.xml`
- `app/src/main/java/com/baituantuan/pet/overlay/PetOverlayService.kt`
- `docs/放学小纸条接入计划.md`
- `docs/白团团AI对话新窗口启动包.md`
- `docs/白团团AI对话配置与聊天实现方案.md`
- `docs/白团团AI对话本轮修改与测试记录.md`
- 本启动包文件

开始工作前先查看 `git status`，只提交本窗口明确修改的文件。

## 9. 构建和验收策略

- 优先进行静态检查：`git diff --check`。
- 本地构建时使用 F 盘 JDK 和 `GRADLE_USER_HOME`。
- 如果本地依赖仍然无法解析，推送到 GitHub 触发 Android CI。
- 提交前检查没有 API Key、Token 或用户隐私进入仓库。
- 远程构建必须通过后再向用户报告构建成功。
- 页面美化后最好提供截图或 HTML 参考对照；如果无法进行本地视觉渲染，要明确说明未完成截图级验收。

## 10. 新窗口开始时的第一句话建议

“我已阅读 `docs/白团团AI界面美化新窗口启动包.md`。当前 AI 配置和聊天功能已完成并通过 GitHub Actions，下一步先从 `SettingsScreen.kt` 和 `AiChatScreen.kt` 的视觉美化开始，同时保护普通戳一戳的本地语料逻辑，再接入长按状态面板的快速聊天入口。”
