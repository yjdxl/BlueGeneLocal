# -*- coding: utf-8 -*-
"""BlueGeneLocal 启动图标代码渲染器
风格：参考蓝基因「蓝底白字」——蓝色渐变底 + 白色粗体 BGL + 底部装饰线。
输出：自适应图标前景（各 dpi 透明 PNG）+ 桌面预览图。
背景为 res/drawable/ic_launcher_background.xml 渐变，由本脚本一并写入。
"""
from PIL import Image, ImageDraw, ImageFont
import os

RES = r'C:\Users\Administrator\AndroidStudioProjects\BlueGeneLocal\app\src\main\res'
PREVIEW = r'C:\Users\Administrator\Desktop\BlueGeneLocal_图标预览.png'
FONT = r'C:\Windows\Fonts\arialbd.ttf'
DPI = {'mdpi': 108, 'hdpi': 162, 'xhdpi': 216, 'xxhdpi': 324, 'xxxhdpi': 432}

# 蓝基因风格蓝：亮蓝 -> 主蓝 -> 深蓝
C_TOP = (62, 143, 255)
C_MID = (46, 124, 246)
C_BOT = (31, 99, 216)


def draw_foreground(size):
    """透明底：白色 BGL + 底部白色圆角装饰线"""
    img = Image.new('RGBA', (size, size), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    # 字号适配：文本宽度 = 画布 54%
    target_w = size * 0.54
    fontsize = 10
    while True:
        f = ImageFont.truetype(FONT, fontsize)
        bbox = d.textbbox((0, 0), 'BGL', font=f)
        if bbox[2] - bbox[0] >= target_w or fontsize > size:
            break
        fontsize += 2
    w = bbox[2] - bbox[0]
    h = bbox[3] - bbox[1]
    x = (size - w) / 2 - bbox[0]
    y = size * 0.46 - h / 2 - bbox[1]   # 文字中心位于 46% 高度
    d.text((x, y), 'BGL', font=f, fill=(255, 255, 255, 255))
    # 底部装饰线
    lw, lh = size * 0.26, max(2, size * 0.032)
    lx, ly = (size - lw) / 2, size * 0.70
    d.rounded_rectangle([lx, ly, lx + lw, ly + lh], radius=lh / 2, fill=(255, 255, 255, 235))
    return img


def gradient_background(size, radius):
    """对角线蓝渐变 + 圆角（仅用于预览）"""
    bg = Image.new('RGBA', (size, size))
    px = bg.load()
    for yy in range(size):
        for xx in range(size):
            t = (xx + yy) / (2 * size)
            if t < 0.5:
                k = t * 2
                c = tuple(int(C_TOP[i] + (C_MID[i] - C_TOP[i]) * k) for i in range(3))
            else:
                k = (t - 0.5) * 2
                c = tuple(int(C_MID[i] + (C_BOT[i] - C_MID[i]) * k) for i in range(3))
            px[xx, yy] = (*c, 255)
    mask = Image.new('L', (size, size), 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, size, size], radius=radius, fill=255)
    out = Image.new('RGBA', (size, size), (0, 0, 0, 0))
    out.paste(bg, (0, 0), mask)
    return out


def main():
    # 1) 各 dpi 前景
    for dpi, size in DPI.items():
        out_dir = os.path.join(RES, 'drawable-' + dpi)
        os.makedirs(out_dir, exist_ok=True)
        draw_foreground(size).save(os.path.join(out_dir, 'ic_launcher_foreground.png'))
        print('foreground', dpi, size)

    # 2) 渐变背景 XML
    bg_xml = '''<?xml version="1.0" encoding="utf-8"?>
<shape xmlns:android="http://schemas.android.com/apk/res/android" android:shape="rectangle">
    <gradient
        android:angle="135"
        android:startColor="#3E8FFF"
        android:centerColor="#2E7CF6"
        android:endColor="#1F63D8" />
</shape>
'''
    with open(os.path.join(RES, 'drawable', 'ic_launcher_background.xml'), 'w', encoding='utf-8') as f:
        f.write(bg_xml)

    # 3) 旧资源清理：默认 vector 前景与各 dpi 位图（避免覆盖自适应图标）
    fg_vector = os.path.join(RES, 'drawable', 'ic_launcher_foreground.xml')
    if os.path.exists(fg_vector):
        os.remove(fg_vector)
    for dpi in DPI:
        d = os.path.join(RES, 'mipmap-' + dpi)
        if os.path.isdir(d):
            for fn in os.listdir(d):
                if fn.startswith('ic_launcher') and fn.endswith('.webp'):
                    os.remove(os.path.join(d, fn))

    # 4) 桌面预览（圆角图标 + 原始矩形对比）
    size = 512
    preview = gradient_background(size, radius=112)
    fg = draw_foreground(size)
    preview.alpha_composite(fg)
    preview.save(PREVIEW)
    print('预览已保存:', PREVIEW)


if __name__ == '__main__':
    main()
