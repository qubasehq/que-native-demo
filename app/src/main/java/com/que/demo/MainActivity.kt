package com.que.demo

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.que.core.AgentState
// import com.que.platform.android.QueClient
import com.que.platform.android.PermissionManager
import com.que.platform.android.STTManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : AppCompatActivity() {

    private lateinit var statusText: TextView
    private lateinit var agentStateText: TextView
    private lateinit var voiceInputText: TextView
    private lateinit var agentLogsText: TextView
    private lateinit var cosmicWave: com.que.platform.android.CosmicWaveView
    private lateinit var permissionButton: Button
    private lateinit var voiceButton: Button
    private lateinit var startButton: Button
    private lateinit var stopButton: Button
    private lateinit var taskInputField: android.widget.EditText
    // private var queClient: QueClient? = null // Legacy, using Service now
    private var sttManager: STTManager? = null
    private var currentVoiceCommand: String? = null
    private val scope = CoroutineScope(Dispatchers.Main)

    companion object {
        private const val TAG = "QueDemo"
        private const val API_KEY = "AIzaSyB0eo6o1rmUV3bXWeh-q20WP4bs64QXCBI"
        private const val AUDIO_PERMISSION_REQUEST = 100
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Log.d(TAG, "onCreate: Starting Que Native Demo")
        setContentView(R.layout.activity_main)

        statusText = findViewById(R.id.statusText)
        agentStateText = findViewById(R.id.agentStateText)
        voiceInputText = findViewById(R.id.voiceInputText)
        agentLogsText = findViewById(R.id.agentLogsText)
        cosmicWave = findViewById(R.id.cosmicWave)
        permissionButton = findViewById(R.id.permissionButton)
        voiceButton = findViewById(R.id.voiceButton)
        startButton = findViewById(R.id.startButton)
        stopButton = findViewById(R.id.stopButton)
        taskInputField = findViewById(R.id.taskInputField)

        sttManager = STTManager(this)
        startLogcatStream()

        permissionButton.setOnClickListener {
            Log.d(TAG, "Permission button clicked")
            requestMissingPermissions()
        }

        voiceButton.setOnClickListener {
            Log.d(TAG, "Voice button clicked")
            startVoiceInput()
        }

        startButton.setOnClickListener {
            Log.d(TAG, "Start button clicked")
            startAgent()
        }

        stopButton.setOnClickListener {
            Log.d(TAG, "Stop button clicked")
            stopAgent()
        }

        updatePermissionStatus()
        Log.d(TAG, "onCreate: Initialization complete")
    }

    override fun onResume() {
        super.onResume()
        updatePermissionStatus()
    }

    private fun updatePermissionStatus() {
        Log.d(TAG, "Checking permissions...")
        val hasOverlay = PermissionManager.hasOverlayPermission(this)
        val hasAccessibility = PermissionManager.isAccessibilityServiceEnabled(
            this, 
            com.que.platform.android.QueAccessibilityService::class.java
        )
        
        Log.d(TAG, "Overlay: $hasOverlay, Accessibility: $hasAccessibility")
        
        // Log to on-screen console for user visibility
        if (::agentLogsText.isInitialized) {
             addLog("[SYSTEM] Permission Check: Overlay=$hasOverlay, Accessibility=$hasAccessibility")
        }
        
        when {
            !hasOverlay && !hasAccessibility -> {
                statusText.text = "⚠️ Missing Permissions"
                agentStateText.text = "Both Overlay and Accessibility permissions required"
                permissionButton.isEnabled = true
                startButton.isEnabled = false
            }
            !hasOverlay -> {
                statusText.text = "⚠️ Missing Overlay Permission"
                agentStateText.text = "Tap 'Grant Permissions' to enable overlay"
                permissionButton.isEnabled = true
                startButton.isEnabled = false
            }
            !hasAccessibility -> {
                statusText.text = "⚠️ Missing Accessibility Permission"
                agentStateText.text = "Tap 'Grant Permissions' to enable accessibility service"
                permissionButton.isEnabled = true
                startButton.isEnabled = false
            }
            else -> {
                statusText.text = "✅ Ready"
                agentStateText.text = "All permissions granted. Tap 'Start Agent' to begin."
                permissionButton.isEnabled = false
                startButton.isEnabled = true
                Log.i(TAG, "All permissions granted!")
            }
        }
    }

    private fun requestMissingPermissions() {
        // Force a UI update first
        updatePermissionStatus()
        
        val hasOverlay = PermissionManager.hasOverlayPermission(this)
        val hasAccessibility = PermissionManager.isAccessibilityServiceEnabled(
            this,
            com.que.platform.android.QueAccessibilityService::class.java
        )

        if (hasOverlay && hasAccessibility) {
            Toast.makeText(this, "All permissions are already granted!", Toast.LENGTH_SHORT).show()
            return
        }

        if (!hasOverlay) {
            Log.w(TAG, "Requesting overlay permission")
            Toast.makeText(this, "Please grant Overlay permission", Toast.LENGTH_SHORT).show()
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            startActivity(intent)
        } else if (!hasAccessibility) {
            Log.w(TAG, "Requesting accessibility permission")
            Toast.makeText(this, "Please grant Accessibility permission", Toast.LENGTH_SHORT).show()
            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            startActivity(intent)
        }
    }

    private fun startAgent() {
        Log.d(TAG, "startAgent: Starting agent service...")
        
        if (!PermissionManager.hasAllPermissions(this)) {
            agentStateText.text = "❌ Cannot start: Missing permissions"
            Log.e(TAG, "Cannot start agent: Missing permissions")
            return
        }

        statusText.text = "🤖 Agent Running"
        agentStateText.text = "Starting task..."
        startButton.isEnabled = false
        stopButton.isEnabled = true
        
        // Start the agent service with the task
        val task = taskInputField.text.toString().ifBlank { "Open my email and check for new messages" }
        Log.d(TAG, "Starting QueAgentService with task: $task")
        
        try {
            com.que.platform.android.QueAgentService.start(
                context = this,
                task = task,
                apiKey = API_KEY
            )
            
            addLog("[SYSTEM] Agent service started with task: $task")
            agentStateText.text = "✅ Task sent to agent service"
            
            // Re-enable button after a delay
            scope.launch {
                kotlinx.coroutines.delay(2000)
                withContext(Dispatchers.Main) {
                    startButton.isEnabled = true
                    stopButton.isEnabled = false
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error starting agent service", e)
            statusText.text = "❌ Error"
            agentStateText.text = "Failed to start: ${e.message}"
            startButton.isEnabled = true
            stopButton.isEnabled = false
        }
    }

    private fun stopAgent() {
        Log.d(TAG, "stopAgent: Stopping agent service...")
        
        try {
            com.que.platform.android.QueAgentService.stop(this)
            
            statusText.text = "⏹ Stopped"
            agentStateText.text = "Agent stopped by user"
            startButton.isEnabled = true
            stopButton.isEnabled = false
            
            addLog("[SYSTEM] Agent service stopped by user")
        } catch (e: Exception) {
            Log.e(TAG, "Error stopping agent service", e)
            Toast.makeText(this, "Error stopping agent: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        Log.d(TAG, "onDestroy: Stopping agent")
        // queClient?.stop()
    }

    private fun addLog(message: String) {
        val timestamp = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault())
            .format(java.util.Date())
        val logEntry = "[$timestamp] $message\n"
        agentLogsText.append(logEntry)
        
        // Auto-scroll to bottom
        val scrollView = agentLogsText.parent as? android.widget.ScrollView
        scrollView?.post {
            scrollView.fullScroll(android.view.View.FOCUS_DOWN)
        }
    }

    private fun startVoiceInput() {
        // Check audio permission
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) 
            != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.RECORD_AUDIO),
                AUDIO_PERMISSION_REQUEST
            )
            return
        }

        voiceInputText.text = "🎤 Listening..."
        voiceButton.isEnabled = false

        scope.launch {
            try {
                sttManager?.startListening()?.collect { recognizedText ->
                    withContext(Dispatchers.Main) {
                        Log.d(TAG, "Voice recognized: $recognizedText")
                        currentVoiceCommand = recognizedText
                        taskInputField.setText(recognizedText)
                        voiceInputText.text = "✓ Voice captured: \"$recognizedText\""
                        voiceButton.isEnabled = true
                        Toast.makeText(
                            this@MainActivity,
                            "Command: $recognizedText",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Log.e(TAG, "Voice input error", e)
                    voiceInputText.text = "Error: ${e.message}"
                    voiceButton.isEnabled = true
                }
            }
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == AUDIO_PERMISSION_REQUEST) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startVoiceInput()
            } else {
                Toast.makeText(this, "Audio permission required for voice input", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun startLogcatStream() {
        scope.launch(Dispatchers.IO) {
            try {
                // Clear previous logs
                Runtime.getRuntime().exec("logcat -c")
                
                // Start streaming specific tags
                val process = Runtime.getRuntime().exec("logcat -v time -s QueAgent:V AppLauncher:V MainActivity:V CosmicOverlay:V PermissionManager:V")
                val reader = java.io.BufferedReader(java.io.InputStreamReader(process.inputStream))
                
                var line: String?
                while (reader.readLine().also { line = it } != null) {
                    val logLine = line ?: continue
                    withContext(Dispatchers.Main) {
                        agentLogsText.append("$logLine\n")
                        // Auto-scroll
                        val scrollView = agentLogsText.parent as? android.widget.ScrollView
                        scrollView?.post {
                            scrollView.fullScroll(android.view.View.FOCUS_DOWN)
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error streaming logs", e)
            }
        }
    }
}
