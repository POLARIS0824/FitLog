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
