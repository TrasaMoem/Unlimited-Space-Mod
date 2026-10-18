import re, sys, os, statistics

BASE = "docs/diag"

def parse(path):
    worlds = {}
    cur = None
    for line in open(path, encoding="utf-8"):
        line = line.rstrip("\n")
        if line.startswith("## "):
            cur = line[3:].strip()
            worlds[cur] = {}
            continue
        if cur is None:
            continue
        d = worlds[cur]
        m = re.search(r"surface=(\w+)", line)
        if m: d["surface"] = m.group(1)
        m = re.search(r"H_P90P10_median=([\d.]+).*H_DELTA_MAX=([\d.]+)", line)
        if m:
            d["p90p10"] = float(m.group(1)); d["delta"] = float(m.group(2))
        m = re.search(r"PEAKS20=(\d+)", line)
        if m: d["peaks20"] = int(m.group(1))
        m = re.search(r"PEAKS_KM2=(\d+)", line)
        if m: d["peaks_km2"] = int(m.group(1))
        m = re.search(r"lavaMaskShare=([\d.]+)", line)
        if m: d["lava"] = float(m.group(1))
        m = re.search(r"lavaNearEdifice=([\w./]+)", line)
        if m:
            v = m.group(1)
            d["lava_near"] = None if v == "n/a" else float(v)
        m = re.search(r"baselineColumnShareWithin300=([\w./]+)", line)
        if m:
            v = m.group(1)
            d["baseline"] = None if v == "n/a" else float(v)
        m = re.search(r"duneReliefShare=([\d.]+).*volcanicReliefShare=([\d.]+)", line)
        if m:
            d["dune"] = float(m.group(1)); d["volc"] = float(m.group(2))
    return worlds

seeds = sys.argv[1:] or ["19234", "19251", "403244903253430305"]
for seed in seeds:
    b = parse(os.path.join(BASE, f"actp-before-{seed}.txt"))
    a = parse(os.path.join(BASE, f"actp-after-{seed}.txt"))
    print(f"\n### seed {seed}\n")
    print("| world | surface | H_P90P10 before→after | H_DELTA_MAX before→after | PEAKS_KM2 | PEAKS20 (256w) | lavaMask | lavaNear/base |")
    print("|---|---|---|---|---|---|---|---|")
    for name in b:
        if name not in a: continue
        bb, aa = b[name], a[name]
        def g(d, k, fmt="{:.1f}"):
            v = d.get(k)
            if v is None: return "—"
            return fmt.format(v) if isinstance(v, float) else str(v)
        near = "—"
        if aa.get("lava_near") is not None and aa.get("baseline") is not None:
            near = f"{aa['lava_near']:.3f}/{aa['baseline']:.3f}"
        print(f"| {name} | {bb.get('surface','?')} | {g(bb,'p90p10')}→{g(aa,'p90p10')} | "
              f"{g(bb,'delta')}→{g(aa,'delta')} | {g(bb,'peaks_km2')}→{g(aa,'peaks_km2')} | "
              f"{g(bb,'peaks20')}→{g(aa,'peaks20')} | {g(aa,'lava','{:.4f}')} | {near} |")
    # family aggregates
    print("\n| family | worlds | mean H_DELTA_MAX b→a | sum PEAKS_KM2 b→a | mean lavaMask b→a |")
    print("|---|---|---|---|---|")
    for fam in ["DESERT", "VOLCANIC", "ICE", "ROCKY", "EARTHLIKE", "OCEANIC"]:
        names = [n for n in b if n.startswith(fam + "_") and n in a]
        if not names: continue
        db = statistics.mean(b[n].get("delta", 0) for n in names)
        da = statistics.mean(a[n].get("delta", 0) for n in names)
        pb = sum(b[n].get("peaks_km2", 0) for n in names)
        pa = sum(a[n].get("peaks_km2", 0) for n in names)
        lb = statistics.mean(b[n].get("lava", 0) for n in names)
        la = statistics.mean(a[n].get("lava", 0) for n in names)
        print(f"| {fam} | {len(names)} | {db:.1f}→{da:.1f} | {pb}→{pa} | {lb:.4f}→{la:.4f} |")
