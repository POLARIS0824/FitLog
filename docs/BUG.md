# BUG 记录

## 1. 深色模式下启动立即闪退（AppCompat 主题不匹配）

- **记录时间**：2026-12-09
- **影响范围**：系统处于深色模式（Night Mode）时冷启动应用

### 现象与崩溃日志

应用启动后立即闪退，`logcat -b crash` 核心报错如下：

```text
FATAL EXCEPTION: main
Process: com.example.fitlog, PID: 22466
java.lang.RuntimeException: Unable to start activity ComponentInfo{com.example.fitlog/com.example.fitlog.MainActivity}: java.lang.IllegalStateException: You need to use a Theme.AppCompat theme (or descendant) with this activity.
...
Caused by: java.lang.IllegalStateException: You need to use a Theme.AppCompat theme (or descendant) with this activity.
    at androidx.appcompat.app.AppCompatDelegateImpl.createSubDecor(AppCompatDelegateImpl.java:902)
    at androidx.appcompat.app.AppCompatDelegateImpl.ensureSubDecor(AppCompatDelegateImpl.java:865)
    at androidx.appcompat.app.AppCompatDelegateImpl.findViewById(AppCompatDelegateImpl.java:667)
    at androidx.appcompat.app.AppCompatActivity.findViewById(AppCompatActivity.java:251)
    at androidx.core.splashscreen.SplashScreen$Impl31.setKeepOnScreenCondition(SplashScreen.kt:433)
    at androidx.core.splashscreen.SplashScreen.setKeepOnScreenCondition(SplashScreen.kt:159)
    at com.example.fitlog.MainActivity.onCreate(MainActivity.kt:25)
```

### 根本原因

`AppCompatActivity` 要求其使用的窗口主题必须继承自 `Theme.AppCompat`（或其子类），否则在 `AppCompatDelegateImpl.createSubDecor()` 初始化视图时校验失败并抛出 `IllegalStateException`。

在从 `dev` 分支向重构分支迁移时：
1. `MainActivity` 从 `ComponentActivity` 改为继承 `AppCompatActivity`（用于配合 `AppLocalesMetadataHolderService` 支持应用内语言切换）。
2. `app/src/main/res/values/themes.xml` 中的 `Theme.fitLog` 已更新为 `parent="Theme.AppCompat.DayNight.NoActionBar"`。
3. **遗漏了夜间模式资源文件** `app/src/main/res/values-night/themes.xml`，其中 `Theme.fitLog` 仍沿用 `dev` 分支的 `parent="android:Theme.Material.NoActionBar"`（非 AppCompat 主题）。

当设备启用深色模式启动应用时，`installSplashScreen()` 将启动主题 `Theme.fitLog.Starting` 切换为 `postSplashScreenTheme`（`@style/Theme.fitLog`），系统解析到 `values-night/themes.xml` 下的原生 Material 主题；紧接着 `setKeepOnScreenCondition` 调用 `findViewById` 触发 `AppCompatDelegateImpl.createSubDecor()`，从而直接崩溃。

### 解决方式

统一使用 AppCompat 体系主题，保证日间与夜间主题均继承自 `Theme.AppCompat`：

- 保留 `MainActivity` 继承 `AppCompatActivity` 与 `values/themes.xml` 中的 `Theme.AppCompat.DayNight.NoActionBar`。
- 将 `app/src/main/res/values-night/themes.xml` 中的 `Theme.fitLog` 父主题修改为 `Theme.AppCompat.NoActionBar`：

```xml
<style name="Theme.fitLog" parent="Theme.AppCompat.NoActionBar" />
```

> 后续规范：只要 `MainActivity` 继承自 `AppCompatActivity`，所有变体目录（如 `values`、`values-night` 等）下的 Activity 主题都必须继承自 `Theme.AppCompat.*`，不得混用 `android:Theme.Material.*`。

## 2. VaultStatus 从 Checking 回到同一 Ready 时页面永久卡在 Loading（潜在状态机缺陷）

- **记录时间**：2026-12-16
- **状态**：待观察 / 架构重构时一并根治
- **影响范围**：`HomeViewModel`、`CalendarViewModel`（以及复用同类 `activeVault + hasLoadedOnce` 判定的页面）

### 触发条件与现象

