<img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher_round.webp" width="96" alt="Pianoid 钢琴图标" />

# Pianoid

极简原生安卓绝对音高钢琴软件（Kotlin + Jetpack Compose + 低延迟 `AudioTrack` 合成引擎），专为辅助绝对音高辨认与横屏手机（如 OPPO Find X9s Pro，6.32" OLED 144Hz）设计。

## 核心功能

- **实时绝对音高显示**：顶部大号字体实时呈现科学音高名（如 `A4`、`C#4 / D♭4`）、固定调唱名（`Do–Si`）、精确十二平均律频率（`A4 = 440.00 Hz`）、亥姆霍兹记谱（如 `a¹`）、MIDI 编号与 `中央C` 锚点。
- **双音音程与多音和弦**：同时按下 2 个键自动显示音程（如 `大三度`、`纯五度`）与双音频率；按下 3 音及以上时显示和弦各音芯片与总跨度。
- **88 键全音域与多点触控滑音**：覆盖标准 `A0–C8`，支持多指和弦、手指滑动滑音（Glissando）、`◀ C4–F5 ▶` 八度切换（点击音域可一键回中央 C）以及 `8键 / 11键 / 15键` 密度切换。
- **内置「听音辨高」练习模式**：点击顶部 **`听音`** 随机播放当前屏幕音域内的音高，在琴键上作答；猜错提示所按音高、频率与偏高 ↑ / 偏低 ↓ 方向，支持 **`重播`**、**`答案`**（高亮目标琴键）、**`白键 / 全音`** 切换及正确率统计。
- **低延迟 16 复音合成引擎**：基于 Android `AudioTrack` 低延迟通道的零分配多谐波钢琴合成器，双精度相位累加确保音准零漂移，低音区针对手机扬声器做了泛音增强，支持 **`延音`** 开关。
- **横屏沉浸与挖孔适配**：暗色 OLED 界面、横屏全屏常亮防熄屏、自动避让前置摄像头挖孔安全区，零敏感权限。

## 钢琴音色

点顶栏的 **音色** 选择预设。应用会保存选择。听音练习中切换音色会用新音色重播当前题，保留题目和成绩。

| 预设 | 风格参考 | 听感 |
| --- | --- | --- |
| 明亮（默认） | Yamaha CFX | 起音利落，泛音鲜明 |
| 均衡 | Steinway D | 中音饱满，余音自然 |
| 温暖 | Bösendorfer 290 | 低音浑厚，触键柔和 |
| 通透 | Fazioli F308 | 高音清澈，尾音轻盈 |

四种预设均由本地合成器实时生成，琴型名称仅用于描述风格，未使用厂商采样。每个音最多叠加 12 个分音，按音区调整泛音强度和衰减。各预设的基音都遵循十二平均律（A4 = 440 Hz）。

## 目录结构

```text
Pianoid/
├── build-apk.bat                               # Windows 双击一键编译并覆盖本地 Pianoid.apk
├── app/src/main/kotlin/com/pianoid/app/
│   ├── MainActivity.kt                         # 入口 Activity、横屏沉浸与挖孔适配
│   ├── audio/                                  # 合成器、音色预设与音频渲染器
│   ├── model/                                  # 88 键音高理论与听音练习状态机
│   └── ui/                                     # 琴键几何、多点触控键盘、顶栏与音色菜单
├── app/src/test/kotlin/com/pianoid/app/        # 本地 JVM 单元测试
└── app/src/androidTest/kotlin/com/pianoid/app/ # 设备/模拟器界面测试
```

## 下载与安装

前往本仓库 [Releases](https://github.com/Era-ser/Pianoid/releases) 页面下载最新版 `Pianoid.apk` 直接安装（支持 Android 8.0–16，`minSdk 26` / `targetSdk 36`）。

## 本地构建与测试

需要 JDK 17、Android SDK Platform 37.0 和 Build Tools 36.0.0。

**Windows 一键编译**：直接双击根目录的 `build-apk.bat`，脚本会自动检测 JDK 与系统代理、生成 `app/build/outputs/apk/debug/app-debug.apk` 并覆盖根目录的 `Pianoid.apk`（这两个路径均已被 `.gitignore` 忽略，**不会上传到 GitHub**）。

**命令行方式**（Windows 下可将 `./gradlew` 换成 `.\gradlew.bat`）：

```bash
# 运行单元测试
./gradlew testDebugUnitTest

# 构建 Debug APK 到 app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleDebug

# 连接测试设备或启动模拟器后运行界面测试
./gradlew connectedDebugAndroidTest
```
