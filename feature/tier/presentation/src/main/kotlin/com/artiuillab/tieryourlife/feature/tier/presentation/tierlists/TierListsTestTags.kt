package com.artiuillab.tieryourlife.feature.tier.presentation.tierlists

import com.artiuillab.tieryourlife.feature.tier.domain.lists.BoardSort
import com.artiuillab.tieryourlife.feature.tier.domain.lists.PublishedFilter

internal object TierListsTestTags {
    const val SUMMARY = "tier_lists_summary"
    const val READY_LIST = "tier_lists_ready_list"
    const val READY_LIST_MORE = "tier_lists_ready_list_more"
    const val READY_LIST_TRY = "tier_lists_ready_list_try"
    const val LOADING = "tier_lists_loading"
    const val LISTS = "tier_lists"
    const val VIEW_TOGGLE = "tier_lists_view_toggle"
    const val BOARD_CONTROLS = "tier_lists_controls"
    const val BOARD_SORT = "tier_lists_sort"
    const val BOARD_FILTER_BUTTON = "tier_lists_filter_button"
    const val BOARD_FILTER_SHEET = "tier_lists_filter_sheet"
    const val FAVOURITES_HEADING = "tier_lists_favourites_heading"
    const val OTHERS_HEADING = "tier_lists_others_heading"
    const val SEARCH_RESULTS_COUNT = "home_search_results_count"
    const val SEARCH_NO_RESULTS = "home_search_no_results"
    const val SELECTION_BAR = "home_selection_bar"
    const val SELECTION_CLOSE = "home_selection_close"
    const val SELECTION_DELETE = "home_selection_delete"
    const val FAB = "home_fab"
    const val EMPTY_STATE = "home_empty_state"
    const val LOCAL_ONLY_NOTICE = "home_local_only_notice"
    const val LOCAL_ONLY_DISMISS = "home_local_only_dismiss"
    const val LOCAL_ONLY_SIGN_IN = "home_local_only_sign_in"
    const val RESTORING_PICTURES = "home_restoring_pictures"
    const val CONFLICT_BANNER = "home_conflict_banner"
    const val CONFLICT_GOT_IT = "home_conflict_got_it"
    const val CONFLICT_TAG = "home_conflict_tag"
    fun tile(id: Long): String = "tier_list_tile_$id"

    const val SELECTION_FAVOURITE = "tier_lists_selection_favourite"
    const val SELECTION_RENAME = "tier_lists_selection_rename"
    const val RENAME_FIELD = "tier_lists_rename_field"

    fun star(id: Long): String = "tier_list_star_$id"

    fun boardSortOption(sort: BoardSort): String = "tier_lists_sort_${sort.name.lowercase()}"

    fun appliedFilter(key: String): String = "tier_lists_applied_$key"

    fun filterCategory(sectionId: String?): String =
        "tier_lists_filter_category_${sectionId ?: "any"}"

    fun filterPublished(published: PublishedFilter?): String =
        "tier_lists_filter_published_${published?.name?.lowercase() ?: "any"}"
    fun tab(tab: HomeTab): String = "home_tab_${tab.name.lowercase()}"
    const val CONTINUE_BLOCK = "home_continue"
    fun started(listId: String): String = "home_started_$listId"
    fun continueList(listId: String): String = "home_continue_$listId"
    fun resumeGame(listId: String): String = "home_resume_game_$listId"
    fun suggestion(index: Int): String = "home_suggestion_$index"
}
