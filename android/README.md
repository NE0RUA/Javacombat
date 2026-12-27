# JavaCombat Android 1.2.2

包名 `cn.javacombat.adventure`，`versionCode 122`。使用原有调试签名覆盖安装 `1.1.3` / `1.2.0` / `1.2.1` 可保留 `interactive_progress` 中的本机进度。请勿卸载或清数据。

## 核心特性（对齐 `main` v1.1 + 1.2.2 视听精修）

1. **HyperOS 4 液态玻璃与无阴影渐进式模糊**（`GlassFrame.kt`、`HyperOs4Dock.kt`、`MotionUi.kt`）：
   - 常驻 62dp 全胶囊悬浮底栏，**完全移除底栏与滑块阴影**，API 31+ 启用 **0.5× 降采样 `RenderNode` 实时高斯模糊** + `1.42×` 饱和度增强 + 按需光学透镜折射 + 非对称果冻弹簧拖动。
   - **顶部与底部双层渐进式模糊**（`5.5dp` 柔雾 + `14dp` 深度模糊 + 主题薄雾，`PorterDuffXfermode(DST_IN)` 兼容至 `minSdk 26`）：顶部随 `scrollY` 动态展开（首屏标题锐利），底部将列表柔和融入底栏下方。
   - 全 App 移除原生 `AlertDialog` 与系统 `Toast`，统一采用双向开合与下滑关闭的 `GlassSheetDialog`、顶部悬浮 `GlassToastOverlay` 与升级/通关/毕业 `CelebrationOverlay`。
2. **灵动原生积木模式**（`FadedParsonsView.kt`）：
   - 原位嵌入 2D 战场棋盘正下方，与「真 Java 代码」共享 `runJudge()`；配备 `FlowLayout` 自适应积木池、`LayoutTransition` 顺滑拼装区、分类色条与缩进引导、行内 `EditText` 填空、干扰陷阱抖动告警条与 360° 重置打乱动效。
3. **原版 `main` 18 套立体声工作室音效**（`SoundFx.kt` + `assets/sfx/*.ogg`）：
   - 经无头 Chrome `OfflineAudioContext` 完整渲染 `main:client/src/utils/sfx.ts`（含 `1.85s` 立体声大厅卷积混响与动态压缩器）并编码为 44.1 kHz 立体声 OGG Vorbis（共 **304.7 KB**，统一 +7.4 dB 外放增益、零削波），免解包 `openFd` 直载，8 路并发保留混响尾音。
4. **全新二次元角色、统一 Boss 与定制贴图**（`Art.kt`、`DuelStageView.kt`、`Island.kt`）：
   - 6 位可切换出战英雄（「我的」页 2×3 角色画廊）：沧澜鲸汐（默认）、绯菊典仪、星瞳猫灵、曜墨书侍、青花执扇、棱镜笛音；所有挑战与战场 Boss 统一使用 **银龙魔典（`boss_dragon.png`）**。
   - 全新生成并去背的星穹竞技场横幅、晶体史莱姆、符文傀儡与暗影骑士贴图；顶偏人脸裁切 `AvatarBadgeView`，浮空岛半身像柔和底部羽化。
   - 修复顶栏搜索图标 padding 缩放异常，统一搜索、`?` 与头像为 `42dp`。
5. **完整学习内容与 100% 离线**：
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
