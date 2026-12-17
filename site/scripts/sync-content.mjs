import { cp, rm } from 'node:fs/promises'
import { statSync } from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'

// 站点只读取仓库里的 Markdown，构建前同步到 docs/，避免改动原始练习目录。
const siteDir = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..')
const repoRoot = path.resolve(siteDir, '..')
const docsDir = path.join(siteDir, 'docs')

/**
 * 复制一个目录下的 Markdown。
 * @param {string} name 仓库内目录名
 * @param {(file: string) => boolean} include 判断某个文件是否复制
 */
async function syncDir(name, include) {
  const from = path.join(repoRoot, name)
  const to = path.join(docsDir, name)
  await rm(to, { recursive: true, force: true })
  await cp(from, to, {
    recursive: true,
    filter: (src) => {
      if (statSync(src).isDirectory()) {
        const base = path.basename(src)
        return base !== 'code' && base !== 'target'
      }
      return include(path.basename(src))
    }
  })
}

await syncDir('daily-task', (file) => file === '题解.md')
await syncDir('algorithm', (file) => file.endsWith('.md'))
await syncDir('bonus', (file) => file.endsWith('.md'))
await syncDir('weekly-summary', (file) => file.endsWith('.md'))
await cp(path.join(repoRoot, 'INDEX.md'), path.join(docsDir, '索引.md'))
