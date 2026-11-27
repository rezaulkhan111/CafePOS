package machine.code.offliecafepos.feature

import machine.code.offliecafepos.feature.api.Catalog
import machine.code.offliecafepos.feature.api.FakeCatalogApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class CatalogValidationTest {

    private lateinit var catalog: Catalog

    @Before
    fun setUp() {
        catalog = FakeCatalogApi().let {
            val field = FakeCatalogApi::class.java.getDeclaredField("appendixA")
            field.isAccessible = true
            field.get(null) as Catalog
        }
    }

    @Test
    fun tc01_productSizeRequirement() {
        val latte = catalog.products.first { it.id == "latte" }

        // Selection without size
        val noSizeSelection =
            _root_ide_package_.machine.code.offliecafepos.presentation.ProductSelection(sizeId = null)
        val violationsNoSize = _root_ide_package_.machine.code.offliecafepos.presentation.validate(
            noSizeSelection,
            latte,
            catalog
        )
        assertEquals(1, violationsNoSize.size)
        assertEquals("size", violationsNoSize[0].id)
        assertEquals("Select a size.", violationsNoSize[0].message)

        // Valid size selection
        val validSelection =
            _root_ide_package_.machine.code.offliecafepos.presentation.ProductSelection(sizeId = "large")
        val violationsValid = _root_ide_package_.machine.code.offliecafepos.presentation.validate(
            validSelection,
            latte,
            catalog
        )
        assertTrue(violationsValid.isEmpty())
    }

    @Test
    fun tc02_modifierGroupLimits_max() {
        val latte = catalog.products.first { it.id == "latte" }

        // Group "milk" allows max 1
        val milkExceeded =
            _root_ide_package_.machine.code.offliecafepos.presentation.ProductSelection(
                sizeId = "regular",
                optionQuantities = mapOf("oat" to 1, "almond" to 1)
            )
        val milkViolations = _root_ide_package_.machine.code.offliecafepos.presentation.validate(
            milkExceeded,
            latte,
            catalog
        )
        assertTrue(milkViolations.any { it.id == "milk" })

        // Group "shots" allows max 2
        val shotsExceeded =
            _root_ide_package_.machine.code.offliecafepos.presentation.ProductSelection(
                sizeId = "regular",
                optionQuantities = mapOf("extra-shot" to 3)
            )
        val shotsViolations = _root_ide_package_.machine.code.offliecafepos.presentation.validate(
            shotsExceeded,
            latte,
            catalog
        )
        assertTrue(shotsViolations.any { it.id == "shots" })
    }

    @Test
    fun tc03_modifierLimits_maxDistinctAndMaxPerOption() {
        val latte = catalog.products.first { it.id == "latte" }

        // Syrup allows maxPerOption = 1
        val maxPerOptionExceeded =
            _root_ide_package_.machine.code.offliecafepos.presentation.ProductSelection(
                sizeId = "regular",
                optionQuantities = mapOf("vanilla" to 2)
            )
        val violationsPerOption =
            _root_ide_package_.machine.code.offliecafepos.presentation.validate(
                maxPerOptionExceeded,
                latte,
                catalog
            )
        assertTrue(violationsPerOption.any { it.id == "syrup" })

        // Syrup allows maxDistinct = 2
        val maxDistinctExceeded =
            _root_ide_package_.machine.code.offliecafepos.presentation.ProductSelection(
                sizeId = "regular",
                optionQuantities = mapOf("vanilla" to 1, "caramel" to 1, "hazelnut" to 1)
            )
        val violationsDistinct =
            _root_ide_package_.machine.code.offliecafepos.presentation.validate(
                maxDistinctExceeded,
                latte,
                catalog
            )
        assertTrue(violationsDistinct.any { it.id == "syrup" })
    }

    @Test
    fun tc04_crossOptionRules_R1_R2_andCombinedViolations() {
        val latte = catalog.products.first { it.id == "latte" }

        // R1: Hazelnut requires Oat or Almond
        val r1Selection =
            _root_ide_package_.machine.code.offliecafepos.presentation.ProductSelection(
                sizeId = "regular",
                optionQuantities = mapOf("hazelnut" to 1)
            )
        val r1Violations = _root_ide_package_.machine.code.offliecafepos.presentation.validate(
            r1Selection,
            latte,
            catalog
        )
        assertTrue(r1Violations.any { it.id == "R1" })

        // R2: Almond excludes Caramel
        val r2Selection =
            _root_ide_package_.machine.code.offliecafepos.presentation.ProductSelection(
                sizeId = "regular",
                optionQuantities = mapOf("almond" to 1, "caramel" to 1)
            )
        val r2Violations = _root_ide_package_.machine.code.offliecafepos.presentation.validate(
            r2Selection,
            latte,
            catalog
        )
        assertTrue(r2Violations.any { it.id == "R2" })

        // Combined: Syrup limit violation (3 distinct syrups) AND R2 violation (Almond + Caramel)
        val combinedSelection =
            _root_ide_package_.machine.code.offliecafepos.presentation.ProductSelection(
                sizeId = "regular",
                optionQuantities = mapOf(
                    "almond" to 1,
                    "caramel" to 1,
                    "vanilla" to 1,
                    "hazelnut" to 1
                )
            )
        val combinedViolations =
            _root_ide_package_.machine.code.offliecafepos.presentation.validate(
                combinedSelection,
                latte,
                catalog
            )
        assertTrue("Syrup maxDistinct violation should be present", combinedViolations.any { it.id == "syrup" })
        assertTrue("R2 violation should be present", combinedViolations.any { it.id == "R2" })
    }

    @Test
    fun tc04_substitutingDifferentCatalogChangesValidation() {
        val latte = catalog.products.first { it.id == "latte" }

        val selection = _root_ide_package_.machine.code.offliecafepos.presentation.ProductSelection(
            sizeId = "regular",
            optionQuantities = mapOf("oat" to 1, "almond" to 1)
        )

        // In standard catalog, milk group max = 1 -> selection is INVALID
        val standardViolations =
            _root_ide_package_.machine.code.offliecafepos.presentation.validate(
                selection,
                latte,
                catalog
            )
        assertTrue(standardViolations.any { it.id == "milk" })

        // In substitute catalog, milk group max is relaxed to 2 -> selection becomes VALID
        val substituteMilkGroup = catalog.groups["milk"]!!.copy(max = 2)
        val substituteCatalog = catalog.copy(
            groups = catalog.groups + ("milk" to substituteMilkGroup)
        )

        val substituteViolations =
            _root_ide_package_.machine.code.offliecafepos.presentation.validate(
                selection,
                latte,
                substituteCatalog
            )
        assertTrue(substituteViolations.none { it.id == "milk" })
    }
}
