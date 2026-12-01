package com.exammate.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.exammate.ExamMateApp
import com.exammate.ocr.TesseractEngine
import com.exammate.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val app = context.applicationContext as ExamMateApp
    val viewModel: SettingsViewModel = viewModel(
        factory = SettingsViewModel.Factory(app.settingsRepository)
    )

    val inPersonDuration by viewModel.inPersonDuration.collectAsState()
    val blendedDuration by viewModel.blendedDuration.collectAsState()
    val excludedSubjects by viewModel.excludedSubjects.collectAsState()

    var inPersonText by remember(inPersonDuration) { mutableStateOf(inPersonDuration.toString()) }
    var blendedText by remember(blendedDuration) { mutableStateOf(blendedDuration.toString()) }
    var newExclusion by remember { mutableStateOf("") }

    val ocrAvailability = remember { TesseractEngine(context).checkAvailability() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("الإعدادات") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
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
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Text("حالة OCR المحلي (Tesseract)", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Primary)
                Spacer(modifier = Modifier.height(6.dp))
                Card(colors = CardDefaults.cardColors(containerColor = CardBg)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("اللغة العربية (ara): ${if (ocrAvailability.hasArabic) "مثبتة" else "غير مثبتة"}")
                        Text("اللغة الإنجليزية (eng): ${if (ocrAvailability.hasEnglish) "مثبتة" else "غير مثبتة"}")
                    }
                }
            }

            item {
                Text("مدة المحاضرة الافتراضية (بالدقائق)", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Primary)
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = inPersonText,
                        onValueChange = {
                            inPersonText = it
                            it.toIntOrNull()?.takeIf { m -> m > 0 }?.let { m -> viewModel.setInPersonDuration(m) }
                        },
                        label = { Text("وجاهي (75)") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = blendedText,
                        onValueChange = {
                            blendedText = it
                            it.toIntOrNull()?.takeIf { m -> m > 0 }?.let { m -> viewModel.setBlendedDuration(m) }
                        },
                        label = { Text("مدمج (50)") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }
            }

            item {
                Text("المواد المستثناة من الاختبارات", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Primary)
                Spacer(modifier = Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newExclusion,
                        onValueChange = { newExclusion = it },
                        label = { Text("إضافة مادة مستثناة") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    IconButton(
                        onClick = {
                            if (newExclusion.isNotBlank()) {
                                viewModel.addExcludedSubject(newExclusion)
                                newExclusion = ""
                            }
                        }
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "إضافة", tint = Primary)
                    }
                }
            }

            items(excludedSubjects.toList()) { subject ->
                Card(colors = CardDefaults.cardColors(containerColor = CardBg)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(subject, fontSize = 15.sp)
                        IconButton(onClick = { viewModel.removeExcludedSubject(subject) }) {
                            Icon(Icons.Default.Delete, contentDescription = "حذف", tint = NotFoundText)
                        }
                    }
                }
            }
        }
    }
}
