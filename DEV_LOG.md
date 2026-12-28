# JavaCombat（爪哇战纪）开发日志 (`DEV_LOG.md`)

> 用途：持久化记录项目架构、每个任务的完成状态、关键文件/接口清单、测试验证结果以及断点续作指引。如因额度中断，任何工具/代理只需先读本文件和 `docs/2026-12-26-javacombat-design.md`，即可从「当前断点 / 下一步任务」直接继续开发。

---

## 1. 项目概览与隔离边界
- **应用目录（新建且唯一可写目录）**：`f:\Gemini-work\javacombat\javacombat-studio\`
- **设计方案**：`javacombat-studio/docs/2026-12-26-javacombat-design.md`
- **只读参考/数据源（严禁修改）**：
  - `f:\Gemini-work\javacombat\复习资料-to student\`（12 套试卷 `1.docx`–`12.doc`、9 份单元测试 PDF + 答案 `.doc`、9 份单元实训 PDF + 54 个参考 `.java`）
  - `f:\Gemini-work\javacombat\app\assets\images\`（只读挂载到 `/coco-assets/`）
  - `f:\Gemini-work\javacombat\reference-legacy-server\`（只读参考）

## 2. 本机环境基准
- **OS**: Windows
- **JDK**: `27.0.1.1`（`F:\DEV\JAVA\bin\javac.exe`、`java.exe`；需始终加 `-encoding UTF-8` 与 `-Dfile.encoding=UTF-8`）
- **Node.js**: `v24.14.0`（内置 `node:sqlite` 的 `DatabaseSync`，免装 C++ 插件）
- **Python**: `3.13.9`（已安装 `python-docx`、`pymupdf`、`Pillow`）
- **可选代理**（仅外网下载失败时启用）：`http://127.0.0.1:7897`

## 3. 技术栈
- **后端**：Node.js v24 + Express 4 + `node:sqlite` + 本机 JDK 27 多模态判题沙箱（Console/OOP、2D Arena SDK、IO 虚拟文件系统、H2-MySQL JDBC 沙箱、Swing 反射判题+可选桌面窗口）
- **前端**：Vue 3 + TypeScript + Vite 6 + Tailwind CSS 3 + Pinia + Vue Router + Monaco Editor + HTML5 Canvas 2D + Web Audio API 合成音效
- **数据流水线**：Python (`tools/ingest/`) 解析 `.docx`、`.doc`（UTF-16LE 二进制流）、`.pdf`（`pymupdf`）、`.java`（UTF-8/GBK 自适应），提取全部内嵌代码图片到 `data/media/`

## 4. 任务总览清单
- [x] **Task 0**：脚手架目录、复制设计方案、初始化 `DEV_LOG.md`、安装 root & client npm 依赖
- [x] **Task 1**：教师复习资料全量解析与校验流水线 (`tools/ingest/build_bank.py`, `doc11_12_answers.py`, `verify_bank.py`)
- [x] **Task 2**：课程地图、60 秒微课卡片、11 关 2D 战场与 3 个 `[拓展·非必考]` 秘境 (`tools/ingest/build_curriculum.py`)
- [x] **Task 3**：Java 27 SDK (`arena-sdk`, `judge-harness`, `h2.jar`, `commons-dbutils-1.7.jar`) 与多模态判题引擎 (`server/judge/`)
- [x] **Task 4**：Express 本地后端、`node:sqlite` 持久化、FSRS 调度器与 API 测试 (`server/`)
- [x] **Task 5**：前端外壳、Arcane Studio 主题、音效、HUD、大陆地图与交互微课 (`client/`)
- [x] **Task 6**：Monaco 编辑器、2D Canvas 战场播放器、三阶 Faded Parsons 与多模态代码锻造坊 (`client/`)
- [x] **Task 7**：7 大题型 RPG 战斗、封印魔典（错题间隔复习 + 9×7 雷达）与 12 套模考高塔 (`client/`)
- [x] **Task 8**：E2E 全链路联调、Windows 启动器 `启动JavaCombat.bat`、实测验证与日志收尾

## 5. 断点续作指引（供其他工具/代理接手）
1. 阅读「6. 实时进度记录」最后一条，确认最后完成的 Task 编号与已知问题。
2. 查看上面「4. 任务总览清单」中第一个 `[ ]` 的任务继续执行。
3. 每次完成一个任务后，必须更新复选框并追加一条记录（创建文件、核心接口/数据结构、验证命令及结果、下一任务）。

---

## 6. 实时进度记录

### [2026-12-26] Task 0 — 已完成
- 创建独立目录结构、复制设计方案至 `docs/2026-12-26-javacombat-design.md`。
- 安装 root 依赖（70 packages: `express`, `cors`）与 `client/` 依赖（132 packages: Vue 3, Vite 6, Tailwind 3, Pinia, Vue Router, Monaco Editor, `lucide-vue-next`）。
- 准备 `java-sdk/lib/h2.jar` (`2,651,157 B`, H2 2.3.232) 与 `java-sdk/lib/commons-dbutils-1.7.jar` (`97,075 B`)。

### [2026-12-26] Task 1 — 已完成 (`RESULT: PASS`)
- 新增文件：`tools/ingest/doc_reader.py`（纯 Python MS-CFB + Piece Table `.doc` 读取器）、`tools/ingest/doc11_12_answers.py`（`11.doc`/`12.doc` 校对答案与解析）、`tools/ingest/build_bank.py`、`tools/ingest/verify_bank.py`。
- 产出数据：`data/question-bank.json`、`data/papers.json`、`data/labs.json`、`data/media/`、`data/ingest-report.json`。
- 修复关键细节：`.doc` 跨扇区切分导致 Unit 6 选择第 5 题/`11.doc` 填空第 6 题/`12.doc` 填空第 5 题丢失（通过 `doc_reader.py` 全量恢复）；`11.doc` TF 第 3/4 题同行粘连拆分；`10.docx` `输出结果：` 标识识别及 `UniversityStudent` 末尾补全；Unit 2 填空答案 `"0"` 正则误剥离修复。
- 校验结果：`totalQuestions=635`（`mcq=185, tf=155, fill=97, bug_hunt=84, code_trace=87, coding=17, short_answer=10`），`totalPapers=21`（12 模考卷 + 9 单元测试=135 题），`totalLabs=36`（21 单元实训 + 15 真题编程），`mediaFiles=180`，`missingAnswersCount=0`，`orphan_paper_refs=0`，`missing_media_refs=0`，`uniqueVariantGroups=592`。
- 下一步：Task 2（构建 `curriculum.json`、`arena-levels.json` 与 3 个拓展秘境）。

### [2026-12-26] Task 2 — 已完成
- 新增：`tools/ingest/build_curriculum.py`，生成 `data/curriculum.json`（9 主线圣殿 + 3 个 `[拓展·非必考]` 隐藏秘境）与 `data/arena-levels.json`（11 关 2D 网格 Java 战场）。
- 拓展入库：追加 6 道拓展客观题（`question-bank.json` 总计 **641** 题）与 2 个拓展实训（`labs.json` 总计 **38** 个）。

### [2026-12-26] Task 3 — 已完成 (`ALL JUDGE TESTS PASSED!`)
- 新增并编译：`java-sdk/arena-sdk/`（6 个 Java 文件）、`java-sdk/judge-harness/`（`SandboxDB`, `JdbcHarness`, `SwingHarness`, `OopAssert`）、`tools/build-sdk.js`。
- 新增判题引擎：`server/judge/errorTranslator.js`（24 条常见报错规则，含中文全角符号、小写 `system`、`cannot find symbol` 等）、`server/judge/jdkRunner.js`、`server/tests/judge.test.js`。
- 关键修复：`lab-4-1` 教师源码接口名为 `PrintPic`（非 `Print`）；`lab-5-1` 增加 `try/catch` 交互模板；Windows 中文环境下为 `javac` 加 `-J-Duser.language=en -J-Dstderr.encoding=UTF-8`，为 `java` 加 `-Dstdout.encoding=UTF-8 -Dsun.stdout.encoding=UTF-8` 并剥离 BOM。
- 实测：`node server/tests/judge.test.js` 全 25 项通过（11/11 Arena 80-86ms、6/6 Console/OOP/Ext、3/3 报错翻译、死循环超时 4127ms 强杀、IO 虚拟目录复制 + `../` 拦截、JDBC H2-MySQL 359ms、Swing Headless 检查 167ms）。

### [2026-12-26] Task 4 — 已完成 (`ALL API TESTS PASSED!`)
- 新增：`server/db.js`（原生 `node:sqlite` `DatabaseSync`，支持 `JAVACOMBAT_DB_PATH` 环境变量）、`server/fsrs.js`（轻量间隔重复调度 + 9×7 备考雷达，排除拓展章）、`server/index.js`（导出 `createApp()`，挂载 `/media`、`/coco-assets`、`client/dist` SPA 回退与全部 REST API）、`server/tests/api.test.js`。
- 实测：`node server/tests/api.test.js` 全 9 组通过（bootstrap、profile、curriculum、静态资源、campaign 去重 641→598、错题自动入魔典、unit-test-1 交卷 100 分、9×7 雷达、HTTP 调用真实 JDK 判题 arena-1-1 获 +80 XP）。
- 下一步：Task 5–7（Vue 3 前端界面构建）。

### [2026-12-26] Task 5 — 已完成
- 新增：`client/index.html`, `vite.config.ts`, `tsconfig.json`, `tailwind.config.js`, `postcss.config.js`, `src/main.ts`, `src/style.css`（Arcane Studio 深色 + `.theme-paper` 浅色双主题）, `src/types.ts`, `src/router.ts`, `src/utils/sfx.ts`（Web Audio API 合成音效）, `src/stores/gameStore.ts`, `src/App.vue`, `src/components/TopHud.vue`, `src/components/MicroBriefing.vue`（动态 SVG 原理图：JVM 流程/栈堆内存/一二维数组/多态/异常流）, `src/views/WorldMapView.vue`（9 主线圣殿 + 3 `[拓展·非必考]` 秘境 + 新手 3 分钟引导）。

### [2026-12-26] Task 6 — 已完成
- 新增：`src/components/MonacoJavaEditor.vue`（`editor.worker?worker`、报错行红线高亮、`Ctrl+Enter` 运行）, `src/components/ErrorDiagnosticPanel.vue`（人话中文诊断 + 原始英文切换）, `src/components/FadedParsons.vue`（点击拼装/排序/填空 + 干扰块提醒）, `src/components/ArenaCanvas.vue`（HTML5 Canvas 2D 地牢/宝石/密门/敌人/英雄头像/气泡）, `src/views/ArenaView.vue`（回放/单步/倍速/实时变量表）, `src/views/CodeForgeView.vue`（Lv.1 积木 / Lv.2 骨架 / Lv.3 白板 + IO 虚拟目录树 / JDBC H2-MySQL 数据表 / Swing 组件树与桌面弹窗）。

### [2026-12-26] Task 7 — 已完成 (`vue-tsc && vite build` PASS)
- 新增：`src/views/RpgBattleView.vue`（回合制 HP/Combo/3 战术法术卡 `排错透镜`/`语法圣典`/`时光回溯` + 全部 7 类题型 + 原卷截图放大 + 简答两步关键词破盾）, `src/views/GrimoireView.vue`（FSRS 错题队列 + 9×7 掌握度热力矩阵 + 考前易错速查）, `src/views/ExamTowerView.vue`（12 套模考卷 + 9 份单元测试，倒计时自动批改并同步错题）。
- 构建修复：`MicroBriefing.vue` SVG 文本 `{{1,2,3}}` 改用 `v-text` 避免 Vue 模板插值冲突；`WorldMapView.vue` / `RpgBattleView.vue` 改用 `:src` 运行时绑定 `/coco-assets/...` 并引用真实存在的 `arena-dueling-grounds.png`。
- 实测：`npm run build:client` 通过（`2656 modules`, `9.11s`, 0 TypeScript/Vite 错误）。

### [2026-12-26] Task 8 — 已完成（全链路实测通过 🎉）
- 新增：`javacombat-studio/启动JavaCombat.bat`（一键启动服务并打开 `http://localhost:3000`）。
- 实测汇总：
  - `verify_bank.py`：`RESULT: PASS`（原始题库 635 + 拓展 6 = **641 题**，**21 份试卷**，**38 个实训**，**11 关 2D 战场**，**180 张原卷图片**，0 缺答案/0 断链）
  - `node server/tests/judge.test.js`：**25/25 PASS**（JDK 27 真实编译运行，涵盖 Arena / Console / OOP / 报错翻译 / 超时强杀 / IO 虚拟目录 / JDBC H2-MySQL / Swing）
  - `node server/tests/api.test.js`：**9/9 PASS**（REST API + `node:sqlite` + FSRS + 模考交卷 + 雷达）
  - `npm run build:client`：**PASS**（0 错误）
  - 线上 HTTP 冒烟验证：`/`、`/api/bootstrap`、`/api/curriculum`、`/api/papers`、`/api/labs`、`/api/arena-levels`、`/media/p4_image8.png`、`/coco-assets/pages/play/duck_anya.png`、`/coco-assets/pages/courses/banners/arena-dueling-grounds.png` 及 SPA 回退 `/arena/arena-1-1` 全部返回 **HTTP 200**。
  - 隔离验证：未修改 `复习资料-to student/` 或父仓库原有任何文件。
- **当前状态：全部 9 个任务（Task 0–8）已完成，可直接使用！**

### [2026-12-26] 体验升级 — 零基础交互入门教程 & 60fps 灵动动画引擎
- **全局动效系统** (`client/src/style.css`)：新增 `float-idle`、`lunge-right`/`lunge-left`、`hit-flash`、`dmg-float`、`projectile-fly`、`combo-pulse`、`card-enter`、`confetti` 关键帧与 `prefers-reduced-motion` 支持。
- **60fps 2D 战场动画引擎** (`client/src/components/ArenaCanvas.vue`)：改用 `requestAnimationFrame` 持续驱动——英雄 easeOutCubic 跳步插值 + 抛物线跃起 + 地面缩放阴影 + 落地挤压拉伸；旋转双层金色魔法传送门；悬浮闪烁宝石；敌人 Q 弹呼吸 + 实时血条；攻击剑气弧光 + 火花粒子 + 屏幕微震 + 飘字；召唤元素法阵；通关 55 颗彩色纸屑礼花。
- **战场体验增强** (`client/src/views/ArenaView.vue`)：接入 `lastEvent` / `enemiesHp` / `passedNow`，新增 **新手指令快捷条**（点击直插 `moveRight` / `collectGem` / `attack` / `for` / `if` 模板）及第一关入门引导条。
- **5 步交互式零基础入门教程** (`client/src/views/TutorialView.vue`)：
  1. 三层嵌套 Java 骨架 + 可改文案真实调用本机 JDK 27 运行 `HelloJava`
  2. 实时迷你 2D 舞台体验 `hero.动作();` 对象点号调用
  3. 四色变量盒子实验室（实测 `float pi = 3.14;` 与 `char ch = "a";` 红灯弹回陷阱）
  4. `for` 循环滑块动态演示英雄连跳收集宝石
  5. 通关路线图毕业跳转第一关战场
