package com.zip2repo

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.GitHub
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = TokenStore(this)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(
                primary = androidx.compose.ui.graphics.Color(0xFFB7A5FF),
                background = androidx.compose.ui.graphics.Color(0xFF0D0D13),
                surface = androidx.compose.ui.graphics.Color(0xFF191923)
            )) {
                Zip2RepoScreen(store)
            }
        }
    }
}

@Composable
private fun Zip2RepoScreen(store: TokenStore) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var token by remember { mutableStateOf(store.read()) }
    var repoName by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var isPrivate by remember { mutableStateOf(true) }
    var zipUri by remember { mutableStateOf<Uri?>(null) }
    var zipLabel by remember { mutableStateOf("No ZIP selected") }
    var status by remember { mutableStateOf("Ready to create your repository.") }
    var busy by remember { mutableStateOf(false) }
    var repoUrl by remember { mutableStateOf("") }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            zipUri = uri
            zipLabel = uri.lastPathSegment ?: "ZIP selected"
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        }
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Default.GitHub, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(34.dp))
                Column {
                    Text("ZIP2REPO", style = MaterialTheme.typography.headlineMedium)
                    Text("ZIP to GitHub repository, in one flow.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            OutlinedTextField(
                value = token, onValueChange = { token = it }, modifier = Modifier.fillMaxWidth(),
                label = { Text("GitHub Personal Access Token") },
                supportingText = { Text("Fine-grained token: repository access + Contents (read/write), Metadata (read).") },
                singleLine = true
            )
            OutlinedTextField(value = repoName, onValueChange = { repoName = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Repository name") }, singleLine = true)
            OutlinedTextField(value = description, onValueChange = { description = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Description (optional)") })
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text(if (isPrivate) "Private repository" else "Public repository")
                    Text("You can change this before upload.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = isPrivate, onCheckedChange = { isPrivate = it })
            }
            OutlinedButton(onClick = { picker.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream")) }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Archive, null)
                Spacer(Modifier.width(8.dp))
                Text("Choose ZIP file")
            }
            Text(zipLabel, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(
                enabled = !busy && token.isNotBlank() && repoName.matches(Regex("[A-Za-z0-9_.-]{1,100}")) && zipUri != null,
                onClick = {
                    busy = true
                    repoUrl = ""
                    store.save(token.trim())
                    scope.launch {
                        try {
                            val entries = withContext(Dispatchers.IO) { ZipReader.read(context, zipUri!!) }
                            val url = withContext(Dispatchers.IO) {
                                GitHubUploader(token.trim()).createAndUpload(repoName.trim(), isPrivate, description.trim(), entries) { status = it }
                            }
                            repoUrl = url
                            status = "Repository created and files uploaded successfully."
                        } catch (e: Exception) {
                            status = e.message ?: "Upload failed."
                        } finally { busy = false }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                else Icon(Icons.Default.CloudUpload, null)
                Spacer(Modifier.width(8.dp))
                Text(if (busy) "Working…" else "Create GitHub Repository")
            }
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            ElevatedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Activity", style = MaterialTheme.typography.titleMedium)
                    Text(status)
                    if (repoUrl.isNotBlank()) {
                        TextButton(onClick = {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(repoUrl)))
                        }) { Text("Open GitHub repository: $repoUrl") }
                    }
                }
            }
            Text("Security: Token is stored with Android encrypted preferences. Never share your token or upload it inside a ZIP.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("MVP limits: up to 500 files; each file under 90 MB. Large repositories may hit GitHub API rate or payload limits.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
