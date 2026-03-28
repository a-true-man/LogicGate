package iam699030.gmail.logicgate.bridge

import androidx.annotation.Keep
import org.json.JSONObject

/**
 * Shape of JSON returned from Blockly [LogicGateEditor] helpers in the WebView (mirrors JS object).
 */
@Keep
data class TimeTriggerSavePayload(
    val enabled: Boolean,
    val hour: Int,
    val minute: Int,
    val repeatDaily: Boolean
)

@Keep
data class JsEditorPayload(
    val ok: Boolean,
    val xml: String? = null,
    val js: String? = null,
    val timeTrigger: TimeTriggerSavePayload? = null,
    val error: String? = null
) {
    companion object {
        fun fromJsonObject(o: JSONObject): JsEditorPayload {
            val ttObj = o.optJSONObject("timeTrigger")
            val tt = if (ttObj != null) {
                TimeTriggerSavePayload(
                    enabled = ttObj.optBoolean("enabled"),
                    hour = ttObj.optInt("hour", 0).coerceIn(0, 23),
                    minute = ttObj.optInt("minute", 0).coerceIn(0, 59),
                    repeatDaily = ttObj.optBoolean("repeatDaily")
                )
            } else {
                null
            }
            return JsEditorPayload(
                ok = o.optBoolean("ok", false),
                xml = o.optString("xml", "").takeIf { it.isNotEmpty() },
                js = o.optString("js", "").takeIf { it.isNotEmpty() },
                timeTrigger = tt,
                error = o.optString("error", "").takeIf { it.isNotEmpty() }
            )
        }
    }
}
