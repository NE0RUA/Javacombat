<p align="center">
  <img src="docs/icon.png" alt="JavaCombat" width="116" />
</p>

<h1 align="center">JavaCombat</h1>

<p align="center">
  <b>Play Java, ace the exam.</b><br />
  <span>零基础游戏化 Java 闯关学习与期末备考桌面软件</span>
</p>

<p align="center">
  <a href="https://github.com/NE0RUA/Javacombat/releases/latest"><img src="https://img.shields.io/github/v/release/NE0RUA/Javacombat?display_name=tag&label=release" alt="Release" /></a>
  <a href="https://github.com/NE0RUA/Javacombat/stargazers"><img src="https://img.shields.io/github/stars/NE0RUA/Javacombat?style=flat&label=stars" alt="Stars" /></a>
  <a href="https://github.com/NE0RUA/Javacombat/issues"><img src="https://img.shields.io/github/issues/NE0RUA/Javacombat" alt="Issues" /></a>
  <img src="https://img.shields.io/badge/Windows-10%20%2F%2011%20x64-0a84ff?logo=windows&logoColor=white" alt="Windows" />
  <img src="https://img.shields.io/badge/JDK-27%20Bundled-ff9f0a" alt="JDK 27" />
  <img src="https://img.shields.io/badge/license-MIT-informational" alt="License" />
</p>

---

## 简介

JavaCombat 是一个 **开箱即用、内置完整判题环境** 的 Windows 独立桌面 Java 学习软件。  
融合 **2D 网格代码闯关、交互式微课实验室、多模态实训沙箱与全题型 RPG 刷题**，帮助零基础学习者快速上手并覆盖期末核心考点。

| 核心能力 | 说明 |
| :--- | :--- |
| **零基础启蒙 & 2D 战场** | 8 步零基础互动入门学院 + 11 关 2D 网格 Java 战场，支持积木 → 骨架 → 真代码三阶过渡 |
| **交互微课 & 考点精讲** | 38 张全考点微课卡 + 12 套互动教学示范，Miuix 单页双步翻页与左侧章节目录 |
| **多模态代码锻造坊** | 38 个实训直连内置 JDK 27 判题，覆盖 Console / OOP、IO 虚拟目录、H2-MySQL JDBC 与 Swing |
| **RPG 试炼 & 封印魔典** | 641 道题库（180 张原卷截图）+ 12 套模考卷 + 9 份单元测试，内置 FSRS 错题队列与热力雷达 |

## 截图

| 大陆地图 | 零基础 8 步入门教程 |
| :---: | :---: |
| ![大陆地图](docs/screenshots/world-map.png) | ![零基础入门教程](docs/screenshots/tutorial.png) |

| 2D 网格 Java 战场 | 多模态代码锻造坊 |
| :---: | :---: |
| ![2D 网格战场](docs/screenshots/arena.png) | ![代码锻造坊](docs/screenshots/forge.png) |

| 封印魔典 | 模考高塔 |
| :---: | :---: |
| ![封印魔典](docs/screenshots/grimoire.png) | ![模考高塔](docs/screenshots/exams.png) |

## 功能

<details>
<summary><b>零基础入门 & 2D 网格战场</b></summary>

- **8 步零基础启蒙学院（v1.1 全面升级）**：专为从未写过代码的绝对新手打造——含英文输入法铁律、单卡主动回忆「闪卡速记挑战」（16 个高频英文单词，先猜再翻 + 谐音与生活比喻）、10 关「符号找茬」真假英文标点挑战、学徒式拖拽/点选拼出第一段 `HelloJava`（自动补进位与标点 + 手写避坑提醒 + 故意写中文分号报错体验）、手把手 2D 舞台、5 种变量收纳盒（含 `=` 与 `==` 对比）、交互式 `if / else if / else` 血量决策台与 `&& / || / !` 宝箱实验、`for` 三零件解剖 + 单步/自动 2D 奔跑、`while` 喝药循环、`break / continue` 炸弹走廊与 4 道毕业信心小测
- **11 关 2D 网格战场**：覆盖基础走位、收集宝石、攻击怪物、循环与条件分支、方法封装与召唤元素等核心语法
- **三阶脚手架**：**Lv.1 积木拼装（Faded Parsons）→ Lv.2 骨架填空 → Lv.3 Monaco 真代码**，支持 `Ctrl + Enter` 运行与单步 / 倍速回放
- **High-DPI 60fps 渲染**：Canvas 2D 实时驱动跳步抛物线、金色残影、双层发光剑气、环境微粒、实时变量监控与通关礼花

