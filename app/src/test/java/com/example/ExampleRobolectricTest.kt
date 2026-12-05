package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `app name and existing firestore database id match configuration`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Turbo X Admin", context.getString(R.string.app_name))
        assertEquals(
            "ai-studio-android-turbogam-f7584a26-37d4-4cb3-89c7-56ad1b991db4",
            context.getString(R.string.firestore_database_id),
        )
    }
}
