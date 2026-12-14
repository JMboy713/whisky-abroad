"""일본어 매장 이름을 한국어 표기로 바꾼다. (pip install sudachipy sudachidict_core)

- 주류점, 상점, 역앞점처럼 뜻이 분명한 말은 번역하고, 고유명사는 읽는 법을 한글로 적는다.
- 표기는 외래어 표기법을 따르되, 체인점은 한국에서 흔히 쓰는 이름을 쓴다.
- 한자 이름은 읽는 법이 여러 가지라 틀릴 수 있다. 틀린 이름은 FIXES에 추가한다.
"""
import re
import unicodedata

from sudachipy import Dictionary, SplitMode

# 이름 전체가 일치할 때 그대로 쓰는 표기
FIXES = {
    "藤崎摠兵衛商店・長瀞蔵": "후지사키 소베에 상점 나가토로 양조장", "藤本酒造醸直売所": "후지모토 주조 직판장",
    "採進堂酒店": "사이신도 주류점", "SAKE FROMAGEIE 香醸": "SAKE FROMAGEIE 고조",
}

# 이름 안에서 찾아 바꾸는 말. 긴 것부터 적용한다.
WORDS = {
    # 체인점
    "カクヤス": "카쿠야스", "なんでも酒やカクヤス": "카쿠야스", "リカーマウンテン": "리커마운틴", "やまや": "야마야", "ヤマヤ": "야마야",
    "酒やビック": "사케야 빅", "酒ゃビック": "사케야 빅", "酒ビック": "사케 빅", "エノテカ": "에노테카", "オーリック": "오릭", "スーパータカぎ": "슈퍼 다카기", "ビックカメラ": "빅카메라", "ヨドバシカメラ": "요도바시카메라", "ドン・キホーテ": "돈키호테", "ドンキホーテ": "돈키호테",
    "MEGAドン・キホーテ": "메가 돈키호테", "メガドン・キホーテ": "메가 돈키호테", "コストコホールセール": "코스트코", "コストコ": "코스트코",
    "信濃屋": "시나노야", "ワイン館": "와인관", "ヨドバシ": "요도바시", "高島屋": "다카시마야", "伊勢丹": "이세탄", "三越": "미쓰코시", "大丸": "다이마루", "松坂屋": "마쓰자카야", "西武": "세이부", "東武": "도부", "そごう": "소고", "阪急": "한큐", "阪神": "한신", "コジマ": "고지마", "コジマ×ビックカメラ": "고지마×빅카메라", "田中屋": "다나카야", "イオンリカー": "이온 리커", "ビックリッキー": "빅리키", "スーパータカギ": "슈퍼 다카기",
    "ビックボス": "빅보스", "成城石井": "세이조이시이", "業務スーパー": "업무슈퍼", "久世福商店": "구제후쿠 상점",
    # 가게 종류
    "酒店": "주류점", "酒舗": "주류점", "酒屋": "주류점", "酒販店": "주류판매점", "酒販": "주류판매", "酒類販売": "주류판매", "酒類": "주류",
    "米酒店": "쌀·주류점", "酒米店": "주류·쌀집", "酒食品店": "주류·식품점", "洋酒店": "양주점", "洋酒": "양주", "和洋酒": "주류", "酒の": "사케노", "角打ち": "가쿠우치", "地酒": "지자케", "日本酒": "일본주", "焼酎": "소주", "銘酒": "명주",
    "酒造場": "주조장", "酒造店": "주조점", "酒造": "주조", "醸造所": "양조장", "醸造場": "양조장", "醸造": "양조", "酒蔵": "사카구라",
    "商店": "상점", "商会": "상회", "商事": "상사", "商社": "상사", "食料品店": "식료품점", "食料品": "식료품", "食品店": "식품점", "食品": "식품", "米穀店": "쌀집", "米店": "쌀집", "米穀": "미곡",
    "薬局": "약국", "薬店": "약국", "煙草店": "담배가게", "たばこ店": "담배가게", "たばこ": "담배", "タバコ": "담배", "文具店": "문구점", "燃料店": "연료점", "燃料": "연료", "乾物店": "건어물점",
    "直売所": "직판장", "直売店": "직판점", "販売所": "판매소", "販売店": "판매점", "販売": "판매", "売店": "매점", "売場": "매장", "市場": "시장", "倉庫": "창고", "問屋": "도매점", "免税店": "면세점", "専門店": "전문점", "百貨店": "백화점",
    "総本店": "총본점", "本店": "본점", "支店": "지점", "分店": "분점", "本館": "본관", "別館": "별관", "新館": "신관", "本社": "본사", "本舗": "본포", "本家": "본가", "営業所": "영업소",
    "株式会社": "", "有限会社": "", "合資会社": "", "合名会社": "", "合同会社": "", "(株)": "", "(有)": "", "(資)": "", "(名)": "",
    "駅前": "역앞", "東口": "동쪽출구", "西口": "서쪽출구", "南口": "남쪽출구", "北口": "북쪽출구", "中央": "중앙", "空港": "공항", "国際": "국제", "駅": "역", "お酒": "술",
    # 외래어
    "リカーショップ": "리커숍", "リーカーショップ": "리커숍", "リカーワールド": "리커월드", "リカワールド": "리커월드", "リカーランド": "리커랜드", "リカープラザ": "리커플라자", "リカーハウス": "리커하우스", "リカースペース": "리커스페이스",
    "リカーオフ": "리커오프", "リカーズ": "리커즈", "リカー": "리커", "リカオー": "리카오", "ワインショップ": "와인숍", "ワインセラー": "와인셀러", "ワインズ": "와인즈", "ワイン": "와인", "ウイスキー": "위스키", "ウィスキー": "위스키", "ビール": "맥주",
    "ディスカウントショップ": "할인점", "ディスカウント": "디스카운트", "コンビニエンスストア": "편의점", "コンビニエンス": "편의점", "コンビニ": "편의점", "ショップ": "숍", "ストアー": "스토어", "ストア": "스토어", "スーパーマーケット": "슈퍼마켓", "スーパー": "슈퍼",
    "マーケット": "마켓", "マート": "마트", "フーズ": "푸즈", "フード": "푸드", "ハウス": "하우스", "ワールド": "월드", "ランド": "랜드", "プラザ": "플라자", "センター": "센터", "セラー": "셀러", "ボトル": "보틀", "ドリーム": "드림", "ビッグ": "빅", "ビック": "빅",
    "マウンテン": "마운틴", "トップ": "톱", "ベリーマッチ": "베리머치", "ベスト": "베스트", "フレンドリー": "프렌들리", "フロンティア": "프런티어", "フレッシュ": "프레시", "マルシェ": "마르셰", "ギフト": "기프트", "サロン": "살롱", "テラス": "테라스", "ポート": "포트",
    "インター": "인터", "アルファ": "알파", "スター": "스타", "デイ": "데이", "ケントボーイズ": "켄트보이즈", "ケント": "켄트", "ロッキー": "로키", "ゴリラ": "고릴라", "ガリバー": "걸리버", "スタジアム": "스타디움", "スペイン": "스페인", "カタルーニャ": "카탈루냐",
    "トリコロール": "트리콜로르", "オリエンタル": "오리엔탈", "コートドール": "코트도르", "アンクル": "엉클", "グランマルシェ": "그랑마르셰", "グラン": "그랑", "モール": "몰", "タウン": "타운", "シティ": "시티", "パーク": "파크", "ガーデン": "가든", "ビル": "빌딩", "タワー": "타워",
    "エスポア": "에스푸아", "カメラ": "카메라", "サンリカー": "선리커", "サラダ": "샐러드", "プチ": "프티", "チャオ": "차오", "カフェ": "카페", "バー": "바", "レストラン": "레스토랑", "ファミリー": "패밀리", "ニュー": "뉴", "セブン": "세븐", "ホーム": "홈", "キッチン": "키친",
    "アンド": "앤드", "クラブ": "클럽", "グループ": "그룹", "ブルワリー": "브루어리", "ブリュワリー": "브루어리", "ワイナリー": "와이너리", "ライフ": "라이프", "ライス": "라이스", "トーキョー": "도쿄", "スナック": "스낵", "デューティーフリー": "듀티프리", "ステーション": "스테이션",
    "マルチメディア": "멀티미디어", "Costco": "코스트코", "COSTCO": "코스트코", "Don Quijote": "돈키호테", "BicCamera": "빅카메라", "Bic Camera": "빅카메라", "Yodobashi Camera": "요도바시카메라", "Seijo Ishii": "세이조이시이", "ドン.キホーテ": "돈키호테",
    "ランドマーク": "랜드마크", "ニュータウン": "뉴타운", "アイランド": "아일랜드", "ターミナル": "터미널", "国際通り": "국제거리", "メンズ": "멘즈", "レディス": "레이디스", "南館": "남관", "北館": "북관", "東館": "동관", "西館": "서관", "ジェイアール": "JR", "ザ": "더",
}

