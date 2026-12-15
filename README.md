# Xidl Language

[![Build](https://github.com/Congroof/goland-xidl/workflows/Build/badge.svg)](https://github.com/Congroof/goland-xidl/actions/workflows/build.yml)
[![License: Apache 2.0](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](LICENSE)

<!-- Plugin description -->

**Xidl Language** provides full IDE support for `.xidl` interface definition files across JetBrains IDEs (including GoLand and IntelliJ IDEA).

为 GoLand、IntelliJ IDEA 等 JetBrains IDE 提供 `.xidl` 接口描述语言的完整开发支持。

核心能力：

- **编辑与格式化**：语法高亮、默认配色方案、代码折叠、括号/引号匹配，以及与 VSCode 插件风格一致的一键格式化
- **实时检查与一键修复**：在编辑时及时发现语法、类型、注解及引用错误，并提供常用规范提示与快捷修复
- **双向跳转与全局搜索**：支持数据结构、注解、`include` 跨文件跳转与重命名，支持 XIDL 与 Go 实现代码双向跳转，支持全局搜索接口与数据结构
- **智能补全与代码模板**：按当前位置提示常用关键字、注解、注解参数、类型与 HTTP 状态码，内置常用代码片段模板
- **`stage` 工具集成**：IDE 内一键执行校验、代码生成与 OpenAPI 文档预览，控制台报错可直接点击跳转至对应源码行
- **结构大纲与快速预览**：提供文件结构视图、顶部面包屑导航与鼠标悬浮文档预览

<!-- Plugin description end -->

## 功能特性

### 编辑体验

- **语法高亮与配色** — 关键字、类型、注解、字符串与注释完整着色，可在 `Settings → Editor → Color Scheme → Xidl` 自定义
- **代码格式化** — 一键规范缩进、空行与标点空格，与 VSCode 插件保持统一风格
- **折叠与匹配** — 支持代码块与注释区域折叠，自动配对括号与引号（含反引号）
- **文件图标** — 提供适配浅色与深色主题的 `.xidl` 文件图标

### 实时检查与一键修复

- **错误实时提示** — 即时标出未定义类型、重复定义、非法字段默认值、无效注解格式、缺失或循环 `include` 等问题
- **规范检查** — 可在 `Settings → Editor → Inspections → Xidl` 中灵活开关严格模式与未使用定义提示
- **一键修复** — 支持快捷生成缺失数据结构、补充可选标记、修正版本号、补齐长度限制等操作

### 导航、重构与搜索

- **跨文件跳转与重命名** — 支持数据结构、注解引用、`include` 路径的 `Ctrl/Cmd+Click` 跳转、查找用法（Find Usages）与联动重命名
- **XIDL ↔ Go 双向跳转** — 通过行号栏图标或快捷键在 XIDL 声明与对应 Go 实现代码之间互相跳转
- **全局符号搜索** — 使用 `Cmd+Opt+O`（Windows/Linux 为 `Ctrl+Alt+Shift+N`）快速搜索全项目的数据结构、函数、接口名、URL 路径与摘要

### 智能补全与模板

- **上下文补全** — 自动根据所处位置筛选合适的注解与关键字，并补全常用注解参数值、HTTP Content-Type 与状态码
- **代码模板（Live Templates）** — 内置常用 `schema`、枚举、接口、函数与命令片段，支持 Tab 快速填写

### `stage` 工具集成

- **右键 / Tools 菜单一键运行** — 支持校验、代码生成、文案提取及 OpenAPI YAML 实时预览
- **报错直达源码** — 控制台输出的 `.xidl` 报错行号自动转为可点击链接
- **灵活配置** — 可在 `Settings → Tools → Xidl Stage` 指定 `stage` 路径与附加参数（默认自动探测）

### 代码可视化

- **文件大纲（Structure View）** — `Cmd/Alt+7` 快速浏览当前文件的接口、函数与数据结构
- **面包屑导航（Breadcrumbs）** — 编辑器顶部实时展示当前所在接口与参数块
- **悬浮文档** — 鼠标停留在类型引用上即可查看完整定义与注释

## 语法示例

```xidl
schema User {
  @desc "用户 ID"
  id: int64
  @desc "用户名"
  name?: string[1, 64]
}

endpoints {
  @summary "获取用户信息"
  @name "v1_get_user"
  @tags { "user" }
  get /api/v1/users/{id: int64}
    ? {
      verbose?: bool = false
    }
    200 User
  ;
}
```

## 兼容性

| 项目 | 要求 |
|:---|:---|
| IntelliJ 平台 | `2022.3+`（build `223+`，无版本上限） |
| 支持的 IDE | GoLand、IntelliJ IDEA 等所有基于 IntelliJ Platform 的 IDE |
| JDK | 17+ |

## 安装

### 从插件商店安装（推荐）

1. 打开 IDE，进入 `Settings / Preferences → Plugins`
2. 搜索 `Xidl Language`
3. 点击 **Install** 并重启 IDE

### 本地离线安装

1. 在 [Releases](https://github.com/Congroof/goland-xidl/releases) 页面下载最新 `.zip` 安装包
2. 进入 `Settings / Preferences → Plugins → ⚙️ → Install Plugin from Disk...`
3. 选择下载的 `.zip` 文件并重启 IDE

## 开发与构建

```bash
# 启动带插件的 IDE 沙箱
./gradlew runIde

# 运行测试
./gradlew test

# 构建插件安装包（产物位于 build/distributions/）
./gradlew buildPlugin
```

## 许可证

[Apache License 2.0](LICENSE)
