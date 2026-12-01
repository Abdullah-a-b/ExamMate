package com.exammate.ui.examschedule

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.exammate.ExamMateApp
import com.exammate.domain.model.Exam
import com.exammate.domain.model.MatchStatus
import com.exammate.ui.review.EditExamDialog
import com.exammate.ui.theme.*
import com.exammate.util.TimeUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExamScheduleScreen(
    scheduleId: Long,
    onReview: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val app = context.applicationContext as ExamMateApp
    val viewModel: ExamScheduleViewModel = viewModel(
        factory = ExamScheduleViewModel.Factory(app.repository, scheduleId)
    )

    val exams by viewModel.exams.collectAsState()
    val displayExams = exams.filter { it.matchStatus != MatchStatus.EXCLUDED }

    var selectedExam by remember { mutableStateOf<Exam?>(null) }
    var editingExam by remember { mutableStateOf<Exam?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("جدول اختباراتي") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "رجوع")
                    }
                },
                actions = {
                    IconButton(onClick = onReview) {
                        Icon(Icons.Default.EditNote, contentDescription = "مراجعة", tint = Color.White)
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
        if (displayExams.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Default.EventBusy,
                        contentDescription = null,
                        modifier = Modifier.size(64.dp),
                        tint = ExcludedText
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text("لا توجد اختبارات", fontSize = 18.sp, color = ExcludedText)
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(vertical = 16.dp)
            ) {
                val groupedExams = displayExams.groupBy { it.examDate }

                groupedExams.forEach { (date, dateExams) ->
                    item(key = "header_$date") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.CalendarToday,
                                contentDescription = null,
                                tint = Primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            val headerText = if (date.isBlank()) {
                                "بدون تاريخ محدد"
                            } else {
                                "${TimeUtils.formatDateForDisplay(date)} - ${TimeUtils.getDayNameFromDate(date)}"
                            }
                            Text(
                                text = headerText,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = Primary
                            )
                        }
                    }
                    items(dateExams, key = { it.id }) { exam ->
                        ExamCard(
                            exam = exam,
                            onClick = { selectedExam = exam }
                        )
                    }
                }
            }
        }
    }

    selectedExam?.let { exam ->
        AlertDialog(
            onDismissRequest = { selectedExam = null },
            title = { Text(exam.courseName) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (exam.courseCode.isNotBlank()) {
                        Text("رقم المادة: ${exam.courseCode}")
                    }
                    Text("الحالة: ${exam.matchStatus.arabicLabel}")
                    Text("طريقة المطابقة: ${exam.matchMethod.arabicLabel}")
                    if (exam.sourcePage > 0) {
                        Text("الصفحة المصدرية: ${exam.sourcePage}")
                    }
                    if (exam.examDate.isNotBlank()) {
                        Text("التاريخ: ${TimeUtils.formatDateForDisplay(exam.examDate)} (${exam.examDay})")
                    }
                    if (exam.examStart.isNotBlank()) {
                        Text("الوقت: ${exam.examStart}${if (exam.examEnd.isNotBlank()) " - ${exam.examEnd}" else ""}")
                    }
                    if (exam.notes.isNotBlank()) {
                        Text("ملاحظات: ${exam.notes}", color = NeedsReviewText)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    editingExam = exam
                    selectedExam = null
                }) {
                    Text("تعديل")
                }
            },
            dismissButton = {
                Row {
                    TextButton(
                        onClick = {
                            viewModel.deleteExam(exam)
                            selectedExam = null
                        },
                        colors = ButtonDefaults.textButtonColors(contentColor = NotFoundText)
                    ) {
                        Text("حذف")
                    }
                    TextButton(onClick = { selectedExam = null }) {
                        Text("إغلاق")
                    }
                }
            }
        )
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
fun ExamCard(
    exam: Exam,
    onClick: () -> Unit
) {
    val statusColor = when (exam.matchStatus) {
        MatchStatus.MATCHED -> MatchedText
        MatchStatus.NEEDS_REVIEW -> NeedsReviewText
        MatchStatus.NOT_FOUND -> NotFoundText
        MatchStatus.EXCLUDED -> ExcludedText
    }

    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = CardBg),
        elevation = CardDefaults.cardElevation(2.dp),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .fillMaxHeight()
                    .background(statusColor)
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Text(
                    text = exam.courseName,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
                if (exam.courseCode.isNotBlank()) {
                    Text(
                        text = exam.courseCode,
                        color = ExcludedText,
                        fontSize = 13.sp
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (exam.examStart.isNotBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.AccessTime,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = Primary
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "${exam.examStart}${if (exam.examEnd.isNotBlank()) " - ${exam.examEnd}" else ""}",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                    if (exam.matchStatus == MatchStatus.NEEDS_REVIEW) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.Warning,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = NeedsReviewText
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "تحتاج مراجعة",
                                fontSize = 12.sp,
                                color = NeedsReviewText
                            )
                        }
                    } else if (exam.matchStatus == MatchStatus.NOT_FOUND) {
                        Text(
                            text = "غير موجودة بالجدول",
                            fontSize = 12.sp,
                            color = NotFoundText
                        )
                    }
                }
            }
        }
    }
}
