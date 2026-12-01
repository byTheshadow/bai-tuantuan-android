# 白团团 Android 桌宠

白团团是面向 Android 手机的系统级悬浮桌宠，包名为 `com.baituantuan.pet`，最低支持 Android 8.0 / API 26。工程使用 Kotlin + Jetpack Compose；悬浮窗由 `WindowManager`、`TYPE_APPLICATION_OVERLAY` 和前台服务承载。HTML 原型只用于视觉参考，不嵌入 App。

## 当前阶段

第一阶段已建立并通过 GitHub Actions 云端构建的可编译骨架：Compose 主页面、首次称呼本地保存、悬浮窗权限引导、前台服务启动/停止、站立默认 PNG、状态/作息模型、DataStore 接口、语料/提醒/音效/AI 接口，以及“接住星星”游戏接口。

## Kobiton 002 第二轮功能

本轮加入了面向 Android 手机的基础陪伴闭环：

- Compose 陪伴计划面板：起床、午饭、晚饭、睡觉可编辑并保存；早餐默认“团团自己吃，不打扰你”，安静时间显示“团团会安静守着你”。
- 悬浮窗长按识别：长按直接在白团团本体旁展开气泡和状态面板，不跳转到 App；点击、拖动、长按互斥，拖动超过阈值不会误触发点击。
- 状态面板：展示心情、精力、孤单、亲密度、饱腹度、当前活动，并提供喂食和小游戏入口。
- 喂食：更新 fullness、mood、energy、intimacy，并通过 DataStore 保存。
- 接住星星：提供 30 秒基础可玩循环、计分、结束结算和退出。
- 本地语料：运行时从 `res/raw/white_tuantu_speech_v1.json` 读取点击、长按、喂食和游戏候选，保留原始 80 条文本和 metadata。
- 权限返回：从悬浮窗权限页返回后，检测到权限已授予会自动继续启动前台服务。

本轮仍不嵌入 HTML、不接入网络 AI、不开发语音；代码动画和音效接口保持后续扩展位。

Android UI 的第二轮视觉基准采用 `参考以及草稿区域/kobiton-002-preview（修改版）.html`：主页面保持手机渐变背景、白团团居中、旁侧气泡和紧凑作息小条；状态与设置内容通过抽屉或悬浮层进入，避免大块设置内容平铺在手机主页面。

## 当前已有功能

已实现：

- 首次进入时询问用户称呼，并通过 Preferences DataStore 本地保存。
- 展示基础作息模型：起床 07:00、午饭 13:00、晚饭 18:00–19:00、预计睡觉 01:00、安静时间 02:00–07:00。
- 安静时间规则已经写入模型：用户主动要求和主动点击回应允许处理；不主动邀请用户玩耍。
- 引导用户授予悬浮窗权限。
- 使用 Android 前台服务和 `WindowManager` 显示透明悬浮角色。
- Android 13+ 请求通知权限，并创建低重要性前台服务通知渠道。
- Android 14 前台服务声明了 `specialUse` 类型及用途属性。
- 显示站立默认透明 PNG，并支持基础服务启动/停止。

目前只有接口或数据模型，尚未完成完整交互：早餐提醒开关/自定义时间、午晚饭提醒执行、心情推断、语料自动选择、音效播放、接住星星 UI、猜拳、日常/轻松日活动，以及网络 AI 调用。AI 当前只保留 `AiGateway` 接口。

## 本轮修改：面板视觉、心情回应、大小和贴边

本轮针对测试记录 005 完成以下修复：

- 长按状态面板的“摸摸头”和四个心情按钮改为明确的可见文字样式，避免原生按钮主题覆盖文字。
- 开心、还好、有点累、低落分别使用独立的本地触发语料，并按结果切换反馈图片。
- 状态面板增加团团大小的 `− / +` 控件，范围为 70%–135%，立即调整悬浮图片和触摸区域，并通过 DataStore 持久化。
- 拖动松手时按最近边缘吸附到左侧、右侧或底部；贴边后仍保留点击、长按和再次拖动能力。
- 复用 `被放下来.png`、`从屏幕侧边探头.png`、`趴在屏幕上.png`，对应 Android 资源为 `pet_bottom.png`、`pet_side_peek.png`、`pet_screen.png`。

