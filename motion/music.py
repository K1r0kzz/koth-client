"""Score and sound effects for the KOTH film: 48 s, 120 BPM, C sharp minor. All synthesised here."""
import sys, wave
import numpy as np
SR = 48000; T = 48.0; N = int(SR * (T + 0.5)); rng = np.random.default_rng(4)
BEAT = 0.5
def bus(): return np.zeros((N, 2))
drums, music, bass, fx, send = bus(), bus(), bus(), bus(), bus()
t_of = lambda d: np.arange(int(SR * d)) / SR
hz = lambda m: 440 * 2 ** ((m - 69) / 12)

def add(b, x, at, gain=1.0, pan=0.0, wet=0.0):
    i = int(round(at * SR))
    if i < 0: x = x[-i:]; i = 0
    if i >= N: return
    x = x[: N - i]
    if x.ndim == 1: x = np.stack([x * np.cos((pan + 1) * np.pi / 4), x * np.sin((pan + 1) * np.pi / 4)], 1) * 1.2
    b[i:i + len(x)] += x * gain
    if wet: send[i:i + len(x)] += x * gain * wet

def band(x, lo=None, hi=None, order=4):
    n = len(x); f = np.fft.rfftfreq(n, 1 / SR); h = np.ones_like(f)
    if hi: h /= np.sqrt(1 + (f / hi) ** (2 * order))
    if lo: h *= 1 / np.sqrt(1 + (lo / np.maximum(f, 1e-3)) ** (2 * order))
    s = np.fft.rfft(x, axis=0)
    return np.fft.irfft(s * (h[:, None] if x.ndim == 2 else h), n, axis=0)

def sweep(x, cut):
    """Low-pass whose cutoff follows `cut` (Hz per sample), by fading along a bank of fixed filters."""
    stops = np.geomspace(150, 18000, 12); pos = np.interp(np.log(cut), np.log(stops), np.arange(12)); y = np.zeros_like(x)
    for k, c in enumerate(stops):
        w = np.clip(1 - np.abs(pos - k), 0, 1)
        if w.any(): y += band(x, hi=c, order=2) * (w[:, None] if x.ndim == 2 else w)
    return y

def env(n, a, d, s=0.0, r=0.0, hold=None):
    t = np.arange(n) / SR; e = np.minimum(1, t / max(a, 1e-4)) * (s + (1 - s) * np.exp(-np.maximum(0, t - a) / d))
    if r: e *= np.clip((n / SR - t) / r, 0, 1)
    return e

def saws(m, d, voices=7, spread=0.13):
    t = t_of(d); out = np.zeros((len(t), 2))
    for v in range(voices):
        k = (v / (voices - 1) - 0.5) * 2; f = hz(m + k * spread); p = (t * f + rng.random()) % 1
        s = 2 * p - 1; dt = f / SR
        lo = p < dt; hi = p > 1 - dt  # polyBLEP: no aliasing hiss
        q = p[lo] / dt; s[lo] -= 2 * q - q * q - 1
        q = (p[hi] - 1) / dt; s[hi] -= q * q + 2 * q + 1
        out[:, 0] += s * (0.5 - k * 0.42); out[:, 1] += s * (0.5 + k * 0.42)
    return out / voices

def pluck(m, d=0.5, bright=1.0):
    t = t_of(d); f = hz(m); x = np.zeros_like(t)
    for h, a in ((1, 1), (2, 0.5), (3, 0.28), (4, 0.16), (5, 0.1), (6, 0.06)):
        x += a * np.sin(2 * np.pi * f * h * t) * np.exp(-t * (5 + h * 5 / bright))
    return x * np.minimum(1, t / 0.002)
def bell(m, d=2.5):
    t = t_of(d); f = hz(m)
    return (np.sin(2 * np.pi * f * t + 1.6 * np.exp(-t * 5) * np.sin(2 * np.pi * f * 3.5 * t)) * np.exp(-t * 2.2) + 0.3 * np.sin(2 * np.pi * f * 2.005 * t) * np.exp(-t * 3.5)) * np.minimum(1, t / 0.002)
