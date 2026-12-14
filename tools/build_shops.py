"""원본 매장 목록에 한국어 이름과 지역을 붙여 앱이 읽는 파일을 만든다.

pip install sudachipy sudachidict_core
주소 데이터(tools/regions.py 참고)를 build/japanese-addresses.csv로 받아 둔다.
python tools/build_shops.py
이름이 틀렸으면 tools/korean_names.py의 FIXES나 WORDS를 고치고 다시 실행한다.
"""
import sys
from pathlib import Path

from korean_names import to_korean
from regions import Regions

ROOT = Path(__file__).resolve().parent.parent
RAW = ROOT / "tools" / "osm-shops-raw.tsv"
TARGET = ROOT / "src" / "main" / "resources" / "osm-liquor-shops.tsv"

sys.stdout.reconfigure(encoding="utf-8")
regions = Regions(ROOT / "build" / "japanese-addresses.csv")
rows, failed = [], []
for line in RAW.read_text(encoding="utf-8").splitlines():
    osm_id, kind, name, hiragana, lat, lng = line.split("\t")
    korean = to_korean(name, hiragana)
    if korean is None:
        failed.append(name)
        korean = name
    prefecture, city = regions.find(float(lat), float(lng)) or ("", "")
    rows.append("\t".join((osm_id, kind, korean, name, str(prefecture), city, lat, lng)))
TARGET.write_text("\n".join(rows) + "\n", encoding="utf-8", newline="\n")
print(f"{len(rows)}곳, 한국어로 바꾸지 못한 이름 {len(failed)}곳: {', '.join(failed)}")
