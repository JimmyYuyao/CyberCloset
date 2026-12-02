import { execFileSync, spawnSync } from 'node:child_process'
import { createHash } from 'node:crypto'
import { lstatSync, readFileSync, readdirSync } from 'node:fs'
import { fileURLToPath } from 'node:url'

process.chdir(fileURLToPath(new URL('..', import.meta.url)))

const changeRoot = 'openspec/changes'
const memoryRoot = 'docs/项目记忆'
const taskSections = ['代码编写', '文档编写', '重要决策记录', '错误记录']
const git = (...args) => execFileSync('git', args, { encoding: 'utf8', stdio: ['ignore', 'pipe', 'pipe'] })
const readWorkingFile = path => readFileSync(path, 'utf8')
const isDelta = path => /^specs\/[a-z0-9-]+\/spec\.md$/.test(path)

function requireThat(condition, message) {
  if (!condition) throw new Error(message)
}

function readWorkingMemory(path) {
  const file = lstatSync(path, { throwIfNoEntry: false })
  requireThat(file?.isFile(), `项目记忆文件不存在或不是普通文件：${path}。`)
  return readWorkingFile(path)
}

function workingChange(id) {
  requireThat(/^[a-z0-9]+(?:-[a-z0-9]+)*$/.test(id ?? '') && id !== 'archive', '请输入有效的变更 ID。')
  const root = `${changeRoot}/${id}`
  const specs = readdirSync(`${root}/specs`, { withFileTypes: true })
    .filter(entry => entry.isDirectory())
    .map(entry => `specs/${entry.name}/spec.md`)
    .filter(isDelta)
  return { id, specs, read: file => readWorkingFile(`${root}/${file}`), readMemory: readWorkingMemory }
}

function scopeDigest({ specs, read }) {
  requireThat(specs.length > 0, '至少需要一份增量规格。')
  const files = ['proposal.md', ...specs.toSorted()]
  const content = files.map(file => [file, read(file).replace(/\r\n/g, '\n')])
  return createHash('sha256').update(JSON.stringify(content)).digest('hex')
}

function field(text, file, key, allowed) {
  const prefix = `${key} =`
  const values = text.split(/\r?\n/).filter(line => line.startsWith(prefix))
  const value = values[0]?.slice(prefix.length).trim()
  requireThat(values.length === 1 && value, `${file} 缺少唯一且非空的「${key}」。`)
  if (allowed) requireThat(allowed.includes(value), `${file} 的「${key}」需要填写「${allowed.join('」或「')}」。`)
  return value
}

function fields(read, file, expected, required) {
  const text = read(file)
  for (const [key, value] of Object.entries(expected)) {
    field(text, file, key, [value])
  }
  for (const key of required) {
    field(text, file, key)
  }
}

function checkBranch({ id, read }) {
  const type = field(read('proposal.md'), 'proposal.md', '变更类型', ['feat', 'fix', 'chore'])
  const expected = `${type}/${id}`
  const actual = git('branch', '--show-current').trim()
  requireThat(actual === expected, `当前分支为「${actual || '游离 HEAD'}」，本变更须使用「${expected}」。`)
}

function checkApproval(change) {
  fields(change.read, 'approval.md', {
    审核结论: '通过',
    需求指纹: scopeDigest(change),
  }, ['审核人', '审核日期', '审批依据'])
  checkBranch(change)
}

