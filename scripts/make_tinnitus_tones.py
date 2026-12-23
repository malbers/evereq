"""
Makes the README's test tones (docs/tones): quiet 30 s sine tones, -30 dBFS peak, 1 s fades, mono MP3 so they play on
any phone, computer or player, plus one zip of them all. Then decodes each MP3 again and checks its pitch and level.

Usage: py -3 scripts/make_tinnitus_tones.py        (needs ffmpeg on the PATH)
"""
import math
import os
import struct
import subprocess
import zipfile

FS, SEC, LEVEL_DB = 48000, 30, -30.0
PITCHES = (3000, 4000, 5000, 6000, 7000, 8000, 10000, 12000, 14000)
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'docs', 'tones')


def tone(f):
    peak, total, buf = 10 ** (LEVEL_DB / 20), FS * SEC, bytearray()
    cyc = [math.sin(2 * math.pi * f * i / FS) for i in range(48)]   # whole kHz: 48 samples hold whole cycles
    for i in range(total):
        t = min(1.0, i / FS, (total - 1 - i) / FS)
        buf += struct.pack('<f', cyc[i % 48] * peak * (0.5 - 0.5 * math.cos(math.pi * t)))
    return bytes(buf)


def check(path, f):
    """One second from the middle: the level at the pitch, and of everything else (dBFS)."""
    raw = subprocess.run(['ffmpeg', '-v', 'error', '-i', path, '-f', 'f32le', '-ac', '1', '-ar', str(FS), '-'],
                         capture_output=True, check=True).stdout
    raw = raw[15 * FS * 4:16 * FS * 4]   # cut after decoding the whole file: seeking into an MP3 drops a little audio
    x = struct.unpack('<%df' % (len(raw) // 4), raw)
    n = len(x) // 48 * 48
    x = x[:n]
    re = 2 / n * sum(v * math.cos(2 * math.pi * f * i / FS) for i, v in enumerate(x))
    im = 2 / n * sum(v * math.sin(2 * math.pi * f * i / FS) for i, v in enumerate(x))
    rest = sum(v * v for v in x) / n - (re * re + im * im) / 2
    return 20 * math.log10(math.hypot(re, im)), 10 * math.log10(max(rest, 1e-20) * 2)


os.makedirs(OUT, exist_ok=True)
names = []
for f in PITCHES:
    name = f'{f // 1000}-khz.mp3'
    path = os.path.join(OUT, name)
    subprocess.run(['ffmpeg', '-v', 'error', '-y', '-f', 'f32le', '-ar', str(FS), '-ac', '1', '-i', '-', '-c:a', 'libmp3lame',
                    '-b:a', '128k', '-metadata', f'title={f // 1000} kHz test tone', '-metadata', 'album=EverEQ test tones',
                    path], input=tone(f), check=True)
    level, rest = check(path, f)
    print(f'{name}: {level:.2f} dBFS at the pitch, everything else {rest:.0f} dBFS, {os.path.getsize(path) // 1024} KB')
    assert abs(level - LEVEL_DB) < 0.5 and rest < level - 40, name
    names.append(name)
with zipfile.ZipFile(os.path.join(OUT, 'evereq-test-tones.zip'), 'w') as z:
    for n in names:
        z.write(os.path.join(OUT, n), f'EverEQ test tones/{int(n.split("-")[0]):02d} kHz.mp3')
