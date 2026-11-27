package machine.code.offliecafepos.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import machine.code.offliecafepos.data.local.order.OrderEntity

@Entity(
    tableName = "card_attempts",
    foreignKeys = [
        ForeignKey(
            entity = OrderEntity::class,
            parentColumns = ["clientOrderId"],
            childColumns = ["clientOrderId"]
        )
    ],
    indices = [Index(value = ["clientOrderId", "status"])]
)
data class CardAttemptEntity(
    @PrimaryKey val cardRef: String,
    val clientOrderId: String,
    val amountPoisha: Long,
    val status: String = "PREPARED",
    val authCode: String? = null,
    val declineReason: String? = null
)