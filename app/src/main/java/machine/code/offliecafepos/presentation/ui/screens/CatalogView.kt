package machine.code.offliecafepos.presentation.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import java.math.BigDecimal

data class CatalogProductRow(
    val id: String,
    val name: String,
    val basePricePoisha: Long
)

@Composable
fun CatalogView(
    products: List<CatalogProductRow>,
    onProductClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize()) {
        Text(
            text = "Products",
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.padding(16.dp)
        )

        if (products.isEmpty()) {
            Text(
                text = "No products available",
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            return@Column
        }

        LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp)) {
            items(products, key = { it.id }) { product ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onProductClick(product.id) }
                        .padding(vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = product.name,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleMedium
                    )

                    val price = BigDecimal
                        .valueOf(product.basePricePoisha, 2)
                        .toPlainString()

                    Text(text = "৳$price")
                }

                HorizontalDivider()
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun CatalogViewPreview() {
    MaterialTheme {
        CatalogView(
            products = listOf(
                CatalogProductRow("preview-latte", "Latte", 22_000L),
                CatalogProductRow("preview-croissant", "Croissant", 15_000L)
            ),
            onProductClick = {}
        )
    }
}