- **RPG 动态对决舞台** (`client/src/views/RpgBattleView.vue`)：新增英雄 vs 章节 Boss 立绘对决区，含呼吸悬浮、答对前冲+法术光弹+暴击大号飘字、答错受击闪烁与延迟白色扣血残影条。
- **入口挂载**：`client/src/router.ts` 新增 `/tutorial`、`TopHud.vue` 新增「入门教程」导航、`WorldMapView.vue` 横幅与新手弹窗主按钮直达 `/tutorial`。

### [2026-12-26] 深度升级 — 绝对零基础引导体系 & 高清电影级动效（已构建验证）
- **全局氛围与转场** (`client/src/style.css`, `client/src/App.vue`)：新增 `.jc-aurora` 呼吸极光背景层、`.jc-card` 内高光阴影、`.jc-card-interactive` 悬浮抬升、Vue `<Transition>` 转场（`page`、`slide-card`、`drawer-right`、`modal-fade`、`list-block` FLIP）、`.svg-flow-dash`、`.animate-guide-pulse`、`.animate-shock-ring`、`.animate-toast` 及 `prefers-reduced-motion` 适配；`<RouterView>` 与 toast 均接入平滑转场。
- **随身零基础助教抽屉** (`client/src/components/BeginnerGuideWidget.vue`，新增)：左下角呼吸脉冲按钮「零基础助教」，滑出右侧抽屉含 3 个标签页：按路由自适应的「本页指引」、可搜索的 19 条「符号词典」（生活化类比 + 示例）与「快速直达」；将 Tailwind v4 类名 `backdrop-blur-xs` 修正为 Tailwind v3 兼容的 `backdrop-blur-sm`。
- **6 步零基础启蒙学院** (`client/src/views/TutorialView.vue`，重写升级)：
  1. 零代码热身（3 张中文→Java 对照点选卡片）
  2. X 光逐词拆解 `HelloJava`（点词片看人话翻译）+ 本机 JDK 27 真实运行 + 「故意删掉分号试试！」直连 `ErrorDiagnosticPanel` 体验中文报错
  3. 手把手 2D 迷你实验台（`s3Coach` 金色脉冲高亮下一步该点的按钮）
  4. 变量盒子实验室（`boxFlash` 装入发光 + `float pi = 3.14;` / `char ch = "a";` 红色震动弹回）
  5. 交互式 `if / else` 开关 + `for` 循环滑块（`N=1..5`）实时驱动 `ArenaCanvas`
  6. 2 题 10 秒信心小测 + 毕业跳转 `/arena/arena-1-1`
- **High-DPI 电影级 2D 战场引擎** (`client/src/components/ArenaCanvas.vue`)：支持 `devicePixelRatio` 高清缩放（上限 2x，CSS 锁定逻辑像素）、14 颗环境萤火微粒、4 层金色残影、落地扩散水波环、朝向三角指示、双层发光剑气（外发光 + 白芯刃）、弹性带尾气泡与 65 颗通关彩色礼花。
- **积木/微课/地图/战斗全面焕新**：
  - `FadedParsons.vue`：新增「填空小提示」开关、干扰块 `animate-shake` 抖动与 `<TransitionGroup name="list-block">` FLIP 动画。
  - `ArenaView.vue`：未通关 `arena-1-1` 的新手自动默认进入 `tier = 1`（Lv.1 积木拼装）。
  - `MicroBriefing.vue`：接入 `<Transition name="slide-card">`、`.svg-flow-dash` 虚线流动与 SVG `<animateMotion>` 能量光球。
  - `WorldMapView.vue`：9 张主线圣殿卡片加入 `.jc-card-interactive` 与 `40ms` 错峰进场延迟。
  - `RpgBattleView.vue`：受击新增 `bossShockKey` 冲击波圆环，题目卡片接入 `slide-card` 切换转场。
- **验证结果**：
  - `npm run build:client`（`vue-tsc --noEmit && vite build`）：**PASS**（`2660 modules`, `9.40s`, 0 错误；仅保留 Monaco chunk 体积提示）。
  - 临时端口 `3097` + 临时 SQLite 冒烟测试（测完已关闭服务并清理临时 DB）：
    - `GET /tutorial` → `200`（含 `id="app"`）
    - `POST /api/judge` 合法 `HelloJava` → `passed=true`, `stdout="你好，爪哇世界！"`, `elapsedMs=93`
    - `POST /api/judge` 缺分号 `HelloJava` → `passed=false`, `stage="compile"`, `title="语句末尾少了分号 ;"`, `line=3`
    - `SMOKE TEST: PASS`

### [2026-12-26] 道具规则修复 & 离线全环境一键安装包（已全链路实测通过）
- **RPG 道具规则修复** (`client/src/views/RpgBattleView.vue`, `client/src/components/BeginnerGuideWidget.vue`)：
  - 修复「排错透镜」原仅排 1 项但可无限连点扣次、「语法圣典」在不适用题型误扣次且无提示的问题。
  - 改为**每道题最多使用 1 个道具且仅限 1 次**（`itemUsedThisQ` 锁定，按钮下方状态徽章显示「每题限用 1 个道具 / 本题已用：xxx」）。
  - 移除 3 张道具按钮的 `:disabled`，改为点击时拦截并触发 `rejectSpell()`：播放错误音效、按钮 + 选项区红色抖动（`animate-shake`）、顶部警示条与 Toast 中文提醒，且**不消耗道具次数、不标记 `usedHint`**。
  - 新增 `bookUnitMeta`（按 `curQ.unitId` 查卡，修复 `/battle/due` 错题突击战中「语法圣典」不可用的问题）与 `lensApplicable` / `bookApplicable` / `rewindApplicable` 判定。
  - 「时光回溯」答错后可恢复本回合扣除的 12 HP 并清空反馈重答；键盘 `1–4` 快捷键屏蔽已被「排错透镜」排除的干扰项。
  - 同步更新 `BeginnerGuideWidget.vue` 的 RPG 战斗提示文案。
- **服务端便携化** (`server/judge/jdkRunner.js`, `server/index.js`, `server/open-browser.js`)：
  - `jdkRunner.js`：`TEMP_ROOT` 改用 `JAVACOMBAT_TEMP_DIR` / 系统临时目录；`JAVACOMBAT_JDK_HOME` → 同级 `runtime/jdk` → 嵌套 `runtime/jdk` → `JAVA_HOME` → 开发机 `F:\DEV\JAVA` → `PATH` 多级定位。
  - `server/index.js`：静态资源 `COCO_ASSETS_DIR` 优先 `JAVACOMBAT_ASSETS_DIR` / 打包内 `assets/coco-assets`；新增 `GET /api/health`；默认绑定 `127.0.0.1`（避免防火墙弹窗），端口冲突时探测已有 JavaCombat 实例并复用或顺延端口（`3000..3020`），支持 `JAVACOMBAT_URL_FILE`。
  - 新增 `server/open-browser.js`（零依赖轮询 `URL_FILE` 自动弹浏览器，关闭黑框即同步结束 Node 服务）。
- **自动化打包工具链** (`tools/packager/Installer.cs`, `tools/package-release.js`, `package.json` `"package"` 脚本)：
  - `jlink` 裁剪 JDK 27（18 个必需模块，`--strip-debug --no-header-files --no-man-pages --compress=zip-6`）：**64.58 MB**（原 369.09 MB）。
  - 内置独立 `node.exe`（Node.js v24.14.0）：**87.15 MB**。
  - 仅打包 13 张实际引用的 CodeCombat PNG 贴图（767.1 KB）与全部题库/180 张原卷截图/H2+DBUtils+JDK SDK（排除 `*.sqlite*` 与 `server/tests`）。
  - C# WinForms 单文件安装器（`csc.exe` 编译，附加 `payload.zip` 与 `JCPKG001` 24B 尾标）：免管理员安装到 `%LOCALAPPDATA%\JavaCombat`、覆盖安装自动保留 `user-data\progress.sqlite`、自动生成桌面/开始菜单快捷方式与 HKCU 卸载项。
- **发布产物**（均位于 `release/`）：
  - `release/JavaCombat-Setup-v1.0-Win64.exe`：**88.45 MB**（SHA-256: `0683B99D081F43079F1AD5CBFB141CBDFA41259456CD4D7028B8006174A34DFE`）
  - `release/JavaCombat-v1.0-Win64-绿色版.zip`：**88.42 MB**（SHA-256: `91AE6A60F83E2BA7F644B1DFE04F599E1944AA886003CF27FA0E57B3EA879BAF`，含 `一键安装_JavaCombat.bat` / `直接运行_JavaCombat.bat` / `使用说明.txt`）
- **验证结果**：
  - 开发环境：`npm run build:client` PASS（10.35s）、`judge.test.js` 25/25 PASS、`api.test.js` 9/9 PASS。
  - 安装包实机测试（静默安装到含中文+空格路径 `%TEMP%\JavaCombat 测试安装`，清空 `JAVA_HOME`、`PATH=C:\Windows\System32;C:\Windows`）：
    - 文件完整性与无残留 `.sqlite` 校验：**PASS**
    - 覆盖升级保留 `user-data\progress.sqlite` 哨兵校验：**PASS**
    - 内置裁剪版 JDK 27 + Node 24 执行 `judge.test.js`：**25/25 PASS**（Arena 11/11、Console/OOP/Ext 6/6、报错翻译 3/3、死循环强杀 4106ms、IO 沙箱 120ms、JDBC H2-MySQL 428ms、Swing 206ms）
    - 安装版 HTTP 冒烟（端口 `3098`）：`/`、`GET /api/health`、`totalQuestions=641`、贴图与原卷截图全 `200`、`arena-1-1` (145ms) / `HelloJava` 中文 (105ms) / `lab-11-1` JDBC (418ms) / `lab-12-1` Swing (194ms) 全 `passed=true`
    - 绿色版 ZIP 结构校验：**PASS**（`1093 entries, 0 sqlite files`）

### [2026-12-26] 微课全考点升级 + 收藏 + 封印魔典清空与「错题知识点」（已验证）
- **全考点微课与题目归类** (`tools/ingest/build_curriculum.py`, `data/curriculum.json`, `data/question-bank.json`)：
  - 将 9 大必考单元 + 3 个拓展秘境的微课扩展为 **38 张精讲卡**（单元 1:3、2:5、3:4、4:5、5:3、6:3、8:3、11:3、12:3、拓展 E1–E3 各 2），覆盖每单元全部核心考点。
  - 每张卡片均包含 `id`、`examTag`、`plainExplain`（大白话秒懂解释）、4 色标注 `bullets`、`codeExample` 与 `trap`。
  - 新增 `classify_question_kp()` 将全部 **641 道题**精准映射到所属单元对应微课卡片（`kpId`, `kpTitle`），`missing/invalid kpId = 0`。
- **后端持久化与接口** (`server/db.js`, `server/index.js`, `server/tests/api.test.js`)：
  - `node:sqlite` 新增 `micro_favorites` 表（`card_id`, `unit_id`, `created_at`）。
  - `GET /api/bootstrap` 返回 `favoriteCardIds`。
  - 新增 `GET /api/favorites/cards`、`POST /api/favorites/cards/toggle`、`POST /api/grimoire/clear`（清空待复习与错题统计，保留 XP/等级/关卡进度与收藏）、`GET /api/grimoire/wrong-kps`（按 `totalWrongCount DESC` 聚合排序）。
- **4 色重点高亮与前端升级** (`client/src/utils/richText.ts`, `style.css`, `types.ts`, `gameStore.ts`, `MicroBriefing.vue`, `RpgBattleView.vue`, `GrimoireView.vue`)：
  - 新增 `renderRichText()`：HTML 转义后渲染 4 色语义重点（琥珀金 `**必考**`、天空蓝 `` `代码` ``、翡翠绿 `++正解++`、玫瑰红 `==易错==`），兼容深色与浅色纸质主题。
  - `MicroBriefing.vue` 升级为可滚动全考点精讲弹窗：顶部卡片切换胶囊条、每张卡片右上角 **「⭐ 收藏 / ★ 已收藏」** 按钮、SVG 原理图 + 大白话解释 + 4 色图例精讲 + 标准代码示例 + 高危陷阱。
  - `RpgBattleView.vue` 的「语法圣典」弹窗同步支持 `plainExplain`、4 色重点与收藏按钮。
  - `GrimoireView.vue` 新增 **「一键清空」** 按钮与二次确认弹窗（明示清空/保留范围）、**「⭐ 收藏的易混知识点」** 汇总区、底部 **「🎯 错题知识点」** 排行榜（按错误次数倒序、`TOP 1/2/3` 徽章、4 色重点、代码对照、可展开涉及错题明细）。
- **验证结果**：
  - `build_curriculum.py` + `verify_bank.py`：`RESULT: PASS`（38 张卡，641 题，`0` 缺失/无效 `kpId`）。
  - `npm run build:client`：**PASS**（`10.00s`，0 错误）。
  - `node server/tests/api.test.js`：**ALL API TESTS PASSED!**（含收藏增删、错题知识点降序、清空魔典保留 XP 与收藏）。
  - `node server/tests/judge.test.js`：**25/25 PASS**。
- **提示**：`release/` 目录中的 `.exe` 与 `.zip` 安装包为本次升级前生成；如需分享包含最新微课与封印魔典功能的版本，请执行 `npm run package` 重新打包。

