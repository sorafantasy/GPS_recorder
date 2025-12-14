package com.example.gps_recorder

import android.Manifest
import android.content.pm.PackageManager
import android.location.Location
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.google.android.gms.location.*
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : ComponentActivity() {

    private lateinit var fusedClient: FusedLocationProviderClient
    private lateinit var locationCallback: LocationCallback

    private val records = mutableListOf<Location>()

    private val createDocumentLauncher = registerForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        uri?.let {
            writeCsvDataToUri(it)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        fusedClient = LocationServices.getFusedLocationProviderClient(this)
        setupLocationCallback()

        setContent {
            MaterialTheme {
                AppUI(
                    onStart = { checkPermissionAndStart() },
                    onStop = {
                        stopGPS()
                        saveCSV()
                    }
                )
            }
        }
    }

    // ---------- 權限處理 ----------
    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                startGPS()
            } else {
                Toast.makeText(this, "需要 GPS 權限", Toast.LENGTH_SHORT).show()
            }
        }

    private fun checkPermissionAndStart() {
        if (ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            startGPS()
        } else {
            permissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }

    // ---------- GPS ----------
    private fun setupLocationCallback() {
        locationCallback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                for (loc in result.locations) {
                    records.add(loc)
                    println("Lat=${loc.latitude}, Lon=${loc.longitude}")
                }
            }
        }
    }

    private fun startGPS() {
        records.clear() // Clear previous records before starting a new session
        val request = LocationRequest.Builder(
            Priority.PRIORITY_HIGH_ACCURACY,
            1000L // 1 秒（實際 GPS 極限）
        ).build()

        if (ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            fusedClient.requestLocationUpdates(
                request,
                locationCallback,
                mainLooper
            )
            Toast.makeText(this, "開始紀錄", Toast.LENGTH_SHORT).show()
        }
    }

    private fun stopGPS() {
        fusedClient.removeLocationUpdates(locationCallback)
        Toast.makeText(this, "停止紀錄", Toast.LENGTH_SHORT).show()
    }

    private fun saveCSV() {
        // Launch the file picker
        createDocumentLauncher.launch("gps_records.csv")
    }

    private fun bearingToCardinalDirection(bearing: Float): String {
        return when {
            bearing >= 337.5 || bearing < 22.5 -> "N"
            bearing >= 22.5 && bearing < 67.5 -> "NE"
            bearing >= 67.5 && bearing < 112.5 -> "E"
            bearing >= 112.5 && bearing < 157.5 -> "SE"
            bearing >= 157.5 && bearing < 202.5 -> "S"
            bearing >= 202.5 && bearing < 247.5 -> "SW"
            bearing >= 247.5 && bearing < 292.5 -> "W"
            bearing >= 292.5 && bearing < 337.5 -> "NW"
            else -> "-"
        }
    }

    private fun writeCsvDataToUri(uri: Uri) {
        val sdf = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
        try {
            contentResolver.openOutputStream(uri)?.use { outputStream ->
                outputStream.writer().use { writer ->
                    writer.append("Latitude,Longitude,Timestamp,Bearing\n")
                    for (location in records) {
                        val formattedTime = sdf.format(Date(location.time))
                        val bearingStr = if (location.hasBearing()) {
                            bearingToCardinalDirection(location.bearing)
                        } else {
                            "-"
                        }
                        writer.append("${location.latitude},${location.longitude},$formattedTime,$bearingStr\n")
                    }
                }
            }
            Toast.makeText(this, "CSV saved successfully", Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            Toast.makeText(this, "Error saving CSV", Toast.LENGTH_SHORT).show()
            e.printStackTrace()
        }
    }
}


@Composable
fun AppUI(
    onStart: () -> Unit,
    onStop: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        Button(
            onClick = onStart,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("開始紀錄 GPS")
        }

        Spacer(modifier = Modifier.height(16.dp))

        Button(
            onClick = onStop,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("停止並存成 CSV")
        }
    }
}