def kick():
    t = t_of(0.42); ph = 2 * np.pi * (47 * t + 130 / 34 * (1 - np.exp(-t * 34)))
    return np.tanh(1.7 * np.sin(ph) * np.exp(-t * 7.5)) + 0.35 * band(rng.standard_normal(len(t)), 2500) * np.exp(-t * 260)
def clap():
    t = t_of(0.4); x = band(rng.standard_normal((len(t), 2)), 900, 8500)
    e = sum(np.exp(-np.maximum(0, t - o) * 190) * (t >= o) for o in (0, 0.011, 0.022)) * 0.5 + np.exp(-np.maximum(0, t - 0.028) * 16) * (t >= 0.028)
    return x * e[:, None] * 0.6
def hat(dec=45): 
    t = t_of(0.25); return band(rng.standard_normal(len(t)), 7500) * np.exp(-t * dec)
def boom(d=2.6, f0=38):
    t = t_of(d); ph = 2 * np.pi * (f0 * t + 75 / 9 * (1 - np.exp(-t * 9)))
    return np.tanh(1.5 * np.sin(ph) * np.exp(-t * 1.9)) + 0.5 * band(rng.standard_normal(len(t)), 60, 1400) * np.exp(-t * 7)
def crash(d=3.0):
    t = t_of(d); return band(rng.standard_normal((len(t), 2)), 3800, 15000) * np.exp(-t * 1.9)[:, None]
def whoosh(d, peak=0.7, lo=250, hi=7000):
    t = t_of(d); u = t / d; e = np.where(u < peak, (u / peak) ** 2.4, np.clip((1 - u) / (1 - peak), 0, 1) ** 1.6)
    return sweep(rng.standard_normal((len(t), 2)), lo * (hi / lo) ** np.clip(e, 0, 1)) * e[:, None]
def click(f=2100):
    t = t_of(0.06); return (np.sin(2 * np.pi * f * t) * np.exp(-t * 150) + 0.6 * band(rng.standard_normal(len(t)), 3000) * np.exp(-t * 400))

# chords: C#m9, Amaj9, Eadd9, B6 (one per bar)
CH = [([49, 56, 61, 64, 68, 71, 75], 37), ([45, 57, 61, 64, 68, 71, 73], 33), ([52, 56, 59, 64, 66, 71, 76], 40), ([47, 54, 59, 63, 66, 68, 75], 35)]
bar = lambda i: CH[i % 4]

# ---- new voices ----
def blast(size=1.0, bright=1.0):
    """A crystal going off: sub drop, a crack, and glass raining after it."""
    d = 0.5 + 0.7 * size; t = t_of(d); ph = 2 * np.pi * (36 * t + 120 / 16 * (1 - np.exp(-t * 16)))
    x = np.tanh(2.2 * np.sin(ph) * np.exp(-t * (5.5 / size))) * 0.9
    n = rng.standard_normal((len(t), 2)); y = x[:, None] + band(n, 90, 3200) * (np.exp(-t * 11 / size))[:, None] * 0.75
    y += band(n, 3500, 13000) * (np.exp(-t * 26))[:, None] * 0.6 * bright
    for k in range(int(9 * bright)):
        f = 2200 * 2 ** (rng.random() * 1.8); o = 0.02 + 0.28 * rng.random(); p = rng.random()
        g = np.where(t > o, np.sin(2 * np.pi * f * (t - o)) * np.exp(-np.maximum(0, t - o) * 38), 0) * 0.07
        y[:, 0] += g * p; y[:, 1] += g * (1 - p)
    return y
def place(m=85):
    t = t_of(0.16); f = hz(m); return (np.sin(2 * np.pi * f * t) + 0.5 * np.sin(2 * np.pi * f * 2.76 * t)) * np.exp(-t * 34) * np.minimum(1, t / 0.001) + 0.5 * band(rng.standard_normal(len(t)), 1500, 6000) * np.exp(-t * 120)
def thud():
    t = t_of(0.3); return np.tanh(2 * np.sin(2 * np.pi * (62 * t + 60 / 40 * (1 - np.exp(-t * 40)))) * np.exp(-t * 13)) + 0.3 * band(rng.standard_normal(len(t)), 300, 2500) * np.exp(-t * 60)
