"""Xu ly giong doc cho mod Tu Tien.
Dung: python3 tools/voice_process.py <preset> [thu_muc_giong_goc] [thu_muc_dau_ra] [tien_to_file: cttc | vkqt]
Preset: vuonglam (lanh, tram, nen, cham) | hung (hung hon, dai dien, vang manh)
Can: python3, numpy, scipy, ffmpeg. Giong goc: cttc_l1..l4.ogg (mono).
"""
import sys, subprocess, numpy as np
from scipy.io import wavfile
from scipy.signal import butter, lfilter

SR = 44100
PRESET = sys.argv[1] if len(sys.argv) > 1 else "vuonglam"
RAW = sys.argv[2] if len(sys.argv) > 2 else "voice_raw"
DST = sys.argv[3] if len(sys.argv) > 3 else "src/main/resources/assets/tutien/sounds/voice"
PREFIX = sys.argv[4] if len(sys.argv) > 4 else "cttc"

PRESETS = {
    # Vuong Lam: lanh lung, tram on, cham rai, it vang, tieng dap tiet che
    "vuonglam": dict(p1=-2.0, p2=None, sub=0.30, tempo=0.90, bass=3, treble=-2,
                     comp=3, echo="aecho=0.8:0.7:50|110:0.25|0.15",
                     strengths=[0.25, 0.30, 0.40, 0.60], durs=[1.2, 1.2, 1.4, 2.2],
                     gain=0.7, drive=1.1),
    # Hung hon: day giong, vang dai dien, tieng dap manh
    "hung": dict(p1=-3.0, p2=-3.6, sub=0.60, tempo=1.0, bass=6, treble=0,
                 comp=5, echo="aecho=0.85:0.88:70|130|210|340:0.45|0.35|0.25|0.15",
                 strengths=[0.55, 0.65, 0.80, 1.0], durs=[1.6, 1.6, 1.8, 2.6],
                 gain=0.8, drive=1.3),
}
P = PRESETS[PRESET]

def rate(st): return 2 ** (st / 12.0)

def voice_chain(src, dst):
    r1 = rate(P["p1"])
    parts = [f"[0:a]aresample={SR},aformat=channel_layouts=mono,asplit={3 if P['p2'] is not None else 2}"
             + ("[a][b][c];" if P["p2"] is not None else "[a][c];"),
             f"[a]asetrate={int(SR*r1)},atempo={P['tempo']/r1:.5f},aresample={SR}[v1];"]
    mix = "[v1]"
    n = 1
    if P["p2"] is not None:
        r2 = rate(P["p2"])
        parts.append(f"[b]asetrate={int(SR*r2)},atempo={P['tempo']/r2:.5f},aresample={SR},volume=0.65[v2];")
        mix += "[v2]"; n += 1
    parts.append(f"[c]asetrate={SR//2},atempo={min(2.0, 2.0*P['tempo'])},aresample={SR},lowpass=f=450,volume={P['sub']}[v3];")
    mix += "[v3]"; n += 1
    tail = (f"{mix}amix=inputs={n}:normalize=0,bass=g={P['bass']}:f=140,"
            f"equalizer=f=2800:width_type=q:w=1.0:g=3,highpass=f=60,"
            + (f"treble=g={P['treble']}:f=6000," if P["treble"] else "")
            + f"acompressor=threshold=0.06:ratio={P['comp']}:attack=4:release=120:makeup=3,"
            f"{P['echo']},apad=pad_dur=0.8[o]")
    fc = "".join(parts) + tail
    subprocess.run(["ffmpeg", "-y", "-v", "error", "-i", src, "-filter_complex", fc,
                    "-map", "[o]", "-ar", str(SR), "-ac", "1", dst], check=True)

def impact(strength, dur):
    t = np.arange(int(SR * dur)) / SR
    f = 32 + 90 * np.exp(-t * 7)
    ph = 2 * np.pi * np.cumsum(f) / SR
    sub = np.sin(ph) * np.exp(-t * (3.0 if dur < 2 else 2.0))
    rng = np.random.default_rng(7)
    b, a = butter(2, 700 / (SR / 2)); noise = lfilter(b, a, rng.standard_normal(len(t)))
    noise = noise / np.max(np.abs(noise)) * np.exp(-t * 8) * 0.55
    gong = sum(np.sin(2 * np.pi * fr * t + i) * np.exp(-t * (1.3 + i * 0.5)) * (0.14 / (i + 1))
               for i, fr in enumerate([196, 196 * 2.76, 196 * 5.4, 196 * 8.93]))
    rumble = 0
    if dur >= 2:
        b2, a2 = butter(2, 180 / (SR / 2)); r = lfilter(b2, a2, rng.standard_normal(len(t)))
        rumble = r / np.max(np.abs(r)) * np.exp(-t * 1.4) * 0.5
    return strength * (sub * 0.9 + noise + gong + rumble)

for i in range(1, 5):
    voice_chain(f"{RAW}/{PREFIX}_l{i}.ogg", f"v{i}.wav")
    sr, v = wavfile.read(f"v{i}.wav")
    v = v.astype(np.float32) / 32768.0 if v.dtype == np.int16 else v.astype(np.float32)
    v = np.concatenate([np.zeros(int(SR * 0.12), dtype=np.float32), v])
    imp = impact(P["strengths"][i - 1], P["durs"][i - 1]).astype(np.float32)
    n = max(len(v), len(imp)); mix = np.zeros(n, dtype=np.float32)
    mix[:len(v)] += v; mix[:len(imp)] += imp * P["gain"]
    fade = int(SR * 0.35); mix[-fade:] *= np.linspace(1, 0, fade)
    mix = np.tanh(mix * P["drive"]) / np.tanh(P["drive"])
    mix = mix / np.max(np.abs(mix)) * 0.92
    wavfile.write(f"m{i}.wav", SR, (mix * 32767).astype(np.int16))
    subprocess.run(["ffmpeg", "-y", "-v", "error", "-i", f"m{i}.wav", "-ac", "1",
                    "-c:a", "libvorbis", "-q:a", "6", f"{DST}/{PREFIX}_l{i}.ogg"], check=True)
    print(PRESET, i, "ok", round(n / SR, 2), "s")
