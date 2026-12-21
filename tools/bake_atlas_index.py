#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
把 bake_atlas_images.js 产出的 PNG 转成 WebP，生成 App 用的 index.json 与总览拼图。

用法：
  python3 tools/bake_atlas_index.py <png目录> <输出目录>

输出：
  <输出目录>/*.webp          每幅压缩图（放进 app/src/main/assets/atlas_img/）
  <输出目录>/index.json       {version, count, items:[{year,dynasty,snap,caption,file,exact}]}
  <输出目录>/总览.png          最多 12 幅的联系表，便于人工抽查

依赖：Pillow
"""
import json, sys
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont, ImageStat

QUALITY = int(__import__('os').environ.get('BAKE_Q', '68'))
WIDTH = int(__import__('os').environ.get('BAKE_WIDTH', '720'))


def main():
    src = Path(sys.argv[1] if len(sys.argv) > 1 else '../atlas_png')
    out = Path(sys.argv[2] if len(sys.argv) > 2 else '../atlas_img')
    out.mkdir(parents=True, exist_ok=True)
    rows = json.loads((src / 'bake_result.json').read_text(encoding='utf-8'))

    items, png_total, webp_total, bad = [], 0, 0, []
    for r in rows:
        p = src / r['file']
        if not p.exists():
            bad.append(r['snap'] + ' (缺文件)'); continue
        im = Image.open(p).convert('RGB')
        png_total += p.stat().st_size
        if im.width != WIDTH:
            im = im.resize((WIDTH, round(im.height * WIDTH / im.width)), Image.LANCZOS)
        w = out / (p.stem + '.webp')
        im.save(w, 'WEBP', quality=QUALITY, method=5)
        webp_total += w.stat().st_size
        # 空白判定用像素方差，不用 grp-polities 的 path 数：
        # 现代中国(s_prc)由省界组渲染，grp-polities 为空但画面完全正常。
        st = ImageStat.Stat(im.resize((100, 133)))
        if w.stat().st_size < 8000 or max(st.stddev) < 3:
            bad.append(r['snap'] + ' (疑似空白)')
        cap = (r.get('caption') or '').strip()
        if not cap:
            cap = f"{r.get('year')} · {r.get('dynasty', '')} 疆域快照 {r['snap']}"
        items.append({
            'year': r.get('year'),
            'dynasty': r.get('dynasty', ''),
            'snap': r['snap'],
            'caption': cap,
            'file': w.name,
            'exact': bool(r.get('exact', True)),
            'shapes': r.get('shape', 0),
        })

    items.sort(key=lambda x: (x['year'] if isinstance(x['year'], (int, float)) else -9999))
    (out / 'index.json').write_text(
        json.dumps({'version': 1, 'count': len(items), 'items': items},
                   ensure_ascii=False, indent=2), encoding='utf-8')

    print(f'  {len(items)} 幅 | PNG {png_total/1024/1024:.1f} MB → WebP {webp_total/1024/1024:.1f} MB '
          f'(q{QUALITY}, {WIDTH}px)')
    print(f'  单幅均值 {webp_total/max(1,len(items))/1024:.0f} KB')
    print(f'  疑似异常 {len(bad)} 幅', bad[:8])

    # 总览拼图：均匀抽样最多 12 幅
    picks = items[::max(1, len(items)//12)][:12]
    cw, ch, bar = WIDTH//2, round(WIDTH*0.62), 26
    cols = 4
    rows_n = (len(picks)+cols-1)//cols
    sheet = Image.new('RGB', (cw*cols, (ch+bar)*rows_n), (246, 242, 232))
    d = ImageDraw.Draw(sheet)
    try:
        font = ImageFont.truetype('/usr/share/fonts/truetype/wqy/wqy-microhei.ttc', 15)
    except Exception:
        font = ImageFont.load_default()
    for i, it in enumerate(picks):
        im = Image.open(out / it['file']).convert('RGB').resize((cw, ch), Image.LANCZOS)
        x, y = (i % cols)*cw, (i // cols)*(ch+bar)
        sheet.paste(im, (x, y+bar))
        d.rectangle((x, y, x+cw, y+bar), fill=(38, 52, 58))
        label = f"{it['year']} · {it['caption'][:16]}"
        d.text((x+6, y+5), label, fill=(255, 255, 255), font=font)
    sheet.save(out / '总览.png')
    print(f'  总览拼图: {out / "总览.png"}')

    if bad:
        print('  ⚠ 请先复核上述异常幅再入库')
        sys.exit(1)


if __name__ == '__main__':
    main()
