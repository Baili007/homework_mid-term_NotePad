package com.example.android.notepad;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.LiveFolders;

public class NotesLiveFolder extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        final Intent intent = getIntent();
        final String action = intent.getAction();

        if (LiveFolders.ACTION_CREATE_LIVE_FOLDER.equals(action)) {
            // 设置LiveFolder的Intent
            Intent liveFolderIntent = new Intent();

            // 设置LiveFolder的数据URI
            liveFolderIntent.setData(NotePad.Notes.LIVE_FOLDER_URI);

            // 设置LiveFolder的名称
            liveFolderIntent.putExtra(LiveFolders.EXTRA_LIVE_FOLDER_NAME, getString(R.string.live_folder_name));

            // 设置LiveFolder的图标
            liveFolderIntent.putExtra(LiveFolders.EXTRA_LIVE_FOLDER_ICON,
                    Intent.ShortcutIconResource.fromContext(this, R.drawable.live_folder_notes));

            // 设置LiveFolder的显示模式（列表模式）
            liveFolderIntent.putExtra(LiveFolders.EXTRA_LIVE_FOLDER_DISPLAY_MODE, LiveFolders.DISPLAY_MODE_LIST);

            // 设置点击LiveFolder项的Intent（编辑笔记）
            Intent noteIntent = new Intent(Intent.ACTION_EDIT);
            noteIntent.setData(NotePad.Notes.CONTENT_URI);
            liveFolderIntent.putExtra(LiveFolders.EXTRA_LIVE_FOLDER_BASE_INTENT, noteIntent);

            // 设置结果
            setResult(RESULT_OK, liveFolderIntent);
        } else {
            setResult(RESULT_CANCELED);
        }

        finish();
    }
}