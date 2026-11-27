package machine.code.offliecafepos.data.local.order

import androidx.room.Dao
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

data class DailySalesSummary(
    val totalPayablePoisha: Long,
    val orderCount: Int,
    val cashPoisha: Long,
    val cardPoisha: Long,
    val unsyncedCount: Int,
    val topItemName: String?,
    val topItemUnits: Long
)

@Dao
interface SalesSummaryDao {

    @Query(
        """
        WITH daily_orders AS (
            SELECT clientOrderId, payablePoisha, syncStatus
            FROM orders
            WHERE businessDate = :dateKey AND receiptNumber IS NOT NULL
        ),
        order_totals AS (
            SELECT
                COALESCE(SUM(payablePoisha), 0) AS totalPayablePoisha,
                COUNT(*) AS orderCount,
                COUNT(CASE WHEN syncStatus IS NOT 'SYNCED' THEN 1 END)
                    AS unsyncedCount
            FROM daily_orders
        ),
        payment_totals AS (
            SELECT
                COALESCE(SUM(CASE WHEN p.method = 'CASH'
                    THEN p.appliedPoisha ELSE 0 END), 0) AS cashPoisha,
                COALESCE(SUM(CASE WHEN p.method = 'CARD'
                    THEN p.appliedPoisha ELSE 0 END), 0) AS cardPoisha
            FROM payments p
            JOIN daily_orders o ON o.clientOrderId = p.clientOrderId
        ),
        top_item AS (
            SELECT MIN(l.productName) AS itemName, SUM(l.quantity) AS units
            FROM order_lines l
            JOIN daily_orders o ON o.clientOrderId = l.clientOrderId
            GROUP BY l.productId
            ORDER BY units DESC, l.productId ASC
            LIMIT 1
        )
        SELECT
            o.totalPayablePoisha,
            o.orderCount,
            p.cashPoisha,
            p.cardPoisha,
            o.unsyncedCount,
            t.itemName AS topItemName,
            COALESCE(t.units, 0) AS topItemUnits
        FROM order_totals o
        CROSS JOIN payment_totals p
        LEFT JOIN top_item t ON 1 = 1
        """
    )
    fun observeDay(dateKey: String): Flow<DailySalesSummary>
}