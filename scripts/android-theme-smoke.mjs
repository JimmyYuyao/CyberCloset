import assert from 'node:assert/strict'
import { execFileSync } from 'node:child_process'
import { mkdirSync, writeFileSync } from 'node:fs'
import { join } from 'node:path'
import { setTimeout as wait } from 'node:timers/promises'

const [, , serial, output = '.local-tools/wardrobe-theme-runtime'] = process.argv
assert.match(serial ?? '', /^emulator-\d+$/, '请使用装有二十件 QA 样衣的专用模拟器')
const sdk = process.env.ANDROID_HOME || process.env.ANDROID_SDK_ROOT
const executable = process.platform === 'win32' ? 'adb.exe' : 'adb'
const adb = sdk ? join(sdk, 'platform-tools', executable) : executable
const app = 'com.wardrobe.app'
const treePath = '/data/local/tmp/wardrobe-theme-' + process.pid + '.xml'
const themeOptions = [['简洁','simple'],['可爱','cute'],['华丽欧式','europe'],['动漫','anime'],['哥特','gothic']]
const run = (...args) => execFileSync(adb, ['-s', serial, ...args], { timeout: 30000 })
const shell = (...args) => run('shell', ...args).toString('utf8')
const matches = (node, text) => node.includes('text="' + text + '"') || node.includes('content-desc="' + text + '"')
const screenshot = name => writeFileSync(join(output, name + '.png'), run('exec-out', 'screencap', '-p'))
function bounds(node) {
  const [,left,top,right,bottom] = node.match(/bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"/).map(Number)
  return { left, top, right, bottom }
}
async function tree() {
  for (let attempt = 0; attempt < 5; attempt++) {
    shell('rm', '-f', treePath)
    if (!shell('uiautomator', 'dump', treePath).includes('dumped to')) continue
    const xml = shell('cat', treePath)
    const nodes = (xml.match(/<node\b[^>]*>/g) ?? []).filter(node => node.includes('package="' + app + '"'))
    if (nodes.length) return nodes
    await wait(250)
  }
  throw Error('无法读取当前衣柜页面')
}
async function control(labels, click = false) {
  const options = Array.isArray(labels) ? labels : [labels]
  for (let attempt = 0; attempt < 5; attempt++) {
    const results = (await tree()).filter(node => options.some(label => matches(node, label)))
    const node = results.find(candidate => candidate.includes('clickable="true"')) ?? results[0]
    if (node) {
      if (click) {
        const { left, top, right, bottom } = bounds(node)
        shell('input','tap',String(Math.floor((left+right)/2)),String(Math.floor((top+bottom)/2)))
      }
      return node
    }
  }
  throw Error('未找到「' + options.join('、') + '」')
}

function launch() {
  assert.match(shell('am','start','-S','-W','-n',app+'/.MainActivity'), /Status: ok/)
}
async function searchSamples() {
  await control('搜索名称', true)
  shell('input','text','QA')
  shell('input','keyevent','KEYCODE_BACK')
  await control('20 件衣物')
}
function covers(nodes) {
  return nodes.flatMap(node => {
    const match = node.match(/content-desc="([^"]+ QA)的封面"/)
    return match ? [{name:match[1], ...bounds(node)}] : []
  })
}
async function row(expected) {
  let measured = 0
  for (let attempt = 0; attempt < 5; attempt++) {
    const items = covers(await tree())
    const first = items.filter(card => card.top === Math.min(...items.map(item => item.top)))
    measured = first.length
    if (measured && (expected === undefined || measured === expected)) return { items, first }
  }
  assert.fail('首行实际 ' + measured + ' 列，预期 ' + expected + ' 列')
}
async function scrollAll(items) {
  const seen = new Set(items.map(card => card.name))
  const { x, y } = dimensions(shell('wm','size'))
  for (let attempt = 0; attempt < 15 && seen.size < 20; attempt++) {
    shell('input','swipe',String(Math.floor(x/2)),String(Math.floor(y*0.81)),
      String(Math.floor(x/2)),String(Math.floor(y*0.39)),'420')
    for (const card of covers(await tree())) seen.add(card.name)
  }
  assert.equal(seen.size, 20)
}
function dimensions(text) {
  const match = text.match(/Override size: (\d+)x(\d+)/) ?? text.match(/Physical size: (\d+)x(\d+)/)
  return { x: Number(match[1]), y: Number(match[2]) }
}
async function setTheme(theme) {
  await control('设置', true)
  const rowLabel = themeOptions.map(([title]) => '界面风格 · ' + title + ' ›')
  await control(rowLabel, true)
  await control([theme, theme + ' · 已选'], true)
  await control('应用风格', true)
  await control('界面风格 · ' + theme + ' ›')
  await control('衣柜', true)
  await control('20 件衣物')
}

