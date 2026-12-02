// 把江山时序的运行时数据导出为 JSON，供 Python 生成 HumanitiesCatalog 条目。
// 只取事实字段与描述文本；两边均为 GPL-3.0，署名保留。
const fs = require('fs'), vm = require('vm'), path = require('path');
const ROOT = '/data/workspace/jiangshan-map';
const win = {};
const ctx = { console, window: win, document: {}, navigator: {}, Math, JSON, Date, Intl,
              Object, Array, String, Number, Boolean };
vm.createContext(ctx);
for (const f of ['js/map_data.js', 'js/lore_core.js', 'js/lore_detail.js']) {
  vm.runInContext(fs.readFileSync(path.join(ROOT, f), 'utf8'), ctx, { filename: f });
}
const L = win.ATLAS_LORE_DATA || {};

// 史源
const works = JSON.parse(fs.readFileSync(path.join(ROOT, 'data/sources/works.json'), 'utf8'));
const sources = {};
for (const f of fs.readdirSync(path.join(ROOT, 'data/sources'))) {
  if (!f.endsWith('.json') || ['works.json', 'baseline.json'].includes(f)) continue;
  const d = JSON.parse(fs.readFileSync(path.join(ROOT, 'data/sources', f), 'utf8'));
  for (const [k, v] of Object.entries(d)) if (Array.isArray(v)) sources[k] = v;
}

const out = {
  dynasty: win.DYNASTY_DATA || [],
  corridors: win.CORRIDOR_DATA || [],
  era: L.CHINESE_ERA_SPANS || [],
  regionalEra: L.REGIONAL_ERA_TRACKS || [],
  passes: L.STRATEGIC_PASSES || [],
  gazetteer: L.PLACE_GAZETTEER || [],
  persons: L.PERSON_PROFILES || [],
  polities: L.POLITY_PROFILES || [],
  landmarks: L.PLACE_LANDMARK_EVENTS || [],
  journeys: L.HISTORICAL_JOURNEYS || [],
  cityLore: L.CITY_LORE || [],
  works, sources,
};
fs.writeFileSync('/tmp/jiangshan_data.json', JSON.stringify(out));
const n = Object.fromEntries(Object.entries(out).map(([k, v]) =>
  [k, Array.isArray(v) ? v.length : Object.keys(v || {}).length]));
console.log('导出完成:', JSON.stringify(n));
