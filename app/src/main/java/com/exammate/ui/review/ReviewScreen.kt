package com.exammate.ui.review

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.exammate.ExamMateApp
import com.exammate.domain.model.Exam
import com.exammate.domain.model.MatchMethod
import com.exammate.domain.model.MatchStatus
import com.exammate.ui.theme.*
import com.exammate.util.TimeUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReviewScreen(
    scheduleId: Long,
    onConfirm: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val app = context.applicationContext as ExamMateApp
    val viewModel: ReviewViewModel = viewModel(
        factory = ReviewViewModel.Factory(app.repository, scheduleId)
    )

    val discard = { viewModel.finish(false, onBack) }
    androidx.activity.compose.BackHandler(onBack = discard)
    val exams by viewModel.exams.collectAsState()
    var editingExam by remember { mutableStateOf<Exam?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("مراجعة النتائج") },
                navigationIcon = {
                    IconButton(onClick = discard) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "رجوع")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Primary,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White
                )
            )
        },
        bottomBar = {
            Surface(
                shadowElevation = 8.dp,
                color = CardBg
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = discard,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("رجوع")
                    }
                    Button(
                        onClick = {
                            viewModel.finish(true, onConfirm)
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = Accent)
                    ) {
                        Icon(Icons.Default.Check, null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("تأكيد وحفظ")
                    }
                }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(vertical = 16.dp)
        ) {
            item {
                ReviewSummaryCard(exams)
                val report = remember(scheduleId) { context.getSharedPreferences("exam_mate_temp", 0)
                    .getString("import_report_$scheduleId", null) }
                if (report != null) Text(report, modifier = Modifier.padding(top = 8.dp), fontSize = 14.sp)
            }

            if (exams.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = NeedsReviewBg)
                    ) {
                        Text(
                            text = "لم يتم استخراج مواد تلقائياً. تأكد من تثبيت ملفات اللغة المحلية أو وضوح الصورة.",
                            color = NeedsReviewText,
                            modifier = Modifier.padding(16.dp),
                            fontSize = 14.sp
                        )
                    }
                }
            }

            items(exams, key = { it.id }) { exam ->
                ExamReviewCard(
                    exam = exam,
                    onEdit = { editingExam = exam }
                )
            }
        }
    }

    editingExam?.let { exam ->
        EditExamDialog(
            exam = exam,
            onDismiss = { editingExam = null },
            onSave = { updated ->
                viewModel.updateExam(updated)
                editingExam = null
            }
        )
    }
}

@Composable
fun ReviewSummaryCard(exams: List<Exam>) {
    val matched = exams.count { it.matchStatus == MatchStatus.MATCHED }
    val needsReview = exams.count { it.matchStatus == MatchStatus.NEEDS_REVIEW }
    val notFound = exams.count { it.matchStatus == MatchStatus.NOT_FOUND }
    val excluded = exams.count { it.matchStatus == MatchStatus.EXCLUDED }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = CardBg),
        elevation = CardDefaults.cardElevation(2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("ملخص التحليل", fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                StatusChip("مطابقة", matched, MatchedBg, MatchedText)
                StatusChip("مراجعة", needsReview, NeedsReviewBg, NeedsReviewText)
                StatusChip("غير موجودة", notFound, NotFoundBg, NotFoundText)
                StatusChip("مستثناة", excluded, ExcludedBg, ExcludedText)
            }
        }
    }
}

@Composable
fun StatusChip(
    label: String,
    count: Int,
    bgColor: Color,
    textColor: Color
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Text(
            text = count.toString(),
            fontWeight = FontWeight.Bold,
            fontSize = 20.sp,
            color = textColor
        )
        Text(
            text = label,
            fontSize = 11.sp,
            color = textColor
        )
    }
}

