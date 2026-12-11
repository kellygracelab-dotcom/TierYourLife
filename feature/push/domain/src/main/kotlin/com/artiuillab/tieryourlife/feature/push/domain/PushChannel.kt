package com.artiuillab.tieryourlife.feature.push.domain

/**
 * The three kinds of notification, by the name the server keeps them under
 * (Design's brief of 11.12, «Правка 11.12 вечер» П2). Admin is the owner's alone.
 */
enum class PushChannel(val id: String) {
    Admin("admin"),
    AskedFor("askedFor"),
    News("news"),
}