### [2026-12-26] 微课交互教学示范 + Miuix 单页翻页与章节目录侧边栏（已验证）
- **Miuix 视觉与动效** (`client/src/style.css`)：新增 `.miuix-sheet`（26px 大圆角弹窗）、`.miuix-inset`（18px 内嵌面板）、`.miuix-pill`（触控胶囊按钮按压微缩）、横向翻页转场 `.slide-next` / `.slide-prev` 与左侧目录抽屉 `.drawer-left`，兼容深色与浅色纸质主题。
- **12 套可交互教学示范引擎** (`client/src/components/InteractiveMicroLab.vue`，新增)：按 `card.id` / `diagramType` 自动匹配互动实验：
  - `jvm_flow`（U1 编译流水线 + Win/Mac/Linux 切换 + 故意写 `java Hello.class` 报错演示）
  - `types_ops`（U2 标识符检测 / `(int)` 强制转换滑块 + `float 3.14` 报错 / `i++` vs `++i` 单步与字符串拼接顺序）
  - `control_flow`（U2 `switch` 有无 `break` 单步穿透演示 + `while` vs `do-while`）
  - `array_dims`（U2 可点击 `2×3` 二维数组 + 越界报错；拓展 E1 `ArrayList` / `HashMap` 动态演示）
  - `binary_search`（拓展 E3-c2 二分查找 `L/M/R` 折半收缩）
  - `memory_stack_heap`（U3 栈/堆/静态区逐步分配与引用共享演示）
  - `oop_polymorphism`（U4 编译看左/运行看右两阶段多态动态绑定 + `new Animal()` 报错拦截）
  - `exception_flow`（U5 `try-catch-finally` 正常/除零/`return` 轨迹单步器）
  - `string_pool`（U6 常量池 vs 堆 + `==` / `equals` + `substring(start, end)` 滑动显微镜）
  - `io_streams`（U8 字节流/字符缓冲流读取与 `close()` 锁演示）
  - `jdbc_pipeline`（U11 `setAutoCommit(false)` 事务 `commit`/`rollback` 沙盘 + `ResultSet.next()` 游标）
  - `swing_layouts`（U12 实时 `BorderLayout`/`FlowLayout`/`GridLayout` 切换 + `JTextField(cols)` 列宽滑块 + 按钮事件日志）
- **单页双步翻页 & 角落目录侧边栏** (`client/src/components/MicroBriefing.vue`，重写)：
  - 移除横向挤在一起的知识点胶囊条，改为**每次只展示 1 页**，每个知识点拆为 2 页（**第 1 页：大白话秒懂 + 交互示范** → **第 2 页：4 色考点精讲 + 代码示例 + 高危陷阱**）。
  - 底部 `上一页 / 下一页` 胶囊按钮顺序流转（第 1 页 → 第 2 页 → 下一个知识点 → 开启 Boss 战），支持键盘 `← / → / Esc`。
  - 左上角 `☰ 目录` 胶囊按钮呼出 Miuix 左侧滑出目录抽屉，完整换行显示本章节全部知识点标题、考点标签与收藏星标，并可直接跳转至任意知识点的「互动演示」或「考点精讲」页。
- **验证结果**：
  - `npm run build:client`：**PASS**（`10.10s`，0 错误）
  - `node server/tests/api.test.js`：**ALL API TESTS PASSED!**
  - 临时端口 `3096` HTTP 冒烟：`LIVE SMOKE: PASS`（`/` `200` + `/api/health` `ok: true`）。

### [2026-12-26] 全屏弹窗遮罩修复 & 独立无黑框桌面游戏客户端 `JavaCombat.exe`（已打包实测通过）
- **弹窗全屏遮罩修复** (`MicroBriefing.vue`, `WorldMapView.vue`, `GrimoireView.vue`, `RpgBattleView.vue`, `ExamTowerView.vue`, `TopHud.vue`)：全部全屏弹窗包裹 `<Teleport to="body">` 并加 `!m-0 z-[100]`，消除父级 `space-y-*` 导致的顶部 24px 漏出，并将 Tailwind v3 无效透明度 `bg-black/72` 修正为 `bg-black/75`。
- **原生桌面游戏客户端** (`tools/desktop/fetch-webview2.js`, `tools/desktop/GameHost.cs`, `tools/build-desktop.js`, `package.json` `"build:desktop"` 脚本)：
  - 自动从官方 NuGet 拉取 Microsoft WebView2 SDK `1.0.4443.33` 精简 3 个 DLL（`Core.dll` 696.4 KB、`WinForms.dll` 37.9 KB、`WebView2Loader.dll` 190.9 KB）。
  - 编译生成 `javacombat-studio/JavaCombat.exe`（60.5 KB，`/target:winexe` **零 CMD 黑框**）：Win11 深色原生标题栏、自定义图标、HiDPI 清晰渲染、深色启动闪屏、嵌入式 WebView2（隐藏地址栏/右键菜单/状态栏，保留 Ctrl+C/V/Z 供 Monaco 使用）、`F11` / `Alt+Enter` 全屏切换、单实例唤醒、Win32 Job Object 绑定确保关窗自动结束子进程 `node.exe`（无后台残留）；旧机缺失 WebView2 时自动回退 Edge/Chrome `--app=` 无边框模式。
- **安装器与绿色包全面升级** (`tools/packager/Installer.cs`, `tools/package-release.js`)：
  - 全部桌面/开始菜单快捷方式与安装完成后启动均直指 **`JavaCombat.exe`**；绿色包新增 `免安装直接运行.vbs`（无黑框直启 `payload\JavaCombat.exe`）。
  - 已包含全部最新功能（道具规则修复 + 38 张全考点微课 + 收藏 + 封印魔典清空/错题知识点 + 12 套交互教学示范 + Miuix 翻页与侧边栏 + 弹窗遮罩修复）。
  - `release/JavaCombat-Setup-v1.0-Win64.exe`：**88.79 MB**（SHA-256: `A1C3E13C020BC25A9116885B49D5FF382C05B53D99C82AE360E5D0DF87541105`）
  - `release/JavaCombat-v1.0-Win64-绿色版.zip`：**88.75 MB**（SHA-256: `4E53F079C6E7DCBF81D6141658E8B255347271C0647AE403620DB9D444FB40AA`）
- **验证结果**：
  - 工作区 `JavaCombat.exe --smoke-test --port=3099`：`WEBVIEW2_VERSION: 159.0.4402.78`，`HEALTH ok=true`，`BOOTSTRAP_TOTAL_641: OK`，`CHILD_PID_CLEANED: 27316 exited=True`，`DESKTOP_SMOKE: PASS`。
  - 静默安装到 `%TEMP%\JavaCombat 游戏安装测试`（含中文与空格，清空 `JAVA_HOME`、`PATH=C:\Windows\System32;C:\Windows`）：文件完整无残留 `.sqlite`，安装版 `JavaCombat.exe --smoke-test --port=3098` -> `DESKTOP_SMOKE: PASS`（`CHILD_PID_CLEANED: 24772 exited=True`）。
  - 绿色版 ZIP：`PASS`（`1097 entries, 0 sqlite files`）。

### [2026-12-26] Windows 10 & Windows 11 全兼容加固（已重打包验证）
- **PE 依赖与运行时审计结论**：
  - `node.exe`（v24.14.0）：OS 6.0，静态链接 CRT，零 VC++ 运行库依赖。
  - `jlink` 裁剪 `runtime/jdk/bin/`：已内置 `vcruntime140.dll`、`vcruntime140_1.dll`、`msvcp140.dll`、`ucrtbase.dll` 与全部 `api-ms-win-crt-*` DLL，纯净 Win10 无需额外装 VC++ 运行库。
  - `WebView2Loader.dll`：OS 10.0，仅依赖 `KERNEL32.dll`。
- **6 项 Win10/Win11 实坑修复**：
  1. 新增 `tools/desktop/app.manifest` 并嵌入 **`JavaCombat.exe`** 与 **`JavaCombat-Setup-v1.0-Win64.exe`**：声明 `asInvoker`（彻底消除文件名含 `Setup` 触发的 Win10/11 UAC 管理员弹窗）、Win10/11 `supportedOS`、`PerMonitorV2`、`longPathAware`。
  2. `GameHost.cs` 新增 `CreateLoopbackHttpClient()`（`UseProxy = false`），彻底免疫 Clash / VPN / 校园网系统代理对 `127.0.0.1` 的拦截。
  3. WebView2 初始化传入 `--proxy-bypass-list=127.0.0.1;localhost`，并以 `NoInlining` 安全探测 WebView2 Runtime。
  4. `GameHost.cs` 补齐 `shcore.dll` `SetProcessDpiAwareness(2)` 中间回退层（兼容早期 Win10 1507/1607）；最小窗口降至 `860×540`，小屏笔记本（`<=1180×720` 工作区）自动最大化避免遮挡。
  5. 旧版 Win10 无 WebView2 回退窗增加独立 `--user-data-dir`、`重新打开游戏窗口` 与官方 WebView2 Runtime 下载按钮；`Installer.cs` 补齐 Win10/11 深色标题栏 `DwmSetWindowAttribute`。
  6. `免安装直接运行.vbs` 改用 **UTF-16LE BOM**（修复中文 Win10/11 `wscript.exe` 报错）；`一键安装_JavaCombat.bat` 改用 `$dst=$env:DST`（安全支持含中文/空格/引号的用户目录）。
- **最终发布产物**：
  - `release/JavaCombat-Setup-v1.0-Win64.exe`：**88.79 MB**（SHA-256: `D2C8E3E628292A24B5BCE431946C6A90621642A72D23ECEEE022CEC29C5F4876`）
  - `release/JavaCombat-v1.0-Win64-绿色版.zip`：**88.75 MB**（SHA-256: `183A0E55302883742DAA2C73274F7FB12594595BBEC15BBA08B94C1947CFDAF2`）
- **验证结果**：
  - 双 EXE 内嵌 manifest 校验（`asInvoker` + `8e0f7a12-bfb3-4fe8-b9a5-48fd50a15a9a` + `PerMonitorV2` + `longPathAware`）：**PASS**
  - 工作区 `JavaCombat.exe --smoke-test --port=3099`（注入无效代理 `HTTP_PROXY=http://127.0.0.1:1`）：**PASS**（`CHILD_PID_CLEANED: 6492`）
  - 静默安装到 `%TEMP%\JavaCombat Win10适配测试` + 清空 `PATH`/`JAVA_HOME` + 无效代理自检：**PASS**（`CHILD_PID_CLEANED: 14448`）
  - 绿色版 ZIP：`免安装直接运行.vbs` UTF-16LE BOM (`FF FE`) 与 `cscript //nologo` 解析 **PASS**，`一键安装_JavaCombat.bat` 使用 `$env:DST` **PASS**。

### [2026-12-26] iOS 毛玻璃视觉体系 + 星光图标闪屏 & 鸿蒙风格粒子消散开场（已重打包验证）
- **iOS 毛玻璃视觉系统** (`client/src/style.css`, `client/src/components/TopHud.vue`)：
  - 深/浅双主题切换为 iOS 色系（暗夜 `#07080d` / 浅色 `#f2f2f7`、蓝 `#0a84ff`、金 `#ff9f0a`、绿 `#30d158`、红 `#ff453a`）与 SF Pro / PingFang SC 抗锯齿字体。
  - `.jc-card` 升级 22px 圆角 + `backdrop-filter: saturate(180%) blur(24px)` + 顶部镜面高光线；按钮统一为触控胶囊 `.jc-btn-primary` / `.jc-btn-secondary`；`.jc-aurora` 升级液态多光球氛围壁纸；`.miuix-sheet` 升级 28px 高斯玻璃弹窗。
  - `TopHud.vue` 升级 iOS 半透明顶栏 `.jc-ios-topbar`、Squircle 应用图标与居中玻璃分段胶囊导航栏。
- **启动星光图标 + 高斯模糊 + 鸿蒙风格粒子消散** (`client/src/components/LaunchSplash.vue`, `client/src/App.vue`)：
  - 启动覆盖全屏 `blur(38px) saturate(165%)` 高斯模糊遮罩，居中绘制 `112×112` iOS 圆角图标，边缘环绕 **2 条金色/冰蓝流光弧** 与 **22 颗动态闪烁四角星光**。
  - 待 `bootstrap` 与 `curriculum` 就绪后，采样图标真实像素（`step=4px`）沿右上→左下对角波浪逐块**爆裂化作发光星尘粒子飘散**（`destination-out` 渐进消隐），同时高斯模糊 `38px → 0px` 淡出、主页面 `scale(0.985) → 1` 平滑浮现；支持 `prefers-reduced-motion` 优雅降级。
- **原生桌面客户端同步星光闪屏** (`tools/desktop/GameHost.cs`)：新增双缓冲 GDI+ `StarlightSplashPanel`（深空光球背景 + Squircle 图标 + 60fps 边缘四角星光闪烁与流光弧），无缝衔接 Vue 粒子消散动画，彻底告别进度条加载页。
- **打包洁净修复** (`tools/package-release.js`)：额外排除开发期生成的 `data/webview2-cache/`（12.18 MB）。
- **最终发布产物**：
  - `release/JavaCombat-Setup-v1.0-Win64.exe`：**88.79 MB**（SHA-256: `BD7237D0B89076A2A4A0516696798A07D3B5663D55AAAE410738AEE6B34C5B3D`）
  - `release/JavaCombat-v1.0-Win64-绿色版.zip`：**88.76 MB**（SHA-256: `C64723E5179234021BCC709D799D8A22EAD8931B2B883D1B6D96F7C4583DE7B4`）
- **验证结果**：
  - `npm run build:client`：**PASS**（`9.73s`，0 错误）；`api.test.js`：**ALL API TESTS PASSED!**
  - `JavaCombat.exe`（`69.0 KB`）：工作区与静默安装版（中文+空格路径、清空 `PATH`/`JAVA_HOME`、注入无效代理）均 `DESKTOP_SMOKE: PASS`，子进程干净退出。
  - 绿色版 ZIP：`PASS`（`1097 entries, 0 cache/sqlite`）。

### [2026-12-26] 60fps 性能优化 + 默认最大化 + 零文字无缝衔接 Apple Intelligence × Gemini 辉光开场（已重打包验证）
- **性能瓶颈根治**：
  - `LaunchSplash.vue`：移除逐帧修改 `backdrop-filter: blur(...)` 的重绘灾难，改为**静态 GPU 高斯模糊层 + 纯 `opacity` 淡出**；Canvas 从全屏缩至居中 `440×440` 舞台（`dpr <= 1.5`）；预烘焙 3 张凹弧四角 **Gemini 星光精灵贴图**，取消全部逐帧 `shadowBlur` / `createRadialGradient` / `save/restore`；粒子采样调优为 `step=6`（`~240–270` 颗，`fillRect` + 精灵贴图）。
  - `style.css`：保留单层 `.jc-ios-topbar`（`blur(18px)`）与 `.miuix-sheet`（`blur(22px)`）毛玻璃，移除重复卡片/次级按钮上的嵌套 `backdrop-filter`；`.jc-aurora` 转为零重绘静态液态多光球壁纸。
  - `GameHost.cs`：`StarlightSplashPanel` 静态背景+光球+图标缓存进 `_staticBgCache` Bitmap（仅窗口尺寸变化重绘），动画定时器调优至 `33ms`，**窗口默认 `FormWindowState.Maximized` 最大化启动**。
- **零文字无缝衔接 & Apple Intelligence × Gemini 辉光**：
  - 启动第 0ms 即显示纯高斯氛围 + 正中 `112×112` Squircle 图标 + **旋转彩虹流光环**（`#38bdf8 → #4285f4 → #8b5cf6 → #ec4899 → #fb923c → #fde047`）+ **凹弧四角星光闪烁**，**无任何“正在加载xxx”文字**（仅异常/回退模式显示提示）。
  - Vue 首帧绘制完毕后发送 `chrome.webview.postMessage('SPLASH_READY')`，`GameHost.cs` 通过 `WebMessageReceived` 即刻无缝隐藏原生闪屏（附 `1200ms` `NavigationCompleted` 兜底），零闪烁衔接鸿蒙风格粒子消散与主页面淡入。
