#!/usr/bin/env python3
"""A tiny MODEL of the CMake features used by the test fixtures (see fixtures/README.md). Not CMake."""
import os, re, sys, time

ELF = (b"\x7fELF\x02\x01\x01\x00" + bytes(8) + (3).to_bytes(2, "little") + (0xB7).to_bytes(2, "little")
       + (1).to_bytes(4, "little") + bytes(24) + (0).to_bytes(4, "little") + (64).to_bytes(2, "little")
       + (56).to_bytes(2, "little") + (0).to_bytes(2, "little") + (64).to_bytes(2, "little") + bytes(4))
args = sys.argv[1:]

if "--build" in args:                                   # ---- build mode: resumable fake compile
    print("FAKE-CMAKE build args:", " ".join(args), flush=True)
    total, step = int(os.environ.get("MOCK_TOTAL", "1")), float(os.environ.get("MOCK_STEP", "0"))
    n = int(open("progress").read()) if os.path.exists("progress") else 0
    try:
        while n < total:
            time.sleep(step); n += 1; open("progress", "w").write(str(n))
    except KeyboardInterrupt:
        sys.exit(130)
    if os.environ.get("MOCK_RC"):
        sys.exit(int(os.environ["MOCK_RC"]))
    open("libtdjni.so", "wb").write(ELF)
    sys.exit(0)

# ---- configure mode
cache = {}
src = None
for a in args:
    if a.startswith("-D") and "=" in a:
        k, v = a[2:].split("=", 1); cache[k.split(":")[0]] = v
    elif not a.startswith("-"):
        src = a
V = dict(cache)
V.setdefault("CMAKE_CXX_FLAGS_RELWITHDEBINFO", "-O2 -g -DNDEBUG")
V.setdefault("CMAKE_CXX_FLAGS", ""); V.setdefault("CMAKE_C_FLAGS", ""); V.setdefault("CMAKE_SHARED_LINKER_FLAGS", "")
opts, snapshot = [], None

def expand(s):
    s = re.sub(r"\$ENV\{([^}]*)\}", lambda m: os.environ.get(m.group(1), ""), s)
    while re.search(r"\$\{[^${}]*\}", s):
        s = re.sub(r"\$\{([^${}]*)\}", lambda m: V.get(m.group(1), ""), s)
    return s

def tokens(text):   # (value, quoted)
    out = []
    for m in re.finditer(r'"((?:[^"\\]|\\.)*)"|([^\s"]+)', text):
        out.append((m.group(1), True) if m.group(1) is not None else (m.group(2), False))
    return out

def truthy(v): return v not in ("", "0", "OFF", "FALSE", "NO", "N", "IGNORE", "NOTFOUND")

def cond(text):
    toks = tokens(text); i = 0
    def operand(t):
        val, q = t
        return expand(val) if q else (V.get(val, val if val.isdigit() else ""))
    def atom():
        nonlocal i
        if toks[i][0] == "NOT": i += 1; return not atom()
        left = operand(toks[i]); i += 1
        if i < len(toks) and toks[i][0] == "STREQUAL":
            right = operand(toks[i + 1]); i += 2; return left == right
        return truthy(left)
    r = atom()
    while i < len(toks) and toks[i][0] == "AND":
        i += 1; r = atom() and r
    return r

def parse(lines):
    root, stack = [], []
    cur = root
    for ln in lines:
        ln = ln.strip()
        if not ln or ln.startswith("#"): continue
        m = re.match(r"(\w+)\s*\((.*)\)\s*$", ln)
        if not m: raise SystemExit(f"fakecmake: cannot parse line: {ln}")
        cmd, a = m.group(1).lower(), m.group(2)
        if cmd in ("if", "foreach"):
            node = [cmd, a, []]; cur.append(node); stack.append(cur); cur = node[2]
        elif cmd in ("endif", "endforeach"):
            cur = stack.pop()
        else:
            cur.append([cmd, a, None])
    return root

def run(nodes):
    global snapshot
    for cmd, a, body in nodes:
        t = tokens(a)
        if cmd == "set":
            V[t[0][0]] = ";".join(expand(x[0]) for x in t[1:] if x[0] not in ("CACHE", "BOOL", "STRING", "FORCE"))
        elif cmd == "string":
            sub = t[0][0]
            if sub == "APPEND": V[t[1][0]] = V.get(t[1][0], "") + "".join(expand(x[0]) for x in t[2:])
            elif sub == "REGEX" and t[1][0] == "REPLACE":
                rx, rep, var, inp = t[2][0], expand(t[3][0]), t[4][0], expand(t[5][0])
                V[expand(var)] = re.sub(rx, rep, inp)
        elif cmd == "add_compile_options": opts.extend(expand(x[0]) for x in t)
        elif cmd == "add_subdirectory": snapshot = (dict(V), list(opts))
        elif cmd == "message": print("-- " + " ".join(expand(x[0]) for x in t[1:]), flush=True)
        elif cmd == "if":
            if cond(a): run(body)
        elif cmd == "foreach":
            for item in [x[0] for x in t[1:]]:
                V[t[0][0]] = item; run(body)

run(parse(open(os.path.join(src, "CMakeLists.txt")).read().splitlines()))
v, o = snapshot if snapshot else (dict(V), list(opts))     # targets see the variables as they were at add_subdirectory()
flags = " ".join(x for x in [v.get("CMAKE_CXX_FLAGS", ""), v.get("CMAKE_CXX_FLAGS_RELWITHDEBINFO", "") if cache.get("CMAKE_BUILD_TYPE") == "RelWithDebInfo" else "", " ".join(o)] if x)
if truthy(v.get("CMAKE_INTERPROCEDURAL_OPTIMIZATION_RELWITHDEBINFO", v.get("CMAKE_INTERPROCEDURAL_OPTIMIZATION", ""))):
    flags += " -flto=thin"
with open("CMakeCache.txt", "w") as f:
    f.write("//cache of the fake cmake\n")
    for k, x in cache.items(): f.write(f"{k}:STRING={x}\n")
with open("build.ninja", "w") as f:
    f.write("rule CXX_LINK\n  command = fake\n")
    f.write("build libtdjni.so: CXX_LINK td.o\n")
    f.write(f"  FLAGS = {re.sub(' +', ' ', flags).strip()}\n  LINK_FLAGS = {re.sub(' +', ' ', v.get('CMAKE_SHARED_LINKER_FLAGS', '')).strip()}\n")
print("fake cmake configured", os.getcwd(), flush=True)
