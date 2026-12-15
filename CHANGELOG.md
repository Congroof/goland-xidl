<!-- Keep a Changelog guide -> https://keepachangelog.com -->

# Xidl Language Changelog

## [Unreleased]

### Added

- **Stage 实时语义检查、Inspection 与一键 Quick Fix**：覆盖必填字段默认值与类型匹配、`map` 嵌套/参数限制、响应头 `!!` 类型约束、枚举合法性、`@table`/`@column`（`ORM(TORM/XDB)`、`PK`、`INDEX` 列校验）、`@prefix_server`、`@middleware_replace_map`、`@timeout`、`@template`、`def`、`version "2.0"`、`cmd root`、`interceptors`、`include` 缺失与循环检测、重复 `func`/路由/`@name`，并内置 `XidlStrictMode` 与 `XidlUnusedSchema` 检查项及 8 项一键修复
- **XIDL ↔ Go 全链路双向导航与全局符号搜索**：支持 `@name`、`func`/`xapi`、`schema`、`middleware`、`cmd`、`interceptors` 到多目标 Go 文件的 Gutter 图标跳转；在 GoLand 中自动激活 Go → XIDL 反向跳转及 `// @x-hookable` → `js_extension_4_<snake>_autogen.go`；新增 `@middlewares`、`@middleware_replace_map`、`@tags`、`tag_ref`、`@template` 跨文件引用与联动 Rename；支持 `Cmd+Opt+O` 全局搜索所有 XIDL 符号与接口路由/摘要
- **上下文感知智能补全与标准 Live Templates**：按 schema 头 / 字段 / endpoints / operation / cmd / func / def 上下文筛选注解并附说明；新增 `@format`、`@etype`、`@server`、`@timeout`、`@level`、`@template`、`@column`、`@table`（含 `INDEX(col)` 字段补全）、`@x`、`version`、HTTP Content-Type 与状态码补全；提供 14 个标准 IntelliJ Live Templates（`xschema`/`xtable`/`xget`/`xpost`/`xcmd` 等）
- **`stage` CLI 工具链集成**：提供 `Settings → Tools → Xidl Stage` 配置页、一键运行 `stage check/gen/genmodule/gensingle/gendao/gensdk/gencomm/i18n extract`、`stage play` 实时 OpenAPI YAML 预览与控制台 `.xidl:line:col` 报错超链接跳转

### Changed

- **格式化器与 VSCode (`xidl-lsp`) 逐字节对齐**：接入 `XidlDocumentFormattingService` 与 `XidlSourceFormatter`，保持 `. body` 请求体 1 空格、单行注解块、单行紧贴路径参数、空行折叠及自动拆行规则与 VSCode 插件完全一致

### Fixed

- 完整同步 `stage` 词法与语法（支持反引号多行字符串、科学计数法、负数字面量、全部内建注解、完整类型与 HTTP 响应头文法）
- 修复引用解析、Rename、折叠、面包屑、悬浮文档、引号/括号匹配及 IntelliJ `2022.3+` 兼容性问题

## [2.0.1] - 2026-04-23

### Changed

- 增加图标，代码格式化

## [2.0.0] - 2026-04-23

### Added

- 首个公开版本（`2.0.0`），提供对 `.xidl` 文件的基础语言支持
- 词法与语法解析（Grammar-Kit + JFlex）
- 语法高亮（关键字、类型、注解、字符串、注释等）
- 默认配色方案 `Xidl Default`
- 代码补全（关键字、函数名、模板片段）
- 语义标注（实时错误与警告提示）
- 代码折叠（`schema` / `endpoint` / `{}` 块）
- 括号 / 引号自动匹配
- 行注释、块注释支持（`//`、`/* */`）
- 代码格式化（缩进、空格、`{}` 换行、`;` 后换行）
- 跨文件引用与查找用法（`Find Usages`）
- 类型引用解析与 Schema 名称导航