- **最终发布产物**：
  - `release/JavaCombat-Setup-v1.0-Win64.exe`：**88.79 MB**（SHA-256: `A0548049881D8002EFE047331AD86EA55F3D569E81CB7E506253A8A46AC58C91`）
  - `release/JavaCombat-v1.0-Win64-绿色版.zip`：**88.76 MB**（SHA-256: `95BB0727F5C41595688BF6AE4BDA954FACC05A0CB52FABBB8679F3582ADB1368`）
- **验证结果**：
  - `npm run build:client`：**PASS**（`9.57s`，0 错误）
  - 工作区 & 静默安装版 `JavaCombat.exe`（`71.0 KB`，清空 `PATH`/`JAVA_HOME` + 无效代理）：`DESKTOP_SMOKE: PASS`，子进程干净退出
  - 绿色版 ZIP：`PASS`（`1097 entries, 0 cache/sqlite`）

### [2026-12-26] 单段开场动画 + 主页面预模糊截图背景 + 仅保留单文件 EXE 安装包（已重打包验证）
- **主页面真实预模糊截图** (`tools/generate-splash-bg.js`, `client/public/splash-bg.jpg`, `client/src/App.vue`, `client/index.html`)：
  - `App.vue` 支持 `?nosplash=1` 跳过闪屏；`generate-splash-bg.js` 启动临时服务并用无头 Edge 抓取 `1600×900` 主页面截图（`282.5 KB`, `std=[24.3, 20.2, 17.9]`），经 Pillow `GaussianBlur(radius=28)` + 18% `#07080d` 暗调叠加生成 `client/public/splash-bg.jpg`（`22.6 KB`, `23142 B`），并在 `index.html` 加 `<link rel="preload" as="image" href="/splash-bg.jpg" />`。
- **单段无缝开场（彻底移除两段切换与实时模糊）** (`client/src/components/LaunchSplash.vue`, `tools/desktop/GameHost.cs`)：
  - `GameHost.cs` 移除 `StarlightSplashPanel` 全部原生 GDI+ 定时器、图标、流光环与星光绘制，改为极简 `StaticSplashCoverPanel`：仅以 `object-fit: cover` 等比绘制静态 `splash-bg.jpg`（文件读入内存流立即释放句柄，尺寸变化缓存 Bitmap，零动画、零文字）。
  - `LaunchSplash.vue` 彻底移除 `backdrop-filter` / `WebkitBackdropFilter`，改为渲染同一张 `splash-bg.jpg` + 纯 GPU `opacity` 淡出；待图片 `@load`（或 `160ms` 兜底）且首帧 rAF 绘制后发送 `SPLASH_READY`，图标 + Apple Intelligence × Gemini 辉光 + 凹弧四角星光以 `scale(0.92→1)` 优雅入场并接鸿蒙粒子消散，全程仅一段动画且零卡顿。
- **仅保留单文件 `.exe` 安装包** (`tools/package-release.js`)：
  - 移除绿色版 `.zip` 构建逻辑（`PORTABLE_DIR`、`buildPortableHelpers`、`writeCrlfUtf16LeBom`），新增 `client/dist/splash-bg.jpg` 前置校验，并自动清理旧版 `JavaCombat-v1.0-Win64-绿色版.zip`。
- **最终发布产物**（仅此 1 个文件）：
  - `release/JavaCombat-Setup-v1.0-Win64.exe`：**88.81 MB**（`93125159` B，SHA-256: `A35632837E38042496D36B3B0F31D6433F374A118E3CE3179CAB2D01E79D7085`）
- **验证结果**：
  - `npm run build:client`：**PASS**（`9.32s`，0 错误，`client/dist/splash-bg.jpg` `23142 B`）。
  - `release/` 目录仅保留 `JavaCombat-Setup-v1.0-Win64.exe`（0 个 `.zip`）。
  - 工作区 `JavaCombat.exe`（`66.0 KB`）`--smoke-test --port=3099`：`DESKTOP_SMOKE: PASS`，`BOOTSTRAP_TOTAL_641: OK`，`CHILD_PID_CLEANED: 14756 exited=True`。
  - 静默安装到 `%TEMP%\JavaCombat FinalExeCheck`（清空 `PATH`/`JAVA_HOME` + 无效代理）：`INSTALL_EXIT=0`，`HAS_EXE=True`，`HAS_SPLASH_BG=True`，`LEAKED_SQLITE=0`，`LEAKED_WV2_CACHE=False`，`DESKTOP_SMOKE: PASS`（`CHILD_PID_CLEANED: 19552 exited=True`），测试后已清理临时目录。

### [2026-12-26] 终版视觉打磨：双向 iOS 非线性动效 + Miuix 上下渐进模糊 + 移除浅色模式（已重打包验证）
- **全弹窗双向出现/消失动画 & 全局 iOS 非线性曲线** (`client/src/style.css`, `TopHud.vue`, `MicroBriefing.vue`, `WorldMapView.vue`, `GrimoireView.vue`, `RpgBattleView.vue`, `ExamTowerView.vue`, `BeginnerGuideWidget.vue`, `App.vue`, `LaunchSplash.vue`)：
  - 定义 `--ease-ios: cubic-bezier(0.32, 0.72, 0, 1)`、`--ease-ios-spring: cubic-bezier(0.22, 1.24, 0.36, 1)` 等曲线，统一替换全部过渡与关键帧（仅保留连续旋转的 `aiGlowSpin` 与 `svgFlowDash` 线性）。
  - 全部 7 个弹窗 + 右侧助教抽屉 + Toast 均在 `<Teleport to="body">` 内包裹 `<Transition>`（`modal-fade` / `drawer-right` / `toast-pop`），移除冲突的 `animate-pop`；`MicroBriefing.vue` 改为常驻挂载 + `displayUnit` 缓存避免关闭闪白。
- **Miuix 上下端渐进模糊（单层遮罩 GPU 友好）** (`style.css`, `TopHud.vue`, `App.vue`)：
  - 新增 `.jc-miuix-top-blur`（`104px`）与 `.jc-miuix-bottom-blur`（`72px`），每侧仅 1 次 `mask-image` 渐进 `backdrop-filter`，去除顶栏硬边框与 `<nav>` 嵌套模糊；`<main>` 增加 `pb-20` 避让底部渐进遮罩。
- **移除浅色模式 & 纯暗黑曜石视觉升级** (`style.css`, `gameStore.ts`, `TopHud.vue`, `MonacoJavaEditor.vue`, `ArenaView.vue`, `CodeForgeView.vue`, `WorldMapView.vue`)：
  - 移除全部 `html.theme-paper` 样式、主题切换按钮及 `applyTheme` 逻辑；Monaco 锁定 `vs-dark`；重绘 `WorldMapView.vue` 主视觉横幅（渐变光斑 + 右侧羽化贴图 + 玻璃 KPI 块 + 胶囊按钮）与九大圣殿卡片。
- **重刷预模糊背景 & 最终单文件安装包**：
  - `node tools/generate-splash-bg.js` 重新抓取新暗黑主页面（`1600×900`, raw `223.4 KB`, `std=[23.4, 19.5, 17.6]`）并生成 `client/public/splash-bg.jpg`（`21.9 KB`）。
  - `release/JavaCombat-Setup-v1.0-Win64.exe`：**88.81 MB**（`93125118` B，SHA-256: `B9E8C8B32D864A743C7D9BE4319A67191AD43FE28A7392218CA3584535F408BA`）
- **验证结果**：
  - `client/src/` 残留检查：零 `theme-paper` 样式 / `toggleTheme` / `applyTheme` / `jc-ios-topbar` / `animate-toast`（仅保留 `gameStore.ts` 中防御性 `classList.remove('theme-paper')`）。
  - `npm run build:client`：**PASS**（`9.30s`，0 错误）。
  - `release/` 仅含 `JavaCombat-Setup-v1.0-Win64.exe`。
  - 工作区 `JavaCombat.exe`（`66.0 KB`）`--smoke-test --port=3099`：`DESKTOP_SMOKE: PASS`，`BOOTSTRAP_TOTAL_641: OK`，`CHILD_PID_CLEANED: 13004 exited=True`。
  - 干净环境静默安装 `%TEMP%\JavaCombat FinalV1`（清空 `PATH`/`JAVA_HOME` + 无效代理）：`INSTALL_EXIT=0`，`HAS_EXE=True`，`HAS_SPLASH_BG=True`，`LEAKED_SQLITE=0`，`LEAKED_WV2_CACHE=False`，`DESKTOP_SMOKE: PASS`（`CHILD_PID_CLEANED: 4376 exited=True`），临时目录已清理。

### [2026-12-26] 全量程序化音效系统 + 双主题自适应环境 BGM（已重打包验证）
- **Web Audio 合成与母带引擎** (`client/src/utils/sfx.ts`，重写)：
  - 单例 `AudioContext` + `DynamicsCompressorNode`（`-14dB / 4:1`）+ 程序化双声道大厅混响 `ConvolverNode`（`1.85s` 脉冲响应，零外部音频文件）+ 平滑 `sfxBus` / `bgmBus` 淡入淡出总线；切到后台（`visibilitychange`）自动淡出暂停调度。
  - **首击必响 & 桌面自动播放解锁**：`withSfx()` 遇 `suspended` 先 `resume()` 再播放，安装一次性 `pointerdown/keydown` 解锁与 `tryStartAudioOnBoot()`；`tools/desktop/GameHost.cs` 为 WebView2 与回退浏览器注入 `--autoplay-policy=no-user-gesture-required`。
  - **18 种精细合成音效**：`click`、`tick`、`modalOpen`、`modalClose`、`pageTurn`、`splashChime`、`step`、`compileRun`、`spell`、`attack`、`crit`、`shieldBreak`、`hurt`、`error`、`victory`、`levelUp`、`gem`、`clear`。
  - **双主题自适应循环 BGM**（`120ms` 前瞻调度，低 CPU）：
    - `explore`（`68 BPM` 温暖大九和弦 Pad + 钢片琴琶音 + 根音低音）：地图/教程/锻造/魔典。
    - `battle`（`92 BPM` 多利亚冒险和弦 + 律动木琴贝斯 + 琶音）：2D 战场/RPG 试炼/模考高塔。
- **全页面接入 & 独立开关胶囊** (`App.vue`, `gameStore.ts`, `TopHud.vue`, `LaunchSplash.vue`, `MicroBriefing.vue`, `BeginnerGuideWidget.vue`, `ArenaView.vue`, `CodeForgeView.vue`, `RpgBattleView.vue`, `GrimoireView.vue`, `ExamTowerView.vue`)：
  - `TopHud.vue` 升级为双键玻璃胶囊：**背景音乐（`Music`）独立开关**（`localStorage` 持久化 `jc_bgm_enabled`）+ **全部音效总开关**；点击开 BGM 会自动解除总静音。
  - `App.vue` 监听路由自动切换 `explore`/`battle` BGM 氛围；`gameStore.syncReward()` 升级触发 `sfx.levelUp()`；开场/弹窗开合/微课翻页/英雄走位/编译运行/法术/清空魔典/模考导航全面接入专属音效。
- **最终发布产物**：
  - `release/JavaCombat-Setup-v1.0-Win64.exe`：**88.81 MB**（`93128438` B，SHA-256: `1F74E23095B2EBD0F70E80F6311B379C77BAAA5CE81EEECA574AD93E5D5EDCBF`）
- **验证结果**：
  - `npm run build:client`：**PASS**（`9.46s`，0 错误）。
  - `release/` 仅含 `JavaCombat-Setup-v1.0-Win64.exe`。
  - 工作区 `JavaCombat.exe`（`66.0 KB`）`--smoke-test --port=3099`：`DESKTOP_SMOKE: PASS`，`BOOTSTRAP_TOTAL_641: OK`，`CHILD_PID_CLEANED: 1724 exited=True`。
  - 干净环境静默安装 `%TEMP%\JavaCombat AudioCheck`（清空 `PATH`/`JAVA_HOME` + 无效代理）：`INSTALL_EXIT=0`，`HAS_EXE=True`，`HAS_SPLASH_BG=True`，`LEAKED_SQLITE=0`，`LEAKED_WV2_CACHE=False`，`DESKTOP_SMOKE: PASS`（`CHILD_PID_CLEANED: 27484 exited=True`），临时目录已清理。

### [2026-12-26] 安装器高 DPI 错位修复 + 跟随 Windows 系统主题 + README 与截图
- **安装器重构** (`tools/packager/Installer.cs`)：
  - 将固定像素绝对定位 `Location/Size` + `AutoScaleMode.Font` 全部重构为 `TableLayoutPanel` + `FlowLayoutPanel` 响应式流式布局 + `DeviceDpi / 96f` 动态缩放 + `GetPreferredSize()` 自适应窗口高度，彻底解决 Windows 125% / 150% / 175% 缩放下的文字错位、遮挡与裁切。
  - 新增 `ThemePalette`：读取 `HKCU\Software\Microsoft\Windows\CurrentVersion\Themes\Personalize\AppsUseLightTheme` 自动跟随 Windows 浅色/深色主题，同步设置 DWM 原生标题栏深浅色，并监听 `SystemEvents.UserPreferenceChanged` 支持实时切换；`Program.Main()` 补齐 HiDPI 初始化。
- **文档与截图**：
  - 新增 `tools/capture-readme-screenshots.js` 抓取 6 张 `1440×900` 实机截图至 `docs/screenshots/`（`world-map.png`, `tutorial.png`, `arena.png`, `forge.png`, `grimoire.png`, `exams.png`，全部通过 Pillow `max_std > 12` 校验）。
  - 新增 `README.md`（功能介绍、页面截图、安装说明、技术栈、本地开发指令，标注使用 AI 工具 **GPT6.3astra** 和 **Gemini4Neon**）与 `.gitignore`。
- **最新安装包**：
  - `release/JavaCombat-Setup-v1.0-Win64.exe`：**88.82 MB**（SHA-256: `2AA87CC93EFD49569CA0A9D16D08B165A0CCCC376FBAB960E940686EF5D5A4DD`）

