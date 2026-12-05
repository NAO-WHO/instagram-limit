const assert = require('node:assert/strict');
const fs = require('node:fs');
const vm = require('node:vm');

const elements = {};
const get = id => elements[id] ??= { value: '10', textContent: '', open: false };
let status = 'seconds=222\nlimit=10\nlocked=0\nwatch=app\npolicy=off\nstamp=500\nnow=503\nboot=abc\ncurrentBoot=abc\nzone=Europe/Prague';
const log = '2026-12-05T00:00:00Z started\n2026-12-05T00:03:00Z quota reached';
const cmds = [];
let copied;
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
    const out = command.endsWith('status') ? status : command.endsWith('log') ? log : '';
    queueMicrotask(() => ctx[cb](0, out, ''));
  }
};

const html = fs.readFileSync('module/webroot/index.html', 'utf8');
assert.match(html, /id="minutes" type="range" min="0" max="60" step="1"/);
vm.runInNewContext(fs.readFileSync('module/webroot/app.js', 'utf8'), ctx);

(async () => {
  await vm.runInNewContext('refresh()', ctx);
  assert.equal(get('used').textContent, '3:42');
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
  assert.equal(get('copy-status').textContent, 'Log copied.');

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
