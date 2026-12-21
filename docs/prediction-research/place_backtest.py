# Backtest : prévoir le score d'une place H jours plus tard, à partir de la pente mesurée sur W jours (relevés toutes les 6 h)
import json, os, sys, bisect
import numpy as np
D = sys.argv[1]; N = int(sys.argv[2]) if len(sys.argv) > 2 else 10**9
H = []
for f in os.listdir(D + "/h"):
    d = json.load(open(D + "/h/" + f))
    if d["place"] > N or not d["history"]: continue
    h = sorted(d["history"], key=lambda x: x[1]); H.append((np.array([t for _, t in h]), np.array([p for p, _ in h])))
now = max(ts[-1] for ts, _ in H)
STEP = 6 * 3_600_000; DAY = 86_400_000
P = [1, 10, 50, 100, 250]
T = 4 * 56  # 56 jours de relevés
S = np.zeros((T + 1, len(P)))
for k in range(T + 1):
    t = now - k * STEP
    v = []
    for ts, ps in H:
        i = bisect.bisect_right(ts, t) - 1
        if i >= 0: v.append(ps[i])
    v.sort(reverse=True)
    S[k] = [v[p - 1] for p in P]
def score(day): return S[int(round(day * 4))]
def slope(d0, w):
    ks = list(range(int(d0 * 4), int((d0 + w) * 4) + 1))
    x = np.array([-k / 4 for k in ks])
    return np.array([np.polyfit(x, S[ks, j], 1)[0] for j in range(len(P))])
print("joueurs", len(H), "places", P)
for h in (7, 14):
    errs = {"montée ignorée": [], "pente 3 j": [], "pente 7 j": [], "pente 14 j": []}
    for d0 in range(h, 56 - 14 - 0 + 1):
        if d0 + 14 > 56: break
        actual = score(d0 - h) - score(d0)
        errs["montée ignorée"].append(np.abs(actual))
        for w in (3, 7, 14): errs[f"pente {w} j"].append(np.abs(actual - slope(d0, w) * h))
    print(f"\nhorizon {h} j, {len(errs['pente 7 j'])} départs : erreur moyenne (RS)")
    for k, e in errs.items(): print(f"  {k:15s}", np.round(np.mean(e, axis=0)).astype(int), " récents (départs < 21 j):", np.round(np.mean(e[:max(1, 21 - h)], axis=0)).astype(int))
print("\npente actuelle 7 j :", np.round(slope(0, 7), 1), " 14 j :", np.round(slope(0, 14), 1))
