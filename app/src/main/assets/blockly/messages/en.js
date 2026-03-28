window.LogicGateBlockly = window.LogicGateBlockly || {};
window.LogicGateBlockly.lang = 'en';
window.LogicGateBlockly.messages = {
  generateJs: 'Log generated JS',
  bridgeMissing: 'Native bridge is not available.'
};
/** Merged into Blockly.Msg by custom_blocks.js (block + toolbox category labels). */
window.LogicGateBlockly.blocklyMsg = {
  LOGICGATE_TRIGGERS_CATEGORY: 'Triggers',
  LOGICGATE_TRIGGER_SMS_RECEIVED: 'when new SMS is received',
  LOGICGATE_TRIGGER_SMS_RECEIVED_TOOLTIP:
    'Place action blocks inside. Runs them when an SMS arrives (needs SMS permission).',
  LOGICGATE_TRIGGER_POWER_CONNECTED: 'when charger is connected',
  LOGICGATE_TRIGGER_POWER_CONNECTED_TOOLTIP:
    'Place action blocks inside. Runs when USB or AC power is plugged in (ACTION_POWER_CONNECTED).',
  LOGICGATE_TRIGGER_WIFI_CONNECTED: 'when Wi‑Fi connects',
  LOGICGATE_TRIGGER_WIFI_CONNECTED_TOOLTIP:
    'Place action blocks inside. Runs when a Wi‑Fi network becomes available (NetworkCallback).',
  LOGICGATE_TRIGGER_TIME_REACHED: 'when clock reaches',
  LOGICGATE_TRIGGER_TIME_LOCAL: '(device local time)',
  LOGICGATE_TRIGGER_TIME_REPEAT: 'repeat next day',
  LOGICGATE_TRIGGER_TIME_REACHED_TOOLTIP:
    'Runs at the chosen local time while this process is playing. Uncheck “repeat” for a single next occurrence. Needs exact-alarm permission on Android 12+ for best accuracy.',
  LOGICGATE_TRIGGER_DO: 'then',
  LOGICGATE_TRIGGER_SCREEN_ON: 'when screen turns on',
  LOGICGATE_TRIGGER_SCREEN_ON_TOOLTIP:
    'Put action blocks inside. Runs when the display is powered on (ACTION_SCREEN_ON).',
  LOGICGATE_TRIGGER_SCREEN_OFF: 'when screen turns off',
  LOGICGATE_TRIGGER_SCREEN_OFF_TOOLTIP:
    'Put action blocks inside. Runs when the display is powered off (ACTION_SCREEN_OFF).',
  LOGICGATE_TRIGGER_BATTERY_LOW: 'when battery is low (under ~15%)',
  LOGICGATE_TRIGGER_BATTERY_LOW_TOOLTIP:
    'Put action blocks inside. Runs when the system reports low battery (ACTION_BATTERY_LOW).',
  LOGICGATE_TRIGGER_AIRPLANE_MODE: 'when airplane mode changes',
  LOGICGATE_TRIGGER_AIRPLANE_MODE_TOOLTIP:
    'Put action blocks inside. Runs when airplane mode is turned on or off.',
  LOGICGATE_TRIGGER_HEADSET_PLUG: 'when wired headset is plugged or unplugged',
  LOGICGATE_TRIGGER_HEADSET_PLUG_TOOLTIP:
    'Put action blocks inside. Runs on headset jack connect/disconnect (ACTION_HEADSET_PLUG).',
  LOGICGATE_TRIGGER_RINGER_MODE: 'when ringer / silent mode changes',
  LOGICGATE_TRIGGER_RINGER_MODE_TOOLTIP:
    'Put action blocks inside. Runs when ring/vibrate/silent mode changes.',
  LOGICGATE_TRIGGER_BLUETOOTH_CONNECT: 'when a Bluetooth device connects',
  LOGICGATE_TRIGGER_BLUETOOTH_CONNECT_TOOLTIP:
    'Put action blocks inside. Runs when a Bluetooth ACL connection is established (may need Bluetooth permission on Android 12+).',
  LOGICGATE_DEVICE_CATEGORY: 'Device',
  LOGICGATE_SHOW_NOTIFICATION: 'show notification %1',
  LOGICGATE_SHOW_NOTIFICATION_TOOLTIP: 'Shows a system notification with this text.',
  LOGICGATE_VIBRATE: 'vibrate for %1 ms',
  LOGICGATE_VIBRATE_TOOLTIP: 'Vibrates the device (1–60000 ms).',
  LOGICGATE_BATTERY_LEVEL: 'get battery level',
  LOGICGATE_BATTERY_LEVEL_TOOLTIP: 'Returns battery charge from 0 (empty) to 100 (full).',
  LOGICGATE_SHOW_TOAST: 'show toast %1',
  LOGICGATE_SHOW_TOAST_TOOLTIP: 'Shows a short pop-up message on the screen.',
  LOGICGATE_SET_FLASHLIGHT: 'set flashlight to %1',
  LOGICGATE_SET_FLASHLIGHT_TOOLTIP: 'Turns the camera LED torch on or off (if the device has one).',
  LOGICGATE_SET_MEDIA_VOLUME: 'set media volume to %1',
  LOGICGATE_SET_MEDIA_VOLUME_TOOLTIP: 'Sets music / media volume from 0 to 100 (percent of the device maximum).',
  LOGICGATE_IS_WIFI_CONNECTED: 'is Wi‑Fi connected?',
  LOGICGATE_IS_WIFI_CONNECTED_TOOLTIP: 'True if the device is currently using a Wi‑Fi network.'
};
