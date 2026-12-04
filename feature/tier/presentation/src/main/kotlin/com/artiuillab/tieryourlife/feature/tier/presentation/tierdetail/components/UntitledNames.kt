package com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail.components

/**
 * What a list made without a name is called, in each language the app is
 * written in. The name is kept on the board, and the phone may change
 * language since: a list made untitled in Russian is still untitled in
 * Ukrainian. A test holds this to every translation.
 */
internal object UntitledNames {
    private val names = setOf(
        "Untitled list",
        "قائمة بلا عنوان",
        "Unbenannte Liste",
        "Lista sin título",
        "Liste sans titre",
        "無題のリスト",
        "Lista bez tytułu",
        "Lista sem título",
        "Список без названия",
        "Başlıksız liste",
        "Список без назви",
    )

    fun isUntitled(title: String): Boolean = title.isBlank() || title.trim() in names
}
