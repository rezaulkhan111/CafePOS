package machine.code.offliecafepos.data

enum class CheckoutMethod(val label: String) {
    CASH("Cash"),
    CARD("Card"),
    SPLIT("Split")
}