"""좌표에서 가장 가까운 주소를 찾아 도도부현 코드와 한국어 시·구 이름을 돌려준다.

주소 데이터: Geolonia 住所データ (CC BY 4.0)
https://raw.githubusercontent.com/geolonia/japanese-addresses/master/data/latest.csv
"""
import csv
import math
from collections import defaultdict

from korean_names import kana_to_hangul

# 시 아래에 구가 있는 정령지정도시의 읽는 법
CITIES_WITH_WARDS = ("サッポロシ", "センダイシ", "サイタマシ", "チバシ", "ヨコハマシ", "カワサキシ", "サガミハラシ", "ニイガタシ", "シズオカシ", "ハママツシ", "ナゴヤシ",
                     "キョウトシ", "オオサカシ", "サカイシ", "コウベシ", "オカヤマシ", "ヒロシマシ", "キタキュウシュウシ", "フクオカシ", "クマモトシ")
CELL = 0.1


def unit(name, kana):
    for kanji, reading, korean in (("市", "シ", "시"), ("区", "ク", "구")):
        if name.endswith(kanji) and kana.endswith(reading):
            return kana_to_hangul(kana[:-1]) + korean
    return kana_to_hangul(kana)


def korean_city(name, kana):
    kana = kana.replace(" ", "")
    if "市" in name and name.endswith("区"):
        for city in CITIES_WITH_WARDS:
            if kana.startswith(city):
                return f"{unit('市', city)} {unit('区', kana[len(city):])}"
    if "郡" in name and name[-1] in "町村" and "グン" in kana:
        kana = kana.split("グン", 1)[1]
    return unit(name, kana)


class Regions:
    def __init__(self, path):
        self.cells = defaultdict(list)
        cities = {}
        with open(path, encoding="utf-8", newline="") as file:
            for row in csv.DictReader(file):
                if not row["緯度"] or not row["経度"]:
                    continue
                key = row["市区町村コード"]
                if key not in cities:
                    cities[key] = (int(row["都道府県コード"]), korean_city(row["市区町村名"], row["市区町村名カナ"]))
                lat, lng = float(row["緯度"]), float(row["経度"])
                self.cells[math.floor(lat / CELL), math.floor(lng / CELL)].append((lat, lng, cities[key]))

    def find(self, lat, lng):
        x, y, scale = math.floor(lat / CELL), math.floor(lng / CELL), math.cos(math.radians(lat))
        for radius in (1, 3, 10):
            near = [
                (math.hypot(a - lat, (b - lng) * scale), region)
                for i in range(x - radius, x + radius + 1)
                for j in range(y - radius, y + radius + 1)
                for a, b, region in self.cells.get((i, j), ())
            ]
            if near:
                return min(near)[1]
        return None
