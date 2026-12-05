// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LocalAccessCredentialStoreTest {
    @Test
    fun localCredentialIsVerifiedAndCannotBeChangedWithoutCurrentSecret() {
        val app = ApplicationProvider.getApplicationContext<Context>()
        val isolatedName = "local-access-test-${java.util.UUID.randomUUID()}"
        val isolated = object : ContextWrapper(app) {
            override fun getSharedPreferences(name: String?, mode: Int): SharedPreferences =
                app.getSharedPreferences(isolatedName, mode)
        }
        val pin = "483629".toCharArray()
        val wrong = "483628".toCharArray()
        val password = "Synthetic-test-password-123".toCharArray()
        try {
            assertNull(LocalAccessCredentialStore.mode(isolated))
            assertEquals(LocalAccessResult.NOT_CONFIGURED, LocalAccessCredentialStore.verify(isolated, pin))
            assertEquals(LocalAccessResult.SUCCESS, LocalAccessCredentialStore.configure(isolated, LocalAccessMode.PIN, pin, null))
            assertEquals(LocalAccessMode.PIN, LocalAccessCredentialStore.mode(isolated))
            assertEquals(LocalAccessResult.INVALID, LocalAccessCredentialStore.verify(isolated, wrong))
            assertEquals(LocalAccessResult.SUCCESS, LocalAccessCredentialStore.verify(isolated, pin))
            assertEquals(LocalAccessResult.INVALID, LocalAccessCredentialStore.configure(isolated, LocalAccessMode.PASSWORD, password, null))
            assertEquals(LocalAccessResult.INVALID, LocalAccessCredentialStore.configure(isolated, LocalAccessMode.PASSWORD, password, wrong))
            assertEquals(LocalAccessResult.SUCCESS, LocalAccessCredentialStore.configure(isolated, LocalAccessMode.PASSWORD, password, pin))
            assertEquals(LocalAccessMode.PASSWORD, LocalAccessCredentialStore.mode(isolated))
            assertEquals(LocalAccessResult.SUCCESS, LocalAccessCredentialStore.verify(isolated, password))
            val values = isolated.getSharedPreferences("ignored", Context.MODE_PRIVATE).all.values
            assertFalse(values.any { it == String(pin) || it == String(password) })
        } finally {
            pin.fill('\u0000'); wrong.fill('\u0000'); password.fill('\u0000')
            app.deleteSharedPreferences(isolatedName)
        }
    }

    @Test
    fun corruptedRecordIsNotTreatedAsUnconfigured() {
        val app = ApplicationProvider.getApplicationContext<Context>()
        val isolatedName = "local-access-corruption-${java.util.UUID.randomUUID()}"
        val isolated = object : ContextWrapper(app) {
            override fun getSharedPreferences(name: String?, mode: Int): SharedPreferences =
                app.getSharedPreferences(isolatedName, mode)
        }
        try {
            assertTrue(isolated.getSharedPreferences("ignored", Context.MODE_PRIVATE)
                .edit().putString("mode", "PIN").commit())
            assertTrue(runCatching { LocalAccessCredentialStore.mode(isolated) }.isFailure)
            assertTrue(runCatching {
                LocalAccessCredentialStore.verify(isolated, "483629".toCharArray())
            }.isFailure)
        } finally {
            app.deleteSharedPreferences(isolatedName)
        }
    }
}
