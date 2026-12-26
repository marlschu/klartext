package dev.marlschu.klartext

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

/**
 * The popup that opens from Android's text-selection menu ("KlarText").
 * Offers: Translate, Fix grammar & punctuation, Explain, Rephrase,
 * all running fully on-device via a local Gemma model.
 */
class ProcessTextActivity : AppCompatActivity() {

    private var selectedText: String = ""
    private var readOnly: Boolean = false
    private var resultText: String = ""
    private var job: Job? = null

    private lateinit var chips: LinearLayout
    private lateinit var resultView: TextView
    private lateinit var progress: TextView
    private lateinit var copyBtn: Button
    private lateinit var replaceBtn: Button
    private lateinit var langSpinner: Spinner
    private lateinit var inputPreview: TextView

    private val languages = listOf(
        "German", "English", "French", "Spanish", "Italian", "Portuguese",
        "Dutch", "Polish", "Turkish", "Russian", "Arabic", "Hindi",
        "Chinese", "Japanese", "Korean"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_popup)

        selectedText = intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString().orEmpty()
        readOnly = intent.getBooleanExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, false)

        chips = findViewById(R.id.chips)
        resultView = findViewById(R.id.result)
        progress = findViewById(R.id.progress)
        copyBtn = findViewById(R.id.btnCopy)
        replaceBtn = findViewById(R.id.btnReplace)
        langSpinner = findViewById(R.id.langSpinner)
        inputPreview = findViewById(R.id.inputPreview)

        inputPreview.text = if (selectedText.length > 300) {
            selectedText.take(300) + "â¦"
        } else selectedText

        langSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, languages)
        langSpinner.setSelection(languages.indexOf(Prefs.targetLanguage).coerceAtLeast(0))
        langSpinner.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: android.widget.AdapterView<*>?, v: View?, pos: Int, id: Long) {
                Prefs.targetLanguage = languages[pos]
            }
            override fun onNothingSelected(p: android.widget.AdapterView<*>?) {}
        }

        if (selectedText.isBlank()) {
            progress.text = getString(R.string.no_text)
            progress.visibility = View.VISIBLE
            chips.visibility = View.GONE
            return
        }

        if (!ModelManager.hasModel(this)) {
            progress.text = getString(R.string.no_model_popup)
            progress.visibility = View.VISIBLE
            chips.visibility = View.GONE
            return
        }

        findViewById<Button>(R.id.btnTranslate).setOnClickListener { run(Prompts.Action.TRANSLATE) }
        findViewById<Button>(R.id.btnFix).setOnClickListener { run(Prompts.Action.FIX) }
        findViewById<Button>(R.id.btnExplain).setOnClickListener { run(Prompts.Action.EXPLAIN) }
        findViewById<Button>(R.id.btnRewrite).setOnClickListener { run(Prompts.Action.REWRITE) }

        copyBtn.setOnClickListener {
            val cm = getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager
            cm.setPrimaryClip(android.content.ClipData.newPlainText("KlarText", resultText))
            Toast.makeText(this, getString(R.string.copied), Toast.LENGTH_SHORT).show()
        }
        replaceBtn.setOnClickListener {
            setResult(RESULT_OK, Intent().putExtra(Intent.EXTRA_PROCESS_TEXT, resultText))
            finish()
        }
        replaceBtn.visibility = if (readOnly) View.GONE else View.VISIBLE
    }

    private fun run(action: Prompts.Action) {
        job?.cancel()
        val prompt = Prompts.prompt(action, selectedText, Prefs.targetLanguage)

        resultView.text = ""
        resultText = ""
        progress.visibility = View.VISIBLE
        progress.text = getString(R.string.loading)
        setBusy(true)

        job = lifecycleScope.launch {
            try {
                LlmEngine.ensureLoaded(this@ProcessTextActivity)
                progress.text = getString(R.string.thinking)
                LlmEngine.generate(prompt).collect { s ->
                    resultText += s
                    resultView.text = resultText
                    findViewById<ScrollView>(R.id.resultScroll)?.scrollTo(0, Int.MAX_VALUE)
                }
                onDone()
            } catch (t: Throwable) {
                progress.text = getString(R.string.error, t.message ?: "unknown")
                setBusy(false)
            }
        }
    }

    private fun onDone() {
        progress.visibility = View.GONE
        setBusy(false)
        val hasResult = resultText.isNotBlank()
        copyBtn.visibility = if (hasResult) View.VISIBLE else View.GONE
        if (hasResult && !readOnly) replaceBtn.visibility = View.VISIBLE
    }

    private fun setBusy(busy: Boolean) {
        for (i in 0 until chips.childCount) {
            chips.getChildAt(i).isEnabled = !busy
        }
    }
}
