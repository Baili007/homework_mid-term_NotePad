package com.example.android.notepad;

import android.net.Uri;
import android.provider.BaseColumns;

public final class NotePad {
    public static final String AUTHORITY = "com.example.android.notepad.NotePadProvider";

    // 私有构造函数，防止实例化
    private NotePad() {
    }

    // 笔记表结构定义
    public static final class Notes implements BaseColumns {
        // 私有构造函数
        private Notes() {
        }

        // 内容URI和MIME类型
        public static final Uri CONTENT_URI = Uri.parse("content://" + AUTHORITY + "/notes");
        public static final Uri LIVE_FOLDER_URI = Uri.parse("content://" + AUTHORITY + "/notes_live_folder");
        public static final String CONTENT_TYPE = "vnd.android.cursor.dir/vnd.google.note";
        public static final String CONTENT_ITEM_TYPE = "vnd.android.cursor.item/vnd.google.note";


        // 表字段
        public static final String COLUMN_NAME_TITLE = "title";
        public static final String COLUMN_NAME_NOTE = "note";
        public static final String COLUMN_NAME_CREATE_DATE = "created";
        public static final String COLUMN_NAME_MODIFICATION_DATE = "modification_date";

        // 默认排序方式（按修改时间倒序）
        public static final String DEFAULT_SORT_ORDER = COLUMN_NAME_MODIFICATION_DATE + " DESC";
        public static final String COLUMN_NAME_CATEGORY = "category";
        public static final String COLUMN_NAME_CATEGORY_COLOR = "category_color";

        // 新增：笔记背景色字段（用于存储背景色名称，如"white"、"yellow"）
        public static final String COLUMN_NAME_BACKGROUND_COLOR = "background_color";

    }
}