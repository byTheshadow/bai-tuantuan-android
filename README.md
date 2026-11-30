# 白团团 Android 桌宠

白团团是面向 Android 手机的系统级悬浮桌宠，包名为 `com.baituantuan.pet`，最低支持 Android 8.0 / API 26。工程使用 Kotlin + Jetpack Compose；悬浮窗由 `WindowManager`、`TYPE_APPLICATION_OVERLAY` 和前台服务承载。HTML 原型只用于视觉参考，不嵌入 App。

## 当前阶段

第一阶段已建立可编译骨架：Compose 主页面、首次称呼本地保存、悬浮窗权限引导、前台服务启动/停止、站立默认 PNG、状态/作息模型、DataStore 接口、语料/提醒/音效/AI 接口，以及“接住星星”游戏接口。

## 云端构建、运行和测试

在带 Android SDK、JDK 17 和 Gradle 的云端 Android 环境执行：

```bash
./gradlew assembleDebug
./gradlew test
```

APK 输出在 `app/build/outputs/apk/debug/app-debug.apk`。安装到 Android 手机后，首次点击“开启悬浮窗”会进入系统权限页；授权后再次点击即可启动前台悬浮服务。Android 13+ 若通知权限未授予，服务仍应保持安全运行，但通知展示能力可能受系统限制。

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
  raw/        white-tuantu-speech-v1.json
```

## 资料复用说明

`white-tuantu-speech-v1.json` 保留原始 80 条文本及 emotion/state/trigger 元数据；资源 `pet_standing_default.png` 来源于资料区的“站立默认.png”。后续将继续按透明背景 PNG、代码动画和本地优先原则扩展。
