import os, re, sys, difflib

root = "Spectre-1.21.11/src/main/java"
old_root = "Spectre-26.2/src/main/java"
files = []
for base, _, names in os.walk(root):
    for n in names:
        if n.endswith(".java"):
            p = os.path.join(base, n)
            if ".field()" in open(p).read():
                files.append(p)

total_fixed = 0
unresolved = []
for p in files:
    rel = os.path.relpath(p, root)
    old = os.path.join(old_root, rel)
    if not os.path.exists(old):
        unresolved.append((p, "no twin"))
        continue
    cur = open(p).read().split("\n")
    orig = open(old).read().split("\n")
    sm = difflib.SequenceMatcher(None, [l.count(".field()") for l in cur], [l.count(".field()") for l in orig], autojunk=False)
    # map by content similarity of lines containing field()
    changed = 0
    cur_text = "\n".join(cur)
    idxs = [i for i, l in enumerate(cur) if ".field()" in l]
    for i in idxs:
        L = cur[i]
        pat = re.escape(L).replace(re.escape(".field()"), r"\.(x|z)\(\)")
        pat = "^" + pat + "$"
        # search original file lines, ignoring trailing whitespace differences
        cands = [o for o in orig if re.match(pat, o.rstrip()) and o.rstrip() == L.strip()[:0] or False]
        # build relaxed regex against stripped lines
        Ls = L.strip()
        pats = ("^" + re.escape(Ls).replace(re.escape(".field()"), r"\.(x|z)\(\)") + "$")
        cands = [o for o in orig if re.match(pats, o.strip())]
        if not cands:
            unresolved.append((p, L.strip()))
            continue
        # take first candidate and substitute in order of occurrences
        newL = L
        # determine axis per occurrence using the candidate's accessor order
        axes = re.findall(r"\.(x|z)\(\)", cands[0])
        parts = newL.split(".field()")
        if len(axes) != len(parts) - 1:
            unresolved.append((p, L.strip()))
            continue
        out = parts[0]
        for a, seg in zip(axes, parts[1:]):
            out += "." + a + seg
        cur[i] = out
        changed += 1
    if changed:
        open(p, "w").write("\n".join(cur))
        total_fixed += changed

print("files:", len(files), "lines fixed:", total_fixed, "unresolved:", len(unresolved))
for u in unresolved[:20]:
    print("  ", u)
