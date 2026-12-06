package com.namiplayer.app

import com.namiplayer.app.data.preferences.PinHasher
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PinSecurityTest {

    @Test
    fun saltedPinHashVerifiesCorrectPinAndRejectsWrongPin() {
        val salt1 = PinHasher.generateSalt()
        val salt2 = PinHasher.generateSalt()
        assertNotEquals(salt1, salt2)

        val hash = PinHasher.hashPin("2580", salt1)
        assertTrue(PinHasher.verify("2580", salt1, hash))
        assertFalse(PinHasher.verify("1234", salt1, hash))
        assertFalse(PinHasher.verify("2580", salt2, hash))
        assertFalse(PinHasher.verify("2580", "", hash))
    }
}
