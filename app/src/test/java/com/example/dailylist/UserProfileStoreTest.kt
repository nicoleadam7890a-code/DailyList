package com.example.dailylist

import com.example.dailylist.ui.state.InMemoryUserProfileStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UserProfileStoreTest {

    @Test
    fun `loadUsername returns null when nothing is saved`() {
        val store = InMemoryUserProfileStore()
        assertNull(store.loadUsername())
    }

    @Test
    fun `saveUsername trims whitespace and persists username`() {
        val store = InMemoryUserProfileStore()
        val saved = store.saveUsername("  Aditya  ")

        assertEquals("Aditya", saved)
        assertEquals("Aditya", store.loadUsername())
    }

    @Test
    fun `saveUsername rejects blank username and preserves existing value`() {
        val store = InMemoryUserProfileStore("Aditya")
        val saved = store.saveUsername("   ")

        assertNull(saved)
        assertEquals("Aditya", store.loadUsername())
    }

    @Test
    fun `clearUsername removes stored username`() {
        val store = InMemoryUserProfileStore("Aditya")
        store.clearUsername()

        assertNull(store.loadUsername())
    }
}
