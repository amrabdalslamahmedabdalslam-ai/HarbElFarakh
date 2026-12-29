#!/usr/bin/env python3
"""توليد كل أصوات اللعبة برمجياً كملفات WAV (بدون أي أصول خارجية).

الاستخدام: python3 tools/generate_sounds.py
النتيجة: app/src/main/res/raw/*.wav
كل الأصوات مُصنّعة من دوال جيب/مربع/منشار وضجيج — لا يوجد أي صوت منسوخ.
"""
import math
import os
import random
import struct
import wave

SR = 22050
OUT = os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "res", "raw")
os.makedirs(OUT, exist_ok=True)
rng = random.Random(42)


def write_wav(name, samples):
    """samples: list[float] في النطاق [-1, 1]"""
    peak = max(1e-6, max(abs(s) for s in samples))
    gain = 0.85 / peak
    frames = b"".join(
        struct.pack("<h", int(max(-32767, min(32767, s * gain * 32767))))
        for s in samples
    )
    path = os.path.join(OUT, name + ".wav")
    with wave.open(path, "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes(frames)
    print(f"  {name}.wav  ({len(samples)/SR:.2f}s)")


def tone(f0, f1, dur, wave="sine", vol=0.7):
    n = int(SR * dur)
    out = []
    phase = 0.0
    for i in range(n):
        t = i / n
        freq = f0 + (f1 - f0) * t
        phase += 2 * math.pi * freq / SR
        if wave == "sine":
            v = math.sin(phase)
        elif wave == "square":
            v = 1.0 if math.sin(phase) >= 0 else -1.0
        elif wave == "saw":
            v = 2 * ((phase / (2 * math.pi)) % 1.0) - 1.0
        else:
            v = math.sin(phase)
        env = math.exp(-3.0 * t)  # تلاشٍ أسي
        out.append(v * vol * env)
    return out


def noise(dur, vol=0.8, smooth=0):
    n = int(SR * dur)
    out = []
    acc = 0.0
    for i in range(n):
        t = i / n
        white = rng.uniform(-1, 1)
        if smooth:  # مرشح تمرير منخفض بسيط (متوسط متحرك)
            acc = acc * 0.82 + white * 0.18
            white = acc * 2.2
        env = math.exp(-3.5 * t)
        out.append(white * vol * env)
    return out


def mix(*parts):
    """دمج مقاطع متداخلة ببدايات مختلفة: (بداية_بالثواني, عينة)"""
    total = 0
    for start, s in parts:
        total = max(total, int(SR * start) + len(s))
    out = [0.0] * total
    for start, s in parts:
        off = int(SR * start)
        for i, v in enumerate(s):
            out[off + i] += v
    return out


def seq(notes, note_dur, wave="sine", vol=0.6):
    """نغمات متتابعة: notes = [(f0, f1), ...]"""
    parts = []
    for i, (f0, f1) in enumerate(notes):
        parts.append((i * note_dur, tone(f0, f1, note_dur * 1.15, wave, vol)))
    return mix(*parts)


print("توليد أصوات HarbElFarakh ...")

# إطلاق النار: مسح مربع قصير هابط
write_wav("shoot", tone(880, 220, 0.08, "square", 0.45))
# إصابة دجاجة: فرقعة خفيفة
write_wav("hit", mix((0, noise(0.05, 0.6)), (0, tone(320, 140, 0.07, "saw", 0.35))))
# سقوط دجاجة: "صياح" هابط مضحك
write_wav("chick_die", mix(
    (0, tone(620, 90, 0.28, "saw", 0.55)),
    (0.02, noise(0.15, 0.4, smooth=1)),
))
# انفجار صغير
write_wav("explosion", mix(
    (0, noise(0.28, 0.9, smooth=1)),
    (0, tone(160, 45, 0.22, "sine", 0.7)),
))
# انفجار كبير (اللاعب / الزعيم)
write_wav("explosion_big", mix(
    (0, noise(0.7, 1.0, smooth=1)),
    (0, tone(120, 32, 0.6, "sine", 0.9)),
    (0.05, noise(0.4, 0.6)),
))
# إصابة اللاعب
write_wav("player_hit", mix(
    (0, tone(200, 40, 0.32, "saw", 0.7)),
    (0, noise(0.2, 0.6)),
))
# قوة خارقة: أربيجيو صاعد
write_wav("powerup", seq([(523, 523), (659, 659), (784, 784), (1046, 1046)], 0.09, "triangle", 0.6))
# صاروخ: صاعد حاد
write_wav("missile", mix(
    (0, tone(160, 920, 0.26, "saw", 0.5)),
    (0, noise(0.18, 0.3, smooth=1)),
))
# بداية موجة: نغمتان واثقتان
write_wav("wave", seq([(440, 440), (660, 660), (880, 880)], 0.11, "triangle", 0.6))
# تحذير الزعيم: إنذار متناوب
write_wav("boss_warn", seq([(440, 440), (880, 880)] * 3, 0.11, "square", 0.45))
# تطهير الموجة: أربيجيو نصر
write_wav("wave_clear", seq([(392, 392), (523, 523), (659, 659), (784, 784)], 0.10, "triangle", 0.6))
# درع: رنين معدني
write_wav("shield", tone(760, 520, 0.18, "sine", 0.6))
# نهاية اللعبة: نزول حزين
write_wav("gameover", seq([(392, 392), (330, 330), (262, 262), (196, 180)], 0.18, "triangle", 0.6))
# نقرة واجهة
write_wav("click", tone(900, 700, 0.05, "sine", 0.5))
# قذف بيضة (خفيف، يُشغّل بمستوى منخفض)
write_wav("egg_lob", tone(290, 520, 0.09, "sine", 0.4))

print("تم توليد", len(os.listdir(OUT)), "ملفاً في", os.path.abspath(OUT))
