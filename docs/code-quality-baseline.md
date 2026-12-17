# 代码质量检查基线

## 当前检查命令

前端项目提供以下 npm 命令：

```bash
npm run lint
npm run format:check
npm run lint:files -- src/path/to/file.ts
npm run format:check:files -- src/path/to/file.ts
npm run test:api-contracts
npm run typecheck
npm run build
```

`lint` 使用 ESLint flat config，`format:check` 使用 Prettier 检查前端、测试和运行器代码。`.editorconfig` 继续作为编辑器的基础约定：UTF-8、LF、2 个空格和文件末尾换行。

## 现有存量基线

本阶段只引入检查工具和规则，不对存量业务文件做批量格式化或自动修复。首次全量检查的基线为：

- ESLint：244 个 error、469 个 warning；
- Prettier：646 个文件未完全符合新格式规则；
- TypeScript 类型检查：通过；
- 前端生产构建：通过。

因此，`lint` 和 `format:check` 当前用于暴露问题清单，不代表存量代码已经全部清理完成。后续修改应优先保证涉及文件通过检查，再逐步降低基线数量。

对正在修改的文件，可使用 `lint:files` 和 `format:check:files` 并显式传入路径，避免全仓存量问题阻塞局部验证。

### 2026-12-15 优化进度

- ESLint：0 个 error、258 个 warning；本轮代码优化开始时为 137 个 error、459 个 warning；已移除 64 个确认无运行时入口的旧组件和功能封装，清除了其 51 个 `vue/no-mutating-props` error；模板变量重命名消除 3 个 shadow warning，共享组件 props 缺省契约清除了 11 个默认值 warning；本批补齐 API 用例详情和工作区弹层组件的 131 个 prop 类型契约，并为详情抽屉、接口发送、用例调试和 AI 用例运行增加过期响应隔离；
- Prettier：587 个文件未通过；本轮开始时为 654 个；
- Runner 回归：183 项通过；
- API 契约测试：61 项通过；
- TypeScript 检查和前端生产构建：通过；构建保留依赖注释和大 chunk 警告。

本轮移除项经路由、静态/动态导入、源码、测试和构建脚本检查确认没有运行入口。当前 Figma 工作区、API 用例列表、API 目录搜索、数据库连接管理、缺陷编辑模型和 Web UI 候选映射仍由活动页面使用，已保留。旧 Figma 对齐记录作为历史快照保留，没有重写。

当前没有 ESLint error 或 `vue/require-prop-types` warning。258 个 warning 由 214 个模板属性顺序、42 个属性换行和 2 个单文件多组件提示组成。587 个 Prettier 未通过文件仍是存量格式差异，未执行全仓自动格式化。本轮目标文件仍有存量 Prettier 差异，没有为类型和状态改动触发整文件重排。API 契约测试涵盖保存并发编辑、保存后目录刷新隔离、用例操作锁、用例运行隔离、目录请求隔离、目录刷新工作区隔离、弹窗操作工作区隔离、接口详情工作区隔离、运行环境详情隔离、工具栏运行选项隔离和 AI 用例生成隔离，当前共 61 项通过。

## 临时文件规则

以下本地验证产物不会再出现在 Git 未跟踪列表中：

- `.tmp-figma-*.png`；
- `.tmp-workbench-design-*.png`；
- `JSON.stringify*` 浏览器调试输出；
- `.codex-runner-backup-*/` 本地备份目录。
- 根目录 `output-*.png` 截图和 `*.tmp`、`*.tmp.*` 临时文件；
- `.tmp/` 和 `.tmp-*/` 临时目录。

新建的浏览器验证脚本和结果应放在 `output/` 下，避免把一次性脚本放进 `src/`、`tools/` 或 `tests/`。`.gitignore` 不会取消对已跟踪文件的跟踪；现存已跟踪的 `.tmp` 脚本和截图需要单独审查，确认无引用后再通过后续清理提交移除或迁移。

设计源码、Figma 代码目录和对齐文档不在忽略范围内，是否提交由具体任务决定。

## 后续收敛方式

1. 新改动优先修复对应文件的 ESLint 错误和格式问题。
2. 接口场景、接口请求模块进入第二阶段时，建立更窄的检查范围，先处理 `any`、默认值和 normalize。
3. 不使用全仓库 `prettier --write` 作为一次性清理手段，避免产生与业务无关的大 diff。
