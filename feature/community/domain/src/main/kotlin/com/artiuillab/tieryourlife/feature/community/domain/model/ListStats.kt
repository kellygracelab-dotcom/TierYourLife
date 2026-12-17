package com.artiuillab.tieryourlife.feature.community.domain.model

/** The days List stats counts over (Proxy #264, `period` or `from`/`to`). */
sealed interface StatsPeriod {
    data class Days(val days: Int) : StatsPeriod
    data object AllTime : StatsPeriod
    data class Between(val from: String, val to: String) : StatsPeriod

    companion object {
        val Week = Days(7)
        val Month = Days(30)
        val Quarter = Days(90)
    }
}

enum class StatsWho(val wire: String) { All("all"), People("people"), House("house") }

enum class StatsSort(val wire: String) {
    Opened("opened"),
    Took("took"),
    Rankings("rankings"),
    Share("share"),
    Score("score"),
    Change("change"),
}

/** The label filter: a staff mark, or where the list stands now (`new`: in New's first four; `featured`: on the top). */
enum class StatsMark(val wire: String) {
    StaffPick("staffPick"),
    OffNew("offNew"),
    OffHome("offHome"),
    Shelf("shelf"),
    New("new"),
    Featured("featured"),
}

data class StatsQuery(
    val period: StatsPeriod = StatsPeriod.Month,
    val who: StatsWho = StatsWho.All,
    /** A section id; null for all of them. */
    val section: String? = null,
    val mark: StatsMark? = null,
    val sort: StatsSort = StatsSort.Opened,
    val descending: Boolean = true,
    val offset: Int = 0,
)

/** BRIEF v2's five numbers for the period. */
data class StatsSummary(
    val publishedByPeople: Int = 0,
    val passedIntoNew: Int = 0,
    val authors: Int = 0,
    val openedPeople: Int = 0,
    val openedHouse: Int = 0,
    val listsTaken: Int = 0,
    val lists: Int = 0,
    val openedFromNew: Int = 0,
    val openedFromFeatured: Int = 0,
)

/** How a list's place in Popular moved: up is positive. */
sealed interface PlaceChange {
    data class Moved(val by: Int) : PlaceChange
    data object New : PlaceChange
    data object Unknown : PlaceChange
}

data class ListFigures(
    val opened: Int = 0,
    val took: Int = 0,
    val rankings: Int = 0,
    /** (took + rankings) / opened; null under 20 openings, shown as a dash. */
    val share: Double? = null,
    val fromNew: Int = 0,
    val fromFeatured: Int = 0,
    val previousOpened: Int? = null,
    val previousTook: Int? = null,
    val placeChange: PlaceChange = PlaceChange.Unknown,
)

data class ListStatsRow(
    val row: StaffListRow,
    val figures: ListFigures,
    val inNew: Boolean = false,
    val featured: Boolean = false,
)

data class ListStatsPage(
    val summary: StatsSummary,
    /** The same number of days just before; none for all time. */
    val previous: StatsSummary?,
    val total: Int,
    val rows: List<ListStatsRow>,
    val nextOffset: Int?,
)

/** One day of a list, for its chart. */
data class ListDay(
    val day: String,
    val opened: Int = 0,
    val took: Int = 0,
    val inNew: Boolean = false,
    val featured: Boolean = false,
    val estimated: Boolean = false,
)

data class ListStatsDetail(val row: StaffListRow, val figures: ListFigures, val days: List<ListDay>)
