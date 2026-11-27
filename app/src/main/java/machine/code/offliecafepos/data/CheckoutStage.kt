package machine.code.offliecafepos.data

enum class CheckoutStage {
    SELECT_TENDER, PROCESSING, RESUME_CARD, COLLECT_SPLIT_CASH, NEEDS_RECONCILIATION, DONE
}