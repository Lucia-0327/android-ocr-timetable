package io.github.lucia0327.timetable

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CourseAppendInstrumentedTest {
    @Test
    fun 同教师同地点同时间但不同标题不能被吞() {
        val existing = course(
            CourseSpec(
                id = 1,
                title = "数据结构与算法分析",
                teacher = "周老师",
                location = "明理楼 305",
                day = 2,
                startPeriod = 1,
                endPeriod = 2
            )
        )
        val imported = course(
            CourseSpec(
                id = 2,
                title = "操作系统原理",
                teacher = "周老师",
                location = "明理楼 305",
                day = 2,
                startPeriod = 1,
                endPeriod = 2
            )
        )

        val result = append(listOf(existing), listOf(imported)).map(::snapshot)

        assertEquals("标题不同的两门课都必须保留", 2, result.size)
        assertEquals(
            setOf("数据结构与算法分析", "操作系统原理"),
            result.map { it.title }.toSet()
        )
    }

    @Test
    fun 相同来源指纹保留用户修改且不重复追加() {
        val existing = course(
            CourseSpec(
                id = 11,
                title = "数据库原理",
                teacher = "王老师",
                location = "明理楼 401",
                day = 4,
                startPeriod = 7,
                endPeriod = 8,
                startWeek = 3,
                endWeek = 12,
                weekType = "EVEN",
                color = 0xFF7A9E8EL,
                importKey = "source-database"
            )
        )
        val imported = course(
            CourseSpec(
                id = 12,
                title = "数据库原理",
                teacher = "王老师",
                location = "明理楼 401",
                day = 4,
                startPeriod = 3,
                endPeriod = 4,
                startWeek = 1,
                endWeek = 16,
                weekType = "ODD",
                color = 0xFFD48D95L,
                importKey = "source-database"
            )
        )

        val result = append(listOf(existing), listOf(imported)).map(::snapshot)

        assertEquals("相同来源指纹只能保留一条", 1, result.size)
        assertEquals(
            CourseSnapshot(
                id = 11,
                title = "数据库原理",
                teacher = "王老师",
                location = "明理楼 401",
                note = "",
                day = 4,
                startPeriod = 7,
                endPeriod = 8,
                startWeek = 3,
                endWeek = 12,
                weekType = "EVEN",
                color = 0xFF7A9E8EL,
                importKey = "source-database"
            ),
            result.single()
        )
    }

    @Test
    fun 不同非空来源指纹的同名单双周课程必须新增() {
        val oddCourse = course(
            CourseSpec(
                id = 21,
                title = "Python编程基础",
                teacher = "林老师",
                location = "信息楼 A108",
                day = 1,
                startPeriod = 7,
                endPeriod = 8,
                weekType = "ODD",
                importKey = "python-odd"
            )
        )
        val evenCourse = course(
            CourseSpec(
                id = 22,
                title = "Python编程基础",
                teacher = "林老师",
                location = "信息楼 A108",
                day = 1,
                startPeriod = 7,
                endPeriod = 8,
                weekType = "EVEN",
                importKey = "python-even"
            )
        )

        val result = append(listOf(oddCourse), listOf(evenCourse)).map(::snapshot)

        assertEquals("不同来源指纹的单双周课程应各保留一条", 2, result.size)
        assertEquals(setOf("python-odd", "python-even"), result.mapNotNull { it.importKey }.toSet())
        assertEquals(setOf("ODD", "EVEN"), result.map { it.weekType }.toSet())
    }

    @Test
    fun 来源指纹变化但完整记录相同仍不会重复() {
        val existing = course(
            CourseSpec(
                id = 25,
                title = "管理学概论",
                teacher = "李老师",
                location = "明理楼 203",
                day = 5,
                startPeriod = 1,
                endPeriod = 2,
                importKey = "old-image-key"
            )
        )
        val imported = course(
            CourseSpec(
                id = 26,
                title = "管理学概论",
                teacher = "李老师",
                location = "明理楼 203",
                day = 5,
                startPeriod = 1,
                endPeriod = 2,
                importKey = "new-image-key"
            )
        )

        val result = append(listOf(existing), listOf(imported)).map(::snapshot)

        assertEquals("完整课程相同不能因图片指纹变化而重复", 1, result.size)
        assertEquals(25L, result.single().id)
        assertEquals("old-image-key", result.single().importKey)
    }

    @Test
    fun 旧版同课程多时段按最近时段一一匹配且只追加新增时段() {
        val firstEdited = course(
            CourseSpec(
                id = 31,
                title = "大学物理A（二）",
                teacher = "陈老师",
                location = "明理楼 203",
                day = 2,
                startPeriod = 2,
                endPeriod = 3,
                importKey = null
            )
        )
        val secondEdited = course(
            CourseSpec(
                id = 32,
                title = "大学物理A（二）",
                teacher = "陈老师",
                location = "明理楼 203",
                day = 2,
                startPeriod = 6,
                endPeriod = 7,
                importKey = null
            )
        )
        val firstImported = course(
            CourseSpec(
                id = 41,
                title = "大学物理A（二）",
                teacher = "陈老师",
                location = "明理楼 203",
                day = 2,
                startPeriod = 1,
                endPeriod = 2,
                importKey = "physics-first"
            )
        )
        val secondImported = course(
            CourseSpec(
                id = 42,
                title = "大学物理A（二）",
                teacher = "陈老师",
                location = "明理楼 203",
                day = 2,
                startPeriod = 5,
                endPeriod = 6,
                importKey = "physics-second"
            )
        )
        val newImported = course(
            CourseSpec(
                id = 43,
                title = "大学物理A（二）",
                teacher = "陈老师",
                location = "明理楼 203",
                day = 2,
                startPeriod = 9,
                endPeriod = 10,
                importKey = "physics-new"
            )
        )

        val result = append(
            listOf(firstEdited, secondEdited),
            listOf(firstImported, secondImported, newImported)
        ).map(::snapshot)

        assertEquals("两条旧课程匹配后只能追加真正新增的一条", 3, result.size)
        val byId = result.associateBy { it.id }
        assertEquals("physics-first", byId.getValue(31).importKey)
        assertEquals(2, byId.getValue(31).startPeriod)
        assertEquals("physics-second", byId.getValue(32).importKey)
        assertEquals(6, byId.getValue(32).startPeriod)
        assertTrue("新增时段必须保留导入记录本身", 43L in byId)
        assertEquals("physics-new", byId.getValue(43).importKey)
        assertEquals(9, byId.getValue(43).startPeriod)
    }

    private fun append(existing: List<Any>, imported: List<Any>): List<Any> {
        val method = Class.forName("io.github.lucia0327.timetable.MainActivityKt").getDeclaredMethod(
            "appendImportedCourses",
            List::class.java,
            List::class.java
        ).apply { isAccessible = true }
        @Suppress("UNCHECKED_CAST")
        return method.invoke(null, existing, imported) as List<Any>
    }

    private fun course(spec: CourseSpec): Any {
        val courseClass = Class.forName("io.github.lucia0327.timetable.Course")
        val weekTypeClass = Class.forName("io.github.lucia0327.timetable.WeekType")
        val weekType = requireNotNull(weekTypeClass.enumConstants).first {
            (it as Enum<*>).name == spec.weekType
        }
        val constructor = courseClass.getDeclaredConstructor(
            java.lang.Long.TYPE,
            String::class.java,
            String::class.java,
            String::class.java,
            String::class.java,
            Integer.TYPE,
            Integer.TYPE,
            Integer.TYPE,
            Integer.TYPE,
            Integer.TYPE,
            weekTypeClass,
            java.lang.Long.TYPE,
            String::class.java
        ).apply { isAccessible = true }
        return constructor.newInstance(
            spec.id,
            spec.title,
            spec.teacher,
            spec.location,
            spec.note,
            spec.day,
            spec.startPeriod,
            spec.endPeriod,
            spec.startWeek,
            spec.endWeek,
            weekType,
            spec.color,
            spec.importKey
        )
    }

    private fun snapshot(course: Any): CourseSnapshot {
        fun value(getter: String): Any? = course.javaClass.getDeclaredMethod(getter).run {
            isAccessible = true
            invoke(course)
        }
        return CourseSnapshot(
            id = value("getId") as Long,
            title = value("getTitle") as String,
            teacher = value("getTeacher") as String,
            location = value("getLocation") as String,
            note = value("getNote") as String,
            day = value("getDay") as Int,
            startPeriod = value("getStartPeriod") as Int,
            endPeriod = value("getEndPeriod") as Int,
            startWeek = value("getStartWeek") as Int,
            endWeek = value("getEndWeek") as Int,
            weekType = (value("getWeekType") as Enum<*>).name,
            color = value("getColor") as Long,
            importKey = value("getImportKey") as String?
        )
    }

    private data class CourseSpec(
        val id: Long,
        val title: String,
        val teacher: String,
        val location: String,
        val note: String = "",
        val day: Int,
        val startPeriod: Int,
        val endPeriod: Int,
        val startWeek: Int = 1,
        val endWeek: Int = 16,
        val weekType: String = "EVERY",
        val color: Long = 0xFFA7BEE0L,
        val importKey: String? = null
    )

    private data class CourseSnapshot(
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
        val weekType: String,
        val color: Long,
        val importKey: String?
    )
}
