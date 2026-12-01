package com.exammate.data.local.dao;

import android.database.Cursor;
import android.os.CancellationSignal;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.CoroutinesRoom;
import androidx.room.EntityDeletionOrUpdateAdapter;
import androidx.room.EntityInsertionAdapter;
import androidx.room.RoomDatabase;
import androidx.room.RoomSQLiteQuery;
import androidx.room.SharedSQLiteStatement;
import androidx.room.util.CursorUtil;
import androidx.room.util.DBUtil;
import androidx.sqlite.db.SupportSQLiteStatement;
import com.exammate.data.local.entity.CourseEntity;
import com.exammate.data.local.entity.ExamEntity;
import com.exammate.data.local.entity.ExamSlotEntity;
import com.exammate.data.local.entity.ScheduleEntity;
import java.lang.Class;
import java.lang.Exception;
import java.lang.Long;
import java.lang.Object;
import java.lang.Override;
import java.lang.String;
import java.lang.SuppressWarnings;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import javax.annotation.processing.Generated;
import kotlin.Unit;
import kotlin.coroutines.Continuation;
import kotlinx.coroutines.flow.Flow;

@Generated("androidx.room.RoomProcessor")
@SuppressWarnings({"unchecked", "deprecation"})
public final class ExamMateDao_Impl implements ExamMateDao {
  private final RoomDatabase __db;

  private final EntityInsertionAdapter<ScheduleEntity> __insertionAdapterOfScheduleEntity;

  private final EntityInsertionAdapter<CourseEntity> __insertionAdapterOfCourseEntity;

  private final EntityInsertionAdapter<ExamSlotEntity> __insertionAdapterOfExamSlotEntity;

  private final EntityInsertionAdapter<ExamEntity> __insertionAdapterOfExamEntity;

  private final EntityDeletionOrUpdateAdapter<ScheduleEntity> __deletionAdapterOfScheduleEntity;

  private final EntityDeletionOrUpdateAdapter<CourseEntity> __deletionAdapterOfCourseEntity;

  private final EntityDeletionOrUpdateAdapter<ExamEntity> __deletionAdapterOfExamEntity;

  private final EntityDeletionOrUpdateAdapter<ScheduleEntity> __updateAdapterOfScheduleEntity;

  private final EntityDeletionOrUpdateAdapter<CourseEntity> __updateAdapterOfCourseEntity;

  private final EntityDeletionOrUpdateAdapter<ExamEntity> __updateAdapterOfExamEntity;

  private final SharedSQLiteStatement __preparedStmtOfDeleteCoursesBySchedule;

  private final SharedSQLiteStatement __preparedStmtOfDeleteExamSlotsBySchedule;

  private final SharedSQLiteStatement __preparedStmtOfDeleteExamsBySchedule;

