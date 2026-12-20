package com.prashanth.paisatrack

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import com.prashanth.paisatrack.ui.DashboardScreen
import com.prashanth.paisatrack.ui.theme.PaisaTrackTheme
import com.prashanth.paisatrack.vm.MainViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            PaisaTrackTheme {
                Surface(Modifier.fillMaxSize()) { Root() }
            }
        }
    }
}

@Composable
private fun Root() {
    val vm: MainViewModel = viewModel()
    val dashboard by vm.dashboard.collectAsState()
    val recent by vm.recent.collectAsState()
    val importing by vm.importing.collectAsState()
    val status by vm.status.collectAsState()

    val ctx = LocalContext.current
    val activity = ctx as? Activity
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasPermission by remember { mutableStateOf(hasSmsPermissions(ctx)) }
    var permanentlyDenied by remember { mutableStateOf(false) }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val granted = result.values.isNotEmpty() && result.values.all { it }
        hasPermission = granted
        if (granted) {
            permanentlyDenied = false
            vm.importInbox(force = true)
        } else if (activity != null) {
            // If Android will no longer show the dialog, the user must enable it in Settings.
            val canAskAgain =
                ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.READ_SMS)
            permanentlyDenied = !canAskAgain
        }
    }

    // Re-check permission every time the screen resumes — this is what fixes the
    // "I granted it but the button does nothing" case (e.g. granting via Settings,
    // or returning after the system dialog).
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val granted = hasSmsPermissions(ctx)
                hasPermission = granted
                if (granted) {
                    permanentlyDenied = false
                    vm.importInbox()   // skips itself if already scanned
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    if (!hasPermission) {
        PermissionGate(
            permanentlyDenied = permanentlyDenied,
            onGrant = {
                launcher.launch(arrayOf(Manifest.permission.READ_SMS, Manifest.permission.RECEIVE_SMS))
            },
            onOpenSettings = { openAppSettings(ctx) }
        )
    } else {
        DashboardScreen(
            state = dashboard,
            recent = recent,
            importing = importing,
            status = status,
            onImport = { vm.importInbox(force = true) },
            onClear = { vm.clearAll() }
        )
    }
}

@Composable
private fun PermissionGate(
    permanentlyDenied: Boolean,
    onGrant: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Column(
        Modifier.fillMaxSize().padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("PaisaTrack", fontSize = 30.sp, fontWeight = FontWeight.Black, color = Color(0xFF00897B))
        Spacer(Modifier.height(12.dp))
        Text(
            "To track your money automatically, PaisaTrack needs permission to read your " +
                "bank and UPI SMS. Your messages are parsed on your phone only — nothing is " +
                "uploaded anywhere.",
            fontSize = 15.sp, textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(24.dp))
        if (!permanentlyDenied) {
            Button(onClick = onGrant) { Text("Grant SMS access") }
        } else {
            Text(
                "SMS access is turned off. Please enable it in Settings:\n" +
                    "Permissions → SMS → Allow.",
                fontSize = 14.sp, textAlign = TextAlign.Center, color = Color(0xFFC62828)
            )
            Spacer(Modifier.height(16.dp))
            Button(onClick = onOpenSettings) { Text("Open app settings") }
        }
    }
}

private fun hasSmsPermissions(ctx: Context): Boolean {
    val read = ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_SMS)
    val recv = ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECEIVE_SMS)
    return read == PackageManager.PERMISSION_GRANTED && recv == PackageManager.PERMISSION_GRANTED
}

private fun openAppSettings(ctx: Context) {
    val intent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.fromParts("package", ctx.packageName, null)
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    ctx.startActivity(intent)
}
