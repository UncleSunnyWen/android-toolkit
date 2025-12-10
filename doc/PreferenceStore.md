# 📄 **PreferenceStore — 类型安全的 DataStore Preferences 高级封装**

`PreferenceStore` 是基于 **Android DataStore Preferences** 的高级封装，提供：

- **类型安全**（string/int/boolean/long/float/double/stringSet）
    
- **高性能、单实例 DataStore 缓存（线程安全）**
    
- **通过委托语法极简访问**
    
- **Flow 监听支持**
    
- **批量写入 / 清空 / 多键删除**
    
- **默认值机制（defaultValue）**
    
- **自动处理 IOException**
    

适用于：**设置页、登录状态、用户偏好、本地缓存、小模块化 Key-Value 存储方案**。

---

# 🧩 安装与配置

### `libs.versions.toml`

```toml
[versions]
dataStore = "1.2.0"

[libraries]
datastore-preferences = { group = "androidx.datastore", name = "datastore-preferences", version.ref = "dataStore" }
```

### Module `build.gradle.kts`

```kotlin
dependencies {
    implementation(libs.datastore.preferences)
}
```

---

# 🔧 初始化（必须）

在 `Application` 中初始化：

```kotlin
class MyApp : Application() {
    override fun onCreate() {
        super.onCreate()
        PreferenceStore.init(this)
    }
}
```

> ⚠️ 必须调用一次，否则第一次访问会抛异常。

---

# 🏗️ 定义你的偏好仓库（推荐用 object）

```kotlin
object UserPrefs : PreferenceStore("user_prefs") {

    // String
    val username by stringPref("username")

    // Boolean
    val isLogin by booleanPref("is_login", false)

    // Int
    val age by intPref("age", 18)

    // Double
    val balance by doublePref("balance", 0.0)

    // Set<String>
    val tags by stringSetPref("tags", emptySet())
}
```

特性：

- 每个 key 对应一个 `Preference<T>`
    
- 通过 Kotlin 委托生成
    
- 每个 key 都是 **单例实例缓存**（不会重复创建）
    

---

# 📝 Default 值行为规则（重要）

|情况|`get()` 返回|`flow` 发出的值|
|---|---|---|
|key 不存在 / 被 remove|defaultValue|defaultValue|
|defaultValue = null|null|null|
|defaultValue 有值|非空（永远不会 null）|非空（永远不会 null）|

示例：

```kotlin
val username by stringPref("username")             // 未设置 → null
val isLogin by booleanPref("is_login", false)      // 未设置 → false
```

---

# ✨ 基本使用

## 📌 写入值

```kotlin
UserPrefs.username.set("Tom")
UserPrefs.tags.set(setOf("vip", "beta"))
```

## 📌 删除值

`set(null)` 与 `remove()` 等效：

```kotlin
UserPrefs.username.set(null)
UserPrefs.username.remove()
```

## 📌 读取值

```kotlin
val name = UserPrefs.username.get()
val login = UserPrefs.isLogin.get()
```

---

# 🔄 Flow 监听（UI 推荐使用）

## 监听单字段变化

```kotlin
UserPrefs.username.flow.collect { name ->
    println("Current name = $name")
}
```

## combine 多字段

```kotlin
combine(
    UserPrefs.username.flow,
    UserPrefs.age.flow,
    UserPrefs.balance.flow
) { name, age, money ->
    Triple(name, age, money)
}.collect { (name, age, money) ->
    println("$name, $age, $money")
}
```

## 监听整个 preferences 文件

```kotlin
UserPrefs.data.collect { prefs ->
    prefs.asMap().forEach { (key, value) ->
        println("${key.name} = $value")
    }
}
```

---

# 🧺 批量编辑（事务写入）

`edit {}` 支持一次编辑多个 key：

```kotlin
UserPrefs.edit { prefs ->
    prefs[UserPrefs.username] = "Mike"
    prefs[UserPrefs.age] = 20
    prefs.remove(UserPrefs.tags)
}
```

---

# 🧹 清空文件

```kotlin
UserPrefs.clear()
```

适用于登出 / 数据重置场景。

---

# 📦 多文件管理（推荐）

按业务拆分：

```kotlin
object AppPrefs : PreferenceStore("app")
object UserPrefs : PreferenceStore("user")
object SettingsPrefs : PreferenceStore("settings")
```

彼此互不影响。

---

# 🔠 支持的类型

- `String`
    
- `Int`
    
- `Boolean`
    
- `Long`
    
- `Float`
    
- `Double`
    
- `Set<String>`
    

> ⚠️ 如果你需要 **自定义类型 / JSON 结构**，可通过 MoshiUtil 做扩展。

---

# 🚀 高阶用法示例

## 构建 UI State（MVVM 场景）

```kotlin
UserPrefs.data
    .map { prefs ->
        UserState(
            name = prefs[UserPrefs.username],
            age = prefs[UserPrefs.age],
            login = prefs[UserPrefs.isLogin],
        )
    }
    .collect { state -> render(state) }
```

---

## 动态生成设置页

```kotlin
UserPrefs.data
    .map { prefs -> prefs.asMap().mapKeys { it.key.name } }
    .collect(::renderSettings)
```

---

# ✔ 最佳实践（官方建议）

- **在 Application 中初始化（必须）**
    
- **按业务拆分多个 PreferenceStore 文件**
    
- **UI 层推荐使用 Flow，而不是 get()**
    
- **关键 UI 字段请提供默认值（defaultValue）**
    
- **尽量使用批量 edit{} 提高性能**
    

---
