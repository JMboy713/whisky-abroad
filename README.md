# whisky-abroad
해외 리쿼샵 위스키 가격 공유하기 (현재 일본 한정)

- 지도에서 리쿼샵을 눌러 가격 글을 보고 올립니다. 지도에 없는 매장은 위치를 찍어 추가합니다.
- 위스키 이름으로 검색하면 매장별 최근 가격을 싼 순서로 보여줍니다.

## 실행
JDK 17로 `./gradlew bootRun` (Windows: `.\gradlew.bat bootRun`) 실행 후 http://localhost:8080 접속.
API 키나 결제 등록은 필요 없습니다. 테스트는 `./gradlew test`.

## 데이터
- 네이버 카페 글은 자동 수집하지 않습니다. 가격은 사용자가 직접 올린 것만 저장합니다.
- 지도와 초기 매장 목록(`src/main/resources/osm-liquor-shops.tsv`)은
  © [OpenStreetMap](https://www.openstreetmap.org/copyright) contributors, ODbL 1.0입니다.
  출처 표시는 지우면 안 되고, 이 매장 목록을 고쳐서 배포하면 같은 라이선스로 공개해야 합니다.
- 매장 목록은 DB가 비어 있을 때만 들어갑니다. 파일은 `tools/extract_osm_shops.py`로 다시 만들 수 있습니다.

## 공개 전에 필요한 것
- 로그인, 글과 매장의 수정·삭제·신고, 요청 횟수 제한, PostgreSQL 전환
- `nominatim.user-agent`를 서비스를 식별할 수 있는 값으로 변경
- OSM 공개 지도 타일과 검색 서버는 소규모용이라, 이용자가 늘면 다른 제공자로 교체

지금은 `server.address=127.0.0.1`이라 내 PC에서만 접속됩니다.
