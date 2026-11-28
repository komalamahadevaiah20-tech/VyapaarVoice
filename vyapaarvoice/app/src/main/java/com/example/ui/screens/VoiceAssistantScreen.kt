package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.model.VoiceLanguage
import com.example.domain.ParsedTransactionDraft
import com.example.ui.components.EditDraftDialog
import com.example.ui.components.VoiceConfirmationCard
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.DeepViolet
import com.example.ui.theme.ExpenseCoral
import com.example.ui.theme.MintTeal
import com.example.ui.theme.NavyCardBorder
import com.example.ui.theme.NavyElevated
import com.example.ui.theme.NavySurface
import com.example.ui.theme.NavyVoid
import com.example.ui.theme.ProfitEmerald
import com.example.ui.theme.TealAccent
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarningAmber
import com.example.ui.viewmodel.VoiceAssistantUiState
import com.example.voice.VoiceEngineState

@Composable
fun VoiceAssistantScreen(
    uiState: VoiceAssistantUiState,
    voiceEngineState: VoiceEngineState,
    onSelectLanguage: (VoiceLanguage) -> Unit,
    onStartListening: (onFallbackToSystemDialog: () -> Unit) -> Unit,
    onStopListening: () -> Unit,
    onSubmitTextCommand: (String) -> Unit,
    onConfirmSave: () -> Unit,
    onEditDraft: () -> Unit,
    onCloseEditDraft: () -> Unit,
    onApplyDraftEdit: (ParsedTransactionDraft) -> Unit,
    onCancelDraft: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var textCommand by remember { mutableStateOf("") }
    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var permissionDeniedExplicitly by remember { mutableStateOf(false) }
    var permissionDeniedPermanently by remember { mutableStateOf(false) }
    var pendingSystemDialogAfterPermission by remember { mutableStateOf(false) }
    var localVoiceNotice by remember { mutableStateOf<String?>(null) }

    val systemDialogAvailable = remember(context) {
        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).resolveActivity(context.packageManager) != null
    }

    val systemSpeechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val transcript = matches?.firstOrNull().orEmpty().trim()
            if (transcript.isNotBlank()) {
                localVoiceNotice = null
                onSubmitTextCommand(transcript)
            } else {
                localVoiceNotice = "No speech recognized in voice dialog. Try again or type below."
            }
        }
    }

    val launchSystemSpeechDialog: () -> Unit = {
        try {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, uiState.selectedLanguage.localeTag)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, uiState.selectedLanguage.localeTag)
                putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, true)
                putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak in ${uiState.selectedLanguage.displayName}")
            }
            systemSpeechLauncher.launch(intent)
        } catch (e: Exception) {
            localVoiceNotice = "System voice dialog could not open on this device. Please type your command below."
        }
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
                hasMicPermission = granted
                if (granted) {
                    permissionDeniedExplicitly = false
                    permissionDeniedPermanently = false
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
        if (granted) {
            permissionDeniedExplicitly = false
            permissionDeniedPermanently = false
            localVoiceNotice = null
            if (pendingSystemDialogAfterPermission && systemDialogAvailable) {
                pendingSystemDialogAfterPermission = false
                launchSystemSpeechDialog()
            } else {
                pendingSystemDialogAfterPermission = false
                onStartListening(launchSystemSpeechDialog)
            }
        } else {
            pendingSystemDialogAfterPermission = false
            permissionDeniedExplicitly = true
            val activity = context as? Activity
            val canShowRationale = activity != null &&
                ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.RECORD_AUDIO)
            permissionDeniedPermanently = !canShowRationale
        }
    }

    val pulseTransition = rememberInfiniteTransition(label = "mic_pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.14f,
        animationSpec = infiniteRepeatable(tween(750), RepeatMode.Reverse),
        label = "pulse_scale"
    )

    if (uiState.isEditingDraft && uiState.pendingDraft != null) {
        EditDraftDialog(
            draft = uiState.pendingDraft,
            onDismiss = onCloseEditDraft,
            onSaveEdit = onApplyDraftEdit
        )
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Welcome & Language Selector Card
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = NavySurface),
                    border = BorderStroke(1.dp, NavyCardBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(listOf(DeepViolet, TealAccent))),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = TextPrimary)
                            }
                            Text(
                                text = stringResource(R.string.voice_welcome_message),
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Translate,
                                contentDescription = "Language",
                                tint = CyanGlow,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Select Voice Language:",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            VoiceLanguage.entries.forEach { lang ->
                                val selected = uiState.selectedLanguage == lang
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSelectLanguage(lang) },
                                    label = {
                                        Text(
                                            text = "${lang.nativeLabel} (${lang.shortBadge})",
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = DeepViolet,
                                        selectedLabelColor = TextPrimary,
                                        containerColor = NavyElevated,
                                        labelColor = TextSecondary
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("lang_chip_${lang.shortBadge}")
                                )
                            }
                        }
                    }
                }
            }

            // Mic Permission & Speech Availability Status Banner
            item {
                val (statusText, statusColor, statusIcon) = when {
                    !hasMicPermission -> Triple(
                        when {
                            permissionDeniedPermanently ->
                                "Microphone permission was denied permanently. Open App Settings -> Permissions -> Microphone -> Allow, or type below."
                            permissionDeniedExplicitly ->
                                "Microphone permission denied. Tap the microphone button again and select 'Allow' to use voice commands."
                            else -> stringResource(R.string.mic_permission_needed)
                        },
                        if (permissionDeniedExplicitly) ExpenseCoral else WarningAmber,
                        Icons.Rounded.MicOff
                    )
                    !voiceEngineState.speechAvailable && !systemDialogAvailable -> Triple(
                        stringResource(R.string.speech_unavailable),
                        WarningAmber,
                        Icons.Rounded.MicOff
                    )
                    voiceEngineState.isPreparing -> Triple(
                        "Starting microphone (${uiState.selectedLanguage.shortBadge})...",
                        CyanGlow,
                        Icons.Rounded.GraphicEq
                    )
                    voiceEngineState.isListening -> Triple(
                        "Listening in ${uiState.selectedLanguage.displayName}... Speak now",
                        CyanGlow,
                        Icons.Rounded.GraphicEq
                    )
                    voiceEngineState.isProcessing -> Triple(
                        "Processing your speech...",
                        MintTeal,
                        Icons.Rounded.GraphicEq
                    )
                    !voiceEngineState.speechAvailable -> Triple(
                        "Direct mic service unavailable — tapping mic will open System Voice Dialog (${uiState.selectedLanguage.shortBadge})",
                        WarningAmber,
                        Icons.Rounded.Mic
                    )
                    else -> Triple(
                        "Microphone ready (${uiState.selectedLanguage.localeTag})",
                        MintTeal,
                        Icons.Rounded.Mic
                    )
                }

                Surface(
                    color = statusColor.copy(alpha = 0.12f),
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(statusIcon, contentDescription = null, tint = statusColor, modifier = Modifier.size(18.dp))
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.bodySmall,
                                color = statusColor,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (!hasMicPermission && permissionDeniedPermanently) {
                            OutlinedButton(
                                onClick = {
                                    val intent = Intent(
                                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                        Uri.fromParts("package", context.packageName, null)
                                    )
                                    context.startActivity(intent)
                                },
                                border = BorderStroke(1.dp, ExpenseCoral.copy(alpha = 0.6f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = ExpenseCoral),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text("Open App Settings to Allow Mic")
                            }
                        }
                    }
                }
            }

            // Large Prominent Microphone Button
            item {
                val isMicActive = voiceEngineState.isListening || voiceEngineState.isPreparing
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(144.dp)
                    ) {
                        if (isMicActive) {
                            Box(
                                modifier = Modifier
                                    .size(136.dp)
                                    .scale(pulseScale)
                                    .clip(CircleShape)
                                    .background(CyanGlow.copy(alpha = 0.22f))
                            )
                        }
                        Surface(
                            onClick = {
                                localVoiceNotice = null
                                when {
                                    voiceEngineState.isListening -> onStopListening()
                                    voiceEngineState.isPreparing || voiceEngineState.isProcessing -> { /* wait for transition */ }
                                    !hasMicPermission -> {
                                        pendingSystemDialogAfterPermission = false
                                        permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                    voiceEngineState.speechAvailable -> onStartListening {
                                        if (systemDialogAvailable) {
                                            launchSystemSpeechDialog()
                                        } else {
                                            localVoiceNotice = "No voice recognition service found on this device. Please type or tap a sample command below."
                                        }
                                    }
                                    systemDialogAvailable -> launchSystemSpeechDialog()
                                    else -> localVoiceNotice = "No speech service found on this device/emulator. Please type or tap a sample command below."
                                }
                            },
                            shape = CircleShape,
                            color = when {
                                voiceEngineState.isListening -> ExpenseCoral
                                voiceEngineState.isPreparing || voiceEngineState.isProcessing -> DeepViolet
                                else -> CyanGlow
                            },
                            shadowElevation = 12.dp,
                            modifier = Modifier
                                .size(104.dp)
                                .testTag("voice_mic_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (voiceEngineState.isPreparing || voiceEngineState.isProcessing) {
                                    CircularProgressIndicator(
                                        color = TextPrimary,
                                        strokeWidth = 3.dp,
                                        modifier = Modifier.size(36.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (voiceEngineState.isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                                        contentDescription = if (voiceEngineState.isListening) "Stop listening" else "Tap to speak",
                                        tint = NavyVoid,
                                        modifier = Modifier.size(44.dp)
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = when {
                            voiceEngineState.isPreparing -> "Starting microphone..."
                            voiceEngineState.isListening -> "Tap red button when done speaking"
                            voiceEngineState.isProcessing -> "Processing speech..."
                            else -> "Tap microphone and speak naturally"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = TextSecondary,
                        textAlign = TextAlign.Center
                    )

                    if (systemDialogAvailable && !isMicActive && !voiceEngineState.isProcessing) {
                        TextButton(
                            onClick = {
                                if (!hasMicPermission) {
                                    pendingSystemDialogAfterPermission = true
                                    permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                } else {
                                    launchSystemSpeechDialog()
                                }
                            },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text(
                                text = "Or open System Voice Prompt",
                                color = CyanGlow,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }

            // Immediate Voice Engine Error / Emulator Notice (directly visible below mic)
            val combinedVoiceError = localVoiceNotice ?: voiceEngineState.lastError
            if (combinedVoiceError != null) {
                item {
                    Surface(
                        color = ExpenseCoral.copy(alpha = 0.12f),
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, ExpenseCoral.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("voice_error_banner")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = combinedVoiceError,
                                style = MaterialTheme.typography.bodySmall,
                                color = ExpenseCoral
                            )
                            if (systemDialogAvailable) {
                                OutlinedButton(
                                    onClick = {
                                        if (!hasMicPermission) {
                                            pendingSystemDialogAfterPermission = true
                                            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        } else {
                                            launchSystemSpeechDialog()
                                        }
                                    },
                                    border = BorderStroke(1.dp, CyanGlow.copy(alpha = 0.6f)),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CyanGlow),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text("Try System Voice Dialog")
                                }
                            }
                        }
                    }
                }
            }

            // Recognized Speech / Partial Transcript
            val displayedTranscript = if ((voiceEngineState.isListening || voiceEngineState.isProcessing) && voiceEngineState.partialTranscript.isNotBlank()) {
                voiceEngineState.partialTranscript
            } else {
                uiState.recognizedText
            }
            if (displayedTranscript.isNotBlank()) {
                item {
                    Surface(
                        color = NavyElevated,
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, DeepViolet.copy(alpha = 0.7f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Recognized Command",
                                style = MaterialTheme.typography.labelSmall,
                                color = MintTeal
                            )
                            Text(
                                text = "\"$displayedTranscript\"",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                        }
                    }
                }
            }

            // Last Saved Banner
            item {
                AnimatedVisibility(visible = uiState.lastSavedBanner != null) {
                    Surface(
                        color = ProfitEmerald.copy(alpha = 0.16f),
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, ProfitEmerald.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("saved_success_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = ProfitEmerald)
                            Text(
                                text = uiState.lastSavedBanner.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = ProfitEmerald
                            )
                        }
                    }
                }
            }

            // Confirmation Card (Confirm & Save / Edit / Cancel)
            if (uiState.pendingDraft != null) {
                item {
                    VoiceConfirmationCard(
                        draft = uiState.pendingDraft,
                        isSaving = uiState.isSaving,
                        onConfirmAndSave = onConfirmSave,
                        onEdit = onEditDraft,
                        onCancel = onCancelDraft
                    )
                }
            }

            // Clarification Needed (Never guesses missing financial values!)
            if (uiState.clarificationMessage != null) {
                item {
                    Surface(
                        color = WarningAmber.copy(alpha = 0.14f),
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("clarification_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.HelpOutline, contentDescription = null, tint = WarningAmber)
                            Text(
                                text = uiState.clarificationMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = WarningAmber
                            )
                        }
                    }
                }
            }


            // Assistant Spoken Response Card
            if (uiState.assistantResponse != null && uiState.pendingDraft == null) {
                item {
                    Surface(
                        color = NavySurface,
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, TealAccent.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("assistant_reply_card")
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null, tint = CyanGlow)
                            Text(
                                text = uiState.assistantResponse,
                                style = MaterialTheme.typography.bodyLarge,
                                color = TextPrimary
                            )
                        }
                    }
                }
            }

            // Text Command Fallback Input (Always available if mic unavailable or noisy shop)
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = NavySurface),
                    border = BorderStroke(1.dp, NavyCardBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Type or Tap a Command",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = textCommand,
                                onValueChange = { textCommand = it },
                                placeholder = {
                                    Text(
                                        "e.g. Today I sold 10 milk packets for 300 rupees",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                keyboardActions = KeyboardActions(
                                    onSend = {
                                        if (textCommand.isNotBlank()) {
                                            onSubmitTextCommand(textCommand)
                                            textCommand = ""
                                        }
                                    }
                                ),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = CyanGlow,
                                    unfocusedBorderColor = NavyCardBorder,
                                    focusedTextColor = TextPrimary,
                                    unfocusedTextColor = TextPrimary
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("voice_text_input")
                            )
                            IconButton(
                                onClick = {
                                    if (textCommand.isNotBlank()) {
                                        onSubmitTextCommand(textCommand)
                                        textCommand = ""
                                    }
                                },
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(CyanGlow)
                                    .testTag("voice_text_send_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = "Process command",
                                    tint = NavyVoid
                                )
                            }
                        }

                        Text(
                            text = "Try sample phrases (${uiState.selectedLanguage.shortBadge}):",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )

                        val samples = when (uiState.selectedLanguage) {
                            VoiceLanguage.ENGLISH -> listOf(
                                "Today I sold 10 milk packets for 300 rupees.",
                                "Add 500 rupees pending payment for Ramesh.",
                                "I spent 200 rupees on transport.",
                                "Show today's sales.",
                                "Which products are running low?",
                                "How much profit did I make today?"
                            )
                            VoiceLanguage.HINDI -> listOf(
                                "मैंने आज 10 दूध के पैकेट 300 रुपये में बेचे",
                                "रमेश के खाते में 500 रुपये उधार लिखो",
                                "परिवहन पर 200 रुपये खर्च किए",
                                "आज की बिक्री बताओ",
                                "कौन से उत्पाद कम हैं?",
                                "आज कितना मुनाफा हुआ?"
                            )
                            VoiceLanguage.KANNADA -> listOf(
                                "ಇಂದು 10 ಹಾಲಿನ ಪ್ಯಾಕೆಟ್ 300 ರೂಪಾಯಿಗೆ ಮಾರಾಟ ಮಾಡಿದೆ",
                                "ರಮೇಶ್ ಹೆಸರಲ್ಲಿ 500 ರೂಪಾಯಿ ಬಾಕಿ ಸೇರಿಸು",
                                "ಸಾರಿಗೆಗೆ 200 ರೂಪಾಯಿ ಖರ್ಚು ಮಾಡಿದೆ",
                                "ಇಂದಿನ ಮಾರಾಟ ತೋರಿಸು",
                                "ಯಾವ ವಸ್ತುಗಳು ಕಡಿಮೆ ಇವೆ?",
                                "ಇಂದು ಎಷ್ಟು ಲಾಭವಾಗಿದೆ?"
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            samples.forEach { phrase ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = NavyElevated,
                                    border = BorderStroke(1.dp, NavyCardBorder),
                                    modifier = Modifier.clickable { onSubmitTextCommand(phrase) }
                                ) {
                                    Text(
                                        text = phrase,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MintTeal,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}
