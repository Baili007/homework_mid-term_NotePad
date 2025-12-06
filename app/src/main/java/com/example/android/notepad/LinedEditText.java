package com.example.android.notepad;

import android.content.Context;
import android.util.AttributeSet;
import android.widget.EditText;

/**
 * 自定义EditText（独立类，解决内部类加载失败问题）
 */
public class LinedEditText extends EditText {
    public LinedEditText(Context context) {
        super(context);
    }

    public LinedEditText(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public LinedEditText(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }
}