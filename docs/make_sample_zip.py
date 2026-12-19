# -*- coding: utf-8 -*-
"""生成 BlueGeneLocal 示例题库 ZIP（纯文字单选+多选）"""
import zipfile, json, os

OUT = r'C:\Users\Administrator\Desktop\BlueGeneLocal_示例题库.zip'

manifest = {
    "id": "demo-zip",
    "name": "功能演示题库（ZIP导入）",
    "version": 2,
    "description": "演示 ZIP 导入的纯文字示例题库：2 道单选 + 2 道多选",
    "author": "BlueGeneLocal",
}
questions = [
    {
        "id": "demo-001", "type": "SINGLE",
        "stem": "唯物辩证法的实质和核心是（ ）",
        "options": ["对立统一规律", "质量互变规律", "否定之否定规律", "联系和发展"],
        "answer": ["A"],
        "analysis": "对立统一规律（矛盾规律）是唯物辩证法的实质和核心，揭示了事物发展的源泉和动力。",
    },
    {
        "id": "demo-002", "type": "SINGLE",
        "stem": "认识的第二次飞跃是指（ ）",
        "options": ["从感性认识到理性认识", "从理性认识到实践", "从实践到感性认识", "从概念到判断"],
        "answer": ["B"],
        "analysis": "认识运动包括两次飞跃：从感性认识到理性认识是第一次飞跃，从理性认识回到实践是第二次飞跃，第二次飞跃意义更大。",
    },
    {
        "id": "demo-003", "type": "MULTIPLE",
        "stem": "下列属于客观唯心主义观点的有（ ）",
        "options": ["理在事先", "世界是绝对观念的异化", "存在就是被感知", "上帝创造世界"],
        "answer": ["A", "B", "D"],
        "analysis": "“存在就是被感知”是贝克莱的主观唯心主义；其余三项都把某种客观精神（理、绝对观念、上帝）当作世界本原，属于客观唯心主义。",
    },
    {
        "id": "demo-004", "type": "MULTIPLE",
        "stem": "社会基本矛盾包括（ ）",
        "options": ["生产力与生产关系的矛盾", "经济基础与上层建筑的矛盾", "人与自然的矛盾", "个人与他人的矛盾"],
        "answer": ["A", "B"],
        "analysis": "生产力与生产关系、经济基础与上层建筑的矛盾是社会基本矛盾，贯穿人类社会发展始终。",
    },
]

with zipfile.ZipFile(OUT, 'w', zipfile.ZIP_DEFLATED) as z:
    z.writestr('manifest.json', json.dumps(manifest, ensure_ascii=False, indent=2))
    z.writestr('questions.json', json.dumps(questions, ensure_ascii=False, indent=2))
print('示例 ZIP 已生成:', OUT, os.path.getsize(OUT), 'bytes')
