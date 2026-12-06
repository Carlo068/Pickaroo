package com.example.pikaroo.ui.products

import com.example.pikaroo.ui.products.data.CatalogGroupMapper
import com.example.pikaroo.ui.products.model.CatalogGroupDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.Instant

class CatalogGroupMapperTest {
    @Test
    fun `filters scheduled groups and sorts by priority then display position`() {
        val now = Instant.parse("2026-12-05T12:00:00Z")
        val groups = listOf(
            group("position-late", priority = 10, position = 4),
            group("priority-high", priority = 20, position = 8),
            group("position-early", priority = 10, position = 1),
            group("not-started", priority = 100, position = 0, startsAt = "2026-12-06T00:00:00Z"),
            group("expired", priority = 100, position = 0, endsAt = "2026-12-05T12:00:00Z"),
        )

        assertEquals(
            listOf("priority-high", "position-early", "position-late"),
            CatalogGroupMapper.activeAndOrdered(groups, now).map { it.id },
        )
    }

    @Test
    fun `active groups are isolated to the selected store while global groups remain visible`() {
        val now = Instant.parse("2026-12-05T12:00:00Z")
        val groups = listOf(
            group("selected-store", priority = 1, position = 1, storeId = "store-a"),
            group("other-store", priority = 10, position = 1, storeId = "store-b"),
            group("global", priority = 2, position = 1, storeId = null),
            group("not-started", priority = 20, position = 1, storeId = "store-a", startsAt = "2026-12-06T00:00:00Z"),
        )

        assertEquals(
            listOf("global", "selected-store"),
            CatalogGroupMapper.activeForStore(groups, "store-a", now).map { it.id },
        )
        assertTrue(CatalogGroupMapper.activeForStore(groups, null, now).isEmpty())
    }

    @Test
    fun `the previous v2 catalog fixture still parses its groups`() {
        val fixture = generateSequence(File("").absoluteFile) { it.parentFile }
            .map { File(it, "docs/catalogo-v2.json") }
            .first { it.isFile }

        val groups = CatalogGroupMapper.parseLegacyV2Groups(fixture.readText())

        assertEquals(5, groups.size)
        assertTrue(groups.all { it.id.isNotBlank() && it.name.isNotBlank() })
        assertTrue(groups.any { it.priority > 0 && it.position > 0 })
        assertNotNull(groups.first { it.startsAt != null }.startsAt)
    }

    private fun group(
        id: String,
        priority: Int,
        position: Int,
        startsAt: String? = null,
        endsAt: String? = null,
        storeId: String? = "store",
    ) = CatalogGroupDto(
        id = id,
        name = id,
        slug = id,
        description = "",
        storeId = storeId,
        rule = "CURATED",
        categoryId = null,
        productIds = emptyList(),
        imageUrl = "https://example.test/$id.webp",
        imageAlt = id,
        priority = priority,
        position = position,
        startsAt = startsAt,
        endsAt = endsAt,
    )
}