# 장음과 헷갈리는 이름의 예외
READINGS = {"イノウエ": "이노우에", "マツウラ": "마쓰우라", "カツウラ": "가쓰우라", "オオウチ": "오우치", "オオウラ": "오우라", "コウチ": "고치",
            "ツウラ": "쓰우라", "コウラ": "고라", "ノウエ": "노우에", "モノウ": "모노우"}

BASE = {}
for kana, first, later in [
    ("アイウエオ", "아이우에오", None), ("カキクケコ", "가기구게고", "카키쿠케코"), ("サシスセソ", "사시스세소", None), ("タチツテト", "다지쓰데도", "타치쓰테토"),
    ("ナニヌネノ", "나니누네노", None), ("ハヒフヘホ", "하히후헤호", None), ("マミムメモ", "마미무메모", None), ("ヤユヨ", "야유요", None), ("ラリルレロ", "라리루레로", None), ("ワヲ", "와오", None),
    ("ガギグゲゴ", "가기구게고", None), ("ザジズゼゾ", "자지즈제조", None), ("ダヂヅデド", "다지즈데도", None), ("バビブベボ", "바비부베보", None), ("パピプペポ", "파피푸페포", None), ("ヴヰヱヮヵヶ", "부이에와카카", None),
]:
    for i, k in enumerate(kana):
        BASE[k] = (first[i], (later or first)[i])
