/**
 * LogicGate custom blocks → Android JavascriptInterface (LogicGate.*).
 * Loads after lib/msg and javascript_compressed; app.js applies theme at inject.
 */
(function () {
  var LG = window.LogicGateBlockly && window.LogicGateBlockly.blocklyMsg;
  if (LG && typeof Blockly !== 'undefined' && Blockly.Msg) {
    Object.keys(LG).forEach(function (k) {
      Blockly.Msg[k] = LG[k];
    });
  }

  // Blocks use built-in `loop_blocks` / toolbox uses `loop_category` (same green as Loops).

  Blockly.defineBlocksWithJsonArray([
    {
      type: 'logicgate_show_notification',
      message0: '%{BKY_LOGICGATE_SHOW_NOTIFICATION}',
      args0: [{ type: 'input_value', name: 'MSG', check: 'String' }],
      previousStatement: null,
      nextStatement: null,
      style: 'loop_blocks',
      tooltip: '%{BKY_LOGICGATE_SHOW_NOTIFICATION_TOOLTIP}',
      helpUrl: 'https://developer.android.com/guide/topics/ui/notifications'
    },
    {
      type: 'logicgate_vibrate',
      message0: '%{BKY_LOGICGATE_VIBRATE}',
      args0: [{ type: 'input_value', name: 'MS', check: 'Number', align: 'RIGHT' }],
      previousStatement: null,
      nextStatement: null,
      style: 'loop_blocks',
      tooltip: '%{BKY_LOGICGATE_VIBRATE_TOOLTIP}',
      helpUrl: 'https://developer.android.com/reference/android/os/Vibrator'
    },
    {
      type: 'logicgate_battery_level',
      message0: '%{BKY_LOGICGATE_BATTERY_LEVEL}',
      output: 'Number',
      style: 'loop_blocks',
      tooltip: '%{BKY_LOGICGATE_BATTERY_LEVEL_TOOLTIP}',
      helpUrl: 'https://developer.android.com/reference/android/os/BatteryManager'
    },
    {
      type: 'logicgate_show_toast',
      message0: '%{BKY_LOGICGATE_SHOW_TOAST}',
      args0: [{ type: 'input_value', name: 'MSG', check: 'String' }],
      previousStatement: null,
      nextStatement: null,
      colour: 120,
      tooltip: '%{BKY_LOGICGATE_SHOW_TOAST_TOOLTIP}',
      helpUrl: 'https://developer.android.com/reference/android/widget/Toast'
    },
    {
      type: 'logicgate_set_flashlight',
      message0: '%{BKY_LOGICGATE_SET_FLASHLIGHT}',
      args0: [{ type: 'input_value', name: 'ON', check: 'Boolean', align: 'RIGHT' }],
      previousStatement: null,
      nextStatement: null,
      colour: 120,
      tooltip: '%{BKY_LOGICGATE_SET_FLASHLIGHT_TOOLTIP}',
      helpUrl: 'https://developer.android.com/reference/android/hardware/camera2/CameraManager'
    },
    {
      type: 'logicgate_set_media_volume',
      message0: '%{BKY_LOGICGATE_SET_MEDIA_VOLUME}',
      args0: [{ type: 'input_value', name: 'PERCENT', check: 'Number', align: 'RIGHT' }],
      previousStatement: null,
      nextStatement: null,
      colour: 120,
      tooltip: '%{BKY_LOGICGATE_SET_MEDIA_VOLUME_TOOLTIP}',
      helpUrl: 'https://developer.android.com/reference/android/media/AudioManager'
    },
    {
      type: 'logicgate_is_wifi_connected',
      message0: '%{BKY_LOGICGATE_IS_WIFI_CONNECTED}',
      output: 'Boolean',
      colour: 210,
      tooltip: '%{BKY_LOGICGATE_IS_WIFI_CONNECTED_TOOLTIP}',
      helpUrl: 'https://developer.android.com/reference/android/net/NetworkCapabilities'
    }
  ]);

  Blockly.Blocks['trigger_sms_received'] = {
    init: function () {
      this.appendDummyInput().appendField(
        Blockly.Msg.LOGICGATE_TRIGGER_SMS_RECEIVED || 'when SMS received'
      );
      this.appendStatementInput('DO').appendField(
        Blockly.Msg.LOGICGATE_TRIGGER_DO || 'then'
      );
      this.setPreviousStatement(false);
      this.setNextStatement(false);
      this.setColour(0);
      this.setTooltip(Blockly.Msg.LOGICGATE_TRIGGER_SMS_RECEIVED_TOOLTIP || '');
      this.setHelpUrl('https://developer.android.com/reference/android/provider/Telephony.Sms.Intents');
    }
  };

  Blockly.Blocks['trigger_power_connected'] = {
    init: function () {
      this.appendDummyInput().appendField(
        Blockly.Msg.LOGICGATE_TRIGGER_POWER_CONNECTED || 'when charger connected'
      );
      this.appendStatementInput('DO').appendField(
        Blockly.Msg.LOGICGATE_TRIGGER_DO || 'then'
      );
      this.setPreviousStatement(false);
      this.setNextStatement(false);
      this.setColour(0);
      this.setTooltip(Blockly.Msg.LOGICGATE_TRIGGER_POWER_CONNECTED_TOOLTIP || '');
      this.setHelpUrl('https://developer.android.com/reference/android/content/Intent#ACTION_POWER_CONNECTED');
    }
  };

  Blockly.Blocks['trigger_wifi_connected'] = {
    init: function () {
      this.appendDummyInput().appendField(
        Blockly.Msg.LOGICGATE_TRIGGER_WIFI_CONNECTED || 'when Wi‑Fi connects'
      );
      this.appendStatementInput('DO').appendField(
        Blockly.Msg.LOGICGATE_TRIGGER_DO || 'then'
      );
      this.setPreviousStatement(false);
      this.setNextStatement(false);
      this.setColour(0);
      this.setTooltip(Blockly.Msg.LOGICGATE_TRIGGER_WIFI_CONNECTED_TOOLTIP || '');
      this.setHelpUrl('https://developer.android.com/reference/android/net/ConnectivityManager.NetworkCallback');
    }
  };

  Blockly.Blocks['trigger_time_reached'] = {
    init: function () {
      this.appendDummyInput()
        .appendField(Blockly.Msg.LOGICGATE_TRIGGER_TIME_REACHED || 'at')
        .appendField(new Blockly.FieldNumber(8, 0, 23, 1), 'HOUR')
        .appendField(':')
        .appendField(new Blockly.FieldNumber(0, 0, 59, 1), 'MINUTE')
        .appendField(Blockly.Msg.LOGICGATE_TRIGGER_TIME_LOCAL || '(local time)');
      this.appendDummyInput()
        .appendField(Blockly.Msg.LOGICGATE_TRIGGER_TIME_REPEAT || 'repeat daily')
        .appendField(new Blockly.FieldCheckbox('TRUE'), 'REPEAT_DAILY');
      this.appendStatementInput('DO').appendField(
        Blockly.Msg.LOGICGATE_TRIGGER_DO || 'then'
      );
      this.setPreviousStatement(false);
      this.setNextStatement(false);
      this.setColour(0);
      this.setTooltip(Blockly.Msg.LOGICGATE_TRIGGER_TIME_REACHED_TOOLTIP || '');
      this.setHelpUrl('https://developer.android.com/reference/android/app/AlarmManager');
    }
  };

  function logicGateDefineCBlockTrigger(type, labelMsgKey, tooltipMsgKey, helpUrl) {
    Blockly.Blocks[type] = {
      init: function () {
        this.appendDummyInput().appendField(Blockly.Msg[labelMsgKey] || type);
        this.appendStatementInput('DO').appendField(
          Blockly.Msg.LOGICGATE_TRIGGER_DO || 'then'
        );
        this.setPreviousStatement(false);
        this.setNextStatement(false);
        this.setColour(0);
        this.setTooltip(Blockly.Msg[tooltipMsgKey] || '');
        this.setHelpUrl(helpUrl);
      }
    };
  }

  logicGateDefineCBlockTrigger(
    'trigger_screen_on',
    'LOGICGATE_TRIGGER_SCREEN_ON',
    'LOGICGATE_TRIGGER_SCREEN_ON_TOOLTIP',
    'https://developer.android.com/reference/android/content/Intent#ACTION_SCREEN_ON'
  );
  logicGateDefineCBlockTrigger(
    'trigger_screen_off',
    'LOGICGATE_TRIGGER_SCREEN_OFF',
    'LOGICGATE_TRIGGER_SCREEN_OFF_TOOLTIP',
    'https://developer.android.com/reference/android/content/Intent#ACTION_SCREEN_OFF'
  );
  logicGateDefineCBlockTrigger(
    'trigger_battery_low',
    'LOGICGATE_TRIGGER_BATTERY_LOW',
    'LOGICGATE_TRIGGER_BATTERY_LOW_TOOLTIP',
    'https://developer.android.com/reference/android/content/Intent#ACTION_BATTERY_LOW'
  );
  logicGateDefineCBlockTrigger(
    'trigger_airplane_mode',
    'LOGICGATE_TRIGGER_AIRPLANE_MODE',
    'LOGICGATE_TRIGGER_AIRPLANE_MODE_TOOLTIP',
    'https://developer.android.com/reference/android/content/Intent#ACTION_AIRPLANE_MODE_CHANGED'
  );
  logicGateDefineCBlockTrigger(
    'trigger_headset_plug',
    'LOGICGATE_TRIGGER_HEADSET_PLUG',
    'LOGICGATE_TRIGGER_HEADSET_PLUG_TOOLTIP',
    'https://developer.android.com/reference/android/content/Intent#ACTION_HEADSET_PLUG'
  );
  logicGateDefineCBlockTrigger(
    'trigger_ringer_mode',
    'LOGICGATE_TRIGGER_RINGER_MODE',
    'LOGICGATE_TRIGGER_RINGER_MODE_TOOLTIP',
    'https://developer.android.com/reference/android/media/AudioManager#RINGER_MODE_CHANGED_ACTION'
  );
  logicGateDefineCBlockTrigger(
    'trigger_bluetooth_connect',
    'LOGICGATE_TRIGGER_BLUETOOTH_CONNECT',
    'LOGICGATE_TRIGGER_BLUETOOTH_CONNECT_TOOLTIP',
    'https://developer.android.com/reference/android/bluetooth/BluetoothDevice#ACTION_ACL_CONNECTED'
  );

  var JS = Blockly.JavaScript;
  if (!JS || !JS.forBlock) {
    return;
  }
  var ORDER_NONE = JS.ORDER_NONE;
  var ORDER_FUNCTION_CALL = JS.ORDER_FUNCTION_CALL;

  JS.forBlock['logicgate_show_notification'] = function (block, generator) {
    var msg = generator.valueToCode(block, 'MSG', ORDER_NONE) || "''";
    return 'LogicGate.showNotification(' + msg + ');\n';
  };

  JS.forBlock['logicgate_vibrate'] = function (block, generator) {
    var ms = generator.valueToCode(block, 'MS', ORDER_NONE) || '0';
    return 'LogicGate.vibrateDevice(' + ms + ');\n';
  };

  JS.forBlock['logicgate_battery_level'] = function (block, generator) {
    return ['LogicGate.getBatteryLevel()', ORDER_FUNCTION_CALL];
  };

  JS.forBlock['logicgate_show_toast'] = function (block, generator) {
    var msg = generator.valueToCode(block, 'MSG', ORDER_NONE) || "''";
    return 'LogicGate.showToast(' + msg + ');\n';
  };

  JS.forBlock['logicgate_set_flashlight'] = function (block, generator) {
    var on = generator.valueToCode(block, 'ON', ORDER_NONE) || 'false';
    return 'LogicGate.setFlashlight(' + on + ');\n';
  };

  JS.forBlock['logicgate_set_media_volume'] = function (block, generator) {
    var pct = generator.valueToCode(block, 'PERCENT', ORDER_NONE) || '0';
    return 'LogicGate.setMediaVolume(' + pct + ');\n';
  };

  JS.forBlock['logicgate_is_wifi_connected'] = function (block, generator) {
    return ['LogicGate.isWifiConnected()', ORDER_FUNCTION_CALL];
  };

  JS.forBlock['trigger_sms_received'] = function (block, generator) {
    var branch = generator.statementToCode(block, 'DO') || '';
    return 'function onTriggerSms() {\n' + branch + '}\n';
  };

  JS.forBlock['trigger_power_connected'] = function (block, generator) {
    var branch = generator.statementToCode(block, 'DO') || '';
    return 'function onTriggerPowerConnected() {\n' + branch + '}\n';
  };

  JS.forBlock['trigger_wifi_connected'] = function (block, generator) {
    var branch = generator.statementToCode(block, 'DO') || '';
    return 'function onTriggerWifi() {\n' + branch + '}\n';
  };

  JS.forBlock['trigger_time_reached'] = function (block, generator) {
    var branch = generator.statementToCode(block, 'DO') || '';
    return 'function onTriggerTime() {\n' + branch + '}\n';
  };

  function logicGateTriggerDoWrapper(globalName) {
    return function (block, generator) {
      var branch = generator.statementToCode(block, 'DO') || '';
      return 'function ' + globalName + '() {\n' + branch + '}\n';
    };
  }

  JS.forBlock['trigger_screen_on'] = logicGateTriggerDoWrapper('onTriggerScreenOn');
  JS.forBlock['trigger_screen_off'] = logicGateTriggerDoWrapper('onTriggerScreenOff');
  JS.forBlock['trigger_battery_low'] = logicGateTriggerDoWrapper('onTriggerBatteryLow');
  JS.forBlock['trigger_airplane_mode'] = logicGateTriggerDoWrapper('onTriggerAirplaneMode');
  JS.forBlock['trigger_headset_plug'] = logicGateTriggerDoWrapper('onTriggerHeadsetPlug');
  JS.forBlock['trigger_ringer_mode'] = logicGateTriggerDoWrapper('onTriggerRingerMode');
  JS.forBlock['trigger_bluetooth_connect'] = logicGateTriggerDoWrapper('onTriggerBluetoothConnect');
})();
