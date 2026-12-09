'use strict';

// 本地样衣和固定日期用于重放同一组审阅场景。
const today = '2026-12-09';
const garment = [
  { id: 10, part: '上装', name: '奶油色系带针织衫', photo: 'knit', color: '米色', style: '通勤', stars: 5, wears: 11 },
  { id: 20, part: '下装', name: '黑色直筒裤', photo: 'trousers', color: '黑色', style: '通勤', stars: 5, wears: 7 },
  { id: 21, part: '下装', name: '水洗蓝牛仔裤', photo: 'denim', color: '蓝色', style: '通勤', stars: 4, wears: 5 },
  { id: 22, part: '下装', name: '象牙白褶边短裙', photo: 'skirt', color: '白色', style: '轻复古', stars: 3, wears: 0 },
  { id: 30, part: '鞋履', name: '白色系带运动鞋', photo: 'sneakers', color: '白色', style: '日常', stars: 4, wears: 14 },
  { id: 31, part: '鞋履', name: '黑色皮革及踝靴', photo: 'boots', color: '黑色', style: '通勤', stars: 4, wears: 6 },
];
const anchor = garment[0];
const wearHistory = [
  { day: '2026-12-06', members: [10, 20, 30] },
  { day: '2026-11-28', members: [10, 20, 30] },
];
const neutral = ['黑色', '白色', '灰色', '米色'];
const key = look => look.map(item => item.id).join('/');
const output = document.querySelector('#screen');
const live = document.querySelector('#announcement');
const state = { page: 'detail', variant: 'normal', locks: new Set([anchor.id]), look: [anchor], selected: null, part: null, finish: null };
const finishOptions = {
  outfit: { title: '存为套装', note: '创建一套可反复使用的搭配', action: '确认保存' },
  plan: { title: '加入日历计划', note: '安排想穿的日期', action: '确认安排' },
  worn: { title: '记一次穿着', note: '登记已穿过的日期', action: '确认记穿' },
};

function historyFor(look) {
  return wearHistory.filter(entry => entry.members.join('/') === key(look));
}

function pairScore(item) {
  const days = new Set(wearHistory.filter(entry => entry.members.includes(anchor.id) && entry.members.includes(item.id)).map(entry => entry.day));
  const matchesStyle = item.style && item.style === anchor.style;
  const color = item.color && anchor.color
    ? (item.color === anchor.color ? 3 : (neutral.includes(item.color) || neutral.includes(anchor.color) ? 2 : 0))
    : 0;
  return Math.min(3, days.size) * 4 + (matchesStyle ? 4 : 0) + color + (item.stars >= 4 ? 1 : 0);
}

function score(look) {
  const others = look.filter(item => item !== anchor);
  return others.reduce((total, item) => total + pairScore(item), 0) / others.length;
}

function rank(a, b) {
  return score(b) - score(a) || a[1].id - b[1].id || a[2].id - b[2].id;
}

function available(part) {
  const excluded = state.variant === 'few' ? [20, 22] : [];
  if (state.variant === 'empty' && part === '下装') return [];
  return garment.filter(item => item.part === part && !excluded.includes(item.id));
}

function recommendations() {
  const all = available('下装').flatMap(bottom => available('鞋履').map(shoe => [anchor, bottom, shoe]))
    .filter(look => [...state.locks].every(id => look.some(item => item.id === id))).sort(rank);
  const selected = [];
  const remaining = () => all.filter(look => !selected.some(entry => key(entry.look) === key(look)));
  const add = (look, label) => { if (look) selected.push({ look, label }); };
  const used = all.filter(look => historyFor(look).length)
    .sort((a, b) => historyFor(b)[0].day.localeCompare(historyFor(a)[0].day) || rank(a, b));
  add(used[0], '穿过的搭配');
  add(remaining().find(look => !historyFor(look).length), '试试新搭法');
  const rare = look => Math.min(...look.filter(item => !state.locks.has(item.id)).map(item => item.wears));
  const underused = remaining().filter(look => rare(look) <= 2).sort((a, b) => rare(a) - rare(b) || rank(a, b));
  add(underused[0], '带上少穿款');
  for (const look of remaining().slice(0, 3 - selected.length)) add(look, '另一个搭配');
  return selected;
}

