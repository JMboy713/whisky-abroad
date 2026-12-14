const panel = document.querySelector('#panel');
const message = document.querySelector('#message');
const mapElement = document.querySelector('#map');
let stores = [];
let onMapMove = null; // 홈 화면일 때만 지도 이동에 맞춰 목록을 갱신한다
let backToList = () => showHome(); // 매장 화면에서 돌아갈 목록
let onMapPick = null; // 매장 추가 화면일 때만 지도 클릭으로 위치를 고른다

const map = L.map(mapElement, { renderer: L.canvas({ tolerance: 6 }) }).setView([35.6895, 139.7], 13);
L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
  maxZoom: 19,
  attribution: '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors',
}).addTo(map);
const markers = L.layerGroup().addTo(map);
const picked = L.layerGroup().addTo(map); // 선택한 매장이나 새로 찍은 위치
map.on('moveend', () => onMapMove?.());
map.on('click', (event) => onMapPick?.(event.latlng.wrap()));
let me = { nickname: null, providers: [] }; // nickname이 null이면 로그인하지 않은 상태
let view = 0; // 늦게 도착한 응답이 새 화면을 덮어쓰지 않도록 화면마다 번호를 매긴다

// 사용자 입력은 항상 텍스트 노드로만 넣는다 (XSS 방지)
function el(tag, props = {}, ...children) {
  const node = Object.assign(document.createElement(tag), props);
  node.append(...children);
  return node;
}

async function api(path, body, method = body ? 'POST' : 'GET') {
  const headers = {};
  if (body) headers['Content-Type'] = 'application/json';
  if (method !== 'GET') {
    const token = document.cookie.match(/(?:^|; )XSRF-TOKEN=([^;]+)/);
    if (token) headers['X-XSRF-TOKEN'] = decodeURIComponent(token[1]);
  }
  const response = await fetch(`/api${path}`, { method, headers, body: body && JSON.stringify(body) });
  const data = await response.json().catch(() => ({}));
  if (response.status === 401) {
    await loadMe();
    throw new Error('로그인이 풀렸습니다. 오른쪽 위에서 다시 로그인해 주세요.');
  }
  if (!response.ok) throw new Error(data.message || '요청을 처리하지 못했습니다.');
  return data;
}

async function loadMe() {
  me = await api('/me');
  const account = document.querySelector('#account');
  account.textContent = me.nickname ?? '로그인';
  account.hidden = false;
}

const PROVIDERS = { kakao: '카카오로 로그인', naver: '네이버로 로그인' };

// storeId가 있으면 로그인한 뒤 그 매장으로 돌아온다
function showLogin(storeId) {
  view++;
  const remember = () => {
    if (storeId) sessionStorage.setItem('returnStore', storeId);
    else sessionStorage.removeItem('returnStore');
  };
  show(
    el('h2', {}, '로그인'),
    el('p', { className: 'muted' }, '가격을 올리거나 매장을 추가하려면 로그인이 필요합니다. 이메일과 실명은 저장하지 않습니다.'),
    ...me.providers.map((name) => el('a', { className: `login ${name}`, href: `/oauth2/authorization/${name}`, onclick: remember }, PROVIDERS[name])),
    ...(me.providers.length ? [] : [el('p', {}, '아직 로그인 키가 설정되지 않았습니다. README의 로그인 설정을 확인해 주세요.')]),
    el('button', { type: 'button', className: 'plain', onclick: () => (storeId ? openStore(storeId) : showHome()) }, '돌아가기'));
}

function showAccount() {
  view++;
  const nickname = el('input', { required: true, minLength: 2, maxLength: 20, value: me.nickname });
  const button = el('button', {}, '저장');
  const form = el('form', { className: 'stack' }, el('label', {}, '닉네임 (글에 표시됩니다)', nickname), button);
  form.onsubmit = (event) => {
    event.preventDefault();
    run(async () => {
      await api('/me', { nickname: nickname.value }, 'PUT');
      await loadMe();
      showMessage('닉네임을 바꿨습니다.');
    }, button);
  };
  const logout = el('button', {
    type: 'button', className: 'plain',
    onclick: () => run(async () => {
      await api('/logout', undefined, 'POST');
      await loadMe();
      showHome();
    }, logout),
  }, '로그아웃');
  show(el('h2', {}, '내 정보'), el('br'), form, el('br'), logout);
}

