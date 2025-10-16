package com.nama3138.testingkirimdatabluetooth

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nama3138.testingkirimdatabluetooth.ui.theme.TestingKirimDataBluetoothTheme
import kotlinx.coroutines.*
import java.io.IOException
import java.util.*

class MainActivity : ComponentActivity() {

    private val bluetoothAdapter: BluetoothAdapter? = BluetoothAdapter.getDefaultAdapter()
    private var btSocket: BluetoothSocket? = null
    private val uuid: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

    @SuppressLint("MissingPermission")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Minta izin runtime untuk Bluetooth
        val permissionLauncher = registerForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) { }

        permissionLauncher.launch(
            arrayOf(
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.ACCESS_FINE_LOCATION
            )
        )

        setContent {
            TestingKirimDataBluetoothTheme {
                var connected by remember { mutableStateOf(false) }
                var deviceName by remember { mutableStateOf("") }
                var selectedDevice by remember { mutableStateOf<BluetoothDevice?>(null) }
                var showDialog by remember { mutableStateOf(false) }
                var showDeviceList by remember { mutableStateOf(true) }

                var userId by remember { mutableStateOf("") }
                var adminId by remember { mutableStateOf("") }
                var response by remember { mutableStateOf("") }

                Surface(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            "Bluetooth Serial ke ESP32",
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Spacer(modifier = Modifier.height(16.dp))

                        // ===================== TAMPILAN SAAT BELUM TERKONEKSI =====================
                        if (!connected) {
                            if (showDeviceList) {
                                val pairedDevices =
                                    bluetoothAdapter?.bondedDevices?.toList() ?: emptyList()

                                Text(
                                    "Pilih perangkat Bluetooth:",
                                    style = MaterialTheme.typography.bodyLarge
                                )
                                Spacer(modifier = Modifier.height(10.dp))

                                if (pairedDevices.isEmpty()) {
                                    Text("Tidak ada perangkat yang sudah di-pair.")
                                } else {
                                    LazyColumn {
                                        items(pairedDevices) { device ->
                                            Card(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(5.dp)
                                                    .clickable {
                                                        selectedDevice = device
                                                        showDialog = true
                                                    },
                                                elevation = CardDefaults.cardElevation(4.dp)
                                            ) {
                                                Column(modifier = Modifier.padding(16.dp)) {
                                                    Text(text = device.name ?: "Tanpa Nama")
                                                    Text(
                                                        text = device.address,
                                                        style = MaterialTheme.typography.bodySmall
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // Dialog konfirmasi koneksi
                            if (showDialog && selectedDevice != null) {
                                AlertDialog(
                                    onDismissRequest = { showDialog = false },
                                    title = { Text("Konfirmasi Koneksi") },
                                    text = {
                                        Text("Apakah kamu ingin menghubungkan ke ${selectedDevice!!.name}?")
                                    },
                                    confirmButton = {
                                        TextButton(onClick = {
                                            showDialog = false
                                            showDeviceList = false
                                            connectToESP32(selectedDevice!!) { success, name ->
                                                connected = success
                                                deviceName = name
                                            }
                                        }) {
                                            Text("YA")
                                        }
                                    },
                                    dismissButton = {
                                        TextButton(onClick = { showDialog = false }) {
                                            Text("BATAL")
                                        }
                                    }
                                )
                            }
                        }

                        // ===================== TAMPILAN SAAT SUDAH TERKONEKSI =====================
                        else {
                            Text("Terhubung ke: $deviceName ✅", color = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.height(16.dp))

                            OutlinedTextField(
                                value = userId,
                                onValueChange = { userId = it },
                                label = { Text("USERID") }
                            )
                            Spacer(modifier = Modifier.height(8.dp))

                            OutlinedTextField(
                                value = adminId,
                                onValueChange = { adminId = it },
                                label = { Text("ADMINID") }
                            )

                            Spacer(modifier = Modifier.height(16.dp))

                            var showSendDialog by remember { mutableStateOf(false) }
                            var showResetDialog by remember { mutableStateOf(false) }

                            // Tombol Kirim Data
                            Button(onClick = { showSendDialog = true }) {
                                Text("Kirim ke ESP32")
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            // Tombol Reset Data ESP32
                            Button(
                                onClick = { showResetDialog = true },
                                colors = ButtonDefaults.buttonColors(MaterialTheme.colorScheme.error)
                            ) {
                                Text("Reset Data ESP32")
                            }

                            // Dialog konfirmasi pengiriman data
                            if (showSendDialog) {
                                AlertDialog(
                                    onDismissRequest = { showSendDialog = false },
                                    title = { Text("Konfirmasi Pengiriman") },
                                    text = {
                                        Text("Kirim data berikut ke ${deviceName}?\n\nUSERID: $userId\nADMINID: $adminId")
                                    },
                                    confirmButton = {
                                        TextButton(onClick = {
                                            showSendDialog = false
                                            sendData("{\"USERID\":\"$userId\",\"ADMINID\":\"$adminId\"}")
                                        }) {
                                            Text("KIRIM")
                                        }
                                    },
                                    dismissButton = {
                                        TextButton(onClick = { showSendDialog = false }) {
                                            Text("BATAL")
                                        }
                                    }
                                )
                            }

                            // Dialog konfirmasi reset
                            if (showResetDialog) {
                                AlertDialog(
                                    onDismissRequest = { showResetDialog = false },
                                    title = { Text("Konfirmasi Reset Data") },
                                    text = { Text("Apakah kamu yakin ingin menghapus semua data di ESP32?") },
                                    confirmButton = {
                                        TextButton(onClick = {
                                            showResetDialog = false
                                            sendData("{\"RESET\":true}")
                                        }) {
                                            Text("RESET")
                                        }
                                    },
                                    dismissButton = {
                                        TextButton(onClick = { showResetDialog = false }) {
                                            Text("BATAL")
                                        }
                                    }
                                )
                            }

                            Spacer(modifier = Modifier.height(16.dp))
                            Text("Respon: $response")

                            Spacer(modifier = Modifier.height(16.dp))
                            Button(onClick = {
                                try {
                                    btSocket?.close()
                                    connected = false
                                    showDeviceList = true
                                } catch (e: Exception) {
                                    e.printStackTrace()
                                }
                            }) {
                                Text("Putuskan Koneksi")
                            }
                        }
                    }
                }
            }
        }
    }

    // ==================== KONEKSI BLUETOOTH ====================
    @SuppressLint("MissingPermission")
    private fun connectToESP32(device: BluetoothDevice, callback: (Boolean, String) -> Unit) {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                btSocket = device.createRfcommSocketToServiceRecord(uuid)
                btSocket?.connect()
                withContext(Dispatchers.Main) {
                    callback(true, device.name)
                }
                readFromESP32()
            } catch (e: IOException) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    callback(false, "Gagal konek ke ${device.name}")
                }
            }
        }
    }

    // ==================== KIRIM DATA ====================
    private fun sendData(data: String) {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val finalData = "$data\n" // tambahkan newline di akhir
                btSocket?.outputStream?.write(finalData.toByteArray())
                btSocket?.outputStream?.flush()
            } catch (e: IOException) {
                e.printStackTrace()
            }
        }
    }


    // ==================== BACA DATA ====================
    private fun readFromESP32() {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val inputStream = btSocket?.inputStream
                val buffer = ByteArray(256)
                var bytes: Int
                while (true) {
                    bytes = inputStream?.read(buffer) ?: break
                    val message = String(buffer, 0, bytes)
                    println("Respon ESP32: $message")
                }
            } catch (e: IOException) {
                e.printStackTrace()
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        try {
            btSocket?.close()
        } catch (e: IOException) {
            e.printStackTrace()
        }
    }
}