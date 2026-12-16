package com.owake.alarm.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.util.Log
import com.owake.alarm.OwakeApp
import com.owake.alarm.data.MissionType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File

/**
 * Debug-only ADB benchmark receiver:
 * adb shell am broadcast -n com.owake.alarm/.debug.VisionTestReceiver \
 *   -a com.owake.alarm.ACTION_BENCHMARK_VISION \
 *   --es image_path /sdcard/Download/owake_test/sink.jpg \
 *   --es mission SCAN_ITEM --es item Sink --es model fastvlm-0.5b
 */
class VisionTestReceiver : BroadcastReceiver() {

    companion object {
        private const val TAG = "OWAKE_VISION_BENCH"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val imagePath = intent.getStringExtra("image_path") ?: return
        val missionName = intent.getStringExtra("mission") ?: "SCAN_ITEM"
        val itemName = intent.getStringExtra("item")
        val modelId = intent.getStringExtra("model") ?: "fastvlm-0.5b"
        val preferGpu = intent.getBooleanExtra("gpu", true)
        val unloadAfter = intent.getBooleanExtra("unload", false)

        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = OwakeApp.get(context)
                app.modelDownloadManager.refreshStates()
                val file = File(imagePath)
                if (!file.exists()) {
                    Log.e(TAG, "RESULT image=$imagePath error=FILE_NOT_FOUND")
                    return@launch
                }
                val bmp = BitmapFactory.decodeFile(file.absolutePath)
                if (bmp == null) {
                    Log.e(TAG, "RESULT image=$imagePath error=DECODE_FAILED")
                    return@launch
                }
                val mission = runCatching { MissionType.valueOf(missionName) }.getOrDefault(MissionType.SCAN_ITEM)
                val verdict = app.visionEngine.verifyMissionImage(
                    bitmap = bmp,
                    missionType = mission,
                    targetItemName = itemName,
                    modelId = modelId,
                    preferGpu = preferGpu,
                )
                bmp.recycle()
                Log.i(
                    TAG,
                    "RESULT image=${file.name} mission=$mission target=${itemName ?: "bed"} " +
                        "model=$modelId passed=${verdict.passed} latencyMs=${verdict.latencyMs} " +
                        "reason=\"${verdict.reason}\" raw=\"${verdict.rawOutput.replace("\n", " ")}\"",
                )
                if (unloadAfter) {
                    app.visionEngine.unloadAsync()
                }
            } catch (t: Throwable) {
                Log.e(TAG, "RESULT image=$imagePath error=${t.message}", t)
            } finally {
                pending.finish()
            }
        }
    }
}
