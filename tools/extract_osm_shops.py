"""OSM 일본 덤프에서 주류 매장(shop=alcohol)만 뽑아 TSV로 저장한다.

pip install osmium
덤프: https://download.geofabrik.de/asia/japan-latest.osm.pbf
python tools/extract_osm_shops.py japan.osm.pbf src/main/resources/osm-liquor-shops.tsv
"""
import sys

import osmium
from osmium.filter import IdFilter, TagFilter

source, target = sys.argv[1:]


def shop_name(tags):
    name = " ".join(tags.get("name", "").split())
    branch = " ".join(tags.get("branch", "").split())
    return f"{name} {branch}"[:100].strip() if branch and branch not in name else name[:100]


shops, ways = [], []
for obj in osmium.FileProcessor(source).with_filter(TagFilter(("shop", "alcohol"))):
    name = shop_name(obj.tags)
    if not name:
        continue
    if obj.is_node():
        shops.append((f"node/{obj.id}", name, obj.lat, obj.lon))
    elif obj.is_way():
        ways.append((obj.id, name, {n.ref for n in obj.nodes}))

wanted = set().union(*(refs for _, _, refs in ways))
points = {
    node.id: (node.lat, node.lon)
    for node in osmium.FileProcessor(source, osmium.osm.NODE).with_filter(IdFilter(wanted))
}
for way_id, name, refs in ways:
    found = [points[ref] for ref in refs if ref in points]
    if found:
        lats, lons = zip(*found)
        shops.append((f"way/{way_id}", name, (min(lats) + max(lats)) / 2, (min(lons) + max(lons)) / 2))

with open(target, "w", encoding="utf-8", newline="\n") as out:
    for osm_id, name, lat, lon in sorted(shops):
        out.write(f"{osm_id}\t{name}\t{lat:.6f}\t{lon:.6f}\n")
print(len(shops))
