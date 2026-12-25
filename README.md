# Android OCR Timetable (`android-ocr-timetable`)

**基于 Kotlin + Jetpack Compose + Google ML Kit 的离线 Android 课表与截图 OCR 自动解析应用**  
*Native Android Timetable App with Grid-Line Detection, Multi-Scale Cell OCR, Source-Fingerprint Deduplication & Strict Validation*

[![Kotlin](https://img.shields.io/badge/Kotlin-Android%20API%2026--35-7F52FF?style=flat-square)](#技术栈-tech-stack)
[![Jetpack Compose](https://img.shields.io/badge/UI-Jetpack%20Compose%20Material3-4285F4?style=flat-square)](#核心特性-highlights)
[![ML Kit OCR](https://img.shields.io/badge/OCR-Google%20ML%20Kit%20Chinese-34A853?style=flat-square)](#ocr-识别流水线-ocr-pipeline)
[![License: MIT](https://img.shields.io/badge/License-MIT-10B981?style=flat-square)](LICENSE)

---

## 项目简介 (Overview)

面向高校教务系统网页课表截图的原生离线 Android 课表应用。核心亮点在于不依赖任何云端 OCR 接口，直接在端侧通过**真实表格边线检测 + 单元格去线切片 + 多路图像增强（`OcrBitmapEnhancer`）+ Google ML Kit 中文识别**完成结构化课程解析，并以**来源指纹去重**与**严格事务式校验**避免脏数据写入。

---

## OCR 识别流水线 (OCR Pipeline)

```mermaid
flowchart LR
    IMG["教务系统课表截图"] --> GRID["表格边线检测\nTableGrid 行列定位"]
    GRID --> CELL["逐格裁剪去边线\n支持同格多课 / 三节连堂"]
    CELL --> ENH["OcrBitmapEnhancer\n2x 彩色 / 3x 彩色 / 2.5x 灰度对比\n防 OOM 像素上限约束"]
    ENH --> MLK["Google ML Kit\n离线中文文本识别"]
    MLK --> VAL{"全表完整性校验"}
    VAL -->|"任意有字单元格未完整解析"| REJ["整图拒收并提示重截\n杜绝半张错表落盘"]
    VAL -->|"全部解析通过"| FP["来源指纹去重合并\n保留用户手工微调字段"]
```

---

## 核心特性 (Highlights)

- **离线端侧表格 OCR 导入**：
  - 自动检测表格横纵边线与节次坐标，定位周一至周日及 1–12 节对应区域。
  - `OcrBitmapEnhancer` 针对每个去线单元格自动生成三路增强位图（2× 彩色平滑、3× 彩色平滑、2.5× 灰度轻对比增强），内置 `MAX_OUTPUT_EDGE = 4096` 与 `MAX_OUTPUT_PIXELS = 4,000,000` 内存保护及异常自动 `recycle()`。
  - 正确解析课程名、教师、地点、起止节次、起止周次、单双周及同格多门课/连堂课。
- **来源指纹幂等去重与零脏数据原则**：
  - 导入前展示完整解析预览，支持「追加」或「替换」；每条导入课程绑定来源图像指纹（`importKey`），即使用户事后手动修改颜色、周次或节次，重复追加同一张截图也不会产生重复课程（见 `CourseAppendInstrumentedTest`）。
  - 遇到转拍/严重压缩导致部分单元格无法完整解析时，整图拒绝写入并提示重新截取清晰原图。
- **高密度周视图与自定义体验**：
  - Jetpack Compose Material 3 紧凑 12 节整屏周视图（HorizontalPager 支持 1–19 周平滑切换），按开学日期自动定位当前周。
  - 支持多套作息时间表（冬/夏时制及自定义方案）、同名课程 24 色柔和色板联动、16 种低饱和背景色与相册背景图设置。
  - 全程本地持久化，无联网权限需求。

---

## 技术栈 (Tech Stack)

- **语言与框架**：Kotlin、Jetpack Compose（BOM `2024.12.01`）、Material 3
- **端侧视觉/OCR**：Google ML Kit Chinese Text Recognition (`text-recognition-chinese:16.0.1`)、Android `Canvas` / `ColorMatrix` 图像预处理
- **目标版本**：`compileSdk = 35`、`targetSdk = 35`、`minSdk = 26`（Android 8.0+）、JDK 17

---

## 目录结构 (Project Layout)

```text
android-ocr-timetable/
├── app/
│   ├── build.gradle.kts
│   └── src/
│       ├── main/java/io/github/lucia0327/timetable/
│       │   ├── MainActivity.kt          # Compose UI、状态持久化、表格线检测与 OCR 解析合并引擎
│       │   └── OcrBitmapEnhancer.kt     # 单元格多路缩放与灰度对比增强（含 OOM 边界保护）
│       └── androidTest/java/io/github/lucia0327/timetable/
│           └── CourseAppendInstrumentedTest.kt  # 来源指纹去重、单双周合并与防吞课回归测试
├── gradle/
├── build.gradle.kts
└── settings.gradle.kts
```

---

## 构建与运行 (Build & Run)

使用 Android Studio 打开本目录，或在命令行配置 `ANDROID_HOME` 与 JDK 17 后执行：

```powershell
# 编译调试版 Kotlin 与测试源码
.\gradlew.bat :app:compileDebugKotlin :app:compileDebugAndroidTestKotlin

# 构建 Debug APK
.\gradlew.bat :app:assembleDebug

# 连接真机或模拟器运行去重合并回归测试
.\gradlew.bat :app:connectedDebugAndroidTest
```

> 说明：公开仓库内置的是通用示例课程数据，未包含任何个人真实课表截图或隐私数据。

## License

MIT License. See [LICENSE](LICENSE) for details.
