/*
 * Copyright (C) 2026 AKASHI DEV
 *
 * This file is part of Veyra Music.
 * AGPL-3.0-or-later
 */

import { spawnSync } from 'node:child_process';
import fs from 'node:fs';

const scriptPath = process.argv[2];
if (!scriptPath) {
  console.error('Usage: node scripts/run-sh-script.mjs <script.sh>');
  process.exit(1);
}

function resolveShell() {
  if (process.platform !== 'win32') return 'sh';
  const candidates = [
    'C:\\Program Files\\Git\\bin\\sh.exe',
    'C:\\Program Files\\Git\\usr\\bin\\sh.exe',
    'C:\\Program Files (x86)\\Git\\bin\\sh.exe',
  ];
  return candidates.find((p) => fs.existsSync(p)) || 'sh';
}

const shellBin = resolveShell();
const result = spawnSync(shellBin, [scriptPath, ...process.argv.slice(3)], {
  stdio: 'inherit',
  env: process.env,
});

if (result.error) {
  console.error(`Failed to execute ${scriptPath} with ${shellBin}: ${result.error.message}`);
  process.exit(1);
}
process.exit(result.status ?? 0);