function reason(look, category = '') {
  const prior = historyFor(look);
  if (category === '穿过的搭配' && prior.length) return `这套搭配在近 180 天内穿过 ${new Set(prior.map(record => record.day)).size} 天。`;
  const rare = look.find(item => !state.locks.has(item.id) && item.wears <= 2);
  if (category === '带上少穿款' && rare) return `${rare.name}累计穿着 ${rare.wears} 次。`;
  const sameStyle = look.find(item => item !== anchor && item.style === anchor.style);
  if (sameStyle) return `${anchor.name}和${sameStyle.name}都标了「${anchor.style}」。`;
  return '按衣物位置搭配。';
}

const picture = (item, description = '') => `<img src="assets/${item.photo}.webp" alt="${description}">`;
const button = (action, label, style = 'outline', attributes = '') =>
  `<button type="button" class="${style}" data-action="${action}" ${attributes}>${label}</button>`;
const heading = (name, back = true, mode = '') => `<header class="topbar">${back ? button('back', '<span aria-hidden="true">‹</span>返回', 'back') : ''}<h2 tabindex="-1">${name}</h2>${mode ? `<span class="mode">${mode}</span>` : ''}</header>`;
const body = (html, status = '') => `<div class="scroll" ${status}><div class="pad">${html}</div></div>`;
const footer = html => `<footer class="foot">${html}</footer>`;

function detail() {
  return heading('衣物详情', false) + body(`
    <img class="detail-photo" src="assets/${anchor.photo}.webp" alt="奶油色针织衫的衣柜封面">
    <div class="detail-copy"><h3 class="lead">${anchor.name}</h3><p class="muted">针织衫</p></div>
    <div class="detail-facts"><span>主风格　通勤</span><span>穿着 ${anchor.wears} 次</span></div>`)
    + footer(button('start', '帮我搭', 'primary'));
}

function renderPieces(look) {
  return `<section class="pieces"><h3 class="section-heading">调整单品</h3><ul>${look.map(item => {
    const locked = state.locks.has(item.id);
    return `<li class="piece" data-part="${item.part}" data-item="${item.id}">
      ${picture(item)}<div class="piece-copy"><small>${item.part}</small><strong>${item.name}</strong></div>
      ${item === anchor ? '<span class="fixed">固定起点</span>' : `<div class="actions">
        ${button('lock', locked ? '解锁' : '锁定', 'outline', `data-id="${item.id}" aria-pressed="${locked}" aria-label="${locked ? '解锁' : '锁定'}${item.name}"`)}
        ${button('swap', '换一件', 'outline', `data-id="${item.id}" aria-label="替换${item.part}" ${locked ? 'disabled' : ''}`)}
      </div>`}</li>`;
  }).join('')}</ul></section>`;
}

function looks() {
  const options = recommendations();
  const currentChoice = options.find(option => key(option.look) === key(state.look));
  const lockedAll = state.look.length > 1 && state.look.every(item => state.locks.has(item.id));
  return heading('帮我搭', true, '本机推荐') + body(`
    <div class="current-head"><h3 class="lead">这套搭配</h3><span class="lock-count">已锁定 ${state.locks.size} 件</span></div>
    <div class="collage" aria-label="当前衣物的照片拼搭">${state.look.map(item => `<figure>${picture(item, item.name)}${item === anchor ? '<figcaption class="image-label">固定起点</figcaption>' : ''}</figure>`).join('')}</div>
    ${options.length ? `
      <p class="reason">${reason(state.look, currentChoice?.label)}</p>
      <h3 class="section-heading">推荐搭配</h3>
      <div class="choices">${options.map(({ look, label }, index) => button('apply', label, '', `data-index="${index}" aria-pressed="${key(look) === key(state.look)}"`)).join('')}</div>
      ${lockedAll ? '<p class="reason">解锁后可换一件。</p>' : ''}` : `
      <section class="notice"><h3>还缺一件下装</h3><p>保留这件针织衫。衣柜有下装后，再试一次。</p>${button('closet', '查看衣柜')}</section>`}
    ${renderPieces(state.look)}`) + footer(button('finish', '完成搭配', 'primary', options.length ? '' : 'disabled'));
}

