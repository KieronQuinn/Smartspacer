package com.kieronquinn.app.smartspacer.receivers

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.kieronquinn.app.smartspacer.utils.extensions.getShizukuInstallIntent
import com.kieronquinn.app.smartspacer.utils.extensions.getShizukuPackage
import com.kieronquinn.app.smartspacer.utils.extensions.isPackageInstalled

class StartShizukuActivity: AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val shizukuPackage = getShizukuPackage()
        val launchIntent = if(packageManager.isPackageInstalled(shizukuPackage)){
            packageManager.getLaunchIntentForPackage(shizukuPackage)
        }else{
            getShizukuInstallIntent()
        }?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        startActivity(launchIntent)
        finish()
    }

}