当前 `VaultRepository.status` 仅在应用冷启动初始化时发出一次 `VaultStatus.Checking`，后续 `refresh()` 直接发出 `Ready` 或 `Unavailable`，因此现阶段用户操作不会撞到该问题。

若后续需求让 `VaultRepository` 在运行中重新校验存储权限或切换目录时再次发出 `VaultStatus.Checking`，紧接着校验通过回到同一个 `VaultStatus.Ready(sameVault)`：

1. 收到 `Checking` 时，ViewModel 将 `uiState.loadState` 切为 `Loading`，但未重置 `hasLoadedOnce`（仍为 `true`）且 `activeVault` 仍为旧值。
2. 收到 `Ready(sameVault)` 时，`changed = (activeVault?.id != status.vault.id)` 为 `false`，`!hasLoadedOnce` 也为 `false`。
3. `if (changed || !hasLoadedOnce)` 分支被跳过，不触发加载也不恢复旧数据，页面永久停在 Loading。

### 根本原因

ViewModel 手工维护了 `activeVault`、`hasLoadedOnce` 与 `uiState.loadState` 三份分散状态。`Checking` 分支修改了 `loadState`，却遗漏同步 `hasLoadedOnce`，导致状态机失步。

### 解决方向

1. 短期止血：在 `VaultStatus.Checking` 分支中同步重置 `hasLoadedOnce = false`（或在 `Ready` 时额外判断当前是否处于 `Loading`）。
2. 根本解决：将手动 `activeVault + hasLoadedOnce + 多 Job` 改为响应式 `flatMapLatest` 派生流，由 `vaults.status` 直接驱动会话生命周期，消除手工标志位。

## 3. 核心动作 1RM 趋势取当日「最佳组」而非全天最高预估 1RM

- **记录时间**：2026-12-19
- **影响范围**：分析页 · 诊断区核心动作趋势（`AnalysisEngine.computeDashboard`）

### 现象

同一天多组训练中，趋势图上的预估 1RM 取的是 `dayBestByDate` 中「最佳候选组」的 `estimated1Rm`，而不是当天所有组里最高的预估 1RM。例如 80kg×8 与 85kg×1 同日，候选组优先级选出的「最佳组」并不是预估 1RM 最高的那组，趋势点显示的数值与用户直觉的「当日最好表现」不符。

### 根本原因

`Timeline` 只保存了 `dayBestByDate`（按候选组优先级选出的最佳组）与 `bestByAxis`，趋势计算直接读取 `dayBestByDate[session.date]?.get(dominantAxis)?.estimated1RmKg`，把「最佳候选组」和「最高预估 1RM」混为一谈。

### 解决方式

- `AnalysisEngine.Timeline` 新增 `dayBestEstimated1RmByDate`：遍历当日所有候选组，按轴记录 `max(estimated1Rm)`。
- 核心动作趋势改用 `timeline.dayBestEstimated1RmByDate[session.date]?.get(dominantAxis)`。

## 4. 当日最重组次数 > 15 时整天数据从 1RM 趋势中消失

- **记录时间**：2026-12-19
- **影响范围**：分析页 · 核心动作趋势

### 现象

某天做了 70kg×16 与 65kg×12，该天在核心动作趋势图上完全没有数据点，整整一天被吞掉。

### 根本原因

当最重组次数超过 15 时，Epley 公式不再为该候选组生成 `estimated1Rm`，`dayBestByDate` 选中的最佳组 `estimated1RmKg` 为 `null`，趋势构造里 `?: continue` 直接跳过整天；即使其他组（如 65kg×12）可以计算 1RM 也被忽略。

### 解决方式

与 #3 同一修复：趋势从「全天所有组中最大的非空 `estimated1Rm`」取值，只要当天任意一组可估算 1RM 就不会丢点。

## 5. 动作库肌群筛选标签重复、筛选命中错误

- **记录时间**：2026-12-19
- **影响范围**：分析页 · 动作库（`AnalysisEngine`、`ExerciseLibraryViewModel`）

### 现象

- 动作库肌群筛选区的可选肌群出现重复标签（如肱二头肌与肱三头肌映射到同一个展示分类 `ARMS` 时重复出现）。
- 选中某个肌群筛选后结果为空或漏项；未分类动作与同分类动作的匹配口径不一致。

