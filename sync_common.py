#!/usr/bin/env python3
"""把 common/ 下的共享源码同步到四个版本目录。

背景：四个版本（1.20.1/1.19.2 × Forge/Fabric）有大量完全相同的类。
把它们收敛成 `common/` 下的一份，由本脚本铺到各项目，避免四份手抄漂移。

用法：
    python sync_common.py           # 同步并报告每个文件的改动
    python sync_common.py --check   # 只比对，不一致时退出码 1（提交前/发版前跑）
    python sync_common.py --list    # 列出共享文件与目标位置

约定：
- `common/java/...` 的目录结构对应各项目的 `src/main/java/...`
- 只放 **loader 无关** 的类；依赖 MC 或某个加载器 API 的不要放进来
- 仅部分版本需要的类，写进 EXCLUDE 表（文件名 → 不分发的项目列表）
- 改共享类只改 `common/` 里的那份，然后跑本脚本
"""
import argparse
import filecmp
import os
import shutil
import sys

ROOT = os.path.dirname(os.path.abspath(__file__))
COMMON = os.path.join(ROOT, "common", "java")
PROJECTS = ["Forge-1.20.1", "Forge-1.19.2", "Fabric-1.20.1", "Fabric-1.19.2"]


# 只给部分版本用的共享类：文件名 -> 不分发的项目
EXCLUDE = {
    "CommandSet.java": {"Forge-1.19.2", "Fabric-1.19.2"},   # //Command 指令集仅 1.20.1 提供
}


def targets_for(name):
    skip = EXCLUDE.get(name, set())
    return [p for p in PROJECTS if p not in skip]


def shared_files():
    """返回 [(common 相对路径, 绝对路径), ...]"""
    out = []
    for base, _dirs, files in os.walk(COMMON):
        for name in sorted(files):
            if not name.endswith(".java"):
                continue
            full = os.path.join(base, name)
            rel = os.path.relpath(full, COMMON)
            out.append((rel, full))
    return out


def target(project, rel):
    return os.path.join(ROOT, project, "src", "main", "java", rel)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--check", action="store_true", help="只比对，不写文件")
    ap.add_argument("--list", action="store_true", help="列出共享文件")
    args = ap.parse_args()

    files = shared_files()
    if not files:
        print("common/ 下没有 .java 文件")
        return 0

    if args.list:
        for rel, _ in files:
            print(rel)
        return 0

    drift = []
    for rel, src in files:
        for project in targets_for(os.path.basename(rel)):
            dst = target(project, rel)
            os.makedirs(os.path.dirname(dst), exist_ok=True)
            if os.path.exists(dst) and filecmp.cmp(src, dst, shallow=False):
                continue
            if args.check:
                drift.append("%s/%s" % (project, rel))
            else:
                shutil.copyfile(src, dst)
                print("  更新 %s/%s" % (project, rel))

    if args.check:
        if drift:
            print("以下文件与 common/ 不一致，请跑一次不带 --check 的同步：")
            for d in drift:
                print("  - " + d)
            return 1
        print("共享源码一致（%d 个文件 × %d 个项目）" % (len(files), len(PROJECTS)))
        return 0

    print("同步完成：%d 个共享文件 → %d 个项目" % (len(files), len(PROJECTS)))
    return 0


if __name__ == "__main__":
    sys.exit(main())
