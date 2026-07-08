package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.database.UserEntity

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    userSession: UserEntity?,
    nvidiaApiKey: String,
    selectedModel: String,
    isContinuousListening: Boolean,
    onApiKeyChange: (String) -> Unit,
    onModelSelect: (String) -> Unit,
    onToggleContinuousListening: () -> Unit,
    onClearAllLogs: () -> Unit,
    onBackClick: () -> Unit
) {
    var apiKeyInput by remember { mutableStateOf(nvidiaApiKey) }
    var expandedModelMenu by remember { mutableStateOf(false) }
    val models = listOf(
        "meta/llama-3.1-8b-instruct",
        "meta/llama-3.1-70b-instruct",
        "nvidia/llama-3.1-nemotron-70b-instruct"
    )

    val bgGradient = remember {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFF0F0C1B),
                Color(0xFF161131),
                Color(0xFF0C091A)
            )
        )
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(bgGradient),
        topBar = {
            TopAppBar(
                title = { Text("Settings & Privacy", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF120E27),
                    titleContentColor = Color.White
                )
            )
        },
        containerColor = Color.Transparent
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // 1. Local Account Credentials Details
            Text(
                text = "Offline Profile Details",
                style = MaterialTheme.typography.titleMedium.copy(
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            )
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1838).copy(alpha = 0.5f)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.AccountCircle, contentDescription = null, tint = Color(0xFF8E2DE2), modifier = Modifier.size(40.dp))
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = userSession?.fullName ?: "AURA Guest",
                                style = MaterialTheme.typography.bodyLarge.copy(color = Color.White, fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = userSession?.email ?: "local_profile@aura.private",
                                style = MaterialTheme.typography.bodySmall.copy(color = Color.White.copy(alpha = 0.5f))
                            )
                        }
                    }
                }
            }

            Divider(color = Color.White.copy(alpha = 0.1f))

            // 2. Cloud AI configuration
            Text(
                text = "NVIDIA NIM Cloud Integrations",
                style = MaterialTheme.typography.titleMedium.copy(
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            )

            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1838).copy(alpha = 0.5f)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // API Key Form field
                    OutlinedTextField(
                        value = apiKeyInput,
                        onValueChange = {
                            apiKeyInput = it
                            onApiKeyChange(it)
                        },
                        label = { Text("NVIDIA NIM API Bearer Key", color = Color.White.copy(alpha = 0.6f)) },
                        placeholder = { Text("nvapi-...", color = Color.White.copy(alpha = 0.3f)) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color(0xFF8E2DE2),
                            unfocusedBorderColor = Color.White.copy(alpha = 0.1f),
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("nvidia_api_key_field")
                    )

                    // Model Selection drop menu
                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = selectedModel,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Active LLM Brain Model", color = Color.White.copy(alpha = 0.6f)) },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color(0xFF8E2DE2),
                                unfocusedBorderColor = Color.White.copy(alpha = 0.1f),
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            ),
                            trailingIcon = {
                                Icon(
                                    Icons.Default.ArrowDropDown,
                                    contentDescription = "Dropdown",
                                    tint = Color.White,
                                    modifier = Modifier.clickable { expandedModelMenu = true }
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { expandedModelMenu = true }
                        )

                        DropdownMenu(
                            expanded = expandedModelMenu,
                            onDismissRequest = { expandedModelMenu = false },
                            modifier = Modifier.background(Color(0xFF1A1535))
                        ) {
                            models.forEach { model ->
                                DropdownMenuItem(
                                    text = { Text(model, color = Color.White) },
                                    onClick = {
                                        onModelSelect(model)
                                        expandedModelMenu = false
                                    }
                                )
                            }
                        }
                    }
                }
            }

            Divider(color = Color.White.copy(alpha = 0.1f))

            // 3. Automation and Behavior Toggles
            Text(
                text = "Voice Assistant Behaviors",
                style = MaterialTheme.typography.titleMedium.copy(
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            )

            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1838).copy(alpha = 0.5f)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "Continuous Listening",
                                style = MaterialTheme.typography.bodyMedium.copy(color = Color.White, fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "Listen automatically after speaking response",
                                style = MaterialTheme.typography.bodySmall.copy(color = Color.White.copy(alpha = 0.5f))
                            )
                        }
                        Switch(
                            checked = isContinuousListening,
                            onCheckedChange = { onToggleContinuousListening() },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = Color(0xFF8E2DE2)
                            )
                        )
                    }
                }
            }

            Divider(color = Color.White.copy(alpha = 0.1f))

            // 4. Maintenance / Clear database action
            Button(
                onClick = onClearAllLogs,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(Icons.Default.Delete, contentDescription = null, tint = Color.White)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Purge Chat & Command Logs", fontWeight = FontWeight.Bold)
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Footer credits
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "AURA Assistant v1.0.0",
                    style = MaterialTheme.typography.labelMedium.copy(color = Color.White.copy(alpha = 0.3f))
                )
                Text(
                    text = "Privacy Friendly • Local First Design",
                    style = MaterialTheme.typography.labelSmall.copy(color = Color.White.copy(alpha = 0.2f))
                )
            }
        }
    }
}
