package com.esp32hub.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.esp32hub.app.model.DeviceType
import com.esp32hub.app.model.EndpointPreset
import com.esp32hub.app.model.Esp32Device
import com.esp32hub.app.network.Esp32Client
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeviceEditorDialog(
    initialDevice: Esp32Device?,
    timeoutMs: Int,
    onDismiss: () -> Unit,
    onSave: (Esp32Device) -> Unit,
    onDelete: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf(initialDevice?.name ?: "") }
    var room by remember { mutableStateOf(initialDevice?.room ?: "") }
    var host by remember { mutableStateOf(initialDevice?.host ?: "") }
    var configPath by remember { mutableStateOf(initialDevice?.configPath ?: "/") }
    var type by remember { mutableStateOf(initialDevice?.type ?: DeviceType.LIGHT) }
    var preset by remember { mutableStateOf(initialDevice?.preset ?: EndpointPreset.V1_STATE) }

    var statusPath by remember { mutableStateOf(initialDevice?.statusPath ?: "/api/v1/state") }
    var powerMethod by remember { mutableStateOf(initialDevice?.powerMethod ?: "PATCH") }
    var onPath by remember { mutableStateOf(initialDevice?.onPath ?: "/api/v1/state") }
    var offPath by remember { mutableStateOf(initialDevice?.offPath ?: "/api/v1/state") }
    var onBody by remember { mutableStateOf(initialDevice?.onBody ?: """{"power":true}""") }
    var offBody by remember { mutableStateOf(initialDevice?.offBody ?: """{"power":false}""") }

    var typeExpanded by remember { mutableStateOf(false) }
    var presetExpanded by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf<String?>(null) }

    fun buildDraft(): Esp32Device = Esp32Device(
        id = initialDevice?.id ?: "esp32-${System.currentTimeMillis()}",
        name = name.trim(),
        room = room.trim(),
        host = host.trim(),
        type = type,
        configPath = configPath.trim().ifEmpty { "/" },
        preset = preset,
        statusPath = statusPath.trim().ifEmpty { "/api/v1/state" },
        powerMethod = powerMethod.trim().ifEmpty { "PATCH" },
        onPath = onPath.trim().ifEmpty { "/api/v1/state" },
        offPath = offPath.trim().ifEmpty { "/api/v1/state" },
        onBody = onBody,
        offBody = offBody
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = HubColors.Card,
        title = {
            Text(if (initialDevice == null) "Añadir dispositivo ESP32" else "Editar ESP32")
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nombre *") },
                    placeholder = { Text("Ej. Luz Salón") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = host,
                    onValueChange = { host = it },
                    label = { Text("IP o host .local *") },
                    placeholder = { Text("192.168.1.50 o esp32.local") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = room,
                    onValueChange = { room = it },
                    label = { Text("Zona / Grupo") },
                    placeholder = { Text("Salón, Taller, Jardín") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = configPath,
                    onValueChange = { configPath = it },
                    label = { Text("Ruta página configuración") },
                    placeholder = { Text("/ o /config") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                ExposedDropdownMenuBox(
                    expanded = typeExpanded,
                    onExpandedChange = { typeExpanded = !typeExpanded }
                ) {
                    OutlinedTextField(
                        value = type.label,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Tipo") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = typeExpanded) },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = typeExpanded,
                        onDismissRequest = { typeExpanded = false }
                    ) {
                        DeviceType.entries.forEach { item ->
                            DropdownMenuItem(
                                text = { Text(item.label) },
                                onClick = {
                                    type = item
                                    typeExpanded = false
                                }
                            )
                        }
                    }
                }

                ExposedDropdownMenuBox(
                    expanded = presetExpanded,
                    onExpandedChange = { presetExpanded = !presetExpanded }
                ) {
                    OutlinedTextField(
                        value = preset.label,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Perfil de endpoints") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = presetExpanded) },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = presetExpanded,
                        onDismissRequest = { presetExpanded = false }
                    ) {
                        EndpointPreset.entries.forEach { item ->
                            DropdownMenuItem(
                                text = { Text(item.label) },
                                onClick = {
                                    preset = item
                                    when (item) {
                                        EndpointPreset.V1_STATE -> {
                                            statusPath = "/api/v1/state"
                                            powerMethod = "PATCH"
                                            onPath = "/api/v1/state"
                                            offPath = "/api/v1/state"
                                            onBody = """{"power":true}"""
                                            offBody = """{"power":false}"""
                                        }
                                        EndpointPreset.REST_JSON -> {
                                            statusPath = "/api/status"
                                            powerMethod = "POST"
                                            onPath = "/api/power"
                                            offPath = "/api/power"
                                            onBody = """{"state":true}"""
                                            offBody = """{"state":false}"""
                                        }
                                        EndpointPreset.SIMPLE_GET -> {
                                            statusPath = "/status"
                                            powerMethod = "GET"
                                            onPath = "/on"
                                            offPath = "/off"
                                            onBody = ""
                                            offBody = ""
                                        }
                                        EndpointPreset.QUERY_GET -> {
                                            statusPath = "/status"
                                            powerMethod = "GET"
                                            onPath = "/relay?state=1"
                                            offPath = "/relay?state=0"
                                            onBody = ""
                                            offBody = ""
                                        }
                                        EndpointPreset.CUSTOM -> Unit
                                    }
                                    presetExpanded = false
                                }
                            )
                        }
                    }
                }

                if (preset == EndpointPreset.CUSTOM) {
                    OutlinedTextField(
                        value = statusPath,
                        onValueChange = { statusPath = it },
                        label = { Text("Ruta estado (GET)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = powerMethod,
                        onValueChange = { powerMethod = it },
                        label = { Text("Método (GET, POST o PATCH)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = onPath,
                        onValueChange = { onPath = it },
                        label = { Text("Ruta Encender") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = offPath,
                        onValueChange = { offPath = it },
                        label = { Text("Ruta Apagar") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = onBody,
                        onValueChange = { onBody = it },
                        label = { Text("Body ON") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = offBody,
                        onValueChange = { offBody = it },
                        label = { Text("Body OFF") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                OutlinedButton(
                    onClick = {
                        val draft = buildDraft()
                        if (draft.host.isBlank()) {
                            testResult = "Introduce primero una IP o host."
                            return@OutlinedButton
                        }
                        testResult = "Comprobando conexión..."
                        scope.launch {
                            val res = Esp32Client.fetchStatus(draft, timeoutMs)
                            testResult = res.fold(
                                onSuccess = { st ->
                                    val powerTxt = when (st.power) {
                                        true -> "ENCENDIDO"
                                        false -> "APAGADO"
                                        null -> "En línea"
                                    }
                                    "Conexión correcta: $powerTxt"
                                },
                                onFailure = { err -> "Error: ${err.message}" }
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Probar conexión")
                }

                testResult?.let {
                    Text(
                        text = it,
                        fontSize = 13.sp,
                        color = if (it.startsWith("Conexión")) HubColors.Emerald else HubColors.Amber,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }

                if (initialDevice != null) {
                    Spacer(Modifier.height(4.dp))
                    TextButton(
                        onClick = { onDelete(initialDevice.id) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Eliminar dispositivo", color = HubColors.Rose)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank() && host.isNotBlank(),
                onClick = { onSave(buildDraft()) }
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}
