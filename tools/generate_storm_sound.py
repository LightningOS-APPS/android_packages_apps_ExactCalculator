# SPDX-FileCopyrightText: LightningOS
# SPDX-License-Identifier: Apache-2.0
# Synthesises res/raw/storm.ogg: python3 generate_storm_sound.py, then
# ffmpeg -i storm.wav -c:a libvorbis -q:a 3 -ac 1 ../res/raw/storm.ogg
import numpy as np
from scipy.signal import butter, sosfilt
from scipy.io import wavfile
sr=44100; T=5.2; n=int(sr*T); t=np.arange(n)/sr
rng=np.random.default_rng(7)
def bp(x,lo,hi,o=4): return sosfilt(butter(o,[lo,hi],btype='band',fs=sr,output='sos'),x)
def lp(x,f,o=4): return sosfilt(butter(o,f,btype='low',fs=sr,output='sos'),x)
def hp(x,f,o=4): return sosfilt(butter(o,f,btype='high',fs=sr,output='sos'),x)
def env(points):  # piecewise linear envelope [(time, level)]
    ts,vs=zip(*points); return np.interp(t,ts,vs)
STRIKE,AFTER,DOUSE,OUT=0.88,1.20,3.22,4.26

# rain: band-passed noise plus individual drops
rain=bp(rng.standard_normal(n),700,7000)*0.18
drops=np.zeros(n)
for i in rng.integers(0,n-2000,1400):
    k=np.arange(600); drops[i:i+600]+=np.sin(2*np.pi*rng.uniform(2500,6000)*k/sr)*np.exp(-k/60)*rng.uniform(0.05,0.25)
rain=(rain+hp(drops,1500))*env([(0,0),(0.5,0.8),(2.7,0.8),(3.1,1.4),(4.4,1.4),(5.2,0)])

# thunder: a sharp tearing crack, then a long rolling rumble
thunder=np.zeros(n)
for at,gain in ((STRIKE,1.0),(AFTER,0.45)):
    i=int(at*sr); L=int(0.35*sr); k=np.arange(L)
    crack=hp(rng.standard_normal(L),250)*np.exp(-k/(0.05*sr))
    crack+=bp(rng.standard_normal(L),80,1200)*np.exp(-k/(0.12*sr))*0.8
    thunder[i:i+L]+=crack*gain*1.6
brown=np.cumsum(rng.standard_normal(n)); brown-=np.convolve(brown,np.ones(4000)/4000,'same')
rumble=lp(brown,140)
rolls=lp(np.abs(rng.standard_normal(n)),3)*8+0.4  # slow random rolls
rumble*=env([(0,0),(STRIKE,0),(STRIKE+0.15,1.0),(1.6,0.8),(2.6,0.55),(4.0,0.25),(5.0,0)])*rolls
thunder+=rumble/np.max(np.abs(rumble))*0.9

# fire: crackle pops and a soft roar while it burns
burn=env([(0,0),(STRIKE,0),(STRIKE+0.2,1),(DOUSE,1),(OUT,0),(5.2,0)])
fire=bp(rng.standard_normal(n),150,1500)*0.08
pops=np.zeros(n)
for i in rng.integers(int(STRIKE*sr),int(OUT*sr),220):
    L=rng.integers(150,900); k=np.arange(L)
    pops[i:i+L]+=rng.standard_normal(L)*np.exp(-k/(L/5))*rng.uniform(0.2,0.9)
fire=(fire+bp(pops,800,6000)*0.6)*burn

# sizzle as the rain puts the fire out
sizzle=hp(rng.standard_normal(n),3500)*env([(0,0),(DOUSE-0.1,0),(DOUSE+0.4,0.35),(OUT,0.25),(4.8,0),(5.2,0)])

mix=rain*1.6+thunder*0.9+fire*0.9+sizzle*0.7
mix*=env([(0,0),(0.05,1),(5.0,1),(5.2,0)])
mix=np.tanh(mix/np.max(np.abs(mix))*1.4)*0.9
wavfile.write('storm.wav',sr,(mix*32767).astype(np.int16))
print('ok')
