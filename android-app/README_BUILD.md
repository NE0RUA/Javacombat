# JavaCombat Android 原生版（Kotlin + Jetpack Compose + Miuix）

100% 离线可运行的原生手机端 **JavaCombat** APK 工程，采用 **Kotlin 2.5.0 + Jetpack Compose + `compose-miuix-ui/miuix` 0.9.5-rc06**（含 `miuix-blur` 渐进式模糊、`miuix-glass` 液态玻璃组件、`miuix-icons-symbol` 可变符号图标），融合暗黑曜石空间视觉与 HyperOS 4 / iOS 弹簧阻尼动效规范。

## 目录结构

- `scripts/sync_assets.py`：同步仓库 `data/` 下 5 份 JSON 数据集，并将 180 张原卷 PNG 无损压缩为 WebP（5.43 MB -> 1.42 MB，体积约 26.2%）。
- `app/src/main/assets/data/`：打包离线题库、微课、关卡、试卷与实训数据。
- `app/src/main/assets/media/`：180 张无损 WebP 原卷代码截图。
- `app/src/main/java/com/javacombat/app/`：
  - `engine/`：轻量离线 Java 子集解释器（覆盖全部 11 个 2D 战场关卡、继承多态、`ArrayList`、一/二维数组）+ 24 条中文报错诊断规则。
  - `data/`：`SQLiteOpenHelper` + `DataStore` 持久化、FSRS 复习调度、9×7 热力雷达、7 类题型判题器、内存自适应 WebP `LruCache`。
  - `audio/`：零外部音频资源的异步程序化 `SoundPool` 合成音效与 `HapticFeedbackConstants` 触感反馈。
  - `ui/theme/`：暗黑曜石 `MiuixTheme`、`AppIcons`、`ObsidianCard`、`MotionEngine`（`ProgressiveBlurTopScrim`、`rememberBlurBackdrop`、呼吸极光背景、错峰入场、流光光泽、弹簧按压、双层延迟血条、错误抖动、弧形准备度仪表盘）。
  - `ui/`：五大模块（地图 / 微课 / 战场 / 试炼 / 魔典）——顶部使用官方 Miuix `GlassTopAppBar(progressiveBlur = true)` 与 `ProgressiveBlurTopScrim` 渐进模糊消除一刀切，底部使用官方 HyperOS 4 样式可跟手拖动 `GlassNavigationBar`，配合全局可拖拽随身助教 `OverlayBottomSheet`（31 条可搜索符号词典 + 8 大高频陷阱）。

## 一键构建说明

### 环境要求
- JDK 21
- Android SDK `platforms;android-37.2` 与 `build-tools;37.0.0`（`miuix-ui/blur/glass:0.9.5-rc06` 要求 `minCompileSdk=37, minCompileMinorSdk=2`；`AndroidManifest.xml` 通过 `tools:overrideLibrary` 兼容 `minSdk=26`，API 33+ 自动启用 AGSL 实时模糊玻璃效果）
- Python 3 + Pillow（仅在重新同步/压缩 `data/` 资源时需要）

### 构建步骤

```bash
cd android-app

# 1.（可选）从上级仓库重新同步 JSON 与无损 WebP 截图
python3 scripts/sync_assets.py

# 2. 运行 JVM 单元测试（含 11/11 关卡参考解校验与 24 条报错规则）
./gradlew testDebugUnitTest

# 3. 构建可直接安装的 Debug APK
./gradlew assembleDebug
```

产物路径：`android-app/app/build/outputs/apk/debug/app-debug.apk`

> 说明：`settings.gradle.kts` 已将 Google Maven Central 镜像置于 `mavenCentral()` 之前，避免默认 Maven Central 触发 HTTP 429 限流。

## 真机安装与验证要点（Xiaomi HyperOS / Android 14+）

1. **安装方式**：
   - USB 连接开启「USB 调试」与「USB 安装」后执行：
     ```bash
     adb install -r app/build/outputs/apk/debug/app-debug.apk
     ```
   - 或将 APK 发送到手机直接点击安装（允许当前来源安装未知应用）。
2. **建议验证清单**：
   - **完全离线**：开启飞行模式启动 App，确认 5 大 Tab、641 题、180 张截图、48 张微课卡、11 关 2D 战场均秒开可用。
   - **刘海/挖孔与手势条**：在 HyperOS 全面屏手势模式下检查顶部大标题避让挖孔、底部悬浮毛玻璃胶囊导航栏避让底部手势条且可平滑滑动切换。
   - **微课手势与交互**：左右滑动 `HorizontalPager` 切换「互动示范 / 考点精讲」，点击 2×3 二维数组、栈/堆内存、多态、字符串常量池与 `substring` 滑块，点击右上角收藏星标确认同步至「魔典」。
   - **战场分屏与软键盘**：切换到 `Lv.3 代码` 点击编辑区唤起输入法，确认顶部画布自动压缩让出代码视野、底部 Java 快捷符号栏紧贴软键盘上方、语法高亮与报错中文诊断正常弹出。
   - **试炼双指缩放与法术**：筛出含原卷截图的挑错/读程题，点击全屏双指缩放与双击放大 2.5×；测试 `排错透镜 / 语法圣典 / 时光回溯` 每题限用 1 次逻辑与答错自动收录 FSRS 队列。
   - **魔典与清空保护**：展开 9×7 题型热力明细点击格子跳转试炼；测试清空错题二次确认 Bottom Sheet 后确认 XP、通关星级与收藏考点均完整保留。
   - **大字号与系统返回**：在系统设置调至 1.2× 字体确认无严重裁切；在非「地图」Tab 按系统侧滑返回应回到「地图」而非直接退出 App。
