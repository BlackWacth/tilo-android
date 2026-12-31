# Tilo Android

Tilo Android 客户端：以句子为中心的英语学习 App（Kotlin + Jetpack Compose + Material3，必须登录，本地缓存优先）。

- **总规划（需求 + 设计 + 进度）**：[docs/PLAN.md](docs/PLAN.md)
- 阶段详细计划（含 TODO list）：[M0](docs/stages/M0.md) · [M1](docs/stages/M1.md) · [M2](docs/stages/M2.md) · [M3](docs/stages/M3.md) · [M4](docs/stages/M4.md) · [M5](docs/stages/M5.md)
- 构建说明（原生工具链）：[docs/BUILD.md](docs/BUILD.md)
- 服务端变更需求登记：[docs/SERVER_CHANGES.md](docs/SERVER_CHANGES.md)
- 项目指南与规则：[AGENT.md](AGENT.md)

## 模块

| 模块 | 职责 |
|---|---|
| `app` | 壳工程 + 导航 + 登录守卫 |
| `core/model` | DTO + 领域模型 + 算法（纯 Kotlin） |
| `core/data` | Room / Ktor / 内容缓存与全量导入 / 音频 / ASR / TTS / 同步 |
| `core/design` | Material3 主题与通用组件 |
| `feature/auth` | 登录/注册 |
| `feature/flow` | 句子流主界面 |
| `feature/wordcard` | 点词弹卡 |
| `feature/readaloud` | 跟读录音 + 评测 |
| `feature/review` | FSRS 复习队列 |
| `feature/profile` | 我的/设置/数据与模型管理/关于 |

## 状态

- 项目版本：`0.3.0`（见 [VERSION](VERSION)）
- 阶段：**M0 ✅ 完成（7/7）**：原生 Android 工具链 + 10 模块 Gradle 骨架 + build-logic 约定插件 + VERSION 接入；构建链已升级到 AGP 9.5.3 / Gradle 9.9.4 / compileSdk 37.2，支持 JDK 17–25；M1 待开始；进度见 [docs/PLAN.md](docs/PLAN.md) §0
