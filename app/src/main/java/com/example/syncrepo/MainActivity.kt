package com.example.syncrepo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.syncrepo.ui.theme.SyncRepoTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SyncRepoTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    SyncRepoApp(modifier = Modifier.padding(innerPadding))
                }
            }
        }
    }
}

@Composable
fun SyncRepoApp(modifier: Modifier = Modifier) {
    val syncGatewayUrl = "ws://localhost:4984/syncrepo"

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(4.dp)
    ) {
        Text(
            text = "Order Sync Test",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )

        // Three instances in a row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            SyncInstance(
                instanceId = "1",
                syncGatewayUrl = syncGatewayUrl,
                modifier = Modifier.weight(1f)
            )

            SyncInstance(
                instanceId = "2",
                syncGatewayUrl = syncGatewayUrl,
                modifier = Modifier.weight(1f)
            )

            SyncInstance(
                instanceId = "3",
                syncGatewayUrl = syncGatewayUrl,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
