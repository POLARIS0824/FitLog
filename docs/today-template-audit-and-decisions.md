# Today 与 Template 模块审查问题及待定决策

记录 `refactor` 分支针对 `feature/today`、`feature/template` 与 `core/vault` 的架构审查结果、已完成项、待拍板的产品交互决策，以及后续待修复清单。

---

## 一、已完成并验证的改动（无需重复处理）

已通过 `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug`（92 tests / 14 suites，0 失败）。

- [x] **首帧闪空修复**：`TodayScreen`、`TemplateListScreen`、`TemplateEditScreen` 在 `state.isLoading == true` 时渲染 `FitLogLoadingPage`（内置 300ms 延迟显现，短 IO 纯纸面底色无闪烁）。
- [x] **首帧原子就绪与 Store 内存缓存**：`TodayViewModel.loadVault` 合并读取 `catalog`、`templates`、`draft` 后原子置 `isLoading = false`；`ExerciseCatalogStore` 与 `TrainingTemplateStore` 按规范化 Vault 路径做内存缓存，消除重复加锁读盘。
- [x] **`QuickKeyboard` 退场防闪与路由收口**：在 `AnimatedVisibility` 外缓存最后一次非空 `QuickKeyboardPayload` 供滑出动画绘制；空模板点添加动作与跳模板编辑改为经 `TodayViewModel.navEvents` 单次派发；`TemplateEditRoute` 改用防重 `LaunchedEffect(state.isDeleted)` 触发返回。
- [x] **统一负重枚举**：`LoadMode` 与 `TemplateWeightMode` 合并为 `core/model/Exercise.kt` 中的 `WeightMode`。
- [x] **外部文件变更刷新**：`TodayRoute` 通过 `LifecycleEventEffect(Lifecycle.Event.ON_RESUME)` 触发 `refreshFromDiskIfChanged()`。
- [x] **模板基础重名禁止**：`TrainingTemplateStore` 在 `createTemplate` / `renameTemplate` 时按 `trim()` + 忽略大小写查重，冲突抛出 `DuplicateTemplateNameException`，UI 展示本地化报错。
- [x] **补齐单测**：新增 `TemplateListViewModelTest`、`TemplateEditViewModelTest`，扩充 `TodayViewModelTest` 与 `TrainingTemplateStoreTest`。

---

## 二、待拍板的产品与交互决策

### 决策 1：`FocusPickerSheet` 与替换确认弹窗的交互方式

- **现状位置**：`app/src/main/java/com/example/fitlog/feature/today/TodayScreen.kt`（`pendingPreviewFocus` / `previewDraft`）与 `components/FocusPickerSheet.kt`
- **现状问题**：当前在抽屉中点选其他部位会实时改写背景 `previewDraft`，但点击「切换并导入」弹出 `ConfirmReplaceExercises` 弹窗时，`isFocusPickerOpen` 变为 `false`，背景瞬间弹回旧部位，点确认后又再切一次，产生两次跳变。
- **可选方案**：
  - **方案 A**：保留背景实时预览，在确认弹窗期间维持新部位预览，点击「取消」再恢复。缺点是弹窗询问「是否替换当前 N 个动作」时背景已显示新动作，容易制造旧数据已被覆盖的心智错位；选择「仅切换部位」时背景也会先预览新动作再跳回旧动作。
  - **方案 B（推荐）**：移除背景实时 `previewDraft`，在 `FocusPickerSheet` 每行右侧（`FitLogSheetOptionRow` 的 `trailing` 槽位）直接用 `labelMedium.tabular` + `colors.inkSub` 显示动作数，底部主 CTA 展示导入总数，用户最终确认后再更新 Today 主页。优点是契合 `DESIGN.md` 安静纸感、确认弹窗背景语义诚实、可删除全部临时预览态代码并根治三态闪烁。
- **待决定**：[ ] 采用方案 B / [ ] 采用方案 A

### 决策 2：重命名模板时，当日已选中该模板的 Today 草稿如何处理

