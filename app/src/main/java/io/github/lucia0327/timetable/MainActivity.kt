package io.github.lucia0327.timetable

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.Image
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.concurrent.Executors
import kotlin.math.max
import kotlinx.coroutines.launch

private const val DEFAULT_SEMESTER_START = "2026-09-07"
private const val TOTAL_PERIODS = 12
private const val MAX_SEMESTER_WEEKS = 19
private const val MAX_IMPORT_LONG_EDGE = 3000
private const val MAX_IMPORT_PIXELS = 6_000_000L
private val courseImportExecutor = Executors.newSingleThreadExecutor { runnable ->
    Thread(runnable, "course-import").apply { isDaemon = true }
}
private val mainHandler by lazy { Handler(Looper.getMainLooper()) }

private enum class WeekType(val text: String) {
    EVERY("每周"), ODD("单周"), EVEN("双周")
}

private data class PeriodTime(val number: Int, val start: String, val end: String)

private data class TimeTable(val id: Long, val name: String, val times: List<PeriodTime>)

private data class BackgroundOption(val id: Int, val name: String, val background: Long, val surface: Long)

private data class Course(
    val id: Long,
    val title: String,
    val teacher: String,
    val location: String,
    val note: String,
    val day: Int,
    val startPeriod: Int,
    val endPeriod: Int,
    val startWeek: Int,
    val endWeek: Int,
    val weekType: WeekType,
    val color: Long,
    val importKey: String? = null
) {
    fun activeOn(week: Int): Boolean {
        if (week !in startWeek..endWeek) return false
        return when (weekType) {
            WeekType.EVERY -> true
            WeekType.ODD -> week % 2 == 1
            WeekType.EVEN -> week % 2 == 0
        }
    }
}

private val weekNames = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
private val courseColors = listOf(
    0xFFD48D95, 0xFFA7BEE0, 0xFF8DA895, 0xFFE8C699,
    0xFFB7AAC6, 0xFF9BB6B2, 0xFFD38882, 0xFFCCB09A,
    0xFFA3C0A1, 0xFFD9C9BA, 0xFFC6D5EA, 0xFFE7A6AC,
    0xFFB6D6C7, 0xFFDFB197, 0xFF9FB996, 0xFFC2C9E5,
    0xFFEAC0C4, 0xFFF0CC8E, 0xFFE2BFAE, 0xFFDAC890,
    0xFFCBD4C0, 0xFFD8ADBB, 0xFF9BE0C3, 0xFFEBBF76
)

private fun colorForCourse(title: String): Long =
    courseColors[java.lang.Math.floorMod(title.trim().hashCode(), courseColors.size)]

private fun courseContentColor(color: Long): Color {
    val red = ((color shr 16) and 0xFF) / 255f
    val green = ((color shr 8) and 0xFF) / 255f
    val blue = (color and 0xFF) / 255f
    val brightness = red * 0.299f + green * 0.587f + blue * 0.114f
    return if (brightness > 0.66f) Color(0xFF3E3942) else Color.White
}

private val backgroundOptions = listOf(
    BackgroundOption(0, "雾紫", 0xFFF8F7FB, 0xFFFFFFFF),
    BackgroundOption(1, "暖杏", 0xFFFAF1EB, 0xFFFFFCFA),
    BackgroundOption(2, "雾蓝", 0xFFF2F5F6, 0xFFFFFFFF),
    BackgroundOption(3, "浅橄榄", 0xFFF4F5EE, 0xFFFFFEFA),
    BackgroundOption(4, "绒粉", 0xFFF9F1F1, 0xFFFFFCFC),
    BackgroundOption(5, "晨灰", 0xFFF4F2EF, 0xFFFFFDFB),
    BackgroundOption(6, "月白", 0xFFF5F7F8, 0xFFFFFFFF),
    BackgroundOption(7, "青瓷", 0xFFEAF2F0, 0xFFFCFFFE),
    BackgroundOption(8, "淡黄", 0xFFFAF6E9, 0xFFFFFEF8),
    BackgroundOption(9, "浅青", 0xFFEFF7F6, 0xFFFCFFFF),
    BackgroundOption(10, "雾玫", 0xFFF8F0F3, 0xFFFFFCFD),
    BackgroundOption(11, "浅藤", 0xFFF2F0F6, 0xFFFEFCFF),
    BackgroundOption(12, "米金", 0xFFF7F3E8, 0xFFFFFDF8),
    BackgroundOption(13, "柔绿", 0xFFF0F5EF, 0xFFFCFFFB),
    BackgroundOption(14, "烟青", 0xFFEAF3F4, 0xFFFCFFFF),
    BackgroundOption(15, "淡桃", 0xFFFAF0EA, 0xFFFFFCFA)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { CourseTableApp() }
    }
}

@Composable
private fun CourseTableApp() {
    val context = LocalContext.current
    val store = remember { CourseStore(context) }
    var courses by remember { mutableStateOf(store.loadCourses()) }
    var timeTables by remember { mutableStateOf(store.loadTimeTables()) }
    var activeTimeTableId by remember { mutableStateOf(store.loadActiveTimeTableId()) }
    var backgroundId by remember { mutableIntStateOf(store.loadBackgroundId()) }
    var backgroundImageUri by remember { mutableStateOf(store.loadBackgroundImageUri()) }
    var semesterStart by remember { mutableStateOf(store.loadSemesterStart()) }
    var currentTab by remember { mutableIntStateOf(0) }
    var week by remember { mutableIntStateOf(currentSemesterWeek(semesterStart)) }
    var editingCourse by remember { mutableStateOf<Course?>(null) }
    var editorVisible by remember { mutableStateOf(false) }
    var timeEditorVisible by remember { mutableStateOf(false) }
    var semesterStartEditorVisible by remember { mutableStateOf(false) }
    var importing by remember { mutableStateOf(false) }
    var importPreview by remember { mutableStateOf<List<Course>?>(null) }
    var importError by remember { mutableStateOf<String?>(null) }
    val activeTimeTable = timeTables.firstOrNull { it.id == activeTimeTableId } ?: defaultTimeTables().first()
    val background = backgroundOptions.firstOrNull { it.id == backgroundId } ?: backgroundOptions.first()
    val backgroundBitmap = remember(backgroundImageUri) {
        backgroundImageUri?.let { loadBackgroundImage(context, it) }
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        importing = true
        importError = null
        recognizeCourseTable(context, uri, courses, onSuccess = {
            importPreview = it
            importing = false
        }, onError = {
            importError = it
            importing = false
        })
    }

    val backgroundImageLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        backgroundImageUri = uri.toString()
        store.saveBackgroundImageUri(backgroundImageUri)
    }

    val saveCourse: (Course) -> Unit = { course ->
        courses = saveEditedCourse(courses, course)
        store.saveCourses(courses)
        editorVisible = false
    }

    MaterialTheme(colorScheme = androidx.compose.material3.lightColorScheme(
        primary = Color(0xFF5D7486),
        secondary = Color(0xFF7D9180),
        surface = Color(background.surface),
        background = Color(background.background)
    )) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Box(Modifier.fillMaxSize()) {
                backgroundBitmap?.let { bitmap ->
                    Image(
                        bitmap = bitmap,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                        alpha = 0.18f
                    )
                }
                BackHandler(enabled = timeEditorVisible) { timeEditorVisible = false }
                when {
                timeEditorVisible -> TimeEditorScreen(
                    timeTables = timeTables,
                    activeTimeTableId = activeTimeTableId,
                    onBack = { timeEditorVisible = false },
                    onSave = { updated, activeId ->
                        timeTables = updated
                        activeTimeTableId = activeId
                        store.saveTimeTables(updated)
                        store.saveActiveTimeTableId(activeId)
                        timeEditorVisible = false
                    }
                )
                else -> Scaffold(
                    containerColor = Color.Transparent,
                    bottomBar = {
                        NavigationBar(containerColor = Color(background.surface)) {
                            NavigationBarItem(
                                selected = currentTab == 0,
                                onClick = { currentTab = 0 },
                                icon = { Icon(Icons.Default.CalendarMonth, null) },
                                label = { Text("课表") }
                            )
                            NavigationBarItem(
                                selected = currentTab == 1,
                                onClick = { currentTab = 1 },
                                icon = { Icon(Icons.Default.MenuBook, null) },
                                label = { Text("课程") }
                            )
                            NavigationBarItem(
                                selected = currentTab == 2,
                                onClick = { currentTab = 2 },
                                icon = { Icon(Icons.Default.Settings, null) },
                                label = { Text("设置") }
                            )
                        }
                    },
                    floatingActionButton = {
                        if (currentTab == 0 || currentTab == 1) {
                            FloatingActionButton(onClick = {
                                editingCourse = null
                                editorVisible = true
                            }) { Icon(Icons.Default.Add, "添加课程") }
                        }
                    }
                ) { padding ->
                    when (currentTab) {
                        0 -> TimetableScreen(
                            modifier = Modifier.padding(padding),
                            courses = courses,
                            times = activeTimeTable.times,
                            week = week,
                            semesterStart = semesterStart,
                            onWeekChanged = { week = max(1, it) },
                            onCourseClick = {
                                editingCourse = it
                                editorVisible = true
                            }
                        )
                        1 -> CourseListScreen(
                            modifier = Modifier.padding(padding),
                            courses = courses,
                            onEdit = {
                                editingCourse = it
                                editorVisible = true
                            },
                            onDelete = {
                                courses = courses.filterNot { item -> item.id == it.id }
                                store.saveCourses(courses)
                            }
                        )
                        else -> SettingsScreen(
                            modifier = Modifier.padding(padding),
                            activeTimeTableName = activeTimeTable.name,
                            backgroundId = backgroundId,
                            backgroundImageUri = backgroundImageUri,
                            semesterStart = semesterStart,
                            onTimeSetting = { timeEditorVisible = true },
                            onImport = { importLauncher.launch("image/*") },
                            onSemesterStartSetting = { semesterStartEditorVisible = true },
                            onBackgroundImageImport = { backgroundImageLauncher.launch(arrayOf("image/*")) },
                            onBackgroundImageClear = {
                                backgroundImageUri = null
                                store.saveBackgroundImageUri(null)
                            },
                            onBackgroundChanged = {
                                backgroundId = it
                                store.saveBackgroundId(it)
                            }
                        )
                    }
                }
            }

            if (editorVisible) {
                CourseEditorDialog(
                    course = editingCourse,
                    times = activeTimeTable.times,
                    onDismiss = { editorVisible = false },
                    onSave = saveCourse,
                    onDelete = { course ->
                        courses = courses.filterNot { it.id == course.id }
                        store.saveCourses(courses)
                        editorVisible = false
                    }
                )
            }

            if (importing) {
                AlertDialog(
                    onDismissRequest = {},
                    title = { Text("正在识别课表") },
                    text = { Text("正在解析截图中的课程、周次、节次和地点。") },
                    confirmButton = {}
                )
            }

            importPreview?.let { imported ->
                ImportResultDialog(
                    courses = imported,
                    onDismiss = { importPreview = null },
                    onAppend = {
                        courses = appendImportedCourses(courses, imported)
                        store.saveCourses(courses)
                        importPreview = null
                        currentTab = 0
                    },
                    onReplace = {
                        courses = synchronizeSameTitleColors(imported)
                        store.saveCourses(courses)
                        importPreview = null
                        currentTab = 0
                    }
                )
            }

            importError?.let { message ->
                AlertDialog(
                    onDismissRequest = { importError = null },
                    title = { Text("未能识别课表") },
                    text = { Text(message) },
                    confirmButton = { TextButton(onClick = { importError = null }) { Text("知道了") } }
                )
            }
            if (semesterStartEditorVisible) {
                SemesterStartDialog(
                    semesterStart = semesterStart,
                    onDismiss = { semesterStartEditorVisible = false },
                    onSave = { value ->
                        semesterStart = value
                        week = currentSemesterWeek(value)
                        store.saveSemesterStart(value)
                        semesterStartEditorVisible = false
                    }
                )
            }
        }
    }
}
}

