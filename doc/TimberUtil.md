# 📄 **TimberUtil — Android 日志系统统一封装（Debug / Release 自动切换）**

`TimberUtil` 为 Timber 提供了一套统一的初始化入口，自动根据构建类型选择不同日志树，适合 **多模块项目、调试开发、线上监控、崩溃分析** 的场景。

它新增了两套日志树：

- **DebugTree**：开发环境专用，更易读的调试日志输出
    
- **ReleaseTree**：生产环境安全模式，只输出警告 & 错误
    

---

# 🧩 安装与配置

### `libs.versions.toml`

```toml
[versions]
timber = "5.0.1"

[libraries]
timber = { group = "com.jakewharton.timber", name = "timber", version.ref = "timber" }
```

### Module 中引用

```kotlin
dependencies {
    implementation(libs.timber)
}
```

---

# 🔧 初始化（必须）

在 `Application` 中初始化：

```kotlin
class MyApp : Application() {
    override fun onCreate() {
        super.onCreate()
        TimberUtil.init(BuildConfig.DEBUG)
    }
}
```

初始化行为：

|BuildConfig.DEBUG|使用日志树|日志输出特性|
|---|---|---|
|true|DebugTree|全量日志 + 调用点定位|
|false|ReleaseTree|仅 WARN、ERROR|

---

# ✨ 功能总览

## 🟦 DebugTree（开发环境）

- 解析真实调用点（类、方法、行号）
    
- 显示线程名
    
- 自动分段超长日志（安全避开 Android 限制）
    
- Throwable 堆栈格式化（最大深度限制）
    
- 更易读的调试输出格式
    

**示例输出：**

```
[main] LoginViewModel.login(LoginViewModel.kt:42) | Login start
```

---

## 🟥 ReleaseTree（生产环境）

- 仅记录 `WARN` 和 `ERROR`
    
- 不显示调用点，避免泄露代码结构
    
- Throwable 使用 Android 官方格式（compact）
    
- 输出可集成 Crash Reporter、Analytics
    

**示例输出：**

```
W/App: Network timeout
E/App: Login failed
```

---

# 📌 基础使用

```kotlin
Timber.d("User loaded: $user")
Timber.i("Start sync job")
Timber.w("Slow API: %d ms", cost)
Timber.e(exception, "Login failed")
```

指定业务模块 tag：

```kotlin
Timber.tag("Network").d("GET /profile")
Timber.tag("Repo").i("Cache hit")
```

---

# 🧠 DebugTree 工作机制

### 🔍 1. 解析真实调用点

通过扫描线程 stacktrace，排除以下前缀：

- `android.*`
    
- `java.*`
    
- `kotlin.*`
    
- `sun.*`
    
- Timber 自身类
    
- DebugTree 类本身
    

最终找到用户代码的第一帧（调用者）。

---

### 📏 2. Android 日志长度限制说明（准确版）

Android 的 log buffer 对 **单条日志** 有长度限制：

- **约 4,000 字符（每条 message 限制）**
    
- 若超出，系统可能截断后半部分
    
- 各 ROM / API 存在差异
    

DebugTree 提供自动分段输出功能：

- 优先按换行切割，保持格式整洁
    
- 每段添加 `[1/3]` 形式的序号
    
- 确保完整日志不被丢失
    

示例：

```kotlin
Timber.d(bigJsonString)
```

会自动输出：

```
[1/4] { large json part }
[2/4] ...
[3/4] ...
[4/4] ...
```

---

### 🗂 3. Throwable 处理策略

采用：

- `StringWriter` 捕获完整堆栈
    
- 最大显示 20 行（可配置）
    
- 超过部分用 "… (X more lines)" 表示
    

输出简洁又不丢关键信息。

---

# 🔒 ReleaseTree 行为说明

## 仅输出 Warning & Error

```kotlin
override fun isLoggable(tag, priority) =
    priority >= Log.WARN
```

## 隐藏调用点

避免泄露内部类名、行号、结构。

## 可集成 CrashReporter

例如：

```kotlin
override fun log(priority: Int, tag: String?, message: String, t: Throwable?) {
    super.log(priority, tag, message, t)

    if (priority >= Log.ERROR && t != null) {
        CrashReporter.logException(t)
    }
}
```

---

# 📚 Debug vs Release 行为对比

|功能|DebugTree|ReleaseTree|
|---|---|---|
|日志等级|全等级（VERBOSE ~ ERROR）|仅 WARN / ERROR|
|调用点|✔ 显示|✘ 不显示|
|线程名|✔ 显示|✘|
|长日志分段|✔ 自动分段|✘ 由系统决定|
|Throwable 格式|自定义 + 深度限制|`Log.getStackTraceString()`|
|线上安全性|中|高（不会泄漏代码结构）|
|可扩展|✔ CrashReporter、过滤器|✔ 上报结合|

---

# ⚙ 高阶用法

## 自定义日志树（扩展示例）

```kotlin
class AnalyticsTree : Timber.Tree() {
    override fun log(priority: Int, tag: String?, message: String, t: Throwable?) {
        Analytics.trackLog(priority, tag, message)
    }
}
```

植入：

```kotlin
Timber.plant(AnalyticsTree())
```

---

# ✔ 最佳实践

- 使用统一入口 `TimberUtil.init()`，避免多模块重复初始化
    
- DebugTree 仅用于开发环境（避免泄露调用点与逻辑）
    
- Release 版本推荐接入 CrashReporter
    
- 长日志输出建议使用 Timber（自动处理分段）
    
- 多模块项目推荐使用业务 Tag 便于排查
    

---

# 📘 结语

`TimberUtil` 通过极少代码，实现：

- **更清晰的 Debug 日志**
    
- **更安全的 Release 日志**
    
- **更统一的多模块日志基础设施**
    
