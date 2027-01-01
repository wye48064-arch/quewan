package io.legado.app.spike

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import io.legado.app.R
import io.legado.app.databinding.ActivitySpikeBinding

/**
 * 验证 AppCompat + ViewBinding 在同一 module（namespace io.legado.app）下可用，
 * 且 `io.legado.app.R` 可正常解析。
 */
class SpikeActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val binding = ActivitySpikeBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.spikeText.text = getString(R.string.spike_app_name)
    }
}