for row, first, later in [("キ", "갸규교", "캬큐쿄"), ("シ", "샤슈쇼", None), ("チ", "자주조", "차추초"), ("ニ", "냐뉴뇨", None), ("ヒ", "햐휴효", None), ("ミ", "먀뮤묘", None),
                          ("リ", "랴류료", None), ("ギ", "갸규교", None), ("ジ", "자주조", None), ("ヂ", "자주조", None), ("ビ", "뱌뷰뵤", None), ("ピ", "퍄퓨표", None)]:
    for i, small in enumerate("ャュョ"):
        BASE[row + small] = (first[i], (later or first)[i])
for kana, hangul in {"ティ": "티", "ディ": "디", "トゥ": "투", "ドゥ": "두", "デュ": "듀", "テュ": "튜", "ファ": "파", "フィ": "피", "フェ": "페", "フォ": "포", "ウィ": "위", "ウェ": "웨", "ウォ": "워",
                     "ヴァ": "바", "ヴィ": "비", "ヴェ": "베", "ヴォ": "보", "シェ": "셰", "ジェ": "제", "チェ": "체", "ツァ": "차", "クァ": "콰", "クォ": "쿼", "イェ": "예"}.items():
    BASE[kana] = (hangul, hangul)
VOWEL_O = set("オコソトノホモヨロヲゴゾドボポョォ")
VOWEL_U = set("ウクスツヌフムユルグズヅブプュゥ")
JAPANESE = r"ぁ-ゖァ-ヺー一-龥々〆ヶ㐀-䶿豈-﫿"
KANJI = "一-龥々"
# 다른 말의 일부로 잘못 걸리기 쉬운 말은 앞뒤를 확인한다 (東洋酒店, 久米酒店, 菊地酒店, 山本店 등)
NOT_IN_KATAKANA = r"(?<![ァ-ヺー]){}(?![ァ-ヺー])"
LIMITS = {
    "洋酒": f"(?<![{KANJI}])洋酒", "洋酒店": f"(?<![{KANJI}])洋酒店", "米酒店": f"(?<![{KANJI}])米酒店",
    "地酒": f"(?<![{KANJI}])地酒(?!店|造)", "本店": "(?<![山岡橋松坂杉])本店", "やまや": "(?<![ぁ-なに-ん])やまや(?![ぁ-ん])", "大丸": f"(?<![{KANJI}])大丸(?![酒商屋本])",
    "西武": f"(?<![{KANJI}])西武(?!酒)", "そごう": "(?<![ぁ-ん])そごう(?![ぁ-ん])", "コジマ": NOT_IN_KATAKANA.format("コジマ"), "ヤマヤ": NOT_IN_KATAKANA.format("ヤマヤ"),
} | {w: NOT_IN_KATAKANA.format(w) for w in ("ザ", "バー", "デイ", "ビル", "スター", "ポート", "インター", "タワー", "モール", "プチ", "グラン", "ホーム", "ライス", "ライフ", "ニュー", "ケント", "トップ", "アンド")}
WORD_PATTERN = re.compile("|".join(LIMITS.get(w, re.escape(w)) for w in sorted(WORDS, key=len, reverse=True)))
# 사전에 없는 이체자를 일반 한자로 바꾼다
VARIANTS = str.maketrans("髙﨑德濵𠮷嶌", "高崎徳浜吉島")
tokenizer = Dictionary().create()


