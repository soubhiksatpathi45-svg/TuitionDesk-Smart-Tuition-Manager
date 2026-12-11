package com.example

import androidx.compose.ui.unit.dp
import com.example.services.BackupRestoreService
import com.example.ui.components.AdaptiveLayoutInfo
import com.example.ui.components.ScreenSizeClass
import com.example.utils.MoneyUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TuitionDeskUtilsAndAdaptiveTest {

    @Test
    fun paiseToInputString_preservesNegativeSignOnFractionalAndWholeAmounts() {
        assertEquals("-0.50", MoneyUtils.paiseToInputString(-50L))
        assertEquals("-0.05", MoneyUtils.paiseToInputString(-5L))
        assertEquals("-125", MoneyUtils.paiseToInputString(-12500L))
        assertEquals("-125.75", MoneyUtils.paiseToInputString(-12575L))
        assertEquals("", MoneyUtils.paiseToInputString(0L))
        assertEquals("500", MoneyUtils.paiseToInputString(50000L))
        assertEquals("125.50", MoneyUtils.paiseToInputString(12550L))
    }

    @Test
    fun parseRupeesToPaise_handlesCommonCurrenciesAndCommas() {
        assertEquals(125050L, MoneyUtils.parseRupeesToPaise("$1,250.50"))
        assertEquals(50000L, MoneyUtils.parseRupeesToPaise("Rs. 500"))
        assertEquals(9999L, MoneyUtils.parseRupeesToPaise("€99.99"))
        assertEquals(4500L, MoneyUtils.parseRupeesToPaise("£45"))
        assertEquals(120000L, MoneyUtils.parseRupeesToPaise("₹1,200"))
        assertEquals(-50L, MoneyUtils.parseRupeesToPaise("-0.50"))
        assertNull(MoneyUtils.parseRupeesToPaise("   "))
        assertNull(MoneyUtils.parseRupeesToPaise("abc"))
    }

    @Test
    fun uniqueLocalBackupFileName_includesTimestampAndZipExtension() {
        val uniqueName = BackupRestoreService.uniqueLocalBackupFileName()
        val defaultName = BackupRestoreService.defaultBackupFileName()
        assertTrue(
            "Expected timestamped zip name, got: $uniqueName",
            Regex("^TuitionDesk_Backup_\\d{4}-\\d{2}-\\d{2}_\\d{6}\\.zip$").matches(uniqueName)
        )
        assertNotEquals(defaultName, uniqueName)
    }

    @Test
    fun adaptiveLayoutInfo_classifiesMobileTabletAndAndroidLaptopBreakpoints() {
        val phone = AdaptiveLayoutInfo.fromDimensions(360.dp, 800.dp)
        assertEquals(ScreenSizeClass.COMPACT, phone.sizeClass)
        assertTrue(phone.isCompact)
        assertFalse(phone.isMediumOrLarger)
        assertFalse(phone.isExpandedOrLarger)
        assertFalse(phone.isDesktop)
        assertEquals(1, phone.listColumns)

        val portraitTablet = AdaptiveLayoutInfo.fromDimensions(680.dp, 1024.dp)
        assertEquals(ScreenSizeClass.MEDIUM, portraitTablet.sizeClass)
        assertTrue(portraitTablet.isMediumOrLarger)
        assertFalse(portraitTablet.isExpandedOrLarger)
        assertEquals(2, portraitTablet.listColumns)

        val landscapeTablet = AdaptiveLayoutInfo.fromDimensions(900.dp, 680.dp)
        assertEquals(ScreenSizeClass.EXPANDED, landscapeTablet.sizeClass)
        assertTrue(landscapeTablet.isExpandedOrLarger)
        assertFalse(landscapeTablet.isDesktop)
        assertEquals(2, landscapeTablet.listColumns)

        val androidLaptop = AdaptiveLayoutInfo.fromDimensions(1280.dp, 800.dp)
        assertEquals(ScreenSizeClass.DESKTOP, androidLaptop.sizeClass)
        assertTrue(androidLaptop.isDesktop)
        assertTrue(androidLaptop.isExpandedOrLarger)
        assertEquals(24.dp, androidLaptop.horizontalPadding)
    }
}
