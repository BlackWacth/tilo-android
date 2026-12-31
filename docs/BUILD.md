# 构建说明（Tilo Android · 原生工具链，不用 Docker）

> M0 产出文档（M0-T7）。工具链 2026-12-30 部署，2026-12-31 随 0.3.0 升级到 **Gradle 9.9.4 + AGP 9.5.3 + compileSdk 37.2**，支持 **JDK 17–25**；以下命令均已实测可用。

## 1. 工具链位置与版本（已部署，无需重复安装）

全部位于 `/vol1/1000/works/tools/android/`（属主 Hunter，**不需要 sudo**；不占用 `/` 根分区）：

| 组件 | 版本 | 路径 |
|---|---|---|
| JDK（Eclipse Temurin，默认） | 21.0.13.1+2 LTS | `/vol1/1000/works/tools/android/jdk-21/` |
| JDK（可选，用于验证 Java 25） | 25.0.5.1+2 LTS | `/vol1/1000/works/tools/android/jdk-25/` |
| Android cmdline-tools | 12.0（`sdkmanager`） | `sdk/cmdline-tools/latest/` |
| Android platform-tools（adb/fastboot） | 37.0.3 | `sdk/platform-tools/` |
| Android SDK Platform | `platforms;android-37.2`（保留 36 / 37.0） | `sdk/platforms/android-37.2/` |
| Android SDK Build-Tools（aapt2 等） | 37.0.0（保留 36.1.0） | `sdk/build-tools/37.0.0/` |
| Gradle | 9.9.4 | `gradle-9.9.4/` |
| Gradle 缓存 / wrapper 分发 | — | `gradle-home/`（`GRADLE_USER_HOME`） |

环境入口：`/vol1/1000/works/tools/android/env.sh`，导出 `ANDROID_TOOLCHAIN_HOME`、`JAVA_HOME`（默认 jdk-21）、`ANDROID_HOME`、`ANDROID_SDK_ROOT`、`GRADLE_USER_HOME` 以及 JDK/Gradle/platform-tools/cmdline-tools 的 `PATH`。

> 已在 `~/.zshrc`、`~/.bashrc`、`~/.profile` 末尾自动 source `env.sh`：新 shell 直接可用 `java` / `gradle` / `adb` / `sdkmanager`。非交互脚本仍建议显式 `source scripts/android-env.sh`。

## 2. 快速开始

```bash
cd /vol1/1000/works/workspace/tilo/tilo-android
source scripts/android-env.sh          # 内部 source /vol1/1000/works/tools/android/env.sh（JDK 21）
scripts/android-build.sh assembleDebug # → ./gradlew :app:assembleDebug
scripts/android-build.sh test          # → ./gradlew test
scripts/android-build.sh lint          # → ./gradlew lint
scripts/android-build.sh clean

# 用 Java 25 构建（可选）：脚本默认把 JAVA_HOME 指到 jdk-21，直接调 ./gradlew 前覆盖即可
source /vol1/1000/works/tools/android/env.sh
export JAVA_HOME=/vol1/1000/works/tools/android/jdk-25
export PATH="$JAVA_HOME/bin:$PATH"
./gradlew :app:assembleDebug
```

验证工具链是否就绪：

```bash
source /vol1/1000/works/tools/android/env.sh
java -version                 # openjdk 21.0.13.1（或 jdk-25 → 25.0.5.1）
gradle --version              # Gradle 9.9.4
sdkmanager --list_installed   # platform-tools 37.0.3 / platforms;android-37.2 / build-tools;37.0.0 等
/vol1/1000/works/tools/android/sdk/build-tools/37.0.0/aapt2 version
```

## 3. 版本与兼容约束（0.3.0，已实测）

