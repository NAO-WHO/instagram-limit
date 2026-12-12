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
    'telegram-title': 'Telegram · сессия каналов',
    'telegram-note': 'Переход в следующий канал без подписки расходует один заход. После исчерпания лимита следующая попытка запускает паузу на 15 минут.',
    'telegram-limit-label': 'Каналов без подписки за сессию',
    'telegram-switch-label': 'Лимит Telegram включён',
    'telegram-reset': 'Сбросить сессию',
    copy: 'Скопировать последние события',
    'export-log': 'Сохранить весь журнал (.txt)',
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
    copied: 'Последние события скопированы.',
    copyError: 'Не удалось скопировать. Последние события выделены.',
    logSaving: 'Сохранение в «Загрузки»…',
    logSaved: 'Полный журнал сохранён в «Загрузки».',
    logSaveError: 'Не удалось сохранить файл. Недавние события можно скопировать.',
    logError: 'Не удалось открыть журнал.',
    telegramCooldown: n => 'Пауза на каналы. Осталось ' + time(n) + '.',
    telegramOff: 'Лимит Telegram отключён.',
    telegramApplying: 'Применяется…',
    telegramControlError: 'Не удалось изменить лимит Telegram.',
    telegramWatch: {
      idle: 'Ожидание нового захода.', offline: 'Помощник не отвечает.',
      chats: 'Переписка или список чатов.', discovery: 'Рекомендации в поиске.',
      unsubscribed: 'Канал без подписки.', comments: 'Комментарии под постом канала без подписки.',
      subscribed: 'Канал по подписке или его комментарии.', unknown: 'Тип экрана не подтверждён.'
    },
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
    'telegram-title': 'Telegram · channel session',
    'telegram-note': 'Switching to the next channel you haven’t joined uses one visit. After you use your visits, the next attempt starts a 15-minute break.',
    'telegram-limit-label': 'Unjoined channels per session',
    'telegram-switch-label': 'Enable Telegram limit',
    'telegram-reset': 'Reset session',
    copy: 'Copy recent events',
    'export-log': 'Save full log (.txt)',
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
    copied: 'Recent events copied.',
    copyError: 'Could not copy. Recent events are selected.',
    logSaving: 'Saving to Downloads…',
    logSaved: 'Full log saved to Downloads.',
    logSaveError: 'Could not save the file. You can copy recent events.',
    logError: 'Could not load the log.',
    telegramCooldown: n => 'Channel break. ' + time(n) + ' remaining.',
    telegramOff: 'Telegram limit is off.',
    telegramApplying: 'Applying…',
    telegramControlError: 'Could not change the Telegram limit.',
    telegramWatch: {
      idle: 'Waiting for a new visit.', offline: 'The helper is offline.',
      chats: 'Chats or chat list.', discovery: 'Search recommendations.',
      unsubscribed: 'Channel you have not joined.', comments: 'Comments on a channel you have not joined.',
      subscribed: 'Joined channel or its comments.', unknown: 'Screen type could not be verified.'
    },
    empty: 'No entries yet.'
  }
};
const labels = ['today', 'limit-label', 'zero', 'save', 'language-label', 'name-label',
  'name-note', 'save-appearance', 'journal-label', 'copy', 'export-log', 'enable', 'telegram-title', 'telegram-note',
  'telegram-switch-label', 'telegram-limit-label', 'telegram-reset'];
let lang = 'ru', seq = 0, loaded = false, logText = '', lastStatus, inFlight;
let appearanceNotice = '', logNotice = '', limitError = false, statusFailed = false;
let logExporting = false;
let telegramSaving = false, telegramError = false, pendingTelegramEnabled, pendingTelegramLimit, pendingTelegramReset;

