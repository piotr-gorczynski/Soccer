'use strict';
// Dedicated loopback demo project only. Never starts a cloud test or touches DEV/PROD.
const { spawn } = require('node:child_process');
const { existsSync } = require('node:fs');
const path = require('node:path');
const os = require('node:os');
async function main() {
  const jar = process.env.FIRESTORE_EMULATOR_JAR || path.join(os.homedir(), '.cache/firebase/emulators/cloud-firestore-emulator-v1.19.8.jar');
  if (!existsSync(jar)) throw Error('Set FIRESTORE_EMULATOR_JAR to an existing official Firestore emulator JAR');
  const java = process.env.JAVA_HOME ? path.join(process.env.JAVA_HOME, 'bin', process.platform === 'win32' ? 'java.exe' : 'java') : 'java';
  const host = '127.0.0.1:8897';
  // Refuse to share/reset somebody else's existing emulator on this fixed port.
  const portFree = await new Promise(resolve => {
    const server = require('node:net').createServer();
    server.once('error', () => resolve(false)); server.listen(8897, '127.0.0.1', () => server.close(() => resolve(true)));
  });
  if (!portFree) throw Error('EMULATOR_PORT_IN_USE');
  const emulator = spawn(java, ['-jar', jar, '--host', '127.0.0.1', '--port', '8897',
    '--project_id', 'demo-soccer-global-automation', '--rules', path.resolve(__dirname, '../../firestore.rules')],
  { windowsHide: true, stdio: ['ignore', 'pipe', 'pipe'] });
  let diagnostics = '', spawnError;
  emulator.on('error', e => { spawnError = e; });
  emulator.stdout.on('data', b => { diagnostics = (diagnostics + b).slice(-6000); });
  emulator.stderr.on('data', b => { diagnostics = (diagnostics + b).slice(-6000); });
  try {
    let ready = false;
    for (let n = 0; n < 120; n++) {
      if (spawnError) throw spawnError;
      if (emulator.exitCode !== null) throw Error('Emulator exited: ' + diagnostics);
      try { await fetch(`http://${host}/`, { signal: AbortSignal.timeout(500) }); ready = true; break; } catch {}
      await new Promise(resolve => setTimeout(resolve, 250));
    }
    if (!ready) throw Error('Emulator did not become ready: ' + diagnostics);
    const test = spawn(process.execPath, ['--test', 'firestore.integration.test.js'], {
      cwd: __dirname, windowsHide: true, stdio: 'inherit',
      env: { ...process.env, FIRESTORE_EMULATOR_HOST: host, GCLOUD_PROJECT: 'demo-soccer-global-automation' }
    });
    process.exitCode = await new Promise((resolve, reject) => { test.on('error', reject); test.on('exit', code => resolve(code ?? 1)); });
  } finally { emulator.kill(); }
}
if (require.main === module) main().catch(e => { console.error(e.message); process.exitCode = 1; });
