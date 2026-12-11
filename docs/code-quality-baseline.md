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

## 临时文件规则

以下本地验证产物不会再出现在 Git 未跟踪列表中：

- `.tmp-figma-*.png`；
- `.tmp-workbench-design-*.png`；
- `JSON.stringify*` 浏览器调试输出；
- `.codex-runner-backup-*/` 本地备份目录。

设计源码、Figma 代码目录和对齐文档不在忽略范围内，是否提交由具体任务决定。

## 后续收敛方式

1. 新改动优先修复对应文件的 ESLint 错误和格式问题。
2. 接口场景、接口请求模块进入第二阶段时，建立更窄的检查范围，先处理 `any`、默认值和 normalize。
3. 不使用全仓库 `prettier --write` 作为一次性清理手段，避免产生与业务无关的大 diff。