function showMessage(text = '') {
  message.textContent = text;
  message.hidden = !text;
}

async function run(task, button) {
  showMessage();
  if (button) button.disabled = true;
  try {
    await task();
  } catch (error) {
    showMessage(error.message);
  } finally {
    if (button) button.disabled = false;
  }
}

function show(...nodes) {
  onMapMove = null;
  onMapPick = null;
  picked.clearLayers();
  mapElement.classList.remove('picking');
  panel.replaceChildren(...nodes);
  panel.parentElement.scrollTop = 0;
}

const today = () => new Date().toLocaleDateString('sv-SE');
const yen = (item) => `¥${item.priceJpy.toLocaleString('ko-KR')}`;
const TAX_LABELS = { TAX_INCLUDED: '세금 포함', TAX_EXCLUDED: '세금 별도', DUTY_FREE: '공항 면세점' };
const spec = (item) => `${item.volumeMl}ml · ${TAX_LABELS[item.taxType]}`;

function priceLine(item, extra = '') {
  return el('div', { className: 'line' },
    el('div', {}, item.whiskyName, el('div', { className: 'muted' }, spec(item) + extra)),
    el('div', { className: 'price' }, yen(item)));
}

const normalize = (text) => text.replace(/\s+/g, '').toLowerCase();

const regionOf = (store) => [store.prefecture, store.city].filter(Boolean).join(' ') || '지역 미분류';

function storeRow(store) {
  return el('button', { type: 'button', className: 'row', onclick: () => openStore(store.id) },
    ...(store.hasPrices ? [el('span', { className: 'badge' }, '가격 있음')] : []), store.name,
    el('div', { className: 'muted' }, regionOf(store)));
}

// 가격이 공유된 매장을 먼저 보여준다
function storeRows(found, limit = Infinity) {
  const sorted = [...found].sort((a, b) => b.hasPrices - a.hasPrices || a.name.localeCompare(b.name, 'ko'));
  const rows = sorted.slice(0, limit).map(storeRow);
  if (sorted.length > limit) rows.push(el('p', { className: 'muted' }, `외 ${sorted.length - limit}곳`));
  return rows;
}

function groupBy(list, key) {
  const groups = new Map();
  for (const item of list) {
    const value = key(item);
    if (!groups.has(value)) groups.set(value, []);
    groups.get(value).push(item);
  }
  return groups;
}

// 펼쳐 둔 지역은 매장을 보고 돌아와도 그대로 유지한다
const openSections = new Set();

function section(key, title, count, fill, onOpen) {
  const body = el('div');
  const node = el('details', {}, el('summary', {}, title, el('span', { className: 'count' }, `${count}곳`)), body);
  // 매장이 수천 곳이라 펼칠 때만 내용을 만든다
  const open = () => { if (!body.hasChildNodes()) body.append(...fill()); };
  if (openSections.has(key)) {
    open();
    node.open = true;
  }
  node.firstChild.addEventListener('click', () => {
    if (node.open) {
      openSections.delete(key);
    } else {
      openSections.add(key);
      open();
      onOpen?.();
    }
  });
  return node;
}

function regionSections() {
  const prefectures = [...groupBy(stores, (store) => store.prefectureCode ?? 99)].sort(([a], [b]) => a - b);
  return prefectures.map(([code, inPrefecture]) =>
    section(`${code}`, inPrefecture[0].prefecture || '지역 미분류', inPrefecture.length, () =>
      [...groupBy(inPrefecture, (store) => store.city || '기타')]
        .sort(([a], [b]) => a.localeCompare(b, 'ko'))
        .map(([city, inCity]) => section(`${code}/${city}`, city, inCity.length, () => storeRows(inCity),
          () => map.fitBounds(L.latLngBounds(inCity.map((store) => [store.lat, store.lng])), { maxZoom: 15, padding: [40, 40] })))));
}

