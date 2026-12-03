package com.exammate.ui.importfiles

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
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
import com.exammate.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportScreen(
    onStartProcessing: (Long) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val app = context.applicationContext as ExamMateApp
    val viewModel: ImportViewModel = viewModel(
        factory = ImportViewModel.Factory(app.repository, context)
    )

    val downloading by viewModel.downloading.collectAsState()
    val downloadError by viewModel.downloadError.collectAsState()
    val pdfUri by viewModel.pdfUri.collectAsState()
    val examImageUris by viewModel.examImageUris.collectAsState()
    val examImageNames by viewModel.examImageNames.collectAsState()
    val imageUris by viewModel.imageUris.collectAsState()
    val pdfName by viewModel.pdfName.collectAsState()
    val imageNames by viewModel.imageNames.collectAsState()
    val pdfPageCount by viewModel.pdfPageCount.collectAsState()
    val pdfError by viewModel.pdfError.collectAsState()
    val isCreating by viewModel.isCreating.collectAsState()
    val scheduleId by viewModel.createdScheduleId.collectAsState()

    val notices by viewModel.notices.collectAsState()
    notices?.let { published ->
        AlertDialog(onDismissRequest = viewModel::dismissNotices,
            title = { Text("جداول الاختبارات المنشورة") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    UniversityTimetable.Kind.entries.forEach { kind ->
                        Text(kind.label, fontWeight = FontWeight.Bold)
                        val choices = published.filter { it.kind == kind }
                        if (choices.isEmpty()) Text("لا يظهر جدول في البوابة حاليًا")
                        choices.forEach { notice ->
                            TextButton(onClick = { viewModel.downloadUniversityTimetable(notice) }) { Text(notice.title) }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                }
            },
            confirmButton = { TextButton(onClick = viewModel::dismissNotices) { Text("إغلاق") } })
    }

    LaunchedEffect(scheduleId) {
        if (scheduleId > 0) {
            onStartProcessing(scheduleId)
        }
    }

    val pdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    it,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            viewModel.setPdfUri(it)
        }
    }

    val examImagesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            uris.forEach { uri ->
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
            }
            viewModel.setExamImageUris(uris)
        }
    }

    val imagesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            uris.forEach { uri ->
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
            }
            viewModel.setImageUris(uris)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("استيراد الملفات") },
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Text(
                text = "١. جدول الاختبارات الجامعي (PDF أو صور)",
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = Primary
            )
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = if (pdfUri != null) 2.dp else 1.dp,
                        color = when {
                            pdfError != null -> NotFoundText
                            pdfUri != null -> MatchedText
                            else -> DividerColor
                        },
                        shape = RoundedCornerShape(12.dp)
                    ),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(
                    containerColor = when {
                        pdfError != null -> NotFoundBg
                        pdfUri != null -> MatchedBg
                        else -> CardBg
                    }
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (pdfError != null) {
                        Text(pdfError ?: "", color = NotFoundText, fontSize = 14.sp)
                        Spacer(modifier = Modifier.height(8.dp))
                    } else if (pdfUri != null) {
                        Icon(Icons.Default.CheckCircle, null, tint = MatchedText, modifier = Modifier.size(32.dp))
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(pdfName, fontWeight = FontWeight.Medium)
                        Text("$pdfPageCount صفحة", color = ExcludedText, fontSize = 13.sp)
                    } else if (examImageUris.isNotEmpty()) {
                        Icon(Icons.Default.CheckCircle, null, tint = MatchedText, modifier = Modifier.size(32.dp))
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("${examImageUris.size} صورة محددة", fontWeight = FontWeight.Medium)
                        Text(
                            text = examImageNames.joinToString("، "),
                            color = ExcludedText,
                            fontSize = 12.sp
                        )
                    }
                    OutlinedButton(onClick = viewModel::findUniversityTimetables,
                        enabled = !downloading && !isCreating, modifier = Modifier.fillMaxWidth()) {
                        Text(if (downloading) "جارٍ الاتصال ببوابة الجامعة…" else "اختيار جدول الاختبارات من موقع الجامعة")
                    }
                    downloadError?.let { Text(it, color = NotFoundText) }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            enabled = !downloading,
                            onClick = { pdfLauncher.launch(arrayOf("application/pdf")) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.PictureAsPdf, null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("اختيار PDF")
                        }
                        OutlinedButton(
                            enabled = !downloading,
                            onClick = { examImagesLauncher.launch(arrayOf("image/*")) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Image, null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("اختيار صور")
                        }
                    }
                    Text(
                        text = "اختر PDF أو مجموعة صور؛ اختيار أحد النوعين يستبدل النوع الآخر.",
                        color = ExcludedText,
                        fontSize = 12.sp
                    )
                }
            }

            Text(
                text = "٢. جدول المواد المسجلة (صورة أو أكثر)",
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = Primary
            )
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = if (imageUris.isNotEmpty()) 2.dp else 1.dp,
                        color = if (imageUris.isNotEmpty()) MatchedText else DividerColor,
                        shape = RoundedCornerShape(12.dp)
                    ),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (imageUris.isNotEmpty()) MatchedBg else CardBg
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (imageUris.isNotEmpty()) {
                        Icon(Icons.Default.CheckCircle, null, tint = MatchedText, modifier = Modifier.size(32.dp))
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "${imageUris.size} صورة محددة",
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = imageNames.joinToString("، "),
                            color = ExcludedText,
                            fontSize = 12.sp
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    Button(
                        onClick = { imagesLauncher.launch(arrayOf("image/*")) },
                        colors = ButtonDefaults.buttonColors(containerColor = Primary)
                    ) {
                        Icon(Icons.Default.Image, null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (imageUris.isEmpty()) "اختر صورة أو أكثر" else "تغيير الصور")
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Button(
                onClick = { viewModel.createScheduleAndStartAnalysis() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                enabled = (pdfUri != null || examImageUris.isNotEmpty()) && imageUris.isNotEmpty() && pdfError == null && !isCreating && !downloading,
                colors = ButtonDefaults.buttonColors(containerColor = Accent),
                shape = RoundedCornerShape(12.dp)
            ) {
                if (isCreating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        color = Color.White
                    )
                } else {
                    Icon(Icons.Default.PlayArrow, null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("تحليل الجداول", fontSize = 18.sp)
                }
            }
        }
    }
}
