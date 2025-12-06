package com.example.android.notepad;

import android.app.ListActivity;
import android.app.LoaderManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.ContentUris;
import android.content.Context;
import android.content.Intent;
import android.content.Loader;
import android.content.CursorLoader;
import android.database.Cursor;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.ContextMenu;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.SimpleCursorAdapter;
import android.widget.Spinner;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class NotesList extends ListActivity implements LoaderManager.LoaderCallbacks<Cursor> {
    private static final String TAG = "NotesList";
    private static final String[] PROJECTION = {
            NotePad.Notes._ID,
            NotePad.Notes.COLUMN_NAME_TITLE,
            NotePad.Notes.COLUMN_NAME_MODIFICATION_DATE,
            NotePad.Notes.COLUMN_NAME_CATEGORY,
            NotePad.Notes.COLUMN_NAME_CATEGORY_COLOR
    };

    private static final int COLUMN_INDEX_TITLE = 1;
    private static final int COLUMN_INDEX_MOD_DATE = 2;
    private static final int COLUMN_INDEX_CATEGORY_COLOR = 4;

    private SimpleCursorAdapter mAdapter;
    private EditText mSearchEditText;
    private String mSearchKeyword = "";
    private Spinner mSortSpinner;
    private Spinner mFilterSpinner;
    private String[] mSortOptions;
    private String[] mFilterCategories;
    private String mCurrentFilter = null;
    private String mCurrentSortOrder;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.notes_list_layout);

        // 初始化排序和筛选选项（从资源文件获取，支持国际化）
        mSortOptions = getResources().getStringArray(R.array.sort_options);
        mFilterCategories = getResources().getStringArray(R.array.filter_categories);
        mCurrentSortOrder = NotePad.Notes.DEFAULT_SORT_ORDER;

        // 确保Intent数据URI有效
        Intent intent = getIntent();
        if (intent.getData() == null) {
            intent.setData(NotePad.Notes.CONTENT_URI);
        }

        // 初始化搜索框
        initSearchEditText();

        // 初始化排序Spinner
        initSortSpinner();

        // 初始化分类筛选Spinner
        initFilterSpinner();

        // 注册上下文菜单
        getListView().setOnCreateContextMenuListener(this);
        getListView().setChoiceMode(ListView.CHOICE_MODE_SINGLE);

        // 初始化适配器
        initAdapter();

        // 初始化Loader
        getLoaderManager().initLoader(0, null, this);
    }

    /**
     * 初始化搜索框
     */
    private void initSearchEditText() {
        mSearchEditText = (EditText) findViewById(R.id.search_edit);
        if (mSearchEditText == null) {
            Log.w(TAG, "搜索框未在布局中找到");
            return;
        }

        mSearchEditText.setHint(R.string.search_hint);
        mSearchEditText.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        mSearchEditText.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable s) {
                mSearchKeyword = s.toString().trim();
                restartLoader();
            }
        });

        // 软键盘搜索按钮监听
        mSearchEditText.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                hideKeyboard(v);
                return true;
            }
            return false;
        });
    }

    /**
     * 初始化排序下拉框
     */
    private void initSortSpinner() {
        mSortSpinner = (Spinner) findViewById(R.id.sort_spinner);
        if (mSortSpinner == null) {
            Log.w(TAG, "排序下拉框未在布局中找到");
            return;
        }

        ArrayAdapter<String> sortAdapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_item,
                mSortOptions
        );
        sortAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        mSortSpinner.setAdapter(sortAdapter);
        mSortSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) {
                mCurrentSortOrder = (pos == 0)
                        ? NotePad.Notes.COLUMN_NAME_CATEGORY + " ASC, " + NotePad.Notes.DEFAULT_SORT_ORDER
                        : NotePad.Notes.DEFAULT_SORT_ORDER;
                restartLoader();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });
    }

    /**
     * 初始化分类筛选下拉框
     */
    private void initFilterSpinner() {
        mFilterSpinner = (Spinner) findViewById(R.id.filter_spinner);
        if (mFilterSpinner == null) {
            Log.w(TAG, "筛选下拉框未在布局中找到");
            return;
        }

        ArrayAdapter<String> filterAdapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_item,
                mFilterCategories
        );
        filterAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        mFilterSpinner.setAdapter(filterAdapter);
        mFilterSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) {
                mCurrentFilter = (pos == 0)
                        ? null
                        : NotePad.Notes.COLUMN_NAME_CATEGORY + " = ?";
                restartLoader();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });
    }

    /**
     * 初始化列表适配器
     */
    private void initAdapter() {
        mAdapter = new SimpleCursorAdapter(
                this,
                R.layout.noteslist_item,
                null,
                new String[]{
                        NotePad.Notes.COLUMN_NAME_TITLE,
                        NotePad.Notes.COLUMN_NAME_MODIFICATION_DATE,
                        NotePad.Notes.COLUMN_NAME_CATEGORY_COLOR
                },
                new int[]{
                        android.R.id.text1,
                        R.id.note_timestamp,
                        R.id.note_container
                },
                0
        );

        // 自定义ViewBinder处理时间格式化和背景色
        mAdapter.setViewBinder((view, cursor, columnIndex) -> {
            if (columnIndex == COLUMN_INDEX_MOD_DATE) {
                try {
                    long modDate = cursor.getLong(columnIndex);
                    String dateStr = new SimpleDateFormat(
                            "yyyy-MM-dd HH:mm:ss",
                            Locale.getDefault()
                    ).format(new Date(modDate));
                    ((TextView) view).setText(dateStr);
                } catch (Exception e) {
                    Log.e(TAG, "时间格式化失败", e);
                    ((TextView) view).setText(R.string.invalid_date);
                }
                return true;
            } else if (columnIndex == COLUMN_INDEX_CATEGORY_COLOR) {
                try {
                    String colorStr = cursor.getString(columnIndex);
                    view.setBackgroundColor(Color.parseColor(colorStr));
                } catch (Exception e) {
                    Log.e(TAG, "颜色解析失败", e);
                    view.setBackgroundColor(Color.WHITE);
                }
                return true;
            }
            return false;
        });

        setListAdapter(mAdapter);
    }

    /**
     * 重启Loader刷新数据
     */
    private void restartLoader() {
        if (getLoaderManager() != null) {
            getLoaderManager().restartLoader(0, null, this);
        }
    }

    /**
     * 搜索按钮点击事件
     */
    public void onClickSearch(View v) {
        if (mSearchEditText != null) {
            mSearchKeyword = mSearchEditText.getText().toString().trim();
            restartLoader();
        }
        hideKeyboard(v);
    }

    /**
     * 隐藏软键盘
     */
    private void hideKeyboard(View v) {
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) {
            imm.hideSoftInputFromWindow(v.getWindowToken(), 0);
        }
    }

    // Loader回调方法
    @Override
    public Loader<Cursor> onCreateLoader(int id, Bundle args) {
        String selection = null;
        String[] selectionArgs = null;

        try {
            if (!mSearchKeyword.isEmpty() && mCurrentFilter != null) {
                selection = mCurrentFilter + " AND (" +
                        NotePad.Notes.COLUMN_NAME_TITLE + " LIKE ? OR " +
                        NotePad.Notes.COLUMN_NAME_NOTE + " LIKE ?)";
                selectionArgs = new String[]{
                        mFilterCategories[mFilterSpinner.getSelectedItemPosition()],
                        "%" + mSearchKeyword + "%",
                        "%" + mSearchKeyword + "%"
                };
            } else if (!mSearchKeyword.isEmpty()) {
                selection = NotePad.Notes.COLUMN_NAME_TITLE + " LIKE ? OR " +
                        NotePad.Notes.COLUMN_NAME_NOTE + " LIKE ?";
                selectionArgs = new String[]{
                        "%" + mSearchKeyword + "%",
                        "%" + mSearchKeyword + "%"
                };
            } else if (mCurrentFilter != null) {
                selection = mCurrentFilter;
                selectionArgs = new String[]{
                        mFilterCategories[mFilterSpinner.getSelectedItemPosition()]
                };
            }
        } catch (Exception e) {
            Log.e(TAG, "查询条件构建失败", e);
            selection = null;
            selectionArgs = null;
        }

        return new CursorLoader(
                this,
                getIntent().getData(),
                PROJECTION,
                selection,
                selectionArgs,
                mCurrentSortOrder
        );
    }

    @Override
    public void onLoadFinished(Loader<Cursor> loader, Cursor data) {
        mAdapter.swapCursor(data);
        // 空列表提示（需在布局中定义empty_list_hint）
        TextView emptyView = (TextView) findViewById(R.id.empty_list_hint);
        if (emptyView != null) {
            getListView().setEmptyView(emptyView);
        }
    }

    @Override
    public void onLoaderReset(Loader<Cursor> loader) {
        mAdapter.swapCursor(null);
    }

    /**
     * 新建笔记按钮点击事件（确保意图正确）
     */
    public void createNewNote(View view) {
        Intent intent = new Intent(this, NoteEditor.class);
        intent.setAction(Intent.ACTION_INSERT); // 明确为插入动作
        intent.setData(NotePad.Notes.CONTENT_URI); // 传递集合URI
        startActivity(intent);
    }

    // 菜单相关方法
    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        MenuInflater inflater = getMenuInflater();
        inflater.inflate(R.menu.list_options_menu, menu);
        return super.onCreateOptionsMenu(menu);
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        int itemId = item.getItemId();
        if (itemId == R.id.menu_add) {
            createNewNote(null); // 调用新建笔记方法
            return true;
        } else if (itemId == R.id.menu_paste) {
            Intent pasteIntent = new Intent(this, NoteEditor.class);
            pasteIntent.setAction(Intent.ACTION_PASTE);
            pasteIntent.setData(NotePad.Notes.CONTENT_URI);
            startActivity(pasteIntent);
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    // 上下文菜单相关方法
    @Override
    public void onCreateContextMenu(ContextMenu menu, View view, ContextMenu.ContextMenuInfo menuInfo) {
        try {
            AdapterView.AdapterContextMenuInfo info = (AdapterView.AdapterContextMenuInfo) menuInfo;
            Cursor cursor = (Cursor) getListAdapter().getItem(info.position);
            if (cursor != null) {
                MenuInflater inflater = getMenuInflater();
                inflater.inflate(R.menu.list_context_menu, menu);
                menu.setHeaderTitle(cursor.getString(COLUMN_INDEX_TITLE));

                Uri uri = ContentUris.withAppendedId(getIntent().getData(), info.id);
                Intent intent = new Intent(null, uri);
                intent.addCategory(Intent.CATEGORY_ALTERNATIVE);
                intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);

                menu.addIntentOptions(
                        Menu.CATEGORY_ALTERNATIVE,
                        0,
                        0,
                        new ComponentName(this, NotesList.class),
                        null,
                        intent,
                        0,
                        null
                );
            }
        } catch (Exception e) {
            Log.e(TAG, "上下文菜单创建失败", e);
        }
    }

    @Override
    public boolean onContextItemSelected(MenuItem item) {
        try {
            AdapterView.AdapterContextMenuInfo info = (AdapterView.AdapterContextMenuInfo) item.getMenuInfo();
            Uri noteUri = ContentUris.withAppendedId(getIntent().getData(), info.id);
            int itemId = item.getItemId();

            if (itemId == R.id.context_open) {
                Intent editIntent = new Intent(this, NoteEditor.class);
                editIntent.setAction(Intent.ACTION_EDIT);
                editIntent.setData(noteUri);
                startActivity(editIntent);
                return true;
            } else if (itemId == R.id.context_copy) {
                ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                if (clipboard != null) {
                    clipboard.setPrimaryClip(ClipData.newUri(getContentResolver(), "Note", noteUri));
                }
                return true;
            } else if (itemId == R.id.context_delete) {
                getContentResolver().delete(noteUri, null, null);
                return true;
            }
        } catch (Exception e) {
            Log.e(TAG, "上下文菜单操作失败", e);
            return false;
        }
        return super.onContextItemSelected(item);
    }

    // 列表项点击事件
    @Override
    protected void onListItemClick(ListView l, View v, int position, long id) {
        try {
            Uri uri = ContentUris.withAppendedId(getIntent().getData(), id);
            String action = getIntent().getAction();

            if (Intent.ACTION_PICK.equals(action) || Intent.ACTION_GET_CONTENT.equals(action)) {
                setResult(RESULT_OK, new Intent().setData(uri));
                finish();
            } else {
                Intent editIntent = new Intent(this, NoteEditor.class);
                editIntent.setAction(Intent.ACTION_EDIT);
                editIntent.setData(uri);
                startActivity(editIntent);
            }
        } catch (Exception e) {
            Log.e(TAG, "列表项点击处理失败", e);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        restartLoader(); // 刷新数据
    }
}