---
name: "FitLog — Notion 纸感文档风设计规范（无描边轻阴影版）"
description: "Jetpack Compose 设计速查：明确颜色、阴影、圆角、字体与基础组件的选用规则，保证全站页面、弹窗与组件视觉一致、写法收敛。"
---

## 原则

- **视觉冻结**：全站采用 **Notion 纸感无描边轻阴影风**，只使用规范内定义的语义 Token，不临时生造色值、阴影或圆角。
- **层级靠轻阴影，不靠外描边**：浅色模式下，结构化白卡、顶栏浮起控件、数字键盘键帽统一采用 **无外描边 + 语义轻阴影** 表达层级
- **同一层级控件必须视觉一致**：例如顶栏左右圆形按钮同层，禁止一侧有框/有阴影、一侧裸奔。
- **分格卡内不框套框**：白卡内部行间仅使用 `FitLogDivider()`（`1.dp` `colors.border`）；行内动作组胶囊（`stone` / `primarySoft`）不加边框也不加阴影。
- **能用实色就不用透明**：拖手统一用实色 `keyMuted`（通过 `FitLogSheetDragHandle`）；全站唯一半透明背景遮罩 Token 为 `scrim`（`colors.ink.copy(alpha = 0.16f)`），仅用于菜单与浮层出现时的 Z 轴景深隔离。
- **随记无框落纸**：日常随记正文直接落在 `paperBg` 暖纸底上，不画多余白卡或边框；顶栏采用自动保存，不设确认钩按钮；底部抽屉不设关闭图标按钮，单选列表项不画外圈圆环也不整行染底色。

---

## 颜色：何时选择何种

全站严格从 `FitLogTokens.colors` 或 `MaterialTheme.colorScheme` 取色（定义见 `core/ui/theme/Color.kt` 与 `Theme.kt`），禁止在页面或组件中写死十六进制色值或 `Color.White`。

### 1. 页面与容器层级

| Token（Compose 入口） | 浅色 / 暗色 | 何时使用 |
|---|---|---|
| `colors.paperBg` / `colorScheme.background` | `#FBFBF9` / `#1D1C16` | 页面根背景、`Scaffold` 底色、空白页与自由书写纸面、顶栏安静日期文本底面、底部抽屉（`FitLogModalBottomSheet`）底面。 |
| `colors.surface` / `colorScheme.surfaceContainerLowest` | `#FFFFFF` / `#272620` | 动作分格卡、顶栏圆形按钮（返回/更多/排序与排序确认）、弹出菜单（更多/动作切换/共享元素重量）与展开态触发胶囊、浮层内选项卡、输入框、数字键盘数字键。 |
| `colors.surfaceElevated` | `#FFFFFF` / `#32302A` | 深色模式下需在 `keyMuted` / 卡片上拉出明确层级的浮起态滑块与展开触发胶囊（如 `FitLogSegmentedControl` 选中滑块、`ExercisePickerPill` 展开态）。 |
| `colors.dock` / `colorScheme.surfaceContainerLow` | `#F6F5F1` / `#21201A` | 仅用于底部快捷键盘托盘底板。 |
| `colors.stone` / `colorScheme.surfaceContainer` | `#F1F1EF` / `#2E2C26` | 动作行内未选中的组数胶囊、模板页纯文字重量胶囊、弹出菜单与单选抽屉滑动暂选态内嵌胶囊、温和次级按钮（如“休息日”/“继续记录”）。 |
| `colors.keyMuted` / `colorScheme.surfaceContainerHigh` | `#EAE9E4` / `#3B3933` | 键盘次级功能键（`+2.5`、`-2.5`、`AC`、退格）、负重方式分段底座、收起态动作切换胶囊、抽屉拖手。 |

### 2. 品牌强调与选中态

