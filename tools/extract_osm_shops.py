"""OSM 일본 덤프에서 주류 매장과 주류를 취급하는 체인점을 뽑아 원본 목록을 만든다.

pip install osmium
덤프: https://download.geofabrik.de/asia/japan-latest.osm.pbf
python tools/extract_osm_shops.py japan.osm.pbf tools/osm-shops-raw.tsv
그다음 tools/build_shops.py로 한국어 이름을 붙인다.
"""
import re
import sys

import osmium
from osmium.filter import IdFilter, KeyFilter

# 주류 전문점은 아니지만 위스키를 파는 지점이 있는 체인점
MIXED_CHAINS = re.compile(r"ビックカメラ|bic ?camera|ヨドバシ|yodobashi|ドン・?キホーテ|don quijote|コストコ|costco|成城石井", re.I)
DEPARTMENT_STORES = re.compile(r"高島屋|髙島屋|伊勢丹|三越|大丸|松坂屋|西武|東武|そごう|阪急|阪神")

# 같은 체인이라도 술을 팔지 않는 업종과 소형 부속 매장은 뺀다
MIXED_SHOP_TYPES = {"electronics", "department_store", "supermarket", "variety_store", "wholesale", "convenience", "general", "mall", "duty_free",
                    "deli", "food", "computer", "discount", "yes"}
JAPANESE = re.compile(r"[ぁ-ヺ一-龥]")
EXCLUDED = re.compile(r"サテライト|ギフト|トラベル館|修理|メガネ|製菓")


def clean(text):
    return " ".join(text.split())


def kind_of(tags):
    shop = tags.get("shop")
    if shop == "alcohol":
        return "liquor"
    names = " ".join(tags.get(key, "") for key in ("name", "name:ja", "name:en", "brand", "branch"))
    if shop not in MIXED_SHOP_TYPES or EXCLUDED.search(names):
        return None
    if shop == "duty_free" or MIXED_CHAINS.search(names):
        return "mixed"
    if shop == "department_store" and DEPARTMENT_STORES.search(names):
        return "mixed"
    return None


def main():
    source, target = sys.argv[1:]
    shops, ways = [], []
    for obj in osmium.FileProcessor(source, osmium.osm.NODE | osmium.osm.WAY).with_filter(KeyFilter("shop")):
        tags = obj.tags
        kind = kind_of(tags)
        name = clean(tags.get("name", ""))
        if not JAPANESE.search(name):
            name = clean(tags.get("name:ja", "")) or name
        if not kind or not name:
            continue
        branch = clean(tags.get("branch", ""))
        hiragana = clean(tags.get("name:ja-Hira") or tags.get("name:ja_kana", ""))
        if branch and branch not in name:
            name, hiragana = f"{name} {branch}", ""
        row = [f"{'node' if obj.is_node() else 'way'}/{obj.id}", kind, name[:100].strip(), hiragana]
        if obj.is_node():
            shops.append((*row, obj.lat, obj.lon))
        else:
            ways.append((row, {n.ref for n in obj.nodes}))

    wanted = set().union(*(refs for _, refs in ways))
    points = {
        node.id: (node.lat, node.lon)
        for node in osmium.FileProcessor(source, osmium.osm.NODE).with_filter(IdFilter(wanted))
    }
    for row, refs in ways:
        found = [points[ref] for ref in refs if ref in points]
        if found:
            lats, lons = zip(*found)
            shops.append((*row, (min(lats) + max(lats)) / 2, (min(lons) + max(lons)) / 2))

    with open(target, "w", encoding="utf-8", newline="\n") as out:
        for *texts, lat, lon in sorted(shops):
            out.write("\t".join(texts) + f"\t{lat:.6f}\t{lon:.6f}\n")
    print(f"{len(shops)}곳")


if __name__ == "__main__":
    main()