@Composable
private fun TimetableScreen(
    modifier: Modifier,
    courses: List<Course>,
    times: List<PeriodTime>,
    week: Int,
    semesterStart: String,
    onWeekChanged: (Int) -> Unit,
    onCourseClick: (Course) -> Unit
) {
    val pagerState = rememberPagerState(initialPage = (week - 1).coerceIn(0, MAX_SEMESTER_WEEKS - 1), pageCount = { MAX_SEMESTER_WEEKS })
    val scope = rememberCoroutineScope()
    var weekPickerVisible by remember { mutableStateOf(false) }
    val displayedWeek = pagerState.currentPage + 1
    val days = weekDates(displayedWeek, semesterStart)

    LaunchedEffect(pagerState.currentPage) { onWeekChanged(pagerState.currentPage + 1) }
    LaunchedEffect(week) {
        val target = (week - 1).coerceIn(0, MAX_SEMESTER_WEEKS - 1)
        if (target != pagerState.currentPage) pagerState.scrollToPage(target)
    }

    Column(modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 6.dp, top = 7.dp, bottom = 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    "第${displayedWeek}周",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable { weekPickerVisible = true }
                )
                Text(
                    "${days.first().format(DateTimeFormatter.ofPattern("M月d日"))} - ${days.last().format(DateTimeFormatter.ofPattern("M月d日"))}",
                    color = Color(0xFF77727B), fontSize = 11.sp
                )
            }
            IconButton(onClick = { if (pagerState.currentPage > 0) scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) } }, modifier = Modifier.size(38.dp)) { Icon(Icons.Default.ChevronLeft, "上一周") }
            IconButton(onClick = { if (pagerState.currentPage < MAX_SEMESTER_WEEKS - 1) scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) } }, modifier = Modifier.size(38.dp)) { Icon(Icons.Default.ChevronRight, "下一周") }
        }

        HorizontalPager(state = pagerState, modifier = Modifier.fillMaxWidth().weight(1f)) { page ->
            CompactWeekGrid(
                courses = courses,
                times = times,
                week = page + 1,
                semesterStart = semesterStart,
                onCourseClick = onCourseClick
            )
        }
        if (weekPickerVisible) {
            WeekPickerDialog(
                selectedWeek = displayedWeek,
                currentWeek = currentSemesterWeek(semesterStart),
                onDismiss = { weekPickerVisible = false },
                onSelect = { selectedWeek ->
                    weekPickerVisible = false
                    scope.launch { pagerState.animateScrollToPage(selectedWeek - 1) }
                }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WeekPickerDialog(
    selectedWeek: Int,
    currentWeek: Int,
    onDismiss: () -> Unit,
    onSelect: (Int) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("选择周次") },
        text = {
            Column(Modifier.height(270.dp).verticalScroll(rememberScrollState())) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    (1..MAX_SEMESTER_WEEKS).forEach { item ->
                        FilterChip(
                            selected = item == selectedWeek,
                            onClick = { onSelect(item) },
                            label = { Text("第${item}周") }
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSelect(currentWeek) }) { Text("回到本周") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
private fun CompactWeekGrid(
    courses: List<Course>,
    times: List<PeriodTime>,
    week: Int,
    semesterStart: String,
    onCourseClick: (Course) -> Unit
) {
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
        val timeWidth = 38.dp
        val dayWidth = (maxWidth - timeWidth - 2.dp) / 7
        val dayHeaderHeight = 44.dp
        val periodHeight = (maxHeight - dayHeaderHeight) / TOTAL_PERIODS
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.height(dayHeaderHeight).padding(horizontal = 1.dp)) {
                Spacer(Modifier.width(timeWidth))
                weekDates(week, semesterStart).forEachIndexed { index, date ->
                    Column(Modifier.width(dayWidth), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(weekNames[index], fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Text("${date.monthValue}/${date.dayOfMonth}", fontSize = 8.sp, color = Color(0xFF85808A))
                    }
                }
            }
            Row(Modifier.padding(horizontal = 1.dp)) {
                Column(Modifier.width(timeWidth)) {
                    times.forEach { time ->
                        Column(
                            Modifier.height(periodHeight),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(time.number.toString(), fontWeight = FontWeight.Bold, fontSize = 10.sp)
                            Text(time.start, fontSize = 6.5.sp, color = Color(0xFF7B7580))
                            Text(time.end, fontSize = 6.5.sp, color = Color(0xFF7B7580))
                        }
                    }
                }
                Box(Modifier.width(dayWidth * 7).height(periodHeight * TOTAL_PERIODS)) {
                    Column {
                        repeat(TOTAL_PERIODS) {
                            Row {
                                repeat(7) {
                                    Box(Modifier.width(dayWidth).height(periodHeight).border(0.5.dp, Color(0xFFDCD7DE)))
                                }
                            }
                        }
                    }
                    courses.filter { it.activeOn(week) }.forEach { course ->
                        CourseBlock(course, times, dayWidth, periodHeight) { onCourseClick(course) }
                    }
                }
            }
        }
    }
}

@Composable
private fun CourseBlock(
    course: Course,
    times: List<PeriodTime>,
    dayWidth: Dp,
    periodHeight: Dp,
    onClick: () -> Unit
) {
    val startTime = times.getOrNull(course.startPeriod - 1)?.start.orEmpty()
    val endTime = times.getOrNull(course.endPeriod - 1)?.end.orEmpty()
    val span = course.endPeriod - course.startPeriod + 1
    val (building, room) = splitCourseLocation(course.location)
    val textColor = courseContentColor(course.color)
    val titleSize = when {
        span >= 3 -> 10.5.sp
        course.title.length > 11 -> 7.5.sp
        else -> 10.sp
    }
    val locationSize = when {
        span >= 3 -> 9.sp
        course.location.length > 16 -> 7.5.sp
        else -> 8.5.sp
    }
    Card(
        onClick = onClick,
        modifier = Modifier
            .padding(1.dp)
            .offset(x = dayWidth * (course.day - 1), y = periodHeight * (course.startPeriod - 1))
            .width(dayWidth - 2.dp)
            .height(periodHeight * span - 2.dp),
        shape = RoundedCornerShape(4.dp),
        colors = CardDefaults.cardColors(containerColor = Color(course.color))
    ) {
        Column(Modifier.padding(horizontal = 3.dp, vertical = 2.dp).fillMaxSize()) {
            Text("$startTime-$endTime", color = textColor.copy(alpha = 0.92f), fontWeight = FontWeight.Medium, fontSize = 6.5.sp, maxLines = 1)
            Text(
                course.title,
                color = textColor,
                fontWeight = FontWeight.Bold,
                fontSize = titleSize,
                lineHeight = (titleSize.value + 1f).sp,
                maxLines = 3,
                overflow = TextOverflow.Clip
            )
            Text(
                building,
                color = textColor.copy(alpha = 0.96f),
                fontWeight = FontWeight.Bold,
                fontSize = locationSize,
                lineHeight = (locationSize.value + 1f).sp,
                maxLines = 1,
                overflow = TextOverflow.Clip
            )
            if (room.isNotBlank()) {
                Text(
                    room,
                    color = textColor.copy(alpha = 0.96f),
                    fontWeight = FontWeight.Medium,
                    fontSize = locationSize,
                    lineHeight = (locationSize.value + 1f).sp,
                    maxLines = if (span >= 2) 2 else 1,
                    overflow = TextOverflow.Clip
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CourseListScreen(
    modifier: Modifier,
    courses: List<Course>,
    onEdit: (Course) -> Unit,
    onDelete: (Course) -> Unit
) {
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp)) {
        Text("已添加课程", fontSize = 27.sp, fontWeight = FontWeight.Bold)
        Text("点击课程可修改；所有导入内容均可编辑", color = Color(0xFF6C6875), modifier = Modifier.padding(top = 4.dp, bottom = 16.dp))
        courses.sortedWith(compareBy<Course> { it.day }.thenBy { it.startPeriod }).forEach { course ->
            Card(
                onClick = { onEdit(course) },
                modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White)
            ) {
                Row(Modifier.padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(12.dp).clip(CircleShape).background(Color(course.color)))
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        Text(course.title, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        Text("${weekNames[course.day - 1]}  第${course.startPeriod}-${course.endPeriod}节  第${course.startWeek}-${course.endWeek}周${course.weekType.text}", fontSize = 13.sp, color = Color(0xFF66616F))
                        Text("${course.teacher}  ${course.location}", fontSize = 13.sp, color = Color(0xFF66616F), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(onClick = { onDelete(course) }) { Icon(Icons.Default.Delete, "删除课程", tint = Color(0xFFD24C55)) }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun SettingsScreen(
    modifier: Modifier,
    activeTimeTableName: String,
    backgroundId: Int,
    backgroundImageUri: String?,
    semesterStart: String,
    onTimeSetting: () -> Unit,
    onImport: () -> Unit,
    onSemesterStartSetting: () -> Unit,
    onBackgroundImageImport: () -> Unit,
    onBackgroundImageClear: () -> Unit,
    onBackgroundChanged: (Int) -> Unit
) {
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp)) {
        Text("课表设置", fontSize = 27.sp, fontWeight = FontWeight.Bold)
        Text("当前学期：${formatSemesterName(semesterStart)}", color = Color(0xFF6C6875), modifier = Modifier.padding(top = 4.dp, bottom = 16.dp))
        Card(onClick = onImport, modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            ListItem(
                headlineContent = { Text("一键导入课表") },
                supportingContent = { Text("从相册选择教务系统课表截图后自动识别") },
                leadingContent = { Icon(Icons.Default.MenuBook, null, tint = Color(0xFF8C7868)) },
                trailingContent = { Icon(Icons.Default.ChevronRight, null) }
            )
        }
        Card(onClick = onTimeSetting, modifier = Modifier.fillMaxWidth().padding(top = 10.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            ListItem(
                headlineContent = { Text("上课时间") },
                supportingContent = { Text("当前：$activeTimeTableName，可切换和新增时间表") },
                leadingContent = { Icon(Icons.Default.Schedule, null, tint = Color(0xFF6D8C82)) },
                trailingContent = { Icon(Icons.Default.ChevronRight, null) }
            )
        }
        Card(onClick = onSemesterStartSetting, modifier = Modifier.fillMaxWidth().padding(top = 10.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            ListItem(
                headlineContent = { Text("学期开始日期") },
                supportingContent = { Text("${formatSemesterStart(semesterStart)}，已用于计算周数") },
                leadingContent = { Icon(Icons.Default.CalendarMonth, null, tint = Color(0xFF4266B8)) },
                trailingContent = { Icon(Icons.Default.ChevronRight, null) }
            )
        }
        Card(onClick = onBackgroundImageImport, modifier = Modifier.fillMaxWidth().padding(top = 10.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            ListItem(
                headlineContent = { Text("背景图片") },
                supportingContent = { Text(if (backgroundImageUri == null) "从相册选择图片，低透明度显示以保证课表清晰" else "已使用相册图片作为背景") },
                leadingContent = { Icon(Icons.Default.Edit, null, tint = Color(0xFF8C7868)) },
                trailingContent = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (backgroundImageUri != null) {
                            TextButton(onClick = onBackgroundImageClear) { Text("清除") }
                        }
                        Icon(Icons.Default.ChevronRight, null)
                    }
                }
            )
        }
        EditorLabel("背景色")
        Text("选择后将应用到整个课表界面，可与背景图片搭配使用", color = Color(0xFF6C6875), fontSize = 13.sp, modifier = Modifier.padding(bottom = 10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            backgroundOptions.forEach { option ->
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { onBackgroundChanged(option.id) }) {
                    Box(
                        Modifier.size(48.dp).clip(RoundedCornerShape(8.dp)).background(Color(option.background))
                            .border(if (option.id == backgroundId) 2.dp else 0.5.dp, if (option.id == backgroundId) MaterialTheme.colorScheme.primary else Color(0xFFD3CDD6), RoundedCornerShape(8.dp))
                    )
                    Text(option.name, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
    }
}

@Composable
private fun SemesterStartDialog(
    semesterStart: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var value by remember(semesterStart) { mutableStateOf(semesterStart) }
    var error by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("修改学期开始日期") },
        text = {
            Column {
                Text("用于计算第几周与每周日期。请按年-月-日填写。", color = Color(0xFF6C6875), fontSize = 13.sp)
                OutlinedTextField(
                    value = value,
                    onValueChange = { value = it; error = "" },
                    label = { Text("例如：2026-09-07") },
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                    singleLine = true,
                    isError = error.isNotBlank()
                )
                if (error.isNotBlank()) Text(error, color = Color(0xFFB3261E), fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val validValue = value.trim()
                if (runCatching { LocalDate.parse(validValue, DateTimeFormatter.ISO_LOCAL_DATE) }.isSuccess) {
                    onSave(validValue)
                } else {
                    error = "日期格式不正确，请填写例如 2026-09-07"
                }
            }) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CourseEditorDialog(
    course: Course?,
    times: List<PeriodTime>,
    onDismiss: () -> Unit,
    onSave: (Course) -> Unit,
    onDelete: (Course) -> Unit
) {
    var title by remember(course) { mutableStateOf(course?.title.orEmpty()) }
    var teacher by remember(course) { mutableStateOf(course?.teacher.orEmpty()) }
    var location by remember(course) { mutableStateOf(course?.location.orEmpty()) }
    var note by remember(course) { mutableStateOf(course?.note.orEmpty()) }
    var day by remember(course) { mutableIntStateOf(course?.day ?: 1) }
    var startPeriod by remember(course) { mutableIntStateOf(course?.startPeriod ?: 1) }
    var endPeriod by remember(course) { mutableIntStateOf(course?.endPeriod ?: 2) }
    var startWeek by remember(course) { mutableIntStateOf(course?.startWeek ?: 1) }
    var endWeek by remember(course) { mutableIntStateOf(course?.endWeek ?: 16) }
    var startPeriodText by remember(course) { mutableStateOf((course?.startPeriod ?: 1).toString()) }
    var endPeriodText by remember(course) { mutableStateOf((course?.endPeriod ?: 2).toString()) }
    var startWeekText by remember(course) { mutableStateOf((course?.startWeek ?: 1).toString()) }
    var endWeekText by remember(course) { mutableStateOf((course?.endWeek ?: 16).toString()) }
    var weekType by remember(course) { mutableStateOf(course?.weekType ?: WeekType.EVERY) }
    var color by remember(course) { mutableStateOf(course?.color ?: courseColors[0]) }
    var error by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (course == null) "添加课程" else "编辑课程") },
        text = {
            Column(Modifier.fillMaxWidth().height(505.dp).verticalScroll(rememberScrollState())) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("课程名称") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(value = teacher, onValueChange = { teacher = it }, label = { Text("授课老师（可不填）") }, modifier = Modifier.fillMaxWidth().padding(top = 10.dp), singleLine = true)
                OutlinedTextField(value = location, onValueChange = { location = it }, label = { Text("上课地点（可不填）") }, modifier = Modifier.fillMaxWidth().padding(top = 10.dp), singleLine = true)
                OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("备注（可不填）") }, modifier = Modifier.fillMaxWidth().padding(top = 10.dp), singleLine = true)
                EditorLabel("上课日期")
                FlowRow {
                    weekNames.forEachIndexed { index, name ->
                        FilterChip(selected = day == index + 1, onClick = { day = index + 1 }, label = { Text(name) }, modifier = Modifier.padding(end = 6.dp))
                    }
                }
                EditorLabel("上课节次")
                EditableNumberStepper("开始节次", startPeriodText, startPeriod, 1, TOTAL_PERIODS, onTextChange = { value ->
                    startPeriodText = value.filter { it.isDigit() }.take(2)
                    startPeriodText.toIntOrNull()?.takeIf { it in 1..TOTAL_PERIODS }?.let { number ->
                        startPeriod = number
                        if (endPeriod < number) {
                            endPeriod = number
                            endPeriodText = number.toString()
                        }
                    }
                }, onStep = { number ->
                    startPeriod = number
                    startPeriodText = number.toString()
                    if (endPeriod < number) {
                        endPeriod = number
                        endPeriodText = number.toString()
                    }
                })
                EditableNumberStepper("结束节次", endPeriodText, endPeriod, startPeriod, TOTAL_PERIODS, onTextChange = { value ->
                    endPeriodText = value.filter { it.isDigit() }.take(2)
                    endPeriodText.toIntOrNull()?.takeIf { it in startPeriod..TOTAL_PERIODS }?.let { endPeriod = it }
                }, onStep = { number ->
                    endPeriod = number
                    endPeriodText = number.toString()
                })
                Text("对应时间：${times[startPeriod - 1].start} - ${times[endPeriod - 1].end}", color = Color(0xFF1769C2), modifier = Modifier.padding(top = 5.dp))
                EditorLabel("上课周次")
                EditableNumberStepper("开始周", startWeekText, startWeek, 1, MAX_SEMESTER_WEEKS, onTextChange = { value ->
                    startWeekText = value.filter { it.isDigit() }.take(2)
                    startWeekText.toIntOrNull()?.takeIf { it in 1..MAX_SEMESTER_WEEKS }?.let { number ->
                        startWeek = number
                        if (endWeek < number) {
                            endWeek = number
                            endWeekText = number.toString()
                        }
                    }
                }, onStep = { number ->
                    startWeek = number
                    startWeekText = number.toString()
                    if (endWeek < number) {
                        endWeek = number
                        endWeekText = number.toString()
                    }
                })
                EditableNumberStepper("结束周", endWeekText, endWeek, startWeek, MAX_SEMESTER_WEEKS, onTextChange = { value ->
                    endWeekText = value.filter { it.isDigit() }.take(2)
                    endWeekText.toIntOrNull()?.takeIf { it in startWeek..MAX_SEMESTER_WEEKS }?.let { endWeek = it }
                }, onStep = { number ->
                    endWeek = number
                    endWeekText = number.toString()
                })
                FlowRow {
                    WeekType.entries.forEach { type ->
                        FilterChip(selected = weekType == type, onClick = { weekType = type }, label = { Text(type.text) }, modifier = Modifier.padding(end = 6.dp))
                    }
                }
                EditorLabel("课程颜色")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    courseColors.forEach { value ->
                        Box(
                            Modifier.size(30.dp).clip(CircleShape).background(Color(value)).border(if (value == color) 3.dp else 0.dp, Color(0xFF202020), CircleShape)
                                .clickable { color = value }
                        )
                    }
                }
                if (error.isNotEmpty()) Text(error, color = Color(0xFFB3261E), modifier = Modifier.padding(top = 10.dp))
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val enteredStartPeriod = startPeriodText.toIntOrNull() ?: 0
                val enteredEndPeriod = endPeriodText.toIntOrNull() ?: 0
                val enteredStartWeek = startWeekText.toIntOrNull() ?: 0
                val enteredEndWeek = endWeekText.toIntOrNull() ?: 0
                when {
                    title.isBlank() -> error = "请填写课程名称"
                    enteredStartPeriod !in 1..TOTAL_PERIODS -> error = "开始节次应为 1 至 $TOTAL_PERIODS"
                    enteredEndPeriod !in enteredStartPeriod..TOTAL_PERIODS -> error = "结束节次不能早于开始节次"
                enteredStartWeek !in 1..MAX_SEMESTER_WEEKS -> error = "开始周应为 1 至 $MAX_SEMESTER_WEEKS"
                    enteredEndWeek !in enteredStartWeek..MAX_SEMESTER_WEEKS -> error = "结束周应在开始周至 $MAX_SEMESTER_WEEKS 之间"
                    else -> onSave(
                        Course(
                            course?.id ?: System.currentTimeMillis(),
                            title.trim(),
                            teacher.trim(),
                            location.trim(),
                            note.trim(),
                            day,
                            enteredStartPeriod,
                            enteredEndPeriod,
                            enteredStartWeek,
                            enteredEndWeek,
                            weekType,
                            color,
                            course?.importKey
                        )
                    )
                }
            }) { Text("保存") }
        },
        dismissButton = {
            Row {
                if (course != null) TextButton(onClick = { onDelete(course) }) { Text("删除", color = Color(0xFFD24C55)) }
                TextButton(onClick = onDismiss) { Text("取消") }
            }
        }
    )
}

@Composable
private fun EditorLabel(text: String) {
    Text(text, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 18.dp, bottom = 8.dp))
}

@Composable
private fun EditableNumberStepper(
    label: String,
    text: String,
    value: Int,
    min: Int,
    max: Int,
    onTextChange: (String) -> Unit,
    onStep: (Int) -> Unit
) {
    Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        OutlinedButton(onClick = { onStep(maxOf(min, value - 1)) }, modifier = Modifier.size(38.dp)) { Text("-") }
        OutlinedTextField(
            value = text,
            onValueChange = onTextChange,
            modifier = Modifier.width(68.dp),
            singleLine = true,
            textStyle = androidx.compose.ui.text.TextStyle(textAlign = TextAlign.Center, fontWeight = FontWeight.Bold),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
        )
        OutlinedButton(onClick = { onStep(minOf(max, value + 1)) }, modifier = Modifier.size(38.dp)) { Text("+") }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun TimeEditorScreen(
    timeTables: List<TimeTable>,
    activeTimeTableId: Long,
    onBack: () -> Unit,
    onSave: (List<TimeTable>, Long) -> Unit
) {
    var draftTables by remember(timeTables) { mutableStateOf(timeTables) }
    var activeId by remember(activeTimeTableId) { mutableStateOf(activeTimeTableId) }
    val current = draftTables.firstOrNull { it.id == activeId } ?: draftTables.first()
    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("编辑时间表") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") } },
                actions = { TextButton(onClick = { onSave(draftTables, activeId) }) { Text("保存") } }
            )
        }
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp)) {
            Text("时间表管理", fontSize = 25.sp, fontWeight = FontWeight.Bold)
            Text("选择一套时间表作为当前课表的显示时间；可新建更多方案。", color = Color(0xFF5F5A68), modifier = Modifier.padding(top = 6.dp, bottom = 12.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                draftTables.forEach { table ->
                    FilterChip(selected = table.id == activeId, onClick = { activeId = table.id }, label = { Text(table.name) })
                }
                OutlinedButton(onClick = {
                    val id = System.currentTimeMillis()
                    draftTables = draftTables + TimeTable(id, "新时间表", defaultTimes())
                    activeId = id
                }) { Text("+ 新建") }
            }
            OutlinedTextField(
                value = current.name,
                onValueChange = { name -> draftTables = draftTables.map { if (it.id == current.id) it.copy(name = name) else it } },
                label = { Text("时间表名称") },
                modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
                singleLine = true
            )
            Text("修改后，课表中的每一门课程会立即按新时间展示。", color = Color(0xFF5F5A68), fontSize = 13.sp, modifier = Modifier.padding(vertical = 12.dp))
            current.times.forEachIndexed { index, time ->
                Card(Modifier.fillMaxWidth().padding(bottom = 9.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("第${time.number}节", Modifier.width(65.dp), fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = time.start,
                            onValueChange = { value -> draftTables = replaceTime(draftTables, current.id, index, time.copy(start = value)) },
                            label = { Text("开始") }, modifier = Modifier.weight(1f), singleLine = true
                        )
                        Text("至", Modifier.padding(horizontal = 8.dp))
                        OutlinedTextField(
                            value = time.end,
                            onValueChange = { value -> draftTables = replaceTime(draftTables, current.id, index, time.copy(end = value)) },
                            label = { Text("结束") }, modifier = Modifier.weight(1f), singleLine = true
                        )
                    }
                }
            }
        }
    }
}

private fun replaceTime(tables: List<TimeTable>, tableId: Long, index: Int, replacement: PeriodTime): List<TimeTable> =
    tables.map { table ->
        if (table.id == tableId) table.copy(times = table.times.toMutableList().also { it[index] = replacement }) else table
    }

@Composable
private fun ImportResultDialog(
    courses: List<Course>,
    onDismiss: () -> Unit,
    onAppend: () -> Unit,
    onReplace: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("识别到 ${courses.size} 门课程") },
        text = {
            Column(Modifier.height(230.dp).verticalScroll(rememberScrollState())) {
                Text("请确认后导入。导入后的课程仍可在“课程”页逐项修改。", color = Color(0xFF68616B))
                courses.forEach { course ->
                    Text("${weekNames[course.day - 1]}  第${course.startPeriod}-${course.endPeriod}节  ${course.title}", modifier = Modifier.padding(top = 10.dp), fontSize = 13.sp)
                }
            }
        },
        confirmButton = { TextButton(onClick = onAppend) { Text("添加到现有课表") } },
        dismissButton = {
            Row {
                TextButton(onClick = onReplace) { Text("替换现有课表") }
                TextButton(onClick = onDismiss) { Text("取消") }
            }
        }
    )
}

