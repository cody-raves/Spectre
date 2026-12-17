import os, re

root = "Spectre-1.21.11/src/main/java"
files = []
for base, _, names in os.walk(root):
    for n in names:
        if n.endswith(".java"):
            files.append(os.path.join(base, n))

def sub(text):
    text = text.replace("net.minecraft.client.renderer.state.level.", "net.minecraft.client.renderer.state.")
    text = re.sub(r"\.gameRenderer\.gameRenderState\(\)\.levelRenderState",
                  ".gameRenderer.getLevelRenderState()", text)
    # GpuFormat -> TextureFormat
    text = text.replace("com.mojang.blaze3d.GpuFormat", "com.mojang.blaze3d.textures.TextureFormat")
    text = re.sub(r"\bGpuFormat\.", "TextureFormat.", text)
    # projection buffer
    text = re.sub(r"\bProjectionMatrixBuffer\b", "PerspectiveProjectionMatrixBuffer", text)
    # bind group layout -> builder calls
    text = re.sub(r"\.withBindGroupLayout\([^()]*\.builder\(\)\.(withSampler|withUniform)\(([^()]*(?:\([^()]*\))?[^()]*)\)\.build\(\)\)",
                  r".\1(\2)", text)
    # color target state -> withBlend
    text = re.sub(r"\.withColorTargetState\(new com\.mojang\.blaze3d\.pipeline\.ColorTargetState\(java\.util\.Optional\.of\((BlendFunction\.[A-Z_]+)\),\s*TextureFormat\.[A-Z0-9_]+,\s*\d+\)\)",
                  r".withBlend(\1)", text)
    # depth stencil state removed
    text = text.replace(".withDepthStencilState(java.util.Optional.empty())", "")
    text = text.replace(".withPrimitiveTopology(PrimitiveTopology.TRIANGLES)", "")
    # render pass
    text = text.replace("pass.draw(0, 3, 0, 1)", "pass.draw(0, 3)")
    text = re.sub(r"(createRenderPass\([^,]+,[^,]+,\s*)java\.util\.Optional\.empty\(\)", r"\1java.util.OptionalInt.empty()", text)
    text = re.sub(r"clearColorTexture\(([^,]+),\s*new org\.joml\.Vector4f\(\)\)", r"clearColorTexture(\1, 0)", text)
    # texture target has no format argument in 1.21.11
    text = re.sub(r"new TextureTarget\((\"[^\"]*\"|[A-Za-z_][A-Za-z0-9_.()]*),\s*([^,]+),\s*([^,]+),\s*(true|false),\s*TextureFormat\.[A-Z0-9_]+\)",
                  r"new TextureTarget(\1, \2, \3, \4)", text)
    # buffer creation takes a label supplier
    text = re.sub(r"createBuffer\(([A-Za-z_][A-Za-z0-9_]*),\s*(\d+),\s*(\d+L)\)",
                  r"createBuffer(() -> \1, \2, \3)", text)
    return text

changed = 0
for p in files:
    s = open(p).read()
    n = sub(s)
    if n != s:
        open(p, "w").write(n)
        changed += 1
print("files changed:", changed)
