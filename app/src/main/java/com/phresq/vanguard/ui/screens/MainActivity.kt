package com.phresq.vanguard.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.phresq.vanguard.data.db.AppDatabase
import com.phresq.vanguard.data.geo.BarangayRepository
import com.phresq.vanguard.data.emergency.EmergencyContacts
import com.phresq.vanguard.data.emergency.IntegrityChecker
import com.phresq.vanguard.data.emergency.SosController
import com.phresq.vanguard.data.emergency.VoiceNoteRecorder
import com.phresq.vanguard.data.emergency.WeatherCache
import com.phresq.vanguard.data.emergency.StealthController
import com.phresq.vanguard.data.emergency.GpsStore
import com.phresq.vanguard.data.emergency.QrCard
import com.phresq.vanguard.data.mesh.MeshForegroundService
import com.phresq.vanguard.data.security.SecureVaultManager
import com.phresq.vanguard.data.spatial.SpatialEngine
import com.phresq.vanguard.ui.components.PhilippineFlagWaveHeader
import com.phresq.vanguard.ui.components.OfflineMapCanvas
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.security.MessageDigest

private const val KEY_REAL_PIN = "real_pin_hash"
private const val KEY_DURESS_PIN = "duress_pin_hash"
private const val KEY_FONT_SCALE = "font_scale"

class MainActivity : ComponentActivity() {
    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { granted -> if (granted.values.all { it }) startMesh() }

    companion object {
        private const val PREF = "ph_resq_preferences"
        private const val KEY_CONSENT = "consent_accepted"
        private const val KEY_DECLINED = "consent_declined"
        private const val KEY_CONTRAST = "high_contrast"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences(PREF, Context.MODE_PRIVATE)
        val spatial = SpatialEngine()

        setContent {
            var consent by remember { mutableStateOf(prefs.getBoolean(KEY_CONSENT, false)) }
            var declined by remember { mutableStateOf(prefs.getBoolean(KEY_DECLINED, false)) }
            var highContrast by remember { mutableStateOf(prefs.getBoolean(KEY_CONTRAST, false)) }
    var fontScale by remember { mutableFloatStateOf(prefs.getFloat(KEY_FONT_SCALE, 1f)) }
            val ctx = LocalContext.current
            val sos = remember { SosController(ctx) }

            MaterialTheme(colorScheme = darkColorScheme(
                background = if (highContrast) Color.Black else Color(0xFF0A0A0A),
                surface = Color(0xFF1A1A1A), primary = Color(0xFFCE1126), secondary = Color(0xFF0038A3),
            )) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    when {
                        declined -> LockoutScreen()
                        !consent -> ConsentScreen(
                            onAccept = {
                                prefs.edit().putBoolean(KEY_CONSENT, true).apply()
                                consent = true; requestPermissions()
                            },
                            onDecline = {
                                prefs.edit().putBoolean(KEY_DECLINED, true).apply()
                                declined = true
                            },
                        )
                        else -> Dashboard(
                            ctx = ctx, prefs = prefs, spatial = spatial, sos = sos,
                            highContrast = highContrast, fontScale = fontScale,
                            onFontScale = { v -> fontScale = v; prefs.edit().putFloat(KEY_FONT_SCALE, v).apply() },
                            onContrast = { v -> highContrast = v; prefs.edit().putBoolean(KEY_CONTRAST, v).apply() },
                        )
                    }
                }
            }
        }
    }

    private fun requestPermissions() {
        val p = mutableListOf(
            Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.SEND_SMS, Manifest.permission.RECORD_AUDIO,
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) p.addAll(listOf(
            Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_ADVERTISE,
            Manifest.permission.BLUETOOTH_CONNECT,
        ))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) p.add(Manifest.permission.POST_NOTIFICATIONS)
        val missing = p.filter { ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isNotEmpty()) permissionLauncher.launch(missing.toTypedArray()) else startMesh()
    }

    private fun startMesh() {
        val i = Intent(this, MeshForegroundService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(i) else startService(i)
    }
}

