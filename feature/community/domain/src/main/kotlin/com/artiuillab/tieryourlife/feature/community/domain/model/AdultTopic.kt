package com.artiuillab.tieryourlife.feature.community.domain.model

/** The topics whose words the server looks for in a new list; finding them is a hint, never a decision. */
enum class AdultTopic(val wire: String) {
    Alcohol("alcohol"),
    Tobacco("tobacco"),
    Drugs("drugs"),
    Gambling("gambling"),
    ;

    companion object {
        fun of(wire: String?): AdultTopic? = entries.firstOrNull { it.wire == wire }
    }
}
