package com.example.pikaroo.ui.navigation

import com.example.pikaroo.ui.auth.model.RoleMode
import org.junit.Assert.assertEquals
import org.junit.Test

class VerifyEmailExitRouteTest {
    @Test fun `no session leads to login`() {
        assertEquals(AppRoute.Login.route, verifyEmailExitRoute(false, null))
        assertEquals(AppRoute.Login.route, verifyEmailExitRoute(false, RoleMode.CUSTOMER))
        assertEquals(AppRoute.Login.route, verifyEmailExitRoute(true, null))
    }

    @Test fun `a live session returns to its home instead of stacking login`() {
        assertEquals(AppRoute.Tabs.route, verifyEmailExitRoute(true, RoleMode.CUSTOMER))
        assertEquals(AppRoute.ShopHome.route, verifyEmailExitRoute(true, RoleMode.SHOP))
    }
}
