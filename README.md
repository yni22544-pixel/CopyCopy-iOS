<p align="center">
  <img src="docs/icon.png" width="120" height="120" alt="CopyCopy Icon" />
</p>

<h1 align="center">CopyCopy iOS</h1>

<p align="center">
  一款轻量、纯净无广告的 iOS 漫画 &amp; 轻小说阅读器（Kotlin Multiplatform + Compose Multiplatform）
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Platform-iOS%2015%2B-black?logo=apple&logoColor=white" alt="iOS 15+" />
  <img src="https://img.shields.io/badge/Kotlin-2.0-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin 2.0" />
  <img src="https://img.shields.io/badge/UI-Compose%20Multiplatform%20M3-4285F4?logo=jetpackcompose&logoColor=white" alt="Compose M3" />
  <img src="https://img.shields.io/badge/Version-v1.0.0-blue" alt="v1.0.0" />
  <img src="https://img.shields.io/badge/License-MIT-green" alt="MIT License" />
</p>

---

## 核心特性

- **纯净无广告**：无开屏、无信息流广告、无弹窗。「首页 / 分类 / 排行 / 书架 / 我的」五栏结构，支持浅色、深色与跟随系统，Material 3 配色。
- **漫画 + 轻小说双支持**：首页顶部一键切换；横向人物轮播、编辑推荐、热门标签、分页「加载更多」。
- **漫画全能阅读器**：
  - 条漫竖滑（整条缩放 + 自由拖动）、左到右翻页、日漫右到左翻页；
  - 双指缩放、双击放大、点击左右区域翻页、滑到底自动无缝衔接下一话；
  - 章节目录侧栏（在读直接跳章、标已读）、N+3 页预加载、阅读进度记录到页。
- **轻小说深度阅读器**：
  - 上下滚动 / 左右平移两种翻页，覆盖算法按字体实测分页，跨页内容连续；
  - 4 套护眼主题（纯白、羊皮、豆绿、暗夜），字号 / 行距 / 段距 / 页边距独立调节；
  - 卷内插图内联渲染，读到卷尾自动接下一卷，进度精确到页。
- **简繁自动转换**：纯 Kotlin 词组优先繁转简引擎，书名 / 简介 / 目录 / 正文分别可开关，书架与详情同步生效。
- **书架、追更与离线**：
  - 默认书架 + 自定义书架（新建 / 改名 / 删除），加入书架时选择归属；
  - 筛选与排序（最近阅读 / 加入时间 / 书名，均可正倒序），检查更新标「有新章节」；
  - 漫画按话、小说按卷批量下载，支持断点续下、失败重试、按作品分组管理与批量清理，下载后完全离线可读。
- **账号与同步**：可选登录拷贝账号（账号密码 / Token），自动带上账号身份与头像，支持云端收藏夹同步；本地 WebDAV（坚果云 / Alist / Nextcloud）备份与恢复、JSON 导出。
- **网络工具箱**：接口节点切换与测速、图库 CDN 线路、地区参数、UA 伪装（含自定义 UA）、请求超时、HTTP / SOCKS5 代理。
- **阅读统计**：阅读时长与阅读天数，最近浏览记录可清空。

---

## 技术栈与架构

- **语言与 UI**：Kotlin 2.0、Compose Multiplatform 1.7、Material 3
- **网络**：Ktor 3（Darwin / OkHttp 双引擎，可注入代理与自定义 UA）
- **图片**：Coil 3（共享内存与磁盘缓存，离线页走本地字节解码）
- **存储**：轻量 KV（iOS 用 `NSUserDefaults`，Android 用 `SharedPreferences`），无数据库依赖
- **架构**：单 Activity + Compose 导航栈，`ContentSource` 抽象数据源，`Store` / `Platform` 走 `expect` / `actual`

```text
composeApp/src/commonMain/kotlin/com/purecopy/ios/
├── data/     # 数据源、网络、书架、下载、阅读设置、简繁转换、备份
├── ui/      # 首页 / 分类 / 排行 / 书架 / 搜索 / 详情 / 作者 / 阅读器 / 下载 / 我的
└── App.kt   # 导航栈与主题
```

---

## 构建与安装

### 环境要求
- macOS（Xcode 15+）或直接用 GitHub Actions 云端构建
- JDK 17、Kotlin 2.0

### 云端构建（推荐）
仓库已配置 `.github/workflows/ios.yml`：推送后自动编译 arm64 静态框架并打包**未签名 IPA**，产物在 Actions 页面的 Artifacts 里下载。

### 本地构建
```bash
./gradlew :composeApp:linkReleaseFrameworkIosArm64
cd iosApp && xcodegen generate && xcodebuild -project CopyCopy.xcodeproj -scheme CopyCopy -configuration Release -sdk iphoneos -destination 'generic/platform=iOS' CODE_SIGNING_ALLOWED=NO build
```

### 安装
IPA 未签名，需自行签名后安装：
- AltStore / SideStore / Sideloadly 等自签工具；
- 或使用个人的开发者证书重签。

> 首次安装后如 iOS 16+ 提示「无法验证 App」，请先在「设置 → 隐私与安全性 → 开发者模式」中打开开发者模式并重启。

---

## 免责声明

本项目仅供个人技术学习与交流使用，与任何第三方漫画 / 小说平台无官方关联。所有内容均来源于公开网络接口，软件本身不存储、不分发任何版权内容。请支持正版作品，下载的测试内容请在 24 小时内删除。使用本软件产生的一切后果由使用者自行承担。

---

## 致谢

- 界面与功能参考 Android 版 [Copycopy](https://github.com/sui1559/Copycopy)（MIT）
- 图标来自上游仓库 `docs/icon.png`

## License

MIT
