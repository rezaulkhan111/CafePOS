package machine.code.offliecafepos.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import machine.code.offliecafepos.data.local.order.OrderEntity


@Entity(
    tableName = "payments", primaryKeys = ["clientOrderId", "paymentId"], foreignKeys = [ForeignKey(
        entity = OrderEntity::class,
        parentColumns = ["clientOrderId"],
        childColumns = ["clientOrderId"]
    )], indices = [Index(value = ["cardRef"], unique = true)]
)
data class PaymentEntity(
    val clientOrderId: String,
    val paymentId: String,
    val method: String,
    val appliedPoisha: Long,
    val cashTenderedPoisha: Long? = null,
    val cardRef: String? = null,
    val authCode: String? = null
)