def riser(d, lo, octaves=2):
    t = t_of(d); u = t / d; x = np.sin(2 * np.pi * np.cumsum(lo * 2 ** (u * octaves)) / SR) * u ** 2
    return np.stack([x, np.roll(x, 400)], 1)
def snap(): return clap()[: int(SR * 0.13)]
def roll(a, b, lo=0.05, hi=0.28):
    """A snare roll that doubles its speed halfway and leaves the last eighth empty."""
    s = a; mid = (a + b) / 2
    while s < b - 0.13:
        add(drums, snap(), s, lo + (hi - lo) * ((s - a) / (b - a)) ** 1.5); s += 0.125 if s < mid else 0.0625

# ---- pad, opened and closed by one filter ----
pad = bus()
for i in range(22):
    notes, _ = bar(0 if i < 2 else i if i < 21 else 0)
    if 6 <= i < 9: notes = CH[0][0]
    d = 6.2 if i == 21 else 2.25
    for m in notes[1:6]: add(pad, saws(m, d, 5, 0.1) * env(int(SR * d), 0.25, 9, 1, 0.35 if i < 21 else 4.5)[:, None], i * 2, 0.11)
key = lambda xs, ys: np.interp(np.arange(N) / SR, xs, ys)
pad = sweep(pad, key([0, .95, 1.02, 3, 4, 7.9, 8, 11.5, 12, 17.9, 18, 21.9, 22, 30, 36, 36.1, 40, 41.9, 42, 43.9, 44, 48], [250, 320, 2600, 420, 500, 5200, 2600, 3600, 260, 900, 500, 6500, 2600, 3600, 3200, 600, 900, 7000, 700, 5000, 6500, 300]))
pad *= key([0, .8, 1, 4, 8, 11.9, 12, 18, 22, 36, 42, 44, 46, 48], [0, .7, 1.2, .9, 1.3, 1.1, .5, .9, 1.1, 1.0, 1.0, 1.5, 1.2, 0])[:, None]
music += pad; send += pad * 0.35

# ---- 0: the tap ----
add(fx, click(900), 0.62, 0.22, -0.1, 0.2)
add(fx, click(1900), 0.97, 0.5, -0.1, 0.4); add(fx, boom(), 1.0, 0.85, 0, 0.12)
add(fx, whoosh(1.5, 0.28), 0.86, 0.34, 0, 0.3); add(fx, whoosh(1.0, 0.75, 200, 5000), 1.05, 0.22)
for k, m in enumerate((73, 80, 85)): add(music, bell(m), 1.0 + k * 0.03, 0.14, (k - 1) * 0.5, 0.9)
for at, m, p in ((1.8, 68, -0.5), (2.17, 71, -0.15), (2.47, 75, 0.15), (2.9, 80, 0.45)):
    add(music, pluck(m, 1.1), at + 0.14, 0.34, p, 0.8); add(music, pluck(m - 12, 1.1), at + 0.14, 0.2, p, 0.5)
    add(fx, whoosh(0.45, 0.6, 900, 9000), at, 0.07, p, 0.3)
add(fx, whoosh(2.2, 0.6, 160, 2400), 3.6, 0.16, 0, 0.4)

