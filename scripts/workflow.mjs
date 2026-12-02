import { execFileSync, spawnSync } from 'node:child_process'
import { createHash } from 'node:crypto'
import { readFileSync, readdirSync } from 'node:fs'
import { fileURLToPath } from 'node:url'

process.chdir(fileURLToPath(new URL('..', import.meta.url)))

const changeRoot = 'openspec/changes'
const archiveRoot = `${changeRoot}/archive`
const git = (...args) => execFileSync('git', args, { encoding: 'utf8', stdio: ['ignore', 'pipe', 'pipe'] })
const readWorkingFile = path => readFileSync(path, 'utf8')
const isDelta = path => /^specs\/[a-z0-9-]+\/spec\.md$/.test(path)

function requireThat(condition, message) {
  if (!condition) throw new Error(message)
}

function workingChange(id) {
  requireThat(/^[a-z0-9]+(?:-[a-z0-9]+)*$/.test(id ?? '') && id !== 'archive', '请输入有效的变更 ID。')
  const root = `${changeRoot}/${id}`
  const specs = readdirSync(`${root}/specs`, { withFileTypes: true })
    .filter(entry => entry.isDirectory())
    .map(entry => `specs/${entry.name}/spec.md`)
    .filter(isDelta)
  return { specs, read: file => readWorkingFile(`${root}/${file}`) }
}

function scopeDigest({ specs, read }) {
  requireThat(specs.length > 0, '至少需要一份增量规格。')
  const files = ['proposal.md', ...specs.toSorted()]
  const content = files.map(file => [file, read(file).replace(/\r\n/g, '\n')])
  return createHash('sha256').update(JSON.stringify(content)).digest('hex')
}

function fields(read, file, expected, required) {
  const lines = read(file).split(/\r?\n/)
  for (const [key, value] of Object.entries(expected)) {
    const matches = lines.filter(line => line.startsWith(`${key} =`))
    requireThat(matches.length === 1 && matches[0].slice(key.length + 2).trim() === value, `${file} 的「${key}」需要填写「${value}」。`)
  }
  for (const key of required) {
    const matches = lines.filter(line => line.startsWith(`${key} =`))
    requireThat(matches.length === 1 && matches[0].slice(key.length + 2).trim(), `${file} 缺少「${key}」。`)
  }
}

function checkApproval(change) {
  fields(change.read, 'approval.md', {
    审核结论: '通过',
    需求指纹: scopeDigest(change),
  }, ['审核人', '审核日期', '审批依据'])
}

function checkRelease(change) {
  checkApproval(change)
  const design = change.read('design.md')
  requireThat(design.trim(), '缺少实施设计。')
  const tasks = [...change.read('tasks.md').matchAll(/^[ \t]*[-*] \[([ xX])\][^\r\n]*$/gm)]
  requireThat(tasks.length > 0 && tasks.every(task => task[1] !== ' '), '实施任务必须全部完成。')
  const testFields = ['命令', '环境', '证据']
  fields(change.read, 'unit-test.md', { 结果: '通过' }, testFields)
  fields(change.read, 'integration-test.md', { 结果: '通过' }, testFields)
  fields(change.read, 'code-review.md', { 结论: '通过' }, ['评审人', '评审依据'])
}

function checkCommit() {
  execFileSync('git', ['-c', 'core.whitespace=blank-at-eol,blank-at-eof,space-before-tab,cr-at-eol', 'diff', '--cached', '--check'], { stdio: 'inherit' })
  // 新仓库的首次基础设施提交没有既有流程。
  if (spawnSync('git', ['rev-parse', '--verify', 'HEAD'], { stdio: 'ignore' }).status !== 0) return

  const changed = git('diff', '--cached', '--no-renames', '--name-only', '-z').split('\0').filter(Boolean)
  const added = git('diff', '--cached', '--no-renames', '--diff-filter=A', '--name-only', '-z').split('\0')
  const proposalPattern = /^openspec\/changes\/archive\/\d{4}-\d{2}-\d{2}-[a-z0-9-]+\/proposal\.md$/
  const archives = added.filter(path => proposalPattern.test(path)).map(path => path.slice(0, -'/proposal.md'.length))
  const affectsProject = changed.some(path => /^(?:androidApp\/|shared\/|gradle\/|gradlew(?:\.bat)?$|[^/]+\.gradle\.kts$|gradle\.properties$|scripts\/|\.githooks\/|openspec\/(?:specs\/|schemas\/|config\.yaml$))/.test(path))
  const touchesArchive = changed.some(path => path.startsWith(`${archiveRoot}/`))
  if (!affectsProject && !touchesArchive) return

  requireThat(archives.length === 1, '请暂存本次 OpenSpec 归档。每次交付提交对应一个归档。')
  const [root] = archives
  const specs = git('ls-files', '-z', '--', `${root}/specs/`).split('\0')
    .map(path => path.slice(root.length + 1))
    .filter(isDelta)
  checkRelease({ specs, read: file => git('show', `:${root}/${file}`) })
}

try {
  const [, , command, id] = process.argv
  if (command === 'commit') {
    checkCommit()
  } else {
    requireThat(['scope', 'approval', 'release'].includes(command), '用法为 node scripts/workflow.mjs scope|approval|release <变更ID>。')
    const change = workingChange(id)
    if (command === 'scope') console.log(scopeDigest(change))
    if (command === 'approval') {
      checkApproval(change)
      console.log('当前需求已获人工审核通过。')
    }
    if (command === 'release') {
      checkRelease(change)
      console.log('审核、任务和测试记录检查通过，可以进行 OpenSpec 严格验证。')
    }
  }
} catch (error) {
  console.error(`流程检查失败。${error.message}`)
  process.exitCode = 1
}
