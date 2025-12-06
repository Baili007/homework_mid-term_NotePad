package com.example.android.notepad;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextUtils;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.Toast;

import java.util.List;

public class NoteEditor extends Activity {
    private static final String TAG = "NoteEditor";
    private Uri mUri;
    private EditText mTitleText;
    private EditText mText;
    private Long mCreateDate;
    private boolean mIsNewNote = false;
    private View mNoteContainer;  // 笔记背景容器

    // 分类数据
    private String[] mCategories = {"未分类", "通知", "计划", "购物清单"};
    private String[] mCategoryColors = {"#FFFFFF", "#FFEEEE", "#FFF8E1", "#FFF3E0"};
    private Spinner mCategorySpinner;

    // 背景色数据（新增）
    private int[] bgColorValues;  // 颜色值资源ID
    private String[] bgColorNames;  // 颜色名称（用于数据库存储）

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.note_editor);

        // 初始化背景色数据（新增）
        initBackgroundColorData();

        // 初始化控件
        mTitleText = (EditText) findViewById(R.id.title);
        mText = (EditText) findViewById(R.id.note);
        mCategorySpinner = (Spinner) findViewById(R.id.category_spinner);
        Button btnSave = (Button) findViewById(R.id.btn_save);
        mNoteContainer = findViewById(R.id.note_container);  // 背景容器（需在布局中定义）

        // 验证核心控件是否存在
        if (mTitleText == null || mText == null || mNoteContainer == null) {
            Log.e(TAG, "核心控件未在布局中找到");
            Toast.makeText(this, "初始化失败", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        // 配置输入框支持中文输入
        configureEditTextForChineseInput();

        // 初始化分类下拉框
        if (mCategorySpinner != null) {
            ArrayAdapter<String> adapter = new ArrayAdapter<>(
                    this,
                    android.R.layout.simple_spinner_item,
                    mCategories
            );
            adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
            mCategorySpinner.setAdapter(adapter);
        }

        // 保存按钮事件
        if (btnSave != null) {
            btnSave.setOnClickListener(v -> {
                saveNoteManually();
                hideKeyboard(v);
            });
        }

        // 自动弹出软键盘（新建笔记时）
        if (getIntent().getAction() != null && getIntent().getAction().equals(Intent.ACTION_INSERT)) {
            showKeyboard(mTitleText);
        }

        // 处理Intent数据
        handleIntentData();
    }

    // 初始化背景色数据（新增）
    private void initBackgroundColorData() {
        // 颜色值资源（与res/values/colors.xml对应）
        bgColorValues = new int[]{
                R.color.bg_white,
                R.color.bg_yellow,
                R.color.bg_beige,
                R.color.bg_pink,
                R.color.bg_lavender,
                R.color.bg_blue,
                R.color.bg_green
        };
        // 颜色名称（与res/values/arrays.xml对应，用于数据库存储）
        bgColorNames = getResources().getStringArray(R.array.bg_color_names);
    }

    /**
     * 配置输入框支持中文输入
     */
    private void configureEditTextForChineseInput() {
        mTitleText.setFilters(new InputFilter[0]);
        mText.setFilters(new InputFilter[0]);

        mTitleText.setInputType(
                InputType.TYPE_CLASS_TEXT
                        | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                        | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        );
        mText.setInputType(
                InputType.TYPE_CLASS_TEXT
                        | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                        | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        );

        mTitleText.setSingleLine(false);
        mText.setSingleLine(false);
        mTitleText.setMaxLines(3);
        mText.setMaxLines(Integer.MAX_VALUE);
    }

    /**
     * 显示软键盘
     */
    private void showKeyboard(View view) {
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (imm != null) {
            imm.showSoftInput(view, InputMethodManager.SHOW_IMPLICIT);
        }
    }

    /**
     * 隐藏软键盘
     */
    private void hideKeyboard(View view) {
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (imm != null) {
            imm.hideSoftInputFromWindow(view.getWindowToken(), 0);
        }
    }

    // 解析Intent中的URI
    private void handleIntentData() {
        mUri = getIntent().getData();
        String action = getIntent().getAction();

        // 新建笔记场景
        if (Intent.ACTION_INSERT.equals(action) || mUri == null) {
            mIsNewNote = true;
            mCreateDate = System.currentTimeMillis();
            setTitle(R.string.new_note);
            // 新笔记默认白色背景
            mNoteContainer.setBackgroundColor(getResources().getColor(R.color.bg_white));
            return;
        }

        // 编辑已有笔记场景
        List<String> segments = mUri.getPathSegments();
        if (segments.size() >= 2 && TextUtils.isDigitsOnly(segments.get(1))) {
            setTitle(R.string.edit_note);
            loadNoteData();  // 加载时恢复背景色
        } else {
            mIsNewNote = true;
            mCreateDate = System.currentTimeMillis();
            setTitle(R.string.new_note);
            mNoteContainer.setBackgroundColor(getResources().getColor(R.color.bg_white));
        }
    }

    // 加载笔记数据（包含背景色）
    private void loadNoteData() {
        try (Cursor cursor = getContentResolver().query(
                mUri,
                new String[]{
                        NotePad.Notes.COLUMN_NAME_TITLE,
                        NotePad.Notes.COLUMN_NAME_NOTE,
                        NotePad.Notes.COLUMN_NAME_CREATE_DATE,
                        NotePad.Notes.COLUMN_NAME_CATEGORY,
                        NotePad.Notes.COLUMN_NAME_BACKGROUND_COLOR  // 新增：背景色字段
                },
                null, null, null)) {

            if (cursor == null || !cursor.moveToFirst()) {
                Log.e(TAG, "笔记不存在: " + mUri);
                Toast.makeText(this, "笔记已删除", Toast.LENGTH_SHORT).show();
                finish();
                return;
            }

            // 填充基本数据
            mTitleText.setText(cursor.getString(0));
            mText.setText(cursor.getString(1));
            mCreateDate = cursor.getLong(2);

            // 设置分类
            String category = cursor.getString(3);
            if (category != null && mCategorySpinner != null) {
                for (int i = 0; i < mCategories.length; i++) {
                    if (mCategories[i].equals(category)) {
                        mCategorySpinner.setSelection(i);
                        break;
                    }
                }
            }

            // 加载并应用背景色（新增）
            String bgColorName = cursor.getString(4);
            if (bgColorName != null) {
                for (int i = 0; i < bgColorNames.length; i++) {
                    if (bgColorNames[i].equals(bgColorName)) {
                        mNoteContainer.setBackgroundColor(getResources().getColor(bgColorValues[i]));
                        break;
                    }
                }
            }

        } catch (Exception e) {
            Log.e(TAG, "加载失败", e);
            Toast.makeText(this, "加载笔记失败", Toast.LENGTH_SHORT).show();
            finish();
        }
    }

    // 显示颜色选择弹窗（新增）
    private void showColorPickerDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_color_picker, null);
        LinearLayout colorGrid = (LinearLayout) dialogView.findViewById(R.id.color_grid);

        // 动态添加颜色选择按钮
        for (int i = 0; i < bgColorValues.length; i++) {
            final int colorIndex = i;
            View colorView = new View(this);
            // 转换dp为px，适配不同屏幕
            int size = dpToPx(48);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(size, size);
            params.setMargins(dpToPx(4), 0, dpToPx(4), 0);
            colorView.setLayoutParams(params);
            colorView.setBackgroundColor(getResources().getColor(bgColorValues[i]));
            colorView.setOnClickListener(v -> {
                applyBackgroundColor(colorIndex);  // 应用选中的颜色
                builder.create().dismiss();
            });
            colorGrid.addView(colorView);
        }

        builder.setView(dialogView).show();
    }

    // dp转px工具方法（新增）
    private int dpToPx(int dp) {
        return (int) (dp * getResources().getDisplayMetrics().density + 0.5f);
    }

    // 应用背景色并保存到数据库（新增）
    private void applyBackgroundColor(int colorIndex) {
        // 1. 更新UI背景
        mNoteContainer.setBackgroundColor(getResources().getColor(bgColorValues[colorIndex]));

        // 2. 保存到数据库（仅对已存在的笔记）
        if (!mIsNewNote && mUri != null) {
            ContentValues values = new ContentValues();
            values.put(NotePad.Notes.COLUMN_NAME_BACKGROUND_COLOR, bgColorNames[colorIndex]);
            getContentResolver().update(mUri, values, null, null);
        }
    }

    // 手动保存笔记
    private void saveNoteManually() {
        String title = mTitleText.getText().toString().trim();
        String content = mText.getText().toString().trim();

        if (title.isEmpty() && content.isEmpty()) {
            Toast.makeText(this, "标题和内容不能为空", Toast.LENGTH_SHORT).show();
            return;
        }

        if (mIsNewNote) {
            boolean success = insertNote(title, content);
            if (success) finish();
        } else {
            updateNote(title, content);
        }
    }

    // 插入新笔记（包含背景色默认值）
    private boolean insertNote(String title, String content) {
        try {
            ContentValues values = new ContentValues();
            values.put(NotePad.Notes.COLUMN_NAME_TITLE, title);
            values.put(NotePad.Notes.COLUMN_NAME_NOTE, content);
            values.put(NotePad.Notes.COLUMN_NAME_CREATE_DATE, mCreateDate);
            values.put(NotePad.Notes.COLUMN_NAME_MODIFICATION_DATE, System.currentTimeMillis());

            // 分类信息
            if (mCategorySpinner != null) {
                int pos = mCategorySpinner.getSelectedItemPosition();
                values.put(NotePad.Notes.COLUMN_NAME_CATEGORY, mCategories[pos]);
                values.put(NotePad.Notes.COLUMN_NAME_CATEGORY_COLOR, mCategoryColors[pos]);
            }

            // 新增：默认背景色（white）
            values.put(NotePad.Notes.COLUMN_NAME_BACKGROUND_COLOR, bgColorNames[0]);

            mUri = getContentResolver().insert(NotePad.Notes.CONTENT_URI, values);
            if (mUri == null) {
                Toast.makeText(this, "保存失败", Toast.LENGTH_SHORT).show();
                return false;
            }

            long noteId = ContentUris.parseId(mUri);
            if (noteId <= 0) {
                Toast.makeText(this, "保存失败", Toast.LENGTH_SHORT).show();
                return false;
            }

            mIsNewNote = false;
            Toast.makeText(this, "保存成功", Toast.LENGTH_SHORT).show();
            return true;
        } catch (Exception e) {
            Log.e(TAG, "插入失败", e);
            Toast.makeText(this, "保存失败: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            return false;
        }
    }

    // 更新笔记
    private void updateNote(String title, String content) {
        try {
            ContentValues values = new ContentValues();
            values.put(NotePad.Notes.COLUMN_NAME_TITLE, title);
            values.put(NotePad.Notes.COLUMN_NAME_NOTE, content);
            values.put(NotePad.Notes.COLUMN_NAME_MODIFICATION_DATE, System.currentTimeMillis());

            // 分类信息
            if (mCategorySpinner != null) {
                int pos = mCategorySpinner.getSelectedItemPosition();
                values.put(NotePad.Notes.COLUMN_NAME_CATEGORY, mCategories[pos]);
                values.put(NotePad.Notes.COLUMN_NAME_CATEGORY_COLOR, mCategoryColors[pos]);
            }

            int rows = getContentResolver().update(mUri, values, null, null);
            if (rows > 0) {
                Toast.makeText(this, "更新成功", Toast.LENGTH_SHORT).show();
                finish();
            } else {
                try (Cursor cursor = getContentResolver().query(mUri, null, null, null, null)) {
                    boolean exists = cursor != null && cursor.moveToFirst();
                    if (!exists) {
                        Toast.makeText(this, "更新失败：笔记已删除", Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(this, "内容未修改", Toast.LENGTH_SHORT).show();
                    }
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "更新失败", e);
            Toast.makeText(this, "更新失败: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    // 页面暂停时自动保存新笔记
    @Override
    protected void onPause() {
        super.onPause();
        if (mIsNewNote) {
            String title = mTitleText.getText().toString().trim();
            String content = mText.getText().toString().trim();
            if (!title.isEmpty() || !content.isEmpty()) {
                insertNote(title, content);
            }
        }
    }

    // 菜单相关（添加背景色按钮处理）
    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        MenuInflater inflater = getMenuInflater();
        inflater.inflate(R.menu.editor_menu, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        int itemId = item.getItemId();
        if (itemId == R.id.menu_save) {
            saveNoteManually();
            return true;
        } else if (itemId == R.id.menu_delete) {
            if (!mIsNewNote && mUri != null) {
                getContentResolver().delete(mUri, null, null);
                Toast.makeText(this, "笔记已删除", Toast.LENGTH_SHORT).show();
                finish();
            }
            return true;
        } else if (itemId == R.id.menu_color) {  // 新增：处理背景色选择
            showColorPickerDialog();
            return true;
        } else if (itemId == android.R.id.home) {
            finish();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }
}