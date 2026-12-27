# JavaCombat Android 1.2.1

包名 `cn.javacombat.adventure`，`versionCode 121`。使用原有调试签名覆盖安装 `1.1.3` / `1.2.0` 可保留 `interactive_progress` 中的本机进度。请勿卸载或清数据。

## 核心特性（已对齐 `main` v1.1 全部功能与内容）

1. **HyperOS 4 液态玻璃与统一动效系统**（`GlassFrame.kt`、`HyperOs4Dock.kt`、`MotionUi.kt`）：
   - 常驻 62dp 全胶囊悬浮底栏，API 31+ 启用 **0.5× 降采样 `RenderNode` 实时高斯模糊** + `1.38×` 饱和度增强 + 脏标记缓存（约 4× 更低 GPU 填充开销），按压/拖动时按需叠加光学透镜折射与非对称弹簧果冻拉伸。
   - 全 App 移除原生 `AlertDialog` 与系统 `Toast`，统一采用带双向开合动画与下滑关闭手势的 `GlassSheetDialog`、顶部悬浮 `GlassToastOverlay` 与升级/通关/毕业 `CelebrationOverlay`。
   - 双向页面推入/返回快照转场、按压弹簧缩放、错误抖动、错峰入场与 17 种零依赖程序化 PCM 音效（`SoundFx.kt`）。
2. **8 步零基础互动学院 + 31 条随身助教**（`TutorialEngine.kt`、`AssistantSheet.kt`）：
   - 涵盖热身翻卡、英文输入法铁律、16 张闪卡挑战、10 关符号找茬、6 词片 `HelloJava` 拼装与真实报错体验、手把手 2D 引导、8 张变量收纳盒（拖拽/点选）、`if/else` 与组合条件、`for/while/break/continue` 及 4 题毕业小测。
3. **48 张双页微课 + 12 套交互示范 + 4 色重点高亮**（`MicroLabView.kt`、`ThemeTokens.kt`）：
   - 支持「互动示范 / 考点精讲」原位切换、琥珀/天蓝/翠绿/玫红语义标注、收藏到魔典与章节目录 Bottom Sheet。
4. **60fps 2D 代码战场 + 38 个实训锻造坊**（`Art.kt`、`MainActivity.kt`）：
   - 抛物线跳步、残影、双层发光剑气、KO 击杀爆发与微震、冰/火法阵、密码门解锁金片、65 颗通关礼花、回放/单步/倍速/实时变量表、24 条中文报错翻译与全角符号检测；支持三阶难度（Lv.1 积木 / Lv.2 骨架 / Lv.3 白板 1.5× XP）、快捷符号栏与 IO/JDBC/Swing 离线检验预览。
5. **RPG 试炼 + FSRS 封印魔典 + 模考高塔**（`DuelStageView.kt`、`RadarHeatmapView.kt`）：
   - 英雄 vs 单元 Boss 延迟白条血条、Combo 脉冲、光弹/暴击/击杀/回血特效、3 张战术法术卡、简答两步破盾；精确移植 `server/fsrs.js` 与可点击 9×7 掌握度热力矩阵、错题考点排行、收藏汇总、8 条速查与一键清空二次确认；12 套模考卷 + 9 份单元测试支持答题卡 Bottom Sheet、倒计时与交卷批改报告。
6. **100% 离线与性能优化**：
   - 无 `INTERNET` 权限、无 WebView / HTML 依赖，内含 Rhino 1.7.15.1（MPL 2.0，见 `assets/NOTICE.txt`）与 193 张原生 PNG 贴图（LRU 缓存 + `onTrimMemory` 回收 + 离屏岛屿剔除 + 150ms 防抖异步存档）。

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

# 4. 校验 APK 内 193 张 PNG、零 WebView 依赖与全部关卡/实训
RHINO=$(find ~/.gradle/caches/modules-2 -name "rhino-1.7.15.1.jar" | head -n 1)
java -Dfile.encoding=UTF-8 -cp "$RHINO" tests/NativeCheck.java app/build/outputs/apk/debug/app-debug.apk
```

产物路径：`android/app/build/outputs/apk/debug/app-debug.apk`
