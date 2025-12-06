# 记事本应用 (NotePad)

一款轻量高效的安卓记事本应用，具备笔记管理、时间追踪、分类整理及个性化背景设置等功能，适合日常记录和管理各类信息。


## 功能亮点

### 一、基础功能

#### 1. 笔记查询功能
- **列表展示**：所有笔记以列表形式呈现，默认按修改时间倒序排列，最新笔记优先显示
- <img width="528" height="825" alt="image" src="https://github.com/user-attachments/assets/7938cfd0-b505-4208-b51c-79ef0e1a45cb" />

- **详情查看**：点击列表项可进入编辑界面，完整查看笔记内容
- <img width="518" height="896" alt="image" src="https://github.com/user-attachments/assets/104c4dac-36bd-40f9-9a2a-d5f0866643d5" />

- **数据交互**：通过`ContentProvider`实现数据查询与管理，支持标准的`ContentResolver`操作（查询、插入、更新、删除）

  ```java
  // 核心查询代码示例（NotesList.java）
  Cursor cursor = getContentResolver().query(
      NotePad.Notes.CONTENT_URI,
      projection,
      null,
      null,
      NotePad.Notes.DEFAULT_SORT_ORDER // 按修改时间倒序
  );
  ```


#### 2. 时间戳功能
- **自动记录**：笔记创建时自动生成`创建时间戳`（`create_date`），每次编辑后自动更新`修改时间戳`（`modification_date`）
- **精确追踪**：时间戳以毫秒级时间戳存储，确保时间记录的准确性
- **无需手动操作**：用户无需手动设置时间，系统自动维护时间信息
- <img width="518" height="823" alt="image" src="https://github.com/user-attachments/assets/01adfadc-8b4d-4b3c-b3e1-fca2e1cdb305" />


  ```java
  // 时间戳存储示例（NoteEditor.java）
  values.put(NotePad.Notes.COLUMN_NAME_CREATE_DATE, System.currentTimeMillis());
  values.put(NotePad.Notes.COLUMN_NAME_MODIFICATION_DATE, System.currentTimeMillis());
  ```


### 二、附加功能

#### 3. 笔记分类功能
- **预设分类**：提供4种常用分类（未分类、通知、计划、购物清单），满足多样化记录需求
- <img width="258" height="389" alt="image" src="https://github.com/user-attachments/assets/562dde4d-4f4c-430a-a0ab-d9441d1c89b4" />

- **分类标识**：每个分类对应专属颜色（如计划分类为浅橙色），视觉区分清晰
- **快速切换**：编辑界面通过下拉框（`Spinner`）实时切换分类，即时生效
- <img width="502" height="430" alt="image" src="https://github.com/user-attachments/assets/59d0f102-fef1-4ee1-983c-30bca32d7545" />

- **持久化存储**：分类信息随笔记保存，重新打开后保持原分类

  ```java
  // 分类数据定义（NoteEditor.java）
  private String[] mCategories = {"未分类", "通知", "计划", "购物清单"};
  private String[] mCategoryColors = {"#FFFFFF", "#FFEEEE", "#FFF8E1", "#FFF3E0"};
  ```


#### 4. 更换背景功能
- **多色选择**：支持7种背景色（白色、黄色、米色、粉色、淡紫色、蓝色、绿色），适配不同场景和心情
- <img width="513" height="542" alt="image" src="https://github.com/user-attachments/assets/5bd01d90-e8bf-436c-b037-1568013c0096" />

- **直观操作**：通过颜色选择弹窗（`dialog_color_picker.xml`）点击切换，所见即所得
- <img width="524" height="871" alt="image" src="https://github.com/user-attachments/assets/f02d148d-5267-4944-844b-a0a110da5f13" />

- **自动保存**：选择的背景色自动存储到数据库，重新打开笔记时自动恢复
- **颜色一致性**：通过颜色名称（如`bg_yellow`）关联资源，确保不同设备显示一致

  ```java
  // 背景色应用示例（NoteEditor.java）
  private void applyBackgroundColor(int colorIndex) {
      mNoteContainer.setBackgroundColor(getResources().getColor(bgColorValues[colorIndex]));
      if (!mIsNewNote && mUri != null) {
          ContentValues values = new ContentValues();
          values.put(NotePad.Notes.COLUMN_NAME_BACKGROUND_COLOR, bgColorNames[colorIndex]);
          getContentResolver().update(mUri, values, null, null);
      }
  }
  ```


## 核心代码结构

```
com.example.android.notepad
├── NotePad.java               // 全局常量定义（表名、字段名、URI等）
├── NotePadProvider.java       // 内容提供者，处理数据库CRUD操作
├── NoteEditor.java            // 笔记编辑界面（核心功能实现）
├── NotesList.java             // 笔记列表界面（查询与展示）
├── TitleEditor.java           // 标题编辑工具类
└── 资源文件
    ├── layout/
    │   ├── note_editor.xml    // 编辑界面布局（含输入框、分类下拉框）
    │   ├── notes_list.xml     // 列表界面布局
    │   └── dialog_color_picker.xml // 背景色选择弹窗布局
    ├── values/
    │   ├── colors.xml         // 背景色与分类色定义
    │   └── arrays.xml         // 背景色名称数组
    └── menu/
        └── editor_menu.xml    // 编辑界面菜单（保存、删除、背景色）
```


## 数据存储设计

采用SQLite数据库存储笔记数据，核心表结构如下：

| 字段名            | 类型    | 说明                            |
| ----------------- | ------- | ------------------------------- |
| _id               | INTEGER | 主键（自增，唯一标识）          |
| title             | TEXT    | 笔记标题                        |
| note              | TEXT    | 笔记内容                        |
| create_date       | INTEGER | 创建时间戳（毫秒）              |
| modification_date | INTEGER | 最后修改时间戳（毫秒）          |
| category          | TEXT    | 分类名称（默认"未分类"）        |
| category_color    | TEXT    | 分类对应的颜色值（如"#FFEEEE"） |
| background_color  | TEXT    | 背景色名称（如"bg_white"）      |


## 使用指南

1. **新建笔记**：在列表界面点击"新建"按钮，输入标题和内容后，可选择分类和背景色，点击"保存"完成创建
2. **编辑笔记**：点击列表中的笔记项进入编辑界面，修改内容后点击"保存"更新
3. **分类管理**：通过编辑界面的下拉框选择分类，自动应用对应分类颜色
4. **更换背景**：点击菜单中的"背景色"按钮，在弹窗中选择喜欢的背景色
5. **删除笔记**：在编辑界面点击"删除"菜单，确认后删除当前笔记


## 权限说明

- `android.permission.WRITE_EXTERNAL_STORAGE`：用于存储笔记相关数据
- `android.permission.READ_EXTERNAL_STORAGE`：用于读取笔记数据
- 内容提供者权限：通过`android:authorities`实现应用内数据访问控制
