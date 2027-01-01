package io.legado.app.spike

import android.os.Bundle
import android.util.Log
import androidx.appcompat.app.AppCompatActivity
import io.legado.app.R
import io.legado.app.databinding.ActivitySpikeBinding
import io.legado.app.spike.data.SpikeItem

/**
 * 验证 AppCompat + ViewBinding 在同一 module（namespace io.legado.app）下可用，
 * 且 `io.legado.app.R` 可正常解析。
 *
 * Step 0 运行冒烟，Step 1 清理：额外验证 Room 建表 + 写 + 读，
 * 结果落 logcat（TAG = LegadoSpike）并回显到页面 TextView。
 */
class SpikeActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Log.i(TAG, "ACTIVITY_ON_CREATE")

        val binding = ActivitySpikeBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.spikeText.text = getString(R.string.spike_app_name)

        // Step 0 运行冒烟，Step 1 清理：Room 读写必须离开主线程
        Thread {
            try {
                val db = SpikeDbFactory.open(applicationContext)
                val dao = db.spikeDao()
                val id = System.currentTimeMillis()
                dao.insert(SpikeItem(id = id, title = "spike-runtime-$id"))
                val rows = dao.all()
                Log.i(
                    TAG,
                    "ROOM_OK count=" + rows.size +
                        " last=" + rows.lastOrNull()?.title +
                        " db=" + applicationContext.getDatabasePath("spike.db").absolutePath
                )
                runOnUiThread {
                    binding.spikeText.text =
                        getString(R.string.spike_app_name) + "\nSPIKE_OK rows=" + rows.size
                }
                // 不关库：本 Activity 退出即进程回收，Step 1 整体清理
            } catch (t: Throwable) {
                Log.e(TAG, "ROOM_FAIL", t)
                runOnUiThread {
                    binding.spikeText.text = "SPIKE_FAIL " + t.javaClass.simpleName
                }
            }
        }.start()
    }

    companion object {
        /** 约定 logcat TAG，供模拟器侧 `adb logcat -s LegadoSpike` 抓取 */
        private const val TAG = "LegadoSpike"
    }
}
