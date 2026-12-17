import { defineConfig } from 'vitepress'
import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'

const configDir = path.dirname(fileURLToPath(import.meta.url))
const repoRoot = path.resolve(configDir, '../..')

type NavItem = { text: string; link: string }
type NavGroup = { text: string; items: NavItem[] }

/** 读取 INDEX.md 的「按主题」分组，保证侧栏与索引同源。 */
function readTopicGroups(): NavGroup[] {
  const lines = fs.readFileSync(path.join(repoRoot, 'INDEX.md'), 'utf8').split(/\r?\n/)
  const groups: NavGroup[] = []
  let current: NavGroup | undefined
  let inTopics = false

  for (const line of lines) {
    if (line.startsWith('## 按主题')) {
      inTopics = true
      continue
    }
    if (inTopics && line.startsWith('## ')) break
    if (!inTopics) continue

    const heading = line.match(/^### (.+?)（\d+）$/)
    if (heading) {
      current = { text: heading[1], items: [] }
      groups.push(current)
      continue
    }

    const item = line.match(/^- (\d{4}-\d{2}-\d{2}) \[([^\]]+)\]\(([^)]+)\)/)
    if (item && current) {
      current.items.push({
        text: `${item[1]} ${item[2]}`,
        link: `/${item[3].replace(/\.md$/, '')}`
      })
    }
  }

  return groups
}

/** 列出目录下的 Markdown 文件名，按名称自然排序。 */
function listMarkdown(dir: string): string[] {
  return fs
    .readdirSync(dir, { withFileTypes: true })
    .filter((entry) => entry.isFile() && entry.name.endsWith('.md'))
    .map((entry) => entry.name)
    .sort((a, b) => a.localeCompare(b, 'zh-CN', { numeric: true }))
}

const topicGroups = readTopicGroups()

const algorithmDir = path.join(repoRoot, 'algorithm')
const algorithmDocs = listMarkdown(algorithmDir).map((file) => ({
  text: file.replace(/\.md$/, ''),
  link: `/algorithm/${file.replace(/\.md$/, '')}`
}))
const algorithmGroups = fs
  .readdirSync(algorithmDir, { withFileTypes: true })
  .filter((entry) => entry.isDirectory())
  .map((entry) => entry.name)
  .sort((a, b) => a.localeCompare(b, 'zh-CN', { numeric: true }))
  .map((name) => ({
    text: name,
    collapsed: true,
    items: listMarkdown(path.join(algorithmDir, name)).map((file) => ({
      text: file.replace(/\.md$/, ''),
      link: `/algorithm/${name}/${file.replace(/\.md$/, '')}`
    }))
  }))

const bonusItems = listMarkdown(path.join(repoRoot, 'bonus')).map((file) => ({
  text: file.replace(/\.md$/, ''),
  link: `/bonus/${file.replace(/\.md$/, '')}`
}))

const weeklyItems = listMarkdown(path.join(repoRoot, 'weekly-summary'))
  .sort((a, b) => b.localeCompare(a, 'zh-CN', { numeric: true }))
  .map((file) => ({
    text: file.replace(/\.md$/, ''),
    link: `/weekly-summary/${file.replace(/\.md$/, '')}`
  }))

const sidebar = [
  {
    text: '总览',
    items: [
      { text: '首页', link: '/' },
      { text: '按主题', link: '/索引#按主题' },
      { text: '按时间', link: '/索引#时间线' }
    ]
  },
  ...topicGroups.map((group) => ({
    text: group.text,
    collapsed: true,
    items: group.items
  })),
  {
    text: '算法库',
    collapsed: true,
    items: [...algorithmDocs, ...algorithmGroups]
  },
  {
    text: '加分模板',
    collapsed: true,
    items: bonusItems
  },
  {
    text: '每周总结',
    collapsed: true,
    items: weeklyItems
  }
]

export default defineConfig({
  lang: 'zh-CN',
  title: '后端面试每日一练',
  description: 'daily-coding-practice 知识库：60 天后端面试题解、算法库与加分模板。',
  srcDir: 'docs',
  cleanUrls: false,
  appearance: true,
  lastUpdated: false,
  themeConfig: {
    nav: [
      { text: '首页', link: '/' },
      { text: '每日一题', link: '/索引#按主题' },
      { text: '时间线', link: '/索引#时间线' },
      { text: '算法库', link: '/algorithm/00-算法总览' },
      { text: '加分模板', link: '/bonus/01-Actuator指标端点' },
      { text: '每周总结', link: weeklyItems[0]?.link ?? '/索引' }
    ],
    sidebar,
    outline: { level: [2, 3], label: '本页目录' },
    search: {
      provider: 'local',
      options: {
        locales: {
          root: {
            translations: {
              button: { buttonText: '搜索', buttonAriaLabel: '搜索' },
              modal: {
                displayDetails: '显示详细列表',
                resetButtonTitle: '重置搜索',
                backButtonTitle: '关闭搜索',
                noResultsText: '没有结果',
                footer: {
                  selectText: '选择',
                  selectKeyAriaLabel: '输入',
                  navigateText: '导航',
                  navigateUpKeyAriaLabel: '上箭头',
                  navigateDownKeyAriaLabel: '下箭头',
                  closeText: '关闭',
                  closeKeyAriaLabel: 'esc'
                }
              }
            }
          }
        }
      }
    },
    docFooter: { prev: '上一篇', next: '下一篇' },
    returnToTopLabel: '回到顶部',
    sidebarMenuLabel: '目录',
    darkModeSwitchLabel: '外观',
    lightModeSwitchTitle: '切换到浅色模式',
    darkModeSwitchTitle: '切换到深色模式'
  }
})
