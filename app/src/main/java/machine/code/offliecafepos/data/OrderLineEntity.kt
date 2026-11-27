package machine.code.offliecafepos.data

import androidx.room.Entity
import androidx.room.ForeignKey
import machine.code.offliecafepos.data.local.order.OrderEntity


@Entity(
    tableName = "order_lines", primaryKeys = ["clientOrderId", "lineId"], foreignKeys = [ForeignKey(
        entity = OrderEntity::class,
        parentColumns = ["clientOrderId"],
        childColumns = ["clientOrderId"]
    )]
)
data class OrderLineEntity(
    val clientOrderId: String,
    val lineId: String,
    val productId: String,
    val productName: String,
    val selectionSnapshotJson: String,
    val quantity: Int,
    val unitPricePoisha: Long,
    val lineTotalPoisha: Long
)