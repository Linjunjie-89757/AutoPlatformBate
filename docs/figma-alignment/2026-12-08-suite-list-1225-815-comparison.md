# 套件编排列表：只读差异核对

- 任务：用户要求先报告差异，本次未修改业务源码或套件数据。
- Design：jSUUPxC4PVD9Kp2FUydfox / 1225:815，原图 1644×578。
- Make：设计/figma最新代码20261204/src/app/ApiSceneModule.tsx；SHA256 259d49f37bcd1cbd51b300f9efc3045a274e5de80d7f36809d6920a51ac71b54。
- Vue：src/widgets/api-execution-workspace/ApiExecutionSuiteFigmaWorkspace.vue。
- Git 基线：6b05b82；目标文件存在此前未提交修改，保持原状。
- 本地页面：http://localhost:4173/automation/api/execution-suites?workspace=account-open。
- 浏览器：CDP 9222，1920×1080，DPR 1；列表实测宽 1644px。当前套件 27 项，均为场景。
- 范围：有内容的编排列表。上方信息区、工具栏、右侧运行配置和空态不属于本次节点。

## 已确认的差异

| 元素 | Design / Make | 当前 Vue | 证据范围 |
| --- | --- | --- | --- |
| 行高 | Design 50px | 44px | Design 原图、Vue bounding box |
| 行间距 | 6px | 5.25px | 原图、源码及实测 |
| 列表边距 | 上下8px，左右12px | 上下7px，左右10.5px | 原图、源码及实测 |
| 卡片圆角 | Design SVG 半径14px，Make 主题 rounded-xl=14px | 11px | SVG路径、主题、实测 |
| 行内横向间距 / 左右内边距 | 8px / 12px | 7px / 10.5px | Make源码、Design位置、实测 |
| 序号占位宽度 | 20px | 17.5px | Make源码、实测 |
| 类型标签 | Design约32×19px，圆角4px | 30.5×18.5px，圆角3.5px | Design原图、Vue实测 |
| 请求方法标签宽度 | 56px | CSS 49px | Design原图、Make MethodTag、Vue源码；当前浏览器套件无接口行，未实测该变体 |
| 中文字体 / 场景说明字体 | Design中文字形与当前截图存在差异；Make说明为普通文本 | 列表继承系统字体链，场景说明与路径共用等宽字体 | 截图、Vue computedStyle、Make源码；无说明文本的当前行不能实测字形 |
| 行悬浮图标 | Make握柄 opacity .3→.6；移除图标默认危险色，按钮hover透明度 .8 | 握柄固定#c9cdd4；移除图标默认灰色，hover才红色，opacity保持1 | Make源码、Vue默认/悬浮实测；Make在线悬浮未验 |

## 数据与业务差异（不计为纯样式问题）

- Design场景右侧展示步骤数/说明；当前27项场景右侧为空。Vue映射优先使用候选资源，否则仅取编排项description，不能直接把Design示例数字写入。需要结合真实接口字段单独判断。
- Vue首项上移、末项下移为禁用；Make按钮保持外观，处理函数遇到边界直接返回。建议保留当前防误操作的禁用语义，是否调整外观待用户决定。
- 当前27项导致滚动条出现，Design仅5个示例且无滚动条；由内容数量引起，不据此判断固定宽度错误。
- 两边握柄都没有真正的拖拽事件绑定，不能把抓手图标视为拖拽排序已实现。

## 已核对一致

- 列表底色#fafbfe、卡片白色、边框#e5e6eb、类型标签颜色、标题13px/500。
- 操作按钮24×24px、图标13px；默认隐藏、行悬浮显示的基本机制一致。

## 证据与限制

- output/playwright/suite-list-design-1225-815.png
- output/playwright/suite-list-row-design.svg
- output/playwright/suite-list-local-default.png
- output/playwright/suite-list-local-hover.png
- output/playwright/suite-list-audit.json：默认、行悬浮、移除按钮悬浮的computed style和bounding box。
- Design与Vue原图已人工查看；两边业务数据不同，未做同文案像素级叠加验收。
- 在线Make页面显示登录入口，缓存预览Unauthorized，未完成Make真实预览逐项交互验证。
- 未点击上移、下移、移除，避免改变真实套件数据；排序/移除业务结果不属于本次已验证范围。
- 这是差异报告，不是对齐完成声明。等待用户选择修复范围。