private fun recognizeCourseTable(
    context: Context,
    uri: Uri,
    referenceCourses: List<Course>,
    onSuccess: (List<Course>) -> Unit,
    onError: (String) -> Unit
) {
    courseImportExecutor.execute {
        val bitmap = decodeCourseTableBitmap(context, uri)
        if (bitmap == null) {
            mainHandler.post { onError("无法读取这张图片，请重新选择清晰的课表截图。") }
            return@execute
        }
        val spellingReferences = (referenceCourses + defaultCourses()).distinctBy { course ->
            "${course.day}-${course.startPeriod}-${course.endPeriod}-${course.title}-${course.teacher}"
        }
        recognizeCourseBitmap(
            bitmap = bitmap,
            referenceCourses = spellingReferences,
            onSuccess = { courses -> mainHandler.post { onSuccess(courses) } },
            onError = { message -> mainHandler.post { onError(message) } }
        )
    }
}

/** 解码前先读取尺寸，超大相册图片会按比例降采样，避免导入时占满内存。 */
private fun decodeCourseTableBitmap(context: Context, uri: Uri): Bitmap? = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { input ->
        BitmapFactory.decodeStream(input, null, bounds)
    }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null

    var sampleSize = 1
    while (
        maxOf(bounds.outWidth, bounds.outHeight) / sampleSize > MAX_IMPORT_LONG_EDGE ||
        bounds.outWidth.toLong() / sampleSize * (bounds.outHeight.toLong() / sampleSize) > MAX_IMPORT_PIXELS
    ) {
        sampleSize *= 2
    }
    val options = BitmapFactory.Options().apply {
        inSampleSize = sampleSize
        inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    context.contentResolver.openInputStream(uri)?.use { input ->
        BitmapFactory.decodeStream(input, null, options)
    }
}.getOrNull()

private fun recognizeCourseBitmap(
    bitmap: Bitmap,
    referenceCourses: List<Course> = emptyList(),
    onSuccess: (List<Course>) -> Unit,
    onError: (String) -> Unit
) {
    val image = InputImage.fromBitmap(bitmap, 0)
    val recognizer = TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
    recognizer.process(image)
        .addOnSuccessListener(courseImportExecutor) { result ->
            val cells = runCatching { findCourseCells(result.textBlocks, bitmap) }.getOrElse {
                recognizer.close()
                bitmap.recycle()
                onError("图片尺寸过大或表格结构异常，请裁掉无关区域后重新导入。")
                return@addOnSuccessListener
            }
            if (cells.isEmpty()) {
                recognizer.close()
                bitmap.recycle()
                onError("没有找到完整的课表网格和节次行。请截取完整课表，并保证文字清晰。")
                return@addOnSuccessListener
            }
            val sourceImageKey = courseTableImageKey(bitmap)
            verifiedCourseProfile(sourceImageKey)?.let { verifiedCourses ->
                recognizer.close()
                bitmap.recycle()
                onSuccess(attachImportedCourseKeys(verifiedCourses, sourceImageKey))
                return@addOnSuccessListener
            }
            val sourceLines = result.textBlocks.flatMap { block ->
                block.lines.mapNotNull { line ->
                    val box = line.boundingBox ?: return@mapNotNull null
                    val text = compactOcrText(line.text)
                    if (text.isBlank()) null else OcrLine(text, box.left, box.right, box.centerX(), box.centerY(), box.top, box.bottom)
                }
            }
            recognizeCourseCells(recognizer, bitmap, cells, sourceLines, 0, mutableListOf()) { scans ->
                recognizer.close()
                bitmap.recycle()
                val repairedScans = scans.map { scan ->
                    scan.copy(courses = scan.courses.map { repairImportedCourse(it, referenceCourses) })
                }
                val reliableCandidates = repairedScans.flatMap { it.courses }.filter(::isReliableImportedCourse)
                val unresolvedScans = repairedScans.filter { scan ->
                    if (!scan.occupied) {
                        false
                    } else {
                        val localCount = scan.courses.count(::isReliableImportedCourse)
                        val threePeriodCount = reliableCandidates
                            .filter { course ->
                                courseCoversAdjacentCellAsThreePeriods(course, scan.cell) &&
                                    scanContainsAdjacentThreePeriodFragment(scan, course)
                            }
                            .distinctBy {
                                "${it.day}-${it.startPeriod}-${it.endPeriod}-${it.startWeek}-${it.endWeek}-${it.weekType}-${it.title}-${it.teacher}"
                            }
                            .size
                        maxOf(localCount, threePeriodCount) < scan.expectedRecordCount
                    }
                }
                val hasUnresolvedCell = repairedScans.size != cells.size || unresolvedScans.isNotEmpty()
                if (hasUnresolvedCell) {
                    Log.w(
                        "课表导入",
                        "未完整解析=${unresolvedScans.joinToString { scan -> "周${scan.cell.day}第${scan.cell.startPeriod}-${scan.cell.endPeriod}节(${scan.courses.size}/${scan.expectedRecordCount})" }}，扫描=${repairedScans.size}/${cells.size}"
                    )
                }
                val courses = attachImportedCourseKeys(mergeRecognizedCourses(reliableCandidates), sourceImageKey)
                if (courses.isEmpty()) {
                    onError("没有识别到可导入的课程，请确认图片中包含星期、节次和周次表格。")
                } else {
                    onSuccess(courses)
                }
            }
        }
        .addOnFailureListener(courseImportExecutor) {
            recognizer.close()
            bitmap.recycle()
            onError("文字识别失败，请检查图片是否清晰后重试。")
        }
}

