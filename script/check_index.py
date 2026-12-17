#!/usr/bin/env python3
"""校验 INDEX.md 是否覆盖了仓库里的练习内容，以及索引链接是否都指向真实文件。

检查两类问题：
- 索引里缺失：下列内容没有出现在 INDEX.md 里
  - daily-task/ 下的每个练习目录
  - algorithm/00-算法总览.md（算法库入口）
  - bonus/ 下的每个 Markdown
- 索引里有但文件不存在：INDEX.md 里的本地链接指向的路径不存在。

有问题时退出码为 1，全部一致时为 0。同一个条目的主题清单与时间线各出现一次是正常的，不算问题。
"""

import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
INDEX = ROOT / "INDEX.md"
TASK_DIR = ROOT / "daily-task"
BONUS_DIR = ROOT / "bonus"
ALGO_OVERVIEW = ROOT / "algorithm" / "00-算法总览.md"

# Markdown 行内链接：[文本](目标)；目标里可能带 #锚点，比较前先去掉
LINK_RE = re.compile(r"\[[^\]]*\]\(([^)]+)\)")


def local_links(text):
    """取出文本里的本地链接目标，忽略外链与纯锚点。"""
    links = []
    for raw in LINK_RE.findall(text):
        target = raw.split("#", 1)[0].strip().replace("\\", "/")
        if not target or "://" in target or target.startswith("mailto:"):
            continue
        links.append(target)
    return links


def relative(path):
    """把绝对路径换成 INDEX.md 里使用的正斜杠相对路径。"""
    return path.relative_to(ROOT).as_posix()


def required_entries():
    """返回必须出现在 INDEX.md 里的内容条目（目录或文件）。"""
    entries = []
    if TASK_DIR.is_dir():
        entries += [
            d for d in sorted(TASK_DIR.iterdir()) if d.is_dir() and not d.name.startswith(".")
        ]
    if ALGO_OVERVIEW.is_file():
        entries.append(ALGO_OVERVIEW)
    if BONUS_DIR.is_dir():
        entries += sorted(BONUS_DIR.glob("*.md"))
    return entries


def is_indexed(entry, links):
    """目录只要有链接指向其内部文件即算已索引；文件要求链接完全一致。"""
    target = relative(entry)
    if entry.is_dir():
        return any(link.startswith(target + "/") for link in links)
    return target in links


def main():
    if not INDEX.is_file():
        print("找不到索引文件：%s" % INDEX)
        return 1

    links = set(local_links(INDEX.read_text(encoding="utf-8")))
    entries = required_entries()

    missing_in_index = [relative(e) for e in entries if not is_indexed(e, links)]
    missing_on_disk = sorted(link for link in links if not (ROOT / link).exists())

    print("应索引条目 %d 个，索引内本地链接 %d 条" % (len(entries), len(links)))

    if missing_in_index:
        print("\n[索引里缺失] %d 个条目没有出现在 INDEX.md：" % len(missing_in_index))
        for item in missing_in_index:
            print("  - %s" % item)

    if missing_on_disk:
        print("\n[索引里有但文件不存在] %d 条链接指向的路径不存在：" % len(missing_on_disk))
        for item in missing_on_disk:
            print("  - %s" % item)

    if missing_in_index or missing_on_disk:
        print("\n结论：INDEX.md 与仓库内容不一致，请补齐或修正后重试。")
        return 1

    print("\n结论：INDEX.md 与仓库内容一致。")
    return 0


if __name__ == "__main__":
    sys.exit(main())
