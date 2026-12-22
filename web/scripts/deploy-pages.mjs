import { execFileSync } from 'node:child_process'
import { cpSync, existsSync, mkdtempSync, rmSync, writeFileSync } from 'node:fs'
import { tmpdir } from 'node:os'
import { join, resolve } from 'node:path'

const dist = resolve('dist')
if (!existsSync(join(dist, 'index.html')) || !existsSync(join(dist, 'sw.js'))) {
  console.error('未找到有效的 dist/ 构建产物，请先执行 npm run build')
  process.exit(1)
}

function git(args, cwd) {
  return execFileSync('git', args, { cwd, encoding: 'utf8' }).trim()
}

const repoRoot = git(['rev-parse', '--show-toplevel'], process.cwd())
const remote = git(['remote', 'get-url', 'origin'], repoRoot)
const userName = execFileSync('git', ['config', 'user.name'], { cwd: repoRoot, encoding: 'utf8' }).trim() || 'BlueGeneLocal'
const userEmail =
  execFileSync('git', ['config', 'user.email'], { cwd: repoRoot, encoding: 'utf8' }).trim() ||
  'BlueGeneLocal@users.noreply.github.com'

const temp = mkdtempSync(join(tmpdir(), 'bluegene-pages-'))
try {
  cpSync(dist, temp, { recursive: true })
  writeFileSync(join(temp, '.nojekyll'), '', 'utf8')

  const run = (args) => {
    execFileSync('git', args, { cwd: temp, stdio: 'inherit' })
  }
  run(['init', '-b', 'gh-pages'])
  run(['config', 'user.name', userName])
  run(['config', 'user.email', userEmail])
  run(['add', '-A'])
  run(['commit', '-m', `deploy(web): ${new Date().toISOString()}`])
  run(['remote', 'add', 'origin', remote])
  run(['push', '--force', 'origin', 'gh-pages'])
  console.log('已推送 web/dist 到 gh-pages 分支。')
} finally {
  rmSync(temp, { recursive: true, force: true })
}