| Token（Compose 入口） | 浅色 / 暗色 | 何时使用 |
|---|---|---|
| `colors.primary` | `#0075DE` / `#3C91FB` | 全站唯一定义的主题主色，用于最高优先级结构锚点：当前编辑行左侧 `3.dp` 竖条、键盘当前选中参数键、键盘右下角完成按钮、抽屉主 CTA、选中圆点、图表描边与虚线目标线。其上文字/图标固定用 `colorScheme.onPrimary`。 |
| `colors.primarySoft` | 由 `primary` 与 `surface` 自动推导（浅 `lerp(surface, primary, 0.09)`、深 `0.20`） | 柔和强调与选中底色：编辑态选中组胶囊、`+N组` 溢出徽标、顶部切换按钮选中态、休息日图标圆底、肌群建议目标区底轨、上升趋势胶囊底。 |
| `colorScheme.onPrimaryContainer` | 由 `primary` 通过 OKLCH 自动推导（满足 ≥4.5:1 对比度） | 专配 `primarySoft` 背景上的文字与图标（如编辑态选中组胶囊、`+N组` 徽标、上升趋势胶囊文字），以及白底/暖石底上的文字动作与图标，**禁止在 `primarySoft` 上直接用 `colors.primary` 文字/图标。** |
| `colors.chartScaleLow` | 由 `primary` 与 `surface` 自动推导（浅 `lerp(surface, primary, 0.20)`、深 `0.24`） | 图表连续色阶起点（`fitLogChartColor(chartScaleLow, primary, t)`），用于肌群有效组数进度条与 8 周负荷波浪柱状图按强度连续着色。 |
| `colors.caution` / `cautionBar` / `cautionSoft` / `onCautionSoft` | 浅 `#A16A35` / `#B87A3D` / `#F7EFE5` / `#8A5622`；暗 `#D49653` / `#D49653` / `#33271A` / `#E8B782` | 独立于 `primary` 的温和警示语义色（柔赭石 Calm Ochre），专用于分析页「趋势下降」「久未刺激 / 组数偏低」「推拉失衡」提醒（含 `FitLogPillTone.Caution`）。 |
| `colors.aiGlowBase` / `aiGlowLow` / `aiGlowMid` / `aiGlowHigh` | 全部由 `colors.primary` 通过 OKLCH 自动推导（`core/ui/theme/AiGlowPalette.kt`，当前 primary 下浅色约 `#FCFDFF` / `#90C2F9` / `#B2D9FF` / `#D5EBFF`，暗色约 `#010204` / `#002449` / `#004181` / `#2B62AE`） | 仅用于 `FitLogIridescentGlow()` 的 AGSL 流动背景（当前为教练诊断卡）；浅色为高明度低彩度的通透同色系淡光，深色为压低亮度与强度的单一色系柔光晕；禁止在业务组件另写流光色值，换 primary 时自动跟随；不得用于正文、图标或按钮。 |

### 3. 文字三阶墨色

| Token（Compose 入口） | 浅色 / 暗色 | 何时使用 |
|---|---|---|
| `colors.ink` / `colorScheme.onSurface` | `#37352F` / `#E7E2D9` | 主标题、动作名称、胶囊重量数字（`60kg`）、日常随记正文、按键数字。 |
| `colors.inkSub` / `colorScheme.onSurfaceVariant` | `#63625E` / `#AFABA3` | 日期标签、次级说明、字段小标（重量/次数/组数）、胶囊次数（`4×8`）、纯文字暖石胶囊（如模板页 `总重量`）、右侧计数（浅色已压深以确保在 `stone` / `keyMuted` 上过 4.5:1 对比度）。 |
| `colors.inkMuted` / `colorScheme.outline` | `#9B9A97` / `#7A776F` | 输入框占位提示、弱化装饰图标。 |

### 4. 线条、阴影与危险态

| Token（Compose 入口） | 浅色 / 暗色 | 何时使用 |
|---|---|---|
| `colors.border` / `colorScheme.outlineVariant` | `#F0EFEA` / `#32302A` | 仅用于白卡内部行间分割线（`FitLogDivider()`）、垂直细分隔线，以及暗色模式下由 `fitLogSurfaceBorder()` 自动叠加的 `1.dp` 兜底描边。 |
| `colorScheme.error` / `errorContainer` / `onErrorContainer` | `#DC2626` / `#FBE4E4` / `#8F1D1D`（暗 `#FF544A` / `#5C1916` / `#FFDAD6`） | 左滑删除从第 1px 起恒定露出 `error` 实色底配 `onError` 白色垃圾桶；亦用于错误提示横幅与危险菜单项（浅色已压深以确保白底文字过 4.5:1 对比度）。 |
| `FitLogTokens.scrim` | 浅 `ink` 16% / 暗 `#000000` 48% | 全站唯一半透明背景压暗遮罩，用于动作切换菜单、共享元素重量菜单、确认弹窗与底部抽屉弹出时的 Z 轴景深隔离。 |

