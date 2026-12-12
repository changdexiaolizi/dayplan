#!/usr/bin/env python3
"""生成 App 里用的轻白噪音（雨声 / 风扇 / 海浪 / 溪流），16bit 单声道 22.05kHz。"""
import math
import os
import random
import struct
import wave
from array import array

SR = 22050
SEC = 20
N = SR * SEC
OUT = os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "assets", "sounds")


def save(name, samples):
    peak = max(1e-6, max(abs(s) for s in samples))
    scale = 0.5 / peak
    data = array("h", (int(max(-1.0, min(1.0, s * scale)) * 32767) for s in samples))
    os.makedirs(OUT, exist_ok=True)
    path = os.path.join(OUT, name)
    with wave.open(path, "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes(data.tobytes())
    print(name, os.path.getsize(path) // 1024, "KB")


def loopify(x, ms=350):
    k = int(SR * ms / 1000)
    keep = len(x) - k
    for i in range(k):
        f = i / k
        x[i] = x[i] * f + x[keep + i] * (1.0 - f)
    return x[:keep]


def rain():
    random.seed(11)
    out = []
    hp = 0.0
    prev = 0.0
    drop = 0.0
    for _ in range(N):
        w = random.uniform(-1.0, 1.0)
        hp = 0.86 * (hp + w - prev)
        prev = w
        if random.random() < 0.0018:
            drop = random.uniform(0.15, 0.5)
        drop *= 0.996
        out.append(hp * 0.22 + drop * math.sin(drop * 900.0))
    return loopify(out)


def fan():
    random.seed(22)
    out = []
    lp = 0.0
    brown = 0.0
    hum = 0.0
    for i in range(N):
        w = random.uniform(-1.0, 1.0)
        brown = 0.995 * brown + 0.02 * w
        lp += 0.02 * (brown - lp)
        hum = 0.012 * math.sin(2 * math.pi * 57.0 * i / SR)
        out.append(lp * 1.6 + hum)
    return loopify(out)


def waves():
    random.seed(33)
    out = []
    lp = 0.0
    brown = 0.0
    for i in range(N):
        w = random.uniform(-1.0, 1.0)
        brown = 0.997 * brown + 0.015 * w
        lp += 0.006 * (brown - lp)
        env = 0.35 + 0.65 * (0.5 + 0.5 * math.sin(2 * math.pi * i / (SR * 9.0) - 1.2))
        out.append(lp * env * 2.6)
    return loopify(out)


def stream():
    random.seed(44)
    out = []
    a = 0.0
    b = 0.0
    for i in range(N):
        w = random.uniform(-1.0, 1.0)
        a += 0.09 * (w - a)
        b += 0.012 * (w - b)
        wob = 0.75 + 0.25 * math.sin(2 * math.pi * i / (SR * 3.7))
        out.append((a - b) * 0.55 * wob)
    return loopify(out)


if __name__ == "__main__":
    save("rain.wav", rain())
    save("fan.wav", fan())
    save("waves.wav", waves())
    save("stream.wav", stream())