- 工具链：**Gradle 9.9.4 + AGP 9.5.3 + Kotlin 2.5.0（AGP 9 内置 Kotlin）+ JDK 21 默认（JDK 25 亦验证通过）**；AGP 9.5 最低 Gradle 9.6.0，最高支持 API 37。
- 当前锁定版本（`gradle/libs.versions.toml`）：AGP `9.5.3`、Kotlin `2.5.0`、Compose BOM `2026.12.00`、material3 `1.5.0`、activity-compose `1.13.1`、core-ktx `1.20.0`、lifecycle `2.11.1`、Hilt `2.61`、hilt-navigation-compose `1.4.0`、Ktor `3.6.3`、kotlinx-serialization-json `1.13.0`、coroutines `1.11.0`、Room `2.8.5`、DataStore `1.3.0`、media3 `1.11.2`、JUnit `4.13.2`、kotlin-test `2.5.0`、Robolectric `4.18.1`。
- `compileSdk = 37` 且 **`compileSdkMinor = 2`**（即 platform `android-37.2`）——最新 AndroidX（core-ktx 1.20 等）要求 compileSdk ≥37.1/37.2；`targetSdk = 37`、`minSdk = 26`、`buildToolsVersion = "37.0.0"`、Java/Kotlin 字节码目标 17。
- **AGP 9 内置 Kotlin**：Android 模块**不要**再 apply `org.jetbrains.kotlin.android`（该插件与 AGP 9 新 DSL 不兼容）。AGP 9.5 默认 KGP 较旧，根 `build.gradle.kts` 的 `buildscript` 已强制 `org.jetbrains.kotlin:kotlin-gradle-plugin:2.5.0`，与 Compose 编译器插件 `2.5.0` 对齐；纯 Kotlin 模块（`:core:model`）仍用 `org.jetbrains.kotlin.jvm:2.5.0`。
- **AGP 9 新 DSL**：`BaseExtension` 已删除；约定插件改用 `ApplicationExtension` / `LibraryExtension`。`LibraryExtension.defaultConfig` 没有 `targetSdk`。`compileSdk` 用属性 + `compileSdkMinor`（也可 `compileSdk { version = release(37) }`）。
- **约定插件**（`build-logic`）：`tilo.android.app`、`tilo.android.library`、`tilo.pure.kotlin`，以及按需开启 Compose 的 `tilo.compose`（当前 `app`、`core:design` 已 apply；Compose 编译器要求 runtime 在 classpath，不能给所有模块统一开启）。
- **Java 兼容**：JDK 17–25 均可运行构建。旧工具链 Gradle 8.14.9 在 Java 25 下会报 `Gradle 8.14.9 cannot compile Kotlin DSL scripts on Java 25`；升级到 Gradle 9.9.4 后已解决（JDK 25 实测 `BUILD SUCCESSFUL`）。最低 JDK 17（AGP 9.5 要求）。
- `gradle.properties`：`org.gradle.jvmargs=-Xmx2g -Dfile.encoding=UTF-8`、parallel/caching/configuration-cache 开启（机器 4 核 15G）。
- Gradle Wrapper：`distributionUrl=https\://services.gradle.org/distributions/gradle-9.9.4-bin.zip`（分发缓存到 `GRADLE_USER_HOME`，不占 `/`；直连慢时可用 `https://repo.huaweicloud.com/gradle/gradle-9.9.4-bin.zip` 手动放到 wrapper dists 目录）。
- Maven 仓库：`settings.gradle.kts`、`build-logic/settings.gradle.kts`、根 `buildscript` 均把阿里云镜像放在 google()/mavenCentral() 之前（直连 dl.google.com 实测 0.3–7MB/s 波动）。

## 4. 缓存与磁盘

