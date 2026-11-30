"""Lightweight PR boundary check. Never selects builds or authorizes a task."""
import json
import os
import re
import subprocess
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
PROJECT = re.compile(r"projects/[A-Za-z0-9_.-]+")
ROOT_FILES = {
    "build.gradle", "build.gradle.kts", "settings.gradle", "settings.gradle.kts",
    "gradle.properties", "build-profile.json", "integration.json", "art-review.json",
}
SCENARIO_PREFIX = "tools/qa/scenarios/"
SCOPE_LINE = re.compile(r"^Project-Scope:\s*(.*?)\s*$", re.MULTILINE)


def project_id(value):
    return value == "." or (
        isinstance(value, str) and PROJECT.fullmatch(value) is not None
        and value.split("/")[-1] not in (".", "..", "_root")
    )


def parse_scope(branch, body=""):
    """Legacy names are advisory; reserved prefixes are strict, not a bypass."""
    parts = branch.split("/")
    mode = parts[0]
    if mode == "product":
        if len(parts) < 3 or not all(parts):
            raise ValueError("Use product/<project-directory>/<topic> (or product/_root/<topic>)")
        project = "." if parts[1] == "_root" else "projects/" + parts[1]
        if not project_id(project):
            raise ValueError("Invalid product project directory")
        return mode, {project}
    if mode == "integration":
        if len(parts) < 2 or not all(parts):
            raise ValueError("Use integration/<topic>")
        matches = SCOPE_LINE.findall(body or "")
        if len(matches) != 1:
            raise ValueError("Integration PR requires one Project-Scope: projects/a, projects/b line")
        values = [part.strip() for part in matches[0].split(",")]
        if not values or not all(project_id(p) for p in values) or len(set(values)) != len(values):
            raise ValueError("Project-Scope must contain unique exact project paths")
        return mode, set(values)
    if mode == "infra":
        if len(parts) < 2 or not all(parts):
            raise ValueError("Use infra/<topic>")
        return mode, set()
    return "advisory", set()


def direct_owner(path):
    parts = path.split("/")
    if len(parts) >= 3 and parts[0] == "projects" and project_id("/".join(parts[:2])):
        return "/".join(parts[:2])
    if path in ROOT_FILES or path.startswith("src/"):
        return "."
    return None


def scenario_owners(profiles):
    """Only exact declared scenario paths grant ownership; watch globs never do."""
    result = {}
    for project, profile in profiles:
        if not project_id(project) or not isinstance(profile, dict):
            continue
        qa = profile.get("qa")
        if not isinstance(qa, dict):
            continue
        for key in ("scenario", "player_scenario"):
            path = qa.get(key)
            if isinstance(path, str) and path.startswith(SCENARIO_PREFIX):
                result.setdefault(path, set()).add(project)
    return result


def assess(branch, body, paths, profiles=()):
    mode, allowed = parse_scope(branch, body)
    owners = scenario_owners(profiles)
    touched, shared, violations = set(), [], []
    for path in sorted(set(paths)):
        direct = direct_owner(path)
        owned = {direct} if direct is not None else owners.get(path, set())
        if owned:
            touched.update(owned)
        else:
            shared.append(path)
        if mode in ("product", "integration"):
            if not owned:
                violations.append((path, "outside product scope; shared changes need a separate infra PR"))
            elif not owned <= allowed:
                violations.append((path, "outside declared project scope: " + ", ".join(sorted(owned - allowed))))
        elif mode == "infra" and owned:
            violations.append((path, "product-owned path; use its own product/integration PR"))
    return {
        "mode": mode, "allowed": sorted(allowed), "touched": sorted(touched),
        "shared": shared, "violations": violations,
        "mixed": len(touched) > 1 or bool(touched and shared),
    }


def git(root, *args):
    return subprocess.check_output(["git", *args], cwd=root, text=True, timeout=30)


