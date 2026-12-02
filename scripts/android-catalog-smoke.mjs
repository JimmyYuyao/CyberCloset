import assert from 'node:assert/strict'
import { execFileSync } from 'node:child_process'
import { join } from 'node:path'
import { setTimeout } from 'node:timers/promises'

const serial = process.argv[2]
const sdk = process.env.ANDROID_HOME || process.env.ANDROID_SDK_ROOT
const adbName = process.platform === 'win32' ? 'adb.exe' : 'adb'
const adb = sdk ? join(sdk, 'platform-tools', adbName) : adbName
const app = 'com.wardrobe.app'
const treePath = `/data/local/tmp/wardrobe-catalog-${process.pid}.xml`
const name = `ClosetQA${Date.now()}`
const editedName = `${name}Edit`
const run = (...args) => execFileSync(adb, ['-s', serial, ...args], { encoding: 'utf8', timeout: 30_000 })

async function nodes() {
  await setTimeout(240)
  run('shell', 'uiautomator', 'dump', treePath)
  const xml = run('shell', 'cat', treePath)
  return (xml.match(/<node\b[^>]*>/g) ?? []).filter(node => node.includes(`package="${app}"`))
}

function match(node, title) {
  return node.includes(`text="${title}"`) || node.includes(`content-desc="${title}"`)
}

async function find(title, clickable = false, requireEnabled = false) {
  let seen = []
  for (let attempt = 0; attempt < (requireEnabled ? 8 : 4); attempt++) {
    seen = await nodes()
    const candidates = seen.filter(node => match(node, title) && (!requireEnabled || node.includes('enabled="true"')))
    const node = clickable ? candidates.find(value => value.includes('clickable="true"')) ?? candidates[0] : candidates[0]
    if (node) return node
  }
  const labels = seen.flatMap(node => [...node.matchAll(/(?:text|content-desc)="([^"]+)"/g)].map(result => result[1]))
  throw new Error(`界面未找到「${title}」。可见标签 ${[...new Set(labels)].join('、')}`)
}

async function tap(title, requireEnabled = false) {
  const node = await find(title, true, requireEnabled)
  const bounds = node.match(/bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"/)
  assert.ok(bounds, `缺少「${title}」的触控范围`)
  const [, left, top, right, bottom] = bounds.map(Number)
  run('shell', 'input', 'tap', String(Math.floor((left + right) / 2)), String(Math.floor((top + bottom) / 2)))
}

function launch() {
  assert.match(run('shell', 'am', 'start', '-S', '-W', '-n', `${app}/.MainActivity`), /Status: ok/)
}

async function verifyMedia() {
  run('shell', 'pm', 'grant', app, 'android.permission.CAMERA')
  await tap('＋ 添加衣物')
  await tap('＋ 添加照片')
  await tap('拍照')
  await find('将衣物放在画面中央')
  await tap('拍照', true)
  await tap('使用照片')
  await find('照片 1/5')
  await tap('＋ 添加照片')
  await tap('从相册选择')
  const pickerWindow = /photopicker|documentsui|media\.module|providers\.media/i
  let focus = ''
  for (let attempt = 0; attempt < 15; attempt++) {
    const windows = run('shell', 'dumpsys', 'window')
    focus = windows.split('\n').find(line => line.includes('mCurrentFocus')) ?? ''
    if (pickerWindow.test(focus)) break
    await setTimeout(700)
  }
  assert.match(focus, pickerWindow)
  run('shell', 'input', 'keyevent', 'KEYCODE_BACK')
  await find('照片 1/5')
  await tap('‹ 返回')
  await tap('放弃更改')
  await find('我的衣柜')
  console.log('App 内拍照、确认照片、系统选图入口与取消选图通过。')
}

async function verifyCatalog() {
  await tap('＋ 添加衣物')
  await tap('衣物名称 *')
  run('shell', 'input', 'text', name)
  run('shell', 'input', 'keyevent', 'KEYCODE_BACK')
  await tap('种类 · 请选择种类')
  await tap('衬衣')
  await tap('保存衣物')
  await find(name)
  console.log('录入和列表刷新通过。')

  await tap('搜索名称')
  run('shell', 'input', 'text', name.slice(-7))
  run('shell', 'input', 'keyevent', 'KEYCODE_BACK')
  await find(name)
  await find('1 件衣物')
  await tap(name)
  await tap('编辑')
  await tap('衣物名称 *')
  run('shell', 'input', 'keyevent', 'KEYCODE_MOVE_END')
  run('shell', 'input', 'text', 'Edit')
  run('shell', 'input', 'keyevent', 'KEYCODE_BACK')
  await tap('保存衣物')
  await find(editedName)
  await tap('‹ 返回')
  await find(editedName)
  console.log('名称模糊查询、编辑及返回状态通过。')

  await tap('设置')
  await tap('界面风格 · 简洁 ›')
  await tap('哥特')
  await tap('应用风格')
  await find('界面风格 · 哥特 ›')
  launch()
  await find(editedName)
  await tap('设置')
  await find('界面风格 · 哥特 ›')
  await tap('界面风格 · 哥特 ›')
  await tap('简洁')
  await tap('应用风格')
  await tap('衣柜')
  await tap(editedName)
  await tap('删除衣物')
  await find('删除衣物？')
  await tap('取消')
  await find(editedName)
  await tap('删除衣物')
  await find('删除衣物？')
  await tap('确认删除')
  await find('我的衣柜')
  assert.equal((await nodes()).some(node => match(node, editedName)), false)
  console.log('冷启动恢复档案与主题、取消删除和确认删除通过。')
}

try {
  assert.ok(serial?.startsWith('emulator-'), '请显式传入测试模拟器序列号。本测试会创建并删除自己的样例档案。')
  launch()
  if (!process.argv.includes('--media-only')) await verifyCatalog()
  if (process.argv.includes('--media') || process.argv.includes('--media-only')) await verifyMedia()
} catch (error) {
  console.error(`衣柜界面测试失败。${error.message}`)
  process.exitCode = 1
} finally {
  if (serial?.startsWith('emulator-')) run('shell', 'rm', '-f', treePath)
}
