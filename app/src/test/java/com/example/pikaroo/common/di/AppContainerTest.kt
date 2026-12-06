package com.example.pikaroo.common.di

import com.example.pikaroo.common.mock.FileSeedSource
import com.example.pikaroo.common.mock.InMemoryStringStore
import com.example.pikaroo.common.mock.MockPickarooApi
import com.example.pikaroo.common.mock.MockStore
import com.example.pikaroo.ui.auth.data.SessionRepository
import com.example.pikaroo.ui.auth.network.MockAuthService
import com.example.pikaroo.ui.auth.network.RemoteAuthApi
import com.example.pikaroo.ui.products.data.RemoteProductsRepository
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class AppContainerTest {

    private fun container(useMockApi: Boolean, useRemoteAuth: Boolean = true) = AppContainer(
        useMockApi = useMockApi,
        sessionStore = InMemoryStringStore(),
        mockApiFactory = { MockPickarooApi(MockStore(FileSeedSource(), InMemoryStringStore())) },
        useRemoteAuth = useRemoteAuth
    )

    @Test
    fun `catalog always uses the API when other services use mocks`() {
        val container = container(useMockApi = true)

        assertTrue(container.productsRepository is RemoteProductsRepository)
    }

    @Test
    fun `catalog uses the API when other services use remote implementations`() {
        val container = container(useMockApi = false)

        assertTrue(container.productsRepository is RemoteProductsRepository)
    }

    @Test
    fun `repositories are created only once`() {
        val container = container(useMockApi = true)

        assertSame(container.productsRepository, container.productsRepository)
    }

    @Test
    fun `auth api always uses the shared backend identity`() {
        assertTrue(container(useMockApi = true).authApi is RemoteAuthApi)
        assertTrue(container(useMockApi = false).authApi is RemoteAuthApi)
    }

    @Test
    fun `uses the secure session repository when one is supplied`() {
        val secureSession = SessionRepository(InMemoryStringStore())
        val container = AppContainer(
            useMockApi = true,
            sessionStore = InMemoryStringStore(),
            mockApiFactory = { MockPickarooApi(MockStore(FileSeedSource(), InMemoryStringStore())) },
            secureSessionRepository = secureSession,
            useRemoteAuth = false
        )

        assertSame(secureSession, container.sessionRepository)
    }

    @Test
    fun `auth api uses local fixtures when remote auth is disabled`() {
        assertTrue(container(useMockApi = true, useRemoteAuth = false).authApi is MockAuthService)
        assertTrue(container(useMockApi = false, useRemoteAuth = false).authApi is MockAuthService)
    }
}
