package com.together.newverse.data.service

import com.together.newverse.domain.model.Allergen
import com.together.newverse.domain.model.AllergenDeclaration
import com.together.newverse.domain.model.AllergenProfile
import com.together.newverse.domain.model.Product
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AllergenMergeTest {

    private fun product(id: String, allergens: AllergenProfile = AllergenProfile.EMPTY) =
        Product(productId = id, productName = "Article $id", allergens = allergens)

    private val gluten = AllergenProfile.of(mapOf(Allergen.GLUTEN to AllergenDeclaration.CONTAINS))
    private val milk = AllergenProfile.of(mapOf(Allergen.MILCH to AllergenDeclaration.CONTAINS))

    @Test
    fun `fills in a product by article number`() {
        val merged = AllergenMerge.apply(
            listOf(product("129166"), product("400100")),
            mapOf("129166" to gluten)
        )

        assertEquals(gluten, merged.first { it.productId == "129166" }.allergens)
        assertFalse(merged.first { it.productId == "400100" }.allergens.hasData)
    }

    @Test
    fun `keeps the row count and the order`() {
        val products = listOf(product("1_____"), product("22222"), product("33333"))

        val merged = AllergenMerge.apply(products, mapOf("22222" to gluten))

        assertEquals(products.map { it.productId }, merged.map { it.productId })
    }

    @Test
    fun `a profile for an article that is not imported is ignored`() {
        // The spreadsheet omits articles the shop is not shown, and lists some the BNN
        // does not. A profile without a price is not a product.
        val merged = AllergenMerge.apply(listOf(product("129166")), mapOf("999999" to gluten))

        assertFalse(merged.single().allergens.hasData)
    }

    @Test
    fun `an empty profile never un-declares what is already known`() {
        // The rule that keeps a second, thinner spreadsheet from erasing allergens.
        val merged = AllergenMerge.apply(
            listOf(product("129166", gluten)),
            mapOf("129166" to AllergenProfile.EMPTY)
        )

        assertEquals(gluten, merged.single().allergens)
    }

    @Test
    fun `a later spreadsheet replaces an earlier declaration`() {
        val merged = AllergenMerge.apply(
            listOf(product("129166", gluten)),
            mapOf("129166" to milk)
        )

        assertEquals(milk, merged.single().allergens)
    }

    @Test
    fun `no profiles at all leaves the import untouched`() {
        val products = listOf(product("129166", gluten))

        assertTrue(AllergenMerge.apply(products, emptyMap()) === products)
    }

    @Test
    fun `coverage counts the products a merge would fill in`() {
        val products = listOf(product("129166"), product("400100"), product("500100"))

        val covered = AllergenMerge.coverage(
            products,
            mapOf("129166" to gluten, "400100" to AllergenProfile.EMPTY, "999999" to milk)
        )

        assertEquals(1, covered)
    }
}
