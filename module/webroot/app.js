'use strict';

const el = id => document.getElementById(id);
const strings = {
  ru: {
    today: 'Сегодня использовано',
    'limit-label': 'Дневной лимит в минутах',
    zero: '0 минут — Instagram закрыт весь день.',
    save: 'Сохранить лимит',
    'language-label': 'Язык',
    'name-label': 'Имя (необязательно)',
    'name-note': 'С именем экран блокировки обращается к тебе и использует мат.',
    'save-appearance': 'Сохранить оформление',
    'journal-label': 'Журнал работы',
    copy: 'Скопировать журнал',
    enable: 'Открыть специальные возможности',
    connecting: 'Подключение…',
    unavailable: 'Нет связи со службой модуля',
    restart: 'После установки требуется перезагрузка.',
    active: 'Лимит ещё доступен',
    locked: 'Дневной лимит исчерпан',
    guard: 'Ожидаем подключения помощника',
    chromeError: 'Правило Chrome не подтверждено.',
    appError: 'Блокировка приложения не подтверждена.',
    offline: 'Помощник не отвечает. Проверь службу в специальных возможностях.',
    unknown: 'Адрес вкладки не распознан.',
    instagram: 'Идёт учёт Instagram в Chrome.',
    app: 'Идёт учёт приложения Instagram.',
    idle: 'Счётчик на паузе.',
    reset: zone => 'Сброс в 00:00 (' + zone + ').',
    pending: n => 'После перезагрузки — ' + n + ' мин.',
    needsRestart: 'Новый лимит применяется после перезагрузки.',
    error: 'Ошибка сохранения.',
    saved: 'Оформление сохранено.',
    copied: 'Журнал скопирован.',
    copyError: 'Не удалось скопировать. Текст журнала выделен.',
    logError: 'Не удалось открыть журнал.',
    empty: 'Пока нет записей.'
  },
  en: {
    today: 'Used today',
    'limit-label': 'Daily limit in minutes',
    zero: '0 minutes blocks Instagram all day.',
    save: 'Save limit',
    'language-label': 'Language',
    'name-label': 'Name (optional)',
    'name-note': 'Adding your name makes the block screen address you and use profanity.',
    'save-appearance': 'Save appearance',
    'journal-label': 'Activity log',
    copy: 'Copy log',
    enable: 'Open Accessibility settings',
    connecting: 'Connecting…',
    unavailable: 'Module service unavailable',
    restart: 'Restart your phone after installation.',
    active: 'Time remaining today',
    locked: 'Daily limit reached',
    guard: 'Waiting for the helper to reconnect',
    chromeError: 'Chrome rule could not be verified.',
    appError: 'App suspension could not be verified.',
    offline: 'The helper is offline. Check its Accessibility service.',
    unknown: 'Chrome tab address is unavailable.',
    instagram: 'Counting Instagram time in Chrome.',
    app: 'Counting time in the Instagram app.',
    idle: 'Timer paused.',
    reset: zone => 'Resets at midnight (' + zone + ').',
    pending: n => 'After restart: ' + n + ' min.',
    needsRestart: 'The new limit applies after restart.',
    error: 'Could not save.',
    saved: 'Appearance saved.',
    copied: 'Log copied.',
    copyError: 'Could not copy. The log text is selected.',
    logError: 'Could not load the log.',
    empty: 'No entries yet.'
  }
};
const labels = ['today', 'limit-label', 'zero', 'save', 'language-label', 'name-label',
  'name-note', 'save-appearance', 'journal-label', 'copy', 'enable'];
let lang = 'ru', seq = 0, loaded = false, logText = '', lastStatus, inFlight;
let appearanceNotice = '', logNotice = '', limitError = false, statusFailed = false;

function call(args) {
  return new Promise((ok, fail) => {
    if (!window.ksu) { fail(); return; }
    const callback = 'igReply' + (++seq);
    const timer = setTimeout(() => { delete window[callback]; fail(); }, 8000);
    window[callback] = (code, out) => {
      clearTimeout(timer);
      delete window[callback];
      code === 0 ? ok(out) : fail();
    };
    try {
      window.ksu.exec('sh /data/adb/modules/igquota/control.sh ' + args, '{}', callback);
    } catch {
      clearTimeout(timer);
      delete window[callback];
      fail();
    }
  });
}

function encodeName(name) {
  return Array.from(new TextEncoder().encode(name.trim()), n => n.toString(16).padStart(2, '0')).join('') || '-';
}

function decodeName(hex = '') {
  if (!/^([a-f0-9]{2}){0,160}$/.test(hex)) return '';
  const bytes = Uint8Array.from(hex.match(/../g) || [], n => parseInt(n, 16));
  return new TextDecoder().decode(bytes);
}

