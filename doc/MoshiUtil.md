# 📄 MoshiUtil — Kotlin 的泛型安全 JSON 工具

`MoshiUtil` 为 Moshi 提供更自然、泛型友好的 Kotlin 使用方式，适用于 **网络数据解析、本地缓存、DataStore** 等需要可靠 JSON 处理的场景。

重点解决：

- Kotlin 泛型解析复杂
    
- 数据类型嵌套多层不易处理
    
- 异常处理分散、易崩溃
    
- 配置不统一导致多模块行为不一致
    

---

## ✨ 特性

- **泛型安全**：完整捕获 Kotlin 泛型（包含多层嵌套）
    
- **异常安全**：解析失败返回 `null` 并记录日志
    
- **Kotlin 友好**：内置 `KotlinJsonAdapterFactory`
    
- **可扩展**：支持通过 `init()` 注入自定义 Moshi
    
- **API 简洁**：`toJson()` / `fromJson<T>()` 即可完成序列化
    

---

## 📦 安装与配置

### libs.versions.toml

```toml
[versions]
moshi = "1.15.2"
kotlin = "2.2.21"
ksp = "2.2.21-2.0.4"

[libraries]
moshi = { group = "com.squareup.moshi", name = "moshi", version.ref = "moshi" }
moshi-kotlin = { group = "com.squareup.moshi", name = "moshi-kotlin", version.ref = "moshi" }
moshi-adapters = { group = "com.squareup.moshi", name = "moshi-adapters", version.ref = "moshi" }
moshi-kotlin-codegen = { group = "com.squareup.moshi", name = "moshi-kotlin-codegen", version.ref = "moshi" }
```

---

### build.gradle.kts

```kotlin
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)

    // KSP：用于 Moshi Codegen（@JsonClass(generateAdapter = true)）
    alias(libs.plugins.ksp)
}

android {
    kotlin {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_11)

            // 确保 @JsonClass(generateAdapter) 的构造参数能被正确识别
            freeCompilerArgs.add("-Xannotation-default-target=param-property")
        }
    }
}

dependencies {
    implementation(libs.moshi)
    implementation(libs.moshi.kotlin)
    // implementation(libs.moshi.adapters)  // 按需
    ksp(libs.moshi.kotlin.codegen)         // 推荐使用 Moshi Codegen
}
```

---

## 📌 基本用法

### 数据类（推荐启用 Codegen）

```kotlin
@JsonClass(generateAdapter = true)
data class User(val id: Int, val name: String)
```

### 对象 → JSON

```kotlin
val json = user.toJson()
```

### JSON → 对象

```kotlin
val user: User? = json.fromJson()
```

---

## 📌 泛型解析（团队常见结构）

满足 90% 项目的泛型解析场景：**包装结构、列表、分页**。

### 1. 包装结构（典型 API 格式）

```kotlin
@JsonClass(generateAdapter = true)
data class ApiResponse<T>(
    val code: Int,
    val data: T
)

val r1: ApiResponse<User>? = json.fromJson()
```

---

### 2. 列表数据

```kotlin
val r2: ApiResponse<List<User>>? = json.fromJson()
```

---

### 3. 分页结构（常用且不冗余）

```kotlin
@JsonClass(generateAdapter = true)
data class Page<T>(
    val page: Int,
    val list: List<T>
)

val r3: ApiResponse<Page<User>>? = json.fromJson()
```

> 无需构造 `Type`，无需写多层参数化类型，`fromJson<T>()` 会自动捕获泛型结构。

---

## 🔧 自定义 Moshi（按需）

用于多态解析、命名策略、日期格式等复杂项目场景：

```kotlin
val custom = Moshi.Builder()
    .add(MyCustomAdapter())
    .add(KotlinJsonAdapterFactory())
    .build()

MoshiUtil.init(custom)
```

初始化一次，全局生效。

---

## 🧰 手动获取 Adapter（高频或底层场景）

适合 DataStore、自定义缓存、框架层使用：

```kotlin
val type = MoshiUtil.typeOf<ApiResponse<Page<User>>>()
val adapter = MoshiUtil.moshi.adapter<ApiResponse<Page<User>>>(type)
```

适合反复解析相同结构的场景，可缓存 Adapter 以提升性能。

---

## 🌟 Codegen（推荐）与反射对比

|项目|Codegen|反射|
|---|---|---|
|性能|**高**（编译期生成）|较低（运行时反射）|
|稳定性|**更好**，类型错误更早发现|错误可能在运行时才暴露|
|包体积|较小|反射方法数较多|
|适用场景|默认推荐|仅适用于动态模型较多的场景|

一般项目建议统一使用 Codegen。

---

## ⚠️ 行为说明

### fromJson / toJson

捕获所有解析异常，返回 `null` 并记录日志。  
适合作为业务数据的自然降级策略（不会因脏数据导致崩溃）。

### null 安全

- `"null"` → null
    
- 空字符串 → null
    
- JSON 字段中的 null → 安全解析为 null
    

适合网络数据、缓存等不稳定来源。

### adapter(type)

`adapter<T>(typeOf<T>())` 同时需要 `<T>` 与类型信息：

- `<T>` 决定返回的 `JsonAdapter<T>`
    
- `type`（由 `typeOf<T>()` 捕获）用于 Moshi 识别完整泛型结构
    

缺一不可，否则 Kotlin 泛型会丢失信息。

---

## ✔ 推荐实践

- 默认情况下无需调用 `init()`；  
    **仅在需要自定义命名策略、多态、日期格式等行为时，才注入自定义 Moshi。**
    
- 推荐使用 Moshi Codegen，提高性能与稳定性
    
- 对复杂泛型提前构造并缓存 Adapter（适用于 DataStore / 缓存场景）
    
- 避免写入 `"null"` 字符串到 JSON
    
* 避免频繁创建新的 Moshi 实例
    

---
