import assert from 'node:assert/strict'
import { execFileSync, spawnSync } from 'node:child_process'
import { cpSync, existsSync, mkdirSync, mkdtempSync, readFileSync, readdirSync, rmSync, writeFileSync } from 'node:fs'
import { tmpdir } from 'node:os'
import { dirname, join } from 'node:path'
import { test } from 'node:test'
import { fileURLToPath } from 'node:url'

const root = fileURLToPath(new URL('..', import.meta.url))
const localCli = join(root, '.local-tools', 'openspec', 'openspec.exe')

test('OpenSpec 归档与实际 Git 钩子保留已批准的提案和交付记录', context => {
  const fixture = mkdtempSync(join(tmpdir(), 'wardrobe-openspec-'))
  context.after(() => rmSync(fixture, { recursive: true, force: true }))
  const options = { cwd: fixture, encoding: 'utf8', env: { ...process.env, OPENSPEC_TELEMETRY: '0' } }
  const git = (...args) => execFileSync('git', args, options)
  const cli = (...args) => {
    if (existsSync(localCli)) return execFileSync(localCli, args, options)
    if (process.platform === 'win32') return execFileSync('cmd.exe', ['/d', '/c', 'openspec', ...args], options)
    return execFileSync('openspec', args, options)
  }
  const workflow = (...args) => execFileSync(process.execPath, ['scripts/workflow.mjs', ...args], options)

  function write(path, content) {
    const destination = join(fixture, path)
    mkdirSync(dirname(destination), { recursive: true })
    writeFileSync(destination, content)
  }

  for (const path of ['.githooks', '.gitattributes', 'scripts/workflow.mjs', 'openspec/config.yaml', 'openspec/schemas']) {
    cpSync(join(root, path), join(fixture, path), { recursive: true })
  }
  git('init', '-b', 'main')
  git('config', 'user.name', '流程集成测试')
  git('config', 'user.email', 'workflow@example.invalid')
  git('config', 'commit.gpgsign', 'false')
  git('config', 'core.hooksPath', '.githooks')
  git('add', '.')
  git('update-index', '--chmod=+x', '.githooks/pre-commit')
  git('commit', '-m', '测试基线')

  const id = 'verify-archive'
  git('switch', '-c', `feat/${id}`)
  cli('schema', 'validate', 'wardrobe-workflow')
  cli('new', 'change', id)
  const changeRoot = 'openspec/changes'
  const active = `${changeRoot}/${id}`
  const proposal = '# 集成测试提案\n\n变更类型 = feat\n\n## Why\n\n这项受控测试将观察创建需求、审核、执行与归档形成的文件，并验证不匹配的工作分支和未暂存的评审记录如何影响 Git 提交检查。\n\n## What Changes\n\n添加受控的规格示例。\n\n## Impact\n\n仅临时 Git 仓库。\n'
  write(`${active}/proposal.md`, proposal)
  write(`${active}/specs/workflow-example/spec.md`, `## Purpose

该规格在临时仓库验证 OpenSpec 从提案到归档的交付步骤，包括原始文档、测试证据和 Git 提交的可追溯性。

## ADDED Requirements

### Requirement: 原始提案可追溯

集成交付必须（MUST）保存原始提案。

#### Scenario: 归档后查找提案

- **GIVEN** 提案已审核
- **WHEN** 完成归档及提交
- **THEN** 可从 Git 读取原文
`)
  cli('validate', id, '--strict')
  assert.match(cli('status', '--change', id), /design \(blocked by: approval\)/)
  const digest = workflow('scope', id).trim()
  write(`${active}/approval.md`, `审核结论 = 通过\n审核人 = 模拟审核人\n审核日期 = 2026-01-01\n审批依据 = 隔离测试\n需求指纹 = ${digest}\n`)
  workflow('approval', id)
  write(`${active}/design.md`, '# 集成测试设计\n')
  const tasks = ['代码编写', '文档编写', '重要决策记录', '错误记录']
    .map((name, index) => `## ${index + 1}. ${name}\n\n- [x] ${index + 1}.1 完成模拟工作\n`).join('\n')
  write(`${active}/tasks.md`, tasks)
  assert.match(cli('status', '--change', id), /unit-test \(blocked by: implementation, decisions, errors\)/)
  write(`${active}/implementation.md`, '执行结论 = 完成\n代码记录 = 模拟代码\n文档记录 = 模拟文档\n')
  for (const file of ['decisions.md', 'errors.md']) {
    write(`${active}/${file}`, '记录结论 = 无记录\n说明 = 集成测试不产生项目记录。\n')
  }
  workflow('implementation', id)
  const testRecord = '结果 = 通过\n命令 = 模拟命令\n环境 = 临时仓库\n证据 = 模拟证据\n'
  write(`${active}/unit-test.md`, testRecord)
  write(`${active}/integration-test.md`, testRecord)
  const review = '结论 = 通过\n评审人 = 模拟评审人\n评审依据 = 临时差异\n接口注释检查 = 通过\n接口注释证据 = 示例变更无接口改动\n'
  write(`${active}/code-review.md`, review)
  workflow('release', id)
  cli('archive', id, '--yes')
  cli('validate', '--all', '--strict')
  const name = readdirSync(join(fixture, changeRoot, 'archive')).find(entry => entry.endsWith(`-${id}`))
  assert.ok(name)
  const archived = `${changeRoot}/archive/${name}`
  assert.equal(readFileSync(join(fixture, archived, 'proposal.md'), 'utf8'), proposal)

  git('add', '.')
  git('switch', '-c', `fix/${id}`)
  const wrongBranch = spawnSync('git', ['commit', '-m', '错误分支'], options)
  assert.notEqual(wrongBranch.status, 0)
  assert.match(wrongBranch.stderr, /feat\/verify-archive/)
  git('switch', `feat/${id}`)
  write(`${archived}/code-review.md`, review.replace('接口注释证据 = 示例变更无接口改动', '接口注释证据 ='))
  git('add', `${archived}/code-review.md`)
  const missingReview = spawnSync('git', ['commit', '-m', '接口复核缺失'], options)
  assert.notEqual(missingReview.status, 0)
  assert.match(missingReview.stderr, /接口注释证据/)

  write(`${archived}/code-review.md`, review)
  git('add', `${archived}/code-review.md`)
  git('commit', '-m', 'feat(verify-archive): 验证提案永久归档')
  assert.equal(git('show', `HEAD:${archived}/proposal.md`), proposal)
  assert.equal(git('status', '--porcelain'), '')
})
