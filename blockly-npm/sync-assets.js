'use strict';

/**
 * Copies the browser build from npm `blockly` into Android WebView assets.
 * Run from this directory: npm install && npm run sync-assets
 */

const fs = require('fs');
const path = require('path');

const blocklyRoot = path.join(__dirname, 'node_modules', 'blockly');
const destLib = path.join(__dirname, '..', 'app', 'src', 'main', 'assets', 'blockly', 'lib');

function copyFile(src, dst) {
  fs.mkdirSync(path.dirname(dst), { recursive: true });
  fs.copyFileSync(src, dst);
}

function copyDir(srcDir, dstDir) {
  fs.mkdirSync(dstDir, { recursive: true });
  for (const ent of fs.readdirSync(srcDir, { withFileTypes: true })) {
    if (ent.name.startsWith('.')) continue;
    const s = path.join(srcDir, ent.name);
    const d = path.join(dstDir, ent.name);
    if (ent.isDirectory()) {
      copyDir(s, d);
    } else {
      copyFile(s, d);
    }
  }
}

if (!fs.existsSync(blocklyRoot)) {
  console.error('Missing node_modules/blockly. Run: npm install');
  process.exit(1);
}

const compressed = ['blockly_compressed.js', 'blocks_compressed.js', 'javascript_compressed.js'];
for (const name of compressed) {
  const src = path.join(blocklyRoot, name);
  if (!fs.existsSync(src)) {
    console.error('Missing:', src);
    process.exit(1);
  }
  copyFile(src, path.join(destLib, name));
  console.log('Copied', name);
}

const mediaSrc = path.join(blocklyRoot, 'media');
const mediaDst = path.join(destLib, 'media');
fs.rmSync(mediaDst, { recursive: true, force: true });
copyDir(mediaSrc, mediaDst);
console.log('Copied media/');

const msgSrc = path.join(blocklyRoot, 'msg');
const msgDst = path.join(destLib, 'msg');
fs.rmSync(msgDst, { recursive: true, force: true });
fs.mkdirSync(msgDst, { recursive: true });
for (const ent of fs.readdirSync(msgSrc, { withFileTypes: true })) {
  if (!ent.isFile() || !ent.name.endsWith('.js') || ent.name.endsWith('.mjs')) continue;
  copyFile(path.join(msgSrc, ent.name), path.join(msgDst, ent.name));
}
console.log('Copied msg/*.js (all Blockly locales)');

const extraGens = ['python_compressed.js', 'dart_compressed.js', 'lua_compressed.js', 'php_compressed.js'];
const extraDir = path.join(destLib, 'extra-generators');
fs.rmSync(extraDir, { recursive: true, force: true });
fs.mkdirSync(extraDir, { recursive: true });
for (const name of extraGens) {
  const src = path.join(blocklyRoot, name);
  if (fs.existsSync(src)) {
    copyFile(src, path.join(extraDir, name));
    console.log('Copied extra-generators/', name);
  }
}

console.log('Done →', destLib);
