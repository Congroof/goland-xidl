<!-- Keep a Changelog guide -> https://keepachangelog.com -->

# Xidl Language Changelog

## [Unreleased]

## [3.0.0] - 2026-12-15

### Added

- 实时语义检查与一键修复：在编写阶段即可发现常见语法、类型、注解与引用问题，并提供快捷修复建议
- 代码双向跳转与全局搜索：支持在 XIDL 定义与 Go 实现代码之间快速互跳，支持全局搜索数据结构、接口路径与摘要
- 上下文智能补全与代码模板：按当前语境提示注解、注解参数值、HTTP 状态码与常用类型，内置常用代码片段模板
- `stage` 命令集成：支持在 IDE 中一键校验与生成代码、实时预览 OpenAPI 文档，并支持点击控制台报错直接定位源码

### Changed

- 全面优化代码格式化规则，与 VSCode 插件保持一致的排版风格
- 更新浅色与深色主题适配的 `.xidl` 文件图标

### Fixed

- 完善 XIDL 词法与语法支持，修复跨文件跳转、重命名、代码折叠、面包屑与悬浮文档等问题

## [2.0.1] - 2026-04-23

### Changed

- 增加图标，代码格式化

## [2.0.0] - 2026-04-23

### Added

- 首个公开版本（`2.0.0`），提供对 `.xidl` 文件的基础语言支持
- 词法与语法解析、语法高亮与默认配色方案
- 代码补全、实时错误提示、代码折叠、括号与引号匹配
- 注释支持、代码格式化、跨文件引用跳转与查找用法

[Unreleased]: https://github.com/Congroof/goland-xidl/compare/v3.0.0...HEAD
[3.0.0]: https://github.com/Congroof/goland-xidl/compare/v2.0.1...v3.0.0
[2.0.1]: https://github.com/Congroof/goland-xidl/compare/v2.0.0...v2.0.1
[2.0.0]: https://github.com/Congroof/goland-xidl/commits/v2.0.0