</details>

<details>
<summary><b>交互微课 & 4 色考点精讲</b></summary>

- **全考点覆盖**：9 大必考单元 + 3 个 `[拓展·非必考]` 秘境，共 **38 张精讲卡**，641 道题目全部精准归类至对应知识点
- **Miuix 单页翻页与目录侧边栏**：每个知识点拆为「第 1 页 · 互动示范」与「第 2 页 · 考点精讲」，支持键盘 `← / → / Esc` 与左上角 `☰ 目录` 快速跳转
- **12 套可交互教学示范**：JVM 编译流程、类型转换与自增、`switch` 穿透、`2×3` 数组与越界、二分查找、栈堆内存、多态动态绑定、`try-catch-finally`、字符串常量池、IO 字节/字符流、JDBC 事务回滚、Swing 布局预览
- **4 色语义高亮 & 收藏**：琥珀金（必考重点）、天空蓝（代码语法）、翡翠绿（正确结论）、玫瑰红（易错警示），每张卡均可一键收藏到「封印魔典」

</details>

<details>
<summary><b>多模态代码锻造坊</b> · <code>JDK 27</code></summary>

- **38 个单元与真题实训**：直连本机内置 `jlink` 裁剪版 JDK 27 真实编译运行，4s 超时强制回收进程树
- **四大判题模式**：
  - `Console / OOP`：标准输出校验、类结构与反射断言
  - `IO 沙箱`：独立虚拟目录读写验证与路径穿越拦截
  - `JDBC 沙箱`：内置 H2（`2.3.232`）MySQL 兼容内存库与 Commons DbUtils（`1.7`）
  - `Swing 沙箱`：无头组件树与事件校验，并支持可选桌面窗口弹出
- **人话报错翻译**：24 条高频编译 / 运行报错中文诊断（全角符号、缺分号、大小写、`cannot find symbol` 等），支持切换原始英文日志与报错行高亮

</details>

<details>
<summary><b>RPG 试炼、封印魔典 & 模考高塔</b></summary>

- **641 道完整题库**：涵盖选择、判断、填空、挑错、读程、编程、简答 7 类题型，含 **180 张原卷代码截图**（点击高清放大）
- **回合制 RPG 战斗**：HP / 连击 Combo / 暴击光弹，配备 3 张战术法术卡（排错透镜 / 语法圣典 / 时光回溯）；每题限用 1 个道具且仅 1 次，不适用场景摇晃提醒且不误扣次数
- **封印魔典**：基于轻量 FSRS 调度自动收集错题；含 9×7 掌握度热力矩阵、收藏的易混知识点、按错误次数排序的「错题知识点」排行榜，支持弹窗确认一键清空（保留 XP、进度与收藏）
- **终焉高塔**：12 套全真模拟卷 + 9 份单元测试卷（共 135 题），倒计时自动批改并将错题同步至封印魔典

</details>

<details>
<summary><b>桌面客户端、视觉动效 & 音频引擎</b></summary>

- **独立无黑框桌面壳**：C# WinForms + Microsoft WebView2（`1.0.4443.33`），默认最大化启动、支持 `F11` / `Alt+Enter` 全屏、单实例唤醒、Win32 Job Object 关窗自动清理子进程
- **纯暗黑曜石视觉与动效**：Miuix 上下渐进模糊、全弹窗双向 iOS 非线性阻尼动画（`cubic-bezier(0.32, 0.72, 0, 1)`）、Apple Intelligence × Gemini 辉光开场 + 预模糊主页面截图背景 + 鸿蒙风格粒子消散
- **程序化音效与自适应 BGM**：零外部音频依赖的 Web Audio 引擎（动态压限 + 双声道大厅混响），含 18 种交互 / 战斗音效与 `explore` / `battle` 双主题循环 BGM；顶栏提供独立音乐与总音效开关，切后台自动淡出
- **随身零基础助教**：左下角浮动抽屉，提供按页面自适应的「本页指引」、31 条可搜索「符号与单词词典」与快速直达
- **极简安装程序**：自动跟随 Windows 浅色 / 深色系统主题与高 DPI 缩放，仅保留安装目录、3 个快捷选项与「下一步 / 取消」

