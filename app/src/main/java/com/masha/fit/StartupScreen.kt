package com.masha.fit

import android.content.Intent
import android.os.Bundle
import android.os.CountDownTimer
import androidx.appcompat.app.AppCompatActivity

class StartupScreen : AppCompatActivity() {

    private var timer: CountDownTimer? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        setContentView(R.layout.activity_splash)

        // ТАЙМЕР 2-3 секунды и переход
        if (timer == null) {
            timer = object : CountDownTimer(2_000, 100) {
                override fun onTick(p0: Long) = Unit

                override fun onFinish() {
                    openMainActivity()
                }
            }.start()
        }
    }

    private fun openMainActivity() {
        startActivity(Intent(this@StartupScreen, MainActivity::class.java))
        finish()
    }

    override fun onDestroy() {
        super.onDestroy()
        timer?.cancel()
    }
}