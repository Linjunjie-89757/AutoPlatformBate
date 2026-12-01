# 仅一次步骤抽屉对齐记录

- Design：Figma `1202:1081`（文件 `jSUUPxC4PVD9Kp2FUydfox`）
- Make 源码：`设计/figma-design-code-2026112003new/src/app/ApiSceneModule.tsx`
- 当前实现：`src/features/api-case-create-edit/ScenarioLoopStepDrawer.vue`、`src/widgets/api-scenario-workspace/ApiScenarioFigmaWorkspace.vue`
- 范围：仅一次步骤新建、编辑入口及抽屉默认态；循环、条件、自定义请求不在本次视觉范围内。

## 差异与处理

| 项目 | Make/Design 目标 | 修改结果 | 状态 |
| --- | --- | --- | --- |
| 顶部标题与图标 | 盾牌图标；新建仅一次；整个场景只执行一次 | 按 `ONCE_ONLY_CONTROLLER` 切换标题、图标、颜色和副标题 | verified |
| 规则卡片 | 仅一次执行说明，不显示循环方式 | 仅一次状态隐藏循环方式，显示规则说明卡 | verified |
| 名称与子步骤 | 步骤名称必填；子步骤空态和添加按钮 | 保留原有受控表单与子步骤区域 | verified |
| 保存字段 | 仅保存步骤名称和 children，不写入循环字段 | 仅一次分支绕过循环校验和循环字段归一化 | verified |
| 新增/编辑入口 | 顶层、子步骤选择和已有步骤配置均打开仅一次抽屉 | 三条入口统一到受控抽屉 | verified |

## 验证

- `npm run typecheck`：通过。
- `npm run build`：通过；构建仅有依赖注释和 chunk size 的既有警告。
- `git diff --check`：通过。
- 调试浏览器 `http://localhost:4173/automation/api/scenarios?workspace=account-open`：实际打开“新建场景 81”，进入“添加步骤 > 仅一次”，确认标题、规则卡、子步骤空态和底部按钮存在。
- 浏览器实测：抽屉宽 `720px`；名称卡 `680×92px`；规则卡 `680×113.5px`；子步骤卡 `680×260px`；视口 `1920×945`、DPR `1`。

## 未验证

- 尚未在真实已保存场景中重新打开已有仅一次步骤并执行后端保存/回读；本次只验证新建抽屉和前端类型、构建。
