import assert from 'node:assert/strict'
import { execFileSync, spawnSync } from 'node:child_process'
import { copyFileSync, mkdirSync, mkdtempSync, renameSync, rmSync, writeFileSync } from 'node:fs'
import { tmpdir } from 'node:os'
import { dirname, join } from 'node:path'
import { test } from 'node:test'

const id = 'test-workflow'
const active = `openspec/changes/${id}`
const archive = `openspec/changes/archive/2026-01-01-${id}`
const delta = 'specs/example/spec.md'
const memory = 'docs/项目记忆'
const noRecord = '记录结论 = 无记录\n说明 = 测试用例无需新增记录。\n'
const passed = '结果 = 通过\n命令 = 模拟命令\n环境 = 模拟环境\n证据 = 模拟报告\n'
const review = '结论 = 通过\n评审人 = 测试评审人\n评审依据 = 模拟差异\n接口注释检查 = 通过\n接口注释证据 = 模拟接口核对\n'
const doneTasks = ['代码编写', '文档编写', '重要决策记录', '错误记录']
  .map((title, index) => `## ${index + 1}. ${title}\n\n- [x] ${index + 1}.1 实施任务\n`).join('\n')

function fixture(context, type = 'fix') {
  const root = mkdtempSync(join(tmpdir(), 'wardrobe-workflow-'))
  context.after(() => rmSync(root, { recursive: true, force: true }))

  function write(path, content) {
    const destination = join(root, path)
    mkdirSync(dirname(destination), { recursive: true })
    writeFileSync(destination, content)
  }

  const git = (...args) => execFileSync('git', args, { cwd: root, stdio: 'pipe' })
  const run = (...args) => spawnSync(process.execPath, ['scripts/workflow.mjs', ...args], { cwd: root, encoding: 'utf8' })
  const record = (file, content) => write(`${active}/${file}`, content)
  const migrate = () => {
    mkdirSync(dirname(join(root, archive)), { recursive: true })
    renameSync(join(root, active), join(root, archive))
  }

  mkdirSync(join(root, 'scripts'))
  copyFileSync(new URL('./workflow.mjs', import.meta.url), join(root, 'scripts/workflow.mjs'))
  git('init', '-b', 'main')
  git('-c', 'user.name=测试', '-c', 'user.email=test@example.invalid', '-c', 'commit.gpgsign=false', 'commit', '--allow-empty', '-m', '测试基线')
  git('switch', '-c', `${type}/${id}`)
  record('proposal.md', `变更类型 = ${type}\n\n## Why\n需要验证审核流程。\n`)
  record(delta, '需求正文\n')
  const scope = run('scope', id)
  assert.equal(scope.status, 0, scope.stderr)
  assert.match(scope.stdout, /^[a-f0-9]{64}\s*$/)

  function approve() {
    record('approval.md', `审核结论 = 通过\n审核人 = 测试审核人\n审核日期 = 2026-01-01\n审批依据 = 模拟审批\n需求指纹 = ${scope.stdout.trim()}\n`)
  }

  function deliverables() {
    approve()
    record('design.md', '# 实施设计\n')
    record('tasks.md', doneTasks)
    record('implementation.md', '执行结论 = 完成\n代码记录 = 模拟代码\n文档记录 = 模拟文档\n')
    record('decisions.md', noRecord)
    record('errors.md', noRecord)
    record('unit-test.md', passed)
    record('integration-test.md', passed)
    record('code-review.md', review)
  }

  return { git, run, write, record, migrate, approve, deliverables }
}

test('审核要求当前提案指纹和对应的功能分支', context => {
  const { record, approve, git, run } = fixture(context, 'feat')
  assert.notEqual(run('approval', id).status, 0)
  approve()
  assert.equal(run('approval', id).status, 0)
  record(delta, '已改动的需求\n')
  assert.match(run('approval', id).stderr, /需求指纹/)
  record(delta, '需求正文\n')
  git('switch', 'main')
  assert.match(run('approval', id).stderr, /feat\/test-workflow/)
  git('switch', '-c', `fix/${id}`)
  assert.match(run('approval', id).stderr, /feat\/test-workflow/)
})

