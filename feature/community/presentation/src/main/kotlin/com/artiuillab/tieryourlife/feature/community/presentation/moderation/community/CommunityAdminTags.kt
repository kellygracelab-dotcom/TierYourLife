package com.artiuillab.tieryourlife.feature.community.presentation.moderation.community

import com.artiuillab.tieryourlife.feature.community.domain.model.StatsSort

internal object CommunityAdminTags {
    const val PANE = "community_admin"
    const val TOP_OF_FEED = "community_admin_top"
    const val LIST_STATS = "community_admin_stats"
    const val STATS_PAGE = "community_admin_stats_page"
    const val STATS_BACK = "community_admin_stats_back"
    const val SUMMARY = "community_admin_summary"
    const val VERSUS = "community_admin_versus"
    const val CHART = "community_admin_chart"
    const val SORT = "community_admin_sort"
    const val SECTION_FILTER = "community_admin_section_filter"
    const val MARK_FILTER = "community_admin_mark_filter"
    const val ADD = "community_admin_add"
    const val ADD_FIELD = "community_admin_add_field"
    const val FREE_PLACE = "community_admin_free_place"
    const val UNFEATURE = "community_admin_unfeature"
    const val PREVIEW = "community_admin_preview"
    const val PREVIEW_BUTTON = "community_admin_preview_button"
    const val MENU_NEW = "community_admin_menu_new"
    const val MENU_HOME = "community_admin_menu_home"
    const val MENU_PICK = "community_admin_menu_pick"
    const val MENU_PIN = "community_admin_menu_pin"
    const val MENU_OPEN = "community_admin_menu_open"

    fun tab(tab: CommunityTab) = "community_admin_tab_${tab.name}"
    fun menu(listId: String) = "community_admin_menu_$listId"
    fun featured(listId: String) = "community_admin_featured_$listId"
    fun fresh(listId: String) = "community_admin_new_$listId"
    fun keptOut(listId: String) = "community_admin_kept_out_$listId"
    fun addResult(listId: String) = "community_admin_add_$listId"
    fun statsRow(listId: String) = "community_admin_row_$listId"
    fun period(label: Int) = "community_admin_period_$label"
    fun sort(sort: StatsSort) = "community_admin_sort_${sort.name}"
}
