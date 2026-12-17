import os, re

root = "Spectre-1.21.11/src/main/java"
files = []
for base, _, names in os.walk(root):
    for n in names:
        if n.endswith(".java"):
            files.append(os.path.join(base, n))

CTS = r"(?:com\.mojang\.blaze3d\.pipeline\.)?ColorTargetState"

def sub(t):
    # full color target state with explicit blend
    t = re.sub(r"\.withColorTargetState\(new " + CTS + r"\(java\.util\.Optional\.of\((BlendFunction\.[A-Z0-9_]+)\),\s*(?:[a-z.]*TextureFormat\.[A-Z0-9_]+),\s*\d+\)\)",
               r".withBlend(\1)", t)
    # no blend
    t = re.sub(r"\.withColorTargetState\(new " + CTS + r"\(java\.util\.Optional\.empty\(\)[^)]*\)\)",
               r".withoutBlend()", t)
    # simple blend constructor
    t = re.sub(r"\.withColorTargetState\(new " + CTS + r"\((BlendFunction\.[A-Z0-9_]+)\)\)",
               r".withBlend(\1)", t)
    # ternary default/no-blend variant
    t = t.replace("(blend == null ? builder.withColorTargetState(com.mojang.blaze3d.pipeline.ColorTargetState.DEFAULT) : builder.withColorTargetState(new com.mojang.blaze3d.pipeline.ColorTargetState(blend)))",
                  "(blend == null ? builder.withoutBlend() : builder.withBlend(blend))")
    # default state
    t = t.replace(".withColorTargetState(com.mojang.blaze3d.pipeline.ColorTargetState.DEFAULT)", "")
    # vertex binding + topology
    t = re.sub(r"\.withVertexBinding\(0,\s*([A-Za-z0-9_.]+)\)\.withPrimitiveTopology\(PrimitiveTopology\.([A-Z]+)\)",
               r".withVertexFormat(\1, com.mojang.blaze3d.vertex.VertexFormat.Mode.\2)", t)
    return t

changed = 0
for p in files:
    s = open(p).read()
    n = sub(s)
    if n != s:
        open(p, "w").write(n)
        changed += 1
print("files changed:", changed)
