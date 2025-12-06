package com.example.android.notepad;

import android.content.ContentProvider;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.content.UriMatcher;
import android.database.Cursor;
import android.database.SQLException;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.database.sqlite.SQLiteQueryBuilder;
import android.net.Uri;
import android.text.TextUtils;
import android.util.Log;

public class NotePadProvider extends ContentProvider {
    private static final String TAG = "NotePadProvider";
    private static final String DATABASE_NAME = "notes.db";
    private static final int DATABASE_VERSION = 4;  // 升级版本号（从3→4）
    private static final String NOTES_TABLE_NAME = "notes";

    // URI匹配器常量
    private static final int NOTES = 1;         // 所有笔记
    private static final int NOTE_ID = 2;       // 单条笔记
    private static final UriMatcher sUriMatcher;

    static {
        sUriMatcher = new UriMatcher(UriMatcher.NO_MATCH);
        sUriMatcher.addURI(NotePad.AUTHORITY, "notes", NOTES);
        sUriMatcher.addURI(NotePad.AUTHORITY, "notes/#", NOTE_ID);
    }

    // 数据库帮助类
    private static class DatabaseHelper extends SQLiteOpenHelper {
        DatabaseHelper(Context context) {
            super(context, DATABASE_NAME, null, DATABASE_VERSION);
        }

        @Override
        public void onCreate(SQLiteDatabase db) {
            // 创建笔记表（包含所有字段，包括新增的背景色）
            db.execSQL("CREATE TABLE " + NOTES_TABLE_NAME + " ("
                    + NotePad.Notes._ID + " INTEGER PRIMARY KEY AUTOINCREMENT,"
                    + NotePad.Notes.COLUMN_NAME_TITLE + " TEXT NOT NULL,"
                    + NotePad.Notes.COLUMN_NAME_NOTE + " TEXT NOT NULL,"
                    + NotePad.Notes.COLUMN_NAME_CREATE_DATE + " INTEGER NOT NULL,"
                    + NotePad.Notes.COLUMN_NAME_MODIFICATION_DATE + " INTEGER NOT NULL,"
                    + NotePad.Notes.COLUMN_NAME_CATEGORY + " TEXT DEFAULT '未分类',"
                    + NotePad.Notes.COLUMN_NAME_CATEGORY_COLOR + " TEXT DEFAULT '#FFFFFF',"
                    + NotePad.Notes.COLUMN_NAME_BACKGROUND_COLOR + " TEXT DEFAULT 'white'"  // 新增：背景色字段
                    + ");");
        }

        @Override
        public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
            Log.d(TAG, "数据库升级: " + oldVersion + " → " + newVersion);

            // 逐步升级处理（兼容旧版本）
            if (oldVersion < 3) {
                // 为版本1→2添加分类字段
                db.execSQL("ALTER TABLE " + NOTES_TABLE_NAME + " ADD COLUMN "
                        + NotePad.Notes.COLUMN_NAME_CATEGORY + " TEXT DEFAULT '未分类'");
                db.execSQL("ALTER TABLE " + NOTES_TABLE_NAME + " ADD COLUMN "
                        + NotePad.Notes.COLUMN_NAME_CATEGORY_COLOR + " TEXT DEFAULT '#FFFFFF'");
            }

