# BlueGeneLocal

开源免费的**本地刷题** Android 应用。**完全离线**，支持导入自定义题库 ZIP，可刷任意科目（考研政治、医学、英语、期末复习……）。
刷题交互借鉴蓝基因，界面采用 **Miuix（HyperOS 风格）**，底部为 **KernelSU 同款液态玻璃导航栏**。

## 下载安装

1. 前往 **[Releases](../../releases/latest)** 按设备架构下载对应安装包：
   - `BlueGeneLocal_vx.x.x_arm64-v8a.apk`：64 位 ARM，绝大多数现代手机（推荐）
   - `BlueGeneLocal_vx.x.x_armeabi-v7a.apk`：32 位 ARM，较老的 32 位手机
   - `BlueGeneLocal_vx.x.x_x86_64.apk`：64 位 x86，模拟器 / Intel、AMD 设备
   - `BlueGeneLocal_vx.x.x_x86.apk`：32 位 x86，32 位模拟器
   - `BlueGeneLocal_vx.x.x_universal.apk`：包含全部四种架构，不确定该选哪个时使用（体积略大）
2. 手机要求 **Android 12（API 31）及以上**；按提示允许"安装未知来源应用"。
3. 首次安装启动自动内置 **20 道马原示例题**，开箱即刷；删除后不会再自动恢复。
4. 后续版本签名一致，可**直接覆盖安装**升级，数据保留。

> 应用完全离线，不请求联网权限之外的任何数据上传；题库、答题记录均保存在本机。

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

- 完整制作规范：见 [docs/题库ZIP规范.md](docs/题库ZIP规范.md)，或 Release 附件《题库 ZIP 制作规范》（App 内"我的 → 分享题库 ZIP 制作规范"也可直接分享给他人）
- 示例包：Release 附件 `BlueGeneLocal_sample_bank.zip`（2 单选 + 2 多选），可导入体验、可解压仿写
- 生成脚本：[docs/make_sample_zip.py](docs/make_sample_zip.py)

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

## 技术栈

Kotlin 2.5 · Jetpack Compose · [Miuix](https://github.com/compose-miuix-ui/miuix) 0.9.5 · Navigation Compose · Room · kotlinx.serialization
构建：AGP 9（built-in Kotlin）· KSP · Gradle

## 开源许可

本项目以 **[Apache License 2.0](LICENSE)** 开源，可自由使用、修改与再分发（请保留版权与许可声明）。

## 致谢与声明

- 刷题交互灵感来自"蓝基因"App；本项目为独立实现，**未使用其任何品牌素材与题库内容**
- [Miuix](https://github.com/compose-miuix-ui/miuix)（Apache 2.0）：HyperOS 风格组件与玻璃渲染
- [KernelSU](https://github.com/tiann/KernelSU) 管理器 `FloatingBottomBar` 及 [Kyant0/AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass)（均为 Apache 2.0）：液态玻璃导航与透镜效果的实现来源，相关源码保留原始许可注释
