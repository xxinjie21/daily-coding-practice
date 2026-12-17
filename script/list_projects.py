#!/usr/bin/env python3
"""扫描仓库里所有可编译的 Maven 工程，供 CI 编译矩阵使用。

工程判定：目录下存在 pom.xml，且该目录不在生成物或非 Maven 目录里
（target/、node_modules/、site/ 下的同步文档等）。

用法：
  python3 script/list_projects.py         # 人类可读清单，并打印工程总数
  python3 script/list_projects.py --json  # GitHub Actions 矩阵（JSON 数组）
"""

import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent

# 生成物与非 Maven 工程目录：命中任一层即跳过
SKIP_DIRS = {"target", "node_modules", "site"}


def find_projects():
    """返回所有工程目录（相对仓库根目录、正斜杠形式），按路径排序。"""
    projects = []
    for pom in ROOT.rglob("pom.xml"):
        rel = pom.relative_to(ROOT)
        # 隐藏目录（.git、.workbuddy 等）与生成目录不算工程
        if any(part in SKIP_DIRS or part.startswith(".") for part in rel.parts):
            continue
        projects.append(rel.parent.as_posix())
    return sorted(projects)


def main():
    # 统一按 UTF-8 输出，避免 Windows 控制台默认编码把中文路径写坏
    if hasattr(sys.stdout, "reconfigure"):
        sys.stdout.reconfigure(encoding="utf-8")

    projects = find_projects()

    if "--json" in sys.argv[1:]:
        # ensure_ascii 保持输出为纯 ASCII，写进 GITHUB_OUTPUT 时不依赖终端编码；
        # fromJSON 会在 workflow 里还原成真实的中文路径。
        matrix = [{"project": project} for project in projects]
        print(json.dumps(matrix, ensure_ascii=True, separators=(",", ":")))
        return 0

    print("共 %d 个可编译工程：" % len(projects))
    for project in projects:
        print("  - %s" % project)
    return 0


if __name__ == "__main__":
    sys.exit(main())
