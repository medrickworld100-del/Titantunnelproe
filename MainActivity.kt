package com.titan.tunnelpro

import android.Manifest
import android.content.ClipboardManager
import android.content.Context
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Bg = Color(0xFF0A0A14)
private val Card = Color(0xFF14142A)
private val Cyan = Color(0xFF00E5FF)
private val Violet = Color(0xFF8A2BE2)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { TitanApp() }
    }
}

@Composable
fun TitanApp() {
    val ctx = LocalContext.current
    var profiles by remember { mutableStateOf(ProfileStore.all(ctx)) }
    var selectedId by remember { mutableStateOf(ProfileStore.selectedId(ctx)) }
    var showAdd by remember { mutableStateOf(false) }
    val state by TitanVpnService.state.collectAsState()
    val err by TitanVpnService.lastError.collectAsState()
    val selected = profiles.find { it.id == selectedId }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    val vpnLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == android.app.Activity.RESULT_OK) selected?.let { TitanVpnService.start(ctx, it.id) }
    }

    fun connect() {
        val p = selected ?: return
        val i = VpnService.prepare(ctx)
        if (i != null) vpnLauncher.launch(i) else TitanVpnService.start(ctx, p.id)
    }

    MaterialTheme(colorScheme = darkColorScheme(primary = Cyan, secondary = Violet, background = Bg, surface = Card)) {
        Surface(color = Bg, modifier = Modifier.fillMaxSize()) {
            Column(Modifier.systemBarsPadding().padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(painterResource(R.drawable.ic_titan_logo), null, Modifier.size(56.dp))
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("TITAN TUNNEL PRO", color = Cyan, fontSize = 20.sp, fontWeight = FontWeight.Black)
                        Text("Titan Security Admin", color = Color.Gray, fontSize = 12.sp)
                    }
                }
                Spacer(Modifier.height(24.dp))

                val on = state == VpnState.CONNECTED
                val busy = state == VpnState.CONNECTING
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Box(
                        Modifier.size(160.dp).clip(CircleShape)
                            .background(Brush.sweepGradient(listOf(Cyan, Violet, Cyan)))
                            .padding(4.dp).clip(CircleShape).background(Card)
                            .clickable(enabled = selected != null && !busy) {
                                if (on) TitanVpnService.stop(ctx) else connect()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            when { busy -> "CONNEXION…"; on -> "DÉCONNECTER"; else -> "CONNECTER" },
                            color = if (on) Cyan else Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    when {
                        state == VpnState.ERROR -> "Erreur : $err"
                        selected == null -> "Ajoute un profil avec le bouton +"
                        on -> "Connecté via ${selected.name}"
                        else -> "Profil : ${selected.name}"
                    },
                    color = if (state == VpnState.ERROR) Color(0xFFFF5252) else Color.LightGray,
                    modifier = Modifier.fillMaxWidth(), fontSize = 13.sp,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
                Spacer(Modifier.height(16.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Profils", color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    FilledIconButton(onClick = { showAdd = true }) { Icon(Icons.Default.Add, "Ajouter") }
                }
                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(profiles, key = { it.id }) { p ->
                        val sel = p.id == selectedId
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Card)
                                .border(if (sel) 2.dp else 0.dp, if (sel) Cyan else Color.Transparent, RoundedCornerShape(14.dp))
                                .clickable { selectedId = p.id; ProfileStore.select(ctx, p.id) }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(p.name, color = Color.White, fontWeight = FontWeight.SemiBold)
                                Text("${p.address}:${p.port}", color = Color.Gray, fontSize = 12.sp)
                            }
                            Text(p.mode.label, color = Violet, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            IconButton(onClick = {
                                ProfileStore.delete(ctx, p.id); profiles = ProfileStore.all(ctx)
                                if (selectedId == p.id) selectedId = ""
                            }) { Icon(Icons.Default.Delete, "Supprimer", tint = Color.Gray) }
                        }
                    }
                }
            }
        }
        if (showAdd) AddDialog(
            onDismiss = { showAdd = false },
            onSave = { p ->
                ProfileStore.add(ctx, p); profiles = ProfileStore.all(ctx); selectedId = p.id; showAdd = false
            }
        )
    }
}