@Composable
fun ConsentScreen(onAccept: () -> Unit, onDecline: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(24.dp), Arrangement.Center, Alignment.CenterHorizontally) {
        PhilippineFlagWaveHeader()
        Spacer(Modifier.height(20.dp))
        Text("PH-RESQ VANGUARD 2026", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Color(0xFFFFCD116))
        Spacer(Modifier.height(16.dp))
        Text("RA 10173 Data Privacy Act Notice:\n\nAng app na ito ay gumagana nang offline sa pamamagitan ng local Bluetooth mesh. Ang Medical ID at emergency keys ay naka-encrypt sa device. Sa pag-tanggap, sumasang-ayon ka sa local emergency relay routing.",
            fontSize = 14.sp, color = Color.White)
        Spacer(Modifier.height(28.dp))
        Button(onClick = onAccept, Modifier.fillMaxWidth().height(56.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0038A3))) {
            Text("TANGGAPIN / ACCEPT", fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
        OutlinedButton(onClick = onDecline, Modifier.fillMaxWidth().height(56.dp)) {
            Text("TANGGI / DECLINE & EXIT", color = Color(0xFFCE1126))
        }
    }
}

@Composable
fun LockoutScreen() {
    Box(Modifier.fillMaxSize().background(Color.Black), Alignment.Center) {
        Text("Access Denied. Consent is mandatory for PH-ResQ emergency operations.",
            color = Color(0xFFCE1126), fontSize = 18.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun Dashboard(
    ctx: Context, prefs: android.content.SharedPreferences, spatial: SpatialEngine,
    sos: SosController, highContrast: Boolean, onContrast: (Boolean) -> Unit,
    fontScale: Float, onFontScale: (Float) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var sosActive by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("🟢 P2P MESH STANDBY") }
    var progress by remember { mutableFloatStateOf(0f) }
    var holding by remember { mutableStateOf(false) }
    var contacts by remember { mutableStateOf(EmergencyContacts.get(ctx)) }
    var newContact by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<com.phresq.vanguard.data.geo.BarangayRepository.Barangay>>(emptyList()) }
    var pinInput by remember { mutableStateOf("") }
    var pinStatus by remember { mutableStateOf("") }
    var voiceStatus by remember { mutableStateOf("") }
    var integrity by remember { mutableStateOf("checking…") }
    var barangayCount by remember { mutableStateOf(0) }
    var showMap by remember { mutableStateOf(false) }
    var pagasa by remember { mutableStateOf(WeatherCache.cached(ctx)) }
    val stealth = remember { StealthController(ctx) }
    var stealthStatus by remember { mutableStateOf(if (stealth.isActive) "🤫 ACTIVE" else "off") }
    var gpsInfo by remember { mutableStateOf(GpsStore.link(ctx)) }
    var qrText by remember { mutableStateOf("") }
    var qrBitmap by remember { mutableStateOf<android.graphics.Bitmap?>(null) }

    LaunchedEffect(Unit) {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            spatial.prime(ctx.applicationContext)
            integrity = IntegrityChecker.check(ctx)
            barangayCount = com.phresq.vanguard.data.db.AppDatabase.get(ctx).barangayCount()
        }
    }
    LaunchedEffect(holding) {
        if (holding) {
            for (i in 1..20) { delay(100); progress = i / 20f; if (!holding) break }
            if (holding && progress >= 1f) {
                status = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { sos.activate() }
                sosActive = true; holding = false; progress = 0f
                try {
                    (ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator)?.vibrate(
                        VibrationEffect.createOneShot(500, VibrationEffect.DEFAULT_AMPLITUDE))
                } catch (_: Exception) {}
            }
        } else progress = 0f
    }

    LazyColumn(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            PhilippineFlagWaveHeader()
            Text(if (sosActive) "🚨 SOS ACTIVE" else "🟢 MESH STANDBY",
                fontSize = (18 * fontScale).sp, fontWeight = FontWeight.Bold,
                color = if (sosActive) Color(0xFFFF5252) else Color(0xFF00FF88))
            Text(status, fontSize = (11 * fontScale).sp, color = Color.LightGray)
            Text("Barangay database: $barangayCount entries | Integrity: $integrity", fontSize = (10 * fontScale).sp, color = Color.Gray)
        }
        item {
            Card(
                Modifier.fillMaxWidth().height(120.dp)
                    .pointerInput(Unit) {
                        detectTapGestures(onPress = {
                            if (!sosActive) {
                                holding = true
                                tryAwaitRelease()
                                holding = false
                            }
                        })
                    },
                colors = CardDefaults.cardColors(containerColor = if (sosActive) Color.DarkGray else Color(0xFFCE1126)),
            ) {
                Box(Modifier.fillMaxSize(), Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(if (sosActive) "CANCEL SOS" else "PANIC SOS / SAKLOLO", fontSize = (22 * fontScale).sp,
                            fontWeight = FontWeight.Bold, color = Color.White)
                        Text(if (holding) "Hold… ${(progress * 100).toInt()}%" else "Hold 2 seconds to send", fontSize = (11 * fontScale).sp, color = Color.White)
                        LinearProgressIndicator(progress = { progress }, Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                            color = Color(0xFFFFCD116))
                    }
                }
            }
            if (sosActive) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { status = sos.checkIn() }, Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0038A3))) { Text("✅ LIGTAS AKO") }
                    Button(onClick = { sos.deactivate(); sosActive = false; status = "SOS cancelled" }, Modifier.weight(1f)) {
                        Text("■ CANCEL")
                    }
                }
            }
        }
        item {
            OutlinedButton(onClick = { onContrast(!highContrast) }, Modifier.fillMaxWidth()) {
                Text("${if (highContrast) "●" else "○"} HIGH-CONTRAST ACCESSIBILITY MODE (PWD/senior)")
            }
        }
        item {
            Text("FONT SIZE (accessibility)", fontWeight = FontWeight.Bold, color = Color(0xFFFFCD116))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(1f, 1.25f, 1.5f).forEach { v ->
                    Button(onClick = { onFontScale(v) }, Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = if (fontScale == v) Color(0xFF0038A3) else Color.DarkGray)) {
                        Text("${(v * 100).toInt()}%")
                    }
                }
            }
        }
        item {
            Text("EMERGENCY CONTACTS (${contacts.size}/10)", fontWeight = FontWeight.Bold, color = Color(0xFFFFCD116))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(newContact, { newContact = it }, label = { Text("0912…") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.weight(1f), singleLine = true)
                Button(onClick = {
                    if (EmergencyContacts.add(ctx, newContact)) { contacts = EmergencyContacts.get(ctx); newContact = "" }
                }) { Text("ADD") }
            }
            contacts.forEach { n ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("📞 $n", Modifier.weight(1f), fontSize = (12 * fontScale).sp)
                    Text("REMOVE", color = Color(0xFFFF7B7B), fontSize = (10 * fontScale).sp,
                        modifier = Modifier.pointerInput(Unit) { detectTapGestures(onTap = {
                            EmergencyContacts.remove(ctx, n); contacts = EmergencyContacts.get(ctx)
                        }) })
                }
            }
        }
        item {
            Text("OFFLINE BARANGAY DIRECTORY (42,026)", fontWeight = FontWeight.Bold, color = Color(0xFFFFCD116))
            OutlinedTextField(query, { v -> query = v; scope.launch {
                    kotlinx.coroutines.delay(250)
                    results = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { BarangayRepository.search(v) }
                } },
                label = { Text("Hanapin ang barangay / bayan / lalawigan") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            results.take(10).forEach { b ->
                Text("• ${b.name}, ${b.municipality}, ${b.province} (${b.region})", fontSize = (10 * fontScale).sp, color = Color.LightGray)
            }
        }
        item {
            OutlinedButton(onClick = { showMap = !showMap }, Modifier.fillMaxWidth()) {
                Text("${if (showMap) "HIDE" else "SHOW"} OFFLINE VECTOR MAP (1,485 municipalities)")
            }
            if (showMap) OfflineMapCanvas(ctx)
        }
        item {
            Text("PAGASA LIVE FEED + SIGNALS", fontWeight = FontWeight.Bold, color = Color(0xFFFFCD116))
            Button(onClick = { scope.launch { pagasa = WeatherCache.refresh(ctx) } },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0038A3))) {
                Text("↻ REFRESH LIVE ADVISORY")
            }
            Text(pagasa.take(400), fontSize = (10 * fontScale).sp, color = Color.LightGray)
            WeatherCache.signals.forEach { Text("• $it", fontSize = (10 * fontScale).sp, color = Color.LightGray) }
            WeatherCache.hotlines.forEach { (n, label) -> Text("$n — $label", fontSize = (11 * fontScale).sp, color = Color.White) }
        }
        item {
            Text("STEALTH AUDIO MUTE + GPS FALLBACK", fontWeight = FontWeight.Bold, color = Color(0xFFFFCD116))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { stealthStatus = stealth.muteNow() },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4A1A1A))) { Text("🤫 MUTE ALL") }
                Button(onClick = { stealthStatus = stealth.restore() }) { Text("🔊 RESTORE") }
                Button(onClick = { gpsInfo = GpsStore.link(ctx) }) { Text("SAVE GPS") }
            }
            Text("Stealth: $stealthStatus | Last GPS: $gpsInfo", fontSize = (10 * fontScale).sp, color = Color.LightGray)
        }
        item {
            Text("OFFLINE QR MEDICAL CARD", fontWeight = FontWeight.Bold, color = Color(0xFFFFCD116))
            var qrName by remember { mutableStateOf("") }
            var qrBlood by remember { mutableStateOf("") }
            OutlinedTextField(qrName, { qrName = it }, label = { Text("Name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(qrBlood, { qrBlood = it }, label = { Text("Blood type / allergies") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            Button(onClick = {
                val payload = QrCard.medicalPayload(qrName, qrBlood, "none", "none", EmergencyContacts.get(ctx).firstOrNull() ?: "911")
                scope.launch {
                    qrBitmap = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { QrCard.encode(payload) }
                    qrText = if (qrBitmap != null) "QR card ready for $qrName (offline, no cloud)" else "QR failed"
                }
            }) { Text("GENERATE QR CARD") }
            Text(qrText, fontSize = (10 * fontScale).sp, color = Color.LightGray)
        }
        item {
            val recorder = remember { VoiceNoteRecorder(ctx) }
            Text("OFFLINE VOICE SOS NOTE (10s, encrypted)", fontWeight = FontWeight.Bold, color = Color(0xFFFFCD116))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { voiceStatus = if (recorder.start()) "Recording…" else "Mic unavailable" },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0038A3))) { Text("🎙 RECORD") }
                Button(onClick = { scope.launch { delay(10_000); voiceStatus = recorder.stop().second } }) { Text("■ STOP (10s)") }
            }
            Text(voiceStatus, fontSize = (10 * fontScale).sp, color = Color.Gray)
        }
        item {
            Text("DURESS PIN / PANIC WIPE", fontWeight = FontWeight.Bold, color = Color(0xFFFFCD116))
            var real by remember { mutableStateOf(prefs.getString(KEY_REAL_PIN, "") ?: "") }
            var duress by remember { mutableStateOf(prefs.getString(KEY_DURESS_PIN, "") ?: "") }
            OutlinedTextField(pinInput, { pinInput = it }, label = { Text("PIN") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    com.phresq.vanguard.data.security.PinVault.set(ctx, "real", pinInput)
                    real = "set"
                    pinStatus = "Master PIN set (PBKDF2 + salt)"
                }) { Text("SET MASTER") }
                Button(onClick = {
                    com.phresq.vanguard.data.security.PinVault.set(ctx, "duress", pinInput)
                    duress = "set"
                    pinStatus = "Duress PIN set (silent SOS + dummy vault)"
                }) { Text("SET DURESS") }
                Button(onClick = {
                    val r = sos.evaluatePin(pinInput)
                    pinStatus = when (r) {
                        SosController.PinResult.OK -> "Vault opened"
                        SosController.PinResult.DURESS -> "Vault opened" // dummy vault + silent SOS
                        SosController.PinResult.DENIED -> "Incorrect PIN"
                        SosController.PinResult.NEED_SETUP -> "Set a master PIN first"
                    }
                }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6A1B1B))) { Text("UNLOCK") }
            }
            Text(pinStatus, fontSize = (10 * fontScale).sp, color = Color.Gray)
        }
    }
}

private fun sha(s: String): String = MessageDigest.getInstance("SHA-256")
    .digest(s.toByteArray()).joinToString("") { "%02x".format(it) }
