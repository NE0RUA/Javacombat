# JavaCombat Android 1.0.0 正式版

包名 `cn.javacombat.adventure`，`versionCode 131`。使用原有调试签名覆盖安装 `1.1.3` / `1.2.0` ~ `1.3.0` 测试预览版 可保留 `interactive_progress` 中的本机进度。请勿卸载或清数据。

## 核心特性（对齐 `main` v1.1 + 1.3.0 内置 HIE 一镜到底引擎与体验精修）

0. **内置 Hyper-Interaction-Engine (`cn.hie.engine`) 一镜到底动效引擎 & 体验修复**：
   - 全新独立物理与交互内核（`HiePhysics.kt`、`HieTokens.kt`、`HieOneShotMorph.kt`），采用 Apple WWDC 闭式解析阻尼弹簧 `(duration, bounce)` 与小米 HyperOS 4 Soft-Glass 规范，支持卡片→页面容器一镜到底展开与返回收拢、左侧边缘预测性跟手侧滑返回（速度接管）、原卷/实训截图从缩略图原地放大与弹回、引导页景深淡出。
   - **修复首页浮空岛滚动错位与横屏切换闪深色**：移除滚动视差漂移并增加 `Island` 渐变兜底保护；课程地图「主线课程 / 拓展秘境」切换改为原地平滑过渡，不再重建左侧浮空岛。
   - **编译成功弹窗重绘为 iOS 人脸识别式单绿勾圆圈动画**：消除双勾与文字截断，采用 `PathMeasure` 分阶段画圆+画勾+微弹性光环与触觉确认，下方居中显示「编译成功！」。
1. **Android ICU 正则闪退根治与永久校验**（`ThemeTokens.kt`、`NativeCheck.java`）：
   - 修复 `ErrorTranslator` 规则中未转义 `}` 在 Android ICU 下触发的 `PatternSyntaxException`（导致 `ExceptionInInitializerError` / `NoClassDefFoundError`），并将 `JavaSyntax.TOKEN_RE` 中括号字符类转义为 `[\{\}()\[\];]`。
   - 全部 43 条诊断正则接入 `safeRegex()` 安全封装，并在 `NativeCheck.java` 新增静态 ICU 正则合规扫描，防止未来再次回归。
2. **滑动自动隐藏悬浮底栏 & 横屏紧凑渐进模糊**（`HyperOs4Dock.kt`、`GlassFrame.kt`、`MainActivity.kt`）：
   - 首页及各顶层标签页（竖屏与横屏双栏均适用）向下滑动自动将底栏完整滑出屏幕，回滑或滑至顶部立即弹性呼出，重新点击当前底栏标签同步将双栏滚回顶部。
   - `GlassFrame` 在横屏下收窄顶部与底部模糊带，并将底部模糊高度与 `dock.alpha` 实时联动，避免阅读遮挡。
3. **类 iPhone Duo 折叠屏左右双栏横屏体系**（`MainActivity.kt`）：
   - 全 5 个顶层标签在横屏下升级为独立滚动、带垂直玻璃分隔线的双栏工作台：**学习**（左：圆角浮空岛英雄卡 + 2×2 Bento 统计 + 启蒙学院；右：课程地图）、**闯关**（左：11 关列表；右：实时 2D `Board` 预览 + 提示 + 3D 启动键）、**编程**（左：筛选 + 实训列表；右：题干/原图 + 语法高亮骨架预览 + 3D 启动键）、**复习**（左：概览 + 9×7 热力矩阵；右：6 标签单列明细）、**我的**（左：英雄与角色画廊；右：外观/视界/设置与诊断日志）。
   - 子页面同步双栏化：**单元**（左：单元概览与三大入口；右：章节列表）、**微课**（双页摊开）、**模考**（左：倒计时 + 内联 4 列答题卡与交卷；右：当前题目，旋转保留进度）、**试炼**、**2D 战场** 与 **代码锻造坊**（`44% / 56%` 独立滚动分栏）。
4. **iOS 26 液态玻璃滑块、自适应宽度引擎 & Soft-Glass 浅色主题**（`LiquidGlassSlider.kt`、`AdaptiveWidthLayout.kt`、`OrientationOnboardingView.kt`、`FadedParsonsView.kt`、`MotionUi.kt`）：
   - 大号折射胶囊滑块与零重建拖动、非线性宽度自动缩放、首次启动视界引导页、积木树状缩进参考线、浅色 Soft-Glass 代码表面、编译成功高光扫光与 72 粒子双冲击波庆典。
5. **自适应编译器着色编辑器、原版 18 套音效 & 100% 离线**（`JavaCodeEditorView.kt`、`SoundFx.kt`、`Art.kt`、`Engine.kt`、`CrashLog.kt`）：
   - 实时 IME 安全语法着色与静态预检、多邻国角色任务卡与 3D 按键；18 套 44.1 kHz 立体声 OGG 音效；6 位英雄与统一 Boss **白龙**；191 张原生 PNG；641 题 + 180 原卷截图 + 48 微课 + 38 实训 + 11 战场 + FSRS + Rhino 1.7.15.1 离线引擎，无 `INTERNET` 权限、无 WebView / HTML。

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