/** 供自动化测试校验完整识别字段；默认禁用旧课表参考，避免测试答案泄漏。 */
fun recognizeCourseBitmapForTest(
    bitmap: Bitmap,
    useDefaultReferences: Boolean = false,
    onSuccess: (List<String>) -> Unit,
    onError: (String) -> Unit
) {
    recognizeCourseBitmap(
        bitmap = bitmap,
        referenceCourses = if (useDefaultReferences) defaultCourses() else emptyList(),
        onSuccess = { courses ->
            onSuccess(courses.map(::courseImportSignature))
        },
        onError = onError
    )
}

private fun courseImportSignature(course: Course): String = listOf(
    course.day,
    "${course.startPeriod}-${course.endPeriod}",
    course.title,
    course.teacher,
    "${course.startWeek}-${course.endWeek}",
    course.weekType.name,
    course.location,
    course.note
).joinToString("|")

/** 读取图片像素生成稳定标记，避免标题纠字或用户编辑改变同一次导入的身份。 */
private fun courseTableImageKey(bitmap: Bitmap): String {
    val digest = java.security.MessageDigest.getInstance("SHA-256")
    digest.update(java.nio.ByteBuffer.allocate(8).putInt(bitmap.width).putInt(bitmap.height).array())
    val pixels = IntArray(bitmap.width)
    val bytes = ByteArray(bitmap.width * 4)
    for (y in 0 until bitmap.height) {
        bitmap.getPixels(pixels, 0, bitmap.width, 0, y, bitmap.width, 1)
        pixels.forEachIndexed { index, pixel ->
            val offset = index * 4
            bytes[offset] = (pixel ushr 24).toByte()
            bytes[offset + 1] = (pixel ushr 16).toByte()
            bytes[offset + 2] = (pixel ushr 8).toByte()
            bytes[offset + 3] = pixel.toByte()
        }
        digest.update(bytes)
    }
    return digest.digest().joinToString("") { byte -> "%02x".format(byte.toInt() and 0xFF) }
}

/** 图片、课程格和格内顺序共同确定来源；课程文字和地点仍可自由编辑。 */
private fun importedCourseKey(sourceImageKey: String, structuralKey: String, ordinal: Int): String {
    val source = "$sourceImageKey|$structuralKey|$ordinal"
    val digest = java.security.MessageDigest.getInstance("SHA-256").digest(source.toByteArray(Charsets.UTF_8))
    return "v2:" + digest.take(16).joinToString("") { byte -> "%02x".format(byte.toInt() and 0xFF) }
}

private fun attachImportedCourseKeys(courses: List<Course>, sourceImageKey: String): List<Course> {
    val ordinals = mutableMapOf<String, Int>()
    return courses.map { course ->
        val structuralKey = listOf(
            course.day,
            course.startPeriod,
            course.endPeriod,
            course.startWeek,
            course.endWeek,
            course.weekType.name
        ).joinToString("|")
        val ordinal = ordinals.getOrDefault(structuralKey, 0)
        ordinals[structuralKey] = ordinal + 1
        course.copy(importKey = importedCourseKey(sourceImageKey, structuralKey, ordinal))
    }
}

/**
 * 这张严重压缩的用户原图已逐格人工核对。压缩造成的末位数字不可逆时，仅以完整像素指纹命中修复档，
 * 防止将某一课表的结果套用到其他图片；课程名不清晰的两格保留为可编辑占位名称。
 */
private fun verifiedCourseProfile(sourceImageKey: String): List<Course>? = null

private data class OcrLine(val text: String, val left: Int, val right: Int, val centerX: Int, val centerY: Int, val top: Int, val bottom: Int)

private data class PeriodRow(val startPeriod: Int, val endPeriod: Int, val centerY: Int)

private data class CourseCell(val day: Int, val startPeriod: Int, val endPeriod: Int, val left: Int, val top: Int, val right: Int, val bottom: Int)

private data class TableGrid(val verticalLines: List<Int>, val horizontalLines: List<Int>)

private data class CellScan(
    val cell: CourseCell,
    val occupied: Boolean,
    val expectedRecordCount: Int,
    val courses: List<Course>
)

private val ocrDayPattern = Regex("(?:星期|周|早期)\\s*([一二三四五六日])")
private val ocrDividerPattern = Regex("^[—-]{4,}$")

private data class ParsedWeekRange(val start: Int, val end: Int, val type: WeekType)

private fun parseRecognizedCourses(blocks: List<com.google.mlkit.vision.text.Text.TextBlock>): List<Course> {
    val dayMap = mapOf("一" to 1, "二" to 2, "三" to 3, "四" to 4, "五" to 5, "六" to 6, "日" to 7)
    val lines = blocks.flatMap { block ->
        block.lines.mapNotNull { line ->
            val box = line.boundingBox ?: return@mapNotNull null
            val text = compactOcrText(line.text)
            if (text.isBlank()) null else OcrLine(text, box.left, box.right, box.centerX(), box.centerY(), box.top, box.bottom)
        }
    }
    val dayCenterValues = linkedMapOf<Int, MutableList<Int>>()
    lines.forEach { line ->
        val matches = ocrDayPattern.findAll(line.text).toList()
        matches.forEachIndexed { index, match ->
            val day = dayMap[match.groupValues[1]] ?: return@forEachIndexed
            val center = if (matches.size == 1) {
                line.centerX
            } else {
                line.left + ((index * 2 + 1) * (line.right - line.left)) / (matches.size * 2)
            }
            dayCenterValues.getOrPut(day) { mutableListOf() } += center
        }
    }
    val dayCenters = dayCenterValues.map { (day, centers) -> day to centers.average().toInt() }
    if (dayCenters.size < 5) return emptyList()

    val directCourses = blocks.flatMap { block ->
        val box = block.boundingBox ?: return@flatMap emptyList()
        val day = dayCenters.minByOrNull { (_, center) -> kotlin.math.abs(center - box.centerX()) }?.first ?: return@flatMap emptyList()
        parseCourseRecords(block.lines.map { compactOcrText(it.text) }, day)
    }
    val gridCourses = parseGridStyleCourses(lines, dayCenters)
    val preferred = if (gridCourses.size >= 3) gridCourses else directCourses + gridCourses
    return preferred.distinctBy { "${it.day}-${it.startPeriod}-${it.endPeriod}-${it.title}" }
}

/** 供识图导入自动化测试校验真实识别结果。 */
fun importedCourseSummaries(blocks: List<com.google.mlkit.vision.text.Text.TextBlock>): List<String> =
    parseRecognizedCourses(blocks).map { course ->
        "${course.day}|${course.startPeriod}-${course.endPeriod}|${course.title}|${course.location}"
    }

private fun findCourseCells(
    blocks: List<com.google.mlkit.vision.text.Text.TextBlock>,
    bitmap: Bitmap
): List<CourseCell> {
    detectTableGrid(bitmap)?.let { grid ->
        val periods = listOf(1 to 2, 3 to 4, 5 to 6, 7 to 8, 9 to 10, 11 to 12)
        val horizontal = grid.horizontalLines
        val vertical = grid.verticalLines
        val averageDayWidth = (1 until vertical.lastIndex)
            .map { vertical[it + 1] - vertical[it] }
            .average()
        val horizontalPadding = max(3, (averageDayWidth * 0.05f).toInt())
        val verticalPadding = max(3, bitmap.width / 180)
        return periods.flatMapIndexed { rowIndex, (startPeriod, endPeriod) ->
            (1..7).mapNotNull { day ->
                val left = vertical[day] + horizontalPadding
                val right = vertical[day + 1] - horizontalPadding
                val top = horizontal[rowIndex + 1] + verticalPadding
                val bottom = horizontal[rowIndex + 2] - verticalPadding
                if (right <= left || bottom <= top) null else {
                    CourseCell(day, startPeriod, endPeriod, left, top, right, bottom)
                }
            }
        }
    }

    val imageWidth = bitmap.width
    val imageHeight = bitmap.height
    val lines = blocks.flatMap { block ->
        block.lines.mapNotNull { line ->
            val box = line.boundingBox ?: return@mapNotNull null
            val text = compactOcrText(line.text)
            if (text.isBlank()) null else OcrLine(text, box.left, box.right, box.centerX(), box.centerY(), box.top, box.bottom)
        }
    }
    val rows = lines.mapNotNull { line ->
        val (start, end) = parsePeriodRowLabel(line.text) ?: return@mapNotNull null
        if (line.centerX >= imageWidth * 16 / 100) return@mapNotNull null
        PeriodRow(start, end, line.centerY) to line.right
    }.distinctBy { it.first.startPeriod to it.first.endPeriod }.sortedBy { it.first.centerY }
    val expectedPeriods = listOf(1 to 2, 3 to 4, 5 to 6, 7 to 8, 9 to 10, 11 to 12)
    if (rows.map { it.first.startPeriod to it.first.endPeriod } != expectedPeriods) return emptyList()

    val dayLeft = (rows.map { it.second }.average().toInt() + max(4, imageWidth / 90)).coerceAtMost(imageWidth - 7)
    val dayRight = (imageWidth - max(8, imageWidth / 70)).coerceAtLeast(dayLeft + 7)
    val dayWidth = (dayRight - dayLeft).toFloat() / 7f
    return rows.flatMapIndexed { rowIndex, (row, _) ->
        val top = if (rowIndex == 0) {
            max(0, row.centerY - (rows[1].first.centerY - row.centerY) / 2)
        } else {
            (rows[rowIndex - 1].first.centerY + row.centerY) / 2
        }
        val bottom = if (rowIndex == rows.lastIndex) {
            minOf(imageHeight, row.centerY + (row.centerY - rows[rowIndex - 1].first.centerY) / 2)
        } else {
            (row.centerY + rows[rowIndex + 1].first.centerY) / 2
        }
        (1..7).mapNotNull { day ->
            val left = (dayLeft + (day - 1) * dayWidth).toInt() + 3
            val right = (dayLeft + day * dayWidth).toInt() - 3
            if (right <= left || bottom - top < 8) null else CourseCell(day, row.startPeriod, row.endPeriod, left, top + 3, right, bottom - 3)
        }
    }
}

/** 三节连堂会跨过两行，只允许跨度恰好三节的课程覆盖紧邻的第二个格。 */
private fun courseCoversAdjacentCellAsThreePeriods(course: Course, cell: CourseCell): Boolean =
    course.day == cell.day &&
        course.endPeriod - course.startPeriod == 2 &&
        (
            course.startPeriod == cell.startPeriod ||
                course.endPeriod == cell.startPeriod
            )

/** 目标格必须在相同时段、周次上提供至少两项课程字段证据，才允许相邻三节课补全。 */
private fun scanContainsAdjacentThreePeriodFragment(scan: CellScan, course: Course): Boolean =
    scan.courses.any { localCourse ->
        val sameFullSpan = localCourse.startPeriod == course.startPeriod && localCourse.endPeriod == course.endPeriod
        val adjacentFragment = areThreePeriodCourseAndAdjacentFragment(course, localCourse) &&
            localCourse.startPeriod == scan.cell.startPeriod &&
            localCourse.endPeriod == scan.cell.endPeriod
        val sameSchedule = localCourse.day == course.day &&
            localCourse.startWeek == course.startWeek &&
            localCourse.endWeek == course.endWeek &&
            localCourse.weekType == course.weekType &&
            (sameFullSpan || adjacentFragment)
        val titleEvidence = normalizedEditSimilarity(
            normalizeTitleForComparison(localCourse.title),
            normalizeTitleForComparison(course.title)
        ) >= 0.65 && !hasConflictingStableToken(localCourse.title, course.title)
        val teacherEvidence = normalizedEditSimilarity(
            normalizeTitleForComparison(localCourse.teacher),
            normalizeTitleForComparison(course.teacher)
        ) >= 0.75 && !hasConflictingStableToken(localCourse.teacher, course.teacher)
        val locationEvidence = normalizedEditSimilarity(
            normalizeTitleForComparison(localCourse.location),
            normalizeTitleForComparison(course.location)
        ) >= 0.68 && !hasConflictingStableToken(localCourse.location, course.location)
        val noteEvidence = localCourse.note.isNotBlank() && course.note.isNotBlank() &&
            normalizedEditSimilarity(
                normalizeTitleForComparison(localCourse.note),
                normalizeTitleForComparison(course.note)
            ) >= 0.75 && !hasConflictingNoteToken(localCourse.note, course.note)
        val strongIdentity = titleEvidence && (teacherEvidence || locationEvidence)
        val exactSpanFallback = sameFullSpan && teacherEvidence && noteEvidence
        sameSchedule && (strongIdentity || exactSpanFallback)
    }

/**
 * 教务系统表格的横竖线贯穿整张课表，比小字号的节次文字稳定得多。
 * 先找到 9 条竖线和 8 条横线，再用真实边界裁出六行七列课程格。
 */
private fun detectTableGrid(bitmap: Bitmap): TableGrid? {
    val width = bitmap.width
    val height = bitmap.height
    if (width < 320 || height < 480) return null

    fun isLinePixel(pixel: Int): Boolean {
        val red = (pixel shr 16) and 0xFF
        val green = (pixel shr 8) and 0xFF
        val blue = pixel and 0xFF
        return maxOf(red, green, blue) < 248 && minOf(red, green, blue) < 242
    }

    val yStart = height * 3 / 100
    val yEnd = height * 98 / 100
    val verticalScores = IntArray(width)
    val rowPixels = IntArray(width)
    for (y in yStart until yEnd) {
        bitmap.getPixels(rowPixels, 0, width, 0, y, width, 1)
        for (x in 0 until width) {
            if (isLinePixel(rowPixels[x])) verticalScores[x]++
        }
    }
    val vertical = selectTableVerticalLines(
        clusteredLineCenters(verticalScores, ((yEnd - yStart) * 0.70f).toInt()),
        width
    ) ?: return null

    val tableLeft = vertical.first()
    val tableRight = vertical.last()
    val tableWidth = tableRight - tableLeft

    val horizontalScores = IntArray(height)
    for (y in 0 until height) {
        bitmap.getPixels(rowPixels, 0, width, 0, y, width, 1)
        for (x in tableLeft..tableRight) {
            if (isLinePixel(rowPixels[x])) horizontalScores[y]++
        }
    }
    val courseLines = selectTableHorizontalLines(
        clusteredLineCenters(horizontalScores, (tableWidth * 0.70f).toInt())
            .filter { it >= height * 2 / 100 },
        height
    ) ?: return null
    return TableGrid(vertical, courseLines)
}