function candidates() {
  const members = new Set(state.look.map(item => item.id));
  const query = output.querySelector('#search')?.value.trim().toLowerCase() ?? '';
  const possible = available(state.part).filter(item => !members.has(item.id) && item.name.toLowerCase().includes(query))
    .sort((a, b) => pairScore(b) - pairScore(a) || a.id - b.id);
  const list = output.querySelector('#candidate-list');
  list.innerHTML = possible.length ? possible.map(item => `<li>${button('select', `
    ${picture(item)}<span><strong>${item.name}</strong><small>${item.style} · 穿着 ${item.wears} 次</small></span>
    <span class="indicator">${state.selected === item ? '已选' : '选择'}</span>`, 'candidate', `data-id="${item.id}" aria-pressed="${state.selected === item}"`)}</li>`).join('')
    : `<li class="notice"><strong>${query ? '没有匹配的单品' : '没有可替换的单品'}</strong>${button(query ? 'clear' : 'back', query ? '清除搜索' : '返回搭配')}</li>`;
  output.querySelector('[data-action=confirm]').disabled = !possible.includes(state.selected);
}

function picker() {
  const previous = state.look.find(item => item.part === state.part);
  const fixed = state.look.filter(item => state.locks.has(item.id)).map(item => item.name).join('、');
  return heading(`替换${state.part}`) + body(`<div class="picker-lead"><h3 class="lead">给这套换一件</h3>
    <p>当前${state.part}为${previous.name}。已锁定${fixed}。</p></div>
    <label class="search-field"><span>搜索${state.part}</span><input id="search" type="search" autocomplete="off" placeholder="输入衣物名称"></label>
    <ul id="candidate-list" class="candidate-list" aria-label="可替换单品"></ul>`)
    + footer(button('confirm', '确认替换', 'primary', 'disabled'));
}

function finish() {
  return heading('完成搭配') + body(`<div class="confirmation"><h3 class="lead">把这套搭配用起来</h3>
    <ul class="summary-list">${state.look.map(item => `<li>${item.name}</li>`).join('')}</ul>
    ${Object.entries(finishOptions).map(([id, option]) => button('destination', `<span>${option.title}<small>${option.note}</small></span><span aria-hidden="true">›</span>`, 'candidate', `data-id="${id}"`)).join('')}</div>`);
}

function destination() {
  const settings = finishOptions[state.finish];
  const input = state.finish === 'outfit' ? '<label>套装名称<input class="field" name="outfit" value="奶油针织搭配" required></label>' :
    `<label>日期<input class="field" type="date" name="date" value="${today}" ${state.finish === 'plan' ? 'min' : 'max'}="${today}" required></label>`;
  return heading(settings.title) + body(`<form id="draft-form" class="confirmation"><h3 class="lead">${settings.title}</h3>${input}<ul class="summary-list">${state.look.map(item => `<li>${item.name}</li>`).join('')}</ul></form>`)
    + footer(`<button class="primary" type="submit" form="draft-form">${settings.action}</button>`);
}

