#!/usr/bin/env python3
"""Kotlin source lint for this repo (no JDK needed).

CI compiles the app, but a broken string literal can slip past a naive
brace counter: an unescaped quote ends a literal early and the compiler then
reports a confusing error far away. This script catches the three mistakes
that actually happened while localising the UI:

  1. brace/paren balance, ignoring comments and string contents
  2. a string literal that ends where a `$` follows (an unescaped quote)
  3. a `tr(...)` call that does not have exactly two arguments

Usage: python3 tools/kt_lint.py [files...]   (defaults to app/src/main/java)
Exit code 1 when a problem is found, so it can gate a commit hook.
"""
import pathlib
import sys


def scan(text):
    """Yields (kind, index) pairs for code characters, skipping comments and
    string contents. Kind is 'code', 'string' or 'newline'."""
    i = 0
    n = len(text)
    while i < n:
        c = text[i]
        if c == "\n":
            yield ("newline", i)
            i += 1
            continue
        if c == "/" and i + 1 < n and text[i + 1] == "/":
            while i < n and text[i] != "\n":
                i += 1
            continue
        if c == "/" and i + 1 < n and text[i + 1] == "*":
            j = text.find("*/", i + 2)
            for k in range(i, j if j >= 0 else n):
                if text[k] == "\n":
                    yield ("newline", k)
            i = (j + 2) if j >= 0 else n
            continue
        if c == '"':
            yield ("string", i)
            i += 1
            while i < n and text[i] != '"':
                if text[i] == "\\":
                    i += 1
                elif text[i] == "\n":
                    yield ("newline", i)
                i += 1
            i += 1
            yield ("string", i - 1)
            continue
        yield ("code", i)
        i += 1


def check(path):
    text = path.read_text()
    problems = []

    lines = [1]
    for kind, _ in scan(text):
        if kind == "newline":
            lines.append(lines[-1] + 1)
    # recompute a line index per character offset lazily
    newlines = [i for i, ch in enumerate(text) if ch == "\n"]

    def line_of(offset):
        lo, hi = 0, len(newlines)
        while lo < hi:
            mid = (lo + hi) // 2
            if newlines[mid] < offset:
                lo = mid + 1
            else:
                hi = mid
        return lo + 1

    # 1. balance
    depth = {"(": 0, "{": 0, "[": 0}
    pairs = {")": "(", "}": "{", "]": "["}
    for kind, i in scan(text):
        if kind != "code":
            continue
        c = text[i]
        if c in depth:
            depth[c] += 1
        elif c in pairs:
            depth[pairs[c]] -= 1
    for opener, value in depth.items():
        if value != 0:
            problems.append("unbalanced '%s' (delta %+d)" % (opener, value))

    # 2. string ending right before a '$' (an unescaped inner quote)
    i = 0
    n = len(text)
    while i < n:
        c = text[i]
        if c == "/" and i + 1 < n and text[i + 1] == "/":
            while i < n and text[i] != "\n":
                i += 1
            continue
        if c == "/" and i + 1 < n and text[i + 1] == "*":
            j = text.find("*/", i + 2)
            i = (j + 2) if j >= 0 else n
            continue
        if c != '"':
            i += 1
            continue
        # consume one string literal, remembering where it closed
        i += 1
        while i < n and text[i] != '"':
            if text[i] == "\\":
                i += 1
            i += 1
        close = i
        i += 1
        j = i
        while j < n and text[j] in " \t":
            j += 1
        if j < n and text[j] == "$":
            problems.append(
                "line %d: string ends before a backslash-escaped quote"
                % line_of(close))

    # 3. tr(...) must take exactly two arguments
    i = 0
    while True:
        i = text.find("tr(", i)
        if i < 0:
            break
        if i > 0 and (text[i - 1].isalnum() or text[i - 1] == "_"):
            i += 3
            continue
        j = i + 3
        opened = 1
        commas = 0
        in_str = False
        while j < len(text) and opened > 0:
            c = text[j]
            if in_str:
                if c == "\\":
                    j += 2
                    continue
                if c == '"':
                    in_str = False
            else:
                if c == '"':
                    in_str = True
                elif c in "([{":
                    opened += 1
                elif c in ")]}":
                    opened -= 1
                elif c == "," and opened == 1:
                    commas += 1
            j += 1
        if commas != 1:
            problems.append(
                "line %d: tr() with %d top-level commas"
                % (line_of(i), commas))
        i = j

    return problems


def main(argv):
    root = pathlib.Path(argv[1]) if len(argv) > 1 else None
    if root is None:
        files = sorted(pathlib.Path("app/src/main/java").rglob("*.kt"))
    elif root.is_file():
        files = [root]
    else:
        files = sorted(root.rglob("*.kt"))
    failures = 0
    for path in files:
        for problem in check(path):
            failures += 1
            print("%s: %s" % (path, problem))
    print("checked %d files, %d problems" % (len(files), failures))
    return 1 if failures else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