function call(args) {
  return new Promise((ok, fail) => {
    if (!window.ksu) { fail(); return; }
    const callback = 'igReply' + (++seq);
    const timer = setTimeout(() => { delete window[callback]; fail(); }, args === 'export-log' ? 12000 : 8000);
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
  el('export-log').disabled = logExporting || !logText;
  const displayedLog = logText || t.empty;
  if (el('log').textContent !== displayedLog) el('log').textContent = displayedLog;
  if (!lastStatus || statusFailed) {
    el('status').textContent = statusFailed ? t.unavailable : t.connecting;
    el('info').textContent = statusFailed ? t.restart : '';
    el('telegram-switch').disabled = true;
    el('telegram-limit').disabled = true;
    el('telegram-reset').disabled = true;
    return;
  }
  const v = lastStatus;
  el('telegram').hidden = v.telegramVisits === undefined;
  if (!el('telegram').hidden) {
    const cooldown = Number(v.telegramRemaining);
    if (pendingTelegramEnabled === v.telegramEnabled) pendingTelegramEnabled = undefined;
    if (pendingTelegramLimit === v.telegramLimit) pendingTelegramLimit = undefined;
    if (pendingTelegramReset === v.telegramReset) pendingTelegramReset = undefined;
    const enabled = (pendingTelegramEnabled ?? v.telegramEnabled) !== '0';
    const channelLimit = pendingTelegramLimit ?? v.telegramLimit;
    el('telegram-used').textContent = v.telegramVisits;
    el('telegram-total').textContent = '/ ' + channelLimit;
    el('telegram-bar').max = Number(channelLimit);
    el('telegram-bar').value = Number(v.telegramVisits);
    el('telegram-info').textContent = !enabled ? t.telegramOff : cooldown > 0 ? t.telegramCooldown(cooldown)
      : t.telegramWatch[v.telegramWatch] || t.telegramWatch.idle;
    el('telegram-controls').hidden = v.telegramEnabled === undefined;
    el('telegram-switch').checked = enabled;
    el('telegram-switch').disabled = telegramSaving;
    el('telegram-limit').value = channelLimit;
    el('telegram-limit').disabled = telegramSaving;
    el('telegram-reset').disabled = telegramSaving || pendingTelegramReset !== undefined;
    el('telegram-control-status').textContent = telegramError ? t.telegramControlError
      : telegramSaving || pendingTelegramEnabled !== undefined || pendingTelegramLimit !== undefined || pendingTelegramReset !== undefined
        ? t.telegramApplying : '';
  }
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
async function telegramChange(command, apply) {
  if (telegramSaving) return;
  telegramSaving = true;
  telegramError = false;
  render();
  try {
    apply(await call(command));
    if (inFlight) await inFlight;
    await refresh();
  } catch {
    telegramError = true;
  } finally {
    telegramSaving = false;
    render();
  }
}
el('telegram-switch').onchange = () => {
  const enabled = el('telegram-switch').checked ? '1' : '0';
  return telegramChange('telegram-switch ' + enabled, () => { pendingTelegramEnabled = enabled; });
};
el('telegram-limit').onchange = () => {
  const limit = el('telegram-limit').value;
  if (!/^(?:[1-9]|10)$/.test(limit)) { render(); return; }
  return telegramChange('telegram-limit ' + limit, () => { pendingTelegramLimit = limit; });
};
el('telegram-reset').onclick = () => telegramChange('telegram-reset', output => {
  const id = output.trim();
  if (!/^\d+-\d+$/.test(id)) throw Error();
  pendingTelegramReset = id;
});
el('journal').ontoggle = refreshLog;
el('export-log').onclick = async () => {
  if (logExporting || !logText) return;
  logExporting = true;
  logNotice = 'logSaving';
  render();
  try {
    const name = (await call('export-log')).trim();
    if (!/^InstagramLimit-[0-9-]+\.txt$/.test(name)) throw Error();
    logNotice = 'logSaved';
  } catch {
    logNotice = 'logSaveError';
  } finally {
    logExporting = false;
    render();
  }
};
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
