package machine.code.offliecafepos.presentation.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue

private enum class PosScreen {
    CATALOG, ORDER, CHECKOUT, SALES
}

@Composable
fun CafePosNavigation(
    catalog: @Composable (openOrder: () -> Unit, openSales: () -> Unit) -> Unit,
    order: @Composable (goBack: () -> Unit, openCheckout: () -> Unit) -> Unit,
    checkout: @Composable (goBack: () -> Unit, finishOrder: () -> Unit) -> Unit,
    sales: @Composable (goBack: () -> Unit) -> Unit
) {
    var screen by rememberSaveable { mutableStateOf(PosScreen.CATALOG) }

    BackHandler(enabled = screen == PosScreen.ORDER || screen == PosScreen.SALES) {
        screen = PosScreen.CATALOG
    }

    when (screen) {
        PosScreen.CATALOG -> catalog({ screen = PosScreen.ORDER }, { screen = PosScreen.SALES })

        PosScreen.ORDER -> order({ screen = PosScreen.CATALOG }, { screen = PosScreen.CHECKOUT })

        PosScreen.CHECKOUT -> checkout({ screen = PosScreen.ORDER }, { screen = PosScreen.CATALOG })

        PosScreen.SALES -> sales { screen = PosScreen.CATALOG }
    }
}