### 根本原因

- `availableMuscles` 只对 `primaryMuscle` 做了 `distinct()`，没有按展示分类 `AnalysisMuscleCategory` 去重，也没有过滤 `OTHER` 分类。
- `hasUnclassified` 用 `primaryMuscle == null` 判断，与 `OTHER` 分类口径不一致。
- `ExerciseLibraryViewModel.matchesFilter` 直接比较 `primaryMuscle`，而筛选标签是按 `AnalysisMuscleCategory` 生成的。

### 解决方式

- `availableMuscles` 按 `AnalysisMuscleCategory.fromMuscleGroup` 去重并排除 `OTHER`；`hasUnclassified` 改为 `category == AnalysisMuscleCategory.OTHER`。
- `matchesFilter` 改为比较 `item.category`（`Specific` 映射分类，`Other` 对应 `OTHER`）。

## 6. 训练量周波卡片虚线目标线与柱状图错位

- **记录时间**：2026-12-19
- **影响范围**：分析页 · 诊断区「周训练量」卡片（`DiagnosisSection.kt`）

### 现象

虚线目标线的位置与各周柱子的高度基准不一致：柱子所在列包含顶部数值文字与底部周标签，柱体起点随文字行高浮动，而虚线画在另一个固定 `132.dp` 的覆盖层里用 `padding(bottom = 24.dp)` 估算位置，导致目标线看起来偏高/偏低，达不到「目标线切过柱子」的可视含义。

### 根本原因

虚线 Canvas 与柱状图分属两个互相独立的布局容器，柱子的可用高度（`78.dp`）与虚线容器的高度（`84.dp` 减去底部 padding）和对齐方式都不同。

### 解决方式

重构为同一 `Column` 内的三段式布局：顶部数值行、中间固定 `78.dp` 的绘图区（Canvas 虚线与柱子都在这个 `Box` 内使用同一高度基准）、底部周标签行；柱子使用底对齐并以同一 `chartMax` 计算高度，虚线与柱底共享同一坐标系。

## 7. 趋势图在窄宽度 / 极矮高度下崩溃（`coerceIn` 空区间）

- **记录时间**：2026-12-19
- **影响范围**：分析页 · 动作趋势图（`ExerciseTrendChart.kt`）

### 现象

在极端尺寸（如宽度 40dp、高度 10dp，或图表容器尚未完成测量时）绘制趋势图抛出 `IllegalArgumentException: Cannot coerce value to an empty range`，页面崩溃。

### 根本原因

绘制阶段直接使用 `coerceIn(min, max)`，而 `min` 可能大于 `max`：
- x 轴标签定位 `coerceIn(plotLeft - 4.dp, (size.width - labelWidth).coerceAtLeast(0f))`：当画布很窄时 `plotLeft - 4.dp > max`，区间为空；
- y 轴刻度标签定位 `coerceIn(0f, size.height - tickLayout.size.height)`：当高度小于文字高度时上限为负；
- 另外 `size.width <= 0f || size.height <= 0f` 时没有提前返回。

### 解决方式

- 绘制开始处 `if (size.width <= 0f || size.height <= 0f) return@Canvas`。
- 所有 `coerceIn` 先把下界夹到不超过上界（`minX.coerceAtMost(maxX)`），上界统一 `coerceAtLeast(0f)`。

## 8. 日记动作重排后写回磁盘顺序丢失

- **记录时间**：2026-12-19
- **影响范围**：Today 编辑日记的 Markdown 写回（`DiaryMarkdownFormatter.patchIntoExisting` 等）

### 现象

在 Today 页调整动作顺序后再触发保存（或外部合并写回），重新打开日记发现动作仍是原顺序，重排没有落盘。

### 根本原因

`patchIntoExisting` 通过 `entry.sourceLineIndex` 把每个动作替换回它原来所在的行号，只替换内容不调整行位置，因此行号映射本身就拒绝了顺序变化；新增行也只是追加到最后一个原动作之后。

### 解决方式

检测匹配到的源行索引是否出现逆序（`isReordered`）：
- 发生重排时，按目标顺序把格式化后的动作行依次写入原始动作行槽位，超出槽位数的写为新增行；
- 未重排时保留原有的按 `sourceLineIndex` 原位替换逻辑。

