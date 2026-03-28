# Blockly (npm) → Android assets

This folder pins the **official Blockly** package and copies its browser build into `app/src/main/assets/blockly/lib/`.

## Update Blockly in the app

```bash
cd blockly-npm
npm install
npm run sync-assets
```

Then commit the updated files under `app/src/main/assets/blockly/lib/` and bump the `?v=` query in `MainViewModel.blocklyAssetUrl()` if you need to bust the WebView cache.

## What gets synced

- `blockly_compressed.js`, `blocks_compressed.js`, `javascript_compressed.js`
- `media/` (sprites, icons)
- `msg/*.js` (all shipped locales — large; trim this folder if APK size matters)
- `extra-generators/` — `python_compressed.js`, `dart_compressed.js`, `lua_compressed.js`, `php_compressed.js` (not loaded by default; add `<script>` tags in `index.html` if you need them)

To sync **only** `en` + `he` messages, delete other files from `lib/msg/` after sync or adjust `sync-assets.js`.

## Colour blocks

The default `blocks_compressed.js` from Blockly **does not** register `colour_*` blocks. `app/src/main/assets/blockly/app.js` registers those blocks and JavaScript generators so the Colour toolbox category works.