- **现状位置**：`app/src/main/java/com/example/fitlog/feature/today/TodayUiState.kt`（`activeTemplate` 通过 `template.name == draft.focus.tag` 匹配）
- **背景共识**：历史 Markdown 日记保持纯文本冻结，不批量改写历史 `.md` 文件，也不向用户可见 `tags` 写入内部 `template_id`。
- **可选方案**：
  - **方案 1**：保持解耦，重命名模板不动当日日记，仅在改名页提示「仅影响后续选择」。
  - **方案 2**：若当日 `YYYY-MM-DD.md` 正好选中了该旧模板名，同步更新当日草稿的 `focus` 标签为新名称（历史日期不动）。
- **待决定**：[ ] 方案 1（完全解耦） / [ ] 方案 2（仅联动当日草稿）

---

## 三、模板治理待修清单（防业务逻辑错乱）

### P0（必做）

- [ ] **校验失败不关闭名称输入抽屉，改为内联报错**
  - **位置**：`feature/template/TemplateListViewModel.kt`、`feature/template/TemplateEditViewModel.kt`、`feature/template/components/TemplateSheets.kt`
  - **问题**：点击提交时 ViewModel 先把 `overlay` 置为 `None`，若触发重名或非法名错误，用户已输入的文字直接丢失。
  - **建议**：校验逻辑保留在抽屉打开态，错误直接显示在输入框下方，校验通过并写盘成功后再关闭抽屉。

- [ ] **禁用保留词与遗留别名**
  - **位置**：`core/vault/TrainingTemplateStore.kt`、`core/model/DiaryDraft.kt`
  - **问题**：`TrainingFocusPreset.REST` 的 `tag`（「休息与恢复」）及 `legacyTags`（「休息日」「有氧恢复」），以及其他预设的旧别名（如「胸➕三头」），目前未被禁止用作模板名。一旦用户创建同名模板，`FocusPickerSheet` 调用 `TrainingFocus.fromTag` 会将其误判为休息日或归一化后与 `template.name` 失配。
  - **建议**：在 Store 校验层统一禁止命中 `TrainingFocusPreset.REST` 的全部名称与其他预设的 `legacyTags`。

- [ ] **至少保留 1 个模板，并移除 `FocusPickerSheet` 静默回退预设**
  - **位置**：`core/vault/TrainingTemplateStore.kt`、`feature/template/TemplateEditViewModel.kt`、`feature/today/components/FocusPickerSheet.kt`
  - **问题**：目前允许把模板删空为 `[]`，但 `FocusPickerSheet` 在 `templates.isEmpty()` 时会自动渲染硬编码的 5 个 `TrainingPresets`，造成模板管理页为空、选择页预设复活的割裂。
  - **建议**：仅剩 1 个模板时禁用删除按钮并提示原因；同时删除 `FocusPickerSheet` 中 `templates.isEmpty()` 回退 `TrainingPresets` 的分支。

