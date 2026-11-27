package machine.code.offliecafepos.data.local.order

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "orders",
    indices = [Index(value = ["receiptNumber"], unique = true), Index(
        value = ["syncSequence"],
        unique = true
    )]
)
data class OrderEntity(
    @PrimaryKey val clientOrderId: String,
    val serverTimeEpochMillis: Long,
    val catalogVersion: Int,
    val payablePoisha: Long,
    val pricingSnapshotJson: String,
    val receiptNumber: String? = null,
    val businessDate: String? = null,
    val syncStatus: String? = null,
    val syncSequence: Long? = null,
    @ColumnInfo(defaultValue = "0") val syncAttempts: Int = 0,
    val serverOrderNo: String? = null
)