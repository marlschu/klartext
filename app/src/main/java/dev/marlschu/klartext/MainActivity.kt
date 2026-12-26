package dev.marlschu.klartext

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

/**
 * Setup screen: download or import the local model once, then the app works
 * completely offline.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var status: TextView
    private lateinit var progress: ProgressBar
    private lateinit var progressLabel: TextView

    private val pickModel = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri ?: return@registerForActivityResult
        lifecycleScope.launch {
            setStatus("Importing modelâ¦")
            try {
                ModelManager.import(this@MainActivity, uri)
                Toast.makeText(this@MainActivity, "Model imported", Toast.LENGTH_SHORT).show()
                refresh()
            } catch (t: Throwable) {
                setStatus("Import failed: ${t.message}")
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        status = findViewById(R.id.status)
        progress = findViewById(R.id.progress)
        progressLabel = findViewById(R.id.progressLabel)

        findViewById<Button>(R.id.btnDownload).setOnClickListener { showDownloadUi() }
        findViewById<Button>(R.id.btnImport).setOnClickListener {
            pickModel.launch(arrayOf("*/*"))
        }
        findViewById<Button>(R.id.btnSettings).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        findViewById<Button>(R.id.btnTest).setOnClickListener { testModel() }

        refresh()
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        val has = ModelManager.hasModel(this)
        status.text = if (has) {
            getString(R.string.model_ready)
        } else {
            getString(R.string.no_model)
        }
        progress.visibility = android.view.View.GONE
        progressLabel.visibility = android.view.View.GONE
        findViewById<Button>(R.id.btnTest).isEnabled = has
    }

    private fun showDownloadUi() {
        val input = android.widget.EditText(this).apply {
            hint = getString(R.string.model_url_hint)
            setText(Prefs.modelUrl)
            setSingleLine()
        }
        val wrap = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val pad = (16 * resources.displayMetrics.density).toInt()
            setPadding(pad, pad, pad, 0)
            addView(input)
        }
        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle(R.string.download_model)
            .setView(wrap)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                val url = input.text.toString().trim()
                if (url.isEmpty()) return@setPositiveButton
                Prefs.modelUrl = url
                download(url)
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun download(url: String) {
        lifecycleScope.launch {
            setStatus("Downloading modelâ¦")
            progress.visibility = android.view.View.VISIBLE
            progressLabel.visibility = android.view.View.VISIBLE
            try {
                ModelManager.download(this@MainActivity, url) { pct ->
                    runOnUiThread {
                        progress.progress = pct
                        progressLabel.text = "$pct%"
                    }
                }
                Toast.makeText(this@MainActivity, "Model downloaded", Toast.LENGTH_SHORT).show()
                refresh()
            } catch (t: Throwable) {
                setStatus("Download failed: ${t.message}")
            }
        }
    }

    private fun testModel() {
        lifecycleScope.launch {
            setStatus("Loading modelâ¦")
            try {
                LlmEngine.ensureLoaded(this@MainActivity)
                setStatus("Generatingâ¦")
                val sb = StringBuilder()
                LlmEngine.generate("Say hello in one short sentence.").collect { s -> sb.append(s) }
                setStatus("Model says: $sb")
            } catch (t: Throwable) {
                setStatus("Error: ${t.message}")
            }
        }
    }

    private fun setStatus(text: String) {
        runOnUiThread { status.text = text }
    }
}
