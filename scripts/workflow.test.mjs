import assert from 'node:assert/strict'
import { execFileSync, spawnSync } from 'node:child_process'
import { copyFileSync, mkdirSync, mkdtempSync, renameSync, rmSync, writeFileSync } from 'node:fs'
import { tmpdir } from 'node:os'
import { dirname, join } from 'node:path'
import { test } from 'node:test'

test('审核与提交检查拒绝缺失、过期和未暂存的记录', context => {
  const root = mkdtempSync(join(tmpdir(), 'wardrobe-workflow-'))
  context.after(() => rmSync(root, { recursive: true, force: true }))

  function write(path, content) {
    const destination = join(root, path)
    mkdirSync(dirname(destination), { recursive: true })
    writeFileSync(destination, content)
  }

  const git = (...args) => execFileSync('git', args, { cwd: root, stdio: 'pipe' })
  const run = (...args) => spawnSync(process.execPath, ['scripts/workflow.mjs', ...args], { cwd: root, encoding: 'utf8' })
  const id = 'test-workflow'
  const active = `openspec/changes/${id}`
  const archived = `openspec/changes/archive/2026-01-01-${id}`
  const delta = 'specs/example/spec.md'

  write('scripts/workflow.mjs', '')
  copyFileSync(new URL('./workflow.mjs', import.meta.url), join(root, 'scripts/workflow.mjs'))
  git('init', '-b', 'main')
  git('-c', 'user.name=测试', '-c', 'user.email=test@example.invalid', '-c', 'commit.gpgsign=false', 'commit', '--allow-empty', '-m', '测试基线')
  write(`${active}/proposal.md`, '## 背景\n需要验证审核流程。\n')
  write(`${active}/${delta}`, '需求正文\n')
  const scope = run('scope', id)
  assert.equal(scope.status, 0, scope.stderr)
  assert.match(scope.stdout, /^[a-f0-9]{64}\s*$/)
  assert.notEqual(run('approval', id).status, 0)

  write(`${active}/approval.md`, `审核结论 = 通过\n审核人 = 测试审核人\n审核日期 = 2026-01-01\n审批依据 = 模拟审批\n需求指纹 = ${scope.stdout.trim()}\n`)
  assert.equal(run('approval', id).status, 0)
  write(`${active}/${delta}`, '已改动的需求\n')
  assert.match(run('approval', id).stderr, /需求指纹/)
  write(`${active}/${delta}`, '需求正文\n')
  write(`${active}/design.md`, '# 实施设计\n')
  write(`${active}/tasks.md`, '- [ ] 实施任务\n')
  assert.match(run('release', id).stderr, /任务必须全部完成/)
  write(`${active}/tasks.md`, '- [x] 实施任务\n')
  const passed = '结果 = 通过\n命令 = 模拟命令\n环境 = 模拟环境\n证据 = 模拟报告\n'
  write(`${active}/unit-test.md`, passed)
  write(`${active}/integration-test.md`, passed.replace('通过', '失败'))
  assert.match(run('release', id).stderr, /integration-test\.md/)
  write(`${active}/integration-test.md`, passed)
  write(`${active}/code-review.md`, '结论 = 通过\n评审人 = 测试评审人\n评审依据 = 模拟差异\n')
  assert.equal(run('release', id).status, 0)

  write('shared/sample.kt', '// 模拟代码变更\n')
  git('add', 'shared/sample.kt')
  assert.match(run('commit').stderr, /请暂存本次 OpenSpec 归档/)
  mkdirSync(join(root, 'openspec/changes/archive'), { recursive: true })
  renameSync(join(root, active), join(root, archived))
  git('add', archived)
  assert.equal(run('commit').status, 0)
  write(`${archived}/integration-test.md`, passed.replace('通过', '失败'))
  assert.equal(run('commit').status, 0)
  git('add', archived)
  assert.match(run('commit').stderr, /integration-test\.md/)
})
