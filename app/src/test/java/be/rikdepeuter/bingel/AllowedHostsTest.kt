package be.rikdepeuter.bingel

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AllowedHostsTest {

    @Test
    fun allowsBingelAndSubdomains() {
        assertTrue(AllowedHosts.isAllowed(AllowedHosts.START_URL))
        assertTrue(AllowedHosts.isAllowed("https://bingel.be/"))
        assertTrue(AllowedHosts.isAllowed("https://prd.bingel.be/app/rest/ciam/login"))
        assertTrue(AllowedHosts.isAllowed("http://www.bingel.be"))
        assertTrue(AllowedHosts.isAllowed("https://WWW.Bingel.BE/pupil"))
    }

    @Test
    fun allowsLoginProviders() {
        assertTrue(AllowedHosts.isAllowed("https://login.vanin.be/authorize?client_id=x"))
        assertTrue(AllowedHosts.isAllowed("https://authenticatie.vlaanderen.be/op/v1/auth"))
    }

    @Test
    fun blocksOtherSites() {
        assertFalse(AllowedHosts.isAllowed("https://www.youtube.com/watch?v=x"))
        assertFalse(AllowedHosts.isAllowed("https://www.vanin.be"))
        assertFalse(AllowedHosts.isAllowed("https://bingel.be.evil.com/"))
        assertFalse(AllowedHosts.isAllowed("https://notbingel.be/"))
        assertFalse(AllowedHosts.isAllowed("https://evil.com/?next=https://www.bingel.be"))
    }

    @Test
    fun blocksOtherSchemesAndGarbage() {
        assertFalse(AllowedHosts.isAllowed("mailto:info@bingel.be"))
        assertFalse(AllowedHosts.isAllowed("intent://www.bingel.be#Intent;scheme=https;end"))
        assertFalse(AllowedHosts.isAllowed("file:///sdcard/x.html"))
        assertFalse(AllowedHosts.isAllowed("javascript:alert(1)"))
        assertFalse(AllowedHosts.isAllowed(""))
        assertFalse(AllowedHosts.isAllowed(null))
        assertFalse(AllowedHosts.isAllowed("ht tp://kapot"))
    }
}
