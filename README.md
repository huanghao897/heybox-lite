# heybox Lite

面向方屏与圆屏 Android 手表的小黑盒（HeyBox）社区第三方客户端。

heybox Lite 围绕腕上小屏与低内存设备的高频场景设计，聚焦社区信息流、搜索、图文阅读、评论互动与云端签到，以紧凑布局和手势导航承载完整阅读体验。项目早期参考了 [HeyWear](https://github.com/m16a4666/HeyWear) 的方向，现由 Kotlin + Jetpack Compose 承载主界面，Java 负责网络、缓存、媒体与旧 ROM 兼容层。

- **源码版本**：`2.21`（`versionCode 224`），已发布的安装包见 [Releases](https://github.com/huanghao897/heybox-lite/releases)
- **技术栈**：Kotlin + Jetpack Compose（Material 3，BOM `2024.12.01`）主界面，Java 业务与兼容层
- **系统支持**：`minSdk 21` / `targetSdk 35` / `compileSdk 36`，JDK 17，优先适配 Android 7.0+ 方屏与圆屏手表
- **分支说明**：主界面迁移在 `feature/compose-migration` 分支推进，原生 View 版本保留于 `feature/ui-v2-native-view`

更多工程说明见 [工程文档](docs/PROJECT_DOCUMENTATION.md)、[代码边界规范](ARCHITECTURE.md) 与 [更新日志](CHANGELOG.md)。

## 功能

### 浏览与阅读
- **社区信息流**：双卡片列表搭配底部悬浮胶囊导航，支持下拉刷新、再次点击首页胶囊回顶刷新与自动分页加载
- **帖子详情**：解析并渲染富文本正文、标题层级、引用块、图片与图注、作者身份与发布归属地；支持正文与评论蓝链展示，以及帖子蓝链和 `@用户` 的应用内跳转
- **图片查看器**：支持缓存预览秒开、多图切换、双指/双击分级缩放、上下拖动退出、长图按可见区域分块加载与原图查看
- **省流模式**：帖子与评论图片、视频及游戏封面以占位框展示，点击按需加载；头像与官方表情正常显示
- **GIF 与离线缓存**：详情页支持 GIF 动图播放（低配设备自动显示静态图）；本地离线缓存已浏览图片，支持重复查看秒开、离线阅读及分项缓存清理
- **评论与阅读中心**：支持正文与评论官方表情渲染、一级评论及流式二级评论排版，内置阅读中心与阅读统计

### 搜索
- 顶部搜索入口与本地搜索历史
- 基于 `offset` 的连续分页加载，翻页失败保留当前结果与滚动位置
- 从帖子详情返回时保留搜索结果与滚动位置

### 账号与互动
- 支持游客浏览与二维码扫码登录
- 支持点赞、收藏、关注、发评论与评论点赞
- 支持查看我的收藏、稍后再看、浏览历史与个人动态空间
- 内置云端签到入口，支持服务配对、区分服务账号与小黑盒账号的登录/注册指引、计划设置、日志查看与手动执行

### 动效、表冠与交互
- 提供**完整 / 精简 / 关闭**三挡动效，首次启动按设备内存自动选挡，仅操作 GPU 友好属性并遵循系统「减弱动画」设置
- 支持双 View 页面转场、列表首屏交错入场、详情页正文/评论横向切换与右滑返回手势
- 支持旋转表冠滚动速度自定义（可直接输入超出滑杆上限的数值）与多机型表冠触感兼容

### 系统与引导
- 内置分场景使用教程，涵盖刷新、首页回顶、评论切换、长按头像、双击回复与看图手势，适配方屏/圆屏手表与手机，并可在设置中随时重看
- 内置启动公告、应用内版本检查与 APK 下载安装、诊断日志导出（`Download/heyboxlite`）
- 丰富的本地设置：深色模式、主题色、界面与正文字号、行距/字距/段距、圆屏适配与边距、省流/无图模式、动图开关、表冠速度、记住阅读位置、双击回复、离线缓存管理与关键词屏蔽

## 数据与网络

- **登录态存储**：登录 Cookie 仅保存在本地，Android 6.0+ 使用 Android KeyStore 加密存储，低版本自动降级。
- **在线心跳**：前台定期上报公开身份（小黑盒 ID、昵称、头像）、版本与设备信息，不包含 Cookie、token、签到凭据或浏览记录。
- **崩溃上报**：发生异常时向 `heyboxlite.xyz` 提交脱敏且限长的堆栈、设备环境与近期运行事件，不包含 Cookie、密码或帖子正文；未成功上报的记录保存在本地并在下次启动时补传。
- **传输策略**：默认禁用明文流量，更新、公告、诊断与签到服务均使用固定 HTTPS 域名并拒绝 HTTP 跳转。

## 构建与测试

需要 **JDK 17** 与 **Android SDK**，仓库已内置 Gradle Wrapper。

```powershell
# 调试包
.\gradlew.bat assembleDebug     # 输出：app/build/outputs/apk/debug/app-debug.apk

# 正式包
.\gradlew.bat assembleRelease   # 输出：dist/heybox-Lite-<版本>.apk 与 dist/heybox-Lite-latest.apk

# 单元测试（JUnit 4 + Robolectric + Compose UI Test）
.\gradlew.bat testDebugUnitTest
```

构建流程内建以下检查与处理：
- `verifyTextEncoding`：编译前检查 Java、Kotlin 与资源文件的编码异常及乱码标记
- `verifyJavaClassSize` / `verifyKotlinSourceSize`：限制新 Java 与 Kotlin 源文件不超过 500 行，并按 `config/java-size-limits.properties` 约束遗留 Java 大类体量
- Release 构建启用 R8 代码混淆与资源压缩，经 `verifyReleaseApkSignature` 校验签名证书 SHA-256 指纹后，由 `copyReleaseApkToDist` 复制至 `dist/`
- 签名配置可通过环境变量（`HEYBOX_RELEASE_STORE_FILE`、`HEYBOX_RELEASE_STORE_PASSWORD`、`HEYBOX_RELEASE_KEY_ALIAS`、`HEYBOX_RELEASE_KEY_PASSWORD`）或本地 `release-signing.properties` 提供；`applicationId` 以 `.preview` 结尾且未配置正式签名时自动回退至 debug 签名

## 项目结构

```text
heybox-lite/
├─ app/
│  ├─ build.gradle                    # 版本、依赖、签名、R8、编码与体量检查任务
│  ├─ proguard-rules.pro
│  └─ src/main/
│     ├─ AndroidManifest.xml
│     ├─ java/com/ronan/heyboxlite/   # Java 业务、网络、缓存、媒体与兼容层
│     ├─ kotlin/com/ronan/heyboxlite/ # Compose 页面、主题、控制器与状态模型
│     └─ res/                         # 矢量图标、主题、网络安全配置
├─ third_party/cnwearoverlay/         # 手表悬浮层与表冠兼容模块（:cnwearoverlay-runtime）
├─ config/                            # 代码体量约束等工程配置
├─ docs/                              # 工程文档与验收清单
├─ tasks/                             # 迁移进度与任务记录
├─ ARCHITECTURE.md                    # 模块职责与代码边界规范
├─ CHANGELOG.md                       # 版本变更记录
└─ README.md
```

### 核心模块

| 模块 | 职责 |
|------|------|
| `MainActivity` / `MainContentHost` / `ComposeAppHost` | Activity 生命周期、顶层装配与 Compose 路由宿主 |
| `ComposeFeed*` / `ComposeSearch*` / `ComposeProfile*` | 信息流、搜索、我的与个人动态页面及控制器 |
| `ComposeDetail*` / `ComposeComment*` / `DetailLoadCoordinator` | 帖子详情加载与展示、评论布局、回复草稿与点赞状态 |
| `ComposeReading*` / `ComposeSaved*` / `ComposeWatchLater*` | 阅读中心、收藏库、稍后再看、阅读统计与排版设置 |
| `ComposeSettings*` / `ComposeCheckin*` / `Tutorial*` | 设置、云端签到、排行榜、表单与分场景使用教程 |
| `ComposeImageViewer*` / `LongImageTileView` | 全屏图片查看器、长图区域分块加载与缩放状态 |
| `BottomNavigationController` / `ComposeBottomNavigation` | 底部悬浮胶囊导航挂载、绘制与回顶刷新 |
| `QrLoginController` / `WriteActionClient` | 二维码登录轮询、写操作节流与请求编排 |
| `FeedCollection` / `SavedPostParser` / `SearchState` | 帖子集合解析、收藏/历史结构解析、过滤去重与搜索分页状态 |
| `ApiClient` / `EndpointProvider` / `HeyboxSigner` | 小黑盒接口请求、路径混淆与参数签名 |
| `SessionStore` / `LocalCache` / `ModernCookieCrypto` | 本地登录态、设置项、离线缓存与 Cookie 加密 |
| `RichContent` / `EmojiRenderer` / `ImageLoader` / `GifSupport` | 富文本解析、表情渲染、图片加载/离线缓存与 GIF 播放 |
| `Motions` / `MotionSpec` / `PageTransitionController` / `DetailPager` | 动效系统、页面转场与详情页横滑手势 |
| `CrownHapticProvider` / `cnwearoverlay-runtime` | 表冠滚动速度与手表触感兼容 |
| `UpdateChecker` / `AnnouncementChecker` / `PresenceReporter` | 更新检查、公告拉取与前台在线心跳 |
| `CheckinCenter*` | 云端签到连接、流程状态机、页面渲染与固定 HTTPS 传输边界 |
| `NativeSignBridge` / `NativeSignService` | 官方请求安全参数兼容层（独立进程 `:native_signer`） |

主界面、全屏图片查看器、播放器控制与崩溃恢复界面已由 Jetpack Compose 承载，GIF、长图区域解码、视频 `SurfaceView` 与验证码 `WebView` 保留平台互操作层。

## 致谢

- [HeyWear](https://github.com/m16a4666/HeyWear) — 项目早期的手表端思路来源
- 小黑盒官方 App — 社区界面与交互参考
- 反馈群测试用户 — 提供了大量真机、弱网与不同手表 ROM 的实测反馈