mkdirSync(output, { recursive: true })
const overrideSize = shell('wm','size').match(/Override size: (\d+x\d+)/)?.[1]
const initialScale = shell('settings','get','system','font_scale').trim()
const settingsLabels = themeOptions.map(([theme]) => '界面风格 · ' + theme + ' ›')
let initialPreference
let initialTheme
let activeTheme
try {
  launch()
  await searchSamples()
  initialPreference = (await row()).first.length
  if (process.env.WARDROBE_EXPECT_DEFAULT_COLUMNS === '1') assert.equal(initialPreference, 3)
  assert.ok([2,3].includes(initialPreference), '基准雷电视口应支持两列或三列')
  await control('设置', true)
  const themeNode = await control(settingsLabels)
  initialTheme = themeOptions.find(([theme]) => matches(themeNode, '界面风格 · ' + theme + ' ›'))[0]
  activeTheme = initialTheme
  await control('衣柜', true)

  await control('两列', true)
  const two = await row(2)
  screenshot('two-columns-450dp')
  await scrollAll(two.items)
  launch()
  await searchSamples()
  await row(2)
  await control('三列', true)
  const three = await row(3)
  assert.equal(two.first[0].name,three.first[0].name)
  screenshot('three-columns-450dp')
  await scrollAll(three.items)
  launch()
  await searchSamples()
  await row(3)
  await control(three.first[0].name,true)
  await control('衣物详情')
  await control(three.first[0].name + '，第 1 张照片')
  screenshot('garment-detail')
  await control('‹ 返回',true)
  console.log('450dp：两列及三列均实际浏览全部 20 件，列数支持重启恢复，单品详情通过。')

  for (const [theme,key] of themeOptions) {
    await setTheme(theme)
    activeTheme = theme
    assert.equal((await row(3)).first[0].name, three.first[0].name)
    screenshot('theme-' + key)
  }
  await control('分类',true)
  await control('衬衣')
  const categoryNodes = await tree()
  assert.equal(categoryNodes.filter(node => matches(node,'衬衣') && node.includes('clickable="true"')).length,1)
  screenshot('gothic-category')
  await control('衬衣',true)
  await control('管理种类')
  await control('‹ 返回',true)
  await control('衣柜',true)
  console.log('五套主题、主题内保留结果、单一分类标签及管理页通过。')

  for (const width of [360,390]) {
    shell('wm','size',String(width*2)+'x1600')
    launch()
    await searchSamples()
    await row(3)
    screenshot('three-columns-' + width + 'dp')
  }
  shell('wm','size','640x1280')
  shell('settings','put','system','font_scale','1.4')
  launch()
  await searchSamples()
  await row(2)
  await control('已适配为 2 列')
  screenshot('narrow-large-text')
  await control('＋ 添加衣物',true)
  await control('保存衣物')
  screenshot('narrow-editor')
  console.log('360dp 和 390dp 三列，320dp 的 1.4 倍字号自动两列，保存栏可见。')
} finally {
  shell('wm','size',overrideSize ?? 'reset')
  if (initialScale === 'null') shell('settings','delete','system','font_scale')
  else shell('settings','put','system','font_scale',initialScale)
  launch()
  await searchSamples()
  if (initialTheme && activeTheme !== initialTheme) await setTheme(initialTheme)
  if (initialPreference === 2 || initialPreference === 3) {
    await control(initialPreference === 2 ? '两列' : '三列',true)
    await row(initialPreference)
  }
  shell('rm','-f',treePath)
}
