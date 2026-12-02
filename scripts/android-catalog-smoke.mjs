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
  const titles = Array.isArray(title) ? title : [title]
  let seen = []
  for (let attempt = 0; attempt < (requireEnabled ? 8 : 4); attempt++) {
    seen = await nodes()
    const candidates = seen.filter(node => titles.some(value => match(node, value)) && (!requireEnabled || node.includes('enabled="true"')))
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
  await tap(['添加第一件衣物', '＋ 添加衣物'])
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
  for (let depth = 0; depth < 5 && pickerWindow.test(focus); depth++) {
    run('shell', 'input', 'keyevent', 'KEYCODE_BACK')
    await setTimeout(450)
    focus = run('shell', 'dumpsys', 'window').split('\n').find(line => line.includes('mCurrentFocus')) ?? ''
  }
  assert.doesNotMatch(focus, pickerWindow)
  await find('照片 1/5')
  await tap('查看照片')
  await find('设为封面')
  await find('移除照片')
  await tap('‹ 返回')
  await find('照片 1/5')
  const photoName = `${name}Photo`
  await tap('衣物名称 *')
  run('shell', 'input', 'text', photoName)
  run('shell', 'input', 'keyevent', 'KEYCODE_BACK')
  await tap('种类 · 请选择种类')
  await tap('衬衣')
  await tap('保存衣物')
  await find(photoName)
  await find(`${photoName}的封面`)
  await tap(photoName)
  await tap('更多')
  await tap('删除衣物')
  await tap('确认删除')
  await find('我的衣柜')
  assert.equal((await nodes()).some(node => match(node, photoName)), false)
  console.log('App 内拍照、系统选图入口、照片预览、保存真实封面与清理档案通过。')
}

async function verifyCatalog() {
  await tap(['添加第一件衣物', '＋ 添加衣物'])
  await tap('衣物名称 *')
  run('shell', 'input', 'text', name)
  run('shell', 'input', 'keyevent', 'KEYCODE_BACK')
  await tap('种类 · 请选择种类')
  await tap('衬衣')
  await tap('保存衣物')
  await find(name)
  console.log('录入和列表刷新通过。')

  await tap('搜索名称')
  run('shell', 'input', 'text', `Unmatched${name}`)
  run('shell', 'input', 'keyevent', 'KEYCODE_BACK')
  await find('没有符合条件的衣物')
  await tap('清除筛选')
  await find(name)
  console.log('无结果状态与清除条件通过。')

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
  const themes = ['简洁', '可爱', '华丽欧式', '动漫', '哥特']
  const settingsNodes = await nodes()
  const originalTheme = themes.find(theme => settingsNodes.some(node => match(node, `界面风格 · ${theme} ›`)))
  assert.ok(originalTheme, '无法读取当前主题')
  const targetTheme = originalTheme === '哥特' ? '可爱' : '哥特'
  await tap(`界面风格 · ${originalTheme} ›`)
  await tap(targetTheme)
  await tap('应用风格')
  await find(`界面风格 · ${targetTheme} ›`)
  launch()
  await find(editedName)
  await tap('设置')
  await tap(`界面风格 · ${targetTheme} ›`)
  await tap(originalTheme)
  await tap('应用风格')
  await tap('衣柜')
  await tap(editedName)
  await tap('更多')
  await tap('删除衣物')
  await find('删除衣物？')
  await tap('取消')
  await find(editedName)
  await tap('更多')
  await tap('删除衣物')
  await find('删除衣物？')
  await tap('确认删除')
  await find('我的衣柜')
  assert.equal((await nodes()).some(node => match(node, editedName)), false)
  console.log('冷启动恢复档案与主题、取消删除和确认删除通过。')
}

async function addTopCategory(title) {
  await tap('为上装添加种类')
  await find('新增种类')
  await tap('分类名称')
  run('shell', 'input', 'text', title)
  await find(title)
  run('shell', 'input', 'keyevent', 'KEYCODE_BACK')
  await tap('保存分类')
  await find(title)
}

