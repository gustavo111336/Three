package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.auth.LocalAccountManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Três da Manhã na Mãe", appName)
  }

  @Test
  fun `localAccountManager register login and logout work`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val manager = LocalAccountManager.getInstance(context)
    manager.logout()

    val reg = manager.registerAccount("Jogador03", "segredo123", "segredo123")
    assertTrue(reg.isSuccess)
    assertEquals("Jogador03", manager.activeSession.value?.username)

    val duplicate = manager.registerAccount("jogador03", "outra123", "outra123")
    assertTrue(duplicate.isFailure)

    manager.logout()
    assertNull(manager.activeSession.value)

    val wrongPass = manager.loginAccount("Jogador03", "errada")
    assertTrue(wrongPass.isFailure)

    val okLogin = manager.loginAccount("jogador03", "segredo123")
    assertTrue(okLogin.isSuccess)
    assertNotNull(manager.activeSession.value)
  }
}