---

## 阴影：六档语义 Token

全站定义于 `core/ui/theme/Shadow.kt`，通过 `Modifier.fitLogShadow(level, shape)` 唯一入口施加。**严禁在业务组件中手写 `Modifier.shadow(...)` 或 `Modifier.dropShadow(...)`。**

| 档位（`FitLogShadow`） | 浅色参数（暖炭灰 `#37352F` / 品牌蓝 `#0075DE`） | 何时使用 |
|---|---|---|
| `FitLogShadow.TactileKey` | `0 1dp 0dp 11%` + `0 1dp 2dp 4%` | 数字键盘白键、未选中参数块、分段器选中白滑块。 |
| `FitLogShadow.Card` | `0 2dp 12dp 5%` + `0 1dp 2dp 3%` | 今日动作列表卡、日志首页每日记录卡、日历月视图卡、动作库与设置分组卡、抽屉内嵌选项白卡（优先用 `FitLogCard`）。 |
| `FitLogShadow.FloatingPill` | `0 2dp 10dp 7%` + `0 1dp 2dp 4%` | 顶栏返回/更多/模板排序与确认圆钮、悬浮筛选条、底部悬浮导航胶囊（优先用 `FitLogFloatingIconButton` / `FitLogFloatingPill`）。 |
| `FitLogShadow.BottomSheet` | `0 -8dp 28dp 8%` | 快捷输入键盘、切换训练部位抽屉、添加动作浮层（向上投影）。 |
| `FitLogShadow.Popover` | `0 8dp 24dp 16%` + `0 2dp 6dp 6%` | 顶栏「更多」下拉菜单、动作切换弹出菜单、共享元素重量菜单、动作行菜单、自定义动作弹窗、底部「撤销」提示条（全站 Z 轴最高）。 |
| `FitLogShadow.PrimaryBlue` | `0 3dp 10dp primary@24%` | 键盘选中「重量」参数键、键盘右下角完成键、抽屉主按钮、悬浮新建按钮。 |

- **0 阴影元素**：日记正文、大标题、卡片内的灰米色胶囊（`stone`）、键盘上的辅助灰键（`keyMuted`）一律保持 0 阴影。

---

## 圆角：何时选择何种

已统一注册在 `FitLogTheme` 的 `MaterialTheme.shapes` 中（见 `core/ui/theme/Theme.kt`），**禁止在各业务文件重复声明 `RoundedCornerShape(16.dp)` 等私有常量**。

| 圆角值 | Compose 写法 | 何时使用 |
|---|---|---|
| `8.dp` | `MaterialTheme.shapes.small` | 数字键盘的密集小键帽（数字键、功能键）、菜单滑过高亮行（`8.dp`–`12.dp`）。 |
| `12.dp` | `MaterialTheme.shapes.medium` | 键盘顶部参数选择卡（重量/次数/组数）、单行输入框、弹窗内次级块、菜单滑过高亮行。 |
| `16.dp` | `MaterialTheme.shapes.large` | 结构化分格主卡片（`FitLogCard`：动作列表卡、抽屉选项组、休息日卡）、顶栏更多菜单、动作切换弹出菜单、共享元素重量菜单。 |
| `24.dp` | `MaterialTheme.shapes.extraLarge` / `BottomSheetDefaults.ExpandedShape` | 底部抽屉与底部快捷键盘托盘（仅顶部 `24.dp` 圆角，底部贴边直角）。 |
| 全圆角 | `CircleShape` | 动作组胶囊、`+N组` 徽标、动作切换触发胶囊、顶栏圆形图标按钮、分段切换按钮、底部抽屉主按钮与完成按钮、底部撤销提示条。 |

嵌套容器遵循 `内圆角 = 外圆角 - 内边距`（最小不低于 `8.dp`）。

---

## 字体：何时选择何种

