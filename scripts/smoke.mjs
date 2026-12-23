import { execFileSync, spawnSync } from 'node:child_process';
import { randomUUID } from 'node:crypto';
import assert from 'node:assert/strict';
import { setTimeout as delay } from 'node:timers/promises';

const [image, arch = 'amd64'] = process.argv.slice(2);
assert(image && ['amd64', 'arm64'].includes(arch));
const platform = 'linux/' + arch;
const secret = randomUUID();
function docker(...args) {
  return execFileSync('docker', args, {
    encoding: 'utf8', env: { ...process.env, API_KEY: secret },
    stdio: ['ignore', 'pipe', 'pipe']
  }).trim();
}
const id = docker('run', '-d', '--platform', platform, '-p', '127.0.0.1::8787',
  '-e', 'PORT=8787', '-e', 'API_KEY', '-e', 'CACHE_POLICY=LFU',
  '-e', 'CACHE_MAX_SIZE=4', '-e', 'MAX_REQUEST_SIZE_BYTES=128', image);
const inspect = field => docker('inspect', '-f', '{{' + field + '}}', id);
try {
  const base = 'http://' + docker('port', id, '8787/tcp');
  assert.equal(inspect('.Config.User'), '10001:10001');
  for (let i = 0; i < 90 && inspect('.State.Health.Status') === 'starting'; i++) await delay(1000);
  assert.equal(inspect('.State.Health.Status'), 'healthy');
  async function call(path, status, method = 'GET', payload, auth = true) {
    const headers = { 'Content-Type': 'application/json' };
    if (auth) headers['X-API-Key'] = secret;
    const res = await fetch(base + path, { method, headers, body: JSON.stringify(payload),
      signal: AbortSignal.timeout(10000) });
    const text = await res.text();
    assert.equal(res.status, status, path + ' returned ' + res.status);
    assert(!text.includes(secret));
    assert.equal(res.headers.get('access-control-allow-origin'), null);
    return text && res.headers.get('content-type')?.includes('application/json') ? JSON.parse(text) : text;
  }
  assert.equal((await call('/health', 200, 'GET', undefined, false)).status, 'ok');
  assert.equal((await call('/info', 200)).policy, 'LFU');
  assert.match(await call('/docs', 200), /SwaggerUIBundle/);
  assert((await call('/openapi.json', 200)).paths['/stats']);
  await call('/stats', 401, 'GET', undefined, false);
  await call('/cache/k', 413, 'PUT', {value:'x'.repeat(150)});
  await call('/cache/k', 400, 'PUT', {value:true, ttlSeconds:0});
  const value = {name:'Arthur', active:true};
  await call('/cache/k', 204, 'PUT', {value});
  assert.deepEqual(await call('/cache/k', 200), {value});
  await call('/cache/k', 204, 'PUT', {value:42});
  assert.equal((await call('/cache/k', 200)).value, 42);
  await call('/cache/k', 204, 'DELETE');
  await call('/cache/k', 404);
  await call('/cache/k', 204, 'PUT', {value:1,ttlSeconds:1});
  await delay(1100);
  await call('/cache/k', 404);
  await Promise.all(Array.from({length:12}, (_, i) => call('/cache/key'+i, 204, 'PUT', {value:i})));
  const stats = await call('/stats', 200);
  assert.equal(stats.size, 4);
  assert.equal(stats.evictions, 8);
  assert.equal(stats.expirations, 1);
  await call('/cache', 204, 'DELETE');
  assert.equal((await call('/stats', 200)).size, 0);
  docker('stop', '-t', '15', id);
  assert.notEqual(inspect('.State.ExitCode'), '137');
  const logs = spawnSync('docker', ['logs', id], {encoding:'utf8'});
  assert.equal(logs.status, 0);
  const output = logs.stdout + logs.stderr;
  assert(!output.includes(secret));
  assert(!output.includes(' ERROR '));
  assert.match(output, /Javalin has stopped/);
  console.log(platform, 'OK', inspect('.Image'), 'exit', inspect('.State.ExitCode'));
} finally {
  docker('rm', '-f', id);
}
