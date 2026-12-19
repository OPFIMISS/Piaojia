import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..')
const catalogFile = path.join(root, 'tools', 'pighub-catalog.json')
const runtimeFile = path.join(root, 'app', 'src', 'main', 'assets', 'piglet-catalog.js')
const creditsFile = path.join(root, 'app', 'src', 'main', 'assets', 'licenses', 'PigHub.txt')
const catalog = JSON.parse(fs.readFileSync(catalogFile, 'utf8'))
const entries = catalog.entries

if (!Array.isArray(entries) || entries.length !== 346) throw new Error('PigHub catalog must contain 346 entries')
const assets = new Set(), sources = new Set()
for (const [index, entry] of entries.entries()) {
  if (!entry || !/^\d{2,3}\.webp$/.test(entry.asset) || entry.asset !== `${String(index).padStart(2, '0')}.webp`) throw new Error(`invalid asset at ${index}`)
  if (assets.has(entry.asset) || sources.has(entry.source)) throw new Error(`duplicate PigHub entry at ${index}`)
  if (!entry.name || !Array.isArray(entry.dialogue) || entry.dialogue.length !== 3 || !/^https:\/\/pighub\.top\/images\//.test(entry.source)) throw new Error(`invalid PigHub entry at ${index}`)
  assets.add(entry.asset);sources.add(entry.source)
}

const runtime = [
  '// Generated from tools/pighub-catalog.json by tools/update-pighub-catalog.mjs.',
  '// Edit the JSON catalog and rerun the generator instead of editing this file by hand.',
  `const PIGLET_CATALOG=Object.freeze(${JSON.stringify(entries.map(entry => [entry.name, ...entry.dialogue]), null, 2)});`,
  `const PigHubCatalog=Object.freeze({version:${JSON.stringify(catalog.version)},source:${JSON.stringify(catalog.source)},forwardingOnly:true,count:PIGLET_CATALOG.length,entry(index){return PIGLET_CATALOG[index]||null}});`,
  ''
].join('\n')
const credits = [
  '# PigHub 图片转发目录',
  '',
  catalog.usage,
  `原站：${catalog.source}`,
  '原图链接按条目保留，图片版权与使用许可请以原站及各自权利人说明为准。',
  '本地资源编号与票夹收藏编号一致，前 24 个编号兼容旧版本。',
  '',
  `版本 ${catalog.version} · 共 ${entries.length} 张`,
  '',
  ...entries.map((entry, index) => `${String(index + 1).padStart(3, '0')}  ${entry.name}  ${entry.source}`),
  ''
].join('\n')

const checkOnly = process.argv.includes('--check')
for (const entry of entries) {
  if (!fs.existsSync(path.join(root, 'app', 'src', 'main', 'assets', 'pighub', entry.asset))) throw new Error(`missing local image ${entry.asset}`)
}
if (!checkOnly) {
  fs.writeFileSync(runtimeFile, runtime, 'utf8')
  fs.writeFileSync(creditsFile, credits, 'utf8')
}
console.log(`${checkOnly ? 'checked' : 'generated'} ${entries.length} PigHub entries`)


