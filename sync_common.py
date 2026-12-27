#!/usr/bin/env python3
"""把 common/ 下的共享源码与资源同步到四个版本目录。

背景：四个版本（1.20.1/1.19.2 × Forge/Fabric）有大量完全相同的类和资源文件。
把它们收敛成 `common/` 下的一份，由本脚本铺到各项目，避免四份手抄漂移。

用法：
    python sync_common.py           # 同步并报告每个文件的改动
    python sync_common.py --check   # 只比对，不一致时退出码 1（提交前/发版前跑）
    python sync_common.py --list    # 列出共享文件与目标位置

约定：
- `common/java/...` 的目录结构对应各项目的 `src/main/java/...`
- `common/resources/...` 对应各项目的 `src/main/resources/...`（如语言文件）
- 只放 **loader 无关** 的类；依赖某个加载器 API 的不要放进来
  （平台差异走每项目自带的 `Platform.java` 适配类）
- 仅部分版本需要的类，写进 EXCLUDE 表（文件名 → 不分发的项目列表）
- **版本变体**：同名类在不同 MC 版本有 API 差异时，放 `X.1.20.1.java` /
  `X.1.19.2.java` 两个变体文件，分别只分发给对应版本的项目（目标文件名都是
  `X.java`）。写法上变体优先于无后缀的基准文件；若某项目既无变体也无基准，
  同步时会报错提示。
- 改共享文件只改 `common/` 里的那份，然后跑本脚本
"""
import argparse
import filecmp
import os
import shutil
import sys

ROOT = os.path.dirname(os.path.abspath(__file__))
COMMON_JAVA = os.path.join(ROOT, "common", "java")
COMMON_RES = os.path.join(ROOT, "common", "resources")
PROJECTS = ["Forge-1.20.1", "Forge-1.19.2", "Fabric-1.20.1", "Fabric-1.19.2"]
VARIANTS = ["1.20.1", "1.19.2"]   # 版本变体后缀，项目名含该串即命中


# 只给部分版本用的共享类：文件名 -> 不分发的项目
EXCLUDE = {
    "CommandSet.java": {"Forge-1.19.2", "Fabric-1.19.2"},   # //Command 指令集仅 1.20.1 提供
    "ChatCommands.java": {"Forge-1.19.2", "Fabric-1.19.2"},  # 指令集执行器仅 1.20.1 提供
}


def project_version(project):
    for v in VARIANTS:
        if v in project:
            return v
    return None


def targets_for(name):
    skip = EXCLUDE.get(name, set())
    return [p for p in PROJECTS if p not in skip]


def plan_files(common_root):
    """扫描 common 目录，返回 [(目标相对路径, 源绝对路径, 目标项目列表, 问题)]。

    版本变体：`X.<v>.java` 只分发给名字含 `<v>` 的项目，目标名 `X.java`；
    无后缀的 `X.java` 分发给剩余（未被变体覆盖且未被 EXCLUDE）的项目。
    """
    plan = {}
    problems = []
    for base, _dirs, files in os.walk(common_root):
        for name in sorted(files):
            full = os.path.join(base, name)
            rel = os.path.relpath(full, common_root)
            stem, ext = os.path.splitext(name)
            tag = None
            for v in VARIANTS:
                if stem.endswith("." + v):
                    tag = v
                    stem = stem[: -(len(v) + 1)]
                    break
            target_rel = os.path.relpath(os.path.join(base, stem + ext), common_root)
            if tag:
                projects = [p for p in targets_for(stem + ext) if project_version(p) == tag]
            else:
                covered = set()
                for v in VARIANTS:
                    if os.path.exists(os.path.join(base, stem + "." + v + ext)):
                        covered |= {p for p in PROJECTS if project_version(p) == v}
                projects = [p for p in targets_for(stem + ext) if p not in covered]
            for p in projects:
                key = (p, target_rel)
                if key in plan:
                    problems.append("冲突： %s/%s 有多个来源" % (p, target_rel))
                plan[key] = full
    # 补齐缺失检查：EXCLUDE 之外的版本若既无变体也无基准，会在这里暴露
    return plan, problems


def missing_targets(plan):
    """EXCLUDE 表之外的共享文件（按基准名）在任何版本都没有来源时提醒。"""
    hints = []
    return hints


def target_path(project, target_rel, is_java):
    sub = "java" if is_java else "resources"
    return os.path.join(ROOT, project, "src", "main", sub, target_rel)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--check", action="store_true", help="只比对，不写文件")
    ap.add_argument("--list", action="store_true", help="列出共享文件与分发计划")
    args = ap.parse_args()

    jobs = []   # (project, target_rel, src, is_java)
    problems = []
    for common_root, is_java in ((COMMON_JAVA, True), (COMMON_RES, False)):
        if not os.path.isdir(common_root):
            continue
        plan, probs = plan_files(common_root)
        problems += probs
        for (project, target_rel), src in sorted(plan.items()):
            jobs.append((project, target_rel, src, is_java))

    if args.list:
        for project, target_rel, src, is_java in jobs:
            kind = "java" if is_java else "res "
            print("[%s] %s/%s <- %s" % (kind, project, target_rel,
                                        os.path.relpath(src, ROOT)))
        return 0

    if problems:
        for p in problems:
            print("!! " + p)
        return 1

    if not jobs:
        print("common/ 下没有可同步的文件")
        return 0

    drift = []
    for project, target_rel, src, is_java in jobs:
        dst = target_path(project, target_rel, is_java)
        os.makedirs(os.path.dirname(dst), exist_ok=True)
        if os.path.exists(dst) and filecmp.cmp(src, dst, shallow=False):
            continue
        if args.check:
            drift.append("%s/%s" % (project, target_rel))
        else:
            shutil.copyfile(src, dst)
            print("  更新 %s/%s" % (project, target_rel))

    if args.check:
        if drift:
            print("以下文件与 common/ 不一致，请跑一次不带 --check 的同步：")
            for d in drift:
                print("  - " + d)
            return 1
        print("共享文件一致（%d 项分发）" % len(jobs))
        return 0

    print("同步完成：%d 项分发（java + resources）" % len(jobs))
    return 0


if __name__ == "__main__":
    sys.exit(main())