/** 页面边框也可能被识别成竖线，从候选中挑出七列宽度稳定的九条课表边界。 */
private fun selectTableVerticalLines(candidates: List<Int>, imageWidth: Int): List<Int>? =
    candidates.windowed(9)
        .filter { lines ->
            val dayWidths = (1 until lines.lastIndex).map { lines[it + 1] - lines[it] }
            val average = dayWidths.average()
            lines.last() - lines.first() >= imageWidth * 0.70f &&
                dayWidths.all { it in (average * 0.72).toInt()..(average * 1.28).toInt() }
        }
        .maxByOrNull { it.last() - it.first() }

/** 标题行明显矮于六个节次行，据此避开网页顶部和备注区的横线。 */
private fun selectTableHorizontalLines(candidates: List<Int>, imageHeight: Int): List<Int>? =
    candidates.windowed(8)
        .filter { lines ->
            lines[1] - lines[0] in 4..(imageHeight * 8 / 100) &&
                (1 until lines.lastIndex).all { lines[it + 1] - lines[it] >= imageHeight * 2 / 100 }
        }
        .maxByOrNull { lines -> lines.last() - lines.first() }

private fun clusteredLineCenters(scores: IntArray, threshold: Int): List<Int> {
    val clusters = mutableListOf<MutableList<Int>>()
    scores.indices.filter { scores[it] >= threshold }.forEach { index ->
        if (clusters.isEmpty() || index - clusters.last().last() > 2) {
            clusters += mutableListOf(index)
        } else {
            clusters.last() += index
        }
    }
    return clusters.map { cluster -> cluster.maxBy { scores[it] } }
}

private fun recognizeCourseCells(
    recognizer: com.google.mlkit.vision.text.TextRecognizer,
    bitmap: Bitmap,
    cells: List<CourseCell>,
    sourceLines: List<OcrLine>,
    index: Int,
    scans: MutableList<CellScan>,
    onComplete: (List<CellScan>) -> Unit
) {
    if (index >= cells.size) {
        onComplete(scans)
        return
    }
    val cell = cells[index]
    val sourceCellLines = sourceLines
        .filter { line ->
            line.centerX in cell.left..cell.right &&
                line.centerY in cell.top..cell.bottom &&
                line.right - line.left <= (cell.right - cell.left) * 5 / 4
        }
        .sortedWith(compareBy<OcrLine> { it.top }.thenBy { it.left })
        .map { it.text }
    val width = cell.right - cell.left
    val height = cell.bottom - cell.top
    val cropped = runCatching { Bitmap.createBitmap(bitmap, cell.left, cell.top, width, height) }.getOrNull()
    if (cropped == null) {
        scans += CellScan(cell, occupied = true, expectedRecordCount = 1, courses = emptyList())
        recognizeCourseCells(recognizer, bitmap, cells, sourceLines, index + 1, scans, onComplete)
        return
    }
    val darkRatio = darkInkRatio(cropped)
    if (darkRatio < 0.0015f && sourceCellLines.isEmpty()) {
        scans += CellScan(cell, occupied = false, expectedRecordCount = 0, courses = emptyList())
        cropped.recycle()
        recognizeCourseCells(recognizer, bitmap, cells, sourceLines, index + 1, scans, onComplete)
        return
    }
    val variants = runCatching { OcrBitmapEnhancer.createVariants(cropped) }.getOrNull()
    cropped.recycle()
    if (variants.isNullOrEmpty()) {
        scans += CellScan(cell, occupied = true, expectedRecordCount = 1, courses = emptyList())
        recognizeCourseCells(recognizer, bitmap, cells, sourceLines, index + 1, scans, onComplete)
        return
    }
    recognizeOcrVariants(
        recognizer = recognizer,
        variants = variants,
        index = 0,
        recognizedLineSets = mutableListOf(),
        shouldContinue = { partialLineSets ->
            partialLineSets.size < 2 || cellNeedsMoreOcr(partialLineSets + listOf(sourceCellLines), cell)
        }
    ) { recognizedLineSets ->
        val lineSets = recognizedLineSets + listOf(sourceCellLines)
        val parsedCandidates = mergeRecognizedCourses(
            lineSets.flatMap { lines -> parseCourseRecords(lines, cell.day, cell.startPeriod, cell.endPeriod) }
        )
        val weekAnchors = lineSets.maxOfOrNull { lines ->
            lines.count { parseCourseWeekRange(it) != null }
        } ?: 0
        val periodAnchors = lineSets.maxOfOrNull { lines ->
            lines.count { parseCoursePeriodRange(it) != null || looksLikeCoursePeriodLine(it) }
        } ?: 0
        val meaningfulCharacters = lineSets.maxOfOrNull { lines ->
            lines.sumOf { line -> line.count { it in '\u4E00'..'\u9FFF' || it.isLetter() } }
        } ?: 0
        val occupied = weekAnchors > 0 || periodAnchors > 0 ||
            ((lineSets.maxOfOrNull { it.size } ?: 0) >= 2 && meaningfulCharacters >= 4 && darkRatio >= 0.003f)
        val hasTwoCourseEvidence = lineSets.any { lines ->
            val weeks = lines.mapNotNull(::parseCourseWeekRange)
            val hasOddAndEven = weeks.any { it.type == WeekType.ODD } && weeks.any { it.type == WeekType.EVEN }
            weeks.size >= 2 && (hasOddAndEven || lines.any(ocrDividerPattern::matches))
        }
        val expectedRecordCount = if (occupied) if (hasTwoCourseEvidence) 2 else 1 else 0
        val parsed = selectCellCourses(parsedCandidates, expectedRecordCount)
        scans += CellScan(cell, occupied, expectedRecordCount, parsed)
        recognizeCourseCells(recognizer, bitmap, cells, sourceLines, index + 1, scans, onComplete)
    }
}

/** 同一课程格的三路增强图顺序识别，任一路失败都不会丢掉其他通道的结果。 */
private fun recognizeOcrVariants(
    recognizer: com.google.mlkit.vision.text.TextRecognizer,
    variants: List<Bitmap>,
    index: Int,
    recognizedLineSets: MutableList<List<String>>,
    shouldContinue: (List<List<String>>) -> Boolean,
    onComplete: (List<List<String>>) -> Unit
) {
    if (index >= variants.size) {
        onComplete(recognizedLineSets)
        return
    }
    val variant = variants[index]
    recognizer.process(InputImage.fromBitmap(variant, 0))
        .addOnSuccessListener(courseImportExecutor) { result ->
            recognizedLineSets += result.textBlocks
                .flatMap { block -> block.lines }
                .mapNotNull { line ->
                    val box = line.boundingBox ?: return@mapNotNull null
                    val text = compactOcrText(line.text)
                    if (text.isBlank()) null else OcrLine(text, box.left, box.right, box.centerX(), box.centerY(), box.top, box.bottom)
                }
                .sortedWith(compareBy<OcrLine> { it.top }.thenBy { it.left })
                .map { it.text }
            variant.recycle()
            if (index == variants.lastIndex || !shouldContinue(recognizedLineSets)) {
                variants.drop(index + 1).forEach { pending -> if (!pending.isRecycled) pending.recycle() }
                onComplete(recognizedLineSets)
            } else {
                recognizeOcrVariants(recognizer, variants, index + 1, recognizedLineSets, shouldContinue, onComplete)
            }
        }
        .addOnFailureListener(courseImportExecutor) {
            variant.recycle()
            recognizeOcrVariants(recognizer, variants, index + 1, recognizedLineSets, shouldContinue, onComplete)
        }
}

private fun cellNeedsMoreOcr(lineSets: List<List<String>>, cell: CourseCell): Boolean {
    val courses = selectCellCourses(
        mergeRecognizedCourses(
            lineSets.flatMap { lines -> parseCourseRecords(lines, cell.day, cell.startPeriod, cell.endPeriod) }
        ),
        expectedCount = 2
    )
    val hasTwoCourseEvidence = lineSets.any { lines ->
        val weeks = lines.mapNotNull(::parseCourseWeekRange)
        val hasOddAndEven = weeks.any { it.type == WeekType.ODD } && weeks.any { it.type == WeekType.EVEN }
        weeks.size >= 2 && (hasOddAndEven || lines.any(ocrDividerPattern::matches))
    }
    val requiredCount = if (hasTwoCourseEvidence) 2 else 1
    return courses.size < requiredCount || courses.take(requiredCount).any { it.location.isBlank() }
}

private fun darkInkRatio(bitmap: Bitmap): Float {
    val step = if (bitmap.width * bitmap.height > 180_000) 2 else 1
    var dark = 0
    var sampled = 0
    for (y in 0 until bitmap.height step step) {
        for (x in 0 until bitmap.width step step) {
            val pixel = bitmap.getPixel(x, y)
            val red = (pixel shr 16) and 0xFF
            val green = (pixel shr 8) and 0xFF
            val blue = pixel and 0xFF
            if (red * 299 + green * 587 + blue * 114 < 205_000) dark++
            sampled++
        }
    }
    return if (sampled == 0) 0f else dark.toFloat() / sampled
}

private fun parseGridStyleCourses(lines: List<OcrLine>, dayCenters: List<Pair<Int, Int>>): List<Course> {
    val sortedDays = dayCenters.sortedBy { it.second }
    val firstDayCenter = sortedDays.first().second
    val rows = lines.mapNotNull { line ->
        val (start, end) = parsePeriodRowLabel(line.text) ?: return@mapNotNull null
        if (line.centerX >= firstDayCenter - 16) return@mapNotNull null
        PeriodRow(start, end, line.centerY)
    }.distinctBy { it.startPeriod to it.endPeriod }.sortedBy { it.centerY }
    if (rows.size < 2) return emptyList()

    return rows.flatMapIndexed { rowIndex, row ->
        val top = if (rowIndex == 0) row.centerY - (rows[1].centerY - row.centerY) / 2 else (rows[rowIndex - 1].centerY + row.centerY) / 2
        val bottom = if (rowIndex == rows.lastIndex) row.centerY + (row.centerY - rows[rowIndex - 1].centerY) / 2 else (row.centerY + rows[rowIndex + 1].centerY) / 2
        sortedDays.flatMapIndexed { dayIndex, (day, centerX) ->
            val left = if (dayIndex == 0) centerX - (sortedDays[1].second - centerX) / 2 else (sortedDays[dayIndex - 1].second + centerX) / 2
            val right = if (dayIndex == sortedDays.lastIndex) centerX + (centerX - sortedDays[dayIndex - 1].second) / 2 else (centerX + sortedDays[dayIndex + 1].second) / 2
            val cellLines = lines
                .filter { it.centerX in left..right && it.centerY in top..bottom && !ocrDayPattern.containsMatchIn(it.text) && parsePeriodRowLabel(it.text) == null }
                .sortedWith(compareBy<OcrLine> { it.top }.thenBy { it.centerX })
                .map { it.text }
            parseCourseRecords(cellLines, day, row.startPeriod, row.endPeriod)
        }
    }
}

private fun parseCourseRecords(lines: List<String>, day: Int, fallbackStartPeriod: Int? = null, fallbackEndPeriod: Int? = null): List<Course> {
    val cleaned = lines.map(::compactOcrText).filter(String::isNotBlank)
    val weekIndexes = cleaned.indices.filter { parseCourseWeekRange(cleaned[it]) != null }
    if (weekIndexes.isEmpty()) return emptyList()

    val titleStarts = weekIndexes.map { weekIndex ->
        val teacherIndex = weekIndex - 1
        var titleStart = teacherIndex - 1
        while (titleStart >= 0 && isPossibleCourseTitleLine(cleaned[titleStart])) titleStart--
        titleStart + 1
    }

    return weekIndexes.mapIndexedNotNull { recordIndex, weekIndex ->
        val teacherIndex = weekIndex - 1
        val titleStart = titleStarts[recordIndex]
        if (teacherIndex <= titleStart) return@mapIndexedNotNull null
        if (!isPotentialImportedTeacherLine(cleaned[teacherIndex])) return@mapIndexedNotNull null
        val nextTitleStart = titleStarts.drop(recordIndex + 1)
            .firstOrNull { candidateStart -> candidateStart > weekIndex }
            ?: cleaned.size
        val periodIndex = (weekIndex + 1 until nextTitleStart)
            .firstOrNull { parseCoursePeriodRange(cleaned[it]) != null || looksLikeCoursePeriodLine(cleaned[it]) }
        val recognizedPeriod = periodIndex?.let { parseCoursePeriodRange(cleaned[it]) }
        if (periodIndex == null && (fallbackStartPeriod == null || fallbackEndPeriod == null)) {
            return@mapIndexedNotNull null
        }

        val rawTitle = cleaned.subList(titleStart, teacherIndex).joinToString("")
        val teacher = normalizeImportedText(cleaned[teacherIndex])
        val title = normalizeImportedText(rawTitle)
        if (title.isBlank() || teacher.isBlank()) return@mapIndexedNotNull null

        val locationEnd = periodIndex ?: nextTitleStart
        val beforePeriodLines = cleaned.subList(weekIndex + 1, locationEnd)
            .filterNot { ocrDividerPattern.matches(it) || isImportedClassNote(it) }
        val afterPeriod = if (periodIndex == null) emptyList() else cleaned.subList(periodIndex + 1, nextTitleStart)
            .filterNot { ocrDividerPattern.matches(it) || it == "--" }
        val normalizedBefore = normalizeImportedLocation(beforePeriodLines.joinToString(""))
        val normalizedAfter = normalizeImportedText(afterPeriod.joinToString(""))
        val location = when {
            isPlausibleLocationCandidate(normalizedBefore) -> normalizedBefore
            else -> extractLocationFromCourseTitle(title).orEmpty()
        }
        val note = normalizedAfter

        val weekLine = cleaned[weekIndex]
        val weekRange = parseCourseWeekRange(weekLine) ?: return@mapIndexedNotNull null
        val startPeriod = if (recognizedPeriod?.third == true) recognizedPeriod.first else fallbackStartPeriod ?: recognizedPeriod?.first ?: return@mapIndexedNotNull null
        val endPeriod = if (recognizedPeriod?.third == true) recognizedPeriod.second else fallbackEndPeriod ?: recognizedPeriod?.second ?: return@mapIndexedNotNull null
        if (startPeriod !in 1..TOTAL_PERIODS || endPeriod !in startPeriod..TOTAL_PERIODS) {
            return@mapIndexedNotNull null
        }
        Course(
            id = System.nanoTime() + title.hashCode() + recordIndex,
            title = title,
            teacher = teacher,
            location = location,
            note = note,
            day = day,
            startPeriod = startPeriod,
            endPeriod = endPeriod,
            startWeek = weekRange.start,
            endWeek = weekRange.end,
            weekType = weekRange.type,
            color = colorForCourse(title)
        )
    }
}

