# JavaCombat Android 1.2.4

包名 `cn.javacombat.adventure`，`versionCode 124`。使用原有调试签名覆盖安装 `1.1.3` / `1.2.0` / `1.2.1` / `1.2.2` / `1.2.3` 可保留 `interactive_progress` 中的本机进度。请勿卸载或清数据。

## 核心特性（对齐 `main` v1.1 + 1.2.4 编辑器重设计）

1. **自适应编译器着色编辑器 & 多邻国 × `main` 编码工作台**（`JavaCodeEditorView.kt`、`ThemeTokens.kt`、`MainActivity.kt`）：
   - 彻底告别裸黑 Vim 文本框：默认跟随浅/深色主题并在顶栏提供 `☀/🌙` 独立切换；实时 IME 安全 Java 语法着色（关键字、类型/自定义类名、方法调用、字符串、数字、`TODO`、标点、以及中文全角符号红底告警）。
   - 顶栏集成实时静态预检状态胶囊（中文符号一键修复 / 缺分号与括号定位）、20 步撤销 `↩` 与 4 格缩进 `⇥`；左侧同步行号栏支持当前行高亮与报错行红标；横向滚动单行逻辑排布、回车智能缩进、底部内嵌智能光标定位快捷符号栏。
   - 重构实训/战场编码界面：多邻国角色任务气泡卡（模式/XP/通关徽章 + 可折叠提示）、单行胶囊难度切换器、可选折叠 `stdin`、3D 立体主运行按钮、`参考源码` 底部弹层（语法高亮 + 一键载入）与 `main` 风格诊断结果卡（含行号高亮联动与可折叠原始输出）。
2. **HyperOS 4 液态玻璃与无阴影渐进式模糊**（`GlassFrame.kt`、`HyperOs4Dock.kt`、`MotionUi.kt`）：
   - 常驻 62dp 全胶囊悬浮底栏，**完全移除底栏与滑块阴影**，API 31+ 启用 **0.5× 降采样 `RenderNode` 实时高斯模糊** + `1.42×` 饱和度增强 + 按需光学透镜折射 + 非对称果冻弹簧拖动；硬件 `RenderNode` 与动画渲染增加异常兜底。
   - **顶部与底部双层渐进式模糊**（`5.5dp` 柔雾 + `14dp` 深度模糊 + 主题薄雾，`PorterDuffXfermode(DST_IN)` 兼容至 `minSdk 26`）：顶部随 `scrollY` 动态展开（首屏标题锐利），底部将列表柔和融入底栏下方。
   - 全 App 移除原生 `AlertDialog` 与系统 `Toast`，统一采用双向开合与下滑关闭的 `GlassSheetDialog`、顶部悬浮 `GlassToastOverlay` 与升级/通关/毕业 `CelebrationOverlay`。
3. **灵动积木、新手拖拽工坊与稳定判题**（`FadedParsonsView.kt`、`TutorialEngine.kt`、`Engine.kt`、`CrashLog.kt`）：
   - 2D 战场原位嵌入 `FadedParsonsView`；新手教程第 3 步「拼出第一句」重构为暗色编号 IDE 工坊 + 即时触控拖拽槽位 + 解释浮卡 + 异步运行。
   - `Engine.kt` 采用独立 **4 MB 栈**守护判题线程、互斥锁、精简关卡载荷与完整 `Throwable` 捕获，配合 `matchAll` 零长匹配防死循环与 `MainActivity` 键盘收起/UI 回调防护；并在「我的」页内置本机 `CrashLog` 错误堆栈查看/复制入口（仅在有异常记录时显示）。
4. **高可读性移动端微课卡片**（`LessonUi.kt`、`ThemeTokens.kt`）：
   - 参考原版 `MicroBriefing.vue` 优化手机阅读效率：顶部渐变进度条、大白话英雄卡、四色语义图例胶囊、带左侧色条与编号的独立要点卡片（修复嵌套 `` `code` `` 占位符）、横向可滚暗色 Java 语法高亮代码卡（含行号与一键复制）、考场易错警示卡及双圆点分页底栏。
5. **原版 `main` 18 套立体声工作室音效**（`SoundFx.kt` + `assets/sfx/*.ogg`）：
   - 经无头 Chrome `OfflineAudioContext` 完整渲染 `main:client/src/utils/sfx.ts`（含 `1.85s` 立体声大厅卷积混响与动态压缩器）并编码为 44.1 kHz 立体声 OGG Vorbis（共 **304.7 KB**，统一 +7.4 dB 外放增益、零削波），免解包 `openFd` 直载，8 路并发保留混响尾音。
6. **全新二次元角色、统一 Boss 与定制贴图**（`Art.kt`、`DuelStageView.kt`、`Island.kt`）：
   - 6 位可切换出战英雄（「我的」页 2×3 角色画廊）：**大肥鱼**（爱吃白饭，默认）、**克劳德**（宗门圣女）、**哈基米**（富家千金）、**GLM**（总是犯困）、**千问**（大小姐）、**KIMI**（月之暗面）；所有挑战与战场 Boss 统一使用 **白龙（`boss_dragon.png`）**。
   - 全新生成并去背的星穹竞技场横幅、晶体史莱姆、符文傀儡与暗影骑士贴图；顶偏人脸裁切 `AvatarBadgeView`，浮空岛半身像柔和底部羽化。
7. **完整学习内容与 100% 离线**：
   - 8 步零基础互动启蒙学院（`TutorialEngine.kt`）、31 条随身助教（`AssistantSheet.kt`）、48 张双页微课 + 12 套交互示范（`MicroLabView.kt`）、641 题库 + 180 张原卷截图、12 模考卷 + 9 单元测、38 实训（含三阶难度与 IO/JDBC/Swing 预览）、移植 `server/fsrs.js` 与可点击 9×7 热力矩阵（`RadarHeatmapView.kt`）。
   - 无 `INTERNET` 权限、无 WebView / HTML 依赖，内含 Rhino 1.7.15.1（MPL 2.0，见 `assets/NOTICE.txt`）、**191 张原生 PNG** 与 **18 个立体声 OGG 音效**。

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
