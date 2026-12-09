# 白团团 AI 对话新窗口启动包

## 使用方式

新窗口开始工作时，先阅读本文件，再阅读：

1. `docs/白团团AI对话配置与聊天实现方案.md`
2. `../../白团团AI对话界面_萌系版.html`
3. `app/src/main/java/com/baituantuan/pet/engine/EngineInterfaces.kt`
4. `app/src/main/java/com/baituantuan/pet/engine/LocalSpeechEngine.kt`
5. `app/src/main/java/com/baituantuan/pet/ui/SettingsScreen.kt`
6. `app/src/main/java/com/baituantuan/pet/MainActivity.kt`

## 项目位置与约定

- Android 工程：`F:\全新桌宠项目区域\android`
- 工作区：`F:\全新桌宠项目区域`
- JDK 17：`F:\全新桌宠项目区域\tools\jdk17\jdk-17.0.21.1+2`
- Gradle 缓存：`F:\全新桌宠项目区域\.gradle-user-home`
- 本地执行 Gradle 前设置：`GRADLE_USER_HOME=F:\全新桌宠项目区域\.gradle-user-home`
- 包名：`com.baituantuan.pet`
- 最低 Android 版本：API 26
- 所有下载、依赖和构建缓存放在 F 盘。

## 团团人设

- 白团团是男孩子。
- 是住在用户手机里的软萌白色云朵桌宠。
- 语气温柔、轻微撒娇、简短口语化、不说教、不制造用户负担。
- 不假装知道真实天气、成绩、老师评价或用户没有提供的情况。
- 网络 AI 失败时必须回退到本地语料。
- 不允许 AI 直接执行系统操作、创建重要提醒或修改核心状态。

## 已完成内容

- 悬浮窗、前台服务、状态面板、作息和本地语料已接入。
- 放学小纸条页面已完成并推送。
- 小纸条语料与用户关怀语料已扩充并同步 Android 资源。
- 应用图标已替换为工作区的 `app图标.png`。
- 版本名已设为 `1.2`，版本代码为 `2`。
- 横屏“躲一下”按钮已修复：底边吸附时显示为底部中央横向把手。
- 最近任务移除后的悬浮服务自恢复改动已写入但尚未提交：
  - `app/src/main/AndroidManifest.xml`
  - `app/src/main/java/com/baituantuan/pet/overlay/PetOverlayService.kt`

## 最近提交

- `c191ac2`：修复横屏躲一下把手吸附。
- `f73826d`：接入应用图标并更新到 1.2。
- `b502d0f`：扩充放学小纸条和关怀语料。
- `e848037`：重做放学小纸条 Compose 页面。

## 当前未提交改动

- `app/src/main/AndroidManifest.xml`
- `app/src/main/java/com/baituantuan/pet/overlay/PetOverlayService.kt`
- `docs/放学小纸条接入计划.md`
- `docs/白团团AI对话配置与聊天实现方案.md`
- 本启动包文件

先区分这些改动的归属，再决定提交；不要使用破坏性 Git 命令覆盖它们。

## AI 当前状态

`EngineInterfaces.kt` 目前只有接口和数据模型：

- `FutureChatRequest`
- `FutureChatResponse`
- `AiGateway`

当前没有 `AiGateway` 网络实现、聊天输入页面、模型列表请求或 API Key 存储。实际回复仍由 `LocalSpeechEngine` 从 `res/raw/white_tuantu_speech_v1.json` 选择本地语料。

## HTML 原型关键结构

原型文件：`F:\全新桌宠项目区域\白团团AI对话界面_萌系版.html`

- 萌系粉蓝紫渐变手机画框。
- 顶部返回按钮、团团头像、在线状态和亲密度。
- 空状态团团插画与快捷话题。
- 用户和团团不同样式的消息气泡。
- 输入框、快捷贴纸和道具托盘。
- 设置弹层：称呼、OpenAI 兼容接口、API Key、模型、人格设定。
- 原型已有本地模拟回复和网络聊天请求示例，但 Android 尚未实现。

## 新窗口第一阶段任务

按方案文档先实现 AI 配置，不要一开始混入完整聊天页面：

1. 增加 `AiConfig` 和本地保存层，API Key 不进日志和资源文件。
2. 实现 Base URL 规范化。
3. 实现 OpenAI 兼容 `GET {baseUrl}/models`。
4. 加入模型下拉选择和手动模型回退输入。
5. 加入 API Key、连接测试和报错按钮。
6. 将配置界面接入现有设置入口。
7. 做静态检查和必要的构建验证，再进入聊天页面。

## 第二阶段任务

- 实现 `POST {baseUrl}/chat/completions`。
- 实现聊天消息列表、空状态、思考状态和失败状态。
- 接入本地语料回退。
- 长按团团消息显示“重 roll / 删除”。
- 重 roll 保留用户原消息，删除默认只删选中的团团回复。
- 删除提供短暂撤销。

## API 约定

用户填写：

```text
https://example.com/v1
```

请求：

```text
GET  {baseUrl}/models
POST {baseUrl}/chat/completions
```

聊天请求使用 `model`、`messages`、`temperature`、`max_tokens` 字段；回复优先解析 `choices[0].message.content`。

## 验收重点

- 未配置 AI 时仍能正常使用本地陪伴语料。
- `/models` 成功返回后能选择模型。
- Base URL 末尾斜杠和误填路径不会导致重复拼接。
- API Key 不会出现在日志、错误气泡、Toast 或 Git。
- 网络失败有清晰错误提示，并能回退本地语料。
- 重 roll 不会重复堆积无限消息。
- 删除和撤销状态正确。
- 团团始终作为男孩子表达。

## 重要限制

- 不要把 HTML 直接嵌入 Android App；只参考其视觉和交互。
- 不要将真实 API Key 写入仓库。
- 不要未经用户确认推送新的改动。
- 构建失败时优先确认 F 盘 Gradle 缓存和 CI 状态，不要把缓存写入 C 盘用户目录。
