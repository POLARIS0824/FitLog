# FitLog 架构与产品决策记录

本文档记录 FitLog 重构分支的已确认决策与核心逻辑。所有路径均以项目根目录为基准。

## 已确认决策

### 1. 部位选择抽屉取消背景实时预览

`FocusPickerSheet` 采用方案 B。用户在抽屉内切换训练部位时，Today 主页背景保持原状，不构造临时预览草稿。抽屉内每个模板选项行在右侧展示该模板的动作数量，底部主按钮展示导入总数。用户点击确认按钮后，系统再更新 Today 草稿或弹出覆写确认弹窗。

涉及文件包括 `app/src/main/java/com/example/fitlog/feature/today/TodayScreen.kt` 和 `app/src/main/java/com/example/fitlog/feature/today/components/FocusPickerSheet.kt`。

### 2. 重要操作必须有确认弹窗（已落地统一组件）

删除模板、删除自定义动作、合并重复动作、删除当日记录、替换当日已有动作以及有动作时切换休息日等危险或覆写操作，必须经过确认弹窗拦截。全站统一使用 `core/ui/components/FitLogConfirmDialog.kt` 中的 `FitLogDialog` / `FitLogConfirmDialog`（极简分格居中样式，关闭平台默认宽并按宿主窗口自适应计算宽度；2 项操作横向等宽两分格，3 项及以上纵向全宽分格；4 档语义字色 `DEFAULT` / `MUTED` / `PRIMARY` / `DESTRUCTIVE`）。

当前已接入的 6 处确认弹窗如下。

- `TodayOverlay.ConfirmReplaceExercises`：位于 `TodayScreen.kt`，三选项纵向分格（「覆盖并导入新动作」/「仅更换部位名称」/「取消」）。
- `TodayOverlay.ConfirmSwitchToRestDay`：位于 `TodayScreen.kt`，横向两分格（「取消」/「清空并切换」）。
- `TodayOverlay.ConfirmDeleteTodayRecord`：位于 `TodayScreen.kt`（由 `TodayTopBar` 更多菜单「删除今日记录」触发），横向两分格，确认后仅清空 FitLog 受管内容（`focus`、`exercises`、`note`）并保留外部 Obsidian 内容与 frontmatter；仅当清空后整个文件已完全为空时才物理删除 `.md` 文件。
- `TemplateEditOverlay.ConfirmDeleteTemplate`：位于 `TemplateEditScreen.kt`，标题展示具体模板名（如「删除「胸肌与三头」？」），二次确认后删除模板。
- `TemplateListOverlay.ConfirmDeleteExercise`：位于 `TemplateListScreen.kt`，用于删除未被引用的自定义动作。
- `TemplateListOverlay.ConfirmMergeExercise`：位于 `TemplateListScreen.kt`，用于合并重复动作前的二次确认。

### 3. 限制模板与动作的自定义自由度

在当前 `.fitlog/templates.json` 与 `.fitlog/exercises.json` 架构下，系统执行固定硬约束，避免超长名称撑爆 `DocumentTitle`、单行选项与快捷键盘，同时避免非法字符破坏 YAML frontmatter 与 Markdown 列表语法。

已敲定的约束常量与规则如下。