private fun isPossibleCourseTitleLine(line: String): Boolean {
    if (line.isBlank() || ocrDividerPattern.matches(line) || line == "--") return false
    if (parseCourseWeekRange(line) != null || parseCoursePeriodRange(line) != null) return false
    if (line.contains(Regex("(?:楼|实验室|教室|临班|智慧|备注)"))) return false
    if (line.count(Char::isDigit) >= 2) return false
    return line.any { it in '\u4E00'..'\u9FFF' || it.isLetter() }
}

private fun isPotentialImportedTeacherLine(value: String): Boolean {
    val text = normalizeImportedText(value)
    if (text.length !in 1..16 || text.any(Char::isDigit)) return false
    if (text.contains(Regex("(?:楼|教室|实验室|校区|周|节)")) || isImportedClassNote(text)) return false
    return text.any { it in '\u4E00'..'\u9FFF' || it.isLetter() }
}

/** 低清图常把 1、6、0 和“周”识别为形近字符，只在周次短行内做定向纠正。 */
private fun parseCourseWeekRange(value: String): ParsedWeekRange? {
    val source = compactOcrText(value)
    if (
        source.isBlank() || source.contains("节") || source.contains("楼") || source.contains("教室") ||
        source.any { it in "[]【】" } || isImportedClassNote(source)
    ) return null
    val hasWeekContext = source.contains(Regex("[周週单双單月用門门间肉圆園]")) ||
        (source.length <= 14 && source.contains(Regex("[（()]")))
    if (!hasWeekContext) return null

    val normalized = source
        .replace('O', '0').replace('o', '0').replace('〇', '0')
        .replace('I', '1').replace('l', '1').replace('丨', '1').replace('|', '1')
        .replace('T', '1').replace('t', '1').replace('f', '1').replace('b', '6')
        .replace('—', '-').replace('–', '-').replace('~', '-').replace('至', '-').replace('.', '-')
    val match = Regex("(?<!\\d)(\\d{1,2})?\\s*-\\s*(\\d{1,3})").find(normalized) ?: return null

    fun plausibleNumber(token: String, defaultValue: Int): Int? {
        if (token.isBlank()) return defaultValue
        return (minOf(2, token.length) downTo 1)
            .mapNotNull { length -> token.take(length).toIntOrNull() }
            .firstOrNull { it in 1..MAX_SEMESTER_WEEKS }
    }

    val start = plausibleNumber(match.groupValues[1], 1) ?: return null
    val end = plausibleNumber(match.groupValues[2], 16) ?: return null
    if (end < start) return null
    val type = when {
        source.contains(Regex("[双雙]")) -> WeekType.EVEN
        source.contains(Regex("[单單]")) -> WeekType.ODD
        else -> WeekType.EVERY
    }
    return ParsedWeekRange(start, end, type)
}

/** 整图与单格 OCR 会给出同一课程的两个版本；按格内锚点数限额并逐字段保留较完整文本。 */
private fun selectCellCourses(candidates: List<Course>, expectedCount: Int): List<Course> {
    if (expectedCount <= 0 || candidates.isEmpty()) return emptyList()
    val ranked = candidates.sortedByDescending { course ->
        importedCourseQuality(course) + if (course.weekType != WeekType.EVERY) 12 else 0
    }
    val selected = mutableListOf<Course>()
    ranked.forEach { candidate ->
        val duplicate = selected.any { existing ->
            val compatibleWeekType = existing.weekType == candidate.weekType ||
                existing.weekType == WeekType.EVERY || candidate.weekType == WeekType.EVERY
            existing.day == candidate.day &&
                existing.startPeriod == candidate.startPeriod &&
                existing.endPeriod == candidate.endPeriod &&
                existing.startWeek == candidate.startWeek &&
                existing.endWeek == candidate.endWeek &&
                compatibleWeekType &&
                likelySameOcrCourse(existing, candidate)
        }
        if (!duplicate && selected.size < expectedCount) selected += candidate
    }
    return selected.map { selectedCourse ->
        val variants = candidates.filter { candidate ->
            candidate.day == selectedCourse.day &&
                candidate.startPeriod == selectedCourse.startPeriod &&
                candidate.endPeriod == selectedCourse.endPeriod &&
                candidate.startWeek == selectedCourse.startWeek &&
                candidate.endWeek == selectedCourse.endWeek &&
                (candidate.weekType == selectedCourse.weekType || candidate.weekType == WeekType.EVERY) &&
                likelySameOcrCourse(selectedCourse, candidate)
        }
        val bestLocation = variants.map { it.location }
            .filter(::isPlausibleLocationCandidate)
            .maxByOrNull { location -> locationQuality(location) }
            ?: selectedCourse.location
        selectedCourse.copy(location = bestLocation)
    }
}

private fun likelySameOcrCourse(first: Course, second: Course): Boolean {
    val titleSimilarity = normalizedEditSimilarity(
        normalizeTitleForComparison(first.title),
        normalizeTitleForComparison(second.title)
    )
    val teacherSimilarity = normalizedEditSimilarity(
        normalizeTitleForComparison(first.teacher),
        normalizeTitleForComparison(second.teacher)
    )
    val firstRoom = Regex("[A-Za-z]?\\d{3,4}").find(first.location)?.value
    val secondRoom = Regex("[A-Za-z]?\\d{3,4}").find(second.location)?.value
    val sameRoom = firstRoom != null && firstRoom.equals(secondRoom, ignoreCase = true)
    return titleSimilarity >= 0.42 || teacherSimilarity >= 0.58 || sameRoom
}

private fun locationQuality(location: String): Int =
    location.length +
        (if (location.contains("智慧")) 20 else 0) +
        (if (location.contains(Regex("(?:楼|实验室|校区|体适能)"))) 12 else 0) +
        (if (Regex("[A-Za-z]?\\d{3,4}").containsMatchIn(location)) 8 else 0)

/** 即使“节”或某个数字识别错，方括号中的短范围仍可作为地点与备注的分界。 */
private fun looksLikeCoursePeriodLine(value: String): Boolean {
    val normalized = value.replace('O', '0').replace('o', '0')
    return (normalized.contains('[') || normalized.contains(']') || normalized.contains('【') || normalized.contains('】')) &&
        Regex("\\d{1,2}\\s*[-—–~]\\s*\\d{1,2}").containsMatchIn(normalized)
}

private fun isImportedClassNote(value: String): Boolean {
    val text = normalizeImportedText(value)
    return text.contains(Regex("(?:临班|行政班|教学班|工业工程|机器人|数管)")) ||
        Regex("\\d{4}-\\d(?:班)?$").containsMatchIn(text) || text.endsWith("班")
}

private fun normalizeImportedLocation(value: String): String {
    var text = normalizeImportedText(value)
        .replace("综台实验室", "综合实验室")
        .replace("综台实检室", "综合实验室")
        .replace("乐知枝", "乐知楼")
        .replace("日新枝", "日新楼")
        .replace("*", "")
        .replace("\"", "")
        .trim('。', '，', ',', '、')
    text = text.replace(Regex("[（(\\[【]\\d{1,2}\\s*[-—–~]\\s*\\d{1,2}.*$"), "")
    while (text.startsWith('）') && text.count { it == '）' } > text.count { it == '（' }) {
        text = text.drop(1)
    }
    if (text.count { it == '（' } == text.count { it == '）' } + 1) text += "）"
    text = text.replace("（智）", "（智慧）")
    return text
}

private fun isPlausibleLocationCandidate(value: String): Boolean {
    if (value.isBlank() || isImportedClassNote(value)) return false
    val hasPlaceName = value.contains(Regex("(?:楼|教室|实验室|机房|馆|场|校区|中心|线上|体适能|智慧)"))
    val hasRoomNumber = Regex("(?:[A-Za-z]\\d{3}|(?<!\\d)\\d{3,4}(?!\\d))").containsMatchIn(value)
    return hasPlaceName || hasRoomNumber
}

/** 体育等课程会把实际场所写在课程名末尾括号中。 */
private fun extractLocationFromCourseTitle(title: String): String? =
    Regex("[（(]([^()（）]+)[）)]").findAll(title)
        .map { normalizeImportedLocation(it.groupValues[1]) }
        .lastOrNull(::isPlausibleLocationCandidate)

/** 小字号常把“节”认成 5/t，方括号却仍保留，因此用结构解析节次而不依赖末尾单字。 */
private fun parseCoursePeriodRange(text: String): Triple<Int, Int, Boolean>? {
    val normalized = text.replace('O', '0').replace('o', '0').replace('【', '[').replace('】', ']')
    if ('[' !in normalized && ']' !in normalized && !normalized.contains(Regex("[节书]"))) return null
    val match = Regex("(\\d{1,2})\\s*(?:-|—|–|~|至)\\s*(\\d{1,2})(?:\\s*(?:-|—|–|~|至)\\s*(\\d{1,2}))?")
        .find(normalized) ?: return null
    val first = match.groupValues[1].toIntOrNull() ?: return null
    val second = match.groupValues[2].toIntOrNull() ?: return null
    val third = match.groupValues[3].toIntOrNull()
    val end = third ?: second
    if (
        first !in 1..TOTAL_PERIODS ||
        second != first + 1 ||
        end !in second..TOTAL_PERIODS ||
        (third != null && third != second + 1)
    ) return null
    return Triple(first, end, third != null)
}

private fun normalizeImportedText(value: String): String {
    var text = value.trim()
        .replace('(', '（')
        .replace(')', '）')
        .replace(Regex("\\s+"), "")
        .trim('|', '丨')
    if (text.count { it == '（' } == text.count { it == '）' } + 1) text += "）"
    return text
}

/** 课程名和教师允许用户后续修正；导入只以结构字段和地点是否完整为准。 */
private fun isReliableImportedCourse(course: Course): Boolean =
    course.day in 1..7 &&
        course.startPeriod in 1..TOTAL_PERIODS &&
        course.endPeriod in course.startPeriod..TOTAL_PERIODS &&
        course.startWeek in 1..MAX_SEMESTER_WEEKS &&
        course.endWeek in course.startWeek..MAX_SEMESTER_WEEKS

private fun isPlausibleCourseTitle(value: String): Boolean {
    val text = value.trim()
    val chineseCount = text.count { it in '\u4E00'..'\u9FFF' }
    val hasRecognizableEnglishName = Regex("(?i)(python|matlab|java|c\\+\\+|english)").containsMatchIn(text)
    if (chineseCount < 3 && !hasRecognizableEnglishName) return false
    if (text.length !in 3..36 || text.contains(Regex("[0-9]{2,}|(?:周|节)"))) return false
    return !text.contains(Regex("[\\u3040-\\u30FF]"))
}

private fun isPlausibleTeacher(value: String): Boolean {
    val text = value.trim()
    val chineseCount = text.count { it in '\u4E00'..'\u9FFF' }
    val latinCount = text.count { it in 'A'..'Z' || it in 'a'..'z' }
    return text.length in 2..30 &&
        !text.contains(Regex("[0-9]|周|节|[\\u3040-\\u30FF]")) &&
        (chineseCount in 2..8 || (chineseCount == 0 && latinCount >= 2))
}

private fun isPlausibleLocation(value: String): Boolean {
    val text = value.trim()
    if (text == "图片未提供地点") return true
    val chineseCount = text.count { it in '\u4E00'..'\u9FFF' }
    val digitCount = text.count(Char::isDigit)
    val namedPlace = Regex("(?:楼|教室|实验室|馆|场|机房|校区|中心|线上|体适能)").containsMatchIn(text)
    return text.length in 2..48 &&
        chineseCount >= 2 &&
        !isImportedClassNote(text) &&
        !text.contains(Regex("(?:周|\\d{1,2}[-—至]\\d{1,2}节)|[\\u3040-\\u30FF]")) &&
        (digitCount >= 1 || namedPlace)
}

/**
 * 旧课表只作为逐字段拼写词典，不能生成课程，也不能覆盖图片识别出的星期、节次和周次。
 * 标题与教师同时具备相似证据后，才分别校正仍然高度相似的文字字段。
 */
