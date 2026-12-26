# JavaCombat

<p align="center">
  <strong>零基础也能轻松上手的游戏化 Java 学习与期末备考桌面软件</strong><br />
  内置 WebView2 桌面壳 + Node.js v24 + JDK 27 精简判题沙箱 · 开箱即用，无需配置环境变量
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Platform-Windows%2010%20%2F%2011%20x64-0a84ff?style=flat-square" alt="Windows 10/11 x64" />
  <img src="https://img.shields.io/badge/JDK-27%20Bundled-ff9f0a?style=flat-square" alt="JDK 27" />
  <img src="https://img.shields.io/badge/Frontend-Vue%203%20%2B%20TypeScript-30d158?style=flat-square" alt="Vue 3 + TypeScript" />
  <img src="https://img.shields.io/badge/Release-v1.0%20Single%20EXE-5e5ce6?style=flat-square" alt="Release v1.0" />
</p>

---

## ✨ 核心功能

- **零基础 6 步互动入门学院**：从中文 → Java 对照热身、`HelloJava` X 光逐词拆解、故意触发报错体验人话翻译，到变量盒子实验、`if / else` 与 `for` 循环滑块驱动 2D 角色，帮助零基础同学快速建立编程直觉。
- **11 关 2D 网格 Java 战场**：支持 **Lv.1 积木拼装（Faded Parsons）→ Lv.2 骨架填空 → Lv.3 Monaco 真代码** 三阶过渡；通过本机 JDK 27 真实编译运行，以 60fps High-DPI Canvas 播放走位、收集宝石、剑气攻击、残影与通关礼花。
- **38 张全考点微课 + 12 套交互教学示范**：Miuix 风格单页双步翻页与左侧章节目录侧边栏（每张知识点含「互动演示页」+「4 色重点考点精讲页」），覆盖 JVM 编译流程、类型转换与自增、数组/二分查找、栈堆内存、多态动态绑定、`try-catch-finally`、字符串常量池、IO 流、JDBC 事务、Swing 布局等核心考点，并支持一键收藏易混知识点。
- **多模态代码锻造坊（38 个实训）**：直连本机 JDK 27 沙箱，支持 Console / OOP 反射断言、IO 虚拟目录（防路径穿越）、H2-MySQL JDBC 内存数据库沙箱与 Swing 组件树校验，并提供 24 条常见 Java 编译/运行报错的中文人话翻译。
- **RPG 真题试炼 & 12 套全真模考高塔**：收录 **641 道题库**（含 **180 张原卷代码截图**、12 套综合模拟卷、9 份单元测试），内置回合制 HP/Combo 战斗与 3 张战术法术卡（排错透镜 / 语法圣典 / 时光回溯，每题限用 1 个道具且不误扣次数）。
- **封印魔典（间隔重复复习 + 错题知识点排行）**：基于轻量 FSRS 调度自动收集错题，展示 9×7 掌握度热力矩阵、收藏的易混知识点、按错误次数排序的「错题知识点」精讲卡，并支持弹窗确认一键清空（保留 XP、进度与收藏）。
- **纯暗黑曜石视觉 + 程序化音效与自适应 BGM**：Miuix 上下渐进模糊、全弹窗双向 iOS 非线性阻尼动画、Apple Intelligence × Gemini 辉光开场（预模糊主页面截图背景 + 鸿蒙风格粒子消散）；零外部音频依赖的 Web Audio 合成引擎，含 18 种交互/战斗音效与 `explore` / `battle` 双主题循环 BGM（顶栏可独立开关）。
- **独立无黑框 Windows 桌面客户端**：C# WinForms + Microsoft WebView2 原生外壳，默认最大化启动、支持 `F11` / `Alt+Enter` 全屏、Win10/11 高 DPI 自适应、内置代理绕过（兼容 Clash / VPN / 校园网），关窗自动结束子进程无后台残留。安装程序自动跟随 Windows 浅色/深色系统主题并适配各种 DPI 缩放。

---

## 📸 页面截图

### 大陆地图（九大必考圣殿 & 拓展秘境）
![大陆地图](docs/screenshots/world-map.png)

### 零基础 6 步互动入门教程
![零基础入门教程](docs/screenshots/tutorial.png)

### 2D 网格 Java 战场
![2D 网格战场](docs/screenshots/arena.png)

### 多模态代码锻造坊
![代码锻造坊](docs/screenshots/forge.png)

### 封印魔典（FSRS 错题队列 & 错题知识点）
![封印魔典](docs/screenshots/grimoire.png)

### 终焉高塔（12 套模考卷 & 9 份单元测试）
![模考高塔](docs/screenshots/exams.png)

---

## 📦 下载与安装

前往本仓库的 **Releases** 页面下载单文件安装包 `JavaCombat-Setup-v1.0-Win64.exe`（Windows 10 / 11 64 位）：

1. 双击运行安装向导（免管理员权限，自动跟随系统浅色/深色主题）。
2. 选择安装目录后点击「立即安装」（覆盖升级会自动保留 `user-data/progress.sqlite` 学习进度）。
3. 无需安装 Node.js、JDK 或 VC++ 运行库，安装完成后通过桌面快捷方式即可直接启动。

> 若旧版 Windows 10 未安装 WebView2 Runtime，客户端会自动回退至 Edge/Chrome 无边框应用窗口并附带一键下载入口。

---

## 🛠 技术栈

| 层级 | 技术 |
| :--- | :--- |
| 桌面客户端 | C# WinForms (.NET Framework 4.x) + Microsoft WebView2 SDK (`1.0.4443.33`) |
| 前端界面 | Vue 3 + TypeScript + Vite 6 + Tailwind CSS 3 + Pinia + Vue Router + Monaco Editor + Canvas 2D |
| 音效引擎 | 原生 Web Audio API 程序化合成（动态压限 + 双声道大厅混响 + 双主题自适应 BGM） |
| 后端服务 | Node.js v24 + Express 4 + 原生 `node:sqlite` (`DatabaseSync`) |
| Java 判题 | `jlink` 裁剪版 JDK 27 + H2 (`2.3.232`) + Commons DbUtils (`1.7`) |
| 数据解析 | Python 3.13 (`python-docx`, `pymupdf`, `Pillow`, 自研 MS-CFB `.doc` 读取器) |
| 安装包 | C# WinForms 自解压单文件安装器 (`JCPKG001` 载荷封装) |

---

## 💻 本地开发与打包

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

> 说明：由于本地学习数据、课程图片和构建产物均做了分离管理，二次打包时需确保本机具备 JDK 27 (`jlink.exe`) 与 .NET `csc.exe`。

---

## 🤖 AI 工具标注

本项目在架构设计、题库解析、前后端开发、动画与音效合成、桌面端打包及文档编写过程中使用了以下 AI 工具辅助完成：

- **GPT6.3astra**
- **Gemini4Neon**

---

## 📄 说明

本项目仅用于个人 Java 编程学习与期末复习参考。部分界面英雄图标与场景装饰素材参考自 CodeCombat 开源资产。