@Composable
fun ExamReviewCard(
    exam: Exam,
    onEdit: () -> Unit
) {
    val (bgColor, textColor, statusLabel) = when (exam.matchStatus) {
        MatchStatus.MATCHED -> Triple(MatchedBg, MatchedText, "مطابقة")
        MatchStatus.NEEDS_REVIEW -> Triple(NeedsReviewBg, NeedsReviewText, "تحتاج مراجعة")
        MatchStatus.NOT_FOUND -> Triple(NotFoundBg, NotFoundText, "غير موجودة")
        MatchStatus.EXCLUDED -> Triple(ExcludedBg, ExcludedText, "مستثناة")
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = CardBg),
        elevation = CardDefaults.cardElevation(1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = exam.courseName,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                    if (exam.courseCode.isNotBlank()) {
                        Text(
                            text = "رقم المادة: ${exam.courseCode}",
                            color = ExcludedText,
                            fontSize = 13.sp
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(bgColor)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = statusLabel,
                            color = textColor,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Default.Edit, contentDescription = "تعديل", tint = Primary)
                    }
                }
            }

            if (exam.notes.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = exam.notes,
                    color = textColor,
                    fontSize = 12.sp
                )
            }

            if (exam.sourcePage > 0) {
                Text(
                    text = "المصدر: ${exam.matchMethod.arabicLabel} • صفحة ${exam.sourcePage}",
                    color = ExcludedText,
                    fontSize = 12.sp
                )
            }

            if (exam.examDate.isNotBlank() || exam.examStart.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = DividerColor)
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (exam.examDate.isNotBlank()) {
                        Column {
                            Text("التاريخ", fontSize = 12.sp, color = ExcludedText)
                            Text(TimeUtils.formatDateForDisplay(exam.examDate), fontWeight = FontWeight.Medium)
                        }
                    }
                    if (exam.examDay.isNotBlank()) {
                        Column {
                            Text("اليوم", fontSize = 12.sp, color = ExcludedText)
                            Text(exam.examDay, fontWeight = FontWeight.Medium)
                        }
                    }
                    if (exam.examStart.isNotBlank()) {
                        Column {
                            Text("الوقت", fontSize = 12.sp, color = ExcludedText)
                            Text(
                                "${TimeUtils.displayInterval(exam.examStart, exam.examEnd)}",
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EditExamDialog(
    exam: Exam,
    onDismiss: () -> Unit,
    onSave: (Exam) -> Unit
) {
    var courseName by remember { mutableStateOf(exam.courseName) }
    var courseCode by remember { mutableStateOf(exam.courseCode) }
    var examDate by remember { mutableStateOf(exam.examDate) }
    var examStart by remember { mutableStateOf(exam.examStart) }
    var examEnd by remember { mutableStateOf(exam.examEnd) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تعديل بيانات الاختبار") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = courseName,
                    onValueChange = { courseName = it },
                    label = { Text("اسم المادة") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = courseCode,
                    onValueChange = { courseCode = it },
                    label = { Text("رقم المادة") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = examDate,
                    onValueChange = { examDate = it },
                    label = { Text("التاريخ (yyyy-MM-dd)") },
                    singleLine = true
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = examStart,
                        onValueChange = { examStart = it },
                        label = { Text("من (HH:mm)") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = examEnd,
                        onValueChange = { examEnd = it },
                        label = { Text("إلى (HH:mm)") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val parsedDate = TimeUtils.parseArabicDate(examDate) ?: examDate.trim()
                val dayName = TimeUtils.getDayNameFromDate(parsedDate)
                onSave(
                    exam.copy(
                        courseName = courseName.trim(),
                        courseCode = courseCode.trim(),
                        examDate = parsedDate,
                        examDay = dayName,
                        examStart = examStart.trim(),
                        examEnd = examEnd.trim(),
                        matchMethod = MatchMethod.MANUAL,
                        matchStatus = if (parsedDate.isNotBlank() && examStart.isNotBlank()) {
                            MatchStatus.MATCHED
                        } else {
                            exam.matchStatus
                        },
                        notes = "تم التعديل يدوياً"
                    )
                )
            }) {
                Text("حفظ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء")
            }
        }
    )
}
