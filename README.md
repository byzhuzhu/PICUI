# PICUI

PICUI 图床（[picui.cn](https://picui.cn)）的官方客户端源码仓库，包含 **Android APP** 与 **Windows 桌面端**两套工程。

- 包体（APK / 安装程序）统一发布在 [Releases](../../releases) 页面，仓库内只放源码。
- 两端共用同一套站点接口：`https://picui.cn/app-api/`。

## 目录结构

```
android/          Android 客户端（Kotlin + Jetpack Compose）
  app/src/main/   源码与资源
desktop/          Windows 桌面端（Kotlin + Compose Desktop）
  src/main/       源码
  packaging/      NSIS 安装脚本与图标素材
```

## 下载安装

| 平台 | 文件 | 说明 |
|---|---|---|
| Android | `picui-<版本>-release.apk` | 直接安装，需允许「安装未知来源应用」 |
| Windows | `PICUI-Setup-<版本>.exe` | NSIS 安装包，支持当前用户免管理员安装 |

历史版本都在 [Releases](../../releases) 里，按 tag 区分：

- `android-v1.9.1` — Android 侧对应版本
- `desktop-v0.6.9` — 桌面端对应版本

## 功能概览

**Android**

- 相册/文件上传、拖拽排序、批量上传与队列重试
- 图库管理：分页浏览、多选、删除、复制链接（原图 / 缩略图 / Markdown / BBCode）
- 账号体系：密码登录、浏览器快捷登录（`picui://auth?code=...` 深链回跳）、token 自动续期
- 相册分组、上传策略选择、存储容量与流量展示
- 应用内更新：下载 APK 并拉起系统安装器

**Windows 桌面端**

- 与网页端一致的图库浏览与上传体验，系统托盘常驻
- 截图/文件快速上传、上传后自动复制链接
- 浏览器授权登录（免手输密码）、登录态本地持久化
- NSIS 安装包，支持当前用户安装、开机自启、卸载

## 构建

两套工程都需要 **JDK 17**。

**Android**

```bash
cd android
# 需要本地 gradle 8.7+（仓库未附带 wrapper 脚本）
gradle assembleRelease
# 产物：app/build/outputs/apk/release/
```

签名配置放在 `keystore.properties`（已 gitignore，参考 `android/keystore.properties.example`）：

```properties
storeFile=picui-release.jks
storePassword=******
keyAlias=******
keyPassword=******
```

没有该文件时构建会退回 debug 签名。

**Windows 桌面端**

```bash
cd desktop
gradle createDistributable     # 生成可运行目录 build/compose/binaries/main/app
# 再用 packaging/nsis/installer.nsi 打包：
makensis packaging/nsis/installer.nsi
```

`installer.nsi` 必须是 **UTF-8 带 BOM**，否则 makensis 会报 `Bad text encoding`。

## 说明

- 本仓库不包含服务端代码、签名证书与任何密钥。`*.jks`、`keystore.properties`、`local.properties` 均已在 `.gitignore` 中排除。
- 客户端仅调用 picui.cn 的公开接口，不含第三方统计与广告 SDK。
