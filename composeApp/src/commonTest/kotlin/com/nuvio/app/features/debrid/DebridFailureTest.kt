package com.nuvio.app.features.debrid

import kotlin.test.Test
import kotlin.test.assertEquals

class DebridFailureTest {
    private fun failure(status: Int, body: String = "") =
        DebridApiResponse<Unit>(status, null, body).failure(DebridProviders.REAL_DEBRID_ID)

    @Test
    fun `a refused account is told apart from a dead link`() {
        val refused = DirectDebridResolveResult.AccountRefused(DebridProviders.REAL_DEBRID_ID)
        assertEquals(refused, failure(401, """{"error":"bad_token","error_code":8}"""))
        assertEquals(refused, failure(402))
        assertEquals(refused, failure(403, """{"error":"permission_denied","error_code":9}"""))
        assertEquals(DirectDebridResolveResult.Stale, failure(404))
        assertEquals(DirectDebridResolveResult.Stale, failure(503))
    }

    @Test
    fun `a file taken down is not the account's fault`() {
        assertEquals(DirectDebridResolveResult.Error, failure(403, """{"error":"infringing_file","error_code":35}"""))
    }
}
