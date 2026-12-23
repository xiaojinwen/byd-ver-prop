# 千里眼属性伪装（LSPosed）

LSPosed 模块：在目标 App 进程内 Hook `android.os.SystemProperties.get`，按车机控制器型号返回伪装后的：

- `apps.setting.product.outswver`
- `apps.setting.product.inswver`

不修改系统属性本身，只影响被勾选作用域的 App 的 Java 层读取结果。

## 默认作用域

- `com.byd.clientstatuscollectionservice`

可在 LSPosed 管理器中自行增减作用域。

## 控制器映射

| 控制器 | outswver | inswver |
|---|---|---|
| 13 | 13.1.22.2605271.1 | Di3.0_USER_SIGN_SM336_202605270121_Q2700 |
| 15 | 15.1.22.2605271.1 | Di3.0_USER_SIGN_SM312_202605270811_Q2700 |
| 18 | 18.1.2.2604230.1 | Di3.0_1for2_USER_SIGN_S2423_202604230013_Q2700 |
| 21 | 21.1.2.2601220.1 | Di4.0_1for2_USER_SIGN_SD426_202601221624_Q0311 |

识别顺序：`outswver` 前缀 → `inswver` 前缀 → `ro.vehicle.type` → `persist.qlyprop.ctrl` → 默认 13。

## 兼容

- `SystemProperties.get(String)` / `get(String, String)`
- `Settings.System` / `Settings.Global` / `Settings.Secure` 的 `getString`

## 构建

```sh
export JAVA_HOME=/usr/lib/jvm/java-21-openjdk-arm64
export ANDROID_HOME=/root/workspace/sdk/android-sdk
export GRADLE_USER_HOME=/root/workspace/gradle-home
gradle :app:assembleRelease -Pandroid.aapt2FromMavenOverride=/root/workspace/tools/aapt2bin/aapt2
```

## 配套 Magisk 模块

`magisk-module/` 为全伪装 Magisk 模块（v1.5，恢复 v1.3 的 outswver + inswver 双属性伪装）源码，可打包为 zip 后刷入，用于解决 native/getprop 读取场景。与 LSPosed 模块二选一或按需配合，不要同时写同一属性造成冲突。

## 开源协议

本项目采用 **MITNC-1.0（MIT Non-Commercial License 1.0）**：在 MIT 协议基础上限制为仅限非商业用途，商业使用需另行获得授权。详见 [LICENSE](LICENSE)。

Copyright (c) 2026 xiaojw
