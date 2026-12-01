# Figma 对齐记录：接口场景步骤模块

## 本次范围

- 页面 / 组件：接口场景编辑器步骤列表
- Figma Design：`1195:54135`
- Make 源码：`D:\AutoTest\设计\figma-design-code-2026112003new\src\app\ApiSceneModule.tsx` 的 `StepRow`
- 当前项目文件：`src/widgets/api-scenario-workspace/ApiScenarioFigmaWorkspace.vue`
- 明确不处理：顶部场景标签的 `+`、`...` 以及步骤数据接口和业务规则

## 对照差异与处理

| 项目 | Make / Design 表现 | Vue 修改 | 状态 |
| --- | --- | --- | --- |
| 步骤卡片边界 | 每个顶层步骤由一个圆角边框包住；控制步骤的子步骤属于同一外框 | 将边框移到 `step-group`，控制步骤组统一包住子步骤 | resolved（普通步骤已实测；控制步骤需重新登录后复验） |
| 子步骤背景 | 控制步骤内部使用浅色背景，子步骤不拆成独立卡片 | 子步骤移除独立边框，统一使用 `#fafbff` | resolved（普通步骤已实测；控制步骤需重新登录后复验） |
| 行高与内边距 | Make 步骤行约 44px，子步骤约 40px | 顶层 / 控制行 44px，子步骤 40px | resolved（普通步骤已实测；控制步骤需重新登录后复验） |
| 悬停 | 行内出现浅蓝悬停边界和阴影 | 使用 inset 边界，避免改变卡片尺寸 | resolved（普通步骤已实测；控制步骤需重新登录后复验） |
| 子步骤操作 | 配置与更多操作位于行内右侧 | 保留现有操作逻辑并让操作背景继承所在行 | resolved（普通步骤已实测；控制步骤需重新登录后复验） |
| 控制步骤最大深度 | 控制步骤允许嵌套，最大 3 层；普通步骤不受控制步骤深度限制 | 选择器根据步骤树真实层级禁用第 4 层控制步骤，并在选择事件中二次校验；列表入口的新建循环会继承父步骤层级 | resolved |

## 验证结果

- `git diff --check`：通过（仅有 Git 对换行风格的提示）。
- `npm run typecheck`：通过。
- `npm run build`：通过；构建过程有依赖包的既有 `INVALID_ANNOTATION` 和大 chunk 警告，不影响退出码。
- Figma 截图：已使用 `.tmp-figma-1195-54135.png` 和 Make `StepRow` 源码核对。
- 当前 Vue 普通步骤真实浏览器截图 / computed style：已完成。通过开放 Chrome（viewport `1920×945`、DPR `1`）进入 `产品管理-新增编辑停用删除闭环` 场景，原有 10 个顶层步骤均正常渲染；步骤卡片实测高度 `44px`，外框 `1px solid #e5e6eb`、圆角 `8px`，步骤间距 `4px`。悬停步骤后操作区实测 `opacity: 1`、5 个按钮可见。截图保存在 `output/playwright/scenario-step-module.png`。
- 控制步骤浏览器验证：通过开放 Chrome 在未保存的新场景中按真实流程构造三层「循环 → 循环 → 循环」。第二层抽屉显示“当前层级 2 / 3”，第三层抽屉显示“当前层级 3 / 3”；再次添加子步骤时，循环、条件、仅一次均为 `disabled=true`、透明度 `0.45`，文案为“已达到最大嵌套深度”；脚本仍为可用状态。截图：`output/playwright/scenario-depth-three-after-fix.png`。随后关闭并放弃临时草稿，未点击场景保存。
- 本轮补充验证：开放 Chrome 中构造控制步骤及嵌套子步骤，确认顶层控制行 `44px / #fff`，子步骤 `40px / #fafbff`，嵌套控制行保持逐层缩进；悬停后操作区可见；复制嵌套步骤生成独立 ID；第三层添加入口仍只允许普通步骤。截图：`output/playwright/scenario-step-module-nested-final.png`。临时场景已返回“全部场景”列表。
- `git diff --check`：通过（仅有 Git 对换行风格的提示）。
- 修复后的 `npm run typecheck`：通过。
- 修复后的 `npm run build`：通过；仍有依赖包 `INVALID_ANNOTATION` 和大 chunk 警告，不影响退出码。

## 遗留问题

- 本次范围内未发现新的未验证项；顶部场景标签的 `+`、`...` 按用户要求未改动。
