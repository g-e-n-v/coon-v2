package app.coon.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HubLinkTest {
    @Test fun extractsAndDecodesPackage() {
        assertEquals("com.waze", hubPackageFromLink("coon://hub?package=com%2Ewaze"))
        assertEquals("com.waze", hubPackageFromLink("COON://HUB?other=x&package=com.waze#result"))
    }

    @Test fun rejectsMalformedAndUnrelatedLinks() {
        listOf(
            null,
            "coon://home?package=com.waze",
            "https://hub?package=com.waze",
            "coon://hub/app?package=com.waze",
            "coon://hub?package=",
            "coon://hub?package=../../system",
            "coon://hub?package=com%ZZwaze",
            "coon://hub?package=com.waze%00",
            "coon://hub?package=${"a".repeat(256)}.app",
        ).forEach { assertNull(it, hubPackageFromLink(it)) }
    }
}