async function verifyCategories() {
  const original = `QA${name.slice(-7)}`
  const renamed = `${original}Edit`
  const empty = `${original}Empty`

  await tap('分类')
  await tap('收起上装')
  await find('展开上装')
  assert.equal((await nodes()).some(node => match(node, '衬衣')), false)
  await tap('展开上装')
  await tap('删除上装分组')
  await find('请先处理此分组下的二级种类。')
  await addTopCategory(original)
  const list = await nodes()
  assert.equal(list.filter(node => match(node, original) && node.includes('clickable="true"')).length, 1)
  assert.equal(list.some(node => match(node, `改名 ${original}`) || match(node, `删除 ${original}`)), false)

  await tap(original)
  await find('所属分组 · 上装')
  await find('0 件衣物')
  await tap('‹ 返回')
  await tap('衣柜')
  await tap(['添加第一件衣物', '＋ 添加衣物'])
  await tap('衣物名称 *')
  run('shell', 'input', 'text', name)
  run('shell', 'input', 'keyevent', 'KEYCODE_BACK')
  await tap('种类 · 请选择种类')
  await tap(original)
  await tap('保存衣物')
  await find(name)

  await tap('分类')
  await tap(original)
  await find('1 件衣物')
  await tap('分类名称')
  run('shell', 'input', 'keyevent', 'KEYCODE_MOVE_END')
  run('shell', 'input', 'text', 'Edit')
  run('shell', 'input', 'keyevent', 'KEYCODE_BACK')
  await tap('保存分类')
  await find(renamed)
  assert.equal((await nodes()).some(node => match(node, original)), false)
  await tap(renamed)
  await find('1 件衣物')
  await tap('删除种类')
  await find('迁移衣物')
  await tap('‹ 返回')
  await find('管理种类')
  await find('1 件衣物')
  await tap('删除种类')
  await tap('上装 / 衬衣')
  await tap('迁移并删除分类')
  await find('上装')
  assert.equal((await nodes()).some(node => match(node, renamed)), false)
  await tap('衣柜')
  await tap(name)
  await find('上装 / 衬衣')
  await tap('更多')
  await tap('删除衣物')
  await tap('确认删除')
  await find('我的衣柜')

  await tap('分类')
  await addTopCategory(empty)
  await tap(empty)
  await tap('删除种类')
  await tap('取消')
  await find('管理种类')
  await tap('删除种类')
  await tap('确认删除分类')
  await find('上装')
  assert.equal((await nodes()).some(node => match(node, empty)), false)
  console.log('单标签、分组折叠、改名保留关联、取消和确认删除、迁移衣物均通过。')
}

async function verifyGroupControls() {
  const title = `Group${name.slice(-7)}`
  const renamed = `${title}Edit`
  await tap('分类')
  await tap('＋ 新增分组')
  await find('新增分组')
  await tap('分类名称')
  run('shell', 'input', 'text', title)
  run('shell', 'input', 'keyevent', 'KEYCODE_BACK')
  await tap('保存分类')
  const reveal = async target => {
    for (let attempt = 0; attempt < 10; attempt++) {
      const tree = await nodes()
      if (tree.some(node => match(node, target))) return
      run('shell', 'input', 'swipe', '490', '1320', '490', '550', '350')
    }
    throw new Error(`找不到分组操作「${target}」。`)
  }
  await reveal(`编辑${title}分组`)
  await tap(`编辑${title}分组`)
  await find('管理分组')
  await tap('分类名称')
  run('shell', 'input', 'keyevent', 'KEYCODE_MOVE_END')
  run('shell', 'input', 'text', 'Edit')
  run('shell', 'input', 'keyevent', 'KEYCODE_BACK')
  await tap('保存分类')
  await reveal(`删除${renamed}分组`)
  await tap(`删除${renamed}分组`)
  await find('删除分类？')
  await tap('取消')
  await find(renamed)
  await tap(`删除${renamed}分组`)
  await tap('确认删除分类')
  assert.equal((await nodes()).some(node => match(node, renamed)), false)
  console.log('一级分组的直接编辑、取消删除、确认删除通过。')
}

try {
  assert.ok(serial?.startsWith('emulator-'), '请显式传入测试模拟器序列号。本测试会创建并删除自己的样例档案。')
  launch()
  if (process.argv.includes('--categories-only')) {
    await verifyCategories()
    await verifyGroupControls()
  } else {
    if (!process.argv.includes('--media-only')) await verifyCatalog()
    if (process.argv.includes('--media') || process.argv.includes('--media-only')) await verifyMedia()
  }
} catch (error) {
  console.error(`衣柜界面测试失败。${error.message}`)
  process.exitCode = 1
} finally {
  if (serial?.startsWith('emulator-')) run('shell', 'rm', '-f', treePath)
}