  public ExamMateDao_Impl(@NonNull final RoomDatabase __db) {
    this.__db = __db;
    this.__insertionAdapterOfScheduleEntity = new EntityInsertionAdapter<ScheduleEntity>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "INSERT OR REPLACE INTO `schedules` (`id`,`name`,`createdAt`,`updatedAt`,`pdfFileName`,`imageFileName`,`pdfPageCount`,`isComplete`) VALUES (nullif(?, 0),?,?,?,?,?,?,?)";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final ScheduleEntity entity) {
        statement.bindLong(1, entity.getId());
        statement.bindString(2, entity.getName());
        statement.bindLong(3, entity.getCreatedAt());
        statement.bindLong(4, entity.getUpdatedAt());
        statement.bindString(5, entity.getPdfFileName());
        statement.bindString(6, entity.getImageFileName());
        statement.bindLong(7, entity.getPdfPageCount());
        final int _tmp = entity.isComplete() ? 1 : 0;
        statement.bindLong(8, _tmp);
      }
    };
    this.__insertionAdapterOfCourseEntity = new EntityInsertionAdapter<CourseEntity>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "INSERT OR REPLACE INTO `courses` (`id`,`courseCodeRaw`,`courseCodeNormalized`,`courseName`,`days`,`lectureStart`,`deliveryMode`,`lectureEndCalculated`,`sectionNumber`,`creditHours`,`instructor`,`department`,`excluded`,`sourceImageId`,`scheduleId`) VALUES (nullif(?, 0),?,?,?,?,?,?,?,?,?,?,?,?,?,?)";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final CourseEntity entity) {
        statement.bindLong(1, entity.getId());
        statement.bindString(2, entity.getCourseCodeRaw());
        statement.bindString(3, entity.getCourseCodeNormalized());
        statement.bindString(4, entity.getCourseName());
        statement.bindString(5, entity.getDays());
        statement.bindString(6, entity.getLectureStart());
        statement.bindString(7, entity.getDeliveryMode());
        statement.bindString(8, entity.getLectureEndCalculated());
        statement.bindString(9, entity.getSectionNumber());
        statement.bindLong(10, entity.getCreditHours());
        statement.bindString(11, entity.getInstructor());
        statement.bindString(12, entity.getDepartment());
        final int _tmp = entity.getExcluded() ? 1 : 0;
        statement.bindLong(13, _tmp);
        statement.bindLong(14, entity.getSourceImageId());
        statement.bindLong(15, entity.getScheduleId());
      }
    };
    this.__insertionAdapterOfExamSlotEntity = new EntityInsertionAdapter<ExamSlotEntity>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "INSERT OR REPLACE INTO `exam_slots` (`id`,`timetablePage`,`dayGroup`,`dayGroupNormalized`,`lectureStart`,`lectureEnd`,`examDate`,`examStart`,`examEnd`,`tableType`,`courseCode`,`courseName`,`scheduleId`) VALUES (nullif(?, 0),?,?,?,?,?,?,?,?,?,?,?,?)";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final ExamSlotEntity entity) {
        statement.bindLong(1, entity.getId());
        statement.bindLong(2, entity.getTimetablePage());
        statement.bindString(3, entity.getDayGroup());
        statement.bindString(4, entity.getDayGroupNormalized());
        statement.bindString(5, entity.getLectureStart());
        statement.bindString(6, entity.getLectureEnd());
        statement.bindString(7, entity.getExamDate());
        statement.bindString(8, entity.getExamStart());
        statement.bindString(9, entity.getExamEnd());
        statement.bindString(10, entity.getTableType());
        statement.bindString(11, entity.getCourseCode());
        statement.bindString(12, entity.getCourseName());
        statement.bindLong(13, entity.getScheduleId());
      }
    };
    this.__insertionAdapterOfExamEntity = new EntityInsertionAdapter<ExamEntity>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "INSERT OR REPLACE INTO `exams` (`id`,`courseId`,`courseName`,`courseCode`,`examDate`,`examDay`,`examStart`,`examEnd`,`matchMethod`,`matchStatus`,`confidence`,`sourcePage`,`sourceSlotId`,`notes`,`scheduleId`) VALUES (nullif(?, 0),?,?,?,?,?,?,?,?,?,?,?,?,?,?)";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final ExamEntity entity) {
        statement.bindLong(1, entity.getId());
        statement.bindLong(2, entity.getCourseId());
        statement.bindString(3, entity.getCourseName());
        statement.bindString(4, entity.getCourseCode());
        statement.bindString(5, entity.getExamDate());
        statement.bindString(6, entity.getExamDay());
        statement.bindString(7, entity.getExamStart());
        statement.bindString(8, entity.getExamEnd());
        statement.bindString(9, entity.getMatchMethod());
        statement.bindString(10, entity.getMatchStatus());
        statement.bindDouble(11, entity.getConfidence());
        statement.bindLong(12, entity.getSourcePage());
        statement.bindLong(13, entity.getSourceSlotId());
        statement.bindString(14, entity.getNotes());
        statement.bindLong(15, entity.getScheduleId());
      }
    };
    this.__deletionAdapterOfScheduleEntity = new EntityDeletionOrUpdateAdapter<ScheduleEntity>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "DELETE FROM `schedules` WHERE `id` = ?";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final ScheduleEntity entity) {
        statement.bindLong(1, entity.getId());
      }
    };
    this.__deletionAdapterOfCourseEntity = new EntityDeletionOrUpdateAdapter<CourseEntity>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "DELETE FROM `courses` WHERE `id` = ?";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final CourseEntity entity) {
        statement.bindLong(1, entity.getId());
      }
    };
    this.__deletionAdapterOfExamEntity = new EntityDeletionOrUpdateAdapter<ExamEntity>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "DELETE FROM `exams` WHERE `id` = ?";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final ExamEntity entity) {
        statement.bindLong(1, entity.getId());
      }
    };
    this.__updateAdapterOfScheduleEntity = new EntityDeletionOrUpdateAdapter<ScheduleEntity>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "UPDATE OR ABORT `schedules` SET `id` = ?,`name` = ?,`createdAt` = ?,`updatedAt` = ?,`pdfFileName` = ?,`imageFileName` = ?,`pdfPageCount` = ?,`isComplete` = ? WHERE `id` = ?";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final ScheduleEntity entity) {
        statement.bindLong(1, entity.getId());
        statement.bindString(2, entity.getName());
        statement.bindLong(3, entity.getCreatedAt());
        statement.bindLong(4, entity.getUpdatedAt());
        statement.bindString(5, entity.getPdfFileName());
        statement.bindString(6, entity.getImageFileName());
        statement.bindLong(7, entity.getPdfPageCount());
        final int _tmp = entity.isComplete() ? 1 : 0;
        statement.bindLong(8, _tmp);
        statement.bindLong(9, entity.getId());
      }
    };
    this.__updateAdapterOfCourseEntity = new EntityDeletionOrUpdateAdapter<CourseEntity>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "UPDATE OR ABORT `courses` SET `id` = ?,`courseCodeRaw` = ?,`courseCodeNormalized` = ?,`courseName` = ?,`days` = ?,`lectureStart` = ?,`deliveryMode` = ?,`lectureEndCalculated` = ?,`sectionNumber` = ?,`creditHours` = ?,`instructor` = ?,`department` = ?,`excluded` = ?,`sourceImageId` = ?,`scheduleId` = ? WHERE `id` = ?";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final CourseEntity entity) {
        statement.bindLong(1, entity.getId());
        statement.bindString(2, entity.getCourseCodeRaw());
        statement.bindString(3, entity.getCourseCodeNormalized());
        statement.bindString(4, entity.getCourseName());
        statement.bindString(5, entity.getDays());
        statement.bindString(6, entity.getLectureStart());
        statement.bindString(7, entity.getDeliveryMode());
        statement.bindString(8, entity.getLectureEndCalculated());
        statement.bindString(9, entity.getSectionNumber());
        statement.bindLong(10, entity.getCreditHours());
        statement.bindString(11, entity.getInstructor());
        statement.bindString(12, entity.getDepartment());
        final int _tmp = entity.getExcluded() ? 1 : 0;
        statement.bindLong(13, _tmp);
        statement.bindLong(14, entity.getSourceImageId());
        statement.bindLong(15, entity.getScheduleId());
        statement.bindLong(16, entity.getId());
      }
    };
    this.__updateAdapterOfExamEntity = new EntityDeletionOrUpdateAdapter<ExamEntity>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "UPDATE OR ABORT `exams` SET `id` = ?,`courseId` = ?,`courseName` = ?,`courseCode` = ?,`examDate` = ?,`examDay` = ?,`examStart` = ?,`examEnd` = ?,`matchMethod` = ?,`matchStatus` = ?,`confidence` = ?,`sourcePage` = ?,`sourceSlotId` = ?,`notes` = ?,`scheduleId` = ? WHERE `id` = ?";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final ExamEntity entity) {
        statement.bindLong(1, entity.getId());
        statement.bindLong(2, entity.getCourseId());
        statement.bindString(3, entity.getCourseName());
        statement.bindString(4, entity.getCourseCode());
        statement.bindString(5, entity.getExamDate());
        statement.bindString(6, entity.getExamDay());
        statement.bindString(7, entity.getExamStart());
        statement.bindString(8, entity.getExamEnd());
        statement.bindString(9, entity.getMatchMethod());
        statement.bindString(10, entity.getMatchStatus());
        statement.bindDouble(11, entity.getConfidence());
        statement.bindLong(12, entity.getSourcePage());
        statement.bindLong(13, entity.getSourceSlotId());
        statement.bindString(14, entity.getNotes());
        statement.bindLong(15, entity.getScheduleId());
        statement.bindLong(16, entity.getId());
      }
    };
    this.__preparedStmtOfDeleteCoursesBySchedule = new SharedSQLiteStatement(__db) {
      @Override
      @NonNull
      public String createQuery() {
        final String _query = "DELETE FROM courses WHERE scheduleId = ?";
        return _query;
      }
    };
    this.__preparedStmtOfDeleteExamSlotsBySchedule = new SharedSQLiteStatement(__db) {
      @Override
      @NonNull
      public String createQuery() {
        final String _query = "DELETE FROM exam_slots WHERE scheduleId = ?";
        return _query;
      }
    };
    this.__preparedStmtOfDeleteExamsBySchedule = new SharedSQLiteStatement(__db) {
      @Override
      @NonNull
      public String createQuery() {
        final String _query = "DELETE FROM exams WHERE scheduleId = ?";
        return _query;
      }
    };
  }

  @Override
  public Object insertSchedule(final ScheduleEntity schedule,
      final Continuation<? super Long> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Long>() {
      @Override
      @NonNull
      public Long call() throws Exception {
        __db.beginTransaction();
        try {
          final Long _result = __insertionAdapterOfScheduleEntity.insertAndReturnId(schedule);
          __db.setTransactionSuccessful();
          return _result;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object insertCourses(final List<CourseEntity> courses,
      final Continuation<? super List<Long>> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<List<Long>>() {
      @Override
      @NonNull
      public List<Long> call() throws Exception {
        __db.beginTransaction();
        try {
          final List<Long> _result = __insertionAdapterOfCourseEntity.insertAndReturnIdsList(courses);
          __db.setTransactionSuccessful();
          return _result;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object insertCourse(final CourseEntity course,
      final Continuation<? super Long> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Long>() {
      @Override
      @NonNull
      public Long call() throws Exception {
        __db.beginTransaction();
        try {
          final Long _result = __insertionAdapterOfCourseEntity.insertAndReturnId(course);
          __db.setTransactionSuccessful();
          return _result;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object insertExamSlots(final List<ExamSlotEntity> slots,
      final Continuation<? super List<Long>> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<List<Long>>() {
      @Override
      @NonNull
      public List<Long> call() throws Exception {
        __db.beginTransaction();
        try {
          final List<Long> _result = __insertionAdapterOfExamSlotEntity.insertAndReturnIdsList(slots);
          __db.setTransactionSuccessful();
          return _result;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object insertExams(final List<ExamEntity> exams,
      final Continuation<? super List<Long>> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<List<Long>>() {
      @Override
      @NonNull
      public List<Long> call() throws Exception {
        __db.beginTransaction();
        try {
          final List<Long> _result = __insertionAdapterOfExamEntity.insertAndReturnIdsList(exams);
          __db.setTransactionSuccessful();
          return _result;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object insertExam(final ExamEntity exam, final Continuation<? super Long> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Long>() {
      @Override
      @NonNull
      public Long call() throws Exception {
        __db.beginTransaction();
        try {
          final Long _result = __insertionAdapterOfExamEntity.insertAndReturnId(exam);
          __db.setTransactionSuccessful();
          return _result;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object deleteSchedule(final ScheduleEntity schedule,
      final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        __db.beginTransaction();
        try {
          __deletionAdapterOfScheduleEntity.handle(schedule);
          __db.setTransactionSuccessful();
          return Unit.INSTANCE;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object deleteCourse(final CourseEntity course,
      final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        __db.beginTransaction();
        try {
          __deletionAdapterOfCourseEntity.handle(course);
          __db.setTransactionSuccessful();
          return Unit.INSTANCE;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object deleteExam(final ExamEntity exam, final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        __db.beginTransaction();
        try {
          __deletionAdapterOfExamEntity.handle(exam);
          __db.setTransactionSuccessful();
          return Unit.INSTANCE;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object updateSchedule(final ScheduleEntity schedule,
      final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        __db.beginTransaction();
        try {
          __updateAdapterOfScheduleEntity.handle(schedule);
          __db.setTransactionSuccessful();
          return Unit.INSTANCE;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object updateCourse(final CourseEntity course,
      final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        __db.beginTransaction();
        try {
          __updateAdapterOfCourseEntity.handle(course);
          __db.setTransactionSuccessful();
          return Unit.INSTANCE;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object updateExam(final ExamEntity exam, final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        __db.beginTransaction();
        try {
          __updateAdapterOfExamEntity.handle(exam);
          __db.setTransactionSuccessful();
          return Unit.INSTANCE;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object deleteCoursesBySchedule(final long scheduleId,
      final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        final SupportSQLiteStatement _stmt = __preparedStmtOfDeleteCoursesBySchedule.acquire();
        int _argIndex = 1;
        _stmt.bindLong(_argIndex, scheduleId);
        try {
          __db.beginTransaction();
          try {
            _stmt.executeUpdateDelete();
            __db.setTransactionSuccessful();
            return Unit.INSTANCE;
          } finally {
            __db.endTransaction();
          }
        } finally {
          __preparedStmtOfDeleteCoursesBySchedule.release(_stmt);
        }
      }
    }, $completion);
  }

  @Override
  public Object deleteExamSlotsBySchedule(final long scheduleId,
      final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        final SupportSQLiteStatement _stmt = __preparedStmtOfDeleteExamSlotsBySchedule.acquire();
        int _argIndex = 1;
        _stmt.bindLong(_argIndex, scheduleId);
        try {
          __db.beginTransaction();
          try {
            _stmt.executeUpdateDelete();
            __db.setTransactionSuccessful();
            return Unit.INSTANCE;
          } finally {
            __db.endTransaction();
          }
        } finally {
          __preparedStmtOfDeleteExamSlotsBySchedule.release(_stmt);
        }
      }
    }, $completion);
  }

  @Override
  public Object deleteExamsBySchedule(final long scheduleId,
      final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        final SupportSQLiteStatement _stmt = __preparedStmtOfDeleteExamsBySchedule.acquire();
        int _argIndex = 1;
        _stmt.bindLong(_argIndex, scheduleId);
        try {
          __db.beginTransaction();
          try {
            _stmt.executeUpdateDelete();
            __db.setTransactionSuccessful();
            return Unit.INSTANCE;
          } finally {
            __db.endTransaction();
          }
        } finally {
          __preparedStmtOfDeleteExamsBySchedule.release(_stmt);
        }
      }
    }, $completion);
  }

  @Override
  public Flow<List<ScheduleEntity>> getAllSchedules() {
    final String _sql = "SELECT * FROM schedules ORDER BY createdAt DESC";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 0);
    return CoroutinesRoom.createFlow(__db, false, new String[] {"schedules"}, new Callable<List<ScheduleEntity>>() {
      @Override
      @NonNull
      public List<ScheduleEntity> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfName = CursorUtil.getColumnIndexOrThrow(_cursor, "name");
          final int _cursorIndexOfCreatedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "createdAt");
          final int _cursorIndexOfUpdatedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "updatedAt");
          final int _cursorIndexOfPdfFileName = CursorUtil.getColumnIndexOrThrow(_cursor, "pdfFileName");
          final int _cursorIndexOfImageFileName = CursorUtil.getColumnIndexOrThrow(_cursor, "imageFileName");
          final int _cursorIndexOfPdfPageCount = CursorUtil.getColumnIndexOrThrow(_cursor, "pdfPageCount");
          final int _cursorIndexOfIsComplete = CursorUtil.getColumnIndexOrThrow(_cursor, "isComplete");
          final List<ScheduleEntity> _result = new ArrayList<ScheduleEntity>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final ScheduleEntity _item;
            final long _tmpId;
            _tmpId = _cursor.getLong(_cursorIndexOfId);
            final String _tmpName;
            _tmpName = _cursor.getString(_cursorIndexOfName);
            final long _tmpCreatedAt;
            _tmpCreatedAt = _cursor.getLong(_cursorIndexOfCreatedAt);
            final long _tmpUpdatedAt;
            _tmpUpdatedAt = _cursor.getLong(_cursorIndexOfUpdatedAt);
            final String _tmpPdfFileName;
            _tmpPdfFileName = _cursor.getString(_cursorIndexOfPdfFileName);
            final String _tmpImageFileName;
            _tmpImageFileName = _cursor.getString(_cursorIndexOfImageFileName);
            final int _tmpPdfPageCount;
            _tmpPdfPageCount = _cursor.getInt(_cursorIndexOfPdfPageCount);
            final boolean _tmpIsComplete;
            final int _tmp;
            _tmp = _cursor.getInt(_cursorIndexOfIsComplete);
            _tmpIsComplete = _tmp != 0;
            _item = new ScheduleEntity(_tmpId,_tmpName,_tmpCreatedAt,_tmpUpdatedAt,_tmpPdfFileName,_tmpImageFileName,_tmpPdfPageCount,_tmpIsComplete);
            _result.add(_item);
          }
          return _result;
        } finally {
          _cursor.close();
        }
      }

      @Override
      protected void finalize() {
        _statement.release();
      }
    });
  }

  @Override
  public Object getScheduleById(final long id,
      final Continuation<? super ScheduleEntity> $completion) {
    final String _sql = "SELECT * FROM schedules WHERE id = ?";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 1);
    int _argIndex = 1;
    _statement.bindLong(_argIndex, id);
    final CancellationSignal _cancellationSignal = DBUtil.createCancellationSignal();
    return CoroutinesRoom.execute(__db, false, _cancellationSignal, new Callable<ScheduleEntity>() {
      @Override
      @Nullable
      public ScheduleEntity call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfName = CursorUtil.getColumnIndexOrThrow(_cursor, "name");
          final int _cursorIndexOfCreatedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "createdAt");
          final int _cursorIndexOfUpdatedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "updatedAt");
          final int _cursorIndexOfPdfFileName = CursorUtil.getColumnIndexOrThrow(_cursor, "pdfFileName");
          final int _cursorIndexOfImageFileName = CursorUtil.getColumnIndexOrThrow(_cursor, "imageFileName");
          final int _cursorIndexOfPdfPageCount = CursorUtil.getColumnIndexOrThrow(_cursor, "pdfPageCount");
          final int _cursorIndexOfIsComplete = CursorUtil.getColumnIndexOrThrow(_cursor, "isComplete");
          final ScheduleEntity _result;
          if (_cursor.moveToFirst()) {
            final long _tmpId;
            _tmpId = _cursor.getLong(_cursorIndexOfId);
            final String _tmpName;
            _tmpName = _cursor.getString(_cursorIndexOfName);
            final long _tmpCreatedAt;
            _tmpCreatedAt = _cursor.getLong(_cursorIndexOfCreatedAt);
            final long _tmpUpdatedAt;
            _tmpUpdatedAt = _cursor.getLong(_cursorIndexOfUpdatedAt);
            final String _tmpPdfFileName;
            _tmpPdfFileName = _cursor.getString(_cursorIndexOfPdfFileName);
            final String _tmpImageFileName;
            _tmpImageFileName = _cursor.getString(_cursorIndexOfImageFileName);
            final int _tmpPdfPageCount;
            _tmpPdfPageCount = _cursor.getInt(_cursorIndexOfPdfPageCount);
            final boolean _tmpIsComplete;
            final int _tmp;
            _tmp = _cursor.getInt(_cursorIndexOfIsComplete);
            _tmpIsComplete = _tmp != 0;
            _result = new ScheduleEntity(_tmpId,_tmpName,_tmpCreatedAt,_tmpUpdatedAt,_tmpPdfFileName,_tmpImageFileName,_tmpPdfPageCount,_tmpIsComplete);
          } else {
            _result = null;
          }
          return _result;
        } finally {
          _cursor.close();
          _statement.release();
        }
      }
    }, $completion);
  }

  @Override
  public Flow<List<CourseEntity>> getCoursesBySchedule(final long scheduleId) {
    final String _sql = "SELECT * FROM courses WHERE scheduleId = ?";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 1);
    int _argIndex = 1;
    _statement.bindLong(_argIndex, scheduleId);
    return CoroutinesRoom.createFlow(__db, false, new String[] {"courses"}, new Callable<List<CourseEntity>>() {
      @Override
      @NonNull
      public List<CourseEntity> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfCourseCodeRaw = CursorUtil.getColumnIndexOrThrow(_cursor, "courseCodeRaw");
          final int _cursorIndexOfCourseCodeNormalized = CursorUtil.getColumnIndexOrThrow(_cursor, "courseCodeNormalized");
          final int _cursorIndexOfCourseName = CursorUtil.getColumnIndexOrThrow(_cursor, "courseName");
          final int _cursorIndexOfDays = CursorUtil.getColumnIndexOrThrow(_cursor, "days");
          final int _cursorIndexOfLectureStart = CursorUtil.getColumnIndexOrThrow(_cursor, "lectureStart");
          final int _cursorIndexOfDeliveryMode = CursorUtil.getColumnIndexOrThrow(_cursor, "deliveryMode");
          final int _cursorIndexOfLectureEndCalculated = CursorUtil.getColumnIndexOrThrow(_cursor, "lectureEndCalculated");
          final int _cursorIndexOfSectionNumber = CursorUtil.getColumnIndexOrThrow(_cursor, "sectionNumber");
          final int _cursorIndexOfCreditHours = CursorUtil.getColumnIndexOrThrow(_cursor, "creditHours");
          final int _cursorIndexOfInstructor = CursorUtil.getColumnIndexOrThrow(_cursor, "instructor");
          final int _cursorIndexOfDepartment = CursorUtil.getColumnIndexOrThrow(_cursor, "department");
          final int _cursorIndexOfExcluded = CursorUtil.getColumnIndexOrThrow(_cursor, "excluded");
          final int _cursorIndexOfSourceImageId = CursorUtil.getColumnIndexOrThrow(_cursor, "sourceImageId");
          final int _cursorIndexOfScheduleId = CursorUtil.getColumnIndexOrThrow(_cursor, "scheduleId");
          final List<CourseEntity> _result = new ArrayList<CourseEntity>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final CourseEntity _item;
            final long _tmpId;
            _tmpId = _cursor.getLong(_cursorIndexOfId);
            final String _tmpCourseCodeRaw;
            _tmpCourseCodeRaw = _cursor.getString(_cursorIndexOfCourseCodeRaw);
            final String _tmpCourseCodeNormalized;
            _tmpCourseCodeNormalized = _cursor.getString(_cursorIndexOfCourseCodeNormalized);
            final String _tmpCourseName;
            _tmpCourseName = _cursor.getString(_cursorIndexOfCourseName);
            final String _tmpDays;
            _tmpDays = _cursor.getString(_cursorIndexOfDays);
            final String _tmpLectureStart;
            _tmpLectureStart = _cursor.getString(_cursorIndexOfLectureStart);
            final String _tmpDeliveryMode;
            _tmpDeliveryMode = _cursor.getString(_cursorIndexOfDeliveryMode);
            final String _tmpLectureEndCalculated;
            _tmpLectureEndCalculated = _cursor.getString(_cursorIndexOfLectureEndCalculated);
            final String _tmpSectionNumber;
            _tmpSectionNumber = _cursor.getString(_cursorIndexOfSectionNumber);
            final int _tmpCreditHours;
            _tmpCreditHours = _cursor.getInt(_cursorIndexOfCreditHours);
            final String _tmpInstructor;
            _tmpInstructor = _cursor.getString(_cursorIndexOfInstructor);
            final String _tmpDepartment;
            _tmpDepartment = _cursor.getString(_cursorIndexOfDepartment);
            final boolean _tmpExcluded;
            final int _tmp;
            _tmp = _cursor.getInt(_cursorIndexOfExcluded);
            _tmpExcluded = _tmp != 0;
            final long _tmpSourceImageId;
            _tmpSourceImageId = _cursor.getLong(_cursorIndexOfSourceImageId);
            final long _tmpScheduleId;
            _tmpScheduleId = _cursor.getLong(_cursorIndexOfScheduleId);
            _item = new CourseEntity(_tmpId,_tmpCourseCodeRaw,_tmpCourseCodeNormalized,_tmpCourseName,_tmpDays,_tmpLectureStart,_tmpDeliveryMode,_tmpLectureEndCalculated,_tmpSectionNumber,_tmpCreditHours,_tmpInstructor,_tmpDepartment,_tmpExcluded,_tmpSourceImageId,_tmpScheduleId);
            _result.add(_item);
          }
          return _result;
        } finally {
          _cursor.close();
        }
      }

      @Override
      protected void finalize() {
        _statement.release();
      }
    });
  }

  @Override
  public Object getCoursesByScheduleSync(final long scheduleId,
      final Continuation<? super List<CourseEntity>> $completion) {
    final String _sql = "SELECT * FROM courses WHERE scheduleId = ?";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 1);
    int _argIndex = 1;
    _statement.bindLong(_argIndex, scheduleId);
    final CancellationSignal _cancellationSignal = DBUtil.createCancellationSignal();
    return CoroutinesRoom.execute(__db, false, _cancellationSignal, new Callable<List<CourseEntity>>() {
      @Override
      @NonNull
      public List<CourseEntity> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfCourseCodeRaw = CursorUtil.getColumnIndexOrThrow(_cursor, "courseCodeRaw");
          final int _cursorIndexOfCourseCodeNormalized = CursorUtil.getColumnIndexOrThrow(_cursor, "courseCodeNormalized");
          final int _cursorIndexOfCourseName = CursorUtil.getColumnIndexOrThrow(_cursor, "courseName");
          final int _cursorIndexOfDays = CursorUtil.getColumnIndexOrThrow(_cursor, "days");
          final int _cursorIndexOfLectureStart = CursorUtil.getColumnIndexOrThrow(_cursor, "lectureStart");
          final int _cursorIndexOfDeliveryMode = CursorUtil.getColumnIndexOrThrow(_cursor, "deliveryMode");
          final int _cursorIndexOfLectureEndCalculated = CursorUtil.getColumnIndexOrThrow(_cursor, "lectureEndCalculated");
          final int _cursorIndexOfSectionNumber = CursorUtil.getColumnIndexOrThrow(_cursor, "sectionNumber");
          final int _cursorIndexOfCreditHours = CursorUtil.getColumnIndexOrThrow(_cursor, "creditHours");
          final int _cursorIndexOfInstructor = CursorUtil.getColumnIndexOrThrow(_cursor, "instructor");
          final int _cursorIndexOfDepartment = CursorUtil.getColumnIndexOrThrow(_cursor, "department");
          final int _cursorIndexOfExcluded = CursorUtil.getColumnIndexOrThrow(_cursor, "excluded");
          final int _cursorIndexOfSourceImageId = CursorUtil.getColumnIndexOrThrow(_cursor, "sourceImageId");
          final int _cursorIndexOfScheduleId = CursorUtil.getColumnIndexOrThrow(_cursor, "scheduleId");
          final List<CourseEntity> _result = new ArrayList<CourseEntity>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final CourseEntity _item;
            final long _tmpId;
            _tmpId = _cursor.getLong(_cursorIndexOfId);
            final String _tmpCourseCodeRaw;
            _tmpCourseCodeRaw = _cursor.getString(_cursorIndexOfCourseCodeRaw);
            final String _tmpCourseCodeNormalized;
            _tmpCourseCodeNormalized = _cursor.getString(_cursorIndexOfCourseCodeNormalized);
            final String _tmpCourseName;
            _tmpCourseName = _cursor.getString(_cursorIndexOfCourseName);
            final String _tmpDays;
            _tmpDays = _cursor.getString(_cursorIndexOfDays);
            final String _tmpLectureStart;
            _tmpLectureStart = _cursor.getString(_cursorIndexOfLectureStart);
            final String _tmpDeliveryMode;
            _tmpDeliveryMode = _cursor.getString(_cursorIndexOfDeliveryMode);
            final String _tmpLectureEndCalculated;
            _tmpLectureEndCalculated = _cursor.getString(_cursorIndexOfLectureEndCalculated);
            final String _tmpSectionNumber;
            _tmpSectionNumber = _cursor.getString(_cursorIndexOfSectionNumber);
            final int _tmpCreditHours;
            _tmpCreditHours = _cursor.getInt(_cursorIndexOfCreditHours);
            final String _tmpInstructor;
            _tmpInstructor = _cursor.getString(_cursorIndexOfInstructor);
            final String _tmpDepartment;
            _tmpDepartment = _cursor.getString(_cursorIndexOfDepartment);
            final boolean _tmpExcluded;
            final int _tmp;
            _tmp = _cursor.getInt(_cursorIndexOfExcluded);
            _tmpExcluded = _tmp != 0;
            final long _tmpSourceImageId;
            _tmpSourceImageId = _cursor.getLong(_cursorIndexOfSourceImageId);
            final long _tmpScheduleId;
            _tmpScheduleId = _cursor.getLong(_cursorIndexOfScheduleId);
            _item = new CourseEntity(_tmpId,_tmpCourseCodeRaw,_tmpCourseCodeNormalized,_tmpCourseName,_tmpDays,_tmpLectureStart,_tmpDeliveryMode,_tmpLectureEndCalculated,_tmpSectionNumber,_tmpCreditHours,_tmpInstructor,_tmpDepartment,_tmpExcluded,_tmpSourceImageId,_tmpScheduleId);
            _result.add(_item);
          }
          return _result;
        } finally {
          _cursor.close();
          _statement.release();
        }
      }
    }, $completion);
  }

  @Override
  public Object getExamSlotsBySchedule(final long scheduleId,
      final Continuation<? super List<ExamSlotEntity>> $completion) {
    final String _sql = "SELECT * FROM exam_slots WHERE scheduleId = ?";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 1);
    int _argIndex = 1;
    _statement.bindLong(_argIndex, scheduleId);
    final CancellationSignal _cancellationSignal = DBUtil.createCancellationSignal();
    return CoroutinesRoom.execute(__db, false, _cancellationSignal, new Callable<List<ExamSlotEntity>>() {
      @Override
      @NonNull
      public List<ExamSlotEntity> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfTimetablePage = CursorUtil.getColumnIndexOrThrow(_cursor, "timetablePage");
          final int _cursorIndexOfDayGroup = CursorUtil.getColumnIndexOrThrow(_cursor, "dayGroup");
          final int _cursorIndexOfDayGroupNormalized = CursorUtil.getColumnIndexOrThrow(_cursor, "dayGroupNormalized");
          final int _cursorIndexOfLectureStart = CursorUtil.getColumnIndexOrThrow(_cursor, "lectureStart");
          final int _cursorIndexOfLectureEnd = CursorUtil.getColumnIndexOrThrow(_cursor, "lectureEnd");
          final int _cursorIndexOfExamDate = CursorUtil.getColumnIndexOrThrow(_cursor, "examDate");
          final int _cursorIndexOfExamStart = CursorUtil.getColumnIndexOrThrow(_cursor, "examStart");
          final int _cursorIndexOfExamEnd = CursorUtil.getColumnIndexOrThrow(_cursor, "examEnd");
          final int _cursorIndexOfTableType = CursorUtil.getColumnIndexOrThrow(_cursor, "tableType");
          final int _cursorIndexOfCourseCode = CursorUtil.getColumnIndexOrThrow(_cursor, "courseCode");
          final int _cursorIndexOfCourseName = CursorUtil.getColumnIndexOrThrow(_cursor, "courseName");
          final int _cursorIndexOfScheduleId = CursorUtil.getColumnIndexOrThrow(_cursor, "scheduleId");
          final List<ExamSlotEntity> _result = new ArrayList<ExamSlotEntity>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final ExamSlotEntity _item;
            final long _tmpId;
            _tmpId = _cursor.getLong(_cursorIndexOfId);
            final int _tmpTimetablePage;
            _tmpTimetablePage = _cursor.getInt(_cursorIndexOfTimetablePage);
            final String _tmpDayGroup;
            _tmpDayGroup = _cursor.getString(_cursorIndexOfDayGroup);
            final String _tmpDayGroupNormalized;
            _tmpDayGroupNormalized = _cursor.getString(_cursorIndexOfDayGroupNormalized);
            final String _tmpLectureStart;
            _tmpLectureStart = _cursor.getString(_cursorIndexOfLectureStart);
            final String _tmpLectureEnd;
            _tmpLectureEnd = _cursor.getString(_cursorIndexOfLectureEnd);
            final String _tmpExamDate;
            _tmpExamDate = _cursor.getString(_cursorIndexOfExamDate);
            final String _tmpExamStart;
            _tmpExamStart = _cursor.getString(_cursorIndexOfExamStart);
            final String _tmpExamEnd;
            _tmpExamEnd = _cursor.getString(_cursorIndexOfExamEnd);
            final String _tmpTableType;
            _tmpTableType = _cursor.getString(_cursorIndexOfTableType);
            final String _tmpCourseCode;
            _tmpCourseCode = _cursor.getString(_cursorIndexOfCourseCode);
            final String _tmpCourseName;
            _tmpCourseName = _cursor.getString(_cursorIndexOfCourseName);
            final long _tmpScheduleId;
            _tmpScheduleId = _cursor.getLong(_cursorIndexOfScheduleId);
            _item = new ExamSlotEntity(_tmpId,_tmpTimetablePage,_tmpDayGroup,_tmpDayGroupNormalized,_tmpLectureStart,_tmpLectureEnd,_tmpExamDate,_tmpExamStart,_tmpExamEnd,_tmpTableType,_tmpCourseCode,_tmpCourseName,_tmpScheduleId);
            _result.add(_item);
          }
          return _result;
        } finally {
          _cursor.close();
          _statement.release();
        }
      }
    }, $completion);
  }

  @Override
  public Flow<List<ExamEntity>> getExamsBySchedule(final long scheduleId) {
    final String _sql = "SELECT * FROM exams WHERE scheduleId = ? ORDER BY CASE WHEN examDate = '' THEN 1 ELSE 0 END, examDate ASC, examStart ASC";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 1);
    int _argIndex = 1;
    _statement.bindLong(_argIndex, scheduleId);
    return CoroutinesRoom.createFlow(__db, false, new String[] {"exams"}, new Callable<List<ExamEntity>>() {
      @Override
      @NonNull
      public List<ExamEntity> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfCourseId = CursorUtil.getColumnIndexOrThrow(_cursor, "courseId");
          final int _cursorIndexOfCourseName = CursorUtil.getColumnIndexOrThrow(_cursor, "courseName");
          final int _cursorIndexOfCourseCode = CursorUtil.getColumnIndexOrThrow(_cursor, "courseCode");
          final int _cursorIndexOfExamDate = CursorUtil.getColumnIndexOrThrow(_cursor, "examDate");
          final int _cursorIndexOfExamDay = CursorUtil.getColumnIndexOrThrow(_cursor, "examDay");
          final int _cursorIndexOfExamStart = CursorUtil.getColumnIndexOrThrow(_cursor, "examStart");
          final int _cursorIndexOfExamEnd = CursorUtil.getColumnIndexOrThrow(_cursor, "examEnd");
          final int _cursorIndexOfMatchMethod = CursorUtil.getColumnIndexOrThrow(_cursor, "matchMethod");
          final int _cursorIndexOfMatchStatus = CursorUtil.getColumnIndexOrThrow(_cursor, "matchStatus");
          final int _cursorIndexOfConfidence = CursorUtil.getColumnIndexOrThrow(_cursor, "confidence");
          final int _cursorIndexOfSourcePage = CursorUtil.getColumnIndexOrThrow(_cursor, "sourcePage");
          final int _cursorIndexOfSourceSlotId = CursorUtil.getColumnIndexOrThrow(_cursor, "sourceSlotId");
          final int _cursorIndexOfNotes = CursorUtil.getColumnIndexOrThrow(_cursor, "notes");
          final int _cursorIndexOfScheduleId = CursorUtil.getColumnIndexOrThrow(_cursor, "scheduleId");
          final List<ExamEntity> _result = new ArrayList<ExamEntity>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final ExamEntity _item;
            final long _tmpId;
            _tmpId = _cursor.getLong(_cursorIndexOfId);
            final long _tmpCourseId;
            _tmpCourseId = _cursor.getLong(_cursorIndexOfCourseId);
            final String _tmpCourseName;
            _tmpCourseName = _cursor.getString(_cursorIndexOfCourseName);
            final String _tmpCourseCode;
            _tmpCourseCode = _cursor.getString(_cursorIndexOfCourseCode);
            final String _tmpExamDate;
            _tmpExamDate = _cursor.getString(_cursorIndexOfExamDate);
            final String _tmpExamDay;
            _tmpExamDay = _cursor.getString(_cursorIndexOfExamDay);
            final String _tmpExamStart;
            _tmpExamStart = _cursor.getString(_cursorIndexOfExamStart);
            final String _tmpExamEnd;
            _tmpExamEnd = _cursor.getString(_cursorIndexOfExamEnd);
            final String _tmpMatchMethod;
            _tmpMatchMethod = _cursor.getString(_cursorIndexOfMatchMethod);
            final String _tmpMatchStatus;
            _tmpMatchStatus = _cursor.getString(_cursorIndexOfMatchStatus);
            final float _tmpConfidence;
            _tmpConfidence = _cursor.getFloat(_cursorIndexOfConfidence);
            final int _tmpSourcePage;
            _tmpSourcePage = _cursor.getInt(_cursorIndexOfSourcePage);
            final long _tmpSourceSlotId;
            _tmpSourceSlotId = _cursor.getLong(_cursorIndexOfSourceSlotId);
            final String _tmpNotes;
            _tmpNotes = _cursor.getString(_cursorIndexOfNotes);
            final long _tmpScheduleId;
            _tmpScheduleId = _cursor.getLong(_cursorIndexOfScheduleId);
            _item = new ExamEntity(_tmpId,_tmpCourseId,_tmpCourseName,_tmpCourseCode,_tmpExamDate,_tmpExamDay,_tmpExamStart,_tmpExamEnd,_tmpMatchMethod,_tmpMatchStatus,_tmpConfidence,_tmpSourcePage,_tmpSourceSlotId,_tmpNotes,_tmpScheduleId);
            _result.add(_item);
          }
          return _result;
        } finally {
          _cursor.close();
        }
      }

      @Override
      protected void finalize() {
        _statement.release();
      }
    });
  }

  @Override
  public Object getExamsByScheduleSync(final long scheduleId,
      final Continuation<? super List<ExamEntity>> $completion) {
    final String _sql = "SELECT * FROM exams WHERE scheduleId = ? ORDER BY CASE WHEN examDate = '' THEN 1 ELSE 0 END, examDate ASC, examStart ASC";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 1);
    int _argIndex = 1;
    _statement.bindLong(_argIndex, scheduleId);
    final CancellationSignal _cancellationSignal = DBUtil.createCancellationSignal();
    return CoroutinesRoom.execute(__db, false, _cancellationSignal, new Callable<List<ExamEntity>>() {
      @Override
      @NonNull
      public List<ExamEntity> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfCourseId = CursorUtil.getColumnIndexOrThrow(_cursor, "courseId");
          final int _cursorIndexOfCourseName = CursorUtil.getColumnIndexOrThrow(_cursor, "courseName");
          final int _cursorIndexOfCourseCode = CursorUtil.getColumnIndexOrThrow(_cursor, "courseCode");
          final int _cursorIndexOfExamDate = CursorUtil.getColumnIndexOrThrow(_cursor, "examDate");
          final int _cursorIndexOfExamDay = CursorUtil.getColumnIndexOrThrow(_cursor, "examDay");
          final int _cursorIndexOfExamStart = CursorUtil.getColumnIndexOrThrow(_cursor, "examStart");
          final int _cursorIndexOfExamEnd = CursorUtil.getColumnIndexOrThrow(_cursor, "examEnd");
          final int _cursorIndexOfMatchMethod = CursorUtil.getColumnIndexOrThrow(_cursor, "matchMethod");
          final int _cursorIndexOfMatchStatus = CursorUtil.getColumnIndexOrThrow(_cursor, "matchStatus");
          final int _cursorIndexOfConfidence = CursorUtil.getColumnIndexOrThrow(_cursor, "confidence");
          final int _cursorIndexOfSourcePage = CursorUtil.getColumnIndexOrThrow(_cursor, "sourcePage");
          final int _cursorIndexOfSourceSlotId = CursorUtil.getColumnIndexOrThrow(_cursor, "sourceSlotId");
          final int _cursorIndexOfNotes = CursorUtil.getColumnIndexOrThrow(_cursor, "notes");
          final int _cursorIndexOfScheduleId = CursorUtil.getColumnIndexOrThrow(_cursor, "scheduleId");
          final List<ExamEntity> _result = new ArrayList<ExamEntity>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final ExamEntity _item;
            final long _tmpId;
            _tmpId = _cursor.getLong(_cursorIndexOfId);
            final long _tmpCourseId;
            _tmpCourseId = _cursor.getLong(_cursorIndexOfCourseId);
            final String _tmpCourseName;
            _tmpCourseName = _cursor.getString(_cursorIndexOfCourseName);
            final String _tmpCourseCode;
            _tmpCourseCode = _cursor.getString(_cursorIndexOfCourseCode);
            final String _tmpExamDate;
            _tmpExamDate = _cursor.getString(_cursorIndexOfExamDate);
            final String _tmpExamDay;
            _tmpExamDay = _cursor.getString(_cursorIndexOfExamDay);
            final String _tmpExamStart;
            _tmpExamStart = _cursor.getString(_cursorIndexOfExamStart);
            final String _tmpExamEnd;
            _tmpExamEnd = _cursor.getString(_cursorIndexOfExamEnd);
            final String _tmpMatchMethod;
            _tmpMatchMethod = _cursor.getString(_cursorIndexOfMatchMethod);
            final String _tmpMatchStatus;
            _tmpMatchStatus = _cursor.getString(_cursorIndexOfMatchStatus);
            final float _tmpConfidence;
            _tmpConfidence = _cursor.getFloat(_cursorIndexOfConfidence);
            final int _tmpSourcePage;
            _tmpSourcePage = _cursor.getInt(_cursorIndexOfSourcePage);
            final long _tmpSourceSlotId;
            _tmpSourceSlotId = _cursor.getLong(_cursorIndexOfSourceSlotId);
            final String _tmpNotes;
            _tmpNotes = _cursor.getString(_cursorIndexOfNotes);
            final long _tmpScheduleId;
            _tmpScheduleId = _cursor.getLong(_cursorIndexOfScheduleId);
            _item = new ExamEntity(_tmpId,_tmpCourseId,_tmpCourseName,_tmpCourseCode,_tmpExamDate,_tmpExamDay,_tmpExamStart,_tmpExamEnd,_tmpMatchMethod,_tmpMatchStatus,_tmpConfidence,_tmpSourcePage,_tmpSourceSlotId,_tmpNotes,_tmpScheduleId);
            _result.add(_item);
          }
          return _result;
        } finally {
          _cursor.close();
          _statement.release();
        }
      }
    }, $completion);
  }

  @NonNull
  public static List<Class<?>> getRequiredConverters() {
    return Collections.emptyList();
  }
}
