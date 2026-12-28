# JavaCombat Android 1.2.5

包名 `cn.javacombat.adventure`，`versionCode 125`。使用原有调试签名覆盖安装 `1.1.3` / `1.2.0` / `1.2.1` / `1.2.2` / `1.2.3` / `1.2.4` 可保留 `interactive_progress` 中的本机进度。请勿卸载或清数据。

## 核心特性（对齐 `main` v1.1 + 1.2.5 液态玻璃与横屏重设计）

1. **iOS 26 液态玻璃滑块 & 小米 Soft-Glass 渐进式模糊**（`LiquidGlassSlider.kt`、`GlassFrame.kt`、`HyperOs4Dock.kt`、`MotionUi.kt`）：
   - 全新 `LiquidGlassSlider` 替换教程与微课中的系统 `SeekBar`：大号折射胶囊滑块（静止 `34×22dp`、按压放大至 `46×30dp` 并随速度拉伸）、透镜内部折射放大轨道、顶部高光月牙、底部色散棱镜光边、弹起数值气泡与刻度阻尼震动/音效；全程原位更新零重建、零拖拽卡顿、`Choreographer` 空闲 0% CPU。
   - 强化 `GlassFrame` 顶部与底部双层渐进式模糊（`0.40×` 降采样、`10dp` + `22dp` 双层高斯模糊 + 主题提亮 Soft-Glass 柔雾），同时缓存 `dockSrcNode` 消除底栏拖拽时的整页重录开销；`HyperOs4Dock` 升级 1.10× 液态玻璃胶囊放大与棱镜色散光晕。
   - 编译成功/通关动效全面升级：新增 `View.animateSuccessReveal`（触感确认 + 弹性弹出 + 斜向高光扫光）、`CelebrationOverlay` 双层脉冲冲击波环 + 72 颗径向粒子 + Soft-Glass 徽章横幅，以及战场星级逐颗弹入动画。
2. **自适应宽度引擎（`AdaptiveWidthLayout.kt`）**：
   - 自动检测子视图超出容器宽度并按 `MotionCurves.EASE_IOS` 非线性曲线平滑缩放（保持等比高度，支持 `scrollFallback` 兜底），全面应用于积木代码行、微课代码示例、`jvm_flow`、`binary_search`、9×7 热力矩阵及 `for` 循环代码条。
3. **首次启动视界引导页 & 真横屏分栏模式**（`OrientationOnboardingView.kt`、`MainActivity.kt`）：
   - 首次启动展示 Soft-Glass 极光动态引导页，支持在 **竖屏专注**、**横屏分栏** 与 **跟随旋转** 间预览选择（并可在「我的」页随时切换或重看引导页）。
   - 横屏模式下重构全部核心界面：首页/单元/战场/实训/魔典/我的采用 `grid2` 双列网格；微课详情采用双页摊开阅读视图；**试炼对决**、**2D 战场** 与 **代码锻造坊** 升级为独立滚动的 `44% / 56%` 左右分栏工作台；底栏自动收拢为居中紧凑胶囊（`460dp × 56dp`）。
4. **积木逻辑修复 & 全主题浅色 Soft-Glass 统一**（`FadedParsonsView.kt`、`ThemeTokens.kt`、`LessonUi.kt`、`TutorialEngine.kt`、`MicroLabView.kt`）：
   - 重写 `FadedParsonsView` 缩进引擎：先对源块 `dedentCode` 去重缩进，再按花括号深度计算 `computeLogicalDepths`，绘制树状缩进参考线（视觉上限 4 层 + `L${depth}` 角标）并配合紧凑 `26dp` 操作键与语法高亮。
   - 彻底清理浅色模式下的刺眼纯黑块：引入 `codeHeaderBg`/`codeBorder`/`codeGutterBg`/`codeOutputFg` 等 Soft-Glass 令牌，全面适配新手第 3 步拖拽工坊、微课代码卡、实训沙箱预览、判题输出与参考源码弹层。
5. **自适应编译器着色编辑器 & 多邻国 × `main` 编码工作台**（`JavaCodeEditorView.kt`、`MainActivity.kt`）：
   - 实时 IME 安全 Java 语法着色与静态预检（中文全角符号一键修复、括号/缺分号定位）、20 步撤销 `↩`、4 格缩进 `⇥`、同步行号与报错红线、智能光标快捷符号栏、多邻国角色任务气泡卡、可选折叠 `stdin` 与 3D 立体按键。
6. **原版 `main` 18 套立体声工作室音效、新角色 & 完整离线题库**（`SoundFx.kt`、`Art.kt`、`Engine.kt`、`CrashLog.kt`）：
   - 18 套 44.1 kHz 立体声 OGG Vorbis 音效（304.7 KB，免解包 `openFd` 直载）；6 位可切换英雄（大肥鱼/克劳德/哈基米/GLM/千问/KIMI）与统一 Boss **白龙**；191 张原生 PNG；8 步新手引导、31 条助教、48 张双页微课 + 12 套交互示范、641 题 + 180 原卷截图、12 模考 + 9 单元测、38 实训、FSRS 魔典与 Rhino 1.7.15.1 离线引擎。
   - 无 `INTERNET` 权限、无 WebView / HTML 依赖，保留 `minSdk 26` 兼容。

## Gradle 一键构建与验证

环境要求：JDK 21、Android SDK `platforms;android-37.0` + `build-tools;37.0.0`、Node.js。

```bash
# 1. 安装 client 依赖（供 native-assets.mjs 读取 typescript）
npm ci --prefix client

# 2. 生成离线资源并运行领域测试（8/8 通过）
node android/native-assets.mjs
node --test android/tests/domain.test.mjs

# 3. 构建 Debug APK
cd android
./gradlew assembleDebug

# 4. 校验 APK 内 191 张 PNG（含去背透明度检查）、18 个 OGG 音效、零鸭子/WebView 与全部关卡/实训
RHINO=$(find ~/.gradle/caches/modules-2 -name "rhino-1.7.15.1.jar" | head -n 1)
java -Dfile.encoding=UTF-8 -cp "$RHINO" tests/NativeCheck.java app/build/outputs/apk/debug/app-debug.apk
```

产物路径：`android/app/build/outputs/apk/debug/app-debug.apk`
