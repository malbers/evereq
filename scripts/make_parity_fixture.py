"""
Writes app/src/test/resources/parity.json: MADE-UP random audiograms run through the original Python maths
(the reference version, method v2, kept outside this repo), so ParityTest can prove the Java port gives the
same answer.

No real hearing data: every threshold here comes from a seeded random generator.

Usage: py -3 scripts/make_parity_fixture.py <path to audiogram_eq.py>
"""
import importlib.util
import json
import os
import random
import sys

spec = importlib.util.spec_from_file_location("audiogram_eq", sys.argv[1])
ae = importlib.util.module_from_spec(spec)
spec.loader.exec_module(ae)

rnd = random.Random(20261214)
cases = []
N = 120
for n in range(N):
    left, right = {}, {}
    for f in ae.FREQS:
        left[f] = None if rnd.random() < 0.2 else float(rnd.randrange(-10, 125, 5))
        right[f] = None if rnd.random() < 0.2 else float(rnd.randrange(-10, 125, 5))
    strength = rnd.choice([50, 100])
    bass = rnd.choice([0.0, 2.0, 3.0])
    cap = 10.0
    r, start, safe, notes = ae.compute(left, right, strength, cap, bass)
    per, pstart, psafe, pnotes = ae.compute_per_ear(left, right, strength, cap, bass)
    cases.append({
        "left": [left[f] for f in ae.FREQS], "right": [right[f] for f in ae.FREQS],
        "strength": strength, "bass": bass, "cap": cap,
        "average": {"bands": [[fc, g, q] for fc, g, q, _ in r], "start": start, "safe": safe,
                    "notes": [["", k, f] for k, f in notes]},
        "perEar": {"L": [[fc, g, q] for fc, g, q, _ in per["L"]], "R": [[fc, g, q] for fc, g, q, _ in per["R"]],
                   "start": pstart, "safe": psafe, "notes": [list(x) for x in pnotes]},
    })

out = os.path.join(os.path.dirname(__file__), "..", "app", "src", "test", "resources", "parity.json")
os.makedirs(os.path.dirname(out), exist_ok=True)
with open(out, "w", encoding="utf-8") as fh:
    json.dump(cases, fh, separators=(",", ":"))
print(f"{len(cases)} cases -> {os.path.normpath(out)}")
