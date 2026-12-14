# whisky-abroad
해외 리쿼샵 위스키 가격 공유하기 (현재 일본 한정)

- 지도에서 리쿼샵을 눌러 가격 글을 보고 올립니다. 지도에 없는 매장은 위치를 찍어 추가합니다.
- 검색창에서 매장과 위스키 중 무엇을 찾을지 고릅니다. 위스키로 찾으면 매장별 최근 가격을 싼 순서로 보여줍니다.
- 매장 목록은 도도부현과 시·구별로 나뉩니다.

## 실행
JDK 17로 `./gradlew bootRun` (Windows: `.\gradlew.bat bootRun`) 실행 후 http://localhost:8080 접속.
API 키나 결제 등록은 필요 없습니다. 테스트는 `./gradlew test`.

## 데이터
- 네이버 카페 글은 자동 수집하지 않습니다. 가격은 사용자가 직접 올린 것만 저장합니다.
- 지도와 초기 매장 목록(`src/main/resources/osm-liquor-shops.tsv`)은
  © [OpenStreetMap](https://www.openstreetmap.org/copyright) contributors, ODbL 1.0입니다.
  출처 표시는 지우면 안 되고, 이 매장 목록을 고쳐서 배포하면 같은 라이선스로 공개해야 합니다.
- 매장 목록은 앱을 시작할 때 DB에 반영됩니다(추가·수정만 하고 삭제는 하지 않음).
- 목록을 새로 만들 때는 `tools/extract_osm_shops.py`로 OSM 덤프에서 원본(`tools/osm-shops-raw.tsv`)을 뽑고,
  `tools/build_shops.py`로 한국어 이름과 지역을 붙입니다. 필요한 패키지는 각 파일 맨 위에 있습니다.
- 지역 정보는 [Geolonia 住所データ](https://github.com/geolonia/japanese-addresses)(CC BY 4.0)를 가공한 것입니다.
- 한국어 이름은 자동 변환이라 한자 읽기가 틀릴 수 있습니다. `tools/korean_names.py`의 `FIXES`에 추가하면 고쳐집니다.

## 검수
- Claude Code에서 "change-reviewer 에이전트로 검토해줘"라고 하면 바뀐 점, 문제, 직접 확인할 것을 정리해 줍니다.
- `python tools/shop_report.py`는 추가·삭제·변경된 매장을 `build/shop-report.csv`로 만듭니다. 엑셀에서 열 수 있습니다.

## 공개 전에 필요한 것
- 로그인, 글과 매장의 수정·삭제·신고, 요청 횟수 제한, PostgreSQL 전환
- `nominatim.user-agent`를 서비스를 식별할 수 있는 값으로 변경
- OSM 공개 지도 타일과 검색 서버는 소규모용이라, 이용자가 늘면 다른 제공자로 교체

지금은 `server.address=127.0.0.1`이라 내 PC에서만 접속됩니다.
