const panel = document.querySelector('#panel');
const message = document.querySelector('#message');
const mapElement = document.querySelector('#map');
let stores = [];
let onMapMove = null; // 홈 화면일 때만 지도 이동에 맞춰 목록을 갱신한다
let onMapPick = null; // 매장 추가 화면일 때만 지도 클릭으로 위치를 고른다

const map = L.map(mapElement, { renderer: L.canvas({ tolerance: 6 }) }).setView([35.6895, 139.7], 13);
L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
  maxZoom: 19,
  attribution: '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors',
}).addTo(map);
const markers = L.layerGroup().addTo(map);
const picked = L.layerGroup().addTo(map);
map.on('moveend', () => onMapMove?.());
map.on('click', (event) => onMapPick?.(event.latlng.wrap()));
let view = 0; // 늦게 도착한 응답이 새 화면을 덮어쓰지 않도록 화면마다 번호를 매긴다

// 사용자 입력은 항상 텍스트 노드로만 넣는다 (XSS 방지)
function el(tag, props = {}, ...children) {
  const node = Object.assign(document.createElement(tag), props);
  node.append(...children);
  return node;
}

async function api(path, body) {
  const response = await fetch(`/api${path}`, body && {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body),
  });
  const data = await response.json().catch(() => ({}));
  if (!response.ok) throw new Error(data.message || '요청을 처리하지 못했습니다.');
  return data;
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
}

const today = () => new Date().toLocaleDateString('sv-SE');
const yen = (item) => `¥${item.priceJpy.toLocaleString('ko-KR')}`;
const spec = (item) => `${item.volumeMl}ml · ${item.taxType === 'TAX_FREE' ? '면세가' : '세금 포함'}`;

function priceLine(item, extra = '') {
  return el('div', { className: 'line' },
    el('div', {}, item.whiskyName, el('div', { className: 'muted' }, spec(item) + extra)),
    el('div', { className: 'price' }, yen(item)));
}

const normalize = (text) => text.replace(/\s+/g, '').toLowerCase();

function storeRow(store) {
  return el('button', { type: 'button', className: 'row', onclick: () => openStore(store.id) },
    ...(store.hasPrices ? [el('span', { className: 'badge' }, '가격 있음')] : []), store.name);
}

// 가격이 공유된 매장을 먼저 보여준다
function storeRows(found, limit) {
  const sorted = [...found].sort((a, b) => b.hasPrices - a.hasPrices);
  const rows = sorted.slice(0, limit).map(storeRow);
  if (sorted.length > limit) rows.push(el('p', { className: 'muted' }, `외 ${sorted.length - limit}곳. 지도를 확대하거나 이름으로 찾아보세요.`));
  return rows;
}

function showHome() {
  view++;
  const query = el('input', { required: true, maxLength: 100, ariaLabel: '지역이나 매장 이름', placeholder: '예: 신주쿠, 오사카' });
  const button = el('button', {}, '이동');
  const form = el('form', { className: 'inline' }, query, button);
  const results = el('div');
  const updateList = () => {
    const bounds = map.getBounds();
    const visible = stores.filter((store) => bounds.contains([store.lat, store.lng]));
    results.replaceChildren(el('h3', {}, `지도 화면 안 매장 ${visible.length}곳`), ...storeRows(visible, 50));
  };
  form.onsubmit = (event) => {
    event.preventDefault();
    run(async () => {
      const q = normalize(query.value);
      const found = stores.filter((store) => normalize(store.name).includes(q));
      onMapMove = null;
      results.replaceChildren(el('h3', {}, `매장 ${found.length}곳`), ...storeRows(found, 20));
      const places = await api(`/places?q=${encodeURIComponent(query.value)}`);
      results.append(el('h3', {}, '지역으로 이동'),
        ...places.map((place) => el('button', {
          type: 'button', className: 'row',
          onclick: () => { showHome(); map.setView([place.lat, place.lng], 15); },
        }, place.name || place.address, el('div', { className: 'muted' }, place.address))),
        ...(places.length ? [] : [el('p', { className: 'muted' }, '일본에서 찾은 지역이 없습니다. 일본어로도 검색해 보세요.')]));
    }, button);
  };
  show(form, el('p', {}, el('button', { type: 'button', className: 'plain', onclick: showAddStore }, '지도에 없는 매장 추가')), results);
  onMapMove = updateList;
  updateList();
}