function time(seconds) {
  return Math.floor(seconds / 60) + ':' + String(seconds % 60).padStart(2, '0');
}

function render() {
  const t = strings[lang];
  document.documentElement.lang = lang;
  for (const id of labels) el(id).textContent = t[id];
  el('selected').textContent = el('minutes').value;
  el('appearance-status').textContent = t[appearanceNotice] || '';
  el('copy-status').textContent = t[logNotice] || '';
  const displayedLog = logText || t.empty;
  if (el('log').textContent !== displayedLog) el('log').textContent = displayedLog;
  if (!lastStatus || statusFailed) {
    el('status').textContent = statusFailed ? t.unavailable : t.connecting;
    el('info').textContent = statusFailed ? t.restart : '';
    return;
  }
  const v = lastStatus;
  const used = Number(v.seconds);
  const limit = Number(v.limit);
  el('used').textContent = time(used);
  el('total').textContent = '/ ' + time(limit * 60);
  el('bar').max = Math.max(1, limit * 60);
  el('bar').value = limit === 0 ? 1 : used;
  el('status').textContent = v.guard === '1' ? t.guard : v.locked === '1' ? t.locked : t.active;
  const details = [t[v.watch], t.reset(v.zone)];
  if (v.guard === '1' || v.locked === '1') {
    if (v.policy !== 'set') details.push(t.chromeError);
    if (v.app === 'error') details.push(t.appError);
  }
  el('info').textContent = details.filter(Boolean).join(' ');
  el('enable').hidden = v.watch !== 'offline';
  el('pending').textContent = limitError ? t.error
    : v.pending !== undefined ? t.pending(Math.min(Number(v.pending), 60)) : t.needsRestart;
}

function refresh() {
  if (inFlight) return inFlight;
  inFlight = (async () => {
    try {
      const pairs = (await call('status')).split('\n').flatMap(row => {
        const at = row.indexOf('=');
        return at < 0 ? [] : [[row.slice(0, at), row.slice(at + 1)]];
      });
      const v = Object.fromEntries(pairs);
      if (!v.stamp || v.currentBoot !== v.boot || Math.abs(+v.now - Number(v.stamp)) > 90) throw Error();
      if (!loaded) {
        el('minutes').value = String(Math.min(Number(v.pending ?? v.limit), 60));
        lang = v.lang === 'en' ? 'en' : 'ru';
        el('language').value = lang;
        el('name').value = decodeName(v.name);
        loaded = true;
      }
      lastStatus = v;
      statusFailed = false;
    } catch {
      statusFailed = true;
    }
    render();
  })().finally(() => { inFlight = null; });
  return inFlight;
}

async function refreshLog() {
  if (!el('journal').open) return;
  try {
    logText = (await call('log')).trimEnd();
    if (logNotice === 'logError') logNotice = '';
  } catch {
    logNotice = 'logError';
  }
  el('copy').disabled = !logText;
  render();
}

el('minutes').oninput = () => { el('selected').textContent = el('minutes').value; };
el('save').onclick = async () => {
  const minutes = el('minutes').value;
  if (!/^(0|[1-9]|[1-5][0-9]|60)$/.test(minutes)) return;
  try {
    await call('save ' + minutes);
    limitError = false;
    if (inFlight) await inFlight;
    await refresh();
  } catch {
    limitError = true;
    render();
  }
};

el('language').onchange = () => {
  lang = el('language').value === 'en' ? 'en' : 'ru';
  appearanceNotice = '';
  render();
};
el('save-appearance').onclick = async () => {
  try {
    await call('appearance ' + lang + ' ' + encodeName(el('name').value));
    appearanceNotice = 'saved';
  } catch {
    appearanceNotice = 'error';
  }
  render();
};
el('enable').onclick = () => call('settings').catch(() => { el('info').textContent = strings[lang].offline; });
el('journal').ontoggle = refreshLog;
el('copy').onclick = async () => {
  if (!logText) return;
  // A local KernelSU WebView may lack the async Clipboard API.
  const range = document.createRange();
  range.selectNodeContents(el('log'));
  const selection = window.getSelection();
  selection.removeAllRanges();
  selection.addRange(range);
  try {
    if (!document.execCommand('copy')) await navigator.clipboard.writeText(logText);
    selection.removeAllRanges();
    logNotice = 'copied';
  } catch {
    logNotice = 'copyError';
  }
  el('copy-status').textContent = strings[lang][logNotice];
};

render();
refresh();
setInterval(() => {
  if (!document.hidden) refresh();
}, 3000);
