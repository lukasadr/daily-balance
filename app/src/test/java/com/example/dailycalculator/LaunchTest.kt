package com.example.dailycalculator

import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LaunchTest {
    @Test fun mainActivityStarts() {
        Robolectric.buildActivity(MainActivity::class.java).use { controller ->
            assertFalse(controller.setup().get().isFinishing)
        }
    }
}