function checkRecords({ read, readMemory }, file, { prefix, directory, details }) {
  const [intro, ...sections] = read(file).split(/^## /m)
  const status = field(intro, file, '记录结论', ['有记录', '无记录'])
  if (status === '无记录') {
    requireThat(sections.length === 0, `${file} 标记无记录时不可包含记录条目。`)
    field(intro, file, '说明')
    return
  }

  requireThat(sections.length > 0, `${file} 至少需要一条记录。`)
  const ids = new Set()
  const headingPattern = new RegExp(`^(${prefix}-[0-9]+)\\s+\\S`)
  for (const section of sections) {
    const id = section.split(/\r?\n/, 1)[0].match(headingPattern)?.[1]
    requireThat(id && !ids.has(id), `${file} 的二级标题须使用唯一的 ${prefix} 编号和标题。`)
    ids.add(id)
    const label = `${file} ${id}`
    for (const key of details) field(section, label, key)
    if (field(section, label, '加入记忆', ['是', '否']) === '否') {
      field(section, label, '不入库原因')
      continue
    }

    const path = field(section, label, '记忆位置')
    const validPath = new RegExp(`^${memoryRoot}/${directory}/[a-z0-9]+(?:-[a-z0-9]+)*\\.md$`)
    requireThat(validPath.test(path), `${label} 的记忆位置须为 ${memoryRoot}/${directory}/ 下的条目。`)
    requireThat(readMemory(path).trim(), `项目记忆文件为空：${path}。`)
    const relative = path.slice(memoryRoot.length + 1)
    requireThat(readMemory(`${memoryRoot}/README.md`).includes(`](${relative})`), `项目记忆索引缺少条目链接：${relative}。`)
  }
}

function checkImplementation(change) {
  checkApproval(change)
  const design = change.read('design.md')
  requireThat(design.trim(), '缺少实施设计。')
  const taskText = change.read('tasks.md')
  const checks = section => [...section.matchAll(/^[ \t]*[-*] \[([ xX])\][^\r\n]*$/gm)]
  const sections = taskText.split(/^## /m).slice(1)
  for (const title of taskSections) {
    const section = sections.find(content => content.split(/\r?\n/, 1)[0].trim().replace(/^\d+\.\s+/, '') === title)
    requireThat(section && checks(section).length > 0, `tasks.md 缺少「${title}」任务。`)
  }
  requireThat(checks(taskText).every(task => task[1] !== ' '), '实施任务必须全部完成。')
  fields(change.read, 'implementation.md', { 执行结论: '完成' }, ['代码记录', '文档记录'])
  checkRecords(change, 'decisions.md', {
    prefix: 'DEC', directory: '决策', details: ['日期', '背景', '备选与取舍', '结论与影响', '验证'],
  })
  checkRecords(change, 'errors.md', {
    prefix: 'ERR', directory: '错误', details: ['阶段与环境', '症状与复现', '影响', '原因或调查状态', '处理', '复测'],
  })
}

function checkRelease(change) {
  checkImplementation(change)
  const testFields = ['命令', '环境', '证据']
  fields(change.read, 'unit-test.md', { 结果: '通过' }, testFields)
  fields(change.read, 'integration-test.md', { 结果: '通过' }, testFields)
  fields(change.read, 'code-review.md', { 结论: '通过', 接口注释检查: '通过' }, ['评审人', '评审依据', '接口注释证据'])
}

function readStagedMemory(path) {
  const entry = git('ls-files', '--stage', '-z', '--', path)
  requireThat(/^100(?:644|755) [a-f0-9]+ 0\t/.test(entry), `请暂存项目记忆文件：${path}。`)
  return git('show', `:${path}`)
}

function checkCommit() {
  execFileSync('git', ['-c', 'core.whitespace=blank-at-eol,blank-at-eof,space-before-tab,cr-at-eol', 'diff', '--cached', '--check'], { stdio: 'inherit' })
  // 新仓库的首次基础设施提交没有既有流程。
  if (spawnSync('git', ['rev-parse', '--verify', 'HEAD'], { stdio: 'ignore' }).status !== 0) return

  const changed = git('diff', '--cached', '--no-renames', '--name-only', '-z').split('\0').filter(Boolean)
  if (changed.length === 0) return
  const added = git('diff', '--cached', '--no-renames', '--diff-filter=A', '--name-only', '-z').split('\0')
  const proposalPattern = /^openspec\/changes\/archive\/\d{4}-\d{2}-\d{2}-([a-z0-9]+(?:-[a-z0-9]+)*)\/proposal\.md$/
  const proposals = added.filter(path => proposalPattern.test(path))

  requireThat(proposals.length === 1, '请暂存本次 OpenSpec 归档。每次交付提交对应一个归档。')
  const [proposal] = proposals
  requireThat(changed.every(path => path === proposal || !proposalPattern.test(path)), '已归档的原始提案须保留。')
  const [, id] = proposal.match(proposalPattern)
  const root = proposal.slice(0, -'/proposal.md'.length)
  const specs = git('ls-files', '-z', '--', `${root}/specs/`).split('\0')
    .map(path => path.slice(root.length + 1))
    .filter(isDelta)
  checkRelease({ id, specs, read: file => git('show', `:${root}/${file}`), readMemory: readStagedMemory })
}

try {
  const [, , command, id] = process.argv
  if (command === 'commit') {
    checkCommit()
  } else {
    requireThat(['scope', 'approval', 'implementation', 'release'].includes(command), '用法为 node scripts/workflow.mjs scope|approval|implementation|release <变更ID>。')
    const change = workingChange(id)
    if (command === 'scope') console.log(scopeDigest(change))
    if (command === 'approval') {
      checkApproval(change)
      console.log('当前需求已获人工审核通过。')
    }
    if (command === 'implementation') {
      checkImplementation(change)
      console.log('实施任务、代码和文档说明、决策及错误记录检查通过，可以运行单元测试。')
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
