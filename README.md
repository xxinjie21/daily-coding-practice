# daily-coding-practice

[![compile-daily](https://github.com/xxinjie21/daily-coding-practice/actions/workflows/compile-daily.yml/badge.svg)](https://github.com/xxinjie21/daily-coding-practice/actions/workflows/compile-daily.yml)

日常后端代码刷题仓库，每日生成一道后端场景面试完整解决方案。

## 仓库说明

1. `source-doc`：手动放入的 Markdown（.md）后端面试题库，自动化每日读取抽题
2. `daily-task`：每日独立刷题文件夹，**一题一个目录**，每题一份 `题解.md`（一句话题目 + 生活比喻 + 怎么做 + 一句提醒）加一个可运行的 Maven 工程 `code/`
3. `weekly-summary`：每周自动汇总本周所有面试知识点
4. `script`：自动化 Git 提交脚本

## 生成规则

每日自动抽取一道分布式 / 中间件 / MySQL / 高并发面试题，产出完整落地代码方案，持续更新面试实战案例。

## 目录结构

```
daily-coding-practice/
├── source-doc/                # 手动放入的 Markdown 题库（.md），自动化读取抽题
├── daily-task/                # WorkBuddy 自动生成的每日题目目录
│   └── 2026-09-27-OAuth2授权与令牌/   # 每日独立文件夹（一天一题，目录名带题目主题）
│       ├── 题解.md             # 单文档：一句话题目 + 生活比喻 + 怎么做 + 一句提醒
│       └── code/
│           ├── pom.xml              # Maven 工程（Java 17 / UTF-8）
│           ├── docker-compose.yml   # 仅需中间件时生成（Redis / MySQL / Kafka 等）
│           └── src/main/java/
│               └── Demo.java        # 可运行演示代码
├── weekly-summary/            # 每周自动汇总文档
├── script/
│   ├── auto_git.sh            # 自动提交推送脚本
│   ├── check_index.py         # 校验 INDEX.md 是否覆盖全部练习内容
│   └── list_projects.py       # 扫描全部 Maven 工程，生成 CI 编译矩阵
└── README.md
```

## 代码约定

- **必须使用原生技术栈**：涉及 Redis 就写真实 Redis 命令 / 客户端 API（Jedis），涉及 MySQL 就写真实 SQL（JDBC + `EXPLAIN`），涉及消息队列就写 Kafka 原生 API。**不允许用 `ConcurrentHashMap` 之类的内存对象仿真中间件。**
- **代码精简、可读性优先**：只保留演示核心机制所必需的代码，不堆砌用不到的分支与配置；单个 `Demo.java` 尽量控制在 300 行以内，注释讲清"为什么"而不是逐行翻译代码。
- **必须能编译通过**：每个工程都要过 `mvn -o -q compile`（Java 17 / UTF-8）。依赖的中间件由该题的 `docker-compose.yml` 拉起，能起容器时再跑一遍 `exec:java` 做运行自检。

> 注：2026-09-27 已把此前的 41 个历史任务**全部回炉改造**完成（含 2026-09-27 当天），旧的单文件仿真版 `code/Demo.java` 已删除；此后又新增到现在的 60 个，完整目录见 `INDEX.md`。
> 每个工程都要求离线可编译（Java 17 / UTF-8），由 GitHub Actions 矩阵编译把关；需要中间件的任务都附了 `docker-compose.yml`，在 `code/` 下 `docker compose up -d && mvn -q compile exec:java` 即可运行。
> 运行期行为尚未实机验证（改造时未启动任何中间件）。

## 本地使用

把你的后端面试题库以 `.md` 文档放进 `source-doc/`（格式见该目录下的 `格式说明.md`），每日 21:00 自动化任务会自动读取、随机抽一道未生成过的题，生成 `题解.md` + `code/`（Maven 工程）并提交推送。

如需手动提交当日题目：

```bash
bash script/auto_git.sh
```

## CI

`.github/workflows/compile-daily.yml` 在 push 到 `main` 和 pull request 时运行，包含三类检查：

- **index**：`script/check_index.py` 校验 `INDEX.md` 是否覆盖全部练习，且索引里的本地链接都指向真实文件。
- **compile（矩阵）**：`script/list_projects.py` 扫描仓库里全部 `pom.xml` 生成矩阵，每个工程一个独立 job，使用 JDK 21（Temurin），在该工程目录执行 `mvn -B -q compile`；`fail-fast: false`，单个工程失败不影响其余工程。
- **site**：在 `site/` 下执行 `npm ci && npm run docs:build` 构建 VitePress 知识库。

矩阵覆盖当前 **64 个可编译工程**：`daily-task/` 下 60 个练习工程，外加 `bonus/` 下 4 个模板工程。新增练习只要带 `code/pom.xml` 就会自动进入矩阵，无需修改 workflow。

本地查看矩阵清单：

```bash
python3 script/list_projects.py --json
```

## 延伸内容

- `algorithm/`：**100 道 LeetCode 真题**题解，每题 Java + Python、思路、复杂度、易错点与 Mermaid 图，入口 `algorithm/00-算法总览.md`（Obsidian 可直接打开）。
- `bonus/`：低成本加分模板（概念文档 + 可运行示例）
  - `01-Actuator指标端点.md`：健康检查、Prometheus 指标、自定义业务指标；可运行示例在 `01-Actuator指标端点/`。
  - `02-RabbitMQ可靠消费.md`：生产确认、幂等消费、死信兜底；可运行示例在 `02-RabbitMQ可靠消费/`。
  - `03-虚拟线程.md`：Java 21 虚拟线程的适用场景与坑；可运行基准在 `03-虚拟线程/`。
  - `04-Kafka概念.md`：与 RabbitMQ 的区别和选型；可运行概念模型在 `04-Kafka概念/`。

## 知识库站点

`site/` 是 VitePress 知识库：首页提供「按主题 / 按时间」两个入口，侧栏按主题聚合 60 天题解，并收录算法库、加分模板与每周总结。站点支持中文界面、本地搜索、暗色模式和代码高亮。

本地预览：

```bash
cd site
npm install
npm run docs:dev
```

构建静态站点：

```bash
cd site
npm install
npm run docs:build
```

产物在 `site/.vitepress/dist/`，可用 `npm run docs:preview` 本地预览。构建前会把 Markdown 同步到 `site/docs/`（已被 `.gitignore` 忽略），不会修改原始练习目录。