</details>

## 兼容性

| 项目 | 要求 |
| :--- | :--- |
| 系统 | **Windows 10 / Windows 11**（仅 64 位 x64） |
| 运行环境 | **无需预装**（已内置 `Node.js v24`、`jlink` 裁剪版 `JDK 27` 与 VC++ 运行库） |
| 桌面容器 | Microsoft WebView2 Runtime（旧版 Win10 缺失时自动回退 Edge/Chrome 无边框应用窗口） |
| 网络代理 | 内置 `127.0.0.1` 代理绕过，开着 Clash / VPN / 校园网代理亦可正常启动 |
| 权限 | 免管理员权限，默认安装至 `%LOCALAPPDATA%\JavaCombat` |

## 安装

1. 前往 [Releases](https://github.com/NE0RUA/Javacombat/releases/latest) 下载单文件安装包 `JavaCombat-Setup-v1.2.1-Win64.exe`
2. 双击运行安装向导（自动跟随 Windows 浅色 / 深色主题），选择安装目录后点击「下一步」
3. 安装完成后通过桌面快捷方式启动即可使用；覆盖升级会自动保留 `user-data/progress.sqlite` 学习进度

> 若想切换全屏 / 窗口模式，可在软件内按 `F11` 或 `Alt + Enter`。

## 本地开发与打包

```powershell
# 1. 安装依赖
npm install
npm --prefix client install

# 2. 编译 Java 判题 SDK 与前端
npm run build:sdk
npm run build:client

# 3. 启动本地服务（http://127.0.0.1:3000）
npm start

# 4. 运行判题与 API 测试
npm test

# 5. 构建桌面客户端与单文件 EXE 安装包
npm run build:desktop
npm run package
```

> 二次打包时需确保本机具备 JDK 27（`jlink.exe`）与 .NET Framework `csc.exe`。

## 反馈

请通过 [Issues](https://github.com/NE0RUA/Javacombat/issues) 提交，并附上：

1. Windows 版本（Win10 / Win11 版本号）与屏幕缩放比例
2. 复现步骤与预期 / 实际行为
3. 相关截图（如遇判题异常可附上代码片段与报错信息）

## 技术栈

- Vue 3 · TypeScript · Vite 6 · Tailwind CSS 3 · Pinia · Monaco Editor · Canvas 2D · Web Audio API
- Node.js v24 · Express 4 · `node:sqlite` (`DatabaseSync`)
- JDK 27 (`jlink`) · H2 `2.3.232` · Commons DbUtils `1.7`
- C# WinForms (.NET Framework 4.x) · Microsoft WebView2 SDK `1.0.4443.33`
- Python 3.13 (`python-docx`, `pymupdf`, `Pillow`)

## 许可证

原创代码基于 [MIT License](LICENSE) 开源。  
题库内容与部分原卷截图仅用于个人学习与复习参考，第三方依赖遵循各自许可证；部分英雄图标与场景装饰素材参考自 CodeCombat 开源资产。

## Star History

<p align="center">
  <a href="https://www.star-history.com/?repos=NE0RUA%2FJavacombat&amp;type=date&amp;legend=top-left">
    <picture>
      <source media="(prefers-color-scheme: dark)" srcset="https://api.star-history.com/chart?repos=NE0RUA/Javacombat&amp;type=date&amp;theme=dark&amp;legend=top-left" />
      <source media="(prefers-color-scheme: light)" srcset="https://api.star-history.com/chart?repos=NE0RUA/Javacombat&amp;type=date&amp;legend=top-left" />
      <img alt="JavaCombat GitHub star history" src="https://api.star-history.com/chart?repos=NE0RUA/Javacombat&amp;type=date&amp;legend=top-left" />
    </picture>
  </a>
</p>
