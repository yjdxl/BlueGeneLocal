<p align="center">
  <img src="docs/images/icon.png" width="120" height="120" alt="BlueGeneLocal 图标">
</p>

<h1 align="center">BlueGeneLocal</h1>

<p align="center">开源免费、完全离线的 Android 本地刷题应用</p>

<p align="center">
  <a href="https://github.com/yjdxl/BlueGeneLocal/releases/latest"><img src="https://img.shields.io/github/v/release/yjdxl/BlueGeneLocal?label=Release&color=2E7CF6" alt="最新 Release"></a>
  <img src="https://img.shields.io/badge/Android-12%2B-3DDC84?logo=android&logoColor=white" alt="Android 12+">
  <img src="https://img.shields.io/badge/Kotlin-2.5-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin 2.5">
  <a href="LICENSE"><img src="https://img.shields.io/github/license/yjdxl/BlueGeneLocal?color=2E7CF6" alt="Apache License 2.0"></a>
</p>

开源免费的**本地刷题** Android 应用。**完全离线**，支持导入自定义题库 ZIP，可刷任意科目（考研政治、医学、英语、期末复习……）。
刷题交互借鉴蓝基因，界面采用 **Miuix（HyperOS 风格）**，底部为 **KernelSU 同款液态玻璃导航栏**。同时提供功能一致的 [**网页版 PWA**](https://yjdxl.github.io/BlueGeneLocal/)，iOS、鸿蒙与桌面浏览器打开即用。

## 网页版（在线体验）

无需安装，手机或电脑浏览器直接打开：**[https://yjdxl.github.io/BlueGeneLocal/](https://yjdxl.github.io/BlueGeneLocal/)**

- 尽可能一比一还原 Android 端界面与交互：四 Tab 液态玻璃导航、题库/详情、顺序与随机练习、背题、模拟考试（含限时）、答题卡、收藏、斩题、错题本、我的
- 支持导入题库 ZIP（重复题库可跳过/覆盖）与 Android 兼容的 JSON 备份/恢复
- 所有题库与刷题记录只保存在浏览器本地 IndexedDB，不上传服务器
- 首次加载完成后支持**断网使用**；iPhone 可在 Safari 分享菜单选择「添加到主屏幕」，鸿蒙浏览器可在菜单选择「添加到桌面」
- 网页版源码与本地开发说明见 [`web/README.md`](web/README.md)

## 界面预览

<p align="center">
  <img src="docs/images/screenshot_home.png" width="260" alt="题库首页">
  &nbsp;&nbsp;&nbsp;
  <img src="docs/images/screenshot_answer.png" width="260" alt="答题与解析">
</p>

> 固定高对比度**深色主题**，底部 4 Tab 为液态玻璃导航栏，选中项为可拖动的液态透镜。

## 下载安装

1. 前往 **[Releases](https://github.com/yjdxl/BlueGeneLocal/releases/latest)** 按设备架构下载对应安装包：
   - `BlueGeneLocal_vx.x.x_arm64-v8a.apk`：64 位 ARM，绝大多数现代手机（推荐）
   - `BlueGeneLocal_vx.x.x_armeabi-v7a.apk`：32 位 ARM，较老的 32 位手机
   - `BlueGeneLocal_vx.x.x_x86_64.apk`：64 位 x86，模拟器 / Intel、AMD 设备
   - `BlueGeneLocal_vx.x.x_x86.apk`：32 位 x86，32 位模拟器
   - `BlueGeneLocal_vx.x.x_universal.apk`：包含全部四种架构，不确定该选哪个时使用（体积略大）
2. 手机要求 **Android 12（API 31）及以上**；按提示允许"安装未知来源应用"。
3. 首次安装启动自动内置 **20 道马原示例题**（12 单选 + 8 多选），开箱即刷；删除后不会再自动恢复。
4. 后续版本签名一致，可**直接覆盖安装**升级，数据保留。

> 应用不申请联网权限，完全离线运行；题库、答题记录与备份均保存在本机。

## 功能特性

- **纯文字刷题**：单选题 + 多选题（不含公式、图片、填空与主观题）
- **三种刷题模式**
  - 练习：即做即判，单选选中锁定、多选确认后判分（全对才得分）
  - 模拟考试：选择题量、顺序/随机抽题、可选限时，交卷统一出分
  - 背题：直接显示答案与解析
- **全局选项乱序**：每次冷启动应用，全部题库中的所有单选题、多选题选项都会重新随机乱序（保证与上次顺序不同），避免靠选项位置记答案；正确答案、已保存的作答记录与备份恢复会同步映射到新位置，不影响判分与练习恢复
- **自定义题库 ZIP 导入**：一个 ZIP 一个题库，重复导入可覆盖更新
- **错题本**：答错自动收录，重练**答对 1 次**即自动移出；之后再次答错会重新收录
- **收藏**与**斩题**：重点题收藏；已掌握的题斩掉后不再出现，可恢复
- **进度记忆**：顺序练习记住上次位置，随时继续
- **答题卡**：格子总览当前/已答/答对/答错/未答，点击跳题
- **我的**：题库进度百分比、答题数据**备份与恢复（JSON）**、清空记录、题库管理、一键分享《题库 ZIP 制作规范》

## 自定义题库

题库 ZIP 只需两个文件（根目录）：`manifest.json`（题库信息）+ `questions.json`（题目数组）。

> 注意：App 每次冷启动会全局随机乱序所有选项，**解析中禁止用 A/B/C/D/E 等选项字母或位置指代选项**，请直接写知识点或选项的文字内容。

- **现成题库**：前往 [BlueGeneLocal-QuestionBanks](https://github.com/yjdxl/BlueGeneLocal-QuestionBanks) 的 Releases 下载，例如《中国近现代史纲要·复习指南》
- **完整制作规范**：见 [docs/题库ZIP规范.md](docs/题库ZIP规范.md)，或 Release 附件《题库 ZIP 制作规范》（App 内"我的 → 分享题库 ZIP 制作规范"也可直接分享给他人）
- **示例生成脚本**：[docs/make_sample_zip.py](docs/make_sample_zip.py)（生成 2 单选 + 2 多选的示例 ZIP，可导入体验或解压仿写）

## 界面说明

- 全界面 Miuix 组件，固定使用高对比度**深色主题**（不跟随系统，也不可切换）
- 底部 4 Tab（题库/错题本/收藏/我的）为**液态玻璃导航**：背景采样 + 边缘折射，选中项是液态透镜，**按住可拖动切换**，带速度形变与回弹（移植自 KernelSU 管理器的 `FloatingBottomBar`）
- 四个一级页面**禁止左右滑动切换**，只能通过底部 Tab 栏跳转，或在非首页 Tab 使用系统返回回到题库
- Android 13+ 启用完整玻璃渲染，低版本自动回退为平面导航样式

## 从源码构建

环境：JDK 17+（可用 Android Studio 自带 JBR）、Android SDK（compileSdk 37.2）。

```powershell
# Windows 示例
$env:JAVA_HOME = 'C:\Program Files\Android\Android Studio\jbr'
.\gradlew.bat :app:assembleDebug     # Debug 包
.\gradlew.bat :app:assembleRelease   # Release 包
```

产物：`app/build/outputs/apk/{debug,release}/`。Release 按 ABI 分包，输出 `app-armeabi-v7a-release.apk`、`app-arm64-v8a-release.apk`、`app-x86-release.apk`、`app-x86_64-release.apk` 和 `app-universal-release.apk`。

- Release 签名：在本项目 `signing/` 放置你自己的 `bluegenelocal-release.jks` 与 `keystore.properties`（该目录已 gitignore，**不会也不应提交密钥**）；未配置时请先自行生成签名
- 当前 Release **关闭 R8**（混淆曾引起运行时闪退，待补齐 keep 规则）
- minSdk 31 · targetSdk 37 · compileSdk 37.2

网页版（`web/`）基于 Vite + Vue 3 + TypeScript，构建与测试见 [`web/README.md`](web/README.md)：

```powershell
cd web
npm install --legacy-peer-deps
npm run build     # 输出 web/dist，同时生成离线 sw.js
```

## 项目结构

```text
BlueGeneLocal/
├── app/src/main/java/com/zhangtian1e/bluegenelocal/
│   ├── data/     # Room 数据库、题库导入导出、冷启动选项乱序、内置示例题库
│   ├── ui/       # Compose 界面、主题、液态玻璃导航与交互动效
│   ├── util/     # 通用工具
│   └── MainActivity.kt
├── app/src/main/res/   # 白色双螺旋自适应图标等资源
├── docs/               # 题库 ZIP 规范、示例生成脚本与 README 图片
├── web/                # 网页版静态 PWA（Vite + Vue 3 + TypeScript）
└── tools/              # 辅助脚本
```

## 技术栈

Kotlin 2.5 · Jetpack Compose · [Miuix](https://github.com/compose-miuix-ui/miuix) 0.9.5 · Navigation Compose · Room · kotlinx.serialization
构建：AGP 9（built-in Kotlin）· KSP · Gradle

## 开源许可

本项目以 **[Apache License 2.0](LICENSE)** 开源，可自由使用、修改与再分发（请保留版权与许可声明）。

## 致谢与声明

- 刷题交互灵感来自"蓝基因"App；本项目为独立实现，**未使用其任何品牌素材与题库内容**
- [Miuix](https://github.com/compose-miuix-ui/miuix)（Apache 2.0）：HyperOS 风格组件与玻璃渲染
- [KernelSU](https://github.com/tiann/KernelSU) 管理器 `FloatingBottomBar` 及 [Kyant0/AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass)（均为 Apache 2.0）：液态玻璃导航与透镜效果的实现来源，相关源码保留原始许可注释

---

遇到问题或有改进建议，欢迎提交 [Issue](https://github.com/yjdxl/BlueGeneLocal/issues) 或 Pull Request。