package com.spyderrex.sigilwild

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.spyderrex.sigilwild.ui.App
import com.spyderrex.sigilwild.ui.CrashLog
import com.spyderrex.sigilwild.ui.GameVM
import com.spyderrex.sigilwild.ui.Menu
import com.spyderrex.sigilwild.ui.Screen
import com.spyderrex.sigilwild.ui.SigilTheme

class MainActivity : ComponentActivity() {
    private val vm: GameVM by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        CrashLog.install(applicationContext)
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        // immersive full screen
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).let {
            it.hide(WindowInsetsCompat.Type.systemBars())
            it.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        setContent {
            SigilTheme {
                BackHandler(enabled = vm.screen != Screen.TITLE || vm.menu != Menu.NONE || vm.titlePage > 0) {
                    when {
                        vm.reading != null -> vm.closeReading()
                        vm.dialog != null -> vm.leaveDialog()
                        vm.board != null -> vm.post { it.wits.close() }
                        vm.chestOpen -> vm.closeChest()
                        vm.menu == Menu.HELP && vm.game == null -> vm.closeMenu()
                        vm.menu != Menu.NONE -> vm.closeMenu()
                        vm.wheel -> vm.closeWheel()
                        vm.unfolded != null -> vm.unfolded = null
                        vm.screen == Screen.PLAY -> vm.openMenu(Menu.SETTINGS)
                        vm.screen == Screen.CREATE && !vm.createForExisting -> vm.screen = Screen.TITLE
                        vm.screen == Screen.TITLE -> vm.titlePage = 0
                        else -> {}
                    }
                }
                App(vm)
            }
        }
    }

    override fun onPause() {
        super.onPause()
        if (vm.screen == Screen.PLAY) vm.saveNow()
        vm.putDown()
        vm.audio.pause()
    }

    override fun onResume() {
        super.onResume()
        vm.audio.resume()
        vm.pickedUp()
    }
}
