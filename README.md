# 喵岛 (MiooDao)

**简体中文** | [English](README_en.md)

[![Android CI](https://github.com/XZto502/Mioo_dao/actions/workflows/android-ci.yml/badge.svg)](https://github.com/XZto502/Mioo_dao/actions/workflows/android-ci.yml)
[![Latest Release](https://img.shields.io/github/v/release/XZto502/Mioo_dao)](https://github.com/XZto502/Mioo_dao/releases)
[![API](https://img.shields.io/badge/API-26%2B-brightgreen.svg)](https://developer.android.com/about/versions/oreo)
[![License: GPL v3](https://img.shields.io/badge/License-GPL%20v3-blue.svg)](LICENSE)

一个开源的 X 岛（`nmbxd.com`）第三方 Android 客户端，使用 Kotlin 和 Jetpack Compose 编写，支持本地缓存与离线阅读。

---

## 主要功能

- **浏览与阅读**：支持版块、时间线（含板块筛选）与串详情阅读，支持引用弹窗、正文内联引用预览以及全屏看图。
- **发帖与辅助工具**：支持发新串、回复、自动保存草稿箱、颜文字与骰子面板、GIF 上传压缩及内置涂鸦板。
- **收藏、订阅与历史**：支持多饼干管理与内置用户系统网页导入，支持本地收藏、云端订阅夹（含置顶与更新提醒）、桌面小组件、屏蔽规则以及浏览/发言/发串历史记录。
- **离线与备份**：支持全串离线缓存与增量更新，支持本地配置与收藏数据的导出和恢复。
- **外观与交互**：提供 Material 3 与 Miuix 两种界面风格，支持主题色、定时深浅色切换、可选液态玻璃效果、自定义顶栏背景以及应用内侧滑返回手势。

---

## 技术栈与项目结构

- **界面**：Kotlin · Jetpack Compose · Material 3 · Miuix · Haze
- **架构与存储**：MVVM + Repository · Hilt · Coroutines / Flow · Room · DataStore · WorkManager
- **网络与图片**：Retrofit · OkHttp · Moshi · Coil

```text
Mioo_dao/
├── .github/workflows/          # GitHub Actions CI 配置
├── app/
│   ├── schemas/                # Room 数据库导出 Schema
│   └── src/
│       ├── main/java/com/mioo/dao/
│       │   ├── data/           # 接口定义、数据库、Repository 与网络诊断
│       │   ├── di/             # Hilt 依赖注入与数据库迁移
│       │   ├── notification/   # WorkManager 后台任务与订阅通知
│       │   ├── ui/             # 页面、ViewModel、公共组件与主题
│       │   └── utils/          # 版本、更新校验、链接解析与图片处理
│       └── test/java/com/mioo/dao/ # JVM 单元测试
└── docs/                       # 维护、CI 与发布说明文档
```

---

## 构建与测试

环境要求：**JDK 17+**、**Android SDK 34**（`minSdk 26`）。

```bash
git clone https://github.com/XZto502/Mioo_dao.git
cd Mioo_dao

# 运行单元测试与 Lint
./gradlew testDebugUnitTest
./gradlew lintDebug

# 构建安装包（Debug 或独立共存的 Beta 包）
./gradlew assembleDebug
./gradlew assembleBeta
```

预编译安装包可在 [GitHub Releases](https://github.com/XZto502/Mioo_dao/releases) 下载。

---

## 相关文档

- [维护与性能回归说明](docs/architecture.md)
- [CI 检查说明](docs/ci.md)
- [正式版与测试版更新通道](docs/update-channels.md)

---

## 开源协议

本项目基于 [GNU General Public License v3.0 (GPL v3)](LICENSE) 开源。

内置第三方图片资源版权及许可声明见 [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md)。
