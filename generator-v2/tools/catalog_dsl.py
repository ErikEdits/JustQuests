"""Tiny DSL used to write the bundled catalog JSON files (the JSON files are the source of truth
shipped in the core; this script only makes the initial authoring less error-prone)."""
import json

def T(type, id=None, effort=None, min=1, max=16, **kw):
    t = {"type": type}
    if id is not None:
        t["id"] = id
    for k in ("tag",):
        if k in kw:
            t[k] = kw.pop(k)
    t["effort"] = effort
    if type != "visit_dimension":
        t["min"] = min
        t["max"] = max
    for k in ("alt", "tier", "tool", "hints", "name", "plural", "hint", "stack", "dimension", "minDifficulty",
              "tamable", "note", "weight", "since", "potion", "profession", "via", "item", "with"):
        if k in kw:
            t[k] = kw.pop(k)
    assert not kw, kw
    return t

def E(key, family, tier, targets, **kw):
    e = {"key": key}
    if "name" in kw:
        e["name"] = kw.pop("name")
    e["family"] = family
    e["tier"] = tier
    e["dimension"] = kw.pop("dim", "minecraft:overworld")
    e["tool"] = kw.pop("tool", "none")
    hints = kw.pop("hints", [])
    if hints:
        e["hints"] = hints
    for k in ("requires", "since", "notes", "exclusions", "weight"):
        if k in kw:
            e[k] = kw.pop(k)
    assert not kw, kw
    e["targets"] = targets
    return e

def dump(obj, path):
    with open(path, "w", encoding="utf-8", newline="\n") as f:   # same bytes on every OS
        json.dump(obj, f, indent=2, ensure_ascii=False)
        f.write("\n")

# 0.6.5: which catalog hints of crafted things are only a list of ingredients ("Nine iron ingots.") and read
# better as "Recipe: nine iron ingots.". A hint with a verb is a sentence of its own and stays as it is.
RECIPE_VERBS = set("""make makes fill fills come comes turn turns become becomes grind grinds soak soaks is are need needs
drop drops grow grows live lives share hit cut cuts craft crafts smelt smelts cook cooks pour use uses trade place put
infuse charge brew run runs give gives take takes""".split())
RECIPE_NOT = ("From ", "Made ", "Crafted ", "Each ", "A feast", "Dark forests", "Look ", "Found ")


def recipe_hints(profiles):
    import re
    out = []
    for p in profiles:
        for e in p.get("entries", []):
            for t in e.get("targets", []):
                h = (t.get("hint") or "").strip()
                if t.get("type") != "craft_item" or not h or h in out or h.startswith(RECIPE_NOT):
                    continue
                words = [w.lower() for w in re.findall(r"[A-Za-z']+", h)]
                if not any(w in RECIPE_VERBS for w in words):
                    out.append(h)
    return sorted(out)
