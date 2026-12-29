# Tilo Android

Tilo Android 客户端：以句子为中心的英语学习 App（Kotlin + Jetpack Compose）。

产品与架构见 [docs/PRD.md](docs/PRD.md)。

## 模块

| 模块 | 职责 |
|---|---|
| `app` | 壳工程 + 导航 |
| `core/model` | DTO + 领域模型（纯 Kotlin，KMP-ready） |
| `core/data` | Room / 网络 / 内容包管理 |
| `core/design` | Material3 主题与通用组件 |
| `feature/flow` | 句子流主界面 |
| `feature/wordcard` | 点词弹卡 |
| `feature/readaloud` | 跟读录音 + 评测 |
| `feature/review` | FSRS 复习队列 |

依赖方向：`feature → core`，`core/model` 不依赖 Android。

## 状态

M1 骨架阶段：PRD 已定，工程结构见 PRD §5，功能模块随里程碑逐步落地。