## 9. 合并外部变更时新增动作追加在哨兵块外，重新解析丢失

- **记录时间**：2026-12-19
- **影响范围**：日记外部变更合并（`DiaryMarkdownFormatter.mergeIntoExisting`）

### 现象

外部合并时，待写入的新动作行被追加在 `WORKOUT_END_MARKER` 之后（或整块之外），再次解析该 Markdown 时该动作不属于训练动作区，被当成普通外部行或直接丢失。

### 根本原因

`mergeIntoExisting` 只把新行追加到文档末尾，没有识别已有的 `<!-- fitlog:workout:start -->` / `workout:end` 哨兵块并插入到块内部。

### 解决方式

识别哨兵块首尾行：新动作行插入到 `END_MARKER` 之前，新随记行插入到 `END_MARKER` 之后，保留其余已有行；没有哨兵块时才退回到原有的整块追加逻辑。

## 10. 每组次数只有 1 项时格式化丢失组数，动作回读被丢弃

- **记录时间**：2026-12-19
- **影响范围**：日记 Markdown 格式化/解析往返（`DiaryMarkdownFormatter.formatReps`）

### 现象

`RepsSpec.PerSet(listOf(10))` 的动作用 `1×10` 组数保存后，格式化只输出 `10`，不含 `组数×次数` 结构，`DiaryMarkdownParser.isValidExerciseLine` 解析不出组，重新打开日记该动作消失。

### 根本原因

`formatReps` 对 `PerSet` 直接 `counts.joinToString("/")`，列表只有一项时结果就是 `"10"`，缺少前面的 `sets×`。

### 解决方式

`PerSet` 且 `counts.size == 1` 时输出 `"1×${counts[0]}"`，其余情况仍用 `/` 连接。

## 11. 随记内容形似任务/动作/回顾行时被误解析

- **记录时间**：2026-12-19
- **影响范围**：日记随记的格式化、解析与合并（`DiaryMarkdownFormatter`、`DiaryMarkdownParser`）

### 现象

随记里写 `- [ ] 买蛋白粉`、`- **卧推**：60kg 3×10` 或 `- 回顾（...）` 等文本，保存后重新打开：
- 被重新解析成待办任务行、训练动作行或回顾行；
- 随记内容丢失或被错误归入训练数据。

### 根本原因

随记行以 `- ` 开头写入 Markdown，与任务列表行（`- [ ]`）、动作行（`- **动作**：...`）、回顾行（`- 回顾（...）`）格式冲突，`DiaryMarkdownParser` 的 `isManagedNoteLine` 无法区分；同时 `buildManagedBodyLines` 里先取 `desiredNoteTexts.map { "- $it" }` 与 `appendNoteLines` 各自拼行，口径不统一。

### 解决方式

- 统一 `formatNoteLines(note)`：先剥掉已有的 `- ` 前缀，再生成候选行；若候选行不满足 `isManagedNoteLine`，写入 `- \u200B<文本>`（零宽空格转义），保证必然被识别为随记行。
- 解析随记行时 `removePrefix("\u200B")` 还原原始文本。
- `patchIntoExisting` 的随记行与 `appendNoteLines` 全部改用 `formatNoteLines`。

## 12. 强制覆盖清空草稿时未删除已存在的日记文件

- **记录时间**：2026-12-19
- **影响范围**：Today 清空/覆盖保存（`DiaryFileStore.saveOrClearDraftChecked`）

### 现象

本地清空当日草稿并强制覆盖时，磁盘上已有内容（尤其带外部补充行）的当日 `.md` 没有被删除，文件仍然存在，甚至外部行还被保留。

### 根本原因

`forceOverwrite && draft.isEffectivelyEmpty` 时，仍沿用磁盘解析结果的 `preservedExternalLines` 与 `sourceMarkdown` 走 `patchIntoExisting`，生成的内容不为空，因此进入 `patched != existing` 的写入分支而不是删除分支。

### 解决方式

当 `forceOverwrite && draft.isEffectivelyEmpty` 时：
- 清空 `preservedExternalLines` 并令 `sourceMarkdown = null`；
- 直接将 `patched` 置为 `""`，进入 `patched.isBlank()` 分支删除文件并失效摘要缓存，返回 `content = null`。