- 模板名称最大长度：`16` 字符。单行输入，折叠连续空白，禁止控制字符与 YAML 特殊字符（`#`、`:`、`[`、`]`、`{`、`}`、`,`、`"`、`'`、`\`），禁止命中 `TrainingFocusPreset.REST` 的名称与全部预设的 `legacyTags`，禁止与现有模板重名。
- 动作名称最大长度：`24` 字符。单行输入，折叠连续空白，禁止控制字符与 Markdown 粗体定界符（`*`、换行符）。
- 模板总数上限：`20` 个，且至少保留 `1` 个模板，不允许把 `templates.json` 删空。
- 单模板动作数上限：`30` 个。
- 校验反馈：输入抽屉在校验失败时保持打开，在输入框下方左侧内联展示 `bodySmall` + `colorScheme.error` 错误，不丢失用户已输入的文字；输入框仅用 `inputTransformation` 拦截换行与控制字符，不在字数超限时静默吞字，距上限 4 字以内或超限时在输入框下方右侧用 `labelSmall.tabular` 显示当前字数与上限（正常 `colors.inkMuted`，超限 `colorScheme.error`）。
- 抽屉与弹窗状态机：`TemplateListOverlay` 与 `TemplateEditOverlay` 统一收口为密封状态，携带各自的 `isSubmitting` 与 `error` 字段，并在 `TemplateEditOverlay` 增加 `ConfirmDeleteTemplate(exerciseCount)` 变体，确保关闭抽屉自动清错、提交中防连点、删除必经确认态。

### 4. 重命名模板采用旧名入别名与 UI 优先展示

重命名模板仅更新当前 Vault 的 `.fitlog/templates.json`，不跨 Vault 同步，也不改写任何历史或当日 `.md` 文件。重命名时系统自动将旧名称沉淀到 `TrainingTemplate.aliases`，模板新建与重命名查重同时覆盖 `name` 与 `aliases`。日志编辑页与列表页通过 `name` 加 `aliases` 归并匹配模板，UI 标题优先展示匹配到的 `activeTemplate.name`（未匹配时回退文件原始 tag）。所有日志读写均以当前打开的真实文件名 `DiaryDate` 为唯一依据，不做跨午夜自动切日期。

### 5. 历史 Vault 别名与重复项治理

系统采用「稳定 ID + 别名表 + 历史 Markdown 只读不强改」方案处理多种写法（例如「哑铃平板卧推」与「平板哑铃卧推」）。

- 模型对称：为 `TrainingTemplate` 增加 `aliases: List<String>`，与 `ExerciseDefinition.aliases` 保持一致。
- 统一归一化：引入名称归一化器处理首尾空白、连续空白、大小写与全半角括号差异，用于解析、查重与模板匹配。
- 扫描归并闭环：后续在管理页提供扫描 Vault 未归类动作名与标签名的能力，支持一键绑定为现有项的别名或合并重复项，不改写历史 `.md` 原文。

### 6. 动作默认负重模式保持全局生效

在模板编辑页修改某个动作的默认负重模式（总重、单边、自重）时，维持直接更新 `exercises.json` 的全局 `defaultBasis`，跨所有模板生效，不引入按模板单独覆盖的复杂度。UI 侧补充简短提示说明该设置全局生效。

### 7. 模板与动作管理演进（已落地）

- 顶栏与入口统一正名为「模板与动作」。
- 新建训练部位抽屉（`AddTemplateSheet`）与 `AddTemplateExerciseSheet` 共用常驻内置浏览模式，支持关键词搜索与点击一键导入并跳转编辑页。
- 动作库页面（`ExerciseLibrarySection`）去掉与顶部分段器重复的大标题与常驻扫描白卡：顶栏右侧并排收纳「历史未归类」圆钮（带待处理蓝色数字角标）与 `+` 新建动作圆钮；搜索框下方提供始终纯白的弹出筛选胶囊（按范围 / 按肌群 / 按模板筛选，复用 `FitLogPopoverHost` 的 `BelowStart` 锚点与内部滚动）和右侧计数；列表采用 `52.dp` 紧凑单行，左为动作名，右为肌群胶囊（无预设肌群的自定义动作显示 `自定义` 胶囊），不再在列表展示负重方式。
- `ExerciseDetailSheet` 重构为极简三卡结构（卡 1 显示名称与短文案默认负重 `总重 / 单边 / 自重`、卡 2 别名胶囊与无框行内添加、卡 3 合并入口与删除），点按别名即可切换主显示名，并保护预设动作的原始预设名不可删除。
- `UnmatchedVaultInboxSheet` 从原巨型文件独立拆分，主列表点按条目切入抽屉子页（带 `FitLogSearchField` 搜目标绑定别名 + 底部新建入口），点新建时经 `FitLogConfirmDialog` 二次确认。扫描结果由进程级 `VaultUnmatchedCache` 缓存，进页静默首扫点亮角标，日记保存或删除时自动失效。
- 多页抽屉统一使用 `FitLogMultiPageModalBottomSheet`：保持单个 `ModalBottomSheet` 与顶部拖手常驻，内部通过 `AnimatedContent` + `SizeTransform` 完成水平滑入滑出与高度平滑伸缩，子页左上角统一采用白色柔影 `FitLogBackButton`。

### 8. 新建模板后直接跳转编辑页

在模板列表页新建模板成功后，`TemplateListViewModel` 通过单次导航事件 `Channel` 发射跳转信号，`TemplateListRoute` 直接导航进入该模板的 `TemplateEdit` 页面，引导用户立即配置动作。

### 9. 统一单行白卡输入框与全站失焦、防闪烁规范（已落地）

- 将原先散落在 `feature/template` 的 `SheetInputCard`、`SheetInputHelperRow` 与控制字符过滤器提拔至 `core/ui/components/FitLogTextField.kt`，提供 `FitLogTextField`（单行白卡、恒定 `48.dp` 高度防清除按钮撑高、过滤换行与控制字符）、`FitLogInlineTextField`、`FitLogSearchField`（内置搜索图标、非空清除按钮与搜索键失焦）及 `FitLogInputHelperRow`（字数计数与内联报错）。多行自由书写随记（`NoteArea`）保持独立，不强行合并。
- 提供共享 `Modifier.clearFocusOnOutsideTap()` 并统一挂载到 `FitLogPageScaffold` 与 `FitLogSheetLayout`，同时覆盖普通页面与独立窗口的 BottomSheet。
- 业务可用态与短时 `isSubmitting` 解耦：视觉灰态与 `alpha` 只反映业务不可用（如预设动作不可删、输入为空），短时本地写盘的 `isSubmitting` 仅在点击回调内拦截防连点，消除按钮与文本闪白。

### 10. 模板动作删除统一为左滑删除 + 底部撤销条（已落地）

`TemplateEditScreen` 的模板动作移除交互已统一为与 `TodayScreen` 一致的左滑删除配底部「撤销」提示条。`DeletionUndoBar.kt` 与 `SwipeToDeleteRow.kt` 已提拔至 `core/ui/components/` 供跨 feature 复用，`SwipeToDeleteRow` 支持 `enabled` 开关（排序态禁用左滑），`TemplateEditViewModel` 补齐待撤销删除与按原位恢复逻辑。

### 11. 空训练状态卡统一采用 `FitLogCard`（已落地）

`EmptyWorkoutCard` 改为与 `RestDayCard` 同款的 `FitLogCard`（顶部浅蓝圆底图标 + 标题副标，底部 `FitLogDivider` 分隔等宽双操作行，去除卡内大实心蓝按钮），并同步更新 `DESIGN.md`。

### 12. 分析页数据基础设施与统计口径

分析页（训练概览、动作库、动作历史详情）不引入 Room 与 KSP，避免与 Markdown + `exercises.json` 真相源产生双重状态同步债务。底层采用 `core/index/` 增量文件解析索引（按 `(canonicalPath, lastModified, sizeBytes)` 校验并序列化快照到 `context.cacheDir`）+ `core/analysis/` 纯 Kotlin 聚合引擎 + `core/vault/AnalysisPreferencesStore.kt`（DataStore 存每周目标天数）。索引层只缓存未绑定 `catalog` 的原始解析记录（`ParsedDiaryRecord`），修改别名、合并动作或改肌群时仅在内存按最新 `catalog` 重新归并，不重读硬盘。

已敲定的统计口径如下。

- 容量折算：`LB` 乘 `0.45359237` 转 `KG`；`PER_SIDE` 算总容量时乘 2（展示单组重量保持单边）；`BODYWEIGHT` 与 `ASSISTED` 按 0 计入吨位；`ADDED` 只计入额外负重部分。
- 部位归类与有效组数：按动作的 `primaryMuscle` 统计，不按训练模板统计；`secondaryMuscles` 默认不计入（按 0 算），保证整数直观与预设/自定义口径一致；本周有效组数归并为 `BACK`（背）、`CHEST`（胸）、`LEGS + GLUTES`（臀腿）、`SHOULDERS`（肩）、`BICEPS + TRICEPS`（手臂）、`CORE`（核心）、`CARDIO`（有氧），未设 `primaryMuscle` 的自定义或未归类动作归入「其他（未分类）」且不忽略；推拉均衡按大肌群比值计算（推为 `CHEST + SHOULDERS + TRICEPS`，拉为 `BACK + BICEPS`）。
- 周与月视图关系：顶栏切换统计月份；周模块（本周节奏与本周部位有效组数）不额外增加切周按钮，查看当前月时固定展示当前自然周，切回历史月份时自动定位展示该月最后一周。
- PR 判定与 1RM：按 4 条可比轴隔离计算，即 `TOTAL`、`PER_SIDE`、`BODYWEIGHT_PROGRESSION`（合并 `BODYWEIGHT` 视作 `0kg` 与 `ADDED` 视作 `+Xkg`，让纯自重到额外负重连续进阶）与 `ASSISTED`（辅助重量越轻越强）；按日期升序逐日比较，同日先取最强组；每条轴首次记录仅作基线，不计入「新破 PR」；预估 1RM（Epley 公式）仅对 `TOTAL` 与 `PER_SIDE` 生效。

## 项目关键逻辑现状

### 1. 存储模型与 Vault 隔离

每个 Vault 是一个独立目录，互不共享元数据。

- 每日训练记录：存放在 `<vault>/YYYY-MM-DD.md`，使用 YAML frontmatter 记录 `tags`（首位为训练部位），正文使用 `<!-- fitlog:workout:start -->` 与 `<!-- fitlog:workout:end -->` 标记受管训练区块，区块外的笔记与标题原样保留。废弃的心情栏（`mood`）已彻底移除。
- 动作目录：存放在 `<vault>/.fitlog/exercises.json`，由 `ExerciseCatalogStore` 读写并按规范化 Vault 路径做内存缓存。
- 训练模板：存放在 `<vault>/.fitlog/templates.json`，由 `TrainingTemplateStore` 读写并按规范化 Vault 路径做内存缓存。
- 并发写盘：所有写入经 `VaultWriteCoordinator.write(vault)` 按 Vault 串行化，采用原子替换写盘，避免并发写坏文件。

### 2. Markdown 解析与回写原则

解析器位于 `DiaryMarkdownParser.kt`，格式化器位于 `DiaryMarkdownFormatter.kt`。

- 解析器扩展与口径（选项 1A）：支持 `➕`/`＋` 组合分段、段间负重继承、裸单组次链（如 `22.5kg 8➕7➕8➕8`）、`N×r1/r2/r3` 混合写法、`弯杆+5kg` 杆重加片、尾注括号（如 `（力竭）`）与 `kg(?)` 容错、`* ` 列表随记，以及非训练加粗行自动跳过。未显式标注前缀的哑铃/单边动作自动继承动作库 `defaultBasis == PER_SIDE`；显式书写 `总重`/`双边` 前缀时强制记录 `explicitTotal = true` 并保持 `TOTAL`。
- 最小侵入回写：当 `DiaryDraft.sourceMarkdown` 存在时，回写仅修补 frontmatter、受管训练区块与受管随记行（含不连续缩进续行随记槽位），不重排用户手写的其他 Markdown 内容。
- 动作名保留：解析器通过 `canonicalName` 与 `aliases`（忽略大小写）把文本行映射到 `ExerciseId`，同时在 `ExerciseEntry.sourceName` 中保留原文写法，避免未经用户操作就改写历史文本。
- 未识别动作降级：若历史 `.md` 中的动作名未命中 `exercises.json`，解析器会生成临时的 `ExerciseId("parsed_${name.hashCode()}")`，不会自动写入 `exercises.json`。
- 外部变更同步：`TodayRoute` 在 `ON_RESUME` 时调用 `refreshFromDiskIfChanged()`；草稿同步协调器（`TodayDraftSyncCoordinator`）通过单调递增 `draftVersion` 与写锁保护消除竞态与外部冲突误覆写。

### 3. Today 页输入会话与状态流转

Today 页由 `TodayScreen.kt`、`TodayUiState.kt` 与 `TodayViewModel.kt` 驱动。

- 单一状态流：`TodayViewModel` 暴露 `StateFlow<TodayUiState>`，页面操作经 `TodayAction` 派发，单次导航事件经 `navEvents`（`Channel`）派发。
- 首帧防闪烁：`loadVault` 集齐 `catalog`、`templates` 与今日 `draft` 后，一次性将 `isLoading` 置为 `false`，加载期间展示 `FitLogLoadingPage`。
- 输入源互斥：系统输入法（编辑随记）与 `QuickKeyboard`（编辑动作组次）互斥，打开其一会收起另一方。
- 键盘高度动画：`QuickKeyboard` 的 `AnimatedVisibility` 使用 `expandVertically` 与 `shrinkVertically`（对齐 `Alignment.Top`、`clip = false`），保证滚动视口随键盘收起同步展开。

## 后续分阶段落地计划

### 已完成

1. 数据规则、别名归一化、重命名联动与 `FocusPickerSheet` 方案 B。
2. 统一极简分格居中弹窗 `FitLogDialog` / `FitLogConfirmDialog`（自适应宽度、三选项切换部位、删除今日记录、合并动作与未归类新建确认）与 `DayStateCards` 重写。
3. 统一单行输入框原语（`FitLogTextField` / `FitLogInlineTextField` / `FitLogSearchField` / `FitLogInputHelperRow`）、全站 `clearFocusOnOutsideTap()` 以及短时 `isSubmitting` 防闪白改造。
4. 提拔 `SwipeToDeleteRow` 与 `DeletionUndoSnackbar` 至 `core/ui/components/` 并接入 `TemplateEditScreen`。
5. 模板与动作管理重构：内置模板导入、动作库顶栏收纳与弹出筛选、紧凑单行肌群胶囊、`ExerciseDetailSheet` 与 `UnmatchedVaultInboxSheet` 拆分及 `FitLogMultiPageModalBottomSheet` 平滑子页过渡、`VaultUnmatchedCache` 静默首扫，自定义动作支持设置主目标肌群。
6. 独立设置页与常驻底部 Dock：新增 `feature/settings`（外观主题、语言切换、默认重量单位、每周目标组数、模板与动作入口含未归类角标、Vault 切换、关于），将 `FitLogBottomDock` 提升至 `NavDisplay` 之外常驻于「日记 / 分析 / 设置」三页；`VaultSetupScreen` 迁移至 `FitLogPageScaffold` + `FitLogCard`，删除旧版通用壳与废弃心情栏。
7. 解析引擎增强、写盘竞态修复、深色模式与动效收敛、全站文案精简与 360dp 防截断优化。

### 下一阶段待办

1. **首页搜索**：补齐首页顶栏搜索按钮的日记检索功能。
2. **持续拆瘦**：按需继续拆分 `TodayViewModel` 与 `TemplateListViewModel`。