function showAddStore() {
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
    L.circleMarker(latlng, { radius: 10, color: '#1d5fa8', interactive: false }).addTo(picked);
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
    href: `https://www.google.com/maps/search/${encodeURIComponent(store.name)}/@${store.lat},${store.lng},17z`,
    target: '_blank', rel: 'noopener',
  }, 'Google 지도에서 찾아보기');
  show(
    el('h2', {}, store.name), link,
    el('p', {}, el('button', { type: 'button', onclick: () => showPostForm(store) }, '가격 공유하기')),
    el('h3', {}, '최근 확인된 가격'),
    ...(latestPrices.length
      ? latestPrices.map((price) => priceLine(price.item, ` · ${price.visitedOn}`))
      : [el('p', { className: 'muted' }, '아직 공유된 가격이 없습니다.')]),
    el('h3', {}, `공유 글 ${posts.length}개`),
    ...posts.map((post) => el('article', { className: 'post' },
      el('div', { className: 'muted' }, `${post.nickname} · ${post.visitedOn} 방문`),
      ...post.items.map((item) => priceLine(item)),
      ...(post.memo ? [el('p', {}, post.memo)] : []))));
  map.setView([store.lat, store.lng], Math.max(map.getZoom(), 16));
}

function itemFields() {
  const field = (text, input, className = '') => el('label', { className }, text, input);
  const option = (value, text) => el('option', { value }, text);
  const fieldset = el('fieldset', {},
    field('위스키', el('input', { name: 'whiskyName', required: true, maxLength: 100, placeholder: '예: 야마자키 12년' }), 'wide'),
    field('가격(엔)', el('input', { name: 'priceJpy', type: 'number', min: 1, max: 100000000, required: true })),
    field('용량(ml)', el('input', { name: 'volumeMl', type: 'number', min: 1, max: 10000, value: 700, required: true })),
    field('구분', el('select', { name: 'taxType' }, option('TAX_INCLUDED', '세금 포함'), option('TAX_FREE', '면세가'))));
  fieldset.append(el('button', {
    type: 'button', className: 'plain wide',
    onclick: () => { if (fieldset.parentElement.children.length > 1) fieldset.remove(); },
  }, '이 위스키 빼기'));
  return fieldset;
}

function showPostForm(store) {
  view++;
  const nickname = el('input', { required: true, maxLength: 30 });
  const visitedOn = el('input', { type: 'date', required: true, max: today(), value: today() });
  const memo = el('textarea', { rows: 3, maxLength: 1000, placeholder: '재고, 구매 제한, 면세 조건 등' });
  const items = el('div', { className: 'stack' }, itemFields());
  const button = el('button', {}, '올리기');
  const form = el('form', { className: 'stack' },
    el('label', {}, '닉네임', nickname), el('label', {}, '방문일', visitedOn), items,
    el('button', {
      type: 'button', className: 'plain',
      onclick: () => { if (items.children.length < 50) items.append(itemFields()); },
    }, '위스키 추가'),
    el('label', {}, '메모', memo), button);
  form.onsubmit = (event) => {
    event.preventDefault();
    run(async () => {
      await api(`/stores/${store.id}/posts`, {
        nickname: nickname.value, visitedOn: visitedOn.value, memo: memo.value,
        items: [...items.children].map((row) => {
          const value = (name) => row.querySelector(`[name=${name}]`).value;
          return {
            whiskyName: value('whiskyName'), priceJpy: Number(value('priceJpy')),
            volumeMl: Number(value('volumeMl')), taxType: value('taxType'),
          };
        }),
      });
      await loadStores();
      await renderStore(store.id);
    }, button);
  };
  show(el('h2', {}, `${store.name} 가격 공유`), el('br'), form);
}

async function searchPrices(q) {
  const current = ++view;
  const prices = await api(`/prices?q=${encodeURIComponent(q)}`);
  if (current !== view) return;
  show(el('h2', {}, `'${q}' 가격`),
    el('p', { className: 'muted' }, '매장별 최근 가격을 싼 순서로 보여줍니다. 용량과 면세 여부를 함께 확인하세요.'),
    ...prices.map((price) => el('button', {
      type: 'button', className: 'row', onclick: () => openStore(price.store.id),
    }, price.store.name, priceLine(price.item, ` · ${price.visitedOn}`))),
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
      radius: store.hasPrices ? 10 : 6, weight: 2, color: '#fff', fillOpacity: 0.95,
      fillColor: store.hasPrices ? '#c2410c' : '#7a6a58', bubblingMouseEvents: false,
    }).bindTooltip(el('span', {}, store.name)).on('click', () => openStore(store.id)).addTo(markers);
  }
}

document.querySelector('#home').onclick = () => run(async () => { await loadStores(); showHome(); });
document.querySelector('#search').onsubmit = (event) => {
  event.preventDefault();
  const q = event.target.q.value.trim();
  if (q) run(() => searchPrices(q));
};

run(async () => {
  await loadStores();
  showHome();
});
