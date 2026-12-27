# JavaCombat Android 1.2.0

包名 `cn.javacombat.adventure`，`versionCode 120`。使用原有调试签名覆盖安装 `1.1.3` 可保留 `interactive_progress` 中的本机进度。请勿卸载或清数据。

## 原生实现与本次修复

1. **HyperOS 4 液态玻璃悬浮底栏 + 真高斯模糊 + 跟手拖动**（`HyperOs4Dock.kt`、`GlassFrame.kt`）：
   - 根部常驻 `GlassFrame` + `HyperOs4Dock`（切页不再销毁重建底栏，避免闪烁和弹簧速度中断）。
   - Android 12+（API 31+）启用硬件加速 `RenderNode` + `RenderEffect`：`26dp` 实时高斯模糊链路叠加 `1.38×` 饱和度增强，精准裁剪在底栏胶囊轮廓内（绝不自采样底栏自身）；顶部滚动时同步提供 `18dp` 渐进式模糊消融带。
   - 按住或拖动底栏滑块时叠加**光学折射透镜层**（`14dp` 模糊 + `1.045×` 微微放大）与非对称弹簧果冻拉伸，支持 1:1 跟手横向拖动、边缘橡皮筋阻尼、速度甩动吸附与跨格震动反馈，图标与文字随胶囊重叠度实时渐变缩放；深浅主题自适应。
2. **贴图与图片加载全面修复**（`Art.kt`、`Island.kt`、`MainActivity.kt`）：
   - `Art.get()` 支持路径归一化（兼容 `/coco-assets/...`、`/media/...`、裸文件名与旧版/异常存档值并兜底 `duck_anya.png`）、字节流两遍解码（`ARGB_8888`、最大边 `2048px` 防 OOM、`Bitmap.DENSITY_NONE` 防止高 DPI 异常放大）与 16–32 MiB 动态 LRU 缓存。
   - 新增 `AspectImageView` 在 `ScrollView`/`LinearLayout` 内精确按自然宽高比测量，解决 180 张原卷代码截图、4 张实训配图与战场横幅在部分机型塌陷或无法显示的问题；新增全屏双指缩放（1×–5×）与双击 2.5× 放大的 `ZoomImageDialog`。
   - `Island` 与 `Board` 使用独立洁净的 `bitmapPaint` 并按比例绘制英雄鸭贴图（不再变形或受文字画笔颜色污染）；首页单元卡片展示对应 `duck_*.png` 贴图，代码战场顶部展示 `arena-dueling-grounds.png` 横幅。
   - `app/build.gradle` 配置 `noCompress += ['png', 'json', 'js']` 并确保 `merge*Assets` 强制依赖 `bundleNative`。
3. **离线执行引擎**：保留原 `Rhino 1.7.15.1`（MPL 2.0，见 `assets/NOTICE.txt`）受限教学解释器与 193 张原生 PNG 资产，无 HTML / Vue / WebView 依赖。

## Gradle 一键构建与验证

环境要求：JDK 21、Android SDK `platforms;android-37.0` + `build-tools;37.0.0`、Node.js（仓库根目录已安装 `client/node_modules`）。

```bash
# 1. 安装 client 依赖（供 native-assets.mjs 读取 typescript）
npm ci --prefix client

# 2. 跑领域逻辑与解释器测试
node --test android/tests/domain.test.mjs

# 3. 构建 Debug APK（自动执行 bundleNative）
cd android
./gradlew assembleDebug

# 4. 运行 NativeCheck 校验 APK 内 193 张 PNG、零 WebView 依赖与全部关卡/实训
RHINO=$(find ~/.gradle/caches -name "rhino-1.7.15.1.jar" | head -n 1)
java -Dfile.encoding=UTF-8 -cp "$RHINO" tests/NativeCheck.java app/build/outputs/apk/debug/app-debug.apk
```

产物路径：`android/app/build/outputs/apk/debug/app-debug.apk`
