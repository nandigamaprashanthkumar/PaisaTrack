package com.prashanth.paisatrack

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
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

    val ctx = androidx.compose.ui.platform.LocalContext.current
    var hasPermission by remember { mutableStateOf(hasSmsPermissions(ctx)) }

    val launcher = androidx.activity.compose.rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        hasPermission = result.values.all { it }
        if (hasPermission) vm.importInbox()
    }

    // On first entry with permission already granted, do a silent re-scan.
    LaunchedEffect(hasPermission) {
        if (hasPermission && recent.isEmpty()) vm.importInbox()
    }

    if (!hasPermission) {
        PermissionGate(onGrant = {
            launcher.launch(arrayOf(Manifest.permission.READ_SMS, Manifest.permission.RECEIVE_SMS))
        })
    } else {
        DashboardScreen(
            state = dashboard,
            recent = recent,
            importing = importing,
            onImport = { vm.importInbox() },
            onClear = { vm.clearAll() }
        )
    }
}

@Composable
private fun PermissionGate(onGrant: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            "PaisaTrack",
            fontSize = 30.sp,
            fontWeight = androidx.compose.ui.text.font.FontWeight.Black,
            color = androidx.compose.ui.graphics.Color(0xFF00897B)
        )
        Spacer(Modifier.height(12.dp))
        Text(
            "To track your money automatically, PaisaTrack needs permission to read your " +
                "bank and UPI SMS. Your messages are parsed on your phone only — nothing is " +
                "uploaded anywhere.",
            fontSize = 15.sp
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = onGrant) { Text("Grant SMS access") }
    }
}

private fun hasSmsPermissions(ctx: android.content.Context): Boolean {
    val read = ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_SMS)
    val recv = ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECEIVE_SMS)
    return read == PackageManager.PERMISSION_GRANTED && recv == PackageManager.PERMISSION_GRANTED
}
