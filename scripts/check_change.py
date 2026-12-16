#!/usr/bin/env python3
"""Check a working-tree diff and optionally a commit message against house rules."""

import argparse
import re
import subprocess
import sys

EMOJI_RANGES = (
    (0x1F000, 0x1FAFF),
    (0x2600, 0x27BF),
    (0x2B00, 0x2BFF),
    (0x1F1E6, 0x1F1FF),
)
CODE_EXTENSIONS = {
    ".py", ".js", ".jsx", ".ts", ".tsx", ".go", ".rs", ".java", ".kt",
    ".rb", ".php", ".c", ".cc", ".cpp", ".h", ".hpp", ".cs", ".swift",
    ".scala", ".sh", ".bash", ".sql",
}
COMMENT_PREFIX = re.compile(r"^\s*(//+|#|/\*|\*)")
CODE_SIGNAL = re.compile(
    r"(;|\{|\}|\(|\)|==|!=|<=|>=|\+=|-=|\bdef\s|\bclass\s|\breturn\s|"
    r"\bimport\s|\bfunction\s|\bconst\s|\blet\s|\bvar\s|\bprint\(|"
    r"\bconsole\.|\bif\s*\(|\bfor\s*\(|\bSELECT\s|\bINSERT\s)"
)
TODO_MARKER = re.compile(r"\b(TODO|FIXME|XXX|HACK)\b")
COMMIT_RE = re.compile(
    r"^(feat|fix|docs|refactor|perf|test|build|ci|chore|revert)"
    r"(\([a-z0-9._/ -]+\))?!?: .{1,72}$"
)


def run_git(args):
    try:
        result = subprocess.run(
            ["git", *args], capture_output=True, text=True, check=False
        )
    except FileNotFoundError:
        print("SKIP: git is not installed")
        return None
    if result.returncode != 0:
        print("SKIP: not a git repository or git command failed")
        return None
    return result.stdout


def is_emoji(char):
    code = ord(char)
    return any(start <= code <= end for start, end in EMOJI_RANGES) or code in (0xFE0F, 0x20E3)


def find_emoji(text):
    return sorted({char for char in text if is_emoji(char)})


def check_diff(errors, warnings):
    diff = run_git(["diff", "HEAD", "--", "."])
    if diff is None:
        return

    path = None
    checked = 0
    for line in diff.splitlines():
        if line.startswith("+++ b/"):
            path = line[6:]
            continue
        if not line.startswith("+") or line.startswith("+++"):
            continue
        content = line[1:]
        checked += 1
        found = find_emoji(content)
        if found:
            errors.append(f"{path}: emoji in added line: {' '.join(found)} -> {content.strip()[:80]}")
        if path and "." + path.rsplit(".", 1)[-1].lower() in CODE_EXTENSIONS:
            if COMMENT_PREFIX.match(content) and CODE_SIGNAL.search(content):
                if not re.match(r"^\s*#\s*(noqa|type:|pragma|ruff| pylint:)", content):
                    errors.append(f"{path}: possible commented-out code: {content.strip()[:80]}")
        if TODO_MARKER.search(content):
            warnings.append(f"{path}: TODO/FIXME marker added: {content.strip()[:80]}")

    print(f"Diff: scanned {checked} added lines.")


def check_message(raw, errors):
    message = raw.strip()
    if not message:
        errors.append("Commit message is empty")
        return
    subject = message.splitlines()[0]
    if not COMMIT_RE.match(subject):
        errors.append(
            "Commit subject must match: type(scope): imperative summary "
            "(lowercase type, <=72 chars, no trailing period)"
        )
    if subject.endswith("."):
        errors.append("Commit subject must not end with a period")
    found = find_emoji(subject)
    if found:
        errors.append(f"Commit subject contains emoji: {' '.join(found)}")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--message", help="commit subject to validate")
    parser.add_argument("--message-file", help="file containing the commit message")
    args = parser.parse_args()

    errors = []
    warnings = []

    check_diff(errors, warnings)

    raw = args.message
    if args.message_file:
        try:
            with open(args.message_file, encoding="utf-8") as handle:
                raw = handle.read()
        except OSError as exc:
            errors.append(f"Cannot read message file: {exc}")
    if raw is not None:
        check_message(raw, errors)

    for warning in warnings:
        print(f"WARN  {warning}")
    for error in errors:
        print(f"ERROR {error}")

    if errors:
        print(f"FAILED: {len(errors)} error(s), {len(warnings)} warning(s)")
        return 1
    print(f"OK: 0 error(s), {len(warnings)} warning(s)")
    return 0


if __name__ == "__main__":
    sys.exit(main())
