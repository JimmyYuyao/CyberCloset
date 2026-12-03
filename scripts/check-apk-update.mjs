import assert from 'node:assert/strict'
import {execFileSync} from 'node:child_process'
import {existsSync, readdirSync} from 'node:fs'
import {basename, dirname, join, resolve} from 'node:path'

const [oldApk, newApk] = process.argv.slice(2)
const sdk = process.env.ANDROID_HOME || process.env.ANDROID_SDK_ROOT
assert.ok(oldApk && newApk, '用法：node scripts/check-apk-update.mjs <上一版.apk> <新版.apk>')
assert.ok(sdk, '请设置 ANDROID_HOME 或 ANDROID_SDK_ROOT。')
const buildTools = join(sdk, 'build-tools')
const aapt = process.platform === 'win32' ? 'aapt.exe' : 'aapt'
const tools = readdirSync(buildTools).filter(name => /^\d+\.\d+\.\d+$/.test(name))
  .sort((a, b) => b.localeCompare(a, 'en', {numeric: true}))
  .map(name => join(buildTools, name))
  .find(path => existsSync(join(path, aapt)) && existsSync(join(path, 'lib', 'apksigner.jar')))
assert.ok(tools, 'Android SDK 缺少 aapt 或 apksigner。')
const java = process.env.JAVA_HOME ? join(process.env.JAVA_HOME, 'bin', 'java') : 'java'

function identify(apk) {
  const fullPath = resolve(apk)
  const options = {cwd: dirname(fullPath), encoding: 'utf8'}
  const file = basename(fullPath)
  const manifest = execFileSync(join(tools, aapt), ['dump', 'badging', file], options)
  const data = /^package: name='([^']+)' versionCode='(\d+)'/m.exec(manifest)
  assert.ok(data, `无法读取 APK 的包名和内部版本号。 ${file}`)
  const verification = execFileSync(java, ['-jar', join(tools, 'lib', 'apksigner.jar'), 'verify', '--print-certs', file], options)
  const fingerprints = [...verification.matchAll(/^(?:Signer #\d+|V[\d.]+ Signer(?: #\d+)?):? certificate SHA-256 digest: ([a-f0-9]{64})$/gim)]
  const signers = [...new Set(fingerprints.map(match => match[1].toLowerCase()))].sort()
  assert.ok(signers.length, `无法读取 APK 签名。 ${file}`)
  return {packageName: data[1], version: BigInt(data[2]), signers}
}

const oldVersion = identify(oldApk)
const newVersion = identify(newApk)
assert.equal(newVersion.packageName, oldVersion.packageName, '新版 APK 与上一版包名不一致。')
assert.deepEqual(newVersion.signers, oldVersion.signers, '新版 APK 与上一版签名不一致。')
assert.ok(newVersion.version > oldVersion.version, '新版 APK 的内部版本号必须高于上一版。')
console.log(`已验证 ${newVersion.packageName} 的签名一致，内部版本 ${oldVersion.version} → ${newVersion.version}。`)
