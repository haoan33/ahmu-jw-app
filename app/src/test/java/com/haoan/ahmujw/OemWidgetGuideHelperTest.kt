package com.haoan.ahmujw.domain.schedule

import org.junit.Assert.assertEquals
import org.junit.Test

class OemWidgetGuideHelperTest {

    @Test
    fun `detects major OEM brands cleanly`() {
        assertEquals(OemWidgetBrand.COLOR_OS, OemWidgetGuideHelperTestHelper.detect("OnePlus", "OnePlus"))
        assertEquals(OemWidgetBrand.COLOR_OS, OemWidgetGuideHelperTestHelper.detect("OPPO", "OPPO"))
        assertEquals(OemWidgetBrand.COLOR_OS, OemWidgetGuideHelperTestHelper.detect("realme", "realme"))
        assertEquals(OemWidgetBrand.HYPER_OS, OemWidgetGuideHelperTestHelper.detect("Redmi", "Xiaomi"))
        assertEquals(OemWidgetBrand.ORIGIN_OS, OemWidgetGuideHelperTestHelper.detect("vivo", "vivo"))
        assertEquals(OemWidgetBrand.ORIGIN_OS, OemWidgetGuideHelperTestHelper.detect("iQOO", "vivo"))
        assertEquals(OemWidgetBrand.HARMONY_OS, OemWidgetGuideHelperTestHelper.detect("HUAWEI", "HUAWEI"))
        assertEquals(OemWidgetBrand.MAGIC_OS, OemWidgetGuideHelperTestHelper.detect("HONOR", "HONOR"))
        assertEquals(OemWidgetBrand.ONE_UI, OemWidgetGuideHelperTestHelper.detect("samsung", "samsung"))
        assertEquals(OemWidgetBrand.GENERIC, OemWidgetGuideHelperTestHelper.detect("google", "Google"))
    }
}

private object OemWidgetGuideHelperTestHelper {
    fun detect(brand: String, manufacturer: String) =
        OemWidgetBrand.detectFromStrings(brand = brand, manufacturer = manufacturer)
}
