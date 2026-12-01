package com.exammate.data.local;

import androidx.annotation.NonNull;
import androidx.room.DatabaseConfiguration;
import androidx.room.InvalidationTracker;
import androidx.room.RoomDatabase;
import androidx.room.RoomOpenHelper;
import androidx.room.migration.AutoMigrationSpec;
import androidx.room.migration.Migration;
import androidx.room.util.DBUtil;
import androidx.room.util.TableInfo;
import androidx.sqlite.db.SupportSQLiteDatabase;
import androidx.sqlite.db.SupportSQLiteOpenHelper;
import com.exammate.data.local.dao.ExamMateDao;
import com.exammate.data.local.dao.ExamMateDao_Impl;
import java.lang.Class;
import java.lang.Override;
import java.lang.String;
import java.lang.SuppressWarnings;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.processing.Generated;

@Generated("androidx.room.RoomProcessor")
@SuppressWarnings({"unchecked", "deprecation"})
public final class ExamMateDatabase_Impl extends ExamMateDatabase {
  private volatile ExamMateDao _examMateDao;

  @Override
  @NonNull
  protected SupportSQLiteOpenHelper createOpenHelper(@NonNull final DatabaseConfiguration config) {
    final SupportSQLiteOpenHelper.Callback _openCallback = new RoomOpenHelper(config, new RoomOpenHelper.Delegate(1) {
      @Override
      public void createAllTables(@NonNull final SupportSQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `schedules` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `pdfFileName` TEXT NOT NULL, `imageFileName` TEXT NOT NULL, `pdfPageCount` INTEGER NOT NULL, `isComplete` INTEGER NOT NULL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS `courses` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `courseCodeRaw` TEXT NOT NULL, `courseCodeNormalized` TEXT NOT NULL, `courseName` TEXT NOT NULL, `days` TEXT NOT NULL, `lectureStart` TEXT NOT NULL, `deliveryMode` TEXT NOT NULL, `lectureEndCalculated` TEXT NOT NULL, `sectionNumber` TEXT NOT NULL, `creditHours` INTEGER NOT NULL, `instructor` TEXT NOT NULL, `department` TEXT NOT NULL, `excluded` INTEGER NOT NULL, `sourceImageId` INTEGER NOT NULL, `scheduleId` INTEGER NOT NULL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS `exam_slots` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `timetablePage` INTEGER NOT NULL, `dayGroup` TEXT NOT NULL, `dayGroupNormalized` TEXT NOT NULL, `lectureStart` TEXT NOT NULL, `lectureEnd` TEXT NOT NULL, `examDate` TEXT NOT NULL, `examStart` TEXT NOT NULL, `examEnd` TEXT NOT NULL, `tableType` TEXT NOT NULL, `courseCode` TEXT NOT NULL, `courseName` TEXT NOT NULL, `scheduleId` INTEGER NOT NULL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS `exams` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `courseId` INTEGER NOT NULL, `courseName` TEXT NOT NULL, `courseCode` TEXT NOT NULL, `examDate` TEXT NOT NULL, `examDay` TEXT NOT NULL, `examStart` TEXT NOT NULL, `examEnd` TEXT NOT NULL, `matchMethod` TEXT NOT NULL, `matchStatus` TEXT NOT NULL, `confidence` REAL NOT NULL, `sourcePage` INTEGER NOT NULL, `sourceSlotId` INTEGER NOT NULL, `notes` TEXT NOT NULL, `scheduleId` INTEGER NOT NULL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)");
        db.execSQL("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, '2aa5e1f895493591d17e7d0ccf9e2f5a')");
      }

      @Override
      public void dropAllTables(@NonNull final SupportSQLiteDatabase db) {
        db.execSQL("DROP TABLE IF EXISTS `schedules`");
        db.execSQL("DROP TABLE IF EXISTS `courses`");
        db.execSQL("DROP TABLE IF EXISTS `exam_slots`");
        db.execSQL("DROP TABLE IF EXISTS `exams`");
        final List<? extends RoomDatabase.Callback> _callbacks = mCallbacks;
        if (_callbacks != null) {
          for (RoomDatabase.Callback _callback : _callbacks) {
            _callback.onDestructiveMigration(db);
          }
        }
      }

      @Override
      public void onCreate(@NonNull final SupportSQLiteDatabase db) {
        final List<? extends RoomDatabase.Callback> _callbacks = mCallbacks;
        if (_callbacks != null) {
          for (RoomDatabase.Callback _callback : _callbacks) {
            _callback.onCreate(db);
          }
        }
      }

      @Override
      public void onOpen(@NonNull final SupportSQLiteDatabase db) {
        mDatabase = db;
        internalInitInvalidationTracker(db);
        final List<? extends RoomDatabase.Callback> _callbacks = mCallbacks;
        if (_callbacks != null) {
          for (RoomDatabase.Callback _callback : _callbacks) {
            _callback.onOpen(db);
          }
        }
      }

      @Override
      public void onPreMigrate(@NonNull final SupportSQLiteDatabase db) {
        DBUtil.dropFtsSyncTriggers(db);
      }

      @Override
      public void onPostMigrate(@NonNull final SupportSQLiteDatabase db) {
      }

      @Override
      @NonNull
      public RoomOpenHelper.ValidationResult onValidateSchema(
          @NonNull final SupportSQLiteDatabase db) {
        final HashMap<String, TableInfo.Column> _columnsSchedules = new HashMap<String, TableInfo.Column>(8);
        _columnsSchedules.put("id", new TableInfo.Column("id", "INTEGER", true, 1, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSchedules.put("name", new TableInfo.Column("name", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSchedules.put("createdAt", new TableInfo.Column("createdAt", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSchedules.put("updatedAt", new TableInfo.Column("updatedAt", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSchedules.put("pdfFileName", new TableInfo.Column("pdfFileName", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSchedules.put("imageFileName", new TableInfo.Column("imageFileName", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSchedules.put("pdfPageCount", new TableInfo.Column("pdfPageCount", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSchedules.put("isComplete", new TableInfo.Column("isComplete", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        final HashSet<TableInfo.ForeignKey> _foreignKeysSchedules = new HashSet<TableInfo.ForeignKey>(0);
        final HashSet<TableInfo.Index> _indicesSchedules = new HashSet<TableInfo.Index>(0);
        final TableInfo _infoSchedules = new TableInfo("schedules", _columnsSchedules, _foreignKeysSchedules, _indicesSchedules);
        final TableInfo _existingSchedules = TableInfo.read(db, "schedules");
        if (!_infoSchedules.equals(_existingSchedules)) {
          return new RoomOpenHelper.ValidationResult(false, "schedules(com.exammate.data.local.entity.ScheduleEntity).\n"
                  + " Expected:\n" + _infoSchedules + "\n"
                  + " Found:\n" + _existingSchedules);
        }
        final HashMap<String, TableInfo.Column> _columnsCourses = new HashMap<String, TableInfo.Column>(15);
        _columnsCourses.put("id", new TableInfo.Column("id", "INTEGER", true, 1, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsCourses.put("courseCodeRaw", new TableInfo.Column("courseCodeRaw", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsCourses.put("courseCodeNormalized", new TableInfo.Column("courseCodeNormalized", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsCourses.put("courseName", new TableInfo.Column("courseName", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsCourses.put("days", new TableInfo.Column("days", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsCourses.put("lectureStart", new TableInfo.Column("lectureStart", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsCourses.put("deliveryMode", new TableInfo.Column("deliveryMode", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsCourses.put("lectureEndCalculated", new TableInfo.Column("lectureEndCalculated", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsCourses.put("sectionNumber", new TableInfo.Column("sectionNumber", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsCourses.put("creditHours", new TableInfo.Column("creditHours", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsCourses.put("instructor", new TableInfo.Column("instructor", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsCourses.put("department", new TableInfo.Column("department", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsCourses.put("excluded", new TableInfo.Column("excluded", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsCourses.put("sourceImageId", new TableInfo.Column("sourceImageId", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsCourses.put("scheduleId", new TableInfo.Column("scheduleId", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        final HashSet<TableInfo.ForeignKey> _foreignKeysCourses = new HashSet<TableInfo.ForeignKey>(0);
        final HashSet<TableInfo.Index> _indicesCourses = new HashSet<TableInfo.Index>(0);
        final TableInfo _infoCourses = new TableInfo("courses", _columnsCourses, _foreignKeysCourses, _indicesCourses);
        final TableInfo _existingCourses = TableInfo.read(db, "courses");
        if (!_infoCourses.equals(_existingCourses)) {
          return new RoomOpenHelper.ValidationResult(false, "courses(com.exammate.data.local.entity.CourseEntity).\n"
                  + " Expected:\n" + _infoCourses + "\n"
                  + " Found:\n" + _existingCourses);
        }
        final HashMap<String, TableInfo.Column> _columnsExamSlots = new HashMap<String, TableInfo.Column>(13);
        _columnsExamSlots.put("id", new TableInfo.Column("id", "INTEGER", true, 1, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsExamSlots.put("timetablePage", new TableInfo.Column("timetablePage", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsExamSlots.put("dayGroup", new TableInfo.Column("dayGroup", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsExamSlots.put("dayGroupNormalized", new TableInfo.Column("dayGroupNormalized", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsExamSlots.put("lectureStart", new TableInfo.Column("lectureStart", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsExamSlots.put("lectureEnd", new TableInfo.Column("lectureEnd", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsExamSlots.put("examDate", new TableInfo.Column("examDate", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsExamSlots.put("examStart", new TableInfo.Column("examStart", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsExamSlots.put("examEnd", new TableInfo.Column("examEnd", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsExamSlots.put("tableType", new TableInfo.Column("tableType", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsExamSlots.put("courseCode", new TableInfo.Column("courseCode", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsExamSlots.put("courseName", new TableInfo.Column("courseName", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsExamSlots.put("scheduleId", new TableInfo.Column("scheduleId", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        final HashSet<TableInfo.ForeignKey> _foreignKeysExamSlots = new HashSet<TableInfo.ForeignKey>(0);
        final HashSet<TableInfo.Index> _indicesExamSlots = new HashSet<TableInfo.Index>(0);
        final TableInfo _infoExamSlots = new TableInfo("exam_slots", _columnsExamSlots, _foreignKeysExamSlots, _indicesExamSlots);
        final TableInfo _existingExamSlots = TableInfo.read(db, "exam_slots");
        if (!_infoExamSlots.equals(_existingExamSlots)) {
          return new RoomOpenHelper.ValidationResult(false, "exam_slots(com.exammate.data.local.entity.ExamSlotEntity).\n"
                  + " Expected:\n" + _infoExamSlots + "\n"
                  + " Found:\n" + _existingExamSlots);
        }
        final HashMap<String, TableInfo.Column> _columnsExams = new HashMap<String, TableInfo.Column>(15);
        _columnsExams.put("id", new TableInfo.Column("id", "INTEGER", true, 1, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsExams.put("courseId", new TableInfo.Column("courseId", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsExams.put("courseName", new TableInfo.Column("courseName", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsExams.put("courseCode", new TableInfo.Column("courseCode", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsExams.put("examDate", new TableInfo.Column("examDate", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsExams.put("examDay", new TableInfo.Column("examDay", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsExams.put("examStart", new TableInfo.Column("examStart", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsExams.put("examEnd", new TableInfo.Column("examEnd", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsExams.put("matchMethod", new TableInfo.Column("matchMethod", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsExams.put("matchStatus", new TableInfo.Column("matchStatus", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsExams.put("confidence", new TableInfo.Column("confidence", "REAL", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsExams.put("sourcePage", new TableInfo.Column("sourcePage", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsExams.put("sourceSlotId", new TableInfo.Column("sourceSlotId", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsExams.put("notes", new TableInfo.Column("notes", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsExams.put("scheduleId", new TableInfo.Column("scheduleId", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        final HashSet<TableInfo.ForeignKey> _foreignKeysExams = new HashSet<TableInfo.ForeignKey>(0);
        final HashSet<TableInfo.Index> _indicesExams = new HashSet<TableInfo.Index>(0);
        final TableInfo _infoExams = new TableInfo("exams", _columnsExams, _foreignKeysExams, _indicesExams);
        final TableInfo _existingExams = TableInfo.read(db, "exams");
        if (!_infoExams.equals(_existingExams)) {
          return new RoomOpenHelper.ValidationResult(false, "exams(com.exammate.data.local.entity.ExamEntity).\n"
                  + " Expected:\n" + _infoExams + "\n"
                  + " Found:\n" + _existingExams);
        }
        return new RoomOpenHelper.ValidationResult(true, null);
      }
    }, "2aa5e1f895493591d17e7d0ccf9e2f5a", "c93ba0342232bc482c259ed36b08d671");
    final SupportSQLiteOpenHelper.Configuration _sqliteConfig = SupportSQLiteOpenHelper.Configuration.builder(config.context).name(config.name).callback(_openCallback).build();
    final SupportSQLiteOpenHelper _helper = config.sqliteOpenHelperFactory.create(_sqliteConfig);
    return _helper;
  }

  @Override
  @NonNull
  protected InvalidationTracker createInvalidationTracker() {
    final HashMap<String, String> _shadowTablesMap = new HashMap<String, String>(0);
    final HashMap<String, Set<String>> _viewTables = new HashMap<String, Set<String>>(0);
    return new InvalidationTracker(this, _shadowTablesMap, _viewTables, "schedules","courses","exam_slots","exams");
  }

  @Override
  public void clearAllTables() {
    super.assertNotMainThread();
    final SupportSQLiteDatabase _db = super.getOpenHelper().getWritableDatabase();
    try {
      super.beginTransaction();
      _db.execSQL("DELETE FROM `schedules`");
      _db.execSQL("DELETE FROM `courses`");
      _db.execSQL("DELETE FROM `exam_slots`");
      _db.execSQL("DELETE FROM `exams`");
      super.setTransactionSuccessful();
    } finally {
      super.endTransaction();
      _db.query("PRAGMA wal_checkpoint(FULL)").close();
      if (!_db.inTransaction()) {
        _db.execSQL("VACUUM");
      }
    }
  }

  @Override
  @NonNull
  protected Map<Class<?>, List<Class<?>>> getRequiredTypeConverters() {
    final HashMap<Class<?>, List<Class<?>>> _typeConvertersMap = new HashMap<Class<?>, List<Class<?>>>();
    _typeConvertersMap.put(ExamMateDao.class, ExamMateDao_Impl.getRequiredConverters());
    return _typeConvertersMap;
  }

  @Override
  @NonNull
  public Set<Class<? extends AutoMigrationSpec>> getRequiredAutoMigrationSpecs() {
    final HashSet<Class<? extends AutoMigrationSpec>> _autoMigrationSpecsSet = new HashSet<Class<? extends AutoMigrationSpec>>();
    return _autoMigrationSpecsSet;
  }

  @Override
  @NonNull
  public List<Migration> getAutoMigrations(
      @NonNull final Map<Class<? extends AutoMigrationSpec>, AutoMigrationSpec> autoMigrationSpecs) {
    final List<Migration> _autoMigrations = new ArrayList<Migration>();
    return _autoMigrations;
  }

  @Override
  public ExamMateDao examMateDao() {
    if (_examMateDao != null) {
      return _examMateDao;
    } else {
      synchronized(this) {
        if(_examMateDao == null) {
          _examMateDao = new ExamMateDao_Impl(this);
        }
        return _examMateDao;
      }
    }
  }
}
