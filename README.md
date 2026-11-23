# NotePad 记事本应用

移动软件开发课程期中实验。在课程提供的 NotePad 示例基础上，完成笔记时间戳、标题与正文搜索，实现文件夹分类、待办、笔记样式调节、置顶与重要度、最近删除和本地导出等扩展功能。

## 目录

- [一 实验环境与实验项目结构](#一-实验环境与实验项目结构)
- [二 基础功能模块](#二-基础功能模块)
- [三 扩展功能模块](#三-扩展功能模块)
- [四 数据存储](#四-数据存储)
- [五 截图文件索引](#五-截图文件索引)

## 一 实验环境与实验项目结构

### 1.1 实验环境

- **操作系统**：Windows 11。
- **开发工具**：Android Studio。
- **开发语言**：Java，界面布局使用 XML。
- **构建环境**：Android Gradle Plugin 8.12.2、Gradle 8.13、JBR 21.0.11。
- **项目 SDK 配置**：compileSdk 23、targetSdk 23、minSdk 11，实际构建使用 Build Tools 35.0.0。
- **运行环境**：Pixel_6 模拟器，Android 17（API 37）。

### 1.2 实验项目结构

本项目采用单应用、多 Activity 结构。`NotesList` 作为应用入口，组织笔记、待办和最近删除页面；`NoteEditor` 负责笔记详情与编辑。笔记和文件夹通过 ContentProvider 访问 SQLite，待办使用独立数据库保存。

以下目录树列出与本实验功能直接相关的目录和文件，省略构建产物、IDE 缓存及部分辅助资源。Java 类集中在 `com.example.android.notepad` 包中，界面资源放在 `res` 下，运行截图放在项目根目录的 `image` 中。

```text
NotePad/
├── app/
│   ├── build.gradle                          # 应用模块的 SDK 与构建配置
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml           # Activity、Provider 与清理接收器声明
│       │   ├── java/com/example/android/notepad/
│       │   │   ├── NotesList.java            # 笔记列表、搜索、分类筛选和排序
│       │   │   ├── NoteEditor.java           # 笔记详情、样式应用及导出入口
│       │   │   ├── NotePad.java              # 数据访问 URI 与笔记字段定义
│       │   │   ├── NotePadProvider.java      # 笔记、文件夹的 SQLite 数据访问
│       │   │   ├── NoteDate.java             # 北京时间与列表时间戳格式化
│       │   │   ├── NoteDialogs.java          # 文件夹管理、移动和重要度面板
│       │   │   ├── NoteSheets.java           # 弹出面板的公共布局与选项样式
│       │   │   ├── NoteFeatures.java         # 颜色、字号、分类等公共定义
│       │   │   ├── NotePageSettings.java     # 当前笔记的页面调节面板
│       │   │   ├── NotePaper.java            # 内置信纸背景绘制
│       │   │   ├── NoteExport.java           # PNG 长图与 UTF-8 TXT 文件生成
│       │   │   ├── TodoPanel.java            # 待办列表、颜色选择和滑动交互
│       │   │   ├── TodoStore.java            # 待办数据库与状态持久化
│       │   │   ├── RowReveal.java            # 列表滑动时的位移与渐变动画
│       │   │   ├── TrashRetention.java       # 最近删除保留期限与到期判断
│       │   │   └── TrashCleanupReceiver.java # 系统清理任务与开机后的检查
│       │   └── res/
│       │       ├── layout/                   # 页面和条目的 XML 布局
│       │       ├── menu/                     # 列表与详情页菜单
│       │       ├── drawable/                 # 时间标签、面板及页面背景
│       │       └── values/                   # 中文文案、颜色与主题
│       └── androidTest/                      # Android 设备端测试
├── gradle/wrapper/gradle-wrapper.properties  # Gradle Wrapper 版本配置
├── build.gradle                              # 项目级构建配置
├── settings.gradle                           # 模块声明
├── gradlew / gradlew.bat                     # Gradle 启动脚本
├── image/                                    # README 通过相对路径引用的运行截图
└── README.md                                 # 实验说明、实现逻辑与截图
```

功能调用关系上，列表与详情页负责接收用户操作，`NoteDialogs` 等界面类负责展示选择面板，实际的数据修改交给 `NotePadProvider` 或 `TodoStore`。这种组织方式使文件夹选择、信纸绘制和导出逻辑能够被相关页面复用，也便于按功能定位源码。

### 1.3 功能总览

| 类型 | 功能 | 主要实现位置 |
| --- | --- | --- |
| 基础功能 | 最后修改时间戳 | `NoteDate.java`、`NoteEditor.java`、`NotesList.java` |
| 基础功能 | 标题与正文搜索、命中高亮 | `NotesList.java` |
| 扩展功能 | 文件夹分类与移动 | `NoteDialogs.java`、`NotePadProvider.java` |
| 扩展功能 | 待办及完成状态、颜色与手势 | `TodoStore.java`、`TodoPanel.java` |
| 扩展功能 | 信纸、文字颜色与单篇字号 | `NotePageSettings.java`、`NotePaper.java` |
| 扩展功能 | 置顶、重要度与排序 | `NotesList.java`、`NoteDialogs.java` |
| 扩展功能 | 最近删除与 30 天保留 | `TrashRetention.java`、`TrashCleanupReceiver.java` |
| 扩展功能 | PNG 图片与 TXT 纯文本导出 | `NoteExport.java`、`NoteEditor.java` |

文档中的截图采用课程学习、校园生活和项目协作场景。创建与删除时间由应用在导入演示数据时记录，随后正常操作引起的修改使用实际操作时间。

### 1.4 技术栈与主要组件

本项目使用 **Java + Android 原生 View 界面体系**。基础页面采用 XML 布局，文件夹侧栏、待办卡片和部分底部面板通过 Java 动态创建控件。`LinearLayout`、`FrameLayout` 属于布局容器，`ListView` 属于列表控件，它们在同一个原生 View 界面中配合使用。项目未使用 Jetpack Compose。

| 技术或组件 | 在本项目中的用途 | 主要实现位置 |
| --- | --- | --- |
| Java、Android SDK 与 Activity | 编写业务逻辑，通过 `NotesList` 和 `NoteEditor` 组织列表与详情页面，使用 Intent 打开相关页面或系统文件保存器。 | `NotesList.java`、`NoteEditor.java` |
| XML、LinearLayout、FrameLayout | `LinearLayout` 按横向或纵向排列顶栏、正文与底部导航；`FrameLayout` 叠放列表区域、右下角新增按钮，以及条目内容和滑动操作区。 | `res/layout/notes_list.xml`、`noteslist_item.xml`、`note_editor.xml` |
| ListView 与适配器 | 自定义 `NoteListView` 继承 `ListView` 并处理滑动事件。笔记与最近删除列表使用 `SimpleCursorAdapter` 绑定查询结果；待办列表使用 `BaseAdapter` 生成卡片。 | `NoteListView.java`、`NotesList.java`、`TodoPanel.java` |
| SearchView、CursorLoader 与 LoaderManager | 接收搜索关键字，按标题、正文和当前文件夹条件查询，通过加载回调更新列表数据。 | `NotesList.java` |
| SQLite、SQLiteOpenHelper | 在本地建立笔记、文件夹和待办数据表，执行增删改查，并在数据库版本变化时补充或迁移字段。 | `NotePadProvider.java`、`TodoStore.java` |
| ContentProvider 与 ContentResolver | 列表和详情页通过 URI 访问笔记、文件夹数据；Provider 统一处理查询、修改、事务和数据变更通知。 | `NotePadProvider.java`、`NotesList.java`、`NoteEditor.java` |
| SharedPreferences | 保存列表排序规则等少量偏好设置。每篇笔记的信纸、颜色和字号仍分别保存在该笔记的数据库字段中。 | `NotesList.java`、`NoteFeatures.java` |
| Dialog、AlertDialog 与动态 View | 展示分类选择、文件夹管理、重要度和页面调节面板，并在删除等操作前确认。 | `NoteDialogs.java`、`NoteSheets.java`、`NotePageSettings.java` |
| SpannableString、Canvas 与自定义绘制 | 为搜索命中文字添加颜色；使用 Canvas 绘制内置信纸、图标和待办圆点等界面元素。 | `NotesList.java`、`NotePaper.java`、`NoteIconView.java`、`TodoPanel.java` |
| MotionEvent、ValueAnimator 与 ObjectAnimator | 判断横向滑动方向和距离，实现条目随手指移动、操作区渐显、释放回弹及待办状态切换动画。 | `NoteListView.java`、`RowReveal.java`、`TodoPanel.java` |
| 系统文件保存接口、Bitmap 与 StaticLayout | 通过 `ACTION_CREATE_DOCUMENT` 选择文件位置，使用完整文字排版高度绘制 PNG 长图，并支持 UTF-8 纯文本写出。 | `NoteEditor.java`、`NoteExport.java` |
| AlarmManager 与 BroadcastReceiver | 安排最近删除到期检查，并在收到清理或开机广播后重新检查保留期限。 | `TrashRetention.java`、`TrashCleanupReceiver.java` |

例如，笔记列表先通过 `CursorLoader` 和 `ContentResolver` 查询 Provider，Provider 从 SQLite 返回 `Cursor`，再由 `SimpleCursorAdapter` 绑定到 `NoteListView` 的条目布局。页面调节则把用户选择写回当前笔记，详情页应用对应的文字样式与 `NotePaper` 背景。技术组件与实际功能通过这些调用过程衔接。

## 二 基础功能模块

### 2.1 笔记时间戳

**功能效果。** 笔记列表显示的是笔记的**最后修改时间**。创建时间存储在独立的 `created` 字段中，列表时间标签取自 `modified` 字段。格式为 `yyyy年MM月dd日 HH:mm`，例如 `2026年11月23日 15:28`，时间标签使用浅灰背景。最近删除列表显示删除时间，方便判断误删发生的时间。

**实现逻辑。** 数据库用毫秒时间戳保存 `created` 与 `modified`。新笔记保存时记录创建与修改时间，后续修改标题、正文、信纸、背景、字号、文字颜色、分类等属性时更新 `modified`。保存前比较当前值与数据库值，仅打开笔记、重复选择当前设置或无修改返回时，保留原时间。显示时统一转换为 `Asia/Shanghai` 北京时间。

时间显示精确到分钟，同一分钟内多次编辑可能显示相同文字，数据库仍记录实际毫秒时间。

**关键代码。** 日期格式化与保存时写入修改时间的片段如下。

```java
static String format(long timestamp, long now) {
    TimeZone zone = TimeZone.getTimeZone("Asia/Shanghai");
    SimpleDateFormat format = new SimpleDateFormat("yyyy年MM月dd日 HH:mm", Locale.CHINA);
    format.setTimeZone(zone);
    return format.format(new Date(timestamp));
}
```

源码位置 [NoteDate.java](app/src/main/java/com/example/android/notepad/NoteDate.java#L10)。

```java
long modified = System.currentTimeMillis();
values.put(NotePad.Notes.COLUMN_NAME_MODIFICATION_DATE, modified);
values.put("background", mBackground);
values.put("paper_style", mPaperStyle); values.put("font_color", mFontColor); values.put("font_size", mFontIndex);
values.put("category_id", mCategory);
```

源码位置 [NoteEditor.java](app/src/main/java/com/example/android/notepad/NoteEditor.java#L395)。

**运行截图与说明。** 首页中「期中项目验收清单」「小组展示流程」等笔记在标题和正文摘要下方显示浅灰色时间标签。标签采用完整年月日和 24 小时时分，既能区分不同日期的笔记，也能让同一天的修改记录具有可读性。置顶条目与普通条目使用相同的时间格式，时间信息不随条目的底色发生变化。

截图记录的是各篇笔记当前保存的最后修改时间。演示数据集中导入，因此多篇笔记显示相同分钟是正常情况。后续修改正文或当前笔记的样式并保存后，应用写入新的 `modified`，列表重新加载时显示更新后的时间；只打开查看并返回则保留原值。创建时间仍单独保存在 `created`，仅在选择按创建时间排序时参与排序。最近删除使用的删除时间另见 3.5 节。

| 首页与完整时间戳 |
| --- |
| <a href="image/01_notes_list_timestamps.png"><img src="image/01_notes_list_timestamps.png" width="300" alt="首页与完整时间戳"></a> |
| 浅灰标签显示最后修改时间，创建时间另存于数据库。 |

### 2.2 根据标题或正文搜索

**功能效果。** 输入关键字后实时筛选当前范围内的笔记，支持标题或正文匹配。命中文字以黄色突出显示，较长内容围绕匹配位置生成摘要，搜索无结果时显示提示。

**实现逻辑。** `SearchView` 的查询回调更新关键字，再通过 `CursorLoader` 重新查询。查询条件由当前文件夹范围和 `(title LIKE ? OR note LIKE ?)` 组合，使用参数传入关键字，并转义 `%`、`_` 和反斜杠。列表使用 `SpannableString` 为所有命中位置添加颜色。

**关键代码。** 以下为列表查询条件和显示高亮的实现。

```java
@Override public Loader<Cursor> onCreateLoader(int id, Bundle args) {
    String selection = mTrash ? "1" : mCategory < 0 ? "1" : "category_id=" + mCategory;
    String[] arguments = null;
    if (!TextUtils.isEmpty(mQuery)) {
        String escaped = mQuery.replace("\\", "\\\\").replace("%", "\\%")
                .replace("_", "\\_");
        String pattern = "%" + escaped + "%";
        selection += " AND (title LIKE ? ESCAPE '\\' OR note LIKE ? ESCAPE '\\')";
        arguments = new String[] { pattern, pattern };
    }
    return new CursorLoader(this, mTrash ? NoteFeatures.TRASH_URI : getIntent().getData(), PROJECTION,
            selection, arguments, mTrash ? "deleted_at DESC, _id DESC" : "pinned DESC, " + SORT_ORDERS[mSortOrder]);
}
```

源码位置 [NotesList.java](app/src/main/java/com/example/android/notepad/NotesList.java#L331)。

```java
private CharSequence highlightMatches(String text) {
    if (TextUtils.isEmpty(mQuery) || TextUtils.isEmpty(text)) return text;
    SpannableString result = new SpannableString(text);
    int index = matchIndex(text, 0);
    while (index >= 0) {
        result.setSpan(new ForegroundColorSpan(0xFFD4AA00), index, index + mQuery.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        index = matchIndex(text, index + mQuery.length());
    }
    return result;
}
```

源码位置 [NotesList.java](app/src/main/java/com/example/android/notepad/NotesList.java#L756)。

**运行截图与说明。** 在首页搜索框输入「验收」后，列表缩小为两篇匹配笔记，顶部数量随查询结果更新。「期中项目验收清单」直接在标题中命中关键字，「小组讨论纪要」的标题不包含该词，但正文中的「验收时用标题和正文各搜索一次」包含关键字，因此同样被保留。这两条结果分别体现标题查询与正文查询，命中的文字以黄色突出显示，便于用户看出该笔记被检索到的原因。

右图改为搜索「不存在的课堂记录」后，列表显示「没有匹配的笔记」，顶部数量变为 0。原有笔记仍保存在数据库中，空状态仅表示当前关键字没有匹配项；清空搜索框即可恢复当前分类范围内的列表。在文件夹内搜索时，查询条件还会保留该文件夹范围，避免把其他文件夹的笔记混入结果。

| 标题与正文搜索 | 搜索无结果 |
| --- | --- |
| <a href="image/02_search_title_and_body.png"><img src="image/02_search_title_and_body.png" width="300" alt="标题与正文搜索"></a> | <a href="image/03_search_empty_state.png"><img src="image/03_search_empty_state.png" width="300" alt="搜索无结果"></a> |
| 「验收」分别命中标题与正文，并突出显示。 | 无匹配时显示清楚的空状态。 |

## 三 扩展功能模块

### 3.1 文件夹分类管理

**功能效果。** 点击左上角「全部」打开侧栏，查看全部、未分类及自建文件夹。支持新建、重命名、删除文件夹，按文件夹筛选笔记，以及将笔记移动到目标文件夹。详情页点击当前文件夹名称，也会打开同一套移动面板。

**实现逻辑。** `categories` 表存储文件夹 ID 和名称，笔记的 `category_id` 关联文件夹，值为 0 时表示未分类。文件夹选择界面统一由 `NoteDialogs.categoryPicker()` 创建，列表和编辑器共用。名称提交时检查空值、长度和重名。长按文件夹进入重命名或删除操作。

文件夹管理与删除方式面板使用独立卡片、分隔线和间距区分操作，涉及删除笔记的选项使用浅红背景，并解释处理结果。选择后还需要确认。

删除文件夹提供两种方式。「仅删除文件夹，保留笔记」将笔记归入未分类。「同时删除文件夹和笔记」将其中的有效笔记移入最近删除。Provider 在同一个数据库事务中处理笔记归属和文件夹删除。

**关键代码。** 列表中的移动操作通过文件夹选择回调更新笔记的分类字段。

```java
private void chooseCategory(final ArrayList<Long> ids, long current) {
    if (ids.isEmpty() || mLoading) return;
    mDialogs.categoryPicker(current, new NoteDialogs.CategoryChoice() {
        @Override public void select(long category) {
            ContentValues values = new ContentValues(); values.put("category_id", category);
            updateNotes(ids, values, false);
        }
    });
}
```

源码位置 [NotesList.java](app/src/main/java/com/example/android/notepad/NotesList.java#L799)。

删除文件夹时，以下代码处理归入未分类以及同步移入最近删除。

```java
ContentValues uncategorized = new ContentValues();
uncategorized.put("category_id", 0);
if ("1".equals(uri.getQueryParameter("with_notes"))) {
    if (android.os.Binder.getCallingUid() != android.os.Process.myUid())
        throw new SecurityException("Folder content deletion is app-private");
    ContentValues deleted = new ContentValues();
    deleted.put("deleted_at", System.currentTimeMillis());
    database.update("notes", deleted, "category_id=? AND deleted_at=0", new String[] {String.valueOf(id)});
}
database.update("notes", uncategorized, "category_id=?", new String[] { String.valueOf(id) });
removed = database.delete("categories", "_id=?", new String[] { String.valueOf(id) });
```

源码位置 [NotePadProvider.java](app/src/main/java/com/example/android/notepad/NotePadProvider.java#L675)。

**运行截图与说明：侧栏与筛选。** 点击首页左上角「全部」后，左侧展开文件夹侧栏，原来的笔记页向右让出空间。侧栏将「全部」「未分类」与「我的文件夹」分区，文件夹名称右侧显示对应的笔记数量；「课程学习」「校园生活」「项目协作」用于区分课堂记录、生活观察和小组材料。右上方的文件夹加号图标提供新建入口。

右图选择「课程学习」后，顶部范围名称随之变为该文件夹，列表仅显示「移动开发复习提纲」与「SQLite 课堂笔记」两条相关记录。切换分类的过程改变列表查询范围，笔记内容和所属文件夹不会因查看而被改动。需要重新查看所有有效笔记时，再从侧栏选择「全部」。

| 文件夹侧栏 | 按文件夹筛选 |
| --- | --- |
| <a href="image/04_folder_sidebar.png"><img src="image/04_folder_sidebar.png" width="300" alt="文件夹侧栏"></a> | <a href="image/05_folder_filter.png"><img src="image/05_folder_filter.png" width="300" alt="按文件夹筛选"></a> |
| 全部、未分类和三个自建文件夹。 | 课程学习中的课堂笔记和复习提纲。 |

**文件夹管理与删除。** 长按已有文件夹后，首先打开管理面板。「重命名」与「删除文件夹」使用独立圆角卡片，中间增加分隔线和空白间距，删除入口另用浅红底色与红色文字提示。用户可以先辨认操作含义，再决定进入哪一项；点击取消或关闭符号则退出面板。

进入删除方式面板后，第一项明确写出「仅删除文件夹，保留笔记」，其结果是移除文件夹记录，并把笔记归入未分类。第二项为「同时删除文件夹和笔记」，说明文字提示笔记会移入最近删除并保留 30 天。两项分别具有独立点击区域，选定任一方式后还会弹出确认提示，确认后才执行对应的数据操作。

| 长按文件夹 | 文件夹删除方式 |
| --- | --- |
| <a href="image/06_folder_rename_delete.png"><img src="image/06_folder_rename_delete.png" width="300" alt="长按文件夹"></a> | <a href="image/07_folder_delete_options.png"><img src="image/07_folder_delete_options.png" width="300" alt="文件夹删除方式"></a> |
| 重命名与删除分为两张卡片，删除选项使用浅红色。 | 两种方式有分隔线和结果说明，点击后仍需确认。 |

**新建与移动。** 新建弹窗提供文件夹名称输入框及「最多 20 个字符」的提示。提交时还会校验空名称、保留名称和同名文件夹，校验通过后写入 `categories`，新文件夹随后出现在侧栏与移动面板中。

「移动到文件夹」面板以文件夹图标、名称和笔记数量展示目标位置，并保留「未分类」入口。截图从「校园开放日观察记录」详情页打开，当前所属的「校园生活」以黄色背景和勾选标记突出显示，便于用户确认原有归属。列表左滑后点击「移动」，或在详情页点击当前文件夹名称，均使用这一套选择界面；选择目标后更新笔记的 `category_id`，该笔记将按新归属出现在相应文件夹中。面板右上角也提供新建入口，便于在整理笔记时建立新的分类。

| 新建文件夹 | 统一移动面板 |
| --- | --- |
| <a href="image/08_folder_create.png"><img src="image/08_folder_create.png" width="300" alt="新建文件夹"></a> | <a href="image/09_move_folder_picker.png"><img src="image/09_move_folder_picker.png" width="300" alt="统一移动面板"></a> |
| 名称输入与长度提示。 | 列表移动和详情页选择文件夹共用。 |

### 3.2 待办管理

**功能效果。** 待办支持新建、编辑、颜色设置、完成与恢复、删除。未完成事项按所选颜色显示，完成后背景变灰，未完成与已完成分组排列。点击前方圆点可切换完成状态。

从右向左滑动未完成事项显示「颜色」「删除」，已完成事项只显示「删除」。从左向右滑动时卡片跟随手指移动，达到卡片宽度约 2/3 后松手切换完成状态。

**实现逻辑。** 待办使用独立的 `todos.db`，存储文字、完成状态、创建时间和颜色。列表按 `done ASC, created DESC, _id DESC` 排列。完成状态与颜色分别存储，因此恢复未完成时可以重新使用原来的颜色。手势监听区分横向滑动与纵向滚动，释放后根据距离决定切换或回弹，`RowReveal` 负责位移和渐变。

**关键代码。** 完成状态持久化与右滑阈值判断如下。

```java
void setDone(long id, boolean done) {
    ContentValues values = new ContentValues(); values.put("done", done ? 1 : 0);
    getWritableDatabase().update("todos", values, "_id=?", new String[] {"" + id});
}
```

源码位置 [TodoStore.java](app/src/main/java/com/example/android/notepad/TodoStore.java#L55)。

```java
float threshold = touchRow == null ? Float.MAX_VALUE
        : touchRow.findViewWithTag("todo_card").getWidth() * 2f / 3f;
boolean toggle = action == MotionEvent.ACTION_UP && dx >= threshold;
```

源码位置 [TodoPanel.java](app/src/main/java/com/example/android/notepad/TodoPanel.java#L101)。

**运行截图与说明：任务状态。** 待办页以「录制期中项目演示」「给分类管理流程补一张截图」等具体事项展示使用场景。截图上方是四条未完成待办，分别使用浅黄、浅绿、浅粉和浅橙色；下方两条已完成事项使用灰色背景与浅灰文字，前方圆点显示勾选状态。两组之间有分隔线，顶部同时统计未完成数量与待办总数，便于查看剩余工作量。

点击事项前方的圆点会切换完成状态，条目随后进入对应分组。颜色索引与完成状态分别保存，所以将已完成事项恢复为未完成后，可以重新使用原先选定的颜色。点击事项文字区域可编辑内容，右下角「＋」用于添加新待办。

| 待办完成状态与颜色 | 未完成待办左滑 |
| --- | --- |
| <a href="image/10_todo_states_colors.png"><img src="image/10_todo_states_colors.png" width="300" alt="待办完成状态与颜色"></a> | <a href="image/11_todo_swipe_actions.png"><img src="image/11_todo_swipe_actions.png" width="300" alt="未完成待办左滑"></a> |
| 四条未完成、两条已完成，完成事项灰显。 | 颜色和删除按钮随滑动展示。 |

**滑动操作与配色。** 右侧的左滑示例中，未完成事项的正文区域随手指向左移动，在该条目右侧逐步露出「颜色」「删除」按钮，其他事项仍保留原位置。已完成事项的左滑操作仅保留删除入口。向右滑则用于切换完成状态，需要滑动达到卡片宽度约 2/3 后松手；距离不足时条目回弹，避免轻微横向移动就误改状态。滑动展开、收回及状态切换包含位移和渐变动画，静态截图展示的是操作面板展开后的状态。

点击「颜色」打开下方配色面板，六个圆点分别对应白、黄、绿、蓝、粉和浅橙色，勾选标记指示当前颜色。截图中浅黄色被选中，选择其他颜色会立即更新这条待办并保存，不影响其他事项。待办删除前会提示「删除后无法恢复」，其数据独立存储，不会进入笔记的最近删除列表。

| 待办颜色面板 |
| --- |
| <a href="image/12_todo_color_picker.png"><img src="image/12_todo_color_picker.png" width="300" alt="待办颜色面板"></a> |
| 颜色选择作用于当前待办。 |

### 3.3 信纸与单篇文字样式

**功能效果。** 「页面调节」提供纸张底色、纸张风格、文字颜色和正文字号。所有设置都只作用于当前笔记并自动保存。文字颜色提供黑、红、橙、绿、蓝、紫六色，用实心圆点展示选项。正文字号分为小、标准、大、特大四档。

「更多」中提供空白、横线、方格、点阵、复古信笺、绿叶、小花及渐变信纸等 10 种内置风格。选中风格后直接返回详情。顶栏颜色与信纸协调，列表用置顶状态突出重点笔记。

**实现逻辑。** 每篇笔记保存 `background`、`paper_style`、`font_color` 和 `font_size`，加载时恢复自己的设置。`NotePaper` 使用 Canvas 绘制线条、网格、点阵和装饰图案。编辑器从当前笔记字号索引取出 sp 值，并将文字颜色应用于标题和正文。

**关键代码。** 字号、文字颜色和样式面板回调的关键片段如下。

```java
mText.setPadding(margin, NoteFeatures.dp(this, 8), margin, NoteFeatures.dp(this, 24));
mText.setTextSize(font);
mTitle.setTextColor(NoteFeatures.textColor(mFontColor));
mText.setTextColor(NoteFeatures.textColor(mFontColor));
```

源码位置 [NoteEditor.java](app/src/main/java/com/example/android/notepad/NoteEditor.java#L439)。

```java
final NotePageSettings settings = new NotePageSettings(mBackground, mPaperStyle, mFontColor, mFontIndex);
settings.show(this, mDialogs, new NotePageSettings.Changed() {
    @Override public void apply() {
        mBackground = settings.background; mPaperStyle = settings.style;
        mFontColor = settings.fontColor; mFontIndex = settings.fontIndex;
        applyAppearance(); saveNote(false);
    }
});
```

源码位置 [NoteEditor.java](app/src/main/java/com/example/android/notepad/NoteEditor.java#L453)。

**运行截图与说明：调节入口与选项。** 页面调节面板明确标注「以下设置仅用于当前笔记，调整后自动保存」。上方显示当前信纸名称，六个纸张色块用于选择纯色底纸；中间的文字颜色以实心圆点和颜色名称展示，当前项附带选中标记；下方提供小、标准、大、特大四档正文字号。截图中选择的是蓝色文字和「大」字号，这些值来自当前笔记自身保存的字段。

点击「更多」后进入内置纸张风格面板，每项都有缩略预览和名称，用户可直接比较横线、方格、点阵、复古信笺及带装饰图案的信纸。截图中「绿叶」显示选中标记。点击任一风格会保存当前选择、关闭面板并返回笔记详情，用户可以马上查看样式与实际内容结合后的效果。

| 单篇页面调节 | 内置纸张风格 |
| --- | --- |
| <a href="image/13_page_settings.png"><img src="image/13_page_settings.png" width="300" alt="单篇页面调节"></a> | <a href="image/14_paper_styles.png"><img src="image/14_paper_styles.png" width="300" alt="内置纸张风格"></a> |
| 纸张、实心文字颜色圆点与单篇字号。 | 线条、网格、信笺、绿叶和渐变等选择。 |

**调节后的详情效果。** 下图为「校园开放日观察记录」的实际详情页。标题和正文使用同一套蓝色文字，正文以较大字号展示分段记录，纸张右上角保留绿叶装饰。该图展示了设置面板中的选项如何作用到真实笔记内容，而非只在选项缩略图中改变外观。

重新进入这篇笔记时，会从数据库恢复相同的信纸、颜色和字号；切换到其他笔记则读取其他笔记自己的设置。笔记列表仍使用统一的条目外观，只有置顶状态使用浅黄色区分，不把各篇信纸背景带入列表。调整样式构成有效修改时，也会更新这篇笔记的最后修改时间。

| 当前笔记应用信纸与文字样式 |
| --- |
| <a href="image/15_note_editor.png"><img src="image/15_note_editor.png" width="300" alt="当前笔记应用信纸与文字样式"></a> |
| 绿叶信纸、蓝色标题与正文，以及较大正文字号的组合效果。 |

### 3.4 置顶、重要度与排序

**功能效果。** 笔记左滑直接显示置顶或取消置顶、移动、重要度、删除四个按钮。重要度提供普通、重要、非常重要三个等级，后两级在列表显示标记。右上角打开排序面板，可按修改时间、创建时间或重要度排序。

**实现逻辑。** `pinned` 与 `importance` 分别存储置顶状态和重要度。正常列表的查询先按 `pinned DESC` 分组，再拼接用户选定的排序规则，因此多个置顶笔记内部仍遵守当前排序。重要度作为独立选项，用户选择按重要度排序时才按等级排列。

**关键代码。** 当前的排序规则与查询方式如下。

```java
private static final String[] SORT_ORDERS = {
        "modified DESC, _id DESC", "modified ASC, _id ASC",
        "created DESC, _id DESC", "created ASC, _id ASC",
        "importance DESC, modified DESC, _id DESC"
};
```

源码位置 [NotesList.java](app/src/main/java/com/example/android/notepad/NotesList.java#L70)。

```java
return new CursorLoader(this, mTrash ? NoteFeatures.TRASH_URI : getIntent().getData(), PROJECTION,
        selection, arguments, mTrash ? "deleted_at DESC, _id DESC" : "pinned DESC, " + SORT_ORDERS[mSortOrder]);
```

源码位置 [NotesList.java](app/src/main/java/com/example/android/notepad/NotesList.java#L341)。

**运行截图与说明：置顶和重要度。** 对首页中的置顶笔记从右向左滑动后，条目原来的内容区域展示「取消置顶」「移动」「重要度」「删除」四个圆形操作按钮，操作区占用当前条目空间，不额外插入一行。由于截图中的笔记已经置顶，第一个按钮显示「取消置顶」；普通笔记在同一位置显示「置顶」。置顶状态还通过条目的浅黄色底色与「↑ 置顶」文字提示，便于快速定位。

点击「重要度」后，底部面板提供普通、重要、非常重要三个等级，每项配有图标和用途说明，当前等级使用背景和勾选标记突出显示。截图中的「期中项目验收清单」选择了「非常重要」，列表右上角显示对应等级标记。重要度与置顶分别保存：前者表示内容优先级，后者决定是否进入列表顶部的置顶分组。

| 笔记左滑操作 | 重要度选择 |
| --- | --- |
| <a href="image/16_note_swipe_actions.png"><img src="image/16_note_swipe_actions.png" width="300" alt="笔记左滑操作"></a> | <a href="image/17_importance_picker.png"><img src="image/17_importance_picker.png" width="300" alt="重要度选择"></a> |
| 置顶、移动、重要度、删除。 | 普通、重要、非常重要三级。 |

**排序规则与列表结果。** 点击首页右上角的排序入口，面板显示五种规则：修改时间从新到旧、修改时间从旧到新、创建时间从新到旧、创建时间从旧到新，以及重要度从高到低。单选圆点显示当前规则，截图中使用默认的修改时间从新到旧。选择其他规则后，列表按该规则重新查询，选择结果同时保存，方便下次进入时继续使用。

所有规则都先显示置顶分组，再显示普通笔记；同一分组内才按所选规则排列。例如选择按重要度排序时，两个分组内部各自按重要度从高到低排列，相同重要度再按修改时间从新到旧排列，因此多个置顶笔记仍有明确顺序。

| 笔记排序 |
| --- |
| <a href="image/18_note_sort.png"><img src="image/18_note_sort.png" width="300" alt="笔记排序"></a> |
| 修改时间、创建时间与重要度排序。 |

### 3.5 最近删除与保留期限

**功能效果。** 删除笔记后进入最近删除，显示删除时间和剩余保留天数，支持恢复、彻底删除和清空。彻底删除与清空操作需要确认，保留期限为删除后的 30 天。

**实现逻辑。** 普通删除设置 `deleted_at` 为当前时间，正常列表查询 `deleted_at=0`，最近删除查询 `deleted_at>0`。恢复将该字段重置为 0。清理逻辑按删除时间与当前时间的差值判断是否到期，Provider 操作时会检查过期记录，并安排系统闹钟，设备启动后也会重新检查。系统调度可能影响后台执行时刻，访问应用数据时会再次清理过期项。

**关键代码。** 到期判断、剩余天数和恢复操作如下。

```java
static int purge(SQLiteDatabase db, long now) {
    return db.delete("notes", "deleted_at>0 AND deleted_at<=?",
            new String[] {String.valueOf(now - RETENTION)});
}

static int remainingDays(long deletedAt, long now) {
    long age = Math.max(0, now - deletedAt);
    long left = Math.max(0, RETENTION - age);
    return (int) ((left + DAY - 1) / DAY);
}
```

源码位置 [TrashRetention.java](app/src/main/java/com/example/android/notepad/TrashRetention.java#L16)。

```java
private void restore(ArrayList<Long> ids) {
    ContentValues values = new ContentValues(); values.put("deleted_at", 0);
    updateNotes(ids, values, true);
}
```

源码位置 [NotesList.java](app/src/main/java/com/example/android/notepad/NotesList.java#L830)。

**运行截图与说明。** 底部切换到「最近删除」后，页面显示「社团招募海报（初稿）」和「小组汇报提纲（旧版）」两篇已删除笔记。每条仍保留标题与正文摘要，便于识别误删内容；下方的浅灰时间标签显示删除发生的年月日和时分，旁边显示剩余保留天数。截图中两篇笔记均处于刚删除后的保留期，显示「剩余 30 天」，这里的时间与首页的最后修改时间具有不同含义。

右图对其中一条左滑后，仅显示「恢复」与「彻底删除」。恢复会清除删除标记，使笔记重新进入正常列表；彻底删除需要再次确认，确认后移除数据库记录。页面顶部提示 30 天保留规则，到期处理由删除时间与当前时间的差值决定，并通过数据访问检查与系统清理任务执行。该截图展示的是保留期内的列表与操作入口，到期清理条件见上方代码。

| 最近删除列表 | 最近删除左滑 |
| --- | --- |
| <a href="image/19_trash_timestamps.png"><img src="image/19_trash_timestamps.png" width="300" alt="最近删除列表"></a> | <a href="image/20_trash_restore_delete.png"><img src="image/20_trash_restore_delete.png" width="300" alt="最近删除左滑"></a> |
| 旧稿显示删除时间与剩余天数。 | 恢复与彻底删除入口。 |

### 3.6 本地导出

**功能效果。** 详情页右上角提供「导出为图片」和「导出为纯文本」。选择格式后，通过系统文件保存器选择本地目录和文件名。

PNG 保留标题、日期、正文、信纸、文字颜色和当前笔记字号。宽度固定为 1080 像素，高度按完整内容计算，内容超过屏幕时生成一张长图。短笔记最小高度 480 像素，正文底部保留留白。TXT 使用 UTF-8 编码保存标题和正文，便于复制、检索和继续整理。

**实现逻辑。** 导出前保存当前笔记，再获取文字与样式快照。Android 4.4 及以上使用 `ACTION_CREATE_DOCUMENT` 取得目标 URI，后台线程先生成临时文件，再复制到用户选择的位置。长图使用 `StaticLayout` 计算完整文字高度，交给 Canvas 绘制。图片限制为 1800 万像素并检查高度不超过 30000 像素，超出时提示改用纯文本。

**关键代码。** 系统保存入口与格式写出逻辑如下。

```java
Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
        .setType(NoteExport.MIME[format]).putExtra(Intent.EXTRA_TITLE, NoteExport.filename(mPendingExport, format));
```

源码位置 [NoteEditor.java](app/src/main/java/com/example/android/notepad/NoteEditor.java#L486)。

```java
static void write(OutputStream output, int format, Snapshot s) throws IOException {
    if (format == 0) png(output, s);
    else if (format == 1) output.write(((s.title.length() == 0 ? "" : s.title + "\n\n") + s.body).getBytes("UTF-8"));
    else throw new IllegalArgumentException("Unknown export format");
}
```

源码位置 [NoteExport.java](app/src/main/java/com/example/android/notepad/NoteExport.java#L50)。

完整文字排版决定长图的高度。

```java
float unit = 3; int width = 1080, inset = Math.round(NoteFeatures.PAGE_INSET_DP * unit);
StaticLayout title = layout(s.title, paint(26 * unit, NoteFeatures.textColor(s.fontColor), true), width - inset * 2, 3 * unit);
StaticLayout text = layout(s.body, paint(s.font * unit, NoteFeatures.textColor(s.fontColor), false), width - inset * 2, 7 * unit);
int y = inset + (s.title.length() == 0 ? 0 : title.getHeight() + (int)(14 * unit));
int metadataY = y; y += 30 * unit;
long requested = (long)y + text.getHeight() + inset;
```

源码位置 [NoteExport.java](app/src/main/java/com/example/android/notepad/NoteExport.java#L63)。

**运行截图与说明：选择格式并保存。** 在「校园开放日观察记录」详情页点击右上角导出图标，底部面板提供图片和纯文本两个选项，并说明 PNG 保留信纸排版、TXT 保留原始文字。两种格式服务于不同用途：图片适合直接查看页面外观，纯文本适合复制正文或继续整理。

右图选择图片后进入 Android 系统文件保存器，位置为 Downloads，文件名根据笔记标题填入「校园开放日观察记录.png」。用户可以修改文件名或选择其他目录，再点击 SAVE 完成保存。保存器界面由 Android 系统提供，显示语言取决于模拟器系统设置；文件选择和写入过程不会把界面工具栏或操作按钮绘制进导出图片。

| 导出格式 | 系统保存位置 |
| --- | --- |
| <a href="image/21_export_formats.png"><img src="image/21_export_formats.png" width="300" alt="导出格式"></a> | <a href="image/22_export_save_location.png"><img src="image/22_export_save_location.png" width="300" alt="系统保存位置"></a> |
| 图片与纯文本两种格式。 | 选择目录与文件名后保存。 |

**模拟器中的保存与查看效果。** 保存完成后打开系统文件管理器，在「下载」目录中可以看到同名 PNG 文件、图片缩略图和文件大小。左图展示的是实际保存在模拟器公共目录中的文件，说明导出结果已经从应用内部写入用户选择的位置，能够由系统文件管理器访问。

点击该文件后，右图在模拟器图片查看器中打开完整内容。标题、蓝色正文、绿叶装饰及段落顺序与笔记设置对应，正文从开头的观察说明一直延伸到末尾记录。查看器把较长的图片缩小以适应屏幕，图片两侧的黑色区域属于查看器的显示背景；导出图片本身不包含 NotePad 的顶栏、底部导航或编辑按钮。该效果来自按完整正文高度生成的长图，详情页中需要滚动才能看到的内容也被一并写入。

| 文件管理器中的 PNG | 打开 PNG 查看内容 |
| --- | --- |
| <a href="image/23_export_png_in_downloads.png"><img src="image/23_export_png_in_downloads.png" width="300" alt="模拟器 Downloads 中保存的 PNG"></a> | <a href="image/24_export_png_opened.png"><img src="image/24_export_png_opened.png" width="300" alt="模拟器图片查看器中打开的笔记 PNG"></a> |
| Downloads 中显示校园开放日观察记录的图片缩略图。 | 图片查看器展示保存后的信纸、蓝色文字和完整正文。 |

## 四 数据存储

### 4.1 数据库与业务数据表

项目共有 **2 个 SQLite 数据库文件、3 张业务数据表**。数据库文件相当于存放数据表的容器，不能将 `.db` 文件名与表名混为一谈。笔记与文件夹放在同一个数据库中，待办使用独立数据库。

| 数据库文件 | 业务数据表 | 保存内容 | 管理类 |
| --- | --- | --- | --- |
| `note_pad.db` | `notes` | 笔记标题、正文、时间戳、分类、置顶、重要度、样式与删除状态。 | `NotePadProvider.DatabaseHelper` |
| `note_pad.db` | `categories` | 用户创建的文件夹名称与 ID。 | `NotePadProvider.DatabaseHelper` |
| `todos.db` | `todos` | 待办文字、完成状态、创建时间与颜色。 | `TodoStore` |

「最近删除」复用 `notes` 表，通过 `deleted_at` 区分有效笔记与已删除笔记，因此不需要额外建立回收站表。`notes.category_id` 在应用逻辑上对应 `categories._id`，同一文件夹可包含多篇笔记；值为 0 表示未分类。删除文件夹时，Provider 会在事务中处理笔记归属及文件夹记录。

源码位置 [NotePadProvider.java](app/src/main/java/com/example/android/notepad/NotePadProvider.java#L200)、[TodoStore.java](app/src/main/java/com/example/android/notepad/TodoStore.java#L19)。

### 4.2 各表主要字段

下面分别介绍三张表。每张表内的多行只是按用途对字段分组，不代表新增数据表。

**笔记表 `notes`**

| 字段 | 用途 |
| --- | --- |
| `_id`、`title`、`note` | 笔记主键、标题、正文。 |
| `created`、`modified` | 创建时间与最后修改时间，均为毫秒时间戳；首页时间标签显示 `modified`。 |
| `category_id` | 所属文件夹 ID，0 表示未分类。 |
| `pinned`、`importance` | 置顶状态与重要度；重要度 0、1、2 分别表示普通、重要、非常重要。 |
| `deleted_at` | 删除时间，0 表示有效笔记，大于 0 时用于最近删除展示及保留期限计算。 |
| `background`、`paper_style` | 当前笔记的底色索引与信纸风格索引。 |
| `font_color`、`font_size` | 当前笔记的文字颜色索引与正文字号索引。 |

**文件夹表 `categories`**

| 字段 | 用途 |
| --- | --- |
| `_id` | 文件夹主键，自增生成，供笔记记录所属文件夹。 |
| `name` | 文件夹名称，非空且唯一，避免出现同名分类。 |

**待办表 `todos`**

| 字段 | 用途 |
| --- | --- |
| `_id`、`text` | 待办主键与事项文字。 |
| `done` | 完成状态，0 表示未完成，1 表示已完成。 |
| `created` | 创建时间，用于同一完成状态分组内的排序。 |
| `color` | 待办原始配色索引；完成后界面显示灰色，恢复未完成时使用原颜色。 |

`note_pad.db` 当前版本为 9，`todos.db` 当前版本为 2。两者通过各自的 `SQLiteOpenHelper` 管理创建与升级：版本变化时执行相应的字段补充或迁移逻辑，保留已有记录。列表排序规则等少量偏好使用 `SharedPreferences` 保存，与上述三张业务表分开管理。

## 五 截图文件索引

图片集中放在根目录 `image/`，名称采用「两位连续编号 + 功能含义」，按正文首次展示顺序编号为 01～24，正文使用相对路径引用。目录仅保留本文使用的 PNG 截图。页面截图按比例压缩，完整截图可以点击打开。

| 文件名 | 展示内容 |
| --- | --- |
| [01_notes_list_timestamps.png](image/01_notes_list_timestamps.png) | 浅灰标签显示最后修改时间，创建时间另存于数据库。 |
| [02_search_title_and_body.png](image/02_search_title_and_body.png) | 「验收」分别命中标题与正文，并突出显示。 |
| [03_search_empty_state.png](image/03_search_empty_state.png) | 无匹配时显示清楚的空状态。 |
| [04_folder_sidebar.png](image/04_folder_sidebar.png) | 全部、未分类和三个自建文件夹。 |
| [05_folder_filter.png](image/05_folder_filter.png) | 课程学习中的课堂笔记和复习提纲。 |
| [06_folder_rename_delete.png](image/06_folder_rename_delete.png) | 重命名与删除分为两张卡片，删除选项使用浅红色。 |
| [07_folder_delete_options.png](image/07_folder_delete_options.png) | 两种方式有分隔线和结果说明，点击后仍需确认。 |
| [08_folder_create.png](image/08_folder_create.png) | 名称输入与长度提示。 |
| [09_move_folder_picker.png](image/09_move_folder_picker.png) | 列表移动和详情页选择文件夹共用。 |
| [10_todo_states_colors.png](image/10_todo_states_colors.png) | 四条未完成、两条已完成，完成事项灰显。 |
| [11_todo_swipe_actions.png](image/11_todo_swipe_actions.png) | 颜色和删除按钮随滑动展示。 |
| [12_todo_color_picker.png](image/12_todo_color_picker.png) | 颜色选择作用于当前待办。 |
| [13_page_settings.png](image/13_page_settings.png) | 纸张、实心文字颜色圆点与单篇字号。 |
| [14_paper_styles.png](image/14_paper_styles.png) | 线条、网格、信笺、绿叶和渐变等选择。 |
| [15_note_editor.png](image/15_note_editor.png) | 绿叶信纸、蓝色文字与较大正文字号的实际效果。 |
| [16_note_swipe_actions.png](image/16_note_swipe_actions.png) | 置顶、移动、重要度、删除。 |
| [17_importance_picker.png](image/17_importance_picker.png) | 普通、重要、非常重要三级。 |
| [18_note_sort.png](image/18_note_sort.png) | 修改时间、创建时间与重要度排序。 |
| [19_trash_timestamps.png](image/19_trash_timestamps.png) | 旧稿显示删除时间与剩余天数。 |
| [20_trash_restore_delete.png](image/20_trash_restore_delete.png) | 恢复与彻底删除入口。 |
| [21_export_formats.png](image/21_export_formats.png) | 图片与纯文本两种格式。 |
| [22_export_save_location.png](image/22_export_save_location.png) | 选择目录与文件名后保存。 |
| [23_export_png_in_downloads.png](image/23_export_png_in_downloads.png) | 模拟器 Downloads 中已保存的 PNG 图片。 |
| [24_export_png_opened.png](image/24_export_png_opened.png) | 在模拟器图片查看器中打开导出 PNG 的实际效果。 |