def _merge_base(root, base, head):
    try:
        return git(root, "merge-base", base, head).strip()
    except subprocess.CalledProcessError:
        # actions/checkout commonly fetches only the synthetic merge commit.
        # Fetch the exact event base before calculating the range; never
        # substitute the newer target branch tip or silently weaken the diff.
        git(root, "fetch", "--no-tags", "--depth=1", "origin", base)
        return git(root, "merge-base", base, head).strip()


def pr_range(root, payload):
    """Default Actions checkout is the test merge; compare its actual first parent."""
    pr = payload.get("pull_request", {})
    base, head = pr.get("base", {}).get("sha"), pr.get("head", {}).get("sha")
    if not all(isinstance(s, str) and re.fullmatch(r"[a-f0-9]{40}", s) for s in (base, head)):
        raise ValueError("Missing exact PR base/head")
    parents = git(root, "rev-list", "--parents", "-n", "1", "HEAD").split()
    if len(parents) == 3 and parents[1:] == [base, head]:
        return base, "HEAD"
    if len(parents) == 3 and parents[2] == head:
        # The merge ref is the actual test merge: its first parent is the
        # current target tip and its tree contains the exact PR result.
        # Diffing first-parent..merge avoids shallow-history assumptions and
        # excludes unrelated target-branch changes.
        return parents[1], "HEAD"
    if parents and parents[0] == head:
        # Non-default full checkout: use merge-base, never compare unrelated
        # changes on the target branch. Fetch the exact event base if shallow.
        return _merge_base(root, base, head), head
    raise ValueError("Checkout does not match PR event; cannot verify exact PR diff")


def changed_paths(root, base, head):
    # Disable rename detection so a cross-project move checks BOTH paths.
    return git(root, "diff", "--name-only", "--no-renames", "-z", base, head).split("\0")[:-1]


def profiles_at(root, ref):
    """Read both snapshots only when external scenario ownership matters."""
    names = git(root, "ls-tree", "-r", "--name-only", "-z", ref).split("\0")
    for path in names:
        if path == "build-profile.json":
            project = "."
        elif path.endswith("/build-profile.json") and project_id(path.rsplit("/", 1)[0]):
            project = path.rsplit("/", 1)[0]
        else:
            continue
        try:
            profile = json.loads(git(root, "show", ref + ":" + path))
        except (ValueError, subprocess.SubprocessError) as exc:
            # Unknown ownership must not turn a shared scenario into an owned one.
            raise ValueError("Cannot resolve scenario ownership from " + path) from exc
        yield project, profile


def main():
    if os.getenv("GITHUB_EVENT_NAME") != "pull_request":
        print("PROJECT SCOPE NOT_APPLICABLE: not a PR event")
        return 0
    branch = os.getenv("GITHUB_HEAD_REF", "")
    strict = branch.split("/")[0] in ("product", "integration", "infra")
    try:
        payload = json.loads(Path(os.environ["GITHUB_EVENT_PATH"]).read_text(encoding="utf-8"))
        pr = payload["pull_request"]
        if pr["head"]["ref"] != branch:
            raise ValueError("PR branch mismatch")
        base, head = pr_range(ROOT, payload)
        paths = changed_paths(ROOT, base, head)
        profiles = []
        if any(path.startswith(SCENARIO_PREFIX) for path in paths):
            profiles = [*profiles_at(ROOT, base), *profiles_at(ROOT, head)]
        result = assess(branch, pr.get("body"), paths, profiles)
    except (OSError, ValueError, KeyError, TypeError, subprocess.SubprocessError) as exc:
        print("PROJECT SCOPE NOT_VERIFIED: " + str(exc))
        return 1 if strict else 0
    print("PROJECT SCOPE " + json.dumps(result, ensure_ascii=True, sort_keys=True))
    if result["violations"]:
        print("PROJECT SCOPE BLOCKED: separate or correct the out-of-scope changes")
        return 1
    if result["mode"] == "advisory":
        print("PROJECT SCOPE ADVISORY: review mixed changes" if result["mixed"]
              else "PROJECT SCOPE ADVISORY: existing/unscoped branch")
    else:
        print("PROJECT SCOPE PASS: declared path boundaries only")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
