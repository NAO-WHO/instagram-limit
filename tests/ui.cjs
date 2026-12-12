const assert = require('node:assert/strict');
const fs = require('node:fs');
const vm = require('node:vm');

const elements = {};
const get = id => elements[id] ??= { value: '10', textContent: '', open: false };
let status = 'seconds=222\nlimit=10\nlocked=0\nwatch=app\npolicy=off\nstamp=500\nnow=503\nboot=abc\ncurrentBoot=abc\nzone=Europe/Prague\ntelegramVisits=2\ntelegramLimit=2\ntelegramWatch=comments\ntelegramRemaining=599\ntelegramEnabled=1\ntelegramReset=';
const log = '2026-12-05T00:00:00Z started\n2026-12-05T00:03:00Z quota reached';
const cmds = [];
let copied;
let exportName = 'InstagramLimit-20261208-003001-1234.txt';
const ctx = {
  TextDecoder, TextEncoder, setTimeout, clearTimeout, setInterval: () => {},
  document: {
    documentElement: {},
    getElementById: get,
    createRange: () => ({ selectNodeContents: n => { copied = n.textContent; } }),
    execCommand: command => command === 'copy'
  },
  getSelection: () => ({ removeAllRanges() {}, addRange() {} })
};
ctx.window = ctx;
ctx.ksu = {
  exec: (command, opt, cb) => {
    cmds.push(command);
    if (/telegram-switch [01]$/.test(command)) {
      status = status.replace(/telegramEnabled=[01]/, 'telegramEnabled=' + command.at(-1));
    }
    const channelLimit = /telegram-limit (\d+)$/.exec(command);
    if (channelLimit) status = status.replace(/telegramLimit=\d+/, 'telegramLimit=' + channelLimit[1]);
    if (command.endsWith('telegram-reset')) {
      status = status.replace('telegramVisits=2', 'telegramVisits=0')
        .replace('telegramRemaining=599', 'telegramRemaining=0').replace('telegramReset=', 'telegramReset=500-123');
    }
    const out = command.endsWith('status') ? status : command.endsWith('export-log') ? exportName
      : command.endsWith('telegram-reset') ? '500-123' : command.endsWith('log') ? log : '';
    queueMicrotask(() => ctx[cb](0, out, ''));
  }
};

const html = fs.readFileSync('module/webroot/index.html', 'utf8');
assert.match(html, /id="minutes" type="range" min="0" max="60" step="1"/);
vm.runInNewContext(fs.readFileSync('module/webroot/app.js', 'utf8'), ctx);

(async () => {
  await vm.runInNewContext('refresh()', ctx);
  assert.equal(get('used').textContent, '3:42');
  assert.equal(get('telegram-used').textContent, '2');
  assert.equal(get('telegram-total').textContent, '/ 2');
  assert.equal(get('telegram-info').textContent, 'Пауза на каналы. Осталось 9:59.');
  assert.match(get('info').textContent, /приложения Instagram/);

  get('minutes').value = '0';
  get('minutes').oninput();
  assert.equal(get('selected').textContent, '0');
  get('minutes').value = '10;id';
  const before = cmds.length;
  await get('save').onclick();
  assert.equal(cmds.length, before);
  for (const limit of ['0', '60']) {
    get('minutes').value = limit;
    status += '\npending=' + limit;
    await get('save').onclick();
    assert(cmds.some(x => x.endsWith('save ' + limit)));
    assert(get('pending').textContent.includes(limit));
  }

  get('language').value = 'en';
  get('language').onchange();
  assert.equal(get('telegram-info').textContent, 'Channel break. 9:59 remaining.');
  for (const limit of ['1', '10']) {
    get('telegram-limit').value = limit;
    await get('telegram-limit').onchange();
    assert(cmds.some(x => x.endsWith('telegram-limit ' + limit)));
    assert.equal(get('telegram-total').textContent, '/ ' + limit);
    assert.equal(get('telegram-control-status').textContent, '');
    assert.equal(get('telegram-info').textContent, 'Channel break. 9:59 remaining.');
  }
  const beforeInvalid = cmds.length;
  get('telegram-limit').value = '0';
  await get('telegram-limit').onchange();
  assert.equal(cmds.length, beforeInvalid);
  get('telegram-switch').checked = false;
  await get('telegram-switch').onchange();
  assert.equal(get('telegram-info').textContent, 'Telegram limit is off.');
  assert(cmds.some(x => x.endsWith('telegram-switch 0')));
  get('telegram-switch').checked = true;
  await get('telegram-switch').onchange();
  assert.equal(get('telegram-info').textContent, 'Channel break. 9:59 remaining.');
  await get('telegram-reset').onclick();
  assert(cmds.some(x => x.endsWith('telegram-reset')));
  assert.equal(get('telegram-used').textContent, '0');
  assert.equal(get('telegram-control-status').textContent, '');
  assert.equal(get('used').textContent, '3:42');
  get('name').value = 'Слава';
  await get('save-appearance').onclick();
  assert(cmds.some(x => x.endsWith('appearance en d0a1d0bbd0b0d0b2d0b0')));
  assert.equal(get('appearance-status').textContent, 'Appearance saved.');
  get('name').value = '';
  await get('save-appearance').onclick();
  assert(cmds.some(x => x.endsWith('appearance en -')));

  get('journal').open = true;
  await get('journal').ontoggle();
  assert.equal(get('log').textContent, log);
  await get('copy').onclick();
  assert.equal(copied, log);
  assert.equal(get('copy-status').textContent, 'Recent events copied.');
  await get('export-log').onclick();
  assert(cmds.some(x => x.endsWith('export-log')));
  assert.equal(get('copy-status').textContent, 'Full log saved to Downloads.');
  exportName = '';
  await get('export-log').onclick();
  assert.equal(get('copy-status').textContent, 'Could not save the file. You can copy recent events.');

  status = status.replace('watch=app', 'watch=offline') + '\nguard=1';
  await vm.runInNewContext('refresh()', ctx);
  assert.equal(get('enable').hidden, false);
  status = status.replace('currentBoot=abc', 'currentBoot=def');
  await vm.runInNewContext('refresh()', ctx);
  assert.equal(get('status').textContent, 'Module service unavailable');
  console.log('WebUI checks passed: slider endpoints, shared time, bilingual controls, Cyrillic name, clipboard, and service status.');
})().catch(error => {
  console.error(error);
  process.exitCode = 1;
});