## 13. 外部删除当日日记文件时被静默重新创建（覆盖用户删除）

- **记录时间**：2026-12-19
- **影响范围**：Today 自动保存、外部文件同步（`DiaryFileStore.saveOrClearDraftChecked`）

### 现象

用户在其它客户端/文件管理器删掉了今天对应的 `.md`，回到应用继续编辑并触发保存时，应用没有提示冲突，直接把文件按本地草稿重新写出来，相当于悄悄恢复了用户明确删除的内容。

### 根本原因

`hasExternalChange` 只判断 `existing != null && existing != expectedExistingContent`，当 `existing == null`（磁盘文件已被删除）而 `expectedExistingContent != null` 时判定为「无外部变更」，走入普通保存分支重新创建文件。

### 解决方式

新增 `externalDeleted = existing == null && expectedExistingContent != null`：
- 非强制覆盖时直接返回冲突结果 `conflictExternalContent = ""`，不写文件；
- 与 #12 的强制覆盖清空路径配合，强制覆盖时才允许真正删除。

## 14. 摘要缓存不失效：同时间戳同大小写入后列表仍显示旧数据

- **记录时间**：2026-12-19
- **影响范围**：日记列表/归档摘要（`DiaryFileStore.listDiarySummaries` 与 `summaryCache`）

### 现象

修改日记的训练部位（文件字节数正好不变、且文件修改时间戳被外部工具或文件系统精度压成同一毫秒）后，`listDiarySummaries` 仍返回缓存中的旧摘要，首页/归档显示旧的训练部位。

### 根本原因

`summaryCache` 仅用 `(lastModified, sizeBytes)` 作为失效依据；应用自身写入后也从未主动清除缓存，导致同时间戳同大小写入命中陈旧缓存。

### 解决方式

新增 `invalidateSummaryCache(file)`（以 `canonicalPath` 兼容 `absolutePath` 作为 key），在所有写入/删除路径（正常保存、合并保存、差异保存、删除、`appendReview` 写入等）之后调用。

## 15. 单个日记文件读取失败导致整个列表加载抛异常

- **记录时间**：2026-12-19
- **影响范围**：日记列表（`DiaryFileStore.listDiaries`）

### 现象

Vault 目录里存在一个正在写入 / 权限异常 / 被其它进程占用的 `.md` 文件时，打开列表直接异常失败，整个列表无法加载，而不是跳过这一个坏文件。

### 根本原因

`file.readText(Charsets.UTF_8)` 未捕获 `IOException`，任一文件读取失败异常冒出 `mapNotNull`。

### 解决方式

读取包在 `try/catch (IOException)` 中，失败时 `return@mapNotNull null` 跳过该文件。

## 16. 追加空回顾会在文件不存在时创建空日记文件

- **记录时间**：2026-12-19
- **影响范围**：回顾追加（`DiaryFileStore.appendReview`）

### 现象

对不存在的日记追加一段空白回顾（如只有空格），会在磁盘上生成一个空的 `${date}.md`。

### 根本原因

判断是否写入用的是 `if (file.isFile && updated == existing)`：文件不存在时 `file.isFile` 为 `false`，即使 `updated == existing == ""` 也会执行写入分支。

### 解决方式

改为 `if (updated == existing) file else { ... }`，同时写入成功后调用 `invalidateSummaryCache`。

## 17. 动作库 / 模板 JSON 损坏时崩溃且无恢复手段

- **记录时间**：2026-12-19
- **影响范围**：`.fitlog/exercises.json`、`.fitlog/templates.json`（`ExerciseCatalogStore`、`TrainingTemplateStore`）

### 现象

JSON 文件被同步工具冲突标记污染、写坏或截断为空后，打开应用对应页面直接抛解析异常崩溃（`TrainingTemplateStore` 对空文件还会主动抛异常），用户无法进入页面也无法自愈。保存时也没有任何备份文件。

### 根本原因

`decodeOrNull` 直接 `json.decodeFromString`，没有异常兜底，也没有备份/回滚机制；`save` 只写主文件。

### 解决方式

