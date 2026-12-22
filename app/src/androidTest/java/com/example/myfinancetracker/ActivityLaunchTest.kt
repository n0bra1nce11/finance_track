package com.example.myfinancetracker

import android.content.Intent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ActivityLaunchTest {

    /**
     * With the fragment version that androidx.biometric brings in by itself, both calls throw
     * "Can only use lower 16 bits for requestCode". That broke the mic, permission prompts and
     * file pickers all at once.
     */
    @Test
    fun activityCanLaunchForResultAndRequestPermissions() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val registry = activity.activityResultRegistry
                registry.register("test-permission", ActivityResultContracts.RequestPermission()) {}
                    .launch(android.Manifest.permission.RECEIVE_SMS)
                registry.register("test-activity", ActivityResultContracts.StartActivityForResult()) {}
                    .launch(Intent(android.provider.Settings.ACTION_SETTINGS))
            }
        }
    }
}