### [2026-12-26] 极简安装器 + 全量去除「爪哇」音译 + 推送 GitHub
- **安装器极简化** (`tools/packager/Installer.cs`)：移除副标题、描述文案、长提示语，仅保留图标+`JavaCombat v1.0`、安装目录选择、3 个勾选项、`下一步`/`取消` 按钮（安装中展开细进度条与百分比），保留 Windows 浅/深主题自动跟随与 HiDPI 自适应布局。
- **去除音译字样**：将前端、桌面端窗口标题、安装器、快捷方式名、`package.json`、`README.md` 及 `package-release.js` 中全部「爪哇」替换为 `Java` / `JavaCombat`；重刷 `splash-bg.jpg` 与 6 张 README 截图。
- **最新安装包**：
  - `release/JavaCombat-Setup-v1.0-Win64.exe`：**88.83 MB**（SHA-256: `0F86142D1A08A46B2BAE0FD2F997E7577EE957FDCB1BE2A8582C6D1356EE1F67`）
- **截图修复**：`capture-readme-screenshots.js` 与 `generate-splash-bg.js` 截图前调用 `PATCH /api/profile { onboarded: 1 }` 跳过新手引导弹窗，重截 `docs/screenshots/world-map.png`（`533.2 KB`, `max_std=40.5`）与 `client/public/splash-bg.jpg`（`31.6 KB`，原始 `600.1 KB`, `std=[38.9, 34.5, 32.3]`），视觉复核零弹窗遮挡、零「爪哇」字样。

### [2026-12-27] v1.1 版本发布 — 绝对零基础 8 步互动启蒙学院 & 31 条词典
- **全新 8 步零基础新手教程** (`client/src/data/tutorialData.ts`, `client/src/views/TutorialView.vue`)：
  1. `编程与电脑`：生活口令对照翻卡 + **英文输入法铁律**（`Shift` 切英文，对比英文 `;` vs 中文 `；`）。
  2. `单词与符号`：**16 张高频英文单词卡**（门牌/数据/判断/循环 4 分类，含中文谐音读法、原意、生活比喻、1 行代码与「已记住」打卡）+ **10 组中英文符号避坑对照表**（`;`, `""`, `''`, `()`, `{}`, `.`, `=`, `==`, `!=`, `//`）。
  3. `第一句代码`：`HelloJava` X 光逐词拆解 + 本机 JDK 27 实跑 + 故意删分号 `;` / 故意打中文全角分号 `；` 报错体验。
  4. `手把手 2D`：金色脉冲指引 2D 舞台体验 `hero.动作();` 并实时生成 Java 指令日志。
  5. `变量收纳盒`：5 种盒子（`int`, `double`, `char`, `String`, `boolean`）+ 6 个正反试装按钮 + `=` 与 `==` 直观对比。
  6. `if / else 判断`：拖动血量滑块实时演练 `if / else if / else` 三分支与布尔值反馈，外加 `&& / || / !` 组合条件宝箱开关实验。
  7. `for / while 循环`：`for (int i = 0; i < N; i++)` 三零件彩色解剖 + **单步执行轨迹 & 一键自动 2D 连跳**；`while (hp < 100)` 喝药模拟器；`break` vs `continue` 5 格炸弹走廊演示。
  8. `实战小测毕业`：4 道信心小测（分号、`char` 单引号、`if/else` 判读、`for` 执行次数）与毕业直通第一关。
- **随身助教 & 版本升级** (`BeginnerGuideWidget.vue`, `WorldMapView.vue`, `ArenaView.vue`, `package.json`, `client/package.json`, `server/index.js`, `GameHost.cs`, `app.manifest`, `Installer.cs`, `package-release.js`, `README.md`)：
  - 随身词典从 19 条扩充至 **31 条**（补齐 `!=`, `//`, `System.out.println`, `boolean`, `true/false`, `else if`, `&&/||/!`, `while`, `i++`, `break`, `continue`, `return`）。
  - 全项目版本号升级至 **`1.1.0` / `v1.1`**；兼容工作区移动后的 `Codecombat/app/assets/images/` 开发资源路径（`server/index.js`, `tools/build-desktop.js`, `tools/package-release.js`）。
- **最新安装包**：
  - `release/JavaCombat-Setup-v1.1-Win64.exe`：**88.84 MB**（`93155637` B，SHA-256: `313F1ED70EBF32265427D715343C73B00EDD63A99A1942EC1F1AE8D3BE02687B`）
- **验证结果**：
  - `npm test`：**PASS**（`judge.test.js` 25/25 + `api.test.js` 12/12）；`npm run build:client`：**PASS**（`9.88s`）。
  - 视觉复核 `tutorial.png` / `world-map.png`：8 步胶囊整齐无遮挡、英文输入法铁律可见、主页面无弹窗无「爪哇」。
  - 干净环境静默安装 `%TEMP%\JavaCombat V11Check`：`INSTALL_EXIT=0`，`HEALTH {"ok":true,"app":"JavaCombat","version":"1.1.0"}`，`BOOTSTRAP_TOTAL_641: OK`，`LEAKED_SQLITE=0`，`LEAKED_WV2_CACHE=False`，`DESKTOP_SMOKE: PASS`（`CHILD_PID_CLEANED: 13224 exited=True`）。

### [2026-12-27] v1.1 教程深化：Step 2 主动回忆闪卡/找茬 + Step 3 拖拽拼装工坊
- **Step 2 (`单词与符号`) 重构** (`client/src/data/tutorialData.ts`, `client/src/views/TutorialView.vue`)：
  - 移除双排 16 卡平铺列表，改为高专注单卡模式：**「闪卡速记挑战」**（每次 1 张，含谐音线索 + 3 选 1 主动回忆猜词 + 直接翻看详解 + 进度条与可折叠词表跳转）与 **「符号找茬 (10 关)」**（真实代码行挖空 `[ ? ]` 二选一辨认英文/中文符号，答对展示比喻与键盘提示）。
- **Step 3 (`拼出第一句`) 重构**：
  - 移除直接展示完整代码的做法，改为学徒式**发光词片拖拽/单击拼装工坊**（6 个词片：`public`, `class`, `HelloJava`, `public static void`, `main`, `System.out.println`）。
  - 自动显示进位缩进标尺（`····` / `········`）与自动补全标点（`{`, `(String[] args) {`, `("...")`, `;`, `}`, `}`），底部显著提醒**自己手写时需注意 Tab 缩进、成对括号与英文标点**；拼齐 6 格解锁本机 JDK 27 实跑及故意缺分号/中文分号报错体验。
- **最新安装包**：
  - `release/JavaCombat-Setup-v1.1-Win64.exe`：**88.85 MB**（SHA-256: `B0182E0F67D8D2E2875F816FF87817ACF1021B1E6AE15306BF7683BE9D5B966E`）

### [2026-12-27] v1.1 Step 3 气泡提示、Step 5 拖拽收纳盒与全单元微课完备化（42+6 卡）
- **Step 3 (`拼出第一句`) 交互调整** (`client/src/data/tutorialData.ts`, `client/src/views/TutorialView.vue`)：
  - 移除单击自动填入，改为点击词片在其**上方**弹出 `.pop-tip` 气泡卡片（展示「📌 介绍 / ⚡ 作用 / ✍️ 用法」），需**按住词片拖入**下方对应槽位；拖拽开始或点击空白处/关闭按钮自动收起气泡。
- **Step 5 (`变量收纳盒`) 纯拖拽分类重构** (`client/src/data/tutorialData.ts`, `client/src/views/TutorialView.vue`)：
  - 改为仅支持**拖拽**将下方 8 张纯值/表达式卡片（`999`, `5 / 2`, `3.14`, `'A'`, `"亚瑟"`, `"100"`, `false`, `"a"`）拖入上方 5 个类型盒（`int`, `double`, `char`, `String`, `boolean`；已取消点击放入）。
  - 放错触发对应盒子抖动、红框与 `explainVarDropError()` 精准原因提示（如整数相除截断、双引号 `"100"` 不是整数、`"a"` 与 `'A'` 区分）。
- **全单元微课扩充至 42 张主线卡 + 6 张拓展卡** (`tools/ingest/build_curriculum.py`, `client/src/components/InteractiveMicroLab.vue`, `data/curriculum.json`)：
  - 保留全部旧卡片 ID，新增 10 张主线微课卡：`u1-c4`（注释规范）、`u2-c6`（方法/Scanner/parseInt）、`u3-c5`（多类协作与空指针）、`u4-c6`（内部类与线程 Runnable）、`u4-c7`（83 道挑错与 81 道读程避坑指南）、`u5-c4`（异常追踪与业务校验）、`u6-c4`（Math/Random/日期 API）、`u8-c4`（IO 选型与三大模板）、`u11-c4`（DBUtils ResultSetHandler 全家族）、`u12-c4`（事件监听与鼠标分工）。
  - 补全 9 个主线单元与 3 个拓展秘境的所有选择/判断/填空/简答/实训高频考点与陷阱；`InteractiveMicroLab.vue` 为 `u2-c6` 绑定 `types_ops` 交互示范。
- **验证与最新安装包**：
  - `python tools/ingest/build_curriculum.py`：`mainline=9 extensions=3 arenas=11 questions=641 labs=38`（42 主线卡 + 6 拓展卡）。
  - `npm run build:client`：**PASS**（`10.96s`，0 错误）；`npm test`：**PASS**（`judge.test.js` 25/25 + `api.test.js` 12/12）。
  - `release/JavaCombat-Setup-v1.1-Win64.exe`：**88.86 MB**（`93174757` B，SHA-256: `071524AA5BDEDF84D7F7DCBA14ED5367C20FCF46BB8F2F4D8F15E485599992B2`，`release/` 仅此 1 文件）。
  - 品牌字样校验：`client/src`、`data`、`build_curriculum.py` 均 0 处旧音译。

## 7. 启动与日常命令
```powershell
cd f:\Gemini-work\javacombat\javacombat-studio
# 方式 1：双击 启动JavaCombat.bat
# 方式 2：命令行启动
npm start                    # 访问 http://localhost:3000
# 重新构建 / 跑测试（如需二次开发）
npm run ingest               # 重解析老师资料 + 重建课程
npm run build:sdk            # 重编译 JDK 27 Arena/Judge SDK
npm run build:client         # 重编译 Vue 3 前端
npm test                     # 运行全部判题与 API 测试
```

## 8. 后续可选增强方向（给接手工具的参考）
1. 为 `4.docx`–`9.docx` 的 180 张代码截图批量补充转写后的可交互代码行（当前已保真展示原卷高清截图 + 点击放大，可在此基础上升级为行级点击 `[A/B/C/D]` 高亮与单步变量回放）。
2. 为 `client/src/components/ArenaCanvas.vue` 增加更多英雄/怪物动画帧与攻击粒子轨迹。
3. 在 `ExamTowerView.vue` 增加考场题号导航侧边栏与答卷草稿本地暂存。
4. 通过 `build.rollupOptions.output.manualChunks` 拆分 Monaco 打包体积。

## 9. 2026-12-27 · JavaCombat Android 1.1 测试版

基于 main 的 f8e8f37 快照与 v1.1 发布内容独立开发。未引入 mobile 分支。未改桌面端实现。

1. 引用 42 张主线微课、6 张拓展卡、641 题、21 份试卷、38 个实训和 11 个代码战场。配套 180 张题图可离线查看。沿用主线的新手学院数据及微课实验，重做触摸操作、提示气泡、拼装和变量收纳。
2. 新增五栏悬浮导航、渐进边缘模糊、日夜浮岛、跟手视差、流星、弹性切页、圆形主题揭幕、通关粒子及震动反馈。支持本机草稿、模考倒计时与历史、复习调度、收藏和热力图。
3. Android Java Activity 加 WebView 承载 Vue 页面，包名 cn.javacombat.adventure。旧版与桌面存档独立。离线解释器按战场目标回放，支持部分 Java 语法。文件、数据库和 Swing 实训供对照，简答为关键词估分，编程为自评。
4. 独立脚本构建通过，调试 APK 的 v2/v3 签名及对齐已验证。核对 196 个打包资源。7 组 Node 测试通过，含 11 关参考代码、11 关积木和 24 个控制台示例。Edge 开启动画回归覆盖 8 步教程、拖放纠错、微课收藏、战斗、答题、编辑、模考续答、交卷及深色和横屏布局。单文件预览通过头像和底栏触摸检查。无已连接设备，尚未完成 Android 真机验收。
5. 详见 android/README.md。输出位于 android/output，浏览器截图位于 docs/screenshots/android。

## 10. 2026-12-27 · Android 1.1.1 启动修复

1. 收到 Android 17、HyperOS 4、骁龙 8 Elite 停留在旧版 JavaCombat 占位文本的反馈。这个文本属于旧网页，缺少设备日志，尚未确定脚本未挂载的具体原因。
2. 原生入口迁至 Kotlin 和 AndroidX Compose Runtime，以 ComposeNode 组合 Android View。学习地图、单元列表、48 张讲义、加载与错误恢复独立于 WebView。互动课程、练习与考试继续使用系统 WebView。
3. 保留 cn.javacombat.adventure、原调试证书、HTTPS 源和 jc-mobile-1 存档键。启动脚本及样式内嵌，增加脚本错误、超时、渲染进程退出处理和可复制的本地诊断。调试安装包为 android/output/JavaCombat-Android-1.1.1.apk。
4. 已验证独立构建、签名、对齐、APK 内容、课程数据、桥接调用和故障注入。使用 JVM 测试控件执行真实 Compose 组合逻辑，覆盖 62 个课程页面和加载、错误界面。未验证 Android 真机运行与存档升级。Android 17 软件模拟器测试期间 ADB 显示 offline。

## 2026-12-27 Android 1.1.2（112）

1. 针对 Android 17、WebView 161 的 LOAD -1 报告，移除 loadDataWithBaseURL。系统 WebView 通过本地 HTTPS 拦截读取 APK 页面流，主文档加载出错或 4.5 秒未就绪时切换 android_asset。保留原生地图与诊断入口。
2. 图片改用相对路径。使用应用私有存储同步互动进度，首次从备用入口启动时，原 HTTPS 存档需等主入口可用才能读取，冲突时优先旧存档。
3. 已验证版本和原签名、APK 195 项资源和 48 张讲义、10 项 Node 测试、Edge 动画模式互动流程及 CSP 故障注入。ADB 无设备，尚未在 Android 17 真机复测加载和升级。

## 2026-12-27 Android 1.1.3（113）

1. 冷启动直接打开互动首页，保留系统返回键进入原生课程及加载失败恢复。沿用系统 WebView。
2. 互动图片经限定 PNG 路径的原生桥按需读取，缓存上限 32 项，原资源 URL 作为后备。
3. APK 检查、签名、10 项逻辑测试、Edge 互动回归与 CSP 故障注入通过。BUNDLE=1、ART_ONLY=1 的模拟桥测试解码 193 张 PNG。ADB 未连接手机，真机表现待验证。

## 2026-12-27 Android 1.2.0（120）

