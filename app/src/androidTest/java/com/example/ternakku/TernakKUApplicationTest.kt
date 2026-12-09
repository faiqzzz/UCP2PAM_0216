package com.example.ternakku

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.ternakku.di.AppViewModelProvider
import com.example.ternakku.di.DefaultAppContainer
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TernakKUApplicationTest {

    @Test
    fun applicationContext_isTernakKUApplicationWithStableAppContainer() {
        val appContext = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
        assertTrue(
            "Expected TernakKUApplication from AndroidManifest",
            appContext is TernakKUApplication
        )

        val application = appContext as TernakKUApplication
        val firstRef = application.container
        val secondRef = application.container

        assertNotNull(firstRef)
        assertTrue(firstRef is DefaultAppContainer)
        assertSame(firstRef, secondRef)
        assertSame(firstRef.sessionManager, secondRef.sessionManager)
        assertSame(firstRef.authRepository, secondRef.authRepository)
        assertSame(firstRef.hewanRepository, secondRef.hewanRepository)

        val factory = AppViewModelProvider.createFactory(firstRef)
        assertNotNull(factory)
    }
}
