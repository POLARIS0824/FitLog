# FitLog 架构速查

源码位于 `app/src/main/java/com/example/fitlog/`。本文件只记录稳定的模块边界、核心入口和公共组件，不记录方法签名或字段细节。

## 应用入口与导航

| 文件 | 职责 |
| :--- | :--- |
| `FitLogApp.kt` | Application 入口 |
| `MainActivity.kt` | 单 Activity 宿主 |
| `LaunchGate.kt` | 启动分流（引导 / 资料库设置 / 主界面） |
| `navigation/FitLogRoute.kt` | 路由定义 |
| `navigation/FitLogNavGraph.kt` | 页面导航图与转场编排 |

## 核心层 `core/`

| 包 | 职责 | 核心文件 |
| :--- | :--- | :--- |
| `core/model` | 领域模型与通用归一化规则 | `DiaryDate.kt`, `DiaryDraft.kt`, `DiaryFileEntry.kt`, `DiarySummary.kt`, `Exercise.kt`, `TrainingTemplate.kt`, `WorkoutRecord.kt`, `Vault.kt`, `SetGroupMerge.kt`, `NameNormalization.kt` |
| `core/markdown` | Markdown 日记解析与格式化 | `DiaryMarkdownParser.kt`, `DiaryMarkdownFormatter.kt` |
| `core/index` | 训练记录索引 | `VaultWorkoutIndex.kt` |
| `core/analysis` | 训练统计与分析计算 | `AnalysisEngine.kt`, `AnalysisModels.kt` |
| `core/vault` | 资料库读写、偏好存储、动作库与模板存储 | `VaultRepository.kt`, `VaultStorageAccess.kt`, `VaultWriteCoordinator.kt`, `VaultStatus.kt`, `DiaryFileStore.kt`, `ExerciseCatalogStore.kt`, `PresetCatalogLoader.kt`, `CatalogSearchMatcher.kt`, `TrainingTemplateStore.kt`, `VaultUnmatchedScanner.kt`, `VaultUnmatchedCache.kt`, `AppPreferencesStore.kt`, `AnalysisPreferencesStore.kt` |
| `core/ui/theme` | 主题、色板、排版、阴影与动效 | `Theme.kt`, `Color.kt`, `PrimaryPalette.kt`, `AiGlowPalette.kt`, `Type.kt`, `Shadow.kt`, `FitLogMotion.kt` |
| `core/ui/format` | 日期、训练部位与动作摘要格式化 | `FitLogDateFormat.kt`, `TrainingFocusFormat.kt`, `ExerciseSummaryFormat.kt` |
| `core/ui/model` | 跨页面复用的 UI 模型 | `DiaryRecordItem.kt` |

## 业务层 `feature/`

| 模块 | 页面 / ViewModel | 主要职责 |
| :--- | :--- | :--- |
| `feature/home` | `HomeScreen.kt`, `HomeViewModel.kt` | 首页日记列表与分组浏览（`HomeGrouping.kt`） |
| `feature/today` | `TodayScreen.kt`, `TodayViewModel.kt` | 今日训练记录、快捷键盘、草稿同步（`TodayDraftSyncCoordinator.kt`, `TodayInputCoordinator.kt`, `SetGroupInput.kt`） |
| `feature/calendar` | `CalendarScreen.kt`, `CalendarViewModel.kt` | 日历视图与月度切换预览 |
| `feature/template` | `TemplateListScreen.kt` / `TemplateListViewModel.kt`, `TemplateEditScreen.kt` / `TemplateEditViewModel.kt` | 训练模板管理、动作库与未匹配动作收件箱 |
| `feature/analysis` | `AnalysisScreen.kt` / `AnalysisViewModel.kt`, `ExerciseHistoryScreen.kt`, `ExerciseLibraryScreen.kt`, `MonthlyArchiveScreen.kt` | 训练分析总览、动作历史趋势、动作库、月度归档 |
| `feature/vault` | `VaultSetupScreen.kt`, `VaultSetupViewModel.kt` | 资料库目录选择（`VaultPicker.kt`）与初始化 |
| `feature/onboarding` | `OnboardingScreen.kt`, `OnboardingViewModel.kt` | 首次启动引导 |
| `feature/settings` | `SettingsScreen.kt`, `SettingsViewModel.kt` | 应用设置 |

## 公共 UI 组件 `core/ui/components/`

新增 UI 前先查此表，优先复用现有组件（视觉规范见 `DESIGN.md`）：

- **页面骨架与容器**：`FitLogPageScaffold.kt`, `FitLogTopBar.kt`, `FitLogBottomDock.kt`, `FitLogSurface.kt`, `FitLogDocumentTitle.kt`
- **弹层与反馈**：`FitLogBottomSheet.kt`, `FitLogConfirmDialog.kt`, `FitLogPopoverHost.kt`, `FitLogPopoverMenu.kt`, `FitLogErrorBanner.kt`, `FitLogLoading.kt`, `DeletionUndoBar.kt`
- **输入与选择**：`FitLogTextField.kt`, `FitLogSegmentedControl.kt`, `FitLogPill.kt`, `FitLogPressDragSelection.kt`
- **列表与展示**：`FitLogDiaryRecordRow.kt`, `FitLogExerciseSummary.kt`, `SwipeToDeleteRow.kt`, `FitLogRollingNumber.kt`, `FitLogSharedTransition.kt`, `FitLogIridescentGlow.kt`, `FitLogBrandIcon.kt`

## 主数据流

1. **读取链路**：本地资料库 Markdown → `VaultStorageAccess` / `DiaryFileStore` → `DiaryMarkdownParser` → `VaultWorkoutIndex` → `feature/home`、`feature/calendar`、`core/analysis`（`AnalysisEngine` → `feature/analysis`）。
2. **记录链路**：`feature/today` 编辑草稿 → `TodayDraftSyncCoordinator` → `DiaryMarkdownFormatter` → `VaultWriteCoordinator` 写入资料库并更新索引。
3. **动作与模板**：`PresetCatalogLoader` + `ExerciseCatalogStore` + `TrainingTemplateStore` 支撑 `feature/template`、`feature/today` 和未匹配动作扫描（`VaultUnmatchedScanner`）。

## 维护约定

仅在新增、删除或重命名模块、核心入口文件或公共 UI 组件时顺手更新本文件。
