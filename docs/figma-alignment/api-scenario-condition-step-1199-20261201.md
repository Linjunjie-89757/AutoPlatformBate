# 条件步骤抽屉 Figma 对齐记录

## 本次范围

- Figma 节点：`1199:1045`、`1199:2196`、`1200:1047`
- Make 源码：`设计/figma-design-code-2026112003new/src/app/ApiSceneModule.tsx`
- Vue 文件：`src/features/api-case-create-edit/ScenarioConditionStepDrawer.vue`、`src/widgets/api-scenario-workspace/ApiScenarioFigmaWorkspace.vue`
- 不处理：后端条件模型扩展；当前模型仍只有 `children` 成立分支。

## 已修改

- 条件抽屉保留步骤名称、表达式/脚本切换、单条比较提示、成立分支和未保存关闭确认。
- 子步骤列表补齐 Make 中的拖拽排序、启停、配置、更多操作、复制、置顶/置底和删除。
- 达到第三层时显示限制提示，仍允许普通请求、脚本、等待和资源引用。
- 子步骤编辑保存后按父条件步骤索引写回草稿；复制使用 JSON 深拷贝，避免 Vue 响应式代理触发 `DataCloneError`。
- 补核脚本模式节点 `1200:1047` 后，将脚本条件编辑框从 180px 调整到 Figma 的约 195px；条件卡片内边距与可视宽度按 Figma 20px 对齐，并补齐抽屉头部/页脚和空态按钮尺寸。

## 验证

- `npm run typecheck`：通过。
- `npm run build`：通过，生成 `dist/index.html`。
- `git diff --check`：通过（仅有既有换行提示）。
- Playwright 本地浏览器：已验证条件抽屉空态、脚本必填校验、添加脚本子步骤、配置子步骤、复制子步骤和更多菜单。
- 截图：`output/playwright/condition-current.png`、`output/playwright/condition-with-child.png`。
- Figma 脚本态 `1200:1047` 与当前 Vue 同视口状态已复核目标尺寸：头部 75px、页脚 61px、脚本输入区 637×194px、空态添加按钮 92×26px；抽屉卡片可视宽度 679px。截图：`output/playwright/condition-current-script-updated.png`。

## 未验收

- 尚未在同一 viewport 下生成 Design、Make 预览和 Vue 的叠加差异图；未覆盖的交互状态仍不宣称完全对齐。
- 当前调试浏览器会话使用本地路由 mock，未向后端保存测试场景。
