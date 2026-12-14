"""매장 목록 파일에서 추가·삭제·변경된 매장을 엑셀용 CSV로 정리한다.

python tools/shop_report.py            마지막 커밋과 비교
python tools/shop_report.py main       main 브랜치와 비교
결과: build/shop-report.csv
"""
import csv
import math
import subprocess
import sys
from collections import Counter, defaultdict
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SHOPS = "src/main/resources/osm-liquor-shops.tsv"
REPORT = ROOT / "build" / "shop-report.csv"
DUPLICATE_METERS = 100
PREFECTURES = [""] + (
    "홋카이도 아오모리현 이와테현 미야기현 아키타현 야마가타현 후쿠시마현 이바라키현 도치기현 군마현 사이타마현 지바현 도쿄도 가나가와현 "
    "니가타현 도야마현 이시카와현 후쿠이현 야마나시현 나가노현 기후현 시즈오카현 아이치현 미에현 시가현 교토부 오사카부 효고현 나라현 와카야마현 "
    "돗토리현 시마네현 오카야마현 히로시마현 야마구치현 도쿠시마현 가가와현 에히메현 고치현 후쿠오카현 사가현 나가사키현 구마모토현 오이타현 "
    "미야자키현 가고시마현 오키나와현").split()


def parse(text):
    rows = (line.split("\t") for line in text.splitlines() if line)
    return {
        osm_id: (name, float(lat), float(lng), local, kind, f"{PREFECTURES[int(code)]} {city}" if code else "")
        for osm_id, kind, name, local, code, city, lat, lng in rows
    }


def committed(base):
    subprocess.run(["git", "rev-parse", "--verify", "--quiet", f"{base}^{{commit}}"],
                   cwd=ROOT, check=True, capture_output=True)
    result = subprocess.run(["git", "show", f"{base}:{SHOPS}"], cwd=ROOT, capture_output=True)
    return parse(result.stdout.decode("utf-8")) if result.returncode == 0 else {}


def meters(a, b):
    x = (a[2] - b[2]) * math.cos(math.radians(a[1]))
    return math.hypot(x, a[1] - b[1]) * 111_320


def find_duplicates(shops):
    by_name = defaultdict(list)
    for osm_id, shop in shops.items():
        by_name["".join(shop[3].split()).lower()].append((osm_id, shop))
    return {
        osm_id
        for group in by_name.values()
        for osm_id, shop in group
        if any(other != osm_id and meters(shop, there) <= DUPLICATE_METERS for other, there in group)
    }


def main():
    sys.stdout.reconfigure(encoding="utf-8")
    base = sys.argv[1] if len(sys.argv) > 1 else "HEAD"
    path = ROOT / SHOPS
    if not path.exists():
        sys.exit(f"매장 목록 파일이 아직 없습니다: {SHOPS}")
    before, after = committed(base), parse(path.read_text(encoding="utf-8"))
    duplicates = find_duplicates(after)

    rows = []
    for osm_id in before.keys() | after.keys():
        old, new = before.get(osm_id), after.get(osm_id)
        if old == new:
            continue
        change = "추가" if old is None else "삭제" if new is None else "변경"
        name, lat, lng, local, kind, region = new or old
        notes = ["중복 의심"] if osm_id in duplicates else []
        if kind == "mixed":
            notes.append("주류 취급 확인")
        if change == "변경" and old[0] != name:
            notes.append(f"이전 이름: {old[0]}")
        if change == "변경" and old[1:3] != new[1:3]:
            notes.append(f"위치 {meters(old, new):.0f}m 이동")
        # 수식으로 시작하는 이름을 엑셀이 실행하지 않게 한다
        safe = ["'" + text if text[0] in "=+-@" else text for text in (name, local)]
        rows.append((change, *safe, region, " / ".join(notes), f"https://www.google.com/maps?q={lat},{lng}",
                     f"https://www.openstreetmap.org/{osm_id}"))
    rows.sort(key=lambda row: ("중복 의심" not in row[4], not row[4], row[0], row[3], row[1]))

    REPORT.parent.mkdir(exist_ok=True)
    with REPORT.open("w", encoding="utf-8-sig", newline="") as out:
        writer = csv.writer(out)
        writer.writerow(("구분", "매장 이름", "현지 이름", "지역", "확인할 점", "구글 지도", "OSM"))
        writer.writerows(rows)

    changes = Counter(row[0] for row in rows)
    print(f"기준 {base}: {len(before)}곳 → 현재 {len(after)}곳")
    print(", ".join(f"{kind} {changes[kind]}곳" for kind in ("추가", "삭제", "변경")))
    print(f"중복 의심 {len(duplicates)}곳")
    print(f"전체 표: {REPORT}")


if __name__ == "__main__":
    main()
