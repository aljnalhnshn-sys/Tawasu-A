package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.FirebaseConfigInspector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read localized app name from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("تواصل", appName)
  }

  @Test
  fun `firebase config inspector detects provisioned google services and database id`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val status = FirebaseConfigInspector.inspect(context)
    assertTrue(status.isConfigured)
    assertTrue(status.hasFirestoreDatabaseId)
  }
}
