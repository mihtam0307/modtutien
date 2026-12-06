#!/data/data/com.termux/files/usr/bin/bash
# Tao giong doc cho chieu #4 Tat Dau Thanh Binh (chay trong Termux, tai thu muc goc du an).
# Can: pkg install ffmpeg python python-numpy scipy ; pip install edge-tts
# Ket qua: voice_raw/tdtb_l1..l4.ogg (giong goc) + sounds/voice/tdtb_l1..l4.ogg (da xu ly, phong cach Vuong Lam)
set -e
cd "$(dirname "$0")/.."
mkdir -p voice_raw
V=zh-CN-YunjianNeural
mk() {
  edge-tts --voice "$V" --rate=-10% --pitch=-15Hz --text "$2" --write-media "/tmp/tdtb_$1.mp3"
  ffmpeg -y -v error -i "/tmp/tdtb_$1.mp3" -ac 1 -c:a libvorbis "voice_raw/tdtb_l$1.ogg"
}
mk 1 "灵豆为引！"
mk 2 "撒豆成兵！"
mk 3 "豆化天兵，列阵！"
mk 4 "兵锋所指，神魔皆退！"
python3 tools/voice_process.py vuonglam voice_raw src/main/resources/assets/tutien/sounds/voice tdtb
rm -f v?.wav m?.wav
echo "Do dai tung cau (giay) - dung de chinh V_L1..V_L4 (tick = giay x 20) dau file skill/TatDauThanhBinh.java:"
for i in 1 2 3 4; do
  echo -n "  cau $i: "; ffprobe -v error -show_entries format=duration -of csv=p=0 "src/main/resources/assets/tutien/sounds/voice/tdtb_l$i.ogg"
done
echo "Luu y: chu cuoi cau 4 (退) nen roi dung luc Phap Tuong bo kich (T_SLAM = 246 tick)."