@Composable
private fun Image(painter: androidx.compose.ui.graphics.painter.Painter, desc: String?, modifier: Modifier) =
    androidx.compose.foundation.Image(painter, desc, modifier)

@Composable
private fun Chips(options: List<String>, selected: String, onSelect: (String) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { o -> FilterChip(selected = o == selected, onClick = { onSelect(o) }, label = { Text(o) }) }
    }
}

@Composable
private fun F(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value, onValueChange = onChange, label = { Text(label) }, singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun AddDialog(onDismiss: () -> Unit, onSave: (Profile) -> Unit) {
    val ctx = LocalContext.current
    var link by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf(TunnelMode.VLESS) }
    var name by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var port by remember { mutableStateOf("443") }
    var secret by remember { mutableStateOf("") }
    var user by remember { mutableStateOf("") }
    var method by remember { mutableStateOf("aes-256-gcm") }
    var network by remember { mutableStateOf("tcp") }
    var security by remember { mutableStateOf("none") }
    var sni by remember { mutableStateOf("") }
    var path by remember { mutableStateOf("") }
    var host by remember { mutableStateOf("") }
    var peerKey by remember { mutableStateOf("") }
    var localAddr by remember { mutableStateOf("10.0.0.2/32") }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                if (address.isBlank()) { Toast.makeText(ctx, "Adresse requise", Toast.LENGTH_SHORT).show(); return@TextButton }
                onSave(Profile(
                    name = name.ifBlank { address }, mode = mode, address = address.trim(),
                    port = port.toIntOrNull() ?: 443, secret = secret, user = user, method = method,
                    network = network, security = security, sni = sni, path = path, host = host,
                    peerKey = peerKey, localAddr = localAddr
                ))
            }) { Text("Enregistrer") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
        title = { Text("Nouveau profil") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                F("Lien (vless:// vmess:// trojan:// ss:// ssh://…)", link) { link = it }
                Row {
                    TextButton(onClick = {
                        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        link = cm.primaryClip?.getItemAt(0)?.text?.toString().orEmpty()
                    }) { Text("Coller") }
                    TextButton(onClick = {
                        val p = LinkParser.parse(link)
                        if (p != null) onSave(p) else Toast.makeText(ctx, "Lien non reconnu", Toast.LENGTH_SHORT).show()
                    }) { Text("Importer le lien") }
                }
                HorizontalDivider()
                Text("Ou configuration manuelle", color = Color.Gray, fontSize = 12.sp)
                Chips(TunnelMode.values().map { it.label }, mode.label) { l -> mode = TunnelMode.values().first { it.label == l } }
                F("Nom", name) { name = it }
                F("Adresse / serveur", address) { address = it }
                F("Port", port) { port = it }
                when (mode) {
                    TunnelMode.WIREGUARD -> {
                        F("Clé privée", secret) { secret = it }
                        F("Clé publique du serveur", peerKey) { peerKey = it }
                        F("Adresse locale (ex: 10.0.0.2/32)", localAddr) { localAddr = it }
                    }
                    else -> {
                        if (mode == TunnelMode.SOCKS || mode == TunnelMode.HTTP || mode == TunnelMode.SSH)
                            F("Utilisateur", user) { user = it }
                        F(if (mode == TunnelMode.VLESS || mode == TunnelMode.VMESS) "UUID" else "Mot de passe", secret) { secret = it }
                        if (mode == TunnelMode.SHADOWSOCKS) F("Méthode", method) { method = it }
                        if (mode == TunnelMode.VLESS || mode == TunnelMode.VMESS || mode == TunnelMode.TROJAN) {
                            Text("Transport", color = Color.Gray, fontSize = 12.sp)
                            Chips(listOf("tcp", "ws", "grpc", "httpupgrade", "xhttp", "h2"), network) { network = it }
                            Text("Sécurité", color = Color.Gray, fontSize = 12.sp)
                            Chips(listOf("none", "tls", "reality"), security) { security = it }
                            F("SNI", sni) { sni = it }
                            F("Host", host) { host = it }
                            F("Path / serviceName", path) { path = it }
                        }
                    }
                }
            }
        }
    )
}
