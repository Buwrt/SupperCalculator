#!/usr/bin/env node
/**
 * 构建期把「江山时序」每幅疆域快照烤成 PNG（后续由 bake_atlas_index.py 转 WebP）。
 *
 * 用法：
 *   cd <repo>/app/src/main/assets/atlas
 *   python3 -m http.server 8767 --bind 127.0.0.1 &
 *   node tools/bake_atlas_images.js http://127.0.0.1:8767/index.html /输出目录
 *
 * 为什么不用 file://：这里跑在电脑的 Chromium 上，标准 HTTP origin 与线上语义一致，
 * 和 Android WebView 无关 —— 这一步只负责「出图」，手机端不再需要浏览器。
 *
 * 产物：每幅一张 PNG + plan.json（记录年份/朝代/caption/是否精确命中）。
 * 依赖：puppeteer（npm i puppeteer），或用系统 chromium + executablePath 指定。
 */
const fs = require('fs');
const path = require('path');
const puppeteer = require('puppeteer');

const URL = process.argv[2] || 'http://127.0.0.1:8767/index.html';
const OUT = process.argv[3] || path.resolve(__dirname, '../atlas_png');
const CHROME = process.env.CHROME_PATH || '/usr/local/bin/chromium';
const W = Number(process.env.BAKE_W || 900);
const H = Number(process.env.BAKE_H || 1200);
const WAIT = Number(process.env.BAKE_WAIT || 1000);

const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

(async () => {
  fs.mkdirSync(OUT, { recursive: true });
  const browser = await puppeteer.launch({
    headless: 'new',
    executablePath: CHROME,
    args: ['--no-sandbox', '--disable-dev-shm-usage', `--window-size=${W},${H}`],
  });
  const page = await browser.newPage();
  await page.setViewport({ width: W, height: H, deviceScaleFactor: 1 });
  const pageErrors = [];
  page.on('pageerror', (e) => pageErrors.push(e.message));

  await page.goto(URL, { waitUntil: 'networkidle2', timeout: 60000 });
  await sleep(1200);

  // ---- 1. 枚举全部快照，尽量给出能精确命中它的年份 ----
  const plan = await page.evaluate(() => {
    const a = window.atlasApp;
    if (!a) throw new Error('window.atlasApp 未初始化');
    const seen = new Map();
    const pickYear = (ph, d) =>
      ph.start ?? ph.from ?? ph.year ?? ph.begin ?? ph.since ?? ph.at ?? d.focusYear;

    for (const d of a.dynasties || []) {
      for (const ph of d.phases || []) {
        if (!ph || !ph.snap) continue;
        if (!seen.has(ph.snap)) {
          seen.set(ph.snap, {
            snap: ph.snap,
            year: pickYear(ph, d),
            dynasty: d.key || '',
            caption: ph.caption || ph.note || ph.title || '',
            exact: true,
          });
        }
      }
    }

    // 补齐没被 phases 覆盖的快照（同一年多阶段、后期补丁等）
    const snaps = a.snapshots || {};
    for (const k of Object.keys(snaps)) {
      if (k === 'neighbors' || !k.startsWith('s_')) continue;
      if (seen.has(k)) continue;
      const dk = k.slice(2).split('_')[0];
      const d = (a.dynasties || []).find((x) => x.key === dk);
      seen.set(k, {
        snap: k,
        year: d ? d.focusYear : -403,
        dynasty: dk,
        caption: snaps[k].caption || '',
        exact: false, // 用朝代焦点年兜底，需人工复核
      });
    }
    return [...seen.values()];
  });

  console.log(`快照总数: ${plan.length} | 精确年份 ${plan.filter((x) => x.exact).length} | 兜底 ${plan.filter((x) => !x.exact).length}`);
  fs.writeFileSync(path.join(OUT, 'plan.json'), JSON.stringify(plan, null, 2));

  // ---- 2. 逐幅切换并截图 ----
  const results = [];
  for (let i = 0; i < plan.length; i++) {
    const it = plan[i];
    const info = await page.evaluate(async (it, WAIT) => {
      const a = window.atlasApp;
      a.jumpToYear(it.year);
      await new Promise((r) => setTimeout(r, WAIT));
      // 兜底项：若年份没落到目标快照，直接指定 activeSnapKey 重绘
      if (a.activeSnapKey !== it.snap && a.snapshots && a.snapshots[it.snap]) {
        a.activeSnapKey = it.snap;
        try {
          const cur = a.dynasties[a.dynastyIdx];
          a._renderPolitiesAndPrefectures(cur, a.snapshots[it.snap]);
        } catch (e) { /* 记在 shape 里，由外层发现 */ }
        await new Promise((r) => setTimeout(r, 300));
      }
      const g = document.getElementById('grp-polities');
      return {
        snap: a.activeSnapKey,
        year: a.year,
        shape: g ? g.querySelectorAll('path,polygon').length : 0,
        caption: (a.snapshots && a.snapshots[it.snap] && a.snapshots[it.snap].caption) || '',
      };
    }, it, WAIT);

    const file = path.join(OUT, `${String(i).padStart(3, '0')}_${it.snap}.png`);
    await page.screenshot({ path: file });
    const rec = { ...it, ...info, file: path.basename(file), bytes: fs.statSync(file).size };
    results.push(rec);
    if ((i + 1) % 25 === 0 || i === plan.length - 1) {
      console.log(`  [${i + 1}/${plan.length}] ${it.snap} shape=${info.shape} ${(rec.bytes / 1024).toFixed(0)}KB`);
    }
  }

  fs.writeFileSync(path.join(OUT, 'bake_result.json'), JSON.stringify(results, null, 2));
  const empty = results.filter((r) => r.shape === 0 || r.bytes < 20000);
  console.log(`\n完成 ${results.length} 幅 | 疑似空白 ${empty.length} 幅 | pageerror ${pageErrors.length}`);
  if (empty.length) console.log('  空白:', empty.slice(0, 10).map((x) => x.snap).join(', '));
  if (pageErrors.length) console.log('  错误:', pageErrors.slice(0, 5));
  await browser.close();
})().catch((e) => { console.error(e); process.exit(1); });