全站唯一字体为 **Google Sans Flex**（由 `core/ui/theme/Type.kt` 注入 Material 3 `Typography`）。页面直接调用 `MaterialTheme.typography.*`，**禁止新建自定义 Typography 类，禁止在组件中手写 `.copy(fontSize = xx.sp)`**。

### 1. 字轴与字重约束

- **标题系**（`display*`、`headline*` 含 `*Emphasized`）：保留 `wdth = 90`、`ROND = 80`、`opsz = fontSize` 品牌标题声调。
- **正文与标签系**（`title*`、`body*`、`label*`）：保持默认轴 `wdth = 100`、`ROND = 0`。
- **四档核心字重**：`Normal (400)`、`Medium (500)`、`SemiBold (600)`、`Bold (700)`（仅 `headlineLargeEmphasized` 保留 `750`）。

### 2. 场景对照表

| 场景 | 选用的 Typography 角色 | 字重与数字规则 |
|---|---|---|
| 功能页大标题（如引导/空态页） | `headlineLargeEmphasized` | 默认 `750`，标题轴。 |
| 今日训练主题标题（如“胸肌与三头”） | `headlineMedium`（28sp） | `Bold (700)`，标题轴。 |
| 抽屉/弹层标题、次级区块标题 | `titleMediumEmphasized` / `titleMedium` | `SemiBold (600)` / `Medium (500)`。 |
| 数字键盘按键数字 | `titleLarge`（20sp） | `Medium (500)` + `.tabular`。 |
| 动作名称、抽屉选项名 | `bodyLarge` | 未选中 `Medium (500)`，编辑态/选中态 `SemiBold (600)`。 |
| 日常随记正文、长说明 | `bodyLarge` / `bodyMedium` | `Normal (400)`，**禁止开启 `.tabular`**（保持自然字距）。 |
| 主按钮、次级按钮、菜单项 | `labelLarge` / `titleSmall` | `SemiBold (600)`（主操作）或 `Medium (500)`（次操作）。 |
| 动作组胶囊、日期标签、选项计数 | `labelMedium.tabular` | 胶囊内重量 `SemiBold (600)` + `ink`，次数 `Normal (400)` + `inkSub`；开启 `.tabular` 防数字跳动。 |
| `+N组` 溢出徽标、字段小标 | `labelSmall.tabular` | `Medium (500)` / `SemiBold (600)`；纯数字/计数开启 `.tabular`。 |

---

## 布局、交互与浮层规范

- **间距网格**：移动端基准宽 `390.dp`，宽屏居中上限 `640.dp`；基础间距阶梯为 `4 / 6 / 12 / 16 / 20 / 24.dp`，页面左右边距 `16.dp`；快捷键盘托盘贴底全宽对齐，水平内边距 `14.dp`，顶部 `14.dp`、底部 `20.dp`。
- **顶栏与底部常驻导航（自动保存）**：
  - 三个一级标签页（`日记` / `分析` / `设置`）共用悬浮在 `NavDisplay` 之上的常驻底部导航胶囊（`FitLogBottomDock`，浅色柔影 + 暗色 `fitLogSurfaceBorder()`），切页时 Dock 静止不动，仅内容区淡入淡出。
  - 今日页左侧为返回圆钮紧邻直接落在纸面上的安静日期文本，右侧保留单个 `more_horiz` 圆钮，展开 3 项菜单（「更改训练部位」「查看 Markdown 源码」「删除今日记录」），展开时对应圆钮浮出 `scrim` 之上并带浅蓝激活描边。
  - 二级模板管理页顶栏采用次级标题配右侧 `swap_vert` 排序圆钮；进入排序态后确认圆钮保持纯白柔影底（不加彩色背景，仅图标切为 `onPrimaryContainer` 的 `check`）；列表行左侧 6 点拖拽把手默认隐藏，开启排序时带错峰滑入动画。
