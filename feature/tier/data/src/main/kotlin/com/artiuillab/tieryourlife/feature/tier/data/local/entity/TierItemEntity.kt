package com.artiuillab.tieryourlife.feature.tier.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.ForeignKey.Companion.CASCADE
import androidx.room.Index
import androidx.room.PrimaryKey
import com.artiuillab.tieryourlife.feature.tier.domain.model.PictureAttribution
import java.util.UUID

@Entity(
    tableName = "tier_items",
    foreignKeys = [
        ForeignKey(
            entity = TierEntity::class,
            parentColumns = ["id"],
            childColumns = ["tierId"],
            onDelete = CASCADE,
        ),
    ],
    indices = [
        Index("tierId"),
        Index(value = ["uid"], unique = true),
    ],
)
data class TierItemEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val tierId: Long,
    val position: Int,
    val title: String,
    val imageUrl: String?,
    @ColumnInfo(defaultValue = "'MANUAL'")
    val source: String = "MANUAL",
    val deletedAt: Long? = null,
    /**
     * Stable across devices, unlike [id], which is this database's own
     * counter and would collide the moment two phones are involved.
     */
    @ColumnInfo(defaultValue = "''")
    val uid: String = UUID.randomUUID().toString(),
    /** Who the picture's license asks to be named; written once, when the card is made from a search hit. */
    val credit: String? = null,
    /** Stored as JSON, see [com.artiuillab.tieryourlife.feature.tier.data.local.database.AttributionConverter]. */
    val attribution: PictureAttribution? = null,
    val sourceIndex: Int? = null,
    /** Which part of the picture shows; all three or none, and none when the picture changes. */
    val focusX: Float? = null,
    val focusY: Float? = null,
    val focusZoom: Float? = null,
    /** What the card is at its catalogue, `tmdb:movie:603`, from the search it was added by; stays when its picture changes. */
    val catalogueId: String? = null,
    /** The person's own words; [noteChangedAt] without them says they were taken away here, which the account has to hear. */
    val note: String? = null,
    val noteCreatedAt: Long? = null,
    val noteChangedAt: Long? = null,
) {
    /** What a person wrote never reaches a log. */
    override fun toString(): String = "TierItemEntity(id=$id, uid=$uid)"
}
