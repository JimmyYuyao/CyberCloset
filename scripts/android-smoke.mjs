import { execFileSync } from 'node:child_process'
import { existsSync } from 'node:fs'
import { join } from 'node:path'
import { setTimeout } from 'node:timers/promises'
import { fileURLToPath } from 'node:url'

const [, , serial] = process.argv
const sdk = process.env.ANDROID_HOME || process.env.ANDROID_SDK_ROOT
const adbName = process.platform === 'win32' ? 'adb.exe' : 'adb'
const adb = sdk ? join(sdk, 'platform-tools', adbName) : adbName
const app = 'com.wardrobe.app'
const apk = fileURLToPath(new URL('../androidApp/build/outputs/apk/debug/androidApp-debug.apk', import.meta.url))
const hierarchy = `/data/local/tmp/wardrobe-smoke-${process.pid}.xml`
const run = (...args) => execFileSync(adb, ['-s', serial, ...args], { encoding: 'utf8', timeout: 30_000 })

try {
  if (!serial) throw new Error('请用 adb devices -l 查找设备序列号并将其作为命令参数。')
  if (!existsSync(apk)) throw new Error('请先构建 :androidApp:assembleDebug。')
  if (run('shell', 'getprop', 'sys.boot_completed').trim() !== '1') throw new Error('设备尚未完成开机。')
  if (!run('install', '-r', apk).includes('Success')) throw new Error('调试 APK 安装失败。')
  const launch = run('shell', 'am', 'start', '-S', '-W', '-n', `${app}/.MainActivity`)
  if (!launch.includes('Status: ok')) throw new Error(`应用未成功启动。\n${launch}`)

  let lastError = '界面上没有找到「我的衣柜」。'
  let rendered = false
  for (let attempt = 0; attempt < 4; attempt++) {
    try {
      run('shell', 'uiautomator', 'dump', hierarchy)
      const xml = run('shell', 'cat', hierarchy)
      const nodes = xml.match(/<node\b[^>]*>/g) ?? []
      rendered = nodes.some(node => node.includes(`package="${app}"`) && /(?:text|content-desc)="我的衣柜"/.test(node))
      if (rendered) break
    } catch (error) {
      lastError = error.message
    }
    await setTimeout(500)
  }
  run('shell', 'rm', '-f', hierarchy)
  if (!rendered) throw new Error(lastError)
  console.log('Android 集成测试通过，Kuikly 渲染了「我的衣柜」。')
} catch (error) {
  console.error(`Android 集成测试失败。${error.message}`)
  process.exitCode = 1
}