def to_katakana(text):
    return "".join(chr(ord(c) + 0x60) if "ぁ" <= c <= "ゖ" else c for c in text)


def add_final(text, final):
    """마지막 글자에 받침(ㄴ=4, ㅅ=19)을 붙인다."""
    if text and "가" <= text[-1] <= "힣" and (ord(text[-1]) - 0xAC00) % 28 == 0:
        return text[:-1] + chr(ord(text[-1]) + final)
    return text + ("은" if final == 4 else "")


def kana_to_hangul(kana, first=True):
    for reading, hangul in READINGS.items():
        if kana.startswith(reading):
            rest = kana[len(reading):]
            return hangul + (kana_to_hangul(rest, False) if rest else "")
    out, i, previous = "", 0, ""
    while i < len(kana):
        c = kana[i]
        long_vowel = (c == "ウ" and (previous in VOWEL_O or previous in VOWEL_U)) or (c == "オ" and previous in VOWEL_O)
        if c == "ー" or (long_vowel and out):
            i += 1
            previous = ""
            continue
        if c in "ンッ":
            out = add_final(out, 4 if c == "ン" else 19)
            previous = ""
            i += 1
            continue
        size = 2 if i + 1 < len(kana) and kana[i:i + 2] in BASE else 1
        pair = BASE.get(kana[i:i + size])
        if pair:
            out += pair[0 if first and not out else 1]
        previous = kana[i + size - 1]
        i += size
    return out


def read(text, first=True):
    """한자와 가나로 된 고유명사를 한글로 적는다."""
    out = ""
    for token in tokenizer.tokenize(text, SplitMode.C):
        surface, reading = token.surface(), token.reading_form()
        kana = to_katakana(surface)
        if re.fullmatch(r"[ァ-ヺー]+", kana):
            reading = kana
        elif surface == "屋":
            reading = "ヤ"
        elif not re.fullmatch(r"[ァ-ヺー]+", reading or ""):
            return None
        out += kana_to_hangul(reading, first and not out)
    return out


def to_korean(name, hiragana=""):
    name = " ".join(unicodedata.normalize("NFKC", name).translate(VARIANTS).split())
    if name in FIXES:
        return FIXES[name]
    if not re.search(f"[{JAPANESE}]", name) and not WORD_PATTERN.search(name):
        return name
    # OSM에 읽는 법이 있으면 사전보다 우선한다
    hiragana = to_katakana("".join(unicodedata.normalize("NFKC", hiragana).split()))
    known = {}
    if re.fullmatch(r"[ァ-ヺー]+", hiragana):
        match = re.fullmatch(f"([{JAPANESE}]+?)(酒店|酒舗|商店|本店|酒造)?", name)
        if match:
            endings = {"酒店": "サケテン|シュテン|サカテン", "酒舗": "シュホ", "商店": "ショウテン", "本店": "ホンテン", "酒造": "シュゾウ"}
            stem = re.fullmatch(f"(.+?)(?:{endings[match[2]]})", hiragana) if match[2] else re.fullmatch("(.+)", hiragana)
            if stem and not WORD_PATTERN.search(match[1]):
                known[match[1]] = kana_to_hangul(stem[1])

    parts, position = [], 0
    pieces = []
    for match in WORD_PATTERN.finditer(name):
        pieces += [(name[position:match.start()], False), (match.group(), True)]
        position = match.end()
    pieces.append((name[position:], False))
    for text, is_word in pieces:
        if is_word:
            parts.append(f" {WORDS[text]} ")
            continue
        for chunk in re.findall(f"[{JAPANESE}]+|[^{JAPANESE}]+", text):
            if not re.search(f"[{JAPANESE}]", chunk):
                parts.append(chunk)
            elif chunk in known:
                parts.append(known[chunk])
            elif chunk == "店":
                parts.append("\0점")
            elif len(chunk) > 1 and chunk.endswith("店"):
                stem = read(chunk[:-1])
                if stem is None:
                    return None
                parts.append(f" {stem}점 ")
            else:
                korean = read(chunk)
                if korean is None:
                    return None
                parts.append(korean)
    result = re.sub(r"\s*\0", "", "".join(parts))
    result = re.sub(r"\s+([)\]}」』,.!])", r"\1", re.sub(r"([(\[{「『])\s+", r"\1", result))
    result = " ".join(result.split()).strip(" ・")
    return result or None