- 每次成功保存后额外写一份 `${file.name}.bak`（`backupFile(file)`，编码失败用 `runCatching` 忽略）。
- `decodeOrNull` 先尝试解析主文件（空文件视为失败）；失败时尝试解析 `.bak`，恢复成功则把它写回主文件并返回恢复结果；主文件与备份都不可用时返回 `null` 走默认初始化，不再崩溃。

## 18. Today 偏好设置文件损坏导致崩溃；DataStore 持有 Activity Context

- **记录时间**：2026-12-19
- **影响范围**：Today 偏好（`TodayPreferencesStore`）

### 现象

`datastore/fitlog_today_preferences.preferences_pb` 被写坏（损坏字节）后，读取 `preferences` Flow 抛 `IOException`，收集该 Flow 的页面直接崩溃，且后续写入也失败。另外 Store 直接持有传入的 `Context`（可能是 Activity）。

### 根本原因

- 未对 DataStore 读取过程中的 `IOException` 做降级处理。
- 使用 `context.todayPreferencesDataStore` 与缓存 `context` 引用，未统一使用 `applicationContext`。

### 解决方式

- `preferences` 流上 `catch { if (it is IOException) emit(emptyPreferences()) else throw it }`，损坏时回退默认值。
- 统一用 `context.applicationContext ?: context` 创建/访问 DataStore，所有 `edit` 也走 `appContext`。

## 19. 已连接 Vault 失联后设置页无法重新选择目录

- **记录时间**：2026-12-19
- **影响范围**：Vault 设置页（`VaultSetupViewModel`）

### 现象

已经连接并保存了 Vault 目录（如 `vaultA`）后，该目录被删除或权限丢失，`VaultRepository` 状态变为 `Unavailable`。此时回到 Vault 设置页选择新目录 `vaultB`，界面仍显示已连接/锁定状态，无法确认新目录或选中项不生效。

### 根本原因

`VaultSetupViewModel` 只在构造时映射一次 `vaults.status.value`，把 `connectedPath` 保存在本地 state 中，之后不监听 `vaults.status` 变化；状态转为 `Unavailable` 后本地仍认为已连接原路径。

### 解决方式

在 `init` 中收集 `vaults.status`：当处于 `Ready` 且其 `rootPath` 与本地 `connectedPath` 不一致（或已不是 Ready）时清除 `connectedPath`，解锁界面允许重新选择目录。

## 20. 退出 Today 页时 debounce 窗口内的随记丢失

- **记录时间**：2026-12-19
- **影响范围**：Today 随记自动保存（`TodayViewModel`、`TodayDraftSyncCoordinator`）

### 现象

在随记输入框刚输入文字后立刻退出页面/返回（ViewModel 被清理），此时防抖保存尚未执行，`saveJob` 被取消，刚输入的内容永远没有落盘。

### 根本原因

`TodayDraftSyncCoordinator.saveJob` 运行在 ViewModel 的 `viewModelScope` 上，`onCleared` 取消作用域时防抖中的写入被取消；且没有记录「是否有未落盘草稿」。

### 解决方式

- 协调器维护 `hasUnsavedDraft` 并在 `scheduleSave` 时置真、保存成功或 `reset`/`markLoaded` 时清除。
- 新增 `flushDetachedIfPending(vault, draft)`：取消当前 job，在独立的 `CoroutineScope(SupervisorJob() + Dispatchers.IO)` 上以 `NonCancellable` 执行一次保存。
- `TodayViewModel.onCleared` 在已加载且存在当前 Vault 时调用该刷新方法。

## 21. 外部无冲突合并后快捷编辑/选中态被意外关闭

- **记录时间**：2026-12-19
- **影响范围**：Today 外部文件同步（`TodayViewModel.applyHydratedDraft`）

### 现象

用户打开某动作的快捷编辑面板或选中某组时，若磁盘文件被外部追加了无冲突内容并触发重新解析，`applyHydratedDraft` 用新解析出的草稿整体替换本地草稿；新草稿的动作 `localId` 全部重新生成，正在编辑的 `quickEditor` 引用旧 `localId` 找不到对应动作，编辑面板被强制关闭。

### 根本原因

`DiaryMarkdownParser.parse` 每次都会生成新的 `localId`，`applyHydratedDraft` 没有把新动作与当前草稿中的旧动作做身份对齐，直接用新列表替换。