test('放行要求四类实施任务、记录和接口注释复核证据', context => {
  const { record, deliverables, run } = fixture(context)
  deliverables()
  record('tasks.md', doneTasks.replace('文档编写', '其他工作'))
  assert.match(run('release', id).stderr, /缺少「文档编写」/)
  record('tasks.md', doneTasks.replace('[x]', '[ ]'))
  assert.match(run('release', id).stderr, /任务必须全部完成/)
  record('tasks.md', doneTasks)
  record('implementation.md', '执行结论 = 完成\n代码记录 = 模拟代码\n')
  assert.match(run('implementation', id).stderr, /文档记录/)
  record('implementation.md', '执行结论 = 完成\n代码记录 = 模拟代码\n文档记录 = 模拟文档\n')
  record('decisions.md', '记录结论 = 有记录\n')
  assert.match(run('implementation', id).stderr, /decisions\.md 至少需要一条记录/)
  record('decisions.md', noRecord)
  record('errors.md', '记录结论 = 无记录\n')
  assert.match(run('implementation', id).stderr, /errors\.md.*说明/)
  record('errors.md', noRecord)
  assert.equal(run('implementation', id).status, 0)
  record('integration-test.md', passed.replace('通过', '失败'))
  assert.match(run('release', id).stderr, /integration-test\.md/)
  record('integration-test.md', passed)
  record('code-review.md', review.replace('接口注释证据 = 模拟接口核对', ''))
  assert.match(run('release', id).stderr, /接口注释证据/)
  record('code-review.md', review)
  assert.equal(run('release', id).status, 0)
})

test('提交读取暂存归档、判断修复分支并核对决策和错误记忆', context => {
  const { record, deliverables, write, migrate, git, run } = fixture(context)
  deliverables()
  const decision = `${memory}/决策/testing-decision.md`
  const error = `${memory}/错误/testing-error.md`
  const decisionRecord = '记录结论 = 有记录\n\n## DEC-01 决策\n日期 = 测试日期\n背景 = 测试背景\n备选与取舍 = 测试取舍\n结论与影响 = 测试结论\n验证 = 测试验证\n'
  record('decisions.md', `${decisionRecord}加入记忆 = 否\n`)
  assert.match(run('release', id).stderr, /不入库原因/)
  record('decisions.md', `${decisionRecord}加入记忆 = 是\n记忆位置 = ${decision}\n`)
  record('errors.md', `记录结论 = 有记录\n\n## ERR-01 错误\n阶段与环境 = 测试环境\n症状与复现 = 测试复现\n影响 = 测试影响\n原因或调查状态 = 测试原因\n处理 = 测试处理\n复测 = 测试复测\n加入记忆 = 是\n记忆位置 = ${error}\n`)
  assert.match(run('release', id).stderr, /项目记忆文件不存在/)
  write(decision, '# 项目决策\n')
  write(error, '# 项目错误\n')
  const index = `${memory}/README.md`
  write(index, '[决策](决策/testing-decision.md)\n')
  assert.match(run('release', id).stderr, /项目记忆索引缺少条目链接.*testing-error/)
  write(index, '[决策](决策/testing-decision.md)\n[错误](错误/testing-error.md)\n')
  assert.equal(run('release', id).status, 0)

  write('shared/sample.kt', '// 模拟代码变更\n')
  git('add', 'shared/sample.kt')
  assert.match(run('commit').stderr, /请暂存本次 OpenSpec 归档/)
  migrate()
  git('add', archive, decision, index)
  assert.match(run('commit').stderr, /请暂存项目记忆文件.*testing-error/)
  git('add', error)
  git('switch', '-c', `feat/${id}`)
  assert.match(run('commit').stderr, /fix\/test-workflow/)
  git('switch', `fix/${id}`)
  assert.equal(run('commit').status, 0)
  write(`${archive}/integration-test.md`, passed.replace('通过', '失败'))
  assert.equal(run('commit').status, 0)
  git('add', archive)
  assert.match(run('commit').stderr, /integration-test\.md/)
})