function showHome() {
  view++;
  backToList = showHome;
  const visible = el('div');
  const updateVisible = () => {
    const bounds = map.getBounds();
    const inView = stores.filter((store) => bounds.contains([store.lat, store.lng]));
    visible.replaceChildren(section('view', '지금 지도 화면', inView.length, () => storeRows(inView, 50)));
  };
  show(
    el('button', { type: 'button', className: 'plain', onclick: showAddStore }, '지도에 없는 매장 추가'),
    el('h3', {}, '지도에서 보기'), visible,
    el('h3', {}, '지역별 매장'), ...regionSections());
  onMapMove = updateVisible;
  updateVisible();
}

async function searchStores(q) {
  const current = ++view;
  backToList = () => run(() => searchStores(q));
  // "도쿄 야마야"처럼 지역과 이름을 함께 써도 찾는다
  const words = q.split(/\s+/).map(normalize);
  const found = stores.filter((store) => {
    const text = normalize(`${regionOf(store)} ${store.name} ${store.localName || ''}`);
    return words.every((word) => text.includes(word));
  });
  const areas = el('div', {}, el('p', { className: 'muted' }, '찾는 중…'));
  show(el('h2', {}, `'${q}' 매장 ${found.length}곳`), ...storeRows(found, 50), el('h3', {}, '지역으로 이동'), areas);
  try {
    const places = await api(`/places?q=${encodeURIComponent(q)}`);
    if (current !== view) return;
    areas.replaceChildren(
      ...places.map((place) => el('button', {
        type: 'button', className: 'row',
        onclick: () => { openSections.add('view'); showHome(); map.setView([place.lat, place.lng], 15); },
      }, place.name || place.address, el('div', { className: 'muted' }, place.address))),
      ...(places.length ? [] : [el('p', { className: 'muted' }, '일본에서 찾은 지역이 없습니다.')]));
  } catch (error) {
    areas.replaceChildren(el('p', { className: 'muted' }, error.message));
  }
}

function selectOnMap(store) {
  L.circleMarker([store.lat, store.lng], {
    radius: 14, weight: 4, color: '#111', fillColor: '#ffc400', fillOpacity: 1, interactive: false,
  }).addTo(picked);
}

function showAddStore() {
  if (!me.nickname) return showLogin();
  view++;
  let position;
  const name = el('input', { required: true, maxLength: 100, placeholder: '예: 신주쿠 OO리쿼' });
  const button = el('button', { disabled: true }, '등록');
  const status = el('p', { className: 'muted' }, '지도를 확대한 뒤 매장이 있는 자리를 누르세요.');
  const form = el('form', { className: 'stack' }, el('label', {}, '매장 이름', name), button);
  form.onsubmit = (event) => {
    event.preventDefault();
    run(async () => {
      const store = await api('/stores', { name: name.value, lat: position.lat, lng: position.lng });
      await loadStores();
      await renderStore(store.id);
    }, button);
  };
  show(el('h2', {}, '매장 추가'), status, form);
  mapElement.classList.add('picking');
  onMapPick = (latlng) => {
    position = latlng;
    picked.clearLayers();
    L.circleMarker(latlng, { radius: 11, weight: 4, color: '#111', fillColor: '#fff', fillOpacity: 1, interactive: false }).addTo(picked);
    status.textContent = '위치를 골랐습니다. 다시 누르면 옮길 수 있습니다.';
    button.disabled = false;
  };
}

const openStore = (id) => run(() => renderStore(id));

