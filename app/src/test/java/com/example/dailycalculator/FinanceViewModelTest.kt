package com.example.dailycalculator

import android.app.Application
import org.junit.Assert.assertNotNull
import org.junit.Test

class FinanceViewModelTest {
    /** `by viewModels()` looks up this exact signature; without it the app crashes on launch. */
    @Test fun hasConstructorRequiredByDefaultFactory() {
        assertNotNull(FinanceViewModel::class.java.getConstructor(Application::class.java))
    }
}
