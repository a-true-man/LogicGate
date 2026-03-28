(function () {
  var M = (window.LogicGateBlockly && window.LogicGateBlockly.messages) || {};
  var lang = (window.LogicGateBlockly && window.LogicGateBlockly.lang) || 'en';
  var rtl = lang === 'he';
  var urlParams = new URLSearchParams(window.location.search || '');
  var minimal = urlParams.get('minimal') === '1';

  var toolbar = document.getElementById('toolbar');
  var blocklyDiv = document.getElementById('blocklyDiv');

  function callBridge(name, payload) {
    if (!window.LogicGate || typeof LogicGate[name] !== 'function') {
      alert(M.bridgeMissing || 'Bridge missing');
      return;
    }
    return LogicGate[name](typeof payload === 'string' ? payload : JSON.stringify(payload));
  }

  if (!minimal) {
    var btnGen = document.createElement('button');
    btnGen.textContent = M.generateJs || 'Log generated JS';
    btnGen.onclick = function () {
      try {
        var code = Blockly.JavaScript.workspaceToCode(workspace);
        callBridge('logFromBlockly', { message: 'JS:\n' + (code || '(empty)') });
      } catch (e) {
        callBridge('logFromBlockly', { message: 'Codegen error: ' + String(e) });
      }
    };
    toolbar.appendChild(btnGen);
  } else {
    toolbar.style.display = 'none';
  }

  // Colour toolbox blocks were listed but not included in blocks_compressed.js; flyout creation then fails.
  // This build also omits field_colour, so colour_picker uses a dropdown of hex values.
  (function registerColourBlocks() {
    var hues = [0, 30, 60, 90, 120, 150, 180, 210, 240, 270, 300, 330];
    var pickerOptions = [['#ffffff', '#ffffff'], ['#cccccc', '#cccccc'], ['#999999', '#999999'], ['#666666', '#666666'], ['#000000', '#000000']];
    for (var hi = 0; hi < hues.length; hi++) {
      var hx = Blockly.utils.colour.hueToHex(hues[hi]);
      pickerOptions.push([hx, hx]);
    }

    Blockly.defineBlocksWithJsonArray([
      {
        type: 'colour_picker',
        message0: '%1',
        args0: [{ type: 'field_dropdown', name: 'COLOUR', options: pickerOptions }],
        output: 'Colour',
        helpUrl: '%{BKY_COLOUR_PICKER_HELPURL}',
        style: 'colour_blocks',
        tooltip: '%{BKY_COLOUR_PICKER_TOOLTIP}',
        extensions: ['parent_tooltip_when_inline']
      },
      {
        type: 'colour_random',
        message0: '%{BKY_COLOUR_RANDOM_TITLE}',
        output: 'Colour',
        helpUrl: '%{BKY_COLOUR_RANDOM_HELPURL}',
        style: 'colour_blocks',
        tooltip: '%{BKY_COLOUR_RANDOM_TOOLTIP}'
      },
      {
        type: 'colour_rgb',
        message0: '%{BKY_COLOUR_RGB_TITLE} %{BKY_COLOUR_RGB_RED} %1 %{BKY_COLOUR_RGB_GREEN} %2 %{BKY_COLOUR_RGB_BLUE} %3',
        args0: [
          { type: 'input_value', name: 'RED', check: 'Number', align: 'RIGHT' },
          { type: 'input_value', name: 'GREEN', check: 'Number', align: 'RIGHT' },
          { type: 'input_value', name: 'BLUE', check: 'Number', align: 'RIGHT' }
        ],
        inputsInline: true,
        output: 'Colour',
        helpUrl: '%{BKY_COLOUR_RGB_HELPURL}',
        style: 'colour_blocks',
        tooltip: '%{BKY_COLOUR_RGB_TOOLTIP}'
      },
      {
        type: 'colour_blend',
        message0:
          '%{BKY_COLOUR_BLEND_TITLE} %1 %{BKY_COLOUR_BLEND_COLOUR1} %2 %{BKY_COLOUR_BLEND_COLOUR2} %{BKY_COLOUR_BLEND_RATIO} %3',
        args0: [
          { type: 'input_value', name: 'COLOUR1', check: 'Colour', align: 'RIGHT' },
          { type: 'input_value', name: 'COLOUR2', check: 'Colour', align: 'RIGHT' },
          { type: 'input_value', name: 'RATIO', check: 'Number', align: 'RIGHT' }
        ],
        inputsInline: true,
        output: 'Colour',
        helpUrl: '%{BKY_COLOUR_BLEND_HELPURL}',
        style: 'colour_blocks',
        tooltip: '%{BKY_COLOUR_BLEND_TOOLTIP}'
      }
    ]);

    var JS = Blockly.JavaScript;
    var ORDER = JS.ORDER_ATOMIC;
    var ORDER_NONE = JS.ORDER_NONE;
    var ORDER_FUNCTION_CALL = JS.ORDER_FUNCTION_CALL;

    JS.forBlock['colour_picker'] = function (block, generator) {
      var code = generator.quote_(block.getFieldValue('COLOUR'));
      return [code, ORDER];
    };

    JS.forBlock['colour_random'] = function (block, generator) {
      var fn = generator.provideFunction_('colourRandom', [
        'function ' + generator.FUNCTION_NAME_PLACEHOLDER_ + '() {',
        '  var n = Math.floor(Math.random() * 16777216);',
        "  var h = n.toString(16);",
        "  while (h.length < 6) { h = '0' + h; }",
        "  return '#' + h;",
        '}'
      ].join('\n'));
      return [fn + '()', ORDER_FUNCTION_CALL];
    };

    JS.forBlock['colour_rgb'] = function (block, generator) {
      var red = generator.valueToCode(block, 'RED', ORDER_NONE) || '0';
      var green = generator.valueToCode(block, 'GREEN', ORDER_NONE) || '0';
      var blue = generator.valueToCode(block, 'BLUE', ORDER_NONE) || '0';
      var fn = generator.provideFunction_('colourRgb', [
        'function ' + generator.FUNCTION_NAME_PLACEHOLDER_ + '(r, g, b) {',
        '  r = Math.max(Math.min(Math.floor(Number(r)), 100), 0);',
        '  g = Math.max(Math.min(Math.floor(Number(g)), 100), 0);',
        '  b = Math.max(Math.min(Math.floor(Number(b)), 100), 0);',
        "  r = ('0' + (Math.round(r * 2.55)).toString(16)).slice(-2);",
        "  g = ('0' + (Math.round(g * 2.55)).toString(16)).slice(-2);",
        "  b = ('0' + (Math.round(b * 2.55)).toString(16)).slice(-2);",
        "  return '#' + r + g + b;",
        '}'
      ].join('\n'));
      return [fn + '(' + red + ', ' + green + ', ' + blue + ')', ORDER_FUNCTION_CALL];
    };

    JS.forBlock['colour_blend'] = function (block, generator) {
      var c1 = generator.valueToCode(block, 'COLOUR1', ORDER_NONE) || "'#000000'";
      var c2 = generator.valueToCode(block, 'COLOUR2', ORDER_NONE) || "'#000000'";
      var ratio = generator.valueToCode(block, 'RATIO', ORDER_NONE) || '0.5';
      var fn = generator.provideFunction_('colourBlend', [
        'function ' + generator.FUNCTION_NAME_PLACEHOLDER_ + '(c1, c2, ratio) {',
        '  ratio = Math.max(0, Math.min(1, Number(ratio)));',
        "  function hexToRgb(h) {",
        "    h = String(h).replace(/^#/, '');",
        "    if (h.length === 3) { h = h[0]+h[0]+h[1]+h[1]+h[2]+h[2]; }",
        '    return [parseInt(h.slice(0, 2), 16), parseInt(h.slice(2, 4), 16), parseInt(h.slice(4, 6), 16)];',
        '  }',
        '  function rgbToHex(r, g, b) {',
        "    return '#' + [r, g, b].map(function (x) {",
        '      var s = Math.round(x).toString(16);',
        "      return s.length < 2 ? '0' + s : s;",
        '    }).join("");',
        '  }',
        '  var a = hexToRgb(c1), b = hexToRgb(c2);',
        '  return rgbToHex(',
        '    b[0] + ratio * (a[0] - b[0]),',
        '    b[1] + ratio * (a[1] - b[1]),',
        '    b[2] + ratio * (a[2] - b[2])',
        '  );',
        '}'
      ].join('\n'));
      return [fn + '(' + c1 + ', ' + c2 + ', ' + ratio + ')', ORDER_FUNCTION_CALL];
    };
  })();

  var toolbox = {
    kind: 'categoryToolbox',
    contents: [
      {
        kind: 'category',
        name: '%{BKY_LOGICGATE_TRIGGERS_CATEGORY}',
        colour: '0',
        contents: [
          { kind: 'block', type: 'trigger_sms_received' },
          { kind: 'block', type: 'trigger_power_connected' },
          { kind: 'block', type: 'trigger_wifi_connected' },
          {
            kind: 'block',
            type: 'trigger_time_reached',
            fields: { HOUR: 8, MINUTE: 0, REPEAT_DAILY: 'TRUE' }
          },
          { kind: 'block', type: 'trigger_screen_on' },
          { kind: 'block', type: 'trigger_screen_off' },
          { kind: 'block', type: 'trigger_battery_low' },
          { kind: 'block', type: 'trigger_airplane_mode' },
          { kind: 'block', type: 'trigger_headset_plug' },
          { kind: 'block', type: 'trigger_ringer_mode' },
          { kind: 'block', type: 'trigger_bluetooth_connect' }
        ]
      },
      {
        kind: 'category',
        name: 'Logic',
        categorystyle: 'logic_category',
        contents: [
          { kind: 'block', type: 'controls_if' },
          { kind: 'block', type: 'logic_compare' },
          { kind: 'block', type: 'logic_operation' },
          { kind: 'block', type: 'logic_negate' },
          { kind: 'block', type: 'logic_boolean' },
          { kind: 'block', type: 'logic_null' },
          { kind: 'block', type: 'logic_ternary' }
        ]
      },
      {
        kind: 'category',
        name: 'Loops',
        categorystyle: 'loop_category',
        contents: [
          { kind: 'block', type: 'controls_repeat_ext' },
          { kind: 'block', type: 'controls_whileUntil' },
          { kind: 'block', type: 'controls_for' },
          { kind: 'block', type: 'controls_forEach' },
          { kind: 'block', type: 'controls_flow_statements' }
        ]
      },
      {
        kind: 'category',
        name: 'Math',
        categorystyle: 'math_category',
        contents: [
          { kind: 'block', type: 'math_number' },
          { kind: 'block', type: 'math_arithmetic' },
          { kind: 'block', type: 'math_single' },
          { kind: 'block', type: 'math_trig' },
          { kind: 'block', type: 'math_constant' },
          { kind: 'block', type: 'math_number_property' },
          { kind: 'block', type: 'math_round' },
          { kind: 'block', type: 'math_on_list' },
          { kind: 'block', type: 'math_modulo' },
          { kind: 'block', type: 'math_constrain' },
          { kind: 'block', type: 'math_random_int' },
          { kind: 'block', type: 'math_random_float' },
          { kind: 'block', type: 'math_atan2' }
        ]
      },
      {
        kind: 'category',
        name: 'Text',
        categorystyle: 'text_category',
        contents: [
          { kind: 'block', type: 'text' },
          { kind: 'block', type: 'text_join' },
          { kind: 'block', type: 'text_append' },
          { kind: 'block', type: 'text_length' },
          { kind: 'block', type: 'text_isEmpty' },
          { kind: 'block', type: 'text_indexOf' },
          { kind: 'block', type: 'text_charAt' },
          { kind: 'block', type: 'text_getSubstring' },
          { kind: 'block', type: 'text_changeCase' },
          { kind: 'block', type: 'text_trim' },
          { kind: 'block', type: 'text_count' },
          { kind: 'block', type: 'text_replace' },
          { kind: 'block', type: 'text_reverse' },
          { kind: 'block', type: 'text_print' },
          { kind: 'block', type: 'text_prompt_ext' }
        ]
      },
      {
        kind: 'category',
        name: 'Lists',
        categorystyle: 'list_category',
        contents: [
          { kind: 'block', type: 'lists_create_with' },
          { kind: 'block', type: 'lists_repeat' },
          { kind: 'block', type: 'lists_length' },
          { kind: 'block', type: 'lists_isEmpty' },
          { kind: 'block', type: 'lists_indexOf' },
          { kind: 'block', type: 'lists_getIndex' },
          { kind: 'block', type: 'lists_setIndex' },
          { kind: 'block', type: 'lists_getSublist' },
          { kind: 'block', type: 'lists_split' },
          { kind: 'block', type: 'lists_sort' }
        ]
      },
      {
        kind: 'category',
        name: 'Colour',
        categorystyle: 'colour_category',
        contents: [
          { kind: 'block', type: 'colour_picker' },
          { kind: 'block', type: 'colour_random' },
          { kind: 'block', type: 'colour_rgb' },
          { kind: 'block', type: 'colour_blend' }
        ]
      },
      {
        kind: 'category',
        name: '%{BKY_LOGICGATE_DEVICE_CATEGORY}',
        categorystyle: 'loop_category',
        contents: [
          {
            kind: 'block',
            type: 'logicgate_show_notification',
            inputs: {
              MSG: { shadow: { type: 'text', fields: { TEXT: '' } } }
            }
          },
          {
            kind: 'block',
            type: 'logicgate_vibrate',
            inputs: {
              MS: { shadow: { type: 'math_number', fields: { NUM: 200 } } }
            }
          },
          { kind: 'block', type: 'logicgate_battery_level' },
          {
            kind: 'block',
            type: 'logicgate_show_toast',
            inputs: {
              MSG: { shadow: { type: 'text', fields: { TEXT: '' } } }
            }
          },
          {
            kind: 'block',
            type: 'logicgate_set_flashlight',
            inputs: {
              ON: { shadow: { type: 'logic_boolean', fields: { BOOL: 'FALSE' } } }
            }
          },
          {
            kind: 'block',
            type: 'logicgate_set_media_volume',
            inputs: {
              PERCENT: { shadow: { type: 'math_number', fields: { NUM: 50 } } }
            }
          },
          { kind: 'block', type: 'logicgate_is_wifi_connected' }
        ]
      },
      {
        kind: 'category',
        name: 'Variables',
        categorystyle: 'variable_category',
        custom: 'VARIABLE'
      },
      {
        kind: 'category',
        name: 'Functions',
        categorystyle: 'procedure_category',
        custom: 'PROCEDURE'
      }
    ]
  };

  var workspace = Blockly.inject(blocklyDiv, {
    toolbox: toolbox,
    media: 'lib/media/',
    hasSounds: false,
    rtl: rtl,
    grid: {
      spacing: 20,
      length: 3,
      colour: '#ccc',
      snap: true
    },
    zoom: {
      controls: true,
      wheel: true,
      startScale: 1.0,
      maxScale: 3,
      minScale: 0.3,
      scaleSpeed: 1.2
    },
    trashcan: true
  });

  window.LogicGateEditor = {
    loadXml: function (xmlText) {
      try {
        if (!xmlText || !String(xmlText).trim()) {
          return JSON.stringify({ ok: true });
        }
        workspace.clear();
        var dom = Blockly.utils.xml.textToDom(String(xmlText));
        Blockly.Xml.domToWorkspace(dom, workspace);
        Blockly.svgResize(workspace);
        return JSON.stringify({ ok: true });
      } catch (e) {
        return JSON.stringify({ ok: false, error: String(e) });
      }
    },
    getXml: function () {
      try {
        var dom = Blockly.Xml.workspaceToDom(workspace);
        var text = Blockly.Xml.domToText(dom);
        return JSON.stringify({ ok: true, xml: text });
      } catch (e) {
        return JSON.stringify({ ok: false, error: String(e) });
      }
    },
    getJs: function () {
      try {
        var code = Blockly.JavaScript.workspaceToCode(workspace) || '';
        return JSON.stringify({ ok: true, js: code });
      } catch (e) {
        return JSON.stringify({ ok: false, error: String(e) });
      }
    },
    getSavePayload: function () {
      try {
        var dom = Blockly.Xml.workspaceToDom(workspace);
        var text = Blockly.Xml.domToText(dom);
        var code = Blockly.JavaScript.workspaceToCode(workspace) || '';
        var tt = { enabled: false, hour: 0, minute: 0, repeatDaily: false };
        var blocks = workspace.getAllBlocks(false);
        for (var i = 0; i < blocks.length; i++) {
          if (blocks[i].type === 'trigger_time_reached') {
            var h = parseInt(blocks[i].getFieldValue('HOUR'), 10);
            var m = parseInt(blocks[i].getFieldValue('MINUTE'), 10);
            tt.enabled = true;
            tt.hour = Math.max(0, Math.min(23, isNaN(h) ? 0 : h));
            tt.minute = Math.max(0, Math.min(59, isNaN(m) ? 0 : m));
            tt.repeatDaily = blocks[i].getFieldValue('REPEAT_DAILY') === 'TRUE';
            break;
          }
        }
        return JSON.stringify({ ok: true, xml: text, js: code, timeTrigger: tt });
      } catch (e) {
        return JSON.stringify({ ok: false, error: String(e) });
      }
    }
  };

  window.addEventListener('resize', function () {
    Blockly.svgResize(workspace);
  });
  setTimeout(function () {
    Blockly.svgResize(workspace);
  }, 0);
})();
