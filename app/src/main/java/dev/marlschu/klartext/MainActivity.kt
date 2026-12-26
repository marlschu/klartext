package dev.marlschu.klartext

import android.Manifest
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()
    private var capabilities by mutableStateOf(VoiceCapabilities())

    private val importModel = registerForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        uri?.let(viewModel::importModel)
    }

    private val microphonePermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        refreshVoiceCapabilities()
    }

    private val assistantRole = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        refreshVoiceCapabilities()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KlarTextTheme {
                MainScreen(
                    viewModel = viewModel,
                    capabilities = capabilities,
                    onImport = { importModel.launch(arrayOf("*/*")) },
                    onGrantMicrophone = {
                        microphonePermission.launch(Manifest.permission.RECORD_AUDIO)
                    },
                    onAssistant = { AssistantRole.request(this, assistantRole) },
                    onSettings = {
                        startActivity(Intent(this, SettingsActivity::class.java))
                    },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refresh()
        refreshVoiceCapabilities()
    }

    private fun refreshVoiceCapabilities() {
        VoiceCapabilityChecker.check(this) { capabilities = it }
    }
}
