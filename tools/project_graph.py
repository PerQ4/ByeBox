#!/usr/bin/env python3
"""Read-only, offline navigation for the current ByeBox source tree. Python 3.10+."""
import argparse
from collections import defaultdict, deque
import json
from pathlib import Path
import re
import sys

ROOT = Path(__file__).resolve().parents[1]
GUIDE = ROOT / "docs/project-map.md"
MODULES = ("app", "tgwsproxy/app")
SYMBOLS = {
    ".kt": r"\b(?:(?:class|interface|object|typealias)\s+|fun\s+(?:<[^>]+>\s+)?(?:[\w.<>?]+\.)?)(\w+)",
    ".rs": r'\b(?:fn|struct|enum|trait|type|const|static)\s+(\w+)',
    ".c": r"^(?:\w[\w *]*?\s+|(?=Java_))(\w+)\s*\(",
    ".h": r"^\w[\w *]*?\s+(\w+)\s*\(",
}


def routes():
    result = {}
    for line in GUIDE.read_text(encoding="utf-8").splitlines():
        if not re.match(r"^\| [a-z][a-z-]+ \|", line):
            continue
        _, name, title, steps, _ = map(str.strip, line.split("|"))
        if name in result:
            raise ValueError(f"Повтор маршрута {name}")
        result[name] = {"title": title, "steps": re.findall(r"`([^`]+)`", steps)}
    if not result:
        raise ValueError("В карте нет маршрутов")
    return result


def files():
    for module in MODULES:
        yield ROOT / module / "build.gradle.kts"
        yield ROOT / module / "src/main/AndroidManifest.xml"
        yield from (ROOT / module / "src/main/res").glob("*/*.xml")
        for source in ("main", "test", "androidTest"):
            for folder in ("java", "kotlin"):
                yield from (ROOT / module / "src" / source / folder).rglob("*.kt")
    yield from (ROOT / "tgwsproxy/src").rglob("*.rs")
    yield from (ROOT / "app/src/main/cpp").rglob("*.[ch]")
    for name in ("settings.gradle.kts", "build.gradle.kts", "version.properties",
                 "build_byedpi.sh", "tgwsproxy/Cargo.toml"):
        yield ROOT / name


def short_name(paths, key):
    if key in paths:
        return key
    found = [path for path in paths if path.endswith("/" + key)]
    if len(found) != 1:
        raise ValueError(f"{key} — " + (", ".join(found) or "файл отсутствует"))
    return found[0]


def index():
    lines, nodes, packages = {}, {}, {}
    public = defaultdict(set)
    resources = defaultdict(set)
    for file in sorted(files()):
        if not file.is_file() or file.is_symlink() or not file.resolve().is_relative_to(ROOT):
            continue
        key = file.relative_to(ROOT).as_posix()
        lines[key] = file.read_text(encoding="utf-8").splitlines()
        nodes[key] = {}
        if "/res/" in key:
            module = key.split("/src/")[0]
            kind = file.parent.name.split("-")[0]
            if kind == "values":
                for n, line in enumerate(lines[key], 1):
                    tag = re.match(r'\s*<(color|string|style|dimen|plurals|bool)\s+name="([\w.]+)"', line)
                    if tag:
                        resources[module, tag[1], tag[2]].add(key)
                        nodes[key].setdefault(tag[2], []).append(n)
            else:
                resources[module, kind, file.stem].add(key)
        if file.suffix not in SYMBOLS:
            continue
        package = next((s.split()[1] for s in lines[key] if s.startswith("package ")), "")
        packages[key] = package
        for n, line in enumerate(lines[key], 1):
            if line.lstrip().startswith(("//", "*", "/*")):
                continue
            match = re.search(SYMBOLS[file.suffix], line)
            if not match:
                continue
            symbol = match[1]
            nodes[key].setdefault(symbol, []).append(n)
            if package and not line.startswith((" ", "\t")) and "private " not in line[:match.start()]:
                public[package + "." + symbol].add(key)

    edges = {}
    errors = []

    def add(target, kind, n):
        if target != src and target in nodes:
            edges.setdefault((src, target, kind), n)

    def kotlin_target(qualified, kind, n):
        matches = public.get(qualified, ())
        if len(matches) == 1:
            add(next(iter(matches)), kind, n)

    for src, code in lines.items():
        kotlin = src.endswith(".kt")
        wildcards = [s.split()[1][:-2] for s in code
                     if kotlin and s.startswith("import ") and s.split()[1].endswith(".*")]
        if src.endswith("/AndroidManifest.xml"):
            module = src.split("/src/")[0]
            gradle = "\n".join(lines[module + "/build.gradle.kts"])
            package = re.search(r'namespace\s*=\s*"([^"]+)"', gradle)[1]
            xml = "\n".join(code)
            for tag in re.finditer(r"<(?:application|service|receiver|activity|provider)\b[^>]*>", xml):
                name = re.search(r'android:name="([^"]+)"', tag[0])
                if name and 'tools:node="remove"' not in tag[0]:
                    fq = package + name[1] if name[1].startswith(".") else name[1]
                    kotlin_target(fq, "manifest", xml.count("\n", 0, tag.start()) + 1)
        for n, line in enumerate(code, 1):
            if line.lstrip().startswith(("//", "*", "/*")):
                continue
            if kotlin or src.endswith(".xml"):
                expression = r"(?<![.\w])R\.(\w+)\.(\w+)" if kotlin else r"@(\w+)/([\w.]+)"
                for kind, name in re.findall(expression, line):
                    for target in sorted(resources.get((src.split("/src/")[0], kind, name), ())):
                        add(target, "resource", n)
            if kotlin:
                if line.startswith("import "):
                    kotlin_target(line.split()[1], "import", n)
                    continue
                if line.startswith("package "):
                    continue
                statement = re.sub(r'"(?:[^"\\]|\\.)*"', '""', line).split("//")[0]
                for name in re.findall(r"(?<![.\w])([A-Z]\w*\b|[a-z]\w*(?=\s*[({]))", statement):
                    local = packages[src] + "." + name
                    if local in public:
                        kotlin_target(local, "same-package", n)
                    else:
                        for pkg in wildcards:
                            kotlin_target(pkg + "." + name, "wildcard-import", n)
            elif src.endswith(".rs"):
                for name in re.findall(r"\b(?:crate::|mod\s+)(\w+)", line):
                    add(f"tgwsproxy/src/{name}.rs", "rust", n)
            elif src.endswith((".c", ".h")):
                match = re.match(r'\s*#include\s+"([^"]+)"', line)
                if match:
                    add(str(Path(src).parent / match[1]), "include", n)
            elif src == "app/build.gradle.kts" and 'project(":tgwsproxy")' in line:
                add("tgwsproxy/app/build.gradle.kts", "gradle", n)
            elif src == "settings.gradle.kts" and line.startswith("include("):
                for module in MODULES:
                    add(module + "/build.gradle.kts", "gradle", n)

        if src.endswith("/NativeProxy.kt"):
            exports = "tgwsproxy/src/lib.rs"
            for name, points in nodes[src].items():
                if name[0].isupper() and "fun " + name + "(" in code[points[0] - 1]:
                    if name not in nodes.get(exports, {}):
                        errors.append("JNA → Rust: " + name)
                    else:
                        add(exports, "JNA", points[0])
        if src.endswith("/ByeDpiProxy.kt"):
            jni = "app/src/main/cpp/byedpi-jni.c"
            for name, points in nodes[src].items():
                if name.startswith("jni"):
                    if not any(s.endswith("_" + name) for s in nodes.get(jni, {})):
                        errors.append("JNI → C: " + name)
                    else:
                        add(jni, "JNI", points[0])
    return nodes, edges, errors


