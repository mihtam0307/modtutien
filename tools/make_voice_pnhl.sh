#!/data/data/com.termux/files/usr/bin/bash
# Tao giong doc cho chieu #3 Phat No Hoa Lien (chay trong Termux, tai thu muc goc du an).
# Can: pkg install ffmpeg python python-numpy scipy ; pip install edge-tts
# Ket qua: voice_raw/pnhl_l1..l4.ogg (giong goc) + sounds/voice/pnhl_l1..l4.ogg (da xu ly, phong cach Vuong Lam)
set -e
cd "$(dirname "$0")/.."
mkdir -p voice_raw
V=zh-CN-YunjianNeural
mk() {
  edge-tts --voice "$V" --rate=-10% --pitch=-15Hz --text "$2" --write-media "/tmp/pnhl_$1.mp3"
  ffmpeg -y -v error -i "/tmp/pnhl_$1.mp3" -ac 1 -c:a libvorbis "voice_raw/pnhl_l$1.ogg"
}
mk 1 "异火汇聚！"
mk 2 "佛怒火莲，开！"
mk 3 "红莲业火，焚尽八荒！"
mk 4 "佛怒，灭世！"
python3 tools/voice_process.py vuonglam voice_raw src/main/resources/assets/tutien/sounds/voice pnhl
rm -f v?.wav m?.wav
echo "Xong. Neu cau nao dai/ngan khac, chinh V_L1..V_L4 (tick) dau file skill/PhatNoHoaLien.java"
