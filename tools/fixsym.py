import re, sys, collections

log = sys.argv[1]
entries = []
lines = open(log).read().split("\n")
i = 0
while i < len(lines):
    m = re.match(r"^(/\S+\.java):(\d+): error: (.*)$", lines[i])
    if m:
        path, ln, msg = m.group(1), int(m.group(2)), m.group(3)
        sym = ""
        for j in range(i+1, min(i+6, len(lines))):
            s = lines[j].strip()
            if s.startswith("symbol:"):
                sym = s[len("symbol:"):].strip()
                break
        entries.append((path, ln, msg, sym))
    i += 1

edits = collections.defaultdict(list)
for path, ln, msg, sym in entries:
    if sym in ("method x()", "method y()", "method z()"):
        edits[path].append((ln, sym[7], "field"))
    elif sym == "method mainCamera()":
        edits[path].append((ln, "mainCamera()", "getMainCamera()"))

changed = 0
for path, es in edits.items():
    src = open(path).read().split("\n")
    byline = collections.defaultdict(list)
    for ln, old, new in es:
        byline[ln].append((old, new))
    for ln, items in byline.items():
        text = src[ln-1]
        for old, new in items:
            idx = text.find("." + old)
            if idx >= 0:
                text = text[:idx+1] + new + text[idx+1+len(old):]
        src[ln-1] = text
    open(path, "w").write("\n".join(src))
    changed += 1

print("files changed:", changed, "edits:", sum(len(v) for v in edits.values()))
