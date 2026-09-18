---
name: prismal-agsl
description: Use when the user asks to add, configure, or use PrismalAGSL (com.github.styropyr0:Prismal) — a Jetpack Compose liquid-glass library for Android. Triggers on requests for iOS-style glass surfaces in Compose, backdrop sampling, backdrop blur, edge refraction, chromatic aberration, specular highlights, depth shadow/inset, adaptive luminance, liquid glass buttons/toggles/sliders/progress bars/gradient panels, iOS-style bottom tab bars with a draggable droplet, horizontal camera-mode selectors, ruler/tick selectors, or AGSL RenderEffect glass on API 33+. Also triggers on "Prismal" in an Android/Compose context.
---

# PrismalAGSL — Liquid Glass for Jetpack Compose

PrismalAGSL is the Jetpack Compose successor to the original Prismal (OpenGL ES). It renders iOS-style liquid glass: glass surfaces sample live content behind them, refract it at the edges, and respond to touch with spring physics. It automatically degrades across API levels so you ship one API everywhere.

**Do not confuse with:** the original `styropyr0/Prismal` (View-system, OpenGL ES). Use this one for Compose.

## Requirements

| Requirement | Minimum |
|---|---|
| minSdk | 25 (Android 7.0) |
| compileSdk | 37+ recommended |
| UI toolkit | Jetpack Compose (library uses Compose BOM) |
| Kotlin | **2.2+** (Compose Compiler plugin required) |

> Kotlin 2.2+ is a hard requirement. The library is compiled with Kotlin 2.2.x, and Kotlin metadata is not forward-compatible. Apps on older Kotlin compilers will hit "incompatible Kotlin metadata" errors. The app module must apply `id("org.jetbrains.kotlin.plugin.compose")`.

## Platform tiers (automatic)

Prismal picks a pipeline at runtime. **You normally do not branch on this in app code** — unsupported effects are skipped automatically.

| Tier | API | What you get |
|---|---|---|
| Legacy | 25–30 | Sampled backdrop + frosted surface overlay (`legacyFrostStrength`) |
| Standard | 31–32 | Backdrop blur + color filters via `RenderEffect` |
| Liquid | 33+ | Full AGSL refraction, dispersion, gradient glass, custom runtime shaders |

Capability queries (from `com.styropyr0.prismal.PrismalGlass`):

```kotlin
PrismalGlass.pipeline              // Legacy | Standard | Liquid
PrismalGlass.supportsBackdropBlur  // API 31+
PrismalGlass.supportsRefraction    // API 33+
PrismalGlass.supportsAgslEffects   // API 33+
PrismalGlass.isSupported()         // API 25+