| 项 | 位置 | 说明 |
|---|---|---|
| Gradle 依赖/分发缓存 | `/vol1/1000/works/tools/android/gradle-home/` | `GRADLE_USER_HOME`，随依赖增长（约 2G+） |
| Android SDK | `/vol1/1000/works/tools/android/sdk/` | 含 platform 36/37.0/37.2、build-tools 36.1.0/37.0.0，约 0.7G |
| JDK | `.../jdk-21/`（347M）+ `.../jdk-25/`（约 330M，可选） | 默认 PATH 用 jdk-21 |
| 项目构建产物 | 仓库内 `app/build/`（在 /vol1） | APK: `app/build/outputs/apk/debug/app-debug.apk` |
| 根分区 `/` | 不写入 | `/` 已用 22G / 可用 38G；/vol1 可用 ~252G |

## 5. 复现部署（如需重建工具链）

```bash
mkdir -p /vol1/1000/works/tools/android/{sdk,gradle-home,dl}
cd /vol1/1000/works/tools/android
# JDK 21（清华 Adoptium 镜像较快）
curl -fL -o dl/jdk21.tar.gz 'https://mirrors.tuna.tsinghua.edu.cn/Adoptium/21/jdk/x64/linux/OpenJDK21U-jdk_x64_linux_hotspot_21.0.13.1_2.tar.gz'
tar -xzf dl/jdk21.tar.gz -C dl && mv dl/jdk-21.0.13.1+2 jdk-21
# cmdline-tools
curl -fL -o dl/cmdline-tools.zip 'https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip'
unzip -q dl/cmdline-tools.zip -d dl && mkdir -p sdk/cmdline-tools && mv dl/cmdline-tools sdk/cmdline-tools/latest
# Gradle 9.9.4（Huawei 镜像较快）
curl -fL -o dl/gradle-9.9.4-bin.zip 'https://repo.huaweicloud.com/gradle/gradle-9.9.4-bin.zip'
unzip -q dl/gradle-9.9.4-bin.zip -d .
# env.sh（见第 1 节；PATH 指向 gradle-9.9.4/bin）后安装 SDK 包
source env.sh
yes | sdkmanager --licenses
sdkmanager --install "platform-tools" "platforms;android-37.2" "build-tools;37.0.0"
```
（若 `sdkmanager` 下载慢：可用 `https://mirrors.cloud.tencent.com/AndroidSDK/platform-37.2_r02.zip` 手动下载解压到 `sdk/platforms/android-37.2`，并放好 `package.xml`（从 `android-37.0/package.xml` 复制改 `path`/`api-level`/`extension-level`/`display-name`），否则 AGP 会重复自动安装到 `android-37.2-2`。下载超时残留 `sdk/.temp`、半成品目录可删后重跑。）

## 6. 联调

- 现网 Base URL：`https://tilo.sowhat.vip/api/v1`（健康检查 `/healthz`）。
- 不启本地 18080 容器（server 已云端部署）。
- 联调账号：新注册 `android_dev01` 专用账号，避免旧测试数据干扰同步断言。

## 7. 排错

| 现象 | 处理 |
|---|---|
| `Gradle ... cannot compile Kotlin DSL scripts on Java 25` | 旧 Gradle 8.14.9 不支持 Java 25；0.3.0 已升级 Gradle 9.9.4（支持 JDK 17–25）。仍报错说明 wrapper 仍指旧版本，检查 `gradle/wrapper/gradle-wrapper.properties` 与 `./gradlew --version` |
| `java: command not found` / `gradle` 找不到 | 先 `source scripts/android-env.sh`（或 `/vol1/1000/works/tools/android/env.sh`） |
| 需要 JDK 25 构建但 `scripts/android-build.sh` 默认 JDK21 | 脚本会 source env.sh 把 JAVA_HOME 设为 jdk-21；用 Java 25 时先 `source env.sh` 再手工 `export JAVA_HOME=/vol1/1000/works/tools/android/jdk-25; export PATH=$JAVA_HOME/bin:$PATH` 后直接 `./gradlew ...` |
| `The 'org.jetbrains.kotlin.android' plugin is no longer required` | AGP 9 内置 Kotlin；从模块/根 build 与 version catalog 中移除该插件（已在 0.3.0 完成） |
| AndroidX 报 `requires compileSdk 37.1+` | `compileSdk = 37` 同时设置 `compileSdkMinor = 2`（platform android-37.2），并安装 `platforms;android-37.2` |
| AGP 自动下载 platform 卡住/重复装到 `android-37.2-2` | 手动解压 platform 时必须带 `package.xml`；否则删掉多余的 `android-37.2-2` 并让 sdkmanager 装完 |
| 依赖下载慢/超时 | 阿里云 Maven 镜像已在 settings 里优先；Gradle 分发包用 Huawei 镜像；Android 平台包用腾讯 AndroidSDK 镜像 |
| `sdkmanager` 卡住 | 确认 `JAVA_HOME` 已设置；`sdkmanager --list_installed` 检查；删 `sdk/.temp` 和半成品包重装 |
| 构建产物巨大 | `scripts/android-build.sh clean`；确认缓存都在 `/vol1`，`df -h /` 不应增长 |