- **空训练状态与休息日状态（无动作）**：两者统一采用 `FitLogCard`（顶部浅蓝圆底图标 + 标题与副标，底部 `FitLogDivider()` 分隔等宽双操作行，无卡内实心蓝大按钮），下方直接衔接无框日常随记纸面。
- **左滑删除与撤销条**：左滑删除从第 1px 起恒定露出 `colorScheme.error` 实色底配 `onError` 白色垃圾桶渐进绘制动效；底部撤销提示条（`DeletionUndoSnackbar`）采用 `CircleShape` + `FitLogShadow.Popover` + `fitLogSurfaceBorder()` + `colors.surface`。
- **动作切换弹出菜单（方案 3）**：点击键盘左上角纯文字动作胶囊（无箭头图标）时，全屏压暗 `scrim`，仅让纯白菜单（`16.dp` 圆角）与纯白触发胶囊（带浅蓝激活描边）以 `4.dp` 间距共同浮出遮罩之上。菜单内仅列动作名，已选定项无底色、加粗 `ink` 字配右侧 `onPrimaryContainer` 对勾（禁止整行染蓝），仅滑动暂选时显示内嵌 `stone` 胶囊。
- **共享元素重量菜单**：点击模板行内重量胶囊（`总重量` / `单边重量` / `自重`）时，原胶囊隐去，纯白菜单（`16.dp` 圆角）从原胶囊位置原地变形展开，并按当前选中项自动对齐第 1/2/3 行的纵向位置与展开原点，支持按住滑动松手即选。
- **Bottom Sheet（底部抽屉）**：统一使用暖纸底（`colors.paperBg`）承载纯白柔影卡（`FitLogCard`），**不设右上角关闭图标按钮**（通过点击遮罩或手势下滑关闭）；单选列表项统一无外圈圆环、无行底色，仅用沉稳炭黑或深蓝文字配右侧 `onPrimaryContainer` 对勾指示选中；新建/添加类抽屉采用「顶部单输入框白卡 + 实时推荐列表 + 底部全圆角主按钮」；自定义入口与抽屉操作优先使用纯图标表达。
- **确认弹窗（极简分格居中弹窗）**：统一使用 `FitLogDialog` / `FitLogConfirmDialog`，纯白容器（`colors.surface`、`16.dp` 圆角、`FitLogShadow.Popover`）配 `scrim` 浅遮罩；关闭平台默认弹窗宽（`usePlatformDefaultWidth = false`），按宿主窗口宽自适应计算宽度（双侧保留 `40.dp` 边距，紧凑屏钳制在 `248.dp`–`296.dp`，`600.dp+` 宽屏上限 `320.dp`，极窄分屏兜底 `windowWidth - 32.dp`）；标题（`titleMediumEmphasized` + `colors.ink`）与正文（`bodyMedium` + `colors.inkSub`）居中排版，底部用 `FitLogDivider()` 分隔操作区，不使用药丸按钮。2 项操作采用等宽横向两分格（中间 `1.dp` 竖向 `colors.border` 分隔）；3 项及以上采用全宽纵向分格（行间 `FitLogDivider()`）。操作字色按 `FitLogDialogActionTone` 语义区分：常规 `colors.ink`、弱化取消 `colors.inkSub`、强调 `colorScheme.onPrimaryContainer`（SemiBold）、危险 `colorScheme.error`（SemiBold）。
- **触控微交互与动效三档规范**：按键与胶囊按下时产生 `0.95` 缩放反馈；全站过渡与进出场动画统一收敛至 `core/ui/theme/FitLogMotion.kt`（T1 跨页共享元素 `0.88f / StiffnessMediumLow` 弹簧与 `24–30ms` 次级错峰；T2 页内切换、滑块、容器伸缩与页面推入采用无回弹中速弹簧及 `300ms` 进 / `240ms` 出 `FastOutSlowInEasing`；T3 微菜单、遮罩与轻量状态反馈采用 `180ms` 进 / `140ms` 出零回弹曲线；系统关闭动画时自动降级为极短淡入淡出）。

---

## 基础组件白名单与 Compose 写法约束（AI 必读）

新增或修改任何 Compose UI 时，必须优先复用 `core/ui/components/` 下的公共原语，禁止重复造轮子：