- [ ] **模板名称长度与字符白名单**
  - **位置**：`core/vault/TrainingTemplateStore.kt`、`feature/template/components/TemplateSheets.kt`
  - **问题**：无长度上限与字符限制，超长名会撑爆 28sp `DocumentTitle` 与单行选项；换行符及 `# : [ ] { } , " ' \` 等字符会破坏 YAML frontmatter 与 Obsidian 标签习惯。
  - **建议**：单行、折叠连续空白、上限 20 字符，禁止控制字符与上述 YAML 特殊符号。

### P1（建议做）

- [ ] **删除模板增加二次确认弹窗**
  - **位置**：`feature/template/TemplateEditScreen.kt`、`feature/template/TemplateEditViewModel.kt`
  - **问题**：在重命名抽屉点删除会立即永久删除模板，无撤销。
  - **建议**：接入统一的新弹窗组件，提示该模板含有的动作数并说明不影响历史日记。

- [ ] **增加合理数量上限**
  - **位置**：`core/vault/TrainingTemplateStore.kt`
  - **建议**：模板总数上限 15 或 20 个，单模板动作数上限 20 个，防止 UI 与键盘列表无限制膨胀。

- [ ] **新建模板后直达编辑页**
  - **位置**：`feature/template/TemplateListViewModel.kt`、`feature/template/TemplateListScreen.kt`
  - **建议**：创建模板成功后直接导航进入该模板的 `TemplateEdit`，引导用户立即添加动作，减少空壳模板堆积。

### P2（后续治理）

- [ ] **动作全局默认负重模式提示与孤儿动作清理**
  - **位置**：`feature/template/TemplateEditScreen.kt`、`core/vault/ExerciseCatalogStore.kt`
  - **问题**：模板编辑页切换动作负重模式（`changeExerciseBasis`）会修改 `exercises.json` 的全局 `defaultBasis`，跨模板生效但无提示；模板删除或改名不会清理未被任何模板引用的自定义动作。
  - **建议**：修改负重模式时补充简短提示；后续在动作库管理入口提供清理或编辑未引用自定义动作的能力。

---

## 四、架构与 UI 遗留重构项

- [ ] **UiState 进一步密封化（`Loading` / `Ready`）**
  - **位置**：`TodayUiState.kt`、`TemplateModels.kt`
  - **现状**：目前仍以扁平 `data class` + `isLoading: Boolean` 表示，虽然三个页面已用 `FitLogLoadingPage` 拦截渲染，但类型系统未在编译期阻断消费端在加载态误读默认空字段。后续可进一步拆为 `sealed interface`（`Loading` / `Ready`）。

- [ ] **拆瘦 `TodayScreen` 与 `TodayViewModel`**
  - **位置**：`feature/today/TodayScreen.kt`（约 870 行）、`feature/today/TodayViewModel.kt`（约 1000 行）
  - **建议**：
    - 将 `TodayScreen` 中的 IME 互斥 `SideEffect`、`BringIntoViewAnchor`、`ExpandChildBringIntoViewNode`、空白点击收键盘手势抽离为独立 Plain State Holder（如 `TodayInputCoordinator`）。
    - 将 `TodayViewModel` 中的防抖落盘调度、外部变更行号对齐（`realignExerciseSourceLines`）拆分为纯 Kotlin 协作者类。

- [ ] **输入法与快捷键盘互斥从 `SideEffect` 改为事件驱动**
  - **位置**：`feature/today/TodayScreen.kt`（三段 `SideEffect`）
  - **问题**：依赖组合后 `SideEffect` 在 `state.isKeyboardVisible`、`isNoteFocused` 和 `WindowInsets.isImeVisible` 之间互相反推，极端切换下仍有 1 帧内边距跳变风险。

- [ ] **替换 Today 页临时 `AlertDialog` 与打磨空态卡视觉**
  - **位置**：`feature/today/TodayScreen.kt`（`ConfirmReplaceExercises`、`ConfirmSwitchToRestDay`）、`feature/today/components/DayStateCards.kt`
  - **说明**：待新弹窗组件就绪后替换旧 Material 3 `AlertDialog`；`DayStateCards.kt` 目前仍使用 `Surface + BorderStroke`，后续需按 `DESIGN.md` 对齐「空白页无框落纸」或 `FitLogCard` 规范。

- [ ] **已就位但未接线的底层能力**
  - `TodayPreferencesStore` 与 Markdown `mood` 字段（心情栏）
  - `DiaryFileStore.listDiaries` 与 `appendReview`（历史记录列表与回顾）

---

## 五、后续修改时的回归验证清单

1. **自动化验证**：
   ```powershell
   .\gradlew.bat :app:testDebugUnitTest :app:assembleDebug --console=plain
   ```
2. **真机 / 模拟器手工抽检 5 条路径**：
   - 冷启动进入已有记录的 Today（确认首帧不闪「选择训练部位」卡片）。
   - 冷启动进入空白 Today（确认直接落到 `PickFocus`，无多余跳变）。
   - 已有动作时打开 `FocusPickerSheet` 切换其他部位并测试「取消」与「确认替换」。
   - 打开 `QuickKeyboard` 修改数值后点击收起（确认滑出动画完整不闪断）。
   - `QuickKeyboard` 打开状态下直接点击随记区唤起系统输入法，再切回动作行，并测试切后台用外部编辑器改当天 `.md` 后切回前台自动刷新。
