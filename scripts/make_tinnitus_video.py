"""
Makes one MP4 of all the test tones for the README's inline player (GitHub plays an uploaded video on the page, but
only offers an MP3 as a download). Each tone: 15 s at -30 dBFS peak with 1 s fades and its pitch on screen, then 2 s of
silence. Then decodes the video again and checks every tone's pitch and level, and that the gaps are silent.

Usage: py -3 scripts/make_tinnitus_video.py OUT.mp4        (needs ffmpeg on the PATH; Windows fonts)
Upload it in GitHub's web editor (drag it into the README's edit box) and use the user-attachments link it gives.
"""
import math
import os
import struct
import subprocess
import sys
import tempfile

FS, TONE, GAP, LEVEL_DB = 48000, 15, 2, -30.0
PITCHES = (3000, 4000, 5000, 6000, 7000, 8000, 10000, 12000, 14000)
SLOT = TONE + GAP
FONT, BOLD = 'C\\:/Windows/Fonts/segoeui.ttf', 'C\\:/Windows/Fonts/segoeuib.ttf'
FIRST = 'Set a comfortable volume now, then leave it alone.'
REST = 'Can\u2019t hear it? Don\u2019t turn it up.'


def text(name, font, size, colour, y):
    return (f"drawtext=fontfile='{font}':textfile={name}:expansion=none:fontsize={size}:fontcolor={colour}"
            f":x=(w-text_w)/2:y={y}")


def make(out):
    peak = 10 ** (LEVEL_DB / 20)
    with tempfile.TemporaryDirectory() as d:
        def put(name, s):
            with open(os.path.join(d, name), 'w', encoding='utf-8', newline='') as f:
                f.write(s)
        parts, joins = [], ''
        put('foot.txt', 'EverEQ test tones. Pick the one closest to your ringing.')
        for i, f in enumerate(PITCHES):
            put(f'big{i}.txt', f'{f // 1000} kHz')
            put(f'count{i}.txt', f'Tone {i + 1} of {len(PITCHES)}')
            put(f'tip{i}.txt', REST if i else FIRST)
            parts.append(f'color=c=0x14161A:s=1280x720:r=10:d={SLOT},' + ','.join((
                text(f'count{i}.txt', FONT, 34, '0x9AA3AF', 130), text(f'big{i}.txt', BOLD, 190, '0xFFFFFF', 210),
                text(f'tip{i}.txt', FONT, 40, '0xF2C572', 490), text('foot.txt', FONT, 28, '0x9AA3AF', 610))) + f'[v{i}]')
            parts.append(f"aevalsrc=exprs='{peak:.7f}*sin(2*PI*{f}*t)':s={FS}:d={TONE},afade=t=in:d=1,"
                         f"afade=t=out:st={TONE - 1}:d=1,apad=whole_dur={SLOT}[a{i}]")
            joins += f'[v{i}][a{i}]'
        graph = ';'.join(parts) + f';{joins}concat=n={len(PITCHES)}:v=1:a=1[v][a]'
        subprocess.run(['ffmpeg', '-v', 'error', '-y', '-filter_complex', graph, '-map', '[v]', '-map', '[a]',
                        '-c:v', 'libx264', '-preset', 'fast', '-crf', '24', '-pix_fmt', 'yuv420p', '-g', '20',
                        '-c:a', 'aac', '-b:a', '192k', '-cutoff', '20000', '-movflags', '+faststart', os.path.abspath(out)],
                       cwd=d, check=True)


def check(out):
    raw = subprocess.run(['ffmpeg', '-v', 'error', '-i', out, '-vn', '-f', 'f32le', '-ac', '1', '-ar', str(FS), '-'],
                         capture_output=True, check=True).stdout
    x = struct.unpack('<%df' % (len(raw) // 4), raw)
    for i, f in enumerate(PITCHES):
        s = x[(i * SLOT + 7) * FS:(i * SLOT + 8) * FS]
        re = 2 / FS * sum(v * math.cos(2 * math.pi * f * k / FS) for k, v in enumerate(s))
        im = 2 / FS * sum(v * math.sin(2 * math.pi * f * k / FS) for k, v in enumerate(s))
        level = 20 * math.log10(math.hypot(re, im))
        rest = 10 * math.log10(max(sum(v * v for v in s) / FS * 2 - (re * re + im * im), 1e-20))
        a = int((i * SLOT + TONE + 0.5) * FS)
        gap = 20 * math.log10(max(max(abs(v) for v in x[a:a + FS]), 1e-9))
        print(f'{f} Hz: {level:.2f} dBFS, everything else {rest:.0f} dBFS, gap after it {gap:.0f} dBFS')
        assert abs(level - LEVEL_DB) < 0.5 and rest < level - 40 and gap < -80, f
    print(f'{out}: {os.path.getsize(out) / 1e6:.2f} MB, {len(x) / FS:.0f} s')


make(sys.argv[1])
check(sys.argv[1])