## 8. 验证记录

### 8.0 空工程冒烟（2026-12-30，历史）

- 空工程 `/vol1/1000/works/tools/android/smoke`（Java 空 App，JDK 21 + AGP 8.13.2 + Gradle 8.14.9 + compileSdk 36 + build-tools 36.1.0）`:app:assembleDebug`：`BUILD SUCCESSFUL in 1m 3s`，APK 6,601 bytes，sha256 `37cb6cbd…ec510`。

### 8.1 仓库工程构建记录（M0 完成，2026-12-31，v0.2.0，AGP 8.13.2/Gradle 8.14.9）

- `scripts/android-build.sh assembleDebug` → `BUILD SUCCESSFUL`（首次全量约 2m 4s；增量 4.5s）
- APK 11,090,367 bytes，sha256 `f95194e56194e4368109de7e5ec1ef36b836dcb5ec5d444188416bff149b85e1`，versionName `0.2.0` / versionCode `200`
- `test`：`:core:model:test` 1 tests / 0 failures；`lint`：`BUILD SUCCESSFUL in 52s`

### 8.2 构建链升级记录（2026-12-31，v0.3.0，AGP 9.5.3/Gradle 9.9.4）——支持 Java 25

- 升级内容：Gradle `8.14.9 → 9.9.4`；AGP `8.13.2 → 9.5.3`；compileSdk `36 → 37.2`（`compileSdkMinor=2`）；targetSdk `36 → 37`；build-tools `36.1.0 → 37.0.0`；迁移 AGP 9 新 DSL 与内置 Kotlin（移除 `org.jetbrains.kotlin.android`，根 buildscript 强制 KGP 2.5.0）；AndroidX 升至 2026 最新（Compose BOM 2026.12.00 等）。
- **JDK 21 构建**：`scripts/android-build.sh assembleDebug` → `BUILD SUCCESSFUL in 42s`（187 tasks，配置缓存重算）；`test` → `BUILD SUCCESSFUL in 4s`；`lint` → `BUILD SUCCESSFUL in 57s`（无警告）。
- **JDK 25 构建**：`JAVA_HOME=/vol1/1000/works/tools/android/jdk-25 ./gradlew :app:assembleDebug` → `BUILD SUCCESSFUL in 1m 8s`；触摸构建脚本后 `./gradlew help --no-configuration-cache` 亦 `BUILD SUCCESSFUL`（Kotlin DSL 在 Java 25 下编译通过）。
- **最终 APK（v0.3.0）**：`app/build/outputs/apk/debug/app-debug.apk`，13,065,058 bytes，sha256 `24f9ebd57c96f6385236e788fcf12dc53019719e1e70f788de98cecd19f72d46`
  - badging：`package name='vip.sowhat.tilo' versionCode='300' versionName='0.3.0'`，compileSdk 37 / targetSdk 37 / minSdk 26
- 说明：APK 未提交（`build/` 已 gitignore）；`aapt2` 在 `sdk/build-tools/37.0.0/aapt2`（不在 PATH）。