1. 将五个主页面、课程、答题、编程编辑器和棋盘切换到 Kotlin 原生 View / Canvas 与 Compose Runtime，保留原签名和 SharedPreferences 进度副本。构建切换至 app/src/native 和 build/native。
2. 移除页面对 WebView 的依赖，直接从 assets 读取角色与题图。系统边缘透明，控件单独处理 Insets。加入可选边缘模糊。
3. 桌面 Java 读取最终 APK 验证 193 张图片、关卡、积木、24 个实训样例和执行上限。没有真机连接，软件模拟器未完成启动。未确认真机渲染或性能。功能差异见 android/README.md。

## 2026-12-27 Android 1.2.1（121）

对照 `main` 分支 v1.1（`f8e8f37`）完成全功能与内容对齐、统一 HyperOS 4 × Miuix 视觉动效体系与全链路性能优化（未修改 `main` 分支，保留 `cn.javacombat.adventure` 包名与 `interactive_progress` 存档兼容）：

1. **v1.1 功能与内容全量对齐**：
   - **8 步零基础互动启蒙学院**（`TutorialEngine.kt`）：Step 1 热身翻卡与英文输入法铁律、Step 2 16 张主动回忆闪卡（4 分类 + `words` 进度持久化）+ 10 关中英文符号找茬（`tutorialSymbols`）、Step 3 6 词片 `HelloJava` 拼装工坊（含解释浮卡 + `Engine` 实跑 + 故意删分号/中文分号报错演示）、Step 4 手把手 2D 引导舞台、Step 5 5 类收纳盒 + 8 张拖拽/点选值卡片与精准错因提示、Step 6 `if / else if / else` 滑块与 `&& / || / !` 宝箱开关、Step 7 `for` 滑块连跳 + `while` 喝药 + `break / continue` 走廊、Step 8 4 题信心小测 + 礼花毕业 `+40 XP`。
   - **随身零基础助教**（`AssistantSheet.kt`）：完整移植全部 **31 条**符号/关键字词典（实时搜索过滤）、按页面上下文自适应指引与快速直达入口，以可下滑关闭的 Bottom Sheet 呈现。
   - **双页微课 & 12 套原生交互示范**（`MicroLabView.kt`、`MainActivity.kt`）：48 张微课卡支持「第 1 页 · 互动示范」与「第 2 页 · 考点精讲」原位切换、4 色语义高亮（`ThemeTokens.kt` `RichText`：琥珀重点/天蓝代码/翠绿结论/玫红易错）、右上角 `★ 收藏`（`favoriteCards`）、章节目录 Bottom Sheet 与前后节切换。
   - **RPG 对决与封印魔典**（`DuelStageView.kt`、`RadarHeatmapView.kt`）：英雄 vs 单元 Boss 动态对决舞台（延迟白条血条、Combo 脉冲、能量光弹、暴击/受击/击杀爆炸与回血特效）；3 张战术法术卡（排错透镜/语法圣典/时光回溯，每题限用 1 次不误扣）；简答两步关键词破盾；精确移植 `server/fsrs.js` 与可点击 **9×7 掌握度热力矩阵**、`TOP` 错题知识点排行、收藏汇总、8 条考前速查、一键清空二次确认（保留 XP/通关/收藏）。
   - **终焉模考高塔 & 代码锻造坊**：拆分 12 套综合模拟卷与 9 份单元测试（显示最高分与原图标记），限时模考配备**答题卡 Bottom Sheet** 与完整批改报告；38 个实训支持单位筛选、`Lv.1 积木 / Lv.2 骨架 / Lv.3 白板 (1.5× XP)`、快捷符号栏与 `io_sandbox` / `jdbc_sandbox` / `swing_sandbox` 离线检验预览卡片。
   - **离线判题与 24 条中文报错规则**（`world.mjs`、`ThemeTokens.kt` `ErrorTranslator`）：增强 `world.mjs` 输出 `tx/ty`、`kill`、`blocked`、`summon` 伙伴类型与实时 `vars` 变量快照；完整移植 `server/judge/errorTranslator.js` 的 24 条规则并兼容离线 Rhino 子集报错与全角符号检测。
2. **美学、双向转场、战斗/击杀特效与零依赖音效**：
   - **全局替换原生弹窗与 Toast**（`MotionUi.kt`）：新增 `GlassSheetDialog`（Bottom Sheet 顶部手柄支持**跟手下滑关闭**与居中玻璃弹窗，统一具备打开/关闭双向动画）、`GlassToastOverlay`（顶部悬浮玻璃胶囊提示）、`CelebrationOverlay`（升级/通关/毕业 60 颗礼花与弹跳横幅）、按压微缩弹簧（`attachPressSpring`）、错误震动反馈（`shakeError`）与列表错峰入场。
   - **60fps 战场特效引擎**（`Art.kt` `Board`）：`Choreographer` 驱动抛物线跳步、残影、落地水波环、双层发光剑气弧、**KO 击杀爆发与微震**、宝石钻石粒子、密码门解锁金片、冰/火召唤法阵、受阻撞墙红火花、弹性带尾气泡与 65 颗通关礼花；`ZoomImageDialog` 补齐双向缩放开合与下滑关闭。
   - **零依赖程序化音效**（`SoundFx.kt`）：纯 Kotlin 合成 17 种 22.05 kHz 16-bit PCM WAV 音效并经单一 `SoundPool` 播放（支持在「我的」中独立开关）。
3. **性能优化**：
   - `GlassFrame.kt`：改为 **0.5× 降采样 `RenderNode` 模糊缓存**（约降低 4× GPU 填充开销）、脏标记避免底栏弹簧期间重复录制页面背景、空闲时跳过透镜折射 Pass（第 4 遍绘制零开销）、移除树形递归查找 `ScrollView`。
   - `HyperOs4Dock.kt`：以零分配 `lerpColor` 替代 `ArgbEvaluator`，缓存各 Tab 颜色与缩放避免无效重绘。
   - `Island.kt`：接入滚动视差与离屏/后台暂停剔除，夜间增加轻盈流星，日间增加柔和光晕。
   - `MainActivity.kt`：150ms 防抖异步 `save()`（`onPause()` 同步落盘）、启动异步预热头像与音效池、接入 `onTrimMemory` 缓存回收、预建题库/微课索引并复用背景渐变。
4. **验证结果**（无 ADB 真机连接，真机观感与触控流畅度待用户实测）：
   - `node android/native-assets.mjs && node --test android/tests/domain.test.mjs`：**8/8 PASS**（新增 `tx/ty`、`kill`/`blocked`/`unlock` 与 `vars` 单测）。
   - `cd android && ./gradlew assembleDebug --no-daemon`：**BUILD SUCCESSFUL**（`versionCode=121`, `versionName=1.2.1`，0 错误）。
   - `NativeCheck.java`：`193 PNGs decoded, avatar opacity checked, no HTML or WebView`；`Passed 11 arenas, 11 puzzles, 24 labs, loop limit and content counts`。
   - 包体检：`zipalign -c -P 16 4` **PASS**，V2 Debug 签名通过，无 `INTERNET` 权限。
   - 产物：`android/output/JavaCombat-Android-1.2.1-debug.apk`（`10,303,516` B / **9.83 MB**，SHA-256 `4c57508cd31395a636c96219d55971c27ff8cc0b5c74c173fbb8d3cf13267fa7`）。
5. **发布流水线兜底**：
   - 尝试通过本地 `gh release create v1.2.1-android` 直接上传 APK 附件时，`uploads.github.com` 返回 `HTTP 401: Bad credentials`（Release 未残留）。
   - 已新增 `.github/workflows/android-mobile-release.yml`（因仓库采用 Git `objectformat = sha256`，已改用原生 `git init --object-format=sha256` 检出替代 `actions/checkout@v4`），支持 `mobile` 分支推送自检、`android-v*` / `v*-android` 标签及手动 `workflow_dispatch` 自动执行 Node 测试、Gradle 构建、`NativeCheck`、16 KB 对齐校验、Artifact 上传与 Prerelease 发布（可选通过 Secrets `ANDROID_DEBUG_KEYSTORE_B64` 还原原调试签名）。



## 2026-12-27 Android 1.2.2（122）

针对用户实测反馈完成 5 项体验与美术音效全面升级（`main` 分支保持 `f8e8f37` 未改动，保留 `cn.javacombat.adventure` 包名与 `interactive_progress` 存档兼容）：

1. **顶栏搜索图标尺寸与视觉对齐修复**：
   - 修复 `Art.kt` `Glyph.onDraw()` 忽略 padding 导致放大镜图标溢出的问题，改为按扣除 padding 后的居中正方形区域等比绘制。
   - `MainActivity.kt` 首页顶栏统一搜索（`dp(11)` padding）、`?` 与圆形 `AvatarBadgeView` 头像均为 `42dp`，并保持顶部裁切人脸居中。
2. **悬浮底栏去阴影 + 上下双层渐进式模糊**：
   - `HyperOs4Dock.kt` 移除 `pillShadowPaint`、`elevation` 与 `outlineProvider`；`GlassFrame.kt` 移除 `shadowPaint`，实现完全无阴影的液态玻璃胶囊底栏。
   - `GlassFrame.kt` 升级为 **0.5× 降采样双层渐进式 `RenderNode` 模糊**（`5.5dp` 柔雾 + `14dp` 深度模糊，单次层级采集 + 主题薄雾叠加 + `PorterDuffXfermode(DST_IN)` 兼容至 `minSdk 26` + 精确子像素对齐），同时作用于**顶部**（随 `scrollY` 动态展开，首屏标题保持锐利）和**底部**（将卡片柔和融入底栏下方）。
3. **灵动原生积木模式（`FadedParsonsView.kt`）**：
   - 移除旧版独立跳转 `blocks()` 页面，在 2D 战场棋盘正下方原位嵌入 `FadedParsonsView`，配备 `[ Lv.1 积木拼装 | Lv.2 真 Java ]` 分段切换与共享 `runJudge()`（`arena-1-1` 未通关默认进入 Lv.1）。
   - 修复旧版遗漏 `distractors` 与字段名 `isDistractor` 错配的 Bug；完整还原 `main` 的 `FadedParsons.vue`：`FlowLayout` 自适应积木池、`LayoutTransition` 顺滑拼装区动画、语义分类色条与缩进引导、行内 `EditText` 填空（`↑`/`↓` 调序保留输入）、干扰陷阱抖动告警条、360° 重置旋转与「拼装并运行」/「写入代码区」。
4. **原版 `main` 18 套立体声工作室音效**：
   - 使用 Playwright + 无头 Chrome `OfflineAudioContext(2, ..., 44100)` 完整渲染 `main:client/src/utils/sfx.ts` 的 18 个音效（含 `1.85s` 立体声大厅卷积混响与动态压缩器），统一施加 +7.4 dB（`2.35×`）外放响度补偿（峰值低于 `0.78`，零削波），经 PyAV 内置 `vorbis` 编码为 44.1 kHz 立体声 `.ogg` 打包入 `assets/sfx/`（共 **304.7 KB**）。
   - `SoundFx.kt` 切换为免解包 `openFd` 直载（`build.gradle` 增加 `noCompress 'ogg'`）、`SoundPool` 8 路并发保留混响尾音，并在冷启动时播放 `splash_chime`。
5. **新角色抠图、统一 Boss 与定制游戏贴图**：
   - 通过 `rembg`（`isnet-anime`）+ 黑边净化/透明度曲线精修处理用户提供的 7 张角色原图，输出 `512×512` 透明 RGBA PNG 至 `assets/mobile-art/characters/`（6 位可选英雄：`char_whale.png` 沧澜鲸汐、`char_daisy.png` 绯菊典仪、`char_starcat.png` 星瞳猫灵、`char_zmaid.png` 曜墨书侍、`char_fan.png` 青花执扇、`char_flute.png` 棱镜笛音；以及统一挑战/战场 Boss：`boss_dragon.png` 银龙魔典，不进入玩家自选列表）。
   - 生成并去背 4 张风格统一贴图：`arena_banner.png`（`1000×320` 星穹符文竞技场横幅）、`enemy_slime.png`（边界泛洪去背保持晶体饱满实体）、`enemy_golem.png`、`enemy_knight.png`（`256×256` RGBA PNG）。均经浅色棋盘格与深海暗底双背景 QA 核验。
   - 接入 `Art.kt`（顶偏人脸裁切 `AvatarBadgeView`、战场金环英雄徽章与真实怪物贴图）、`DuelStageView.kt`（全挑战统一「银龙魔典 Boss」）、`Island.kt`（柔光光环 + 底部 `DST_IN` 羽化半身像）及 `MainActivity.kt`（「我的」页 2×3 角色画廊切换）。
6. **验证结果**（当前环境无 ADB 真机，真机触感、模糊流畅度与外放听感待用户实测）：
   - `node android/native-assets.mjs && node --test android/tests/domain.test.mjs`：**8/8 PASS**。
   - `./android/gradlew -p android assembleDebug --no-daemon`：**BUILD SUCCESSFUL**（`versionCode=122`, `versionName=1.2.2`）。
   - `NativeCheck.java`：`191 PNGs decoded (6 heroes + 1 boss + 3 enemies + 1 banner + 180 media), cutouts verified, 18 OGG SFX present, zero ducks/HTML/WebView`；`Passed 11 arenas, 11 puzzles, 24 labs, loop limit and content counts`。
   - `zipalign -c -P 16 4`：**ZIPALIGN_OK**；`aapt2 dump badging` 确认无 `INTERNET` 权限。
   - 本地产物：`android/output/JavaCombat-Android-1.2.2-debug.apk`（`13,676,184` B / **13.04 MB**，SHA-256 `63c5029833527a9e63444f070aa5272dbb44466b960e60a7b31bfa6648e4e038`）。

## 2026-12-27 Android 1.2.3（123）

针对用户实测反馈完成 4 项功能与稳定性精修（`main` 分支保持 `f8e8f37` 未改动，保留 `cn.javacombat.adventure` 包名与 `interactive_progress` 存档兼容）：

1. **角色与统一 Boss 正式命名更新**：
   - `Art.kt`（`SELECTABLE_HEROES`）更新 6 位出战角色名称与简介：**大肥鱼**（爱吃白饭，默认）、**克劳德**（宗门圣女）、**哈基米**（富家千金）、**GLM**（总是犯困）、**千问**（大小姐）、**KIMI**（月之暗面），并新增 `BOSS_NAME = "白龙"`。
   - `DuelStageView.kt` 挑战模式 Boss 血条标题统一改为「白龙 Boss」。
2. **新手教程第 3 步「拼出第一句」拖拽工坊重构（`TutorialEngine.kt`）**：
   - 参考原版 `TutorialView.vue` 移除纯文本预览框，重构为暗色编号 IDE 代码工坊（`HelloJava.java` 顶栏三色圆点、行号 `1..5`、缩进引导点、`自动补左门` / `自动进位 + 补参数` 标记、行内可编辑问候语输入框与 `一键填入` / `重置`）。
   - 上方 `FlowLayout` 词片积木池接入即时触控拖拽（`ACTION_MOVE` 超过 `touchSlop` 即触发 `startDragAndDrop`，免去长按等待），支持高亮虚线槽位吸附、放错抖动与槽位提示、点击已填槽位取回、以及轻点看解释浮卡后再填入的移动端兜底；运行验证改为调用 `Engine.executeAsync` 避免阻塞主线程。
