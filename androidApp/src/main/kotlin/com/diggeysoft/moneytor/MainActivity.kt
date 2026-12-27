package com.diggeysoft.moneytor

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview

class MainActivity : ComponentActivity() {
    private val moneytorApp: MoneytorApplication
        get() = application as MoneytorApplication

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        moneytorApp.authGateway.attachActivity(this)

        setContent {
            App(dependencies = moneytorApp.dependencies)
        }
    }

    override fun onResume() {
        super.onResume()
        moneytorApp.authGateway.attachActivity(this)
        moneytorApp.autoCaptureGateway.refreshPermissionStatus()
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isFinishing) {
            moneytorApp.authGateway.attachActivity(null)
        }
    }
}

@Preview
@Composable
fun AppAndroidPreview() {
    App()
}