# ---- 4: the climb ----
scale = [61, 64, 66, 68, 71, 73, 76, 78, 80, 83, 85, 88, 90, 92, 95, 97]
for k in range(8): add(music, pluck(bar(2 + k // 4)[0][2 + k % 4] + 12, 0.7), 4 + k * 0.125, 0.11, 0.4 * (-1) ** k, 0.8)
for k in range(23): add(music, pluck(scale[min(15, int(k * 0.68))] + (0 if k % 2 else -12), 0.6, 1.4), 5 + k * 0.125, 0.16 + 0.006 * k, 0.6 * (-1) ** k, 0.7)
add(fx, whoosh(2.0, 0.97, 220, 11000), 5.95, 0.33, 0, 0.15); roll(6, 8); add(fx, riser(1.9, 110), 6, 0.09, 0, 0.3)

# ---- the groove ----
KICK = kick(); kicks = []
def beat(at, g=0.95): add(drums, KICK, at, g); kicks.append(at)
def groove(a, b, hats=1.0, claps=True):
    x = a
    while x < b - 1e-6:
        q = round((x - a) / 0.125)
        if q % 4 == 0: beat(x)
        if claps and q % 8 == 4: add(drums, clap(), x, 0.5, 0, 0.12)
        if q % 4 == 2: add(drums, hat(22), x, 0.2 * hats, 0.25)
        else: add(drums, hat(80), x, (0.085 if q % 2 else 0.05) * hats, -0.3)
        x += 0.125
def fill(b):
    for s in (b - 0.25, b - 0.1875, b - 0.125, b - 0.0625): add(drums, snap(), s, 0.28)
PAT = [0, 0.375, 0.75, 1.125, 1.5, 1.75]
def stabs(i, gain=0.17, stop=99):
    notes, _ = bar(i); n = int(SR * 0.34)
    for p in PAT:
        if i * 2 + p >= stop: continue
        for m in notes[2:]: add(music, sweep(saws(m, 0.34), np.interp(np.arange(n), [0, n], [6500, 900])) * env(n, 0.004, 0.16, 0, 0.05)[:, None], i * 2 + p, gain, 0, 0.35)
def low(i, stop=99, root=None):
    root = root or bar(i)[1]
    for q in range(16):
        at = i * 2 + q * 0.125
        if at >= stop or q % 4 == 0: continue
        tt = t_of(0.13); f = hz(root + (12 if q % 8 == 7 else 0))
        add(bass, np.tanh(1.8 * (np.sin(2 * np.pi * f * tt) + 0.4 * np.sin(4 * np.pi * f * tt) + 0.2 * np.sin(6 * np.pi * f * tt))) * env(len(tt), 0.004, 0.2, 0.4, 0.02), at, 0.42)
def lead(i, ns, gain=1.0):
    for p, m in ns: add(music, bell(m, 1.8), i * 2 + p, 0.15 * gain, 0.15, 0.7); add(music, pluck(m, 0.9, 1.6), i * 2 + p, 0.2 * gain, -0.15, 0.6)
def arp(i, gain=0.1, up=12):
    notes, _ = bar(i)
    for k in range(16): add(music, pluck(notes[2 + (k * 3) % 5] + up, 0.45, 1.5), i * 2 + k * 0.125, gain, 0.6 * (-1) ** k, 0.5)
def hit(at, g=1.0): add(fx, crash(), at, 0.2 * g, 0, 0.2); add(fx, boom(2.2), at, 0.5 * g, 0, 0.1)

# 8: the beam
hit(8); groove(8, 11.5); beat(11.5, 0.9); stabs(4); stabs(5, stop=11.45); low(4); low(5, 11.45)
lead(4, [(0, 80), (0.75, 78), (1.5, 76)]); lead(5, [(0, 75), (0.5, 76)])
for s in (11.625, 11.75, 11.8125, 11.875): add(drums, snap(), s, 0.28)
add(fx, whoosh(0.9, 0.96, 300, 9000), 11.1, 0.4)

# 12: the arsenal. Everything drops to a low drone; the weapons play the drums.
hit(12, 1.2)
t = t_of(6.0); drone = np.stack([sum(np.sin(2 * np.pi * hz(37) * h * t + 1.5 * np.sin(2 * np.pi * (0.7 + c * 0.2) * t + h)) / h for h in range(1, 7)) for c in (0, 1)], 1)
add(bass, sweep(np.tanh(drone * 0.8), np.interp(t, [0, 1.4, 1.5, 2.9, 3.0, 4.4, 4.5, 6], [160, 420, 160, 700, 160, 600, 220, 3200])) * env(len(t), 0.01, 99, 1, 0.1)[:, None], 12, 0.34)
for q in range(48):
    at = 12 + q * 0.125
    if q % 4 == 2: add(drums, hat(26), at, 0.15, 0.25)
    elif q % 2: add(drums, hat(90), at, 0.07, -0.3)
for seg in range(4):
    a = 12 + 1.5 * seg
    if seg: add(fx, thud(), a, 0.9, 0, 0.15); add(fx, crash(1.6), a, 0.12, 0, 0.2)
    kicks.append(a); add(fx, whoosh(0.35, 0.5, 600, 8000), a - 0.15, 0.2, 0, 0.2)
add(fx, thud(), 12, 0.9, 0, 0.2)
for k, at in enumerate((0.1875, 0.625, 0.875, 1.125, 1.375)): add(fx, place(80 + 2 * k), 12 + at, 0.34, 0, 0.4)
for k, at in enumerate((0.5, 0.75, 1, 1.25, 1.4375)): add(fx, blast(0.75), 12 + at, 0.62, 0, 0.14); kicks.append(12 + at)
for k, at in enumerate((0.25, 0.5, 0.75, 1)): add(fx, bell((68, 73, 76, 80)[k], 0.9), 13.5 + at, 0.3, 0.4 * (-1) ** k, 0.5); add(fx, thud(), 13.5 + at, 0.45 + 0.1 * k)
add(fx, blast(1.6, 1.4), 14.75, 0.85, 0, 0.2); kicks.append(14.75)
for k, at in enumerate((0, 0.5, 1)):
    add(fx, whoosh(0.22, 0.8, 800, 7000), 15 + at, 0.16)
    for j, m in enumerate((76, 80, 85, 88)): add(music, bell(m, 0.8), 15 + at + 0.14 + j * 0.03, 0.14, (j - 1.5) * 0.4, 0.6)
for at in (0.5, 1.0): add(fx, blast(1.0, 1.6), 15 + at, 0.6, 0, 0.2); kicks.append(15 + at); [add(music, pluck(m, 0.5, 1.6), 15 + at + 0.03 * j, 0.14, (-1) ** j * 0.6, 0.7) for j, m in enumerate((92, 88, 85, 95, 90, 97))]
for k in range(11):
    add(fx, place(78 + k), 16.5 + k * 0.125 + 0.05, 0.2, 0.5 * (-1) ** k, 0.3)
    if k < 10: add(fx, blast(0.45, 0.8), 16.75 + k * 0.125, 0.4 + 0.02 * k, 0.4 * (-1) ** k, 0.1); kicks.append(16.75 + k * 0.125)
add(fx, whoosh(1.3, 0.97, 250, 12000), 16.7, 0.36); add(fx, riser(1.4, 138.6), 16.55, 0.1, 0, 0.2)

# 18: three hundred modules going past
hit(18); groove(18, 20, 0.7, False); arp(9, 0.16); arp(10, 0.17); low(9); low(10, 20)
for k in range(44): add(fx, whoosh(0.2, 0.5, 900, 9000), 18.15 + 2.2 * (k / 44) ** 0.9, 0.05 + 0.05 * rng.random(), rng.uniform(-1, 1), 0.1)
for k in range(24): add(fx, click(900 + 55 * k), 18.15 + 1.35 * (k / 24) ** 1.6, 0.08, 0, 0.1)
add(fx, thud(), 19.5, 0.7, 0, 0.2); add(music, bell(85), 19.5, 0.25, 0, 0.8)
add(fx, whoosh(1.2, 0.65, 200, 5000), 19.9, 0.3, 0, 0.3)
for k in range(40): add(fx, click(1300 + 40 * k), 20.75 + 0.5 * k / 40, 0.07, -0.9 + 1.8 * k / 40, 0.2)
roll(20.5, 22); add(fx, whoosh(1.4, 0.97, 220, 11000), 20.6, 0.36); add(fx, riser(1.4, 138.6), 20.55, 0.09, 0, 0.3)

# 22: the window; 28: the other two; 30: the HUD. The full groove.
hit(22); groove(22, 27.75); fill(28); groove(28, 29.75); fill(30); groove(30, 35.75); fill(36)
for i in range(11, 18): stabs(i); low(i)
for i in (14, 15, 16, 17): arp(i, 0.055)
lead(11, [(0, 80), (0.75, 83), (1.5, 80)]); lead(12, [(0, 78), (0.5, 76), (1, 75), (1.5, 78)]); lead(13, [(0, 80), (0.75, 78), (1.5, 76)])
lead(14, [(0, 85), (0.5, 83), (1, 85), (1.5, 87)])
# The HUD's song: a tune with the rhythm of its four lines
lead(15, [(0.25, 80), (0.5, 80), (0.75, 83), (1.0, 80), (1.25, 78), (1.5, 76)], 0.85); lead(16, [(0, 78), (0.25, 80), (0.75, 83), (1.0, 85), (1.25, 83), (1.75, 80)], 0.85); lead(17, [(0, 88), (0.5, 87), (0.75, 85), (1, 83), (1.5, 85)], 0.85)
for k, at in enumerate((22.75, 23, 23.25, 23.375, 23.5, 23.625, 23.75, 23.875)): add(fx, click(1500 + 130 * k), at, 0.24, 0.5 * (-1) ** k, 0.25)
for k, at in enumerate((24, 24.5, 25, 26, 26.5, 26.75, 27, 27.25, 28, 29)): add(fx, whoosh(0.28, 0.4, 700, 8000), at - 0.1, 0.13, 0.4 * (-1) ** k, 0.2)
add(fx, crash(1.4), 27.5, 0.12, 0, 0.2); add(fx, crash(1.4), 28, 0.12, 0, 0.2); hit(30, 0.8)
for k in range(10): add(fx, click(800 + 90 * k), 28.06 + 0.035 * k, 0.12, -0.7 + 0.15 * k, 0.2)
for k, at in enumerate((30.05, 30.25, 30.5, 30.75, 31, 31.25, 31.5)): add(fx, click(1200 + 90 * k), at, 0.14, -0.4 + 0.12 * k, 0.35)
for k in range(6): add(fx, click(700 + 60 * k), 32.25 + k * 0.25, 0.2, 0.2, 0.1)
add(fx, click(1500), 33.75, 0.3); add(fx, click(2300), 34.6, 0.42, 0.1, 0.4); add(music, bell(92, 0.9), 34.6, 0.1, 0.1, 0.8)
for k, at in enumerate((34.95, 35.1, 35.25)): add(fx, click(1300 + 350 * k), at, 0.3, 0.1, 0.2)

# 36: the launcher. The floor drops out; each sky has its own chord.
add(fx, whoosh(0.9, 0.5, 200, 3500), 35.8, 0.2, 0, 0.3)
def bed(a, b, notes, g=0.13):
    for k in range(int(round((b - a) / 0.125))): add(music, pluck(notes[2 + (k * 3) % 5] + 12, 0.8), a + k * 0.125, g, 0.5 * (-1) ** k, 0.9)
bed(36, 37.5, CH[0][0]); bed(37.5, 38, CH[1][0], 0.17); bed(38, 38.5, CH[2][0], 0.17); bed(38.5, 40, CH[3][0])
for at, ch in ((37.5, 1), (38, 2), (38.5, 0)):
    add(fx, click(1700), at, 0.5, 0.4, 0.4); add(fx, whoosh(0.7, 0.35, 300, 7000), at, 0.22, 0.2, 0.4); add(fx, boom(1.0, 50), at, 0.2)
    for j, m in enumerate(CH[ch][0][2:]): add(music, bell(m + 12, 1.6), at + j * 0.02, 0.085, (j - 2) * 0.35, 0.9)
add(fx, click(1700), 40.0, 0.75, 0, 0.5); add(fx, boom(1.8, 44), 40.02, 0.5, 0, 0.2)
for k, m in enumerate((73, 80, 88)): add(music, bell(m), 40 + 0.03 * k, 0.12, (k - 1) * 0.5, 0.9)
add(fx, whoosh(1.85, 0.97, 200, 12000), 40.15, 0.42, 0, 0.15); roll(40.25, 42, 0.05, 0.26); add(fx, riser(1.8, 138.6), 40.1, 0.08, 0, 0.3)

# 42: two thousand blocks find their place, then the logo stands
add(fx, boom(2.2), 42, 0.6, 0, 0.1); add(fx, crash(1.8), 42, 0.14, 0, 0.3)
pent = [61, 64, 68, 71, 73, 76, 80, 83, 85, 88, 92, 95]
for k in range(110):
    u = (k / 110) ** 0.62; add(music, pluck(pent[min(11, int(u * 9 + rng.random() * 3))] + (12 if rng.random() < 0.3 else 0), 0.35, 1.7), 42.15 + 1.75 * u, 0.035 + 0.06 * u, rng.uniform(-0.9, 0.9), 0.5)
    add(fx, place(84 + int(8 * u)), 42.15 + 1.75 * u, 0.02 + 0.035 * u, rng.uniform(-0.9, 0.9), 0.1)
add(fx, whoosh(1.9, 0.98, 180, 10000), 42.05, 0.3); add(fx, riser(1.85, 138.6), 42.05, 0.07, 0, 0.3)
hit(44, 1.3); add(fx, thud(), 44, 0.9, 0, 0.2); add(fx, boom(3.2, 34), 44, 0.7, 0, 0.1)
for m in (37, 49, 56, 61, 64, 68, 73, 75, 80): add(music, sweep(saws(m, 3.9, 7, 0.12), np.geomspace(9000, 260, int(SR * 3.9))) * env(int(SR * 3.9), 0.005, 1.5, 0.12, 1.2)[:, None], 44, 0.17, 0, 0.5)
for at, m in ((44.45, 68), (44.7, 73), (44.95, 75), (45.2, 80), (45.5, 85), (46.0, 92), (46.75, 88), (47.0, 92)): add(music, bell(m, 3), at, 0.2 if at < 46.5 else 0.1, 0, 0.9)

# room, pumping under the kick, and the master
n_ir = int(SR * 2.6); tt = np.arange(n_ir) / SR
ir = rng.standard_normal((n_ir, 2)) * np.exp(-tt * 2.6)[:, None] * np.minimum(1, tt / 0.012)[:, None]; ir = band(ir, 220, 6500, 2); ir /= np.sqrt((ir ** 2).sum(0))
size = 2 ** int(np.ceil(np.log2(N + n_ir)))
wet = np.fft.irfft(np.fft.rfft(send, size, axis=0) * np.fft.rfft(ir, size, axis=0), size, axis=0)[:N]
duck = np.ones(N); tn = np.arange(N) / SR
for k in kicks:
    m = (tn >= k) & (tn < k + 0.4); duck[m] = np.minimum(duck[m], 1 - 0.72 * np.exp(-(tn[m] - k) * 11))
mix = drums * 0.52 + (music * 1.5 + wet * 0.65) * duck[:, None] + bass * 0.42 * duck[:, None] + fx * 0.8
mix = band(mix, 26, None, 2)
mix += 0.55 * band(mix, 2600, None, 1) - 0.18 * band(mix, None, 110, 1)  # air up, weight down
# Quiet before every drop, so the drop is the loud one
mix *= 0.86 * key([0, 1, 3.9, 4, 7.9, 8, 17.9, 18, 21.9, 22, 35.95, 36.05, 41.9, 42, 43.95, 44, 48], [1.1, 1.1, .8, .5, .72, 1.05, 1.05, .85, .8, 1, 1, .62, .78, .62, .72, 1.12, 1.0])[:, None]
peak = np.abs(mix).max(1); hop = 96; blocks = peak[: len(peak) // hop * hop].reshape(-1, hop).max(1)
need = np.minimum(1, 0.86 / np.maximum(blocks, 1e-6)); held = np.array([need[max(0, i - 2): i + 6].min() for i in range(len(need))])
gain = np.empty_like(held); g = 1.0
for i, h in enumerate(held): g = h if h < g else g + (h - g) * 0.03; gain[i] = g
gain = np.convolve(np.pad(gain, 2, 'edge'), np.ones(5) / 5, 'valid')
mix *= np.interp(np.arange(N), np.arange(len(gain)) * hop + hop / 2, gain)[:, None]
mix = np.tanh(mix * 1.1);
mix *= np.interp(tn, [0, 0.02, 47, 48], [0, 1, 1, 0])[:, None]
mix *= 0.89 / np.abs(mix).max()
out = (mix[: int(SR * T)] * 32767).astype('<i2')
with wave.open(sys.argv[1], 'wb') as w: w.setnchannels(2); w.setsampwidth(2); w.setframerate(SR); w.writeframes(out.tobytes())
