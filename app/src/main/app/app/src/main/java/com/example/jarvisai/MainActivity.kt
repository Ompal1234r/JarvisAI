package com.example.jarvisai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

data class ChatMessage(val role: String, val content: String)

class MainActivity : ComponentActivity() {
    private val backendUrl = "https://jarvis-ai-backend.rajnikushwah1008.workers.dev/api/chat"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                JarvisScreen(backendUrl = backendUrl)
            }
        }
    }
}

@Composable
fun JarvisScreen(backendUrl: String) {
    val scope = rememberCoroutineScope()
    val messages = remember { mutableStateListOf<ChatMessage>() }
    var inputText by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text("JARVIS AI", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(12.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(messages) { msg ->
                Surface(
                    tonalElevation = 2.dp,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "${if (msg.role == "user") "You" else "JARVIS"}: ${msg.content}",
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("कुछ पूछें...") },
                enabled = !isLoading
            )
            Button(
                enabled = !isLoading && inputText.isNotBlank(),
                onClick = {
                    val userPrompt = inputText.trim()
                    inputText = ""
                    messages.add(ChatMessage("user", userPrompt))
                    isLoading = true

                    scope.launch {
                        val reply = sendChatRequest(backendUrl, messages.toList())
                        messages.add(ChatMessage("assistant", reply))
                        isLoading = false
                    }
                }
            ) {
                Text(if (isLoading) "..." else "Send")
            }
        }
    }
}

private suspend fun sendChatRequest(
    backendUrl: String,
    history: List<ChatMessage>
): String = withContext(Dispatchers.IO) {
    try {
        val payload = JSONObject().apply {
            put("language", "hi-IN")
            val arr = JSONArray()
            history.forEach { m ->
                arr.put(JSONObject().apply {
                    put("role", m.role)
                    put("content", m.content)
                })
            }
            put("messages", arr)
        }

        val conn = (URL(backendUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 20000
            readTimeout = 30000
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
        }

        OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
            writer.write(payload.toString())
            writer.flush()
        }

        val code = conn.responseCode
        val body = (if (code in 200..299) conn.inputStream else conn.errorStream)
            ?.bufferedReader()
            ?.use { it.readText() }
            .orEmpty()

        conn.disconnect()

        if (code !in 200..299) {
            return@withContext "Server error ($code): $body"
        }

        JSONObject(body).optString("reply", "No response received.")
    } catch (e: Exception) {
        "Network error: ${e.message ?: "unknown"}"
    }
}
