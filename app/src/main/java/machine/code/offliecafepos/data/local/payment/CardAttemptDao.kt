package machine.code.offliecafepos.data.local.payment

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import machine.code.offliecafepos.data.CardAttemptEntity

@Dao
interface CardAttemptDao {

    @Insert
    suspend fun insert(attempt: CardAttemptEntity)

    @Query("SELECT * FROM card_attempts WHERE cardRef = :cardRef")
    suspend fun findByRef(cardRef: String): CardAttemptEntity?

    @Query(
        """
        SELECT * FROM card_attempts
        WHERE clientOrderId = :clientOrderId
          AND status IN ('PREPARED', 'DISPATCHED', 'UNKNOWN', 'APPROVED')
        """
    )
    suspend fun findBlockingAttempts(
        clientOrderId: String
    ): List<CardAttemptEntity>

    @Query(
        """
        UPDATE card_attempts
        SET status = 'DISPATCHED'
        WHERE cardRef = :cardRef AND status = 'PREPARED'
        """
    )
    suspend fun claimForDispatch(cardRef: String): Int

    @Query(
        """
        UPDATE card_attempts
        SET status = 'APPROVED', authCode = :authCode, declineReason = NULL
        WHERE cardRef = :cardRef AND status IN ('DISPATCHED', 'UNKNOWN')
        """
    )
    suspend fun markApproved(cardRef: String, authCode: String?): Int

    @Query(
        """
        UPDATE card_attempts
        SET status = 'DECLINED', declineReason = :reason
        WHERE cardRef = :cardRef AND status IN ('DISPATCHED', 'UNKNOWN')
        """
    )
    suspend fun markDeclined(cardRef: String, reason: String?): Int

    @Query(
        """
        UPDATE card_attempts
        SET status = 'UNKNOWN'
        WHERE cardRef = :cardRef AND status = 'DISPATCHED'
        """
    )
    suspend fun markUnknown(cardRef: String): Int
}