package com.salisalvia.salviabrowxer.data.cloud

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CloudBackendConfigTest {
    @Test
    fun `a build without provisioned resources reports no capabilities`() {
        val capabilities =
            CloudBackendConfig.capabilities(
                database = false,
                cache = false,
                storage = false,
                ai = false,
            )

        assertFalse(capabilities.database)
        assertFalse(capabilities.cache)
        assertFalse(capabilities.storage)
        assertFalse(capabilities.ai)
        assertFalse(capabilities.any)
    }

    @Test
    fun `any capability is reported individually and as a summary`() {
        assertEquals(true, CloudBackendConfig.capabilities(storage = true).any)
        assertEquals(true, CloudBackendConfig.capabilities(ai = true).any)

        val storageOnly = CloudBackendConfig.capabilities(storage = true)
        assertTrue(storageOnly.storage)
        assertFalse(storageOnly.database)
        assertFalse(storageOnly.cache)
        assertFalse(storageOnly.ai)
    }

    @Test
    fun `the ai gateway endpoint always has a default`() {
        assertTrue(CloudBackendConfig.aiBaseUrl().startsWith("http"))
    }
}
