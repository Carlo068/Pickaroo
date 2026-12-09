package com.example.pikaroo.ui.user

import com.example.pikaroo.ui.user.model.AddressField
import com.example.pikaroo.MainDispatcherRule
import com.example.pikaroo.R
import com.example.pikaroo.ui.user.data.SavedAddressRepository
import com.example.pikaroo.ui.user.model.SavedAddress
import com.example.pikaroo.ui.user.model.SavedAddressDraft
import com.example.pikaroo.ui.user.viewmodel.AddressBookViewModel
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class AddressBookViewModelTest {
    @get:Rule val main = MainDispatcherRule()

    private class Repository : SavedAddressRepository {
        var addresses = emptyList<SavedAddress>()
        var lastDraft: SavedAddressDraft? = null
        override suspend fun list() = addresses
        override suspend fun add(draft: SavedAddressDraft): List<SavedAddress> {
            lastDraft = draft
            addresses = listOf(SavedAddress("a1", draft.label, draft.street, draft.city, isDefault = draft.isDefault))
            return addresses
        }
        override suspend fun update(id: String, draft: SavedAddressDraft) = add(draft)
        override suspend fun setDefault(id: String): List<SavedAddress> {
            addresses = addresses.map { it.copy(isDefault = it.id == id) }
            return addresses
        }
        override suspend fun remove(id: String): List<SavedAddress> {
            addresses = addresses.filterNot { it.id == id }
            return addresses
        }
    }

    @Test fun `creates default address from trimmed fields and removes it`() = runTest {
        val repository = Repository()
        val vm = AddressBookViewModel(repository)
        runCurrent()
        assertTrue(vm.state.addresses.isEmpty())

        vm.create()
        vm.setLabel(" Casa "); vm.setStreet(" Calle 1 "); vm.setCity(" Chihuahua ")
        vm.save(); runCurrent()

        assertEquals("Casa", repository.lastDraft?.label)
        assertEquals("Calle 1", repository.lastDraft?.street)
        assertTrue(repository.lastDraft?.isDefault == true)
        assertEquals("a1", vm.state.addresses.single().id)
        assertEquals(R.string.address_saved, vm.state.noticeRes)
        assertFalse(vm.state.showEditor)

        vm.confirmDelete(vm.state.addresses.single())
        vm.deleteConfirmed(); runCurrent()
        assertTrue(vm.state.addresses.isEmpty())
        assertEquals(R.string.address_removed, vm.state.noticeRes)
        assertNull(vm.state.errorRes)
    }

    @Test fun `requires label street and city before saving`() = runTest {
        val vm = AddressBookViewModel(Repository())
        runCurrent()
        vm.create(); vm.setLabel("Casa"); vm.save(); runCurrent()

        assertEquals(R.string.address_error_required, vm.state.errorRes)
        assertTrue(vm.state.showEditor)
        assertTrue(vm.state.addresses.isEmpty())
    }

    @Test fun `a blocked save marks each missing field until it is filled`() = runTest {
        val repository = Repository()
        val vm = AddressBookViewModel(repository)
        runCurrent()
        vm.create(); vm.setStreet("  "); vm.save(); runCurrent()
        assertEquals(setOf(AddressField.LABEL, AddressField.STREET, AddressField.CITY), vm.state.missingFields)
        assertEquals(1, vm.state.blockedSaves)
        assertNull(repository.lastDraft)

        vm.setLabel("Casa")
        assertEquals(setOf(AddressField.STREET, AddressField.CITY), vm.state.missingFields)

        vm.dismissEditor(); vm.create()
        assertTrue(vm.state.missingFields.isEmpty())
    }
}