def route_steps(route, nodes, errors):
    for step in route["steps"]:
        key, _, symbol = step.partition("#")
        try:
            path = short_name(nodes, key)
            if symbol and symbol not in nodes[path]:
                raise ValueError(step + " — символ отсутствует")
            yield path + (":" + ",".join(map(str, nodes[path][symbol])) if symbol else "")
        except ValueError as exc:
            errors.append(str(exc))
            yield "? " + str(exc)


def shortest(edges, source, target):
    links = defaultdict(list)
    for (a, b, kind), line in edges.items():
        links[a].append((b, f"{a}:{line} [{kind}]"))
    queue = deque([(source, [])])
    seen = {source}
    while queue:
        node, chain = queue.popleft()
        if node == target:
            return chain + [target]
        for other, label in links[node]:
            if other not in seen:
                queue.append((other, chain + [label]))
                seen.add(other)
    raise ValueError("Путь не найден в статическом графе")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    group = parser.add_mutually_exclusive_group()
    group.add_argument("query", nargs="?", help="маршрут, файл или символ")
    group.add_argument("--refs", metavar="FILE", help="связи файла")
    group.add_argument("--path", nargs=2, metavar=("FROM", "TO"), help="кратчайший путь")
    group.add_argument("--json", action="store_true", help="граф в stdout")
    group.add_argument("--check", action="store_true", help="проверка ссылок и нативных символов")
    args = parser.parse_args()
    flows = routes()
    if not any(vars(args).values()):
        for name, flow in flows.items():
            print(f"{name:12} {flow['title']}")
        return 0
    nodes, edges, errors = index()
    if not (ROOT / "tgwsproxy/src/lib.rs").exists():
        errors.append("Нет tgwsproxy. См. docs/release_process.md")
        print(errors[-1], file=sys.stderr)
    if args.check or args.json:
        for flow in flows.values():
            flow["locations"] = list(route_steps(flow, nodes, errors))
        if args.json:
            json.dump(dict(files=nodes, routes=flows, errors=errors,
                           edges=[dict(src=a, dst=b, kind=k, line=n)
                                  for (a, b, k), n in sorted(edges.items())]),
                      sys.stdout, ensure_ascii=False, indent=1)
            print()
        else:
            print(f"Файлов {len(nodes)}, связей {len(edges)}, маршрутов {len(flows)}")
            for error in sorted(set(errors)):
                print(error, file=sys.stderr)
        return int(bool(errors))
    if args.query in flows:
        print(*route_steps(flows[args.query], nodes, errors), sep="\n")
        return int(bool(errors))
    if args.refs:
        key = short_name(nodes, args.refs)
        print(key)
        for (src, dst, kind), n in sorted(edges.items()):
            if src == key:
                print(f"  :{n} → {dst} [{kind}]")
            elif dst == key:
                print(f"  ← {src}:{n} [{kind}]")
        return 0
    if args.path:
        print(*shortest(edges, *(short_name(nodes, a) for a in args.path)), sep="\n")
        return 0
    results = [f"{file}:{line} {name}" for file, defs in nodes.items()
               for name, points in defs.items() if name == args.query for line in points]
    if not results:
        results = [key for key in nodes if args.query.casefold() in key.casefold()]
    if not results:
        raise ValueError("Совпадений нет")
    print(*results[:30], sep="\n")
    if len(results) > 30:
        print(f"Показано 30 из {len(results)}. Уточните запрос.")
    return 0


if __name__ == "__main__":
    try:
        sys.exit(main())
    except ValueError as error:
        sys.exit(str(error))