async function renderStore(id) {
  const current = ++view;
  const { store, latestPrices, posts } = await api(`/stores/${id}`);
  if (current !== view) return;
  const link = el('a', {
    href: `https://www.google.com/maps/search/${encodeURIComponent(store.localName || store.name)}/@${store.lat},${store.lng},17z`,
    target: '_blank', rel: 'noopener',
  }, 'Google 지도에서 찾아보기');
  show(
    el('p', {}, el('button', { type: 'button', className: 'plain', onclick: () => backToList() }, '← 목록으로')),
    el('h2', {}, store.name),
    el('div', { className: 'muted' }, regionOf(store)),
    ...(store.localName && store.localName !== store.name ? [el('div', { className: 'muted' }, `현지 이름: ${store.localName}`)] : []),
    link,
    ...(store.mixedRetail ? [el('p', { className: 'muted' }, '주류 전문점이 아닙니다. 주류를 파는지는 지점마다 다를 수 있습니다.')] : []),
    el('p', {}, el('button', { type: 'button', onclick: () => showPostForm(store) }, '가격 공유하기')),
    el('h3', {}, '최근 확인된 가격'),
    ...(latestPrices.length
      ? latestPrices.map((price) => priceLine(price.item, ` · ${price.visitedOn}`))
      : [el('p', { className: 'muted' }, '아직 공유된 가격이 없습니다.')]),
    el('h3', {}, `공유 글 ${posts.length}개`),
    ...posts.map((post) => el('article', { className: 'post' },
      el('div', { className: 'muted' }, `${post.nickname} · ${post.visitedOn} 방문`),
      ...post.items.map((item) => priceLine(item)),
      ...(post.memo ? [el('p', {}, post.memo)] : []),
      ...(post.mine ? [postActions(store, post)] : []))));
  selectOnMap(store);
  map.setView([store.lat, store.lng], Math.max(map.getZoom(), 16));
}

function postActions(store, post) {
  const remove = el('button', {
    type: 'button', className: 'plain',
    onclick: () => {
      if (!confirm('이 글을 지울까요? 되돌릴 수 없습니다.')) return;
      run(async () => {
        await api(`/posts/${post.id}`, undefined, 'DELETE');
        await loadStores();
        await renderStore(store.id);
      }, remove);
    },
  }, '삭제');
  return el('div', { className: 'actions' },
    el('button', { type: 'button', className: 'plain', onclick: () => showPostForm(store, post) }, '수정'), remove);
}

function itemFields(item = { whiskyName: '', priceJpy: '', volumeMl: 700, taxType: 'TAX_INCLUDED' }) {
  const field = (text, input, className = '') => el('label', { className }, text, input);
  const option = (value, text) => el('option', { value }, text);
  const fieldset = el('fieldset', {},
    field('위스키', el('input', { name: 'whiskyName', value: item.whiskyName, required: true, maxLength: 100, placeholder: '예: 야마자키 12년' }), 'wide'),
    field('가격(엔)', el('input', { name: 'priceJpy', type: 'number', min: 1, max: 100000000, value: item.priceJpy, required: true })),
    field('용량(ml)', el('input', { name: 'volumeMl', type: 'number', min: 1, max: 10000, value: item.volumeMl, required: true })),
    field('구분', el('select', { name: 'taxType' }, ...Object.entries(TAX_LABELS).map(([value, text]) => option(value, text)))));
  fieldset.querySelector('select').value = item.taxType;
  fieldset.append(el('button', {
    type: 'button', className: 'plain wide',
    onclick: () => { if (fieldset.parentElement.children.length > 1) fieldset.remove(); },
  }, '이 위스키 빼기'));
  return fieldset;
}