3. **闯关判题防闪退加固与本机错误诊断日志（`Engine.kt`、`CrashLog.kt`、`Art.kt`、`GlassFrame.kt`、`MainActivity.kt`、`native-assets.mjs`）**：
   - `Engine.kt` 新增互斥锁与独立 **4 MB 栈**守护判题线程 `executeAsync`，精简传入 JS 的关卡载荷（仅保留 `id`/`grid`/`doors`/`enemies`），显式 `Rhino.enter()`/`finally { Rhino.exit() }`，捕获全部 `Throwable` 并在异常时重置 `scope`。
   - `native-assets.mjs` 修复 `String.prototype.matchAll` 垫片在零长匹配下的潜在死循环；`Art.kt`（`drawCircularPortrait`、`Board.play`/`applyFrame`/`doFrame`/`onDraw`/`drawGuard`）与 `GlassFrame.kt` 硬件 `RenderNode` 模糊路径增加异常隔离兜底。
   - `MainActivity.kt` `runJudge()` 运行前安全收起软键盘、避免重复 `code.setText(src)` 打断输入法组合态、钳制快捷符号插入索引、`liveVarHost` 改为横向可滚并完整保护 UI 结果回调；同时接入 `CrashLog` 全局异常记录器（「我的」页仅在有异常记录时展示「最近错误诊断日志」卡片，支持一键复制与清除堆栈）。
   - 清理 `GlassFrame.kt` 两处冗余判空编译警告。
4. **单元微课卡片高可读性重设计（`LessonUi.kt`、`ThemeTokens.kt`、`MicroLabView.kt`、`MainActivity.kt`）**：
   - 参考原版 `MicroBriefing.vue` 优化手机端阅读体验：顶部渐变进度条（琥珀→天蓝→翠绿）、`大白话秒懂` 图标英雄卡、四色语义图例胶囊、带左侧色条与圆形序号的独立要点卡片（修复 `RichText.render` 嵌套 `` `code` `` 占位符 Bug 并补充琥珀底色与代码等比缩放）。
   - 新增 `JavaSyntax` 单遍正则语法高亮器（注释/字符串/注解/关键字/类型/数字/方法调用），打造暗色横向可滚 IDE 代码卡（含行号栏、一键复制与「在代码锻造坊试跑」底栏）、独立警示陷阱卡、中文 `MicroLabView` 模式角标，以及双圆点分页底栏与切页自动回顶。
5. **验证结果**（当前环境无 ADB 真机，真机触感拖拽与闪退复现情况待用户实测；若仍遇机型相关异常可在「我的 → 最近错误诊断日志」复制堆栈）：
   - `node android/native-assets.mjs && node --test android/tests/domain.test.mjs`：**8/8 PASS**。
   - `./android/gradlew -p android assembleDebug --no-daemon`：**BUILD SUCCESSFUL**（`versionCode=123`, `versionName=1.2.3`）。
   - `NativeCheck.java`：`191 PNGs decoded (6 heroes + 1 boss + 3 enemies + 1 banner + 180 media), cutouts verified, 18 OGG SFX present, zero ducks/HTML/WebView`；`Passed 11 arenas, 11 puzzles, 24 labs, loop limit and content counts`。
   - `zipalign -c -P 16 4`：**ZIPALIGN_OK**；`aapt2 dump badging` 确认 `versionCode='123' versionName='1.2.3'`、零 `INTERNET` / 危险权限。
   - 本地产物：`android/output/JavaCombat-Android-1.2.3-debug.apk`（`13,318,467` B / **12.70 MB**，SHA-256 `765faac3122ecc8ef45c6ec3c2b4fe0058f7aea39a0f68b68985ecbc27d8de0e`）。

## 2026-12-28 Android 1.2.4（124）

针对用户截图反馈，彻底重设计移动端代码编辑器与实训/战场编程工作台（`main` 分支保持 `f8e8f37` 未改动，保留 `cn.javacombat.adventure` 包名与 `interactive_progress` 存档兼容）：

1. **实时编译器语法着色与静态预检（`ThemeTokens.kt`）**：
   - 增强 `JavaSyntax`：补充大驼峰自定义类名识别（如 `Test01`、`HeroAction`）、注释内 `TODO` 琥珀高亮、代码标点弱化着色，以及代码区中文全角符号（`；（）｛｝“”‘’`）红底醒目报错高亮。
   - 新增 `applyToEditable()`：仅增删自身跟踪的着色 Span，绝不干扰系统中文输入法组合态（IME composing spans）。
   - 新增 `lint()` 单遍静态预检：实时检测中文全角符号（生成仅替换代码区的 `fixedCode`）、未闭合字符串、括号配对异常与可能遗漏的分号。
2. **自适应现代 IDE 编辑器（新建 `JavaCodeEditorView.kt`）**：
   - 替代原版裸黑 Vim 文本框：默认跟随 App 浅色/深色主题（浅色为明亮简洁卡片，深色为 One Dark 质感），顶栏内置 `☀/🌙` 独立切换。
   - 顶栏集成文件名胶囊（`☕ Test01.java`）、实时编译状态胶囊（有中文符号时一键自动修复，否则点击跳至报错行）、20 步撤销 `↩` 与 4 格缩进 `⇥`。
   - 左侧同步 `LineNumberGutter` 精确对齐行基线（当前行高亮、报错行红底 `!` 标记）；代码区采用 `HorizontalScrollView` 横向单行排布避免 `String[] args)` 断行，绘制当前行高亮带与 `main:MonacoJavaEditor.vue` 同款报错红线带；支持回车自动缩进与内嵌底部彩色快捷符号栏（括号/引号/println 自动将光标置入内部）。
3. **多邻国 × `main` 编码工作台重设计（`MainActivity.kt`）**：
   - 顶部升级为多邻国风格角色任务气泡卡（左侧当前英雄 `AvatarBadgeView`，右侧模式/XP/通关徽章、标题、任务说明与可折叠 `💡 查看提示` 胶囊）。
   - 难度切换栏改为单行胶囊排版，解决窄屏 `Lv.1 积木拼\n装` 换行问题。
   - `stdin` 输入改为可选折叠胶囊（有默认值或草稿时自动展开）；主操作按钮升级为多邻国 3D 立体按键（战场翠绿「运行并出招」、实训湛蓝「编译运行判题」）；底部收拢为紧凑双胶囊工具行（`参考源码` 语法高亮底部弹层 + 一键载入 / `重置模板` 确认）。
   - 结果面板对齐 `main:ErrorDiagnosticPanel.vue`：成功卡片展示星级、有效行数与暗色 `stdout` 控制台及 3D「下一关」按钮；失败时联动编辑器高亮对应报错行，并在诊断卡中提供行号胶囊、中文说明、琥珀修复建议与可折叠原始输出。
4. **验证结果**（当前环境无 ADB 真机，真机浅/深色渲染、IME 输入法着色流畅度与键盘弹起体验待用户实测）：
   - `node android/native-assets.mjs && node --test android/tests/domain.test.mjs`：**8/8 PASS**。
   - `./android/gradlew -p android assembleDebug --no-daemon`：**BUILD SUCCESSFUL**（`versionCode=124`, `versionName=1.2.4`）。
   - `NativeCheck.java`：`191 PNGs decoded (6 heroes + 1 boss + 3 enemies + 1 banner + 180 media), cutouts verified, 18 OGG SFX present, zero ducks/HTML/WebView`；`Passed 11 arenas, 11 puzzles, 24 labs, loop limit and content counts`。
   - `zipalign -c -P 16 4`：**ZIPALIGN_OK**；`aapt2 dump badging` 确认 `versionCode='124' versionName='1.2.4'`、`NO_PERMISSIONS_OK`。
   - 本地产物：`android/output/JavaCombat-Android-1.2.4-debug.apk`（`13,348,963` B / **12.73 MB**，SHA-256 `c9ce326f562210b219a97ed086cce1084e4c9cdeb7d23423c69a71ddf2445a3c`）。

## 2026-12-28 Android 1.2.5（125）

围绕 4 张反馈截图（`p1`–`p4`）与移动端体验升级，全面引入 **Miuix × iOS 26 Liquid Glass × 小米 Soft-Glass** 视觉体系、自适应宽度引擎、首次启动视界引导页与真横屏分栏模式（`main` 分支保持 `f8e8f37` 未改动，保留 `cn.javacombat.adventure` 包名与 `interactive_progress` 存档兼容）：

1. **积木缩进逻辑重写 & 编译成功庆典动效（`FadedParsonsView.kt`、`MotionUi.kt`、`MainActivity.kt`、`TutorialEngine.kt`）**：
   - 修复 `p1` 积木双重/错乱缩进问题：先对源块 `dedentCode` 去除冗余前导空格，再按花括号深度运行 `computeLogicalDepths`，绘制树状垂直缩进参考线（视觉上限 4 层，超过 4 层展示 `L${depth}` 角标），行内缩进与 `wrapperPrefix` 对齐，配合 `26dp` 紧凑 `↑ ↓ ×` 操作键与 `JavaSyntax` 语法高亮。
   - 新增 `View.animateSuccessReveal(motion, haptic)`（系统触感确认 + 弹性弹出 + 斜向高光扫光），并升级 `CelebrationOverlay`（双层脉冲冲击波环 + 72 颗径向粒子 + Soft-Glass 渐变横幅）；`runJudge()` 判题通过时展示 `earnedXp` 奖励庆典、卡片高光弹出，并在战场模式逐颗弹性点亮星级（`0/110/220ms`）；新手第 3 步 `runHello()` 成功时同步触发庆典与高光动画。
2. **浅色模式 Soft-Glass 代码与工作台统一（`ThemeTokens.kt`、`TutorialEngine.kt`、`LessonUi.kt`、`MicroLabView.kt`、`MainActivity.kt`）**：
   - 修复 `p2` 浅色背景中刺眼纯黑块问题：新增 `codeHeaderBg`、`codeBorder`、`codeGutterBg`、`codeGutterText`、`codeOutputFg` 等 Soft-Glass 令牌，将浅色 `codeBg` 调整为 `#F4F8FE` / `codeText` 为 `#132640`（深色为 `#0C1424`）。
   - 全面适配新手第 3 步 `HelloJava.java` 拖拽工坊与解释浮卡、微课代码卡、实训沙箱预览、判题 `stdout`/原始错误框及 `参考源码` 底部弹层。
3. **强化双层渐进模糊、零重录底栏缓存与 iOS 26 液态玻璃滑块（`GlassFrame.kt`、`HyperOs4Dock.kt`、`LiquidGlassSlider.kt`、`MicroLabView.kt`、`TutorialEngine.kt`）**：
   - `GlassFrame` 升级至 `0.40×` 降采样双层渐进模糊（`10dp` + `22dp` + 饱和/提亮 Soft-Glass 柔雾）与平滑三次淡出遮罩；缓存 `dockSrcNode` → `dockNode` 与 `lensNode`，消除底栏拖拽时的整页重录开销。
   - `HyperOs4Dock` 提升 `1.10×` 按压胶囊放大倍率，叠加液态玻璃晶体填充、顶部高光月牙与底部棱镜色散光边。
   - 新建 `LiquidGlassSlider.kt`（修复 `p3`/`p4` 滑块太小且拖拽卡顿）：大号折射胶囊滑块（`34×22dp` → `46×30dp` + 速度拉伸）、透镜内部折射放大轨道、弹起数值气泡、刻度阻尼震动与节流 `Sfx.TICK`、`Choreographer` 空闲 0% CPU；替换 `MicroLabView`（3 处）与 `TutorialEngine`（第 6/7 步）全部 `SeekBar`，实现零重建原位更新。
4. **自适应宽度引擎（新建 `AdaptiveWidthLayout.kt`）**：
   - 自动检测子视图超出容器宽度并按 `MotionCurves.EASE_IOS`（320ms 非线性曲线）平滑等比缩放（支持 `scrollFallback` 兜底），已接入 `FadedParsonsView` 代码行、`LessonUi.codeExampleCard`、`MicroLabView`（`jvm_flow`、`binary_search`）、`RadarHeatmapView`（9×7 热力矩阵）与 `TutorialEngine`（第 3 步工作台与第 7 步 `for` 代码条）。
5. **首次启动视界引导页 & 真横屏分栏模式（新建 `OrientationOnboardingView.kt`、`MainActivity.kt`）**：
   - 首次启动展示 Soft-Glass 极光动态引导页，支持预览并选择 **竖屏** / **横屏** / **跟随旋转**（可于「我的」页随时切换或重看；重看时按返回键直接关闭引导层）。
   - 横屏模式下重构全部核心界面：首页、单元、战场、实训、魔典（全部 6 个子标签）与「我的」页启用 `grid2` 双列网格（索引改为 `rowIdx * 2 + colIdx`）；微课详情采用双页摊开阅读；**试炼对决**、**2D 战场** 与 **代码锻造坊** 升级为独立滚动的 `44% / 56%` 左右分栏工作台（状态提升至 `pushSplit` 外层，旋转屏幕保留进度与难度档位）；底栏自动收拢为居中紧凑胶囊（`460dp × 56dp`）。
6. **验证结果**（当前 VM 未连接 ADB 真机，真机触控手感、横屏旋转与高斯模糊帧率待用户实测）：
   - `ruby -ryaml -e "YAML.load_file('.github/workflows/android-mobile-release.yml')"`：**YAML_OK**。
   - `./android/gradlew -p android assembleDebug --no-daemon`：**BUILD SUCCESSFUL**（`versionCode=125`, `versionName=1.2.5`, 1m 28s；存在少量既有/无害 Kotlin 弃用与冗余注解提示，零错误）。
   - `node android/native-assets.mjs && node --test android/tests/domain.test.mjs`：**8/8 PASS**。
   - `NativeCheck.java`：`191 PNGs decoded (6 heroes + 1 boss + 3 enemies + 1 banner + 180 media), cutouts verified, 18 OGG SFX present, zero ducks/HTML/WebView`；`Passed 11 arenas, 11 puzzles, 24 labs, loop limit and content counts`。
   - `zipalign -c -P 16 4`：**ZIPALIGN_OK**；`aapt2 dump badging` 确认 `versionCode='125' versionName='1.2.5'`、`targetSdkVersion:'36'`、零 `uses-permission`。
   - 本地产物：`android/output/JavaCombat-Android-1.2.5-debug.apk`（`13,401,315` B / **12.78 MB**，SHA-256 `7e35299a54fd03c2a402849f14ae4263fcad4faa7533f834cda09d84bc162c3c`）。