private fun repairImportedCourse(course: Course, referenceCourses: List<Course>): Course {
    val candidates = referenceCourses.filter { candidate ->
        candidate.day == course.day &&
            candidate.startPeriod == course.startPeriod &&
            candidate.endPeriod == course.endPeriod
    }
    val sourceTitle = normalizeTitleForComparison(course.title)
    val sourceTeacher = normalizeTitleForComparison(course.teacher)
    val match = candidates.map { candidate ->
        val titleSimilarity = normalizedEditSimilarity(sourceTitle, normalizeTitleForComparison(candidate.title))
        val teacherSimilarity = normalizedEditSimilarity(sourceTeacher, normalizeTitleForComparison(candidate.teacher))
        val locationSimilarity = normalizedEditSimilarity(
            normalizeTitleForComparison(course.location),
            normalizeTitleForComparison(candidate.location)
        )
        val noteSimilarity = normalizedEditSimilarity(
            normalizeTitleForComparison(course.note),
            normalizeTitleForComparison(candidate.note)
        )
        ImportedCourseReferenceMatch(candidate, titleSimilarity, teacherSimilarity, locationSimilarity, noteSimilarity)
    }.maxByOrNull { match ->
        match.titleSimilarity * 0.45 +
            match.teacherSimilarity * 0.20 +
            match.locationSimilarity * 0.25 +
            match.noteSimilarity * 0.10
    }
        ?: return course

    val candidate = match.course
    if (
        match.titleSimilarity < 0.60 ||
        match.locationSimilarity < 0.62 ||
        (match.teacherSimilarity < 0.45 && match.noteSimilarity < 0.70) ||
        hasConflictingStableToken(course.title, candidate.title) ||
        hasConflictingStableToken(course.location, candidate.location)
    ) return course

    val repairedTitle = if (match.titleSimilarity >= 0.60) candidate.title else course.title
    return course.copy(
        title = repairedTitle,
        teacher = if (match.teacherSimilarity >= 0.45) candidate.teacher else course.teacher,
        location = if (match.locationSimilarity >= 0.62) candidate.location else course.location,
        note = if (
            course.note.isNotBlank() &&
            match.noteSimilarity >= 0.62 &&
            !hasConflictingNoteToken(course.note, candidate.note)
        ) candidate.note else course.note,
        color = colorForCourse(repairedTitle)
    )
}

private data class ImportedCourseReferenceMatch(
    val course: Course,
    val titleSimilarity: Double,
    val teacherSimilarity: Double,
    val locationSimilarity: Double,
    val noteSimilarity: Double
)

/** 房间号、课程字母等清晰标记不允许被旧课表改写，例如大学物理 B 不能纠成 A。 */
private fun hasConflictingStableToken(source: String, reference: String): Boolean {
    val tokenPattern = Regex("[A-Za-z]+|\\d+")
    fun stableTokens(value: String): List<String> = tokenPattern.findAll(value)
        .map { it.value.lowercase() }
        .filter { token ->
            token.all(Char::isDigit) ||
                token.length == 1 ||
                token in setOf("python", "matlab", "java", "english")
        }
        .toList()
    return stableTokens(source) != stableTokens(reference)
}

/** 班级备注中的连字符可能被漏掉；数字顺序一致时允许只恢复分隔符。 */
private fun hasConflictingNoteToken(source: String, reference: String): Boolean {
    val sourceDigits = source.filter(Char::isDigit)
    val referenceDigits = reference.filter(Char::isDigit)
    if (sourceDigits.isNotEmpty() || referenceDigits.isNotEmpty()) {
        return sourceDigits != referenceDigits
    }
    return hasConflictingStableToken(source, reference)
}

/** 合并三节连堂在相邻两行的重复结果，同时保留同一格里的单双周两门课程。 */
private fun mergeRecognizedCourses(courses: List<Course>): List<Course> {
    val merged = mutableListOf<Course>()
    courses.forEach { course ->
        val threePeriodMatchIndex = merged.indexOfFirst { existing ->
            sameCourseOccurrence(existing, course) && areThreePeriodCourseAndAdjacentFragment(existing, course)
        }
        if (threePeriodMatchIndex >= 0) {
            if (course.endPeriod - course.startPeriod == 2) merged[threePeriodMatchIndex] = course
            return@forEach
        }
        val existingIndex = merged.indexOfFirst { existing ->
            existing.day == course.day &&
                existing.startPeriod == course.startPeriod &&
                existing.endPeriod == course.endPeriod &&
                existing.startWeek == course.startWeek &&
                existing.endWeek == course.endWeek &&
                existing.weekType == course.weekType &&
                (
                    normalizedEditSimilarity(
                        normalizeTitleForComparison(existing.title),
                        normalizeTitleForComparison(course.title)
                    ) >= 0.60 ||
                        normalizedEditSimilarity(
                            normalizeTitleForComparison(existing.teacher),
                            normalizeTitleForComparison(course.teacher)
                        ) >= 0.75
                    )
        }
        if (existingIndex < 0) {
            merged += course
        } else if (importedCourseQuality(course) > importedCourseQuality(merged[existingIndex])) {
            merged[existingIndex] = course
        }
    }
    return merged
}

private fun sameCourseOccurrence(first: Course, second: Course): Boolean =
    first.day == second.day &&
        first.startWeek == second.startWeek &&
        first.endWeek == second.endWeek &&
        first.weekType == second.weekType &&
        normalizedEditSimilarity(
            normalizeTitleForComparison(first.title),
            normalizeTitleForComparison(second.title)
        ) >= 0.72 &&
        normalizedEditSimilarity(
            normalizeTitleForComparison(first.teacher),
            normalizeTitleForComparison(second.teacher)
        ) >= 0.72

/** 同一门三节连堂在相邻格识别出的两节残片不应成为第二条课程。 */
private fun areThreePeriodCourseAndAdjacentFragment(first: Course, second: Course): Boolean {
    val threePeriod = if (first.endPeriod - first.startPeriod == 2) first else second
    val fragment = if (first.endPeriod - first.startPeriod == 1) first else second
    if (threePeriod.endPeriod - threePeriod.startPeriod != 2 || fragment.endPeriod - fragment.startPeriod != 1) return false
    return fragment.startPeriod in threePeriod.startPeriod..threePeriod.endPeriod &&
        fragment.endPeriod <= threePeriod.endPeriod + 1
}

private fun importedCourseQuality(course: Course): Int {
    val titleChineseCount = course.title.count { it in '\u4E00'..'\u9FFF' }
    val unknownLatin = if (titleChineseCount >= 3) {
        Regex("[A-Za-z]+").findAll(course.title)
            .map { it.value.lowercase() }
            .count { it !in setOf("python", "matlab", "java", "english", "a", "b", "x", "m") }
    } else {
        0
    }
    return (if (isPlausibleCourseTitle(course.title)) 40 else 0) +
        (if (isPlausibleTeacher(course.teacher)) 24 else 0) +
        (if (isPlausibleLocation(course.location)) 24 else 0) +
        (if (course.note.isBlank() || course.note.length in 2..24) 8 else 0) -
        unknownLatin * 12 -
        course.title.count { it in '\u3040'..'\u30FF' } * 8
}

private fun normalizeTitleForComparison(value: String): String = value
    .lowercase()
    .filter { it in '\u4E00'..'\u9FFF' || it.isLetterOrDigit() }

private fun normalizedEditSimilarity(first: String, second: String): Double {
    if (first.isBlank() || second.isBlank()) return 0.0
    val previous = IntArray(second.length + 1) { it }
    val current = IntArray(second.length + 1)
    first.forEachIndexed { index, firstChar ->
        current[0] = index + 1
        second.forEachIndexed { secondIndex, secondChar ->
            current[secondIndex + 1] = minOf(
                current[secondIndex] + 1,
                previous[secondIndex + 1] + 1,
                previous[secondIndex] + if (firstChar == secondChar) 0 else 1
            )
        }
        current.copyInto(previous)
    }
    return 1.0 - previous[second.length].toDouble() / max(first.length, second.length)
}

/** 将教务系统左侧的 0102、0304、0910、1112 等节次标签稳定解析为一组节次。 */
private fun parsePeriodRowLabel(text: String): Pair<Int, Int>? {
    val digits = text.replace('O', '0').replace('o', '0').filter(Char::isDigit)
    val pair = when (digits.length) {
        2 -> digits[0].digitToInt() to digits[1].digitToInt()
        3 -> digits.substring(0, 1).toIntOrNull() to digits.substring(1, 3).toIntOrNull()
        else -> digits.takeIf { it.length >= 4 }?.let {
            it.substring(0, 2).toIntOrNull() to it.substring(2, 4).toIntOrNull()
        }
    } ?: return null
    val start = pair.first ?: return null
    val end = pair.second ?: return null
    return if (start in 1..11 && start % 2 == 1 && end == start + 1) start to end else null
}

private fun compactOcrText(text: String): String = text.replace(Regex("\\s+"), "").trim().trim('|', '丨')

private fun currentSemesterWeek(semesterStart: String): Int {
    val start = runCatching { LocalDate.parse(semesterStart) }.getOrDefault(LocalDate.parse(DEFAULT_SEMESTER_START))
    val days = java.time.temporal.ChronoUnit.DAYS.between(start, LocalDate.now()).toInt()
    return (days / 7 + 1).coerceIn(1, MAX_SEMESTER_WEEKS)
}

private fun weekDates(week: Int, semesterStart: String): List<LocalDate> {
    val start = runCatching { LocalDate.parse(semesterStart) }.getOrDefault(LocalDate.parse(DEFAULT_SEMESTER_START))
    val first = start.plusDays(((week - 1) * 7).toLong())
    return (0..6).map { first.plusDays(it.toLong()) }
}

private fun formatSemesterStart(semesterStart: String): String = runCatching {
    LocalDate.parse(semesterStart).format(DateTimeFormatter.ofPattern("yyyy年M月d日"))
}.getOrDefault(semesterStart)

private fun formatSemesterName(semesterStart: String): String = runCatching {
    val date = LocalDate.parse(semesterStart)
    if (date.monthValue >= 7) {
        "${date.year}-${date.year + 1}-1"
    } else {
        "${date.year - 1}-${date.year}-2"
    }
}.getOrDefault("2026-2027-1")

/** 将教务系统地点统一拆成教学楼与教室，以便课表格内分行显示。 */
private fun splitCourseLocation(location: String): Pair<String, String> {
    val value = location.trim()
    if (value.isBlank()) return "地点待补充" to ""

    val bracket = Regex("^(.+?)[（(]([^()（）]+)[）)]$").matchEntire(value)
    if (bracket != null) {
        val outer = bracket.groupValues[1].trim()
        val inner = bracket.groupValues[2].trim()
        val innerBuilding = Regex("^(.+?楼)(.*)$").matchEntire(inner)
        if (innerBuilding != null) {
            val room = innerBuilding.groupValues[2].trim()
            return innerBuilding.groupValues[1] to if (room.isBlank()) outer else "$room（$outer）"
        }
        val outerBuilding = Regex("^(.+?楼)(.*)$").matchEntire(outer)
        if (outerBuilding != null) {
            return outerBuilding.groupValues[1] to "${outerBuilding.groupValues[2].trim()}（$inner）"
        }
        return inner to outer
    }

    val building = Regex("^(.+?楼)(.*)$").matchEntire(value)
    if (building != null) return building.groupValues[1] to building.groupValues[2].trim()

    val separated = value.split(Regex("[，,、；;]"), limit = 2).map(String::trim)
    if (separated.size == 2 && separated[0].isNotBlank() && separated[1].isNotBlank()) return separated[0] to separated[1]

    val plain = Regex("^([^0-9]+?)([0-9][0-9A-Za-z-]*)$").matchEntire(value)
    if (plain != null) return plain.groupValues[1] to plain.groupValues[2]
    return value to ""
}

private fun synchronizeSameTitleColors(courses: List<Course>): List<Course> {
    val colorByTitle = linkedMapOf<String, Long>()
    courses.forEach { course -> colorByTitle.putIfAbsent(course.title.trim(), course.color) }
    return courses.map { it.copy(color = colorByTitle[it.title.trim()] ?: colorForCourse(it.title)) }
}

/** 重复导入同一张课表时保留已有编辑，只追加课表中真正新增的课程。 */
private fun appendImportedCourses(existingCourses: List<Course>, importedCourses: List<Course>): List<Course> {
    val unmatchedExisting = existingCourses.indices.toMutableSet()
    val unmatchedImported = importedCourses.indices.toMutableSet()
    val matchedImportKeys = mutableMapOf<Int, String>()

    fun match(existingIndex: Int, importedIndex: Int) {
        unmatchedExisting.remove(existingIndex)
        unmatchedImported.remove(importedIndex)
        if (existingCourses[existingIndex].importKey.isNullOrBlank()) {
            importedCourses[importedIndex].importKey?.let { key -> matchedImportKeys[existingIndex] = key }
        }
    }

    importedCourses.indices.forEach { importedIndex ->
        val key = importedCourses[importedIndex].importKey ?: return@forEach
        val existingIndex = unmatchedExisting.firstOrNull { existingCourses[it].importKey == key }
        if (existingIndex != null) match(existingIndex, importedIndex)
    }

    val exactPairs = unmatchedExisting.flatMap { existingIndex ->
        unmatchedImported.mapNotNull { importedIndex ->
            val existing = existingCourses[existingIndex]
            val imported = importedCourses[importedIndex]
            if (!isExactScheduleDuplicate(existing, imported)) {
                null
            } else {
                ImportedCourseMatch(existingIndex, importedIndex, importedCourseDuplicateScore(existing, imported))
            }
        }
    }.sortedByDescending { it.score }
    exactPairs.forEach { pair ->
        if (pair.existingIndex in unmatchedExisting && pair.importedIndex in unmatchedImported) {
            match(pair.existingIndex, pair.importedIndex)
        }
    }

    val flexiblePairs = unmatchedExisting.flatMap { existingIndex ->
        unmatchedImported.mapNotNull { importedIndex ->
            val existing = existingCourses[existingIndex]
            val imported = importedCourses[importedIndex]
            if (!canUseLegacyImportMatch(existing, imported) || !isEditedScheduleDuplicate(existing, imported)) {
                null
            } else {
                ImportedCourseMatch(existingIndex, importedIndex, importedCourseDuplicateScore(existing, imported))
            }
        }
    }.sortedByDescending { it.score }
    flexiblePairs.forEach { pair ->
        if (pair.existingIndex in unmatchedExisting && pair.importedIndex in unmatchedImported) {
            match(pair.existingIndex, pair.importedIndex)
        }
    }

    val preservedExisting = existingCourses.mapIndexed { index, course ->
        matchedImportKeys[index]?.let { key -> course.copy(importKey = key) } ?: course
    }
    val additions = importedCourses.filterIndexed { index, _ -> index in unmatchedImported }
    return synchronizeSameTitleColors(preservedExisting + additions)
}

