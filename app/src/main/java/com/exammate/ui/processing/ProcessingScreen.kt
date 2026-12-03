package com.exammate.ui.processing

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.exammate.ExamMateApp
import com.exammate.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProcessingScreen(
    scheduleId: Long,
    onProcessingComplete: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val app = context.applicationContext as ExamMateApp
    val viewModel: ProcessingViewModel = viewModel(
        factory = ProcessingViewModel.Factory(app.repository, app.settingsRepository, context, scheduleId)
    )

    var leaving by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val discard = {
        if (!leaving) {
            leaving = true
            viewModel.discard(onBack)
        }
    }
    androidx.activity.compose.BackHandler(onBack = discard)
    val progress by viewModel.progress.collectAsState()
    val tables by viewModel.tables.collectAsState()
    val totalPages by viewModel.totalPages.collectAsState()
    val statusMessage by viewModel.statusMessage.collectAsState()
    val isComplete by viewModel.isComplete.collectAsState()
    val error by viewModel.error.collectAsState()
    val ocrWarning by viewModel.ocrWarning.collectAsState()

    LaunchedEffect(isComplete) {
        if (isComplete && !leaving) onProcessingComplete()
    }

    LaunchedEffect(Unit) {
        viewModel.startProcessing()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("معالجة الجداول") },
                navigationIcon = {
                    IconButton(onClick = {
                        discard()
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "رجوع")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Primary,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White
                )
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier.padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                if (error != null) {
                    Text(
                        text = error ?: "",
                        color = NotFoundText,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedButton(onClick = discard) {
                            Text("رجوع")
                        }
                        Button(onClick = { viewModel.startProcessing() }) {
                            Text("إعادة المحاولة")
                        }
                    }
                } else {
                    CircularProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.size(80.dp),
                        color = Primary,
                        strokeWidth = 6.dp
                    )

                    Text(
                        text = statusMessage,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        color = Primary,
                        textAlign = TextAlign.Center
                    )

                    if (totalPages > 0) {
                        Text(
                            text = "الجداول المصوّرة التي انتهى فحصها: $tables",
                            fontSize = 14.sp,
                            color = ExcludedText
                        )
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp),
                            color = Primary
                        )
                    }

                    if (ocrWarning != null) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = NeedsReviewBg)
                        ) {
                            Text(
                                text = ocrWarning ?: "",
                                color = NeedsReviewText,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(12.dp),
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            discard()
                        }
                    ) {
                        Text("إلغاء العملية")
                    }
                }
            }
        }
    }
}