## 2026-12-28 Android 1.2.6（126）

修复 `1.2.5` 实机反馈的 **Android ICU 正则闪退**、**滚动时底栏遮挡** 与 **类 iPhone Duo 折叠屏左右双栏横屏体系**（`main` 分支保持 `f8e8f37` 未改动，保留 `cn.javacombat.adventure` 包名与 `interactive_progress` 存档兼容）：

1. **Android ICU 正则崩溃根治与静态校验（`ThemeTokens.kt`、`NativeCheck.java`）**：
   - 修复 `ErrorTranslator` 第 617 行 `'}'` 未转义导致 Android ICU 抛出 `PatternSyntaxException` → `ExceptionInInitializerError` → `NoClassDefFoundError` 的闪退问题，改为 `safeRegex("reached end of file while parsing|'\\}' expected")`。
   - 将 `JavaSyntax.TOKEN_RE` 标点字符类转义为 `([\{\}()\[\];])`，全部 `JDK_RULES` / `ENGINE_RULES` 与 `lineMatch` 接入 `safeRegex()` 可空安全封装（编译期/类初始化永不崩溃）。
   - 在 `NativeCheck.java` 中新增 `checkAndroidIcuRegexes()` 自动扫描 `ThemeTokens.kt` 全部正则字面量，强制校验 `Pattern.compile` 与孤立未转义花括号。
2. **滑动自动隐藏悬浮底栏 & 横屏紧凑渐进模糊（`HyperOs4Dock.kt`、`GlassFrame.kt`、`MainActivity.kt`）**：
   - `HyperOs4Dock.setDockVisible()` 修复运行中动画守卫，下移距离改为 `height + 26dp`（完全移出视口、无残留边缘遮挡），并持续触发 `onVisualChanged` 同步背景模糊。
   - `GlassFrame` 在横屏下收窄顶部模糊带（`12dp + 20dp * scrollFrac`，上限 `18%`），底部模糊带高度与 `dock.alpha` 实时插值联动，底栏隐藏时仅保留极薄柔雾边缘。
   - `MainActivity` 新增 `bindScrollDockBehavior()` 与 `syncDockVisibility()`：顶层标签页（竖屏与横屏双栏均生效）向下滚动即隐藏底栏，上滑或回到顶部立即弹性恢复；再次点击当前底栏标签同步将双栏滚回顶部并展开底栏。
3. **类 iPhone Duo 折叠屏全量左右双栏横屏架构（`MainActivity.kt`）**：
   - `StackEntry` / `pushSplit()` 扩展 `leftWeight`，`renderPage()` 统一接管 `useRootSplit` 与 `usePushedSplit`，双栏之间加入 `1dp` Soft-Glass 垂直分隔线，并在 `insets()` 修复 `home` 判定防止覆盖 `rightCol` 内边距。
   - **学习 `homeSplit`**：左栏圆角浮空岛英雄卡 + 2×2 Bento 统计 + 启蒙学院入口；右栏标题与主线/拓展胶囊 + 单列课程单元列表。
   - **闯关 `challengesSplit`**：左栏紧凑横幅 + 11 关可选高亮列表；右栏实时 2D `Board` 预览 + 通关提示 + 3D 翠绿启动按钮。
   - **编程 `programsSplit`**：左栏标题/自由编程胶囊 + 单元筛选 + 实训可选列表；右栏题干/原图 + 语法高亮 `skeletonCode` 预览 + 3D 湛蓝启动按钮（修复 `programsSplit()` 内 `return@renderSplit` 编译错误）。
   - **复习 `reviewSplit`**：左栏汇总卡片 + 可点击 9×7 热力矩阵；右栏持久化 `reviewSubTab` 的 6 标签单列列表。
   - **我的 `profileSplit`**：左栏英雄与角色画廊；右栏外观/屏幕视界/反馈设置与诊断日志（版本号 `1.2.6`）。
   - **单元 `unit()` & 模考 `startExamPaper()`**：升级为 `pushSplit`（模考状态提升至 `pushSplit` 外层支持旋转保留进度，左栏内联倒计时 + 4 列交互答题卡 + 交卷按钮）。
4. **代码清理（`OrientationOnboardingView.kt`）**：移除 6 处多余 `lateinit` 修饰符，消除全部新文件编译警告。
5. **验证结果**（当前 VM 未连接 ADB 真机，真机双栏比例、底栏滑动隐藏灵敏度与判题中文报错显示待用户实测）：
   - `ruby -ryaml -e "YAML.load_file('.github/workflows/android-mobile-release.yml')"`：**YAML_OK**。
   - `./android/gradlew -p android assembleDebug --no-daemon`：**BUILD SUCCESSFUL**（`versionCode=126`, `versionName=1.2.6`, 1m 7s；零错误）。
   - `node android/native-assets.mjs && node --test android/tests/domain.test.mjs`：**8/8 PASS**。
   - `NativeCheck.java`：`191 PNGs decoded ... 18 OGG SFX present, zero ducks/HTML/WebView`；`Passed 11 arenas, 11 puzzles, 24 labs, loop limit and content counts`；**`ICU regex check passed (52 patterns verified)`**。
   - `zipalign -c -P 16 4`：**ZIPALIGN_OK**；`aapt2 dump badging` 确认 `versionCode='126' versionName='1.2.6'`、`targetSdkVersion:'36'`、零 `uses-permission`。
   - 本地产物：`android/output/JavaCombat-Android-1.2.6-debug.apk`（`13,424,851` B / **12.80 MB**，SHA-256 `fc3e21ad81b22aa48e5a680264ad069c9d1ed3ab74e08771cae2c83565446e8a`）。


## 2026-12-28 Android 1.3.0（130）

内置独立物理与交互内核 **Hyper-Interaction-Engine (`cn.hie.engine`)** 实现“一镜到底”容器变换与预测性边缘返回，并彻底修复实机反馈的 **浮空岛滚动错位 / 横屏切换闪深色** 与 **编译成功双勾 / 文字截断**（`main` 分支保持 `f8e8f37` 未改动，保留 `cn.javacombat.adventure` 包名与 `interactive_progress` 存档兼容）：

1. **内置 `cn.hie.engine` 一镜到底交互内核（新增 `HiePhysics.kt`、`HieTokens.kt`、`HieOneShotMorph.kt`，接入 `GlassFrame.kt`、`Art.kt`、`MainActivity.kt`）**：
   - 基于 Apple WWDC23 `spring(duration:bounce:)` 闭式解析阻尼弹簧与 Xiaomi HyperOS 4 Soft-Glass 规范，提供 `ONE_SHOT_EXPAND` / `ONE_SHOT_COLLAPSE` / `LIQUID_LENS` 等预设与 5 轴耦合 `SpringRect`，支持中途打断实时速度接管，空闲 0% CPU。
   - **容器一镜到底与侧滑返回**：`View.press`、横屏闯关/实训 3D 启动键与 `push` / `pushSplit` / `popWithMorph` 串联源卡片→目标页展开与收拢动画；`GlassFrame` 新增左侧 `34dp` 边缘预测性跟手侧滑返回（智能避让 `LiquidGlassSlider`、`EditText` 及可横滑容器）并跳过变形帧内重录模糊。
   - **缩略图原地放大 & 引导页退场**：4 处题库/模考/实训图片改为 `pic(img, 0)` 自动传递源卡片给 `ZoomImageDialog`，实现原地放大与弹性回弹；`showOrientationOnboarding()` 关闭时增加景深放大淡出与底层抬升。
   - **独立开源仓库同步发布**：完整双端 SDK（Android + PC/Web 零依赖 ESM）、共享 `spec/physics-tokens.json`、设计手册与交互演示页已发布至 `NE0RUA/Hyper-Interaction-Engine` (`v1.0.0`)。
2. **修复首页浮空岛滚动错位与横屏切换闪深色（`Island.kt`、`MainActivity.kt`）**：
   - 移除 `Island.kt` 滚动视差位移（`parallaxY`），让浮空岛与角色严格锁定在横幅内（保留离屏暂停节能）；增加 `ensureSky()` 懒加载渐变与纯色兜底，防止首帧黑屏闪烁。
   - 首页（竖屏 `home()` 与横屏 `homeSplit()`）的「主线课程 / 拓展秘境」切换改为原地替换 `unitListHost` + `190ms` Soft-Glass 柔和淡入微滑，不再销毁重建左侧浮空岛，并在 `renderPage()` 同步刷新 `glassFrame.invalidateBackdrop()`。
3. **编译成功弹窗重绘为 iOS 人脸识别式单绿勾圆圈动画（`MotionUi.kt`、`MainActivity.kt`）**：
   - 新增 `CelebrationStyle`（`CHECKMARK` / `TROPHY` / `LEVEL_UP`）与零分配 `FaceIdCheckmarkView`（画圆 → `PathMeasure` 单绿勾绘制 → 微弹性光环 + API 30+ `CONFIRM` 触感确认）。
   - `CelebrationOverlay` 剥离标题前导符号杜绝双勾，`CHECKMARK` 模式隐藏杂色纸屑，标题设置 `maxWidth`、`maxLines = 2`、`includeFontPadding = true` 与充足内边距，下方居中清晰显示 **「编译成功！」**；闯关胜利保留 `TROPHY` 礼花庆典。
4. **验证结果**（当前 VM 未连接 ADB 真机，真机触控手感、一镜到底帧率、浮空岛与打勾动画视觉效果待用户实测）：
   - `ruby -ryaml -e 'YAML.load_file(".github/workflows/android-mobile-release.yml")'`：**YAML OK**。
   - `node android/native-assets.mjs && node --test android/tests/domain.test.mjs`：**8/8 PASS**。
   - `./android/gradlew -p android assembleDebug --no-daemon`：**BUILD SUCCESSFUL**（`versionCode=130`, `versionName=1.3.0`, 1m 5s；零错误，新增 `cn.hie.engine` / `Island.kt` / `GlassFrame.kt` 零警告）。
   - `NativeCheck.java`：`191 PNGs decoded ... 18 OGG SFX present, zero ducks/HTML/WebView`；`Passed 11 arenas, 11 puzzles, 24 labs, loop limit and content counts`；`ICU regex check passed (52 patterns verified)`。
   - `zipalign -c -P 16 4`：**ZIPALIGN_OK**；`aapt2 dump badging` 确认 `versionCode='130' versionName='1.3.0'`、`targetSdkVersion:'36'`、零 `uses-permission`。
   - 本地产物：`android/output/JavaCombat-Android-1.3.0-debug.apk`（`13,462,397` B / **12.84 MB**，SHA-256 `8ba451575ce22c8a4a5663c30a92db74a44279af1d4132476fd1bb989414884d`）。

## 2026-12-28 JavaCombat 1.0.0 正式版（versionCode 131）
- 此前 1.1.x–1.3.0 均为测试预览；本次以 `1.0.0` 作为首个正式版发布（内容等同 1.3.0，仅版本标识变更）。
- `versionCode` 提升至 131 以保证可覆盖安装测试版；applicationId / 签名 / 存档不变。
- 发布 tag：`v1.0.0-android`；旧 release 全部标记为 Pre-release（测试预览）。

## 2026-12-28 Android 1.0.4（135）：全量题库解析与答案核对修复
- 根因：此前 `4be3e02` 通过通用知识点/题型模板批量填充了 631/641 道题的解析，导致大量答非所问（如 `p6_q05` `char ch="a";` 被误贴为 `boolean`/`float` 解析，36 道找错题误贴为 `static` 解析，17 道编程题统一误写为内置 JDK 27 判题）。
- 全量逐题核对 641 道题目（含直接查看 `data/media/` 下 82 张读程原图、84 张找错原图及 10 张选择配图，并用 `javac`/`java` 实跑验证易错代码题）：
  - 重写 **583** 条逐题解析，唯一解析数从 **437** 提升至 **625 / 641**；零空解析、零模板残留、零 `{{}}`、富文本标记全平衡且前缀与答案 100% 一致。
  - 修正 10 处明显错误或污染的答案/可接受答案：
    - `ut1_tf_2`（编译用 `java` 命令）：`True` → `False`
    - `p2_q15`（异常应用说法恰当的是）：`A` → `B`
    - `ut1_mcq_3`（`java.exe` 作用）：`C` → `B`
    - `ut4_mcq_1`（缺失 `B b = new B();` 声明）：`B` → `A`
    - `p5_q41`（读程答案混入题干文字）：清洗为 `110`
    - `p1_q28`、`p2_q21`：主答案修正为无空格 `9是三等奖`（同时兼容带空格写法）
    - `p3_q23`：主答案拆分为 `重写`（兼容 `覆盖`/`override`/`Override`）
    - `p3_q27`：去掉盘符后多余空格 `D:\JDK\lib`（兼容 `.;D:\JDK\lib`）
    - `ut1_fill_4`：`acceptedAnswers` 补充 `JVM`、`虚拟机`
- 顺手修复：`MainActivity.kt` 模考成绩报告改用 `RichText.render`、编程题参考答案弹窗改用 `RichText.strip`；`OptionAnalyzer.kt` 的 `CHAR_DBL_RE` 支持中文弯引号 `“”`。

## 2026-12-28 Android 1.0.5（136）：修复闯关「圣典」弹窗闪退
- 修复 `GlassSheetDialog`（`MotionUi.kt`）在 `b6d25ea` 引入的 edge-to-edge 生命周期问题：
  - 将 `configureEdgeToEdgeWindow()`（含 `setDecorFitsSystemWindows(false)`、`insetsController`、`layoutInDisplayCutoutMode`、状态栏/导航栏透明与对比度关闭）从 `init`（`setContentView` 之前）延后到 `super.show()` 之后执行，避免在 DecorView 尚未附着时触发 OEM/API 35+ 崩溃；并对各段窗口 API 加 `runCatching` + `CrashLog.record` 兜底。
  - `show()` 增加 `hostActivity.isFinishing || hostActivity.isDestroyed` 判断及 `super.show()` 捕获，`requestApplyInsets()` 延后至 `root.post`。
  - `OnApplyWindowInsetsListener` 内不再同步修改 `panel.layoutParams`，改用 `panel.post` 与安全转换 `as? FrameLayout.LayoutParams`；`addOnLayoutChangeListener` 在 `post` 中重新计算 `effectiveMaxHeight()` 并检查 `!isDismissing`。
  - `ScrollView` 使用标准 `LinearLayout.LayoutParams(-1, -2, 1f)` 替代匿名子类。
- `MainActivity.kt` 中「圣典」按钮调用 `openMiniBook` 增加 `runCatching` + `CrashLog.record` 兜底（打开失败不扣次数），并将 `renderSpells(q)` 延后到 `spellBar.post` 避免在点击回调中同步重建按钮容器。
