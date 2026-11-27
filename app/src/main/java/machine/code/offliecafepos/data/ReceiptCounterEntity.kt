package machine.code.offliecafepos.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "receipt_counters")
data class ReceiptCounterEntity(
    @PrimaryKey val businessDate: String,
    val lastSequence: Long = 0
)