### 解决方式

在替换前按 `localId` 复用规则稳定身份：
- 优先匹配「未占用且 `sourceLineIndex` 相同」，或「`exerciseId` 相同且当前同索引动作 `localId` 相同」的旧动作；
- 其次匹配任意未占用且 `exerciseId` 相同的旧动作；
- 匹配成功则复用旧 `localId`，再用稳定后的草稿去解析 `activeEditor` 对应的动作。

## 22. 同步协调器 reset 后在途保存仍回调旧合并/错误并覆盖基线

- **记录时间**：2026-12-19
- **影响范围**：Today 保存流程（`TodayDraftSyncCoordinator`）

### 现象

切换 Vault / 重置协调器时，之前尚在执行的保存（例如 `resolveCatalog` 挂起中）完成后，仍会调用 `onMerged` 把旧 Vault 的解析结果回写到当前页面，或把 `lastSavedMarkdown` 更新为新会话的基线错误，导致当前草稿被旧数据覆盖或误报错误。

### 根本原因

协调器没有会话代数概念，异步保存流程在挂起恢复后无法判断自己是否已过期。

### 解决方式

- 引入 `sessionToken: AtomicLong`，`reset()` 与 `markLoaded()` 都会自增。
- `scheduleSave` 捕获当前 token，在防抖后、写入锁内、`onBeforeEmit` 更新基线、`resolveCatalog` 前后、合并回调和错误回调前均校验 token 是否仍相等，不相等则放弃后续动作。

## 23. 外部删除当日日记后 `realignExternalChange` 返回 null，旧草稿残留

- **记录时间**：2026-12-19
- **影响范围**：Today 外部变更对齐（`TodayDraftSyncCoordinator.realignExternalChange`）

### 现象

Today 对应磁盘文件被外部删除后，触发外部对齐本应把界面清空为空白草稿，实际返回 `null`（表示无变化），页面继续显示已经不存在的旧草稿。

### 根本原因

```kotlin
if (diskRaw == null || diskRaw == lastSavedMarkdown) return null
```

`diskRaw == null`（文件已删除）被直接当作「无变化」处理；且当基线也是 `null` 时无法区分「文件一直不存在」与「文件从存在变为不存在」。

### 解决方式

改为比较 `diskRaw.orEmpty() == lastSavedMarkdown.orEmpty()`：仅当内容实质未变时返回 `null`；文件被删除时同步 `lastSavedMarkdown = null` 并返回 `DiaryDraft(date = date)`（空白草稿），令界面回到空状态。

## 24. 模板重排后直接打开抽屉/切换管理页丢失排序结果

- **记录时间**：2026-12-19
- **影响范围**：模板列表页与模板编辑页（`TemplateListViewModel`、`TemplateEditViewModel`）

### 现象

在模板列表拖动排序后，不点「完成」而是直接点「新建模板」、打开新建/编辑动作抽屉、打开动作详情，或在模板编辑页拖动动作后直接打开「重命名」/「添加动作」，刚刚的排序结果不会保存，重开页面恢复旧顺序。

### 根本原因

这些入口直接切换/弹出抽屉，未先处理 `reorderDirty` 的待提交排序；只有显式 `CommitReorder` 或退出重排模式时才提交。

### 解决方式

在以下入口动作处理前先判断 `if (reorderDirty) commitReorder()`：
- 列表页：`OpenCreateSheet`、`OpenCreateExerciseSheet`、`OpenExerciseDetail`（`SelectTab` 现有逻辑已包含提交）。
- 编辑页：`OpenRenameSheet`、`OpenAddExerciseSheet`。

## 25. 模板列表初始化完成前触发未匹配动作扫描，污染缓存

- **记录时间**：2026-12-19
- **影响范围**：模板管理 · 未匹配动作缓存（`TemplateListViewModel.scanUnmatchedVaultItems`）

### 现象

刚进入模板页、动作库与模板尚未加载完成时若发生失效触发扫描，扫描会把其实是已知动作的条目写入未匹配缓存，后续界面错误列出「未知动作」。

### 根本原因

`scanUnmatchedVaultItems` 没有等待初始加载完成就执行，此时缓存上下文可能尚未就绪或动作库为空。

### 解决方式

`scanUnmatchedVaultItems` 开头增加 `if (_uiState.value.isLoading) return`，避免加载中扫描。

## 26. 弹出菜单打开时按返回键不关闭菜单而是返回上一页

- **记录时间**：2026-12-19
- **影响范围**：全局弹出层（`FitLogPopoverHost`）

### 现象

某一菜单/弹出层（`FitLogPopoverHost`）展开时按系统返回键，菜单没有关闭，而是触发了页面返回，用户直接离开了当前页面。

### 根本原因

`FitLogPopoverHost` 没有注册返回键拦截，返回事件直接落到导航层。

### 解决方式

在 `FitLogPopoverHost` 中注册 `BackHandler(enabled = hostState.isOpen) { hostState.dismiss() }`，菜单打开时优先消费返回事件并关闭菜单。

## 27. 没有导航动画作用域时跨页共享转场直接崩溃

- **记录时间**：2026-12-19
- **影响范围**：共享元素转场（`FitLogSharedTransition.kt`、`FitLogNavGraph.kt`）

### 现象

在非 `NavDisplay` 动画内容作用域环境（例如预览、重组过程中尚未挂载作用域、或任意使用 `fitLogSharedContainerBounds` 等 Modifier 的界面）调用共享转场 Modifier，直接抛异常崩溃（`LocalNavAnimatedContentScope` 未提供）。

### 根本原因

`fitLogSharedContainerBounds`、`fitLogSharedTextBounds`、`fitLogSharedSecondaryEnterExit` 直接读取 `androidx.navigation3.ui.LocalNavAnimatedContentScope.current`，该 CompositionLocal 在非导航动画内容中会抛异常，且这些 Modifier 之前已有 `LocalFitLogSharedTransitionScope.current ?: return this` 的可空降级，唯独动画作用域未做同样降级。

### 解决方式

- 新增可空 `LocalFitLogNavAnimatedContentScope = compositionLocalOf<AnimatedVisibilityScope?> { null }`。
- 三个 Modifier 改为读取该本地值，取不到时 `return@composed this`（不应用转场，不再崩溃）。
- 在 `FitLogNavGraph` 中通过自定义 `NavEntryDecorator`，用 `LocalNavAnimatedContentScope.current` 包裹 entry 内容并向下提供 `LocalFitLogNavAnimatedContentScope`。

## 28. 滑动删除回调未真正移除条目时，行永久停留在滑出状态

- **记录时间**：2026-12-19
- **影响范围**：滑动删除组件（`SwipeToDeleteRow`）

### 现象

左滑触发删除回调（如删除失败、弹确认框被取消、或数据未变化导致条目仍保留），行保持在滑出的隐藏状态，不再复位，用户看不到也无法继续操作该行。

### 根本原因

`rememberSwipeToDismissBoxState` 在滑动达到阈值并回调 `onDelete()` 后停在 `EndToStart` 目标状态，组件没有在回调后或状态落定后调用 `reset()`。

### 解决方式

- `LaunchedEffect(dismissState.settledValue)`：状态落定为 `EndToStart` 时执行 `dismissState.reset()`。
- `onDismiss` 中调用 `onDelete()` 后用 `rememberCoroutineScope().launch { dismissState.reset() }` 主动复位。

## 附：本次同步修正的测试稳定性问题

- 多个 `waitUntil` 辅助函数超时后直接返回、不抛断言失败，导致异步用例「假通过」；统一在超时后补 `assertTrue("Timed out after ...", predicate())`（涉及 `VaultSyncAndIntegrityTest`、`OnboardingViewModelTest`、`TemplateEditViewModelTest`、`TodayViewModelTest` 等）。
- `TemplateListViewModelTest` 中 `templateStore.changes.first()` 的收集协程改用 `CompletableDeferred` 并在 `finally` 中取消，避免取消时序竞态导致用例偶发挂死/失败。
- `VaultWriteCoordinatorTest` 用 `CompletableDeferred` 显式等待第一个写入进入临界区，替代固定 `delay(20ms)`，消除时序偶发失败。
- `VaultSyncAndIntegrityTest` 改用 `ViewModelStore` 托管 `TodayViewModel` 并在 `tearDown` 中清理，避免测试之间 ViewModel 未清理导致状态串扰。