            if (oldVersion < 4) {
                // 新增：为版本3→4添加背景色字段（默认白色）
                db.execSQL("ALTER TABLE " + NOTES_TABLE_NAME + " ADD COLUMN "
                        + NotePad.Notes.COLUMN_NAME_BACKGROUND_COLOR + " TEXT DEFAULT 'white'");
            }
        }
    }

    private DatabaseHelper mOpenHelper;

    @Override
    public boolean onCreate() {
        mOpenHelper = new DatabaseHelper(getContext());
        return mOpenHelper != null;
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection,
                        String[] selectionArgs, String sortOrder) {
        SQLiteQueryBuilder qb = new SQLiteQueryBuilder();
        qb.setTables(NOTES_TABLE_NAME);

        // 根据URI匹配结果设置查询条件
        switch (sUriMatcher.match(uri)) {
            case NOTES:
                break;
            case NOTE_ID:
                // 按ID查询单条笔记
                qb.appendWhere(NotePad.Notes._ID + "=" + uri.getPathSegments().get(1));
                break;
            default:
                throw new IllegalArgumentException("无效的URI: " + uri);
        }

        // 设置默认排序
        String orderBy;
        if (TextUtils.isEmpty(sortOrder)) {
            orderBy = NotePad.Notes.DEFAULT_SORT_ORDER;
        } else {
            orderBy = sortOrder;
        }

        SQLiteDatabase db = mOpenHelper.getReadableDatabase();
        Cursor c = qb.query(db, projection, selection, selectionArgs, null, null, orderBy);
        c.setNotificationUri(getContext().getContentResolver(), uri);
        return c;
    }

    @Override
    public String getType(Uri uri) {
        switch (sUriMatcher.match(uri)) {
            case NOTES:
                return NotePad.Notes.CONTENT_TYPE;
            case NOTE_ID:
                return NotePad.Notes.CONTENT_ITEM_TYPE;
            default:
                throw new IllegalArgumentException("无效的URI: " + uri);
        }
    }

    @Override
    public Uri insert(Uri uri, ContentValues initialValues) {
        // 只允许向所有笔记的URI插入
        if (sUriMatcher.match(uri) != NOTES) {
            throw new IllegalArgumentException("无效的URI: " + uri);
        }

        ContentValues values;
        if (initialValues != null) {
            values = new ContentValues(initialValues);
        } else {
            values = new ContentValues();
        }

        // 设置默认值
        Long now = System.currentTimeMillis();
        if (!values.containsKey(NotePad.Notes.COLUMN_NAME_CREATE_DATE)) {
            values.put(NotePad.Notes.COLUMN_NAME_CREATE_DATE, now);
        }
        if (!values.containsKey(NotePad.Notes.COLUMN_NAME_MODIFICATION_DATE)) {
            values.put(NotePad.Notes.COLUMN_NAME_MODIFICATION_DATE, now);
        }
        if (!values.containsKey(NotePad.Notes.COLUMN_NAME_TITLE)) {
            values.put(NotePad.Notes.COLUMN_NAME_TITLE, "");
        }
        if (!values.containsKey(NotePad.Notes.COLUMN_NAME_NOTE)) {
            values.put(NotePad.Notes.COLUMN_NAME_NOTE, "");
        }
        // 新增：设置背景色默认值（如果未提供）
        if (!values.containsKey(NotePad.Notes.COLUMN_NAME_BACKGROUND_COLOR)) {
            values.put(NotePad.Notes.COLUMN_NAME_BACKGROUND_COLOR, "white");
        }

        // 执行插入
        SQLiteDatabase db = mOpenHelper.getWritableDatabase();
        long rowId = db.insert(NOTES_TABLE_NAME, NotePad.Notes.COLUMN_NAME_NOTE, values);
        if (rowId > 0) {
            Uri noteUri = ContentUris.withAppendedId(NotePad.Notes.CONTENT_URI, rowId);
            getContext().getContentResolver().notifyChange(noteUri, null);
            Log.d(TAG, "插入成功，ID: " + rowId);
            return noteUri;
        }

        throw new SQLException("插入失败 for " + uri);
    }

    @Override
    public int delete(Uri uri, String where, String[] whereArgs) {
        SQLiteDatabase db = mOpenHelper.getWritableDatabase();
        int count;

        switch (sUriMatcher.match(uri)) {
            case NOTES:
                count = db.delete(NOTES_TABLE_NAME, where, whereArgs);
                break;
            case NOTE_ID:
                String noteId = uri.getPathSegments().get(1);
                count = db.delete(NOTES_TABLE_NAME, NotePad.Notes._ID + "=" + noteId
                        + (!TextUtils.isEmpty(where) ? " AND (" + where + ')' : ""), whereArgs);
                break;
            default:
                throw new IllegalArgumentException("无效的URI: " + uri);
        }

        getContext().getContentResolver().notifyChange(uri, null);
        return count;
    }

    @Override
    public int update(Uri uri, ContentValues values, String where, String[] whereArgs) {
        SQLiteDatabase db = mOpenHelper.getWritableDatabase();
        int count;

        switch (sUriMatcher.match(uri)) {
            case NOTES:
                count = db.update(NOTES_TABLE_NAME, values, where, whereArgs);
                break;
            case NOTE_ID:
                String noteId = uri.getPathSegments().get(1);
                // 强制更新修改时间
                if (values != null) {
                    values.put(NotePad.Notes.COLUMN_NAME_MODIFICATION_DATE, System.currentTimeMillis());
                }
                count = db.update(NOTES_TABLE_NAME, values, NotePad.Notes._ID + "=" + noteId
                        + (!TextUtils.isEmpty(where) ? " AND (" + where + ')' : ""), whereArgs);
                Log.d(TAG, "更新ID: " + noteId + "，影响行数: " + count);
                break;
            default:
                throw new IllegalArgumentException("无效的URI: " + uri);
        }

        getContext().getContentResolver().notifyChange(uri, null);
        return count;
    }
}