| 组件 | 路径 | 用途 |
|---|---|---|
| `FitLogCard` / `FitLogCardActionRow` | `core/ui/components/FitLogSurface.kt` | 所有结构化白卡（动作表、抽屉分组框、休息日卡；空白页不使用白卡）及其底部操作行。 |
| `FitLogFloatingPill` | `core/ui/components/FitLogSurface.kt` | 悬浮筛选条等承载复合内容的悬浮白胶囊（纯图标按钮与顶栏日期文本禁用）。 |
| `FitLogFloatingIconButton` | `core/ui/components/FitLogSurface.kt` | 顶栏返回/更多/模板排序与确认等带轻阴影的圆形图标按钮（保留 M3 48dp 热区与 40dp 视觉；底部抽屉不使用关闭圆钮）。 |
| `FitLogDivider` | `core/ui/components/FitLogSurface.kt` | 白卡内部 `1.dp` 行间分割线。 |
| `FitLogModalBottomSheet` | `core/ui/components/FitLogBottomSheet.kt` | 所有底部抽屉（统一 `paperBg` 暖纸底、拖手、`scrim` 遮罩，无关闭按钮）。 |
| `FitLogSheetHeader` | `core/ui/components/FitLogBottomSheet.kt` | 抽屉顶栏（标题 + 可选纯图标动作槽，不放关闭按钮）。 |
| `FitLogDialog` / `FitLogConfirmDialog` | `core/ui/components/FitLogConfirmDialog.kt` | 全站居中极简分格弹窗（支持双操作横向分格与多操作纵向分格，统一 4 档语义字色）。 |
| `FitLogTextField` / `FitLogSearchField` / `FitLogInputHelperRow` | `core/ui/components/FitLogTextField.kt` | 单行白卡输入框（恒定 48dp、过滤控制字符）、带清除与失焦的搜索框，以及表单计数/内联报错辅助行。 |
| `SwipeToDeleteRow` / `DeletionUndoSnackbar` | `core/ui/components/SwipeToDeleteRow.kt`、`DeletionUndoBar.kt` | 统一左滑删除手势壳（支持 `enabled` 开关，排序态可禁用）与底部删除撤销提示条。 |
| `FitLogPopoverHost` / `FitLogPopoverAnchor` | `core/ui/components/FitLogPopoverHost.kt`、`FitLogPopoverMenu.kt` | 全屏遮罩弹出菜单与按住滑动选择交互。 |
| `FitLogErrorBanner` | `core/ui/components/FitLogErrorBanner.kt` | 错误提示横幅与操作按钮。 |
| `FitLogLoadingIndicator` / `FitLogLoadingPage` | `core/ui/components/FitLogLoading.kt` | 延迟显现的加载指示器与整页加载态。 |

### 防代码冗杂的 4 条硬规则

1. **禁止手写容器样板**：需要白卡就用 `FitLogCard`，需要复合悬浮胶囊就用 `FitLogFloatingPill`，需要带阴影的圆形图标按钮就用 `FitLogFloatingIconButton`，需要阴影就用 `Modifier.fitLogShadow(FitLogShadow.*, shape)`，禁止在业务组件写 `BorderStroke(1.dp, ...)` 或 `Modifier.shadow(...)`。
2. **禁止为装饰硬套 `Box(matchParentSize)`**：左侧选中指示条、细边等纯视觉装饰一律用 `Modifier.drawBehind` / `Modifier.drawWithContent` 绘制，减少布局层级与二次测量。
3. **交互壳与排版分离（Slot API）**：手势（如左滑删除）、容器（卡片/抽屉）、业务内容拆成独立 Composable 通过 `content: @Composable () -> Unit` 组合；纯数据聚合与文案格式化抽离到独立文件，不与布局混写。
4. **交互尺寸顺从 M3 默认，视觉风格遵循 FitLog Token**：图标尺寸、48dp 点击热区、按钮高度尽量保留 Android / M3 1.5.0 官方默认（禁止在业务页面随意写 `LocalMinimumInteractiveComponentSize provides 0.dp`）；纯图标按钮一律用 `IconButton` / `FilledIconButton` / `FitLogFloatingIconButton`，禁止用 `Surface + Box + Icon` 手搓按钮；常规按钮用 `Button(shapes = ButtonDefaults.shapes())` / `ToggleButton`；自定义动画统一使用 `FitLogMotion`（定义见 `core/ui/theme/FitLogMotion.kt`），禁止在业务页面手写零散 `tween(...)` / `spring(...)`。