function render({ focus = true, keepScroll = false } = {}) {
  const previousScroll = output.querySelector('.scroll')?.scrollTop ?? 0;
  const screens = {
    detail, looks, picker, finish, destination,
    loading: () => heading('帮我搭') + body('<p role="status">正在读取衣柜…</p><div class="fake-skeleton" aria-hidden="true"></div>', 'aria-busy="true"'),
    error: () => heading('帮我搭') + body(`<section class="notice"><h3 class="error-text">衣柜暂时读取失败</h3><p>起点已保留。重新读取后可继续搭配。</p>${button('retry', '重新读取', 'primary')}</section>`),
    closet: () => heading('衣柜') + body(`<h3 class="lead">现有衣物</h3><ul class="summary-list pieces">${garment.filter(item => item.part !== '下装').map(item => `<li>${item.name}</li>`).join('')}</ul>`),
    saved: () => heading('完成搭配') + body(`<section class="notice"><h3>${finishOptions[state.finish].title}已确认</h3><p>这是原型预览。保存流程已演示。</p>${button('done', '返回搭配', 'primary')}</section>`),
  };
  output.innerHTML = screens[state.page]();
  if (state.page === 'picker') candidates();
  if (keepScroll && output.querySelector('.scroll')) output.querySelector('.scroll').scrollTop = previousScroll;
  if (focus) output.querySelector('h2')?.focus({ preventScroll: true });
}

function openLook(variant) {
  state.variant = variant;
  state.locks = new Set([anchor.id]);
  state.look = recommendations()[0]?.look ?? [anchor];
  state.page = 'looks';
  render();
}

function back() {
  const origin = ({ picker: 'looks', finish: 'looks', destination: 'finish', saved: 'looks', closet: 'looks' })[state.page];
  state.page = origin ?? 'detail';
  render();
}

function retry() {
  state.page = 'loading';
  render();
  setTimeout(() => {
    if (state.page !== 'loading') return;
    if (state.look.length === 1 && state.variant === 'normal') {
      openLook('normal');
      return;
    }
    state.page = 'looks';
    render();
  }, 550);
}

document.addEventListener('click', event => {
  const control = event.target.closest('button[data-action]');
  if (!control || control.disabled) return;
  const item = garment.find(entry => entry.id === Number(control.dataset.id));
  const actions = {
    start: () => openLook('normal'), empty: () => openLook('empty'), few: () => openLook('few'),
    error: () => { state.page = 'error'; render(); },
    retry,
    closet: () => { state.page = 'closet'; render(); },
    back,
    apply: () => {
      state.look = recommendations()[Number(control.dataset.index)].look;
      live.textContent = '已切换搭配，保留全部锁定单品。';
      render({ keepScroll: true });
    },
    lock: () => {
      const unlocked = state.locks.delete(item.id);
      if (!unlocked) state.locks.add(item.id);
      live.textContent = `${unlocked ? '已解锁' : '已锁定'}${item.name}。`;
      render({ focus: false, keepScroll: true });
      output.querySelector(`[data-action="lock"][data-id="${item.id}"]`)?.focus({ preventScroll: true });
    },
    swap: () => { if (!state.locks.has(item.id)) { state.part = item.part; state.selected = null; state.page = 'picker'; render(); } },
    select: () => {
      state.selected = item;
      candidates();
      output.querySelector(`[data-action="select"][data-id="${item.id}"]`)?.focus({ preventScroll: true });
    },
    clear: () => { output.querySelector('#search').value = ''; candidates(); output.querySelector('#search').focus(); },
    confirm: () => {
      state.look = state.look.map(entry => entry.part === state.part ? state.selected : entry);
      live.textContent = `已换成${state.selected.name}。`;
      state.page = 'looks';
      render();
      output.querySelector(`[data-action="swap"][data-id="${state.selected.id}"]`)?.focus();
    },
    finish: () => { state.page = 'finish'; render(); },
    destination: () => { state.finish = control.dataset.id; state.page = 'destination'; render(); },
    done: back,
  };
  actions[control.dataset.action]?.();
});

document.addEventListener('input', event => { if (event.target.id === 'search') candidates(); });
document.addEventListener('keydown', event => { if (event.key === 'Escape' && state.page !== 'detail') back(); });
document.addEventListener('submit', event => {
  if (event.target.id !== 'draft-form') return;
  event.preventDefault();
  state.page = 'saved';
  render();
});

render({ focus: false });
