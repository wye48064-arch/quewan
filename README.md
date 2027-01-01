# quewan

书影音聚合（书库 / 音库 / 影库 + 统一搜索）。S1 阶段为**框架壳**：
单 Activity + Compose Navigation + 悬浮玻璃底栏 + 可裁剪的 feature 模块机制。

- 技术栈：Kotlin 2.5.0 + Jetpack Compose（BOM 2026.12.00）+ Navigation Compose + DataStore
- 液态玻璃：[Kyant0/AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass)（`io.github.kyant0:backdrop:2.0.2`）
- 版本组合（AGP 9.5.3 / Gradle 9.9.4 / compileSdk 37.2）整体复用 orb-android 已验证组合，最大化命中本地构建缓存

## 模块结构

```
app                 # 壳：MainActivity + NavHost + 玻璃底栏 + 搜索页 + 设置页
core-model          # SearchResult 统一模型、RouteKey（含沉浸式路由前缀扩展点）
core-common         # FeatureInitializer 契约 + ServiceRegistry（ServiceLoader 聚合清单）
core-ui             # 主题 token（浅/深色）+ GlassSurface 玻璃包装组件 + 底栏 + 空库模板
core-storage        # SettingsRepository（DataStore，当前仅持有玻璃开关）
feature-bookshelf   # 书库（空态占位），暴露 NavGraphBuilder.bookshelfGraph()
feature-audio       # 音库（空态占位），暴露 NavGraphBuilder.audioGraph()
feature-video       # 影库（空态占位），暴露 NavGraphBuilder.videoGraph()
```

依赖方向：`app → core-* + feature（仅打包）`；`feature → core-*`；
**feature 之间零依赖、core 不依赖 feature、app 不 import 任何 feature 类**。

## 解耦机制（手写聚合清单）

每个 feature 提供一个 `FeatureInitializer` 实现类，并在
`src/main/resources/META-INF/services/com.quewan.core.common.FeatureInitializer`
中登记全限定类名。app 壳通过 `core-common.ServiceRegistry`（`java.util.ServiceLoader`）
在运行时聚合收集所有初始化器，逐个回调其 `NavGraphBuilder.buildGraph()` 注册路由图。
app 源码中不存在任何 feature 符号引用。

## 隔离编译（删库验证）

删除任一 feature 模块后工程仍可编译，操作步骤（以 feature-video 为例）：

1. `settings.gradle.kts`：注释掉 `include(":feature-video")`；
2. `app/build.gradle.kts`：注释掉 `implementation(project(":feature-video"))`；
3. `./gradlew :app:assembleDebug`。

app 与 core-* 源码无需任何改动——feature 的路由注册完全依赖运行时清单发现。

## 构建

```bash
./gradlew :app:assembleDebug      # 出调试包
./gradlew :app:assembleRelease    # 出 R8 压缩的发布包（注意 proguard-rules.pro 中的 ServiceLoader keep 规则）
```

要求：JDK 21（Temurin，`tools/jdk21.zip` 待就位后配置 `JAVA_HOME`）、
`ANDROID_HOME` 指向本机 SDK、Gradle 走 wrapper（9.9.4）。

## 液态玻璃与降级

- 玻璃**只出现在悬浮层**（底栏）：NavHost 内容区作为 `layerBackdrop` 采样源，
  底栏经 `core-ui.GlassSurface` 统一绘制；内容区保持纯色 token。
- 设置页提供"液态玻璃效果"开关：内存态即时生效（`core-ui.GlassSwitch`），
  并经 `core-storage.SettingsRepository` 持久化到 DataStore，启动时回灌。
- 降级矩阵（GlassSurface 内部实现，业务无感）：

| 运行环境 | 表现 |
|---|---|
| API 33+ | vibrancy + blur + lens 完整折射 |
| API 31–32 | vibrancy + blur 磨砂（无 lens） |
| API 26–30 | 无系统模糊，仅半透明基底 |
| 开关关闭 / 无采样源 | 半透明实色面板 |

## 路线图

- S2：统一搜索接入（SearchResult 归一 + kotlinx.serialization + 网络层）、
  玻璃 spike（中央搜索钮玻璃样式、折射参数调优）、Room 数据表、Hilt 评估
- feature 新增沉浸式页面（阅读/播放）时，在 `core-model.RouteKey.immersiveRoutePrefixes`
  追加前缀即可自动隐藏底栏

## 致谢

- [Kyant0/AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass)（Apache-2.0）
- Jetpack Compose / Material 3 / AndroidX（Apache-2.0）
- 版本组合参考工程：orb-android
