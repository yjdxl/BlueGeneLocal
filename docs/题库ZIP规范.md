# BlueGeneLocal 题库 ZIP 规范 v2（纯文字版）

BlueGeneLocal 完全离线运行，通过导入题库 ZIP 扩展题目。一个 ZIP 即一个独立题库。
**仅支持纯文字的单选题与多选题**，不支持公式、图片、填空与主观题。

## 1. ZIP 结构

```
your_bank.zip
├── manifest.json     # 必需，题库元信息
└── questions.json    # 必需，题目数组
```

- 两个 JSON 文件均为 **UTF-8** 编码。
- 题干、选项、解析均为纯文字，可用 `\n` 换行，不要包含 HTML 标签或 LaTeX。

## 2. manifest.json

| 字段 | 类型 | 必需 | 说明 |
|---|---|---|---|
| id | string | 是 | 题库唯一标识（字母/数字/中划线）。重复导入同一 id 时可选择**覆盖**或**跳过** |
| name | string | 是 | 题库显示名 |
| version | int | 否 | 版本号，默认 1 |
| description | string | 否 | 题库简介 |
| author | string | 否 | 作者/来源 |

```json
{
  "id": "kaoyan-mayuan-2027",
  "name": "考研马原题库",
  "version": 1,
  "description": "马克思主义基本原理",
  "author": "你的名字"
}
```

## 3. questions.json

JSON 数组，每个元素是一道题：

| 字段 | 类型 | 必需 | 说明 |
|---|---|---|---|
| id | string | 是 | 题号（题库内唯一），答题记录/错题/收藏都以此关联 |
| type | string | 是 | `SINGLE` 单选 / `MULTIPLE` 多选 |
| stem | string | 是 | 题干，纯文字 |
| options | string[] | 是 | 选项数组，按 A、B、C… 顺序 |
| answer | string[] | 是 | 单选如 `["B"]`；多选为全部正确字母如 `["A","C","D"]`，少选/错选均判错 |
| analysis | string | 否 | 解析，纯文字 |

示例：

```json
[
  {
    "id": "q-001",
    "type": "SINGLE",
    "stem": "物质的唯一特性是（ ）",
    "options": ["运动性", "客观实在性", "可知性", "时空性"],
    "answer": ["B"],
    "analysis": "客观实在性是物质的唯一特性。"
  },
  {
    "id": "q-002",
    "type": "MULTIPLE",
    "stem": "实践对认识的决定作用表现在（ ）",
    "options": ["实践是认识的来源", "实践是认识发展的动力", "实践是检验认识真理性的唯一标准", "实践是认识的目的"],
    "answer": ["A", "B", "C", "D"],
    "analysis": "来源、动力、检验标准、目的，缺一不可。"
  }
]
```

## 4. 判分与数据

- 练习模式：单选选中即判并锁定；多选点"确定"后判分。
- 答错自动进入错题本，重练连续答对 2 次自动移出。
- 修改题目内容时请保持 `id` 稳定，否则该题的历史记录（错题/收藏/进度）会失联。
- 随附 `BlueGeneLocal_示例题库.zip` 可直接导入体验，也可用解压软件查看字段写法。
