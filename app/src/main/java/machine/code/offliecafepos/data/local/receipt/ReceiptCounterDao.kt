package machine.code.offliecafepos.data.local.receipt

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import machine.code.offliecafepos.data.ReceiptCounterEntity

@Dao
interface ReceiptCounterDao {
    @Insert(onConflict = OnConflictStrategy.Companion.IGNORE)
    suspend fun initialize(counter: ReceiptCounterEntity)

    @Query(
        """UPDATE receipt_counters SET lastSequence = lastSequence + 1 WHERE businessDate = :businessDate"""
    )
    suspend fun increment(businessDate: String)

    @Query("""SELECT lastSequence FROM receipt_counters WHERE businessDate = :businessDate""")
    suspend fun sequenceFor(businessDate: String): Long
}