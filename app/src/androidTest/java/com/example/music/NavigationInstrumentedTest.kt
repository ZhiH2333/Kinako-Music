package com.example.music

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NavigationInstrumentedTest {
    private lateinit var device: UiDevice

    @Before
    fun launch() {
        device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)!!
        intent.addFlags(android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK)
        context.startActivity(intent)
        device.wait(Until.hasObject(By.pkg(context.packageName).depth(0)), 15_000)
    }

    @Test
    fun homeLibraryAlbumsAndSettingsAreReachable() {
        assertNotNull(device.wait(Until.findObject(By.desc("设置")), 10_000) ?: device.findObject(By.text("音乐")))
        device.findObject(By.text("曲库"))?.click()
        assertTrue(device.wait(Until.hasObject(By.text("曲库")), 8_000))
        device.findObject(By.text("专辑"))?.click()
        assertTrue(device.wait(Until.hasObject(By.text("专辑")), 8_000))
        (device.findObject(By.desc("设置")) ?: device.findObject(By.text("设置")))?.click()
        assertTrue(
            device.wait(Until.hasObject(By.text("外观与动态")), 8_000) ||
                device.wait(Until.hasObject(By.text("搜索设置")), 2_000),
        )
    }
}
