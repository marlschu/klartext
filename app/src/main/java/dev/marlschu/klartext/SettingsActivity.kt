package dev.marlschu.klartext

import android.os.Bundle
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.Spinner
import androidx.appcompat.app.AppCompatActivity

class SettingsActivity : AppCompatActivity() {

    private val languages = listOf(
        "German", "English", "French", "Spanish", "Italian", "Portuguese",
        "Dutch", "Polish", "Turkish", "Russian", "Arabic", "Hindi",
        "Chinese", "Japanese", "Korean"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)

        val langSpinner = findViewById<Spinner>(R.id.langSpinner)
        val backendSpinner = findViewById<Spinner>(R.id.backendSpinner)

        langSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, languages)
        langSpinner.setSelection(languages.indexOf(Prefs.targetLanguage).coerceAtLeast(0))
        langSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: AdapterView<*>?, v: android.view.View?, pos: Int, id: Long) {
                Prefs.targetLanguage = languages[pos]
                LlmEngine.close() // prompts change on next run
            }
            override fun onNothingSelected(p: AdapterView<*>?) {}
        }

        val backends = listOf("CPU", "GPU")
        backendSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, backends)
        backendSpinner.setSelection(backends.indexOf(Prefs.backend).coerceAtLeast(0))
        backendSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: AdapterView<*>?, v: android.view.View?, pos: Int, id: Long) {
                if (Prefs.backend != backends[pos]) {
                    Prefs.backend = backends[pos]
                    LlmEngine.close()
                }
            }
            override fun onNothingSelected(p: AdapterView<*>?) {}
        }

        findViewById<Button>(R.id.btnDeleteModel).setOnClickListener {
            ModelManager.delete(this)
            LlmEngine.close()
            finish()
        }
    }
}
