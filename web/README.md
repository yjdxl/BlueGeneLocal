# BlueGeneLocal Web（静态 PWA）

面向 iOS Safari、鸿蒙浏览器与桌面浏览器的 BlueGeneLocal 网页版，尽可能一比一还原 Android 刷题 App 的界面与交互。所有题库、刷题记录都保存在浏览器本地 IndexedDB，不上传服务器；首次加载完成后断网也能正常打开、导入题库和刷题。

## 本地运行

```powershell
cd web
npm install --legacy-peer-deps
npm run dev       # http://127.0.0.1:5173/
```

生产构建与本地预览：

```powershell
npm run build     # 类型检查 + 构建 dist/，同时生成离线 sw.js
npm run preview   # http://127.0.0.1:4173/
```

> `npm run build` 会自动扫描 `dist/` 并把全部静态资源写入 `sw.js` 预缓存清单；部署时必须通过 HTTPS 或 localhost 访问，Service Worker 才会生效。资源与接口全部使用相对路径，可直接部署在域名根目录或任意子路径（如 GitHub Pages 的 `/BlueGeneLocal/`）。

## 部署到 GitHub Pages

仓库已通过 `gh-pages` 分支发布，在线地址：**https://yjdxl.github.io/BlueGeneLocal/** 。

更新线上网页版时，在 `web/` 目录执行：

```powershell
npm run deploy:pages   # 构建并强制推送 web/dist 到 gh-pages 分支
```

仓库 Settings → Pages 的 Source 需设置为 `gh-pages` 分支根目录（`/`）。脚本会自动写入 `.nojekyll`，避免 GitHub Pages 对静态资源做 Jekyll 处理。

## 测试

```powershell
npm test          # Vitest：选项判分、乱序映射、备份文本重定位、ZIP 解析
```

以下脚本基于 `playwright-core` 与本机 Chrome，用于端到端验证（非必跑）：

```powershell
node scripts/smoke.mjs           # 首屏、Service Worker 预缓存
node scripts/e2e.mjs             # 导入题库、练习/多选/背题/考试、答题卡、错题/收藏/我的、离线重载
node scripts/interactions.mjs    # 滑动切题、错题重练移出、备份/清空/恢复、删除题库
node scripts/timed-exam.mjs      # 限时考试到点自动交卷
node scripts/shuffle-check.mjs   # 冷启动选项乱序与历史作答文本重映射
```

## 已实现功能

- **题库**：内置 20 题马原示例题库；支持导入规范 ZIP（根目录 `manifest.json` + `questions.json`），重复题库弹窗选择「跳过 / 覆盖导入」；显示刷题进度与上次刷题位置。
- **题库详情**：顺序练习（可从上次进度继续）、随机练习、背题模式、模拟考试组卷（题量、随机/顺序出题、限时与分钟数校验）、已斩题目列表与恢复、删除题库。
- **答题页**：左右滑动或按钮切题、答题卡面板（当前/已答/答对/答错/未答）、收藏、斩题（顺序/随机练习中即时移出）、单选点击即判、多选点击确定后判分、练习解析即时展开、背题直接看答案。
- **考试**：交卷前确认（统计已作答数量）、到点自动交卷、统一判分、成绩与用时、错题回顾、查看全部题目解析（错题复习模式）、错题自动加入错题本。
- **错题本与收藏**：错题按题库分组、可重练，答对 1 次移出；收藏按题库分组，可进入背题模式或取消收藏。
- **我的**：题库进度与删除题库、备份答题数据（JSON，兼容 Android 备份格式并可恢复）、分享题库 ZIP 制作规范（MD）、清空全部刷题记录（保留题库/收藏/斩题）、离线与安装提示。
- **离线与冷启动**：生产构建生成自定义 Service Worker 预缓存全部静态资源；每次冷启动对所有选项数 ≥ 2 的题目重新乱序（保证与上次顺序不同），同步重映射答案字母与历史作答记录；刷新后恢复当前练习的判分状态。

## 与 Android 端的主要行为对齐

- 固定深色主题（`#121212` / `#4DA3FF`），最大宽度 480px 居中，移动端全屏并适配安全区。
- 四 Tab 底部液态玻璃导航（题库 / 错题本 / 收藏 / 我的），可按住拖动切换。
- 练习顺序模式进入时从 `lastIndex + 1` 开始并持续保存最近题目位置；错题重练不恢复上一轮判分。
- 交卷统一判分，未答按答错处理并写入错题本；成绩 `floor(答对 × 100 / 总题数)`。
- 备份 JSON 字段：`app / version / exportedAt / records / wrongs / favorites / slashed / progress`；恢复时先清空并校验，再按 `selectedTexts` 重新定位到当前（可能已乱序）的选项。
- 删除题库只删除题库与题目，历史记录保留；清空记录保留题库、收藏和斩题标记；示例题库删除后刷新不会复活。

## 目录结构

```
web/
├─ public/                manifest、图标、题库 ZIP 规范
├─ src/
│  ├─ components/         AppBar、GlassNav、OptionCard、AnswerCard、弹窗与抽屉等
│  ├─ lib/                纯逻辑、示例题库、IndexedDB、ZIP 导入、状态仓库、PWA 注册
│  ├─ views/              TabShell、题库列表/详情、答题页、错题本、收藏、我的、考试结果
│  ├─ App.vue / router.ts / style.css / main.ts
├─ tests/                 Vitest 单元测试
├─ scripts/               端到端验证脚本
└─ vite.config.ts         Vite 配置 + 构建时生成离线 Service Worker
```