本轮仍不加入新小游戏、道具库存、相机、麦克风、语音、主动邀请玩耍或实际网络 AI。

## 云端构建、运行和测试

在带 Android SDK、JDK 17 和 Gradle 的云端 Android 环境执行：

```bash
./gradlew assembleDebug
./gradlew test
```

APK 输出在 `app/build/outputs/apk/debug/app-debug.apk`。安装到 Android 手机后，首次点击“开启悬浮窗”会进入系统权限页；授权后再次点击即可启动前台悬浮服务。Android 13+ 若通知权限未授予，服务仍应保持安全运行，但通知展示能力可能受系统限制。

GitHub Actions 工作流位于 `.github/workflows/android.yml`，使用 JDK 17、Gradle Wrapper 8.7，并上传 `bai-tuantuan-debug-apk` artifact。当前电脑没有 JDK 时不要把本地失败当成工程失败，应以 Actions 日志为准；本地只适合做静态检查，或在安装 JDK/Android SDK 后再执行构建。

Kobiton 002 的云端会话排查与防错流程记录在 `测试记录-002-经验.md`。设备会话显示 `Terminated` 或 `Disconnected from server` 时，只能报告云端会话失败，不能推断 APK 构建或应用逻辑失败。

## 本次云端部署经验与防错规则

本次从空仓库到首次成功构建，依次遇到以下问题：

1. `gradle-wrapper.jar` 不完整，缺少 `org.gradle.wrapper.IDownload`，导致 `GradleWrapperMain` 启动失败。以后提交前必须确认 Wrapper JAR 是官方完整文件，并保留 `gradle-wrapper.properties`；不要只提交一个能启动主类的残缺 JAR。
2. `white-tuantu-speech-v1.json` 含连字符，Android 文件资源名不允许 `-`。资源文件名只能使用小写字母、数字和下划线，例如 `white_tuantu_speech_v1.json`。
3. Java 编译目标为 1.8、Kotlin 编译目标为 17，触发 JVM-target compatibility 错误。Android 工程使用 JDK 17 时，`compileOptions` 和 `kotlinOptions.jvmTarget` 必须保持一致。
4. 修复 JVM 配置时曾把 `compileOptions` 和 `kotlinOptions` 嵌入 `defaultConfig`，造成 Gradle DSL 结构错误。以后修改 `app/build.gradle.kts` 后必须检查每个 `{}` 的层级：`defaultConfig`、`compileOptions`、`kotlinOptions` 都是 `android` 的直接子块。
5. `pet_standing_default.png` 曾放在 `app/src/main/drawable/`，而不是 Android 资源目录 `app/src/main/res/drawable/`，所以 `R.drawable.pet_standing_default` 无法生成。所有可被 `R` 引用的图片必须位于 `app/src/main/res/<资源类型>/`。

推荐的提交前检查：

```bash
./gradlew assembleDebug --stacktrace --no-daemon
./gradlew test --no-daemon
```

并人工核对：Wrapper JAR、资源目录与文件名、JDK/Java/Kotlin 版本、Manifest 权限、Workflow 的 JDK 设置、APK artifact 路径。任何一次 Actions 失败都要以日志中最早的 `e:`、`Error:` 或资源错误为准，不要只看最后的 `Process completed with exit code 1`。

## 目录

```text
app/src/main/java/com/baituantuan/pet/
  data/       PetState、UserMood、Fullness、作息和 DataStore
  overlay/    悬浮 View、WindowManager 和前台服务
  engine/     语料、提醒、音效、AI 的接口
  game/       接住星星接口
  ui/         后续拆分的 Compose 页面
app/src/main/res/
  drawable/   站立默认角色与通知图标
  raw/        white_tuantu_speech_v1.json
```

## 资料复用说明

`white_tuantu_speech_v1.json` 保留原始 80 条文本及 emotion/state/trigger 元数据；资源 `pet_standing_default.png` 来源于资料区的“站立默认.png”。后续将继续按透明背景 PNG、代码动画和本地优先原则扩展。