// post가 있으면 그 글을 고친다
function showPostForm(store, post) {
  if (!me.nickname) return showLogin(store.id);
  view++;
  const visitedOn = el('input', { type: 'date', required: true, max: today(), value: post?.visitedOn ?? today() });
  const memo = el('textarea', { rows: 3, maxLength: 1000, placeholder: '재고, 구매 제한, 할인 조건 등', value: post?.memo ?? '' });
  const items = el('div', { className: 'stack' }, ...(post ? post.items.map((item) => itemFields(item)) : [itemFields()]));
  const button = el('button', {}, post ? '저장' : '올리기');
  const form = el('form', { className: 'stack' },
    el('label', {}, '방문일', visitedOn), items,
    el('button', {
      type: 'button', className: 'plain',
      onclick: () => { if (items.children.length < 50) items.append(itemFields()); },
    }, '위스키 추가'),
    el('label', {}, '메모', memo), button);
  form.onsubmit = (event) => {
    event.preventDefault();
    run(async () => {
      await api(post ? `/posts/${post.id}` : `/stores/${store.id}/posts`, {
        visitedOn: visitedOn.value, memo: memo.value,
        items: [...items.children].map((row) => {
          const value = (name) => row.querySelector(`[name=${name}]`).value;
          return {
            whiskyName: value('whiskyName'), priceJpy: Number(value('priceJpy')),
            volumeMl: Number(value('volumeMl')), taxType: value('taxType'),
          };
        }),
      }, post ? 'PUT' : 'POST');
      await loadStores();
      await renderStore(store.id);
    }, button);
  };
  show(el('p', {}, el('button', { type: 'button', className: 'plain', onclick: () => openStore(store.id) }, '← 매장으로')),
    el('h2', {}, `${store.name} ${post ? '글 수정' : '가격 공유'}`), el('br'), form);
  selectOnMap(store);
}

async function searchPrices(q) {
  const current = ++view;
  backToList = () => run(() => searchPrices(q));
  const prices = await api(`/prices?q=${encodeURIComponent(q)}`);
  if (current !== view) return;
  show(el('h2', {}, `'${q}' 가격`),
    el('p', { className: 'muted' }, '매장별 최근 가격을 싼 순서로 보여줍니다. 용량과 세금 구분을 함께 확인하세요. 세금 별도 가격은 실제로 낼 때 세금이 더해집니다.'),
    ...prices.map((price) => el('button', {
      type: 'button', className: 'row', onclick: () => openStore(price.store.id),
    }, price.store.name, el('div', { className: 'muted' }, regionOf(price.store)), priceLine(price.item, ` · ${price.visitedOn}`))),
    ...(prices.length ? [] : [el('p', {}, '공유된 가격이 없습니다.')]));
}

async function loadStores() {
  stores = await api('/stores');
  drawMarkers();
}

function drawMarkers() {
  markers.clearLayers();
  // 가격이 있는 매장을 나중에 그려 위에 보이게 한다
  for (const store of [...stores].sort((a, b) => a.hasPrices - b.hasPrices)) {
    L.circleMarker([store.lat, store.lng], {
      radius: store.hasPrices ? 11 : 7, weight: 2, color: '#fff', fillOpacity: 1,
      fillColor: store.hasPrices ? '#d6006c' : '#4c1d95', bubblingMouseEvents: false,
    }).bindTooltip(el('span', {}, store.name)).on('click', () => openStore(store.id)).addTo(markers);
  }
}

document.querySelector('#home').onclick = () => run(async () => { await loadStores(); showHome(); });
document.querySelector('#account').onclick = () => (me.nickname ? showAccount() : showLogin());
const search = document.querySelector('#search');
const PLACEHOLDERS = { store: '예: 도쿄 야마야', whisky: '예: 야마자키 12년' };
const updatePlaceholder = () => { search.q.placeholder = PLACEHOLDERS[search.type.value]; };
search.type.onchange = updatePlaceholder;
updatePlaceholder();
search.onsubmit = (event) => {
  event.preventDefault();
  const q = search.q.value.trim();
  if (q) run(() => (search.type.value === 'store' ? searchStores(q) : searchPrices(q)));
};

run(async () => {
  await Promise.all([loadStores(), loadMe()]);
  showHome();
  const returnStore = sessionStorage.getItem('returnStore');
  sessionStorage.removeItem('returnStore');
  if (new URLSearchParams(location.search).has('loginError')) {
    history.replaceState(null, '', '/');
    throw new Error('로그인하지 못했습니다. 다시 시도해 주세요.');
  }
  if (returnStore && me.nickname) await renderStore(returnStore);
});
