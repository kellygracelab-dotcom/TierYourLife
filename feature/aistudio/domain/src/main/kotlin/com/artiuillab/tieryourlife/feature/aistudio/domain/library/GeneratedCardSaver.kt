package com.artiuillab.tieryourlife.feature.aistudio.domain.library

interface GeneratedCardSaver {
    /** Throws [NoRoomForTheCard] when the list already holds as many cards as one keeps. */
    suspend fun save(tierListId: Long, title: String, imageUri: String): Long
}

/** The list holds [most] cards, as many as one list keeps: the card did not go in. */
class NoRoomForTheCard(val most: Int, cause: Throwable? = null) : Exception("The list holds as many cards as one keeps", cause)
