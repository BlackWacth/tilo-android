# 服务端变更 / 新增功能需求登记

本文件用于登记：当 `tilo-android` 需要 `tilo-server` 调整或新增功能时，在此按**固定格式**写清楚，供服务端排期、实现与验收。
规则来源：`AGENT.md`「硬性规则」。

**本文件是 android 侧唯一状态真相**（服务器侧台账在 `tilo-server/docs/ANDROID_TASKS.md`，只读不写）。
**交接流程**：写完一条 SC 并提交推送后，立刻用 `message_agent` 通知 `tilo-server`（消息只带 SC 编号 + 一句话 + 指针，不复述正文）；
server 收到后登记到它自己的台账并 triage。需要用户裁决的由 server 标「待裁决」、通知用户一次并暂停；
不需要裁决的直接开发，上线后由 server 通知 android。android 收到「已上线」通知后更新本文件状态为 ✅（回填日期/服务端版本/commit），
然后做客户端开发或联调，联调完成后在该条 SC 里写清联调日期与结果。

## 格式（每条请求独立一节，按以下 5 段填写）

- **当前 android 项目版本**：`VERSION` 文件当前值（如 `0.1.0`）
- **日期**：`YYYY-MM-DD`
- **调整/新增原因**：为什么需要改服务端（客户端当前遇到什么限制）
- **期望达到什么效果**：具体接口/字段/行为期望
- **效果举例**：一个可验证的请求/响应或使用场景示例

## 状态标记

- 🔵 待服务端确认（已登记、已通知 server，等 server triage）
- 🟡 已确认，待实现（server 已在 `ANDROID_TASKS.md` 登记并进入开发）
- ⏸ 待用户裁决（server 通知：该条需要用户裁决，已通知用户一次，等答复；android 不催办、不依赖）
- ✅ 已上线（回填上线日期 / 服务端版本或 commit；android 联调完成后在同一条补联调日期与结果）
- ❌ 不采纳（写原因）

---

## SC-001 公开版内容版本接口（免 JWT） — 🔵 待服务端确认

- **当前 android 项目版本**：0.1.0
- **日期**：2026-12-30
- **调整/新增原因**：客户端已改为「必须登录」，但登录前/登录页无法获知服务端内容包是否已更新；后续若要在登录前提示"有新内容可更新"或做首次安装后的离线包引导，需要一个不需要 access token 的版本摘要接口。`GET /api/v1/content/version` 目前要求 JWT（GET 也校验 token），未登录调用返回 401 `10004`。
- **期望达到什么效果**：新增公开版本查询入口（二选一即可）：
  1. 新增无前缀路由 `GET /content/version`（与 `/content/db`、`/content/audio-pron.zip` 同风格，公开、无 JWT）；或
  2. 将 `GET /api/v1/content/version` 设为免鉴权（保留 `GET /api/v1/content/manifest` 需 JWT）。
  响应结构与现有接口一致：`{"ok":true,"data":{"version":"...","generated_at":"...","audio":{"files":N,"bytes":N},"packs":[...]}}`；现有需 JWT 的接口保持兼容。
- **效果举例**：
  ```bash
  curl -s https://tilo.sowhat.vip/content/version
  # → {"ok":true,"data":{"version":"2c215e0f4047","generated_at":"2026-12-30T02:54:19Z","audio":{"files":14596,"bytes":126122090},"packs":[{"path":"audio-pron.zip","sha256":"dc3e4f7b…","bytes":128314512}]}}
  ```
  客户端登录页/引导页拿到 `version` 后可直接提示"服务端内容版本 xxxx 可下载/更新"，无需先持有 token。