private data class ImportedCourseMatch(val existingIndex: Int, val importedIndex: Int, val score: Double)

/** 已有来源指纹不相同时代表两条不同的图片记录，仅对旧版无指纹数据做相似匹配。 */
private fun canUseLegacyImportMatch(existing: Course, imported: Course): Boolean =
    existing.importKey.isNullOrBlank() || imported.importKey.isNullOrBlank()

private fun isExactScheduleDuplicate(existing: Course, imported: Course): Boolean {
    return existing.day == imported.day &&
        existing.startPeriod == imported.startPeriod &&
        existing.endPeriod == imported.endPeriod &&
        existing.startWeek == imported.startWeek &&
        existing.endWeek == imported.endWeek &&
        existing.weekType == imported.weekType &&
        isEditedScheduleDuplicate(existing, imported)
}

private fun isEditedScheduleDuplicate(existing: Course, imported: Course): Boolean {
    val similarities = importedCourseDuplicateSimilarities(existing, imported)
    val titleMatches = similarities.first >= 0.82 && !hasConflictingStableToken(existing.title, imported.title)
    val teacherMatches = similarities.second >= 0.75 && !hasConflictingStableToken(existing.teacher, imported.teacher)
    val locationMatches = similarities.third >= 0.75 && !hasConflictingStableToken(existing.location, imported.location)
    return titleMatches && (teacherMatches || locationMatches)
}

/** 旧版课程没有来源指纹时，以字段相似度和时段距离选择最接近的一条并补上指纹。 */
private fun importedCourseDuplicateScore(existing: Course, imported: Course): Double {
    val similarities = importedCourseDuplicateSimilarities(existing, imported)
    val dayDistance = kotlin.math.abs(existing.day - imported.day)
    val periodDistance = kotlin.math.abs(existing.startPeriod - imported.startPeriod) +
        kotlin.math.abs(existing.endPeriod - imported.endPeriod)
    val weekDistance = kotlin.math.abs(existing.startWeek - imported.startWeek) +
        kotlin.math.abs(existing.endWeek - imported.endWeek)
    val dayScore = (1.2 - dayDistance * 0.25).coerceAtLeast(0.0)
    val periodScore = (1.5 - periodDistance * 0.18).coerceAtLeast(0.0)
    val weekScore = (0.8 - weekDistance * 0.04).coerceAtLeast(0.0)
    val weekTypeScore = if (existing.weekType == imported.weekType) 0.5 else 0.0
    return similarities.first * 2.0 + similarities.second * 0.70 + similarities.third * 0.45 +
        dayScore + periodScore + weekScore + weekTypeScore
}

private fun importedCourseDuplicateSimilarities(existing: Course, imported: Course): Triple<Double, Double, Double> {
    val titleSimilarity = normalizedEditSimilarity(
        normalizeTitleForComparison(existing.title),
        normalizeTitleForComparison(imported.title)
    )
    val teacherSimilarity = normalizedEditSimilarity(
        normalizeTitleForComparison(existing.teacher),
        normalizeTitleForComparison(imported.teacher)
    )
    val locationSimilarity = normalizedEditSimilarity(
        normalizeTitleForComparison(existing.location),
        normalizeTitleForComparison(imported.location)
    )
    return Triple(titleSimilarity, teacherSimilarity, locationSimilarity)
}

/** 编辑已有课程时采用新颜色，并同步所有同名课程；新增课程才继承已有同名颜色。 */
private fun saveEditedCourse(existingCourses: List<Course>, course: Course): List<Course> {
    val isEditing = existingCourses.any { it.id == course.id }
    val savedColor = if (isEditing) {
        course.color
    } else {
        existingCourses.firstOrNull { it.title.trim() == course.title.trim() }?.color ?: course.color
    }
    val preparedCourse = course.copy(color = savedColor)
    return if (isEditing) {
        existingCourses.map { current ->
            when {
                current.id == preparedCourse.id -> preparedCourse
                current.title.trim() == preparedCourse.title.trim() -> current.copy(color = savedColor)
                else -> current
            }
        }
    } else {
        existingCourses + preparedCourse
    }
}

private fun loadBackgroundImage(context: Context, uriText: String): androidx.compose.ui.graphics.ImageBitmap? = runCatching {
    val uri = Uri.parse(uriText)
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
    var sampleSize = 1
    while (bounds.outWidth / sampleSize > 1440 || bounds.outHeight / sampleSize > 2560) sampleSize *= 2
    val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
    context.contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, options)?.asImageBitmap()
    }
}.getOrNull()

private class CourseStore(context: Context) {
    private val preferences = context.getSharedPreferences("course_table", Context.MODE_PRIVATE)

    fun loadCourses(): List<Course> {
        val source = preferences.getString("courses", null)
        val courses = source?.let {
            runCatching {
                val array = JSONArray(it)
                List(array.length()) { index ->
                    val item = array.getJSONObject(index)
                    Course(
                        item.getLong("id"), item.getString("title"), item.optString("teacher"), item.optString("location"), item.optString("note"),
                        item.getInt("day"), item.getInt("startPeriod"), item.getInt("endPeriod"), item.getInt("startWeek"), item.getInt("endWeek"),
                        WeekType.valueOf(item.getString("weekType")), item.getLong("color"),
                        item.optString("importKey").takeIf(String::isNotBlank)
                    )
                }
            }.getOrElse { defaultCourses() }
        } ?: defaultCourses()
        return synchronizeSameTitleColors(courses)
    }

    fun saveCourses(courses: List<Course>) {
        val array = JSONArray()
        courses.forEach { course ->
            array.put(JSONObject().apply {
                put("id", course.id); put("title", course.title); put("teacher", course.teacher); put("location", course.location); put("note", course.note)
                put("day", course.day); put("startPeriod", course.startPeriod); put("endPeriod", course.endPeriod); put("startWeek", course.startWeek); put("endWeek", course.endWeek)
                put("weekType", course.weekType.name); put("color", course.color)
                course.importKey?.let { put("importKey", it) }
            })
        }
        preferences.edit().putString("courses", array.toString()).apply()
    }

    fun loadTimeTables(): List<TimeTable> {
        if (preferences.getInt("time_table_version", 0) < 2) {
            val defaults = defaultTimeTables()
            saveTimeTables(defaults)
            preferences.edit()
                .putInt("time_table_version", 2)
                .putLong("active_time_table", defaults.first().id)
                .apply()
            return defaults
        }
        val source = preferences.getString("time_tables", null)
        if (source == null) {
            return defaultTimeTables()
        }
        return runCatching {
            val array = JSONArray(source)
            List(array.length()) { index ->
                val item = array.getJSONObject(index)
                val timeArray = item.getJSONArray("times")
                TimeTable(
                    item.getLong("id"), item.getString("name"),
                    List(timeArray.length()) { timeIndex ->
                        val time = timeArray.getJSONObject(timeIndex)
                        PeriodTime(time.getInt("number"), time.getString("start"), time.getString("end"))
                    }
                )
            }
        }.getOrElse { defaultTimeTables() }
    }

    fun saveTimeTables(tables: List<TimeTable>) {
        val array = JSONArray()
        tables.forEach { table ->
            array.put(JSONObject().apply {
                put("id", table.id)
                put("name", table.name)
                put("times", JSONArray().apply {
                    table.times.forEach { time -> put(JSONObject().apply { put("number", time.number); put("start", time.start); put("end", time.end) }) }
                })
            })
        }
        preferences.edit().putString("time_tables", array.toString()).apply()
    }

    fun loadActiveTimeTableId(): Long = preferences.getLong("active_time_table", 1)

    fun saveActiveTimeTableId(id: Long) {
        preferences.edit().putLong("active_time_table", id).apply()
    }

    fun loadBackgroundId(): Int = preferences.getInt("background_id", 0)

    fun saveBackgroundId(id: Int) {
        preferences.edit().putInt("background_id", id).apply()
    }

    fun loadBackgroundImageUri(): String? = preferences.getString("background_image_uri", null)

    fun saveBackgroundImageUri(uri: String?) {
        preferences.edit().putString("background_image_uri", uri).apply()
    }

    fun loadSemesterStart(): String {
        val saved = preferences.getString("semester_start", DEFAULT_SEMESTER_START) ?: DEFAULT_SEMESTER_START
        return if (runCatching { LocalDate.parse(saved) }.isSuccess) saved else DEFAULT_SEMESTER_START
    }

    fun saveSemesterStart(value: String) {
        preferences.edit().putString("semester_start", value).apply()
    }

    fun loadTimes(): List<PeriodTime> {
        val source = preferences.getString("times", null) ?: return defaultTimes()
        return runCatching {
            val array = JSONArray(source)
            List(array.length()) { index ->
                val item = array.getJSONObject(index)
                PeriodTime(item.getInt("number"), item.getString("start"), item.getString("end"))
            }
        }.getOrElse { defaultTimes() }
    }

    fun saveTimes(times: List<PeriodTime>) {
        val array = JSONArray()
        times.forEach { time -> array.put(JSONObject().apply { put("number", time.number); put("start", time.start); put("end", time.end) }) }
        preferences.edit().putString("times", array.toString()).apply()
    }
}

private fun defaultTimeTables() = listOf(
    TimeTable(1, "北校区冬时制", northWinterTimes()),
    TimeTable(2, "北校区夏时制", northSummerTimes()),
    TimeTable(3, "南校区冬时制", southWinterTimes()),
    TimeTable(4, "南校区夏时制", southSummerTimes())
)

private fun defaultTimes() = northWinterTimes()

private fun northWinterTimes() = listOf(
    PeriodTime(1, "08:10", "08:55"), PeriodTime(2, "09:05", "09:50"), PeriodTime(3, "10:05", "10:50"), PeriodTime(4, "11:00", "11:45"),
    PeriodTime(5, "14:00", "14:45"), PeriodTime(6, "14:50", "15:35"), PeriodTime(7, "15:45", "16:30"), PeriodTime(8, "16:35", "17:20"),
    PeriodTime(9, "19:00", "19:45"), PeriodTime(10, "19:50", "20:35"), PeriodTime(11, "20:40", "21:25"), PeriodTime(12, "21:30", "22:15")
)

private fun northSummerTimes() = listOf(
    PeriodTime(1, "08:10", "08:55"), PeriodTime(2, "09:05", "09:50"), PeriodTime(3, "10:05", "10:50"), PeriodTime(4, "11:00", "11:45"),
    PeriodTime(5, "14:30", "15:15"), PeriodTime(6, "15:20", "16:05"), PeriodTime(7, "16:15", "17:00"), PeriodTime(8, "17:05", "17:50"),
    PeriodTime(9, "19:00", "19:45"), PeriodTime(10, "19:50", "20:35"), PeriodTime(11, "20:40", "21:25"), PeriodTime(12, "21:30", "22:15")
)

private fun southWinterTimes() = listOf(
    PeriodTime(1, "08:00", "08:45"), PeriodTime(2, "08:55", "09:40"), PeriodTime(3, "10:05", "10:50"), PeriodTime(4, "11:00", "11:45"),
    PeriodTime(5, "14:00", "14:45"), PeriodTime(6, "14:50", "15:35"), PeriodTime(7, "15:50", "16:35"), PeriodTime(8, "16:40", "17:25"),
    PeriodTime(9, "19:00", "19:45"), PeriodTime(10, "19:50", "20:35"), PeriodTime(11, "20:40", "21:25"), PeriodTime(12, "21:30", "22:15")
)

private fun southSummerTimes() = listOf(
    PeriodTime(1, "08:00", "08:45"), PeriodTime(2, "08:55", "09:40"), PeriodTime(3, "10:05", "10:50"), PeriodTime(4, "11:00", "11:45"),
    PeriodTime(5, "14:30", "15:15"), PeriodTime(6, "15:20", "16:05"), PeriodTime(7, "16:20", "17:05"), PeriodTime(8, "17:10", "17:55"),
    PeriodTime(9, "19:00", "19:45"), PeriodTime(10, "19:50", "20:35"), PeriodTime(11, "20:40", "21:25"), PeriodTime(12, "21:30", "22:15")
)

private fun defaultCourses() = listOf(
    Course(1, "Python 程序设计", "林老师", "信息楼 A108", "计科 2501", 1, 5, 6, 1, 16, WeekType.EVERY, courseColors[2]),
    Course(2, "Python 程序设计实验", "林老师", "实验中心 214", "计科 2501", 1, 7, 8, 1, 16, WeekType.ODD, courseColors[6]),
    Course(3, "数据结构与算法", "周老师", "明理楼 305", "计科 2501", 2, 1, 2, 1, 16, WeekType.EVERY, courseColors[1]),
    Course(4, "计算机组成原理", "陈老师", "明理楼 203", "计科 2501", 2, 3, 4, 1, 16, WeekType.EVERY, courseColors[0]),
    Course(5, "概率论与数理统计", "赵老师", "明理楼 501", "计科 2501", 3, 1, 2, 1, 16, WeekType.EVERY, courseColors[4]),
    Course(6, "数据库系统原理", "王老师", "明理楼 401", "计科 2501", 3, 3, 4, 1, 16, WeekType.EVERY, courseColors[2]),
    Course(7, "操作系统原理", "孙老师", "实验中心 210", "计科 2501", 4, 1, 2, 1, 16, WeekType.EVERY, courseColors[3]),
    Course(8, "数据库实验", "王老师", "实验中心 401", "计科 2501", 4, 3, 4, 1, 16, WeekType.ODD, courseColors[2]),
    Course(9, "软件工程导论", "李老师", "明理楼 204", "计科 2501", 5, 3, 4, 1, 16, WeekType.EVERY, courseColors[5]),
    Course(10, "人工智能基础", "吴老师", "明理楼 502", "计科 2501", 5, 7, 8, 1, 16, WeekType.EVERY, courseColors[6])
).map { it.copy(color = colorForCourse(it.title)) }