# 📘 android-toolkit

[![](https://jitpack.io/v/UncleSunnyWen/android-toolkit.svg)](https://jitpack.io/#UncleSunnyWen/android-toolkit)

---

## ✨ 简介

**android-toolkit** 是一个轻量、优雅的 Android 工具集，  
为日常开发提供稳定、工程化的基础能力：

- **MoshiUtil**：泛型友好的 JSON 序列化工具
    
- **PreferenceStore**：类型安全的 DataStore 偏好存储封装
    
- **TimberUtil**：自动适配 Debug / Release 的日志系统
    

专注 **可读性、可靠性、长期可维护性**。

---

## 🚀 添加依赖

### 1. **在 `settings.gradle.kts` 添加 JitPack：**

```kotlin
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        maven { url = uri("https://jitpack.io") }
    }
}
```

### 2. **添加依赖：**

```kotlin
dependencies {
    implementation("com.github.UncleSunnyWen:android-toolkit:<version>")
}
```

🔍 **最新版本：**  
[https://jitpack.io/#UncleSunnyWen/android-toolkit](https://jitpack.io/#UncleSunnyWen/android-toolkit)

---

## 📦 模块说明

### 🔹 MoshiUtil — JSON 工具

- 自动处理深度嵌套泛型
    
- API 简洁，无需 TypeToken
    
- `.toJson()` / `.fromJson<T>()` 即可使用
    

示例：

```kotlin
val json = Api(listOf(User("Tom"))).toJson()
val api: Api<List<User>>? = json.fromJson()
```

📘 文档：[`doc/moshi-util.md`](doc/moshi-util.md)

---

## 🔹 PreferenceStore — 类型安全 DataStore

- Kotlin 委托构建 typed preference
    
- 暴露 `get/set/flow` API
    
- 轻量、模块化、可维护
    

示例：

```kotlin
object UserPrefs : PreferenceStore("user") {
    val username by stringPref("username")
    val age by intPref("age", 18)
}
```

📘 文档：[`doc/preference-store.md`](doc/preference-store.md)

---

## 🔹 TimberUtil — 统一日志系统

- Debug：调用点、线程名、长日志分段
    
- Release：仅输出关键日志
    
- 完全兼容 Timber API
    

示例：

```kotlin
Timber.d("User loaded")
Timber.e(e, "Login error")
```

📘 文档：[`doc/timber-util.md`](doc/timber-util.md)

---

## 📜 License

Apache License Version 2.0

---
