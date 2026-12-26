# daily-coding-practice

[![compile-daily](https://github.com/xxinjie21/daily-coding-practice/actions/workflows/compile-daily.yml/badge.svg)](https://github.com/xxinjie21/daily-coding-practice/actions/workflows/compile-daily.yml)
![Java](https://img.shields.io/badge/Java-17%20%2F%2021-blue.svg?style=flat-square)
![VitePress](https://img.shields.io/badge/VitePress-1.6-5faa5f.svg?style=flat-square)
![License](https://img.shields.io/badge/License-MIT-yellow.svg?style=flat-square)

> **定位：学习记录（公开仓库）。** 记录每日后端场景面试题的题解与可编译示例代码，不是生产级框架或脚手架；代码以演示核心机制为目标，运行期行为尚未逐一实机验证（见「已知限制」）。

## 仓库内容

- **`daily-task/`**：60 个每日练习工程，一题一个目录，含 `题解.md`（一句话题目 + 生活比喻 + 怎么做 + 一句提醒）与可编译的 Maven 工程 `code/`（Java 17 / UTF-8）。
- **`algorithm/`**：100 道 LeetCode 真题题解，按模块整理，每题 Java + Python 双语言，含思路、复杂度、易错点与 Mermaid 图，入口 [`algorithm/00-算法总览.md`](algorithm/00-算法总览.md)。
- **`bonus/`**：4 个低成本加分模板（概念文档 + 可运行示例）：Actuator 指标端点、RabbitMQ 可靠消费、虚拟线程、Kafka 概念。
- **`weekly-summary/`**：周汇总目录，当前收录一份全量质量检查报告。
- **`INDEX.md`**：按主题与时间线汇总全部练习，索引条目由脚本校验完整性（当前 65 个索引条目、72 条本地链接）。
- **`site/`**：VitePress 知识库站点，首页提供「按主题 / 按时间」入口，侧栏按主题聚合题解，并收录算法库、加分模板与每周总结；支持中文界面、本地搜索、暗色模式与代码高亮。
- **`script/`**：索引校验、工程清单扫描与自动提交脚本。

## 技术栈

| 分类 | 选型 | 说明 |
|------|------|------|
| 示例工程 | Java 17（`pom.xml` 编译目标） | 每个 `daily-task/*/code`、`bonus/*/code` 为独立 Maven 工程 |
| CI 编译 | JDK 21（Temurin） | `compile-daily` 矩阵 job 逐工程执行 `mvn -B -q compile` |
| 中间件（按题附带） | Redis / MySQL / Kafka 等真实客户端或原生协议 | 需要中间件的题目附 `docker-compose.yml` |
| 校验脚本 | Python 3 | `script/check_index.py`、`script/list_projects.py` |
| 知识库站点 | VitePress ^1.6.4 | 站点构建使用 Node 20（CI） |

## 目录结构

```text
daily-coding-practice/
├── daily-task/                # 60 个每日练习（一题一个目录）
│   └── 2026-09-27-OAuth2授权与令牌/
│       ├── 题解.md             # 题目 + 生活比喻 + 怎么做 + 一句提醒
│       └── code/
│           ├── pom.xml              # Maven 工程（Java 17 / UTF-8）
│           ├── docker-compose.yml   # 仅需中间件时生成
│           └── src/main/java/       # Demo.java 等演示代码
├── algorithm/                 # 100 道 LeetCode 题解（按模块分目录）
│   ├── 00-算法总览.md         # 入口与进度
│   └── <模块>/<题号-题目>.md
├── bonus/                     # 4 个加分模板（概念文档 + code/ 示例）
├── weekly-summary/            # 周汇总 / 质量检查报告
├── source-doc/                # 后端面试题库（.md）与格式说明.md
├── script/
│   ├── auto_git.sh            # 自动提交推送脚本
│   ├── check_index.py         # 校验 INDEX.md 完整性
│   └── list_projects.py       # 扫描 Maven 工程，生成 CI 编译矩阵
├── site/                      # VitePress 知识库站点
├── INDEX.md                   # 按主题 + 时间线的练习索引
├── .github/workflows/compile-daily.yml
├── LICENSE
└── README.md
```

## 快速开始

### 前置条件

- Python 3（运行 `script/` 下的校验与清单脚本）
- JDK 17+ 与 Maven（编译单个题目工程；CI 使用 JDK 21）
- Node.js 20+（仅构建 VitePress 站点需要）
- Docker（可选，仅运行需要中间件的题目）

### 查看内容与编译单个练习

```bash
# 校验 INDEX.md 是否覆盖全部练习、索引链接是否都指向真实文件
python script/check_index.py

# 查看可编译工程矩阵（64 个：daily-task 60 个 + bonus 4 个）
python script/list_projects.py --json

# 编译任意一个练习工程（示例目录名以实际为准）
cd daily-task/2026-09-27-OAuth2授权与令牌/code
mvn -B -q compile
```

需要中间件的题目附带 `docker-compose.yml`，在 `code/` 目录下启动依赖后运行：

```bash
docker compose up -d
mvn -q compile exec:java
```

### 知识库站点

```bash
cd site
npm ci
npm run docs:dev                  # 本地预览
npm run docs:build                # 构建静态站点
npm run docs:preview              # 预览构建产物
```

构建前 `npm run docs:build` 会先执行 `scripts/sync-content.mjs`，把 Markdown 同步到 `site/docs/`（已由 `.gitignore` 忽略），不会修改原始练习目录；产物输出到 `site/.vitepress/dist/`。

## 使用说明

- 题库放在 `source-doc/`（`.md` 文档，格式见 `source-doc/格式说明.md`）；当前已有两份整理版题库。
- 每日题目由本地自动化任务生成：每天 21:00 从题库中随机抽取一道未生成过的题，产出 `daily-task/<日期-题目>/题解.md` 与 `code/` Maven 工程并提交推送。该定时任务不在仓库 CI 中运行。
- 手动提交当日内容可使用 `bash script/auto_git.sh`。
- 新增练习只要带有 `code/pom.xml` 就会自动进入 CI 编译矩阵，无需修改 workflow。

### 代码约定

- **使用真实技术栈**：涉及 Redis 就写真实 Redis 命令 / 客户端 API（如 Jedis），涉及 MySQL 就写真实 SQL（JDBC + `EXPLAIN`），涉及消息队列就写 Kafka 原生 API；不用 `ConcurrentHashMap` 之类内存对象仿真中间件。
- **精简可读**：只保留演示核心机制所必需的代码，单个 `Demo.java` 尽量控制在 300 行以内，注释讲清「为什么」而不是逐行翻译代码。
- **离线可编译**：每个工程都应通过 `mvn -o -q compile`（Java 17 / UTF-8）。

## 测试与质量门禁

CI（[`.github/workflows/compile-daily.yml`](.github/workflows/compile-daily.yml)）在 push `main` / pull request 时运行三类检查：

| Job | 内容 | 本地等价命令 |
|------|------|-------------|
| `index` | `check_index.py` 校验 `INDEX.md` 覆盖全部练习，且索引内本地链接都指向真实文件 | `python script/check_index.py` |
| `projects` + `compile` | 扫描仓库全部 `pom.xml` 生成矩阵（当前 64 个可编译工程），逐工程用 JDK 21 执行 `mvn -B -q compile`；`fail-fast: false`，单个工程失败不影响其余工程 | `python script/list_projects.py --json`；各工程内 `mvn -B -q compile` |
| `site` | 在 `site/` 下执行 `npm ci && npm run docs:build` 构建 VitePress 站点 | `cd site && npm ci && npm run docs:build` |

本地脚本当前运行结果：`check_index.py` 输出「应索引条目 65 个，索引内本地链接 72 条，INDEX.md 与仓库内容一致」；`list_projects.py --json` 输出 64 个工程。

> 以上是结构与链接层面的校验，不等价于运行期验证；运行期行为与中间件交互未实机验证。

## 设计取舍与已知限制

- **学习记录定位**：目标是每日积累后端面试题的高质量参考答案与可运行示例，不追求框架化与生产可用性，也不保证每个示例都能直接用于项目。
- **运行期未实机验证**：题目工程以离线编译通过为质量底线；需要中间件的示例未在 CI 中启动容器运行，`docker-compose.yml` 与 `exec:java` 为自备环境时的运行方式，运行结果可能因环境差异需要调整。
- **题库与生成过程依赖本地自动化**：`source-doc/` 的抽题、防重复与「每日 21:00 自动提交」依赖仓库外的本地自动化任务，仓库内只保留脚本与生成结果。
- **周汇总覆盖有限**：`weekly-summary/` 目前只有一份全量质量检查报告，不是连续的每周汇总。
- **算法题解为个人笔记**：`algorithm/` 使用 Obsidian 双链语法编写，GitHub 上以纯文本/表格展示；复杂度与边界分析以笔记内容为准，未经在线评测系统逐题复跑。

## 延伸内容

- **算法库**：[`algorithm/00-算法总览.md`](algorithm/00-算法总览.md)，100 道 LeetCode 真题，覆盖数组/哈希/双指针、链表、栈/队列/单调栈、二叉树、二分、滑动窗口、动态规划、回溯、图/搜索、堆/TopK、贪心/位运算/前缀和、设计类。
- **加分模板**（`bonus/`，每项包含概念文档与可运行示例）：
  - [`01-Actuator指标端点.md`](bonus/01-Actuator指标端点.md)：健康检查、Prometheus 指标、自定义业务指标；示例在 `01-Actuator指标端点/`。
  - [`02-RabbitMQ可靠消费.md`](bonus/02-RabbitMQ可靠消费.md)：生产确认、幂等消费、死信兜底；示例在 `02-RabbitMQ可靠消费/`。
  - [`03-虚拟线程.md`](bonus/03-虚拟线程.md)：Java 21 虚拟线程的适用场景与坑；基准在 `03-虚拟线程/`。
  - [`04-Kafka概念.md`](bonus/04-Kafka概念.md)：与 RabbitMQ 的区别和选型；概念模型在 `04-Kafka概念/`。

## License

[MIT](LICENSE) © 2026 xxinjie21
