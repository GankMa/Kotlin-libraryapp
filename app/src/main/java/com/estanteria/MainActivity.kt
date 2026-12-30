package com.estanteria

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlin.math.abs
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme(colorScheme = darkColorScheme()) { Pantalla() } }
    }
}

@Composable
fun Pantalla() {
    val contexto = LocalContext.current
    val alcance = rememberCoroutineScope()
    var libros by remember { mutableStateOf(cargar(contexto)) }
    var titulo by remember { mutableStateOf("") }
    var obras by remember { mutableStateOf(listOf<Obra>()) }
    var portadas by remember { mutableStateOf(listOf<Libro>()) }
    var aviso by remember { mutableStateOf("") }
    var elegido by remember { mutableStateOf<Int?>(null) }
    var tarea by remember { mutableStateOf<Job?>(null) }

    fun consultar(bloque: suspend () -> Unit) {
        tarea?.cancel()
        aviso = "Buscando…"
        tarea = alcance.launch {
            try { bloque() }
            catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (e: Exception) { aviso = "No pude conectar. Revisa tu internet." }
        }
    }

    Surface(Modifier.fillMaxSize(), color = Color(0xFF2B1D19)) {
        Column(Modifier.systemBarsPadding().verticalScroll(rememberScrollState()).padding(12.dp)) {
            Text("Mi estantería", style = MaterialTheme.typography.headlineMedium)
            OutlinedTextField(titulo, { titulo = it }, Modifier.fillMaxWidth(), label = { Text("Título del libro") })
            Button(enabled = titulo.isNotBlank(), onClick = {
                portadas = emptyList()
                consultar {
                    obras = buscar(titulo)
                    aviso = if (obras.isEmpty()) "Sin resultados" else "¿Cuál libro es?"
                }
            }) { Text("Buscar portadas") }
            Text(aviso)
            obras.forEach { o ->
                TextButton(onClick = {
                    obras = emptyList()
                    consultar {
                        portadas = ediciones(o)
                        aviso = if (portadas.isEmpty()) "No hay portadas" else "Toca tu portada"
                    }
                }) { Text("${o.titulo} · ${o.autor}") }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(portadas) { p ->
                    AsyncImage(p.portada, "Portada", Modifier.size(90.dp, 135.dp).clickable {
                        libros = libros + p
                        guardar(contexto, libros)
                        portadas = emptyList()
                        aviso = "Libro añadido"
                    })
                }
            }
            val estantes = libros.indices.chunked(6)
            repeat(maxOf(4, estantes.size)) { n ->
                Row(
                    Modifier.fillMaxWidth().height(180.dp).background(Color(0xFF1C2A20))
                        .horizontalScroll(rememberScrollState()).padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    estantes.getOrNull(n)?.forEach { i -> Lomo(libros[i]) { elegido = i } }
                }
                Box(Modifier.fillMaxWidth().height(14.dp).background(
                    Brush.verticalGradient(listOf(Color(0xFFA9743F), Color(0xFF3A2012)))))
            }
        }
    }

    elegido?.let { i ->
        AlertDialog(
            onDismissRequest = { elegido = null },
            title = { Text(libros[i].titulo) },
            text = { AsyncImage(libros[i].portada, "Portada", Modifier.size(160.dp, 240.dp)) },
            confirmButton = { TextButton(onClick = { elegido = null }) { Text("Cerrar") } },
            dismissButton = {
                TextButton(onClick = {
                    elegido = null
                    libros = libros.filterIndexed { j, _ -> j != i }
                    guardar(contexto, libros)
                }) { Text("Quitar libro") }
            }
        )
    }
}

@Composable
fun Lomo(libro: Libro, alTocar: () -> Unit) {
    val colores = listOf(0xFF8C3B2A, 0xFF5F6B3A, 0xFF233A55, 0xFFB9772F, 0xFF4F3426, 0xFF6D2F45)
    val n = abs(libro.titulo.hashCode() % 1000)
    val grosor = if (libro.paginas == 0) 38 else (14 + libro.paginas * 8 / 100).coerceIn(22, 70)
    Box(
        Modifier.padding(end = 2.dp).size(grosor.dp, (140 + n % 32).dp)
            .background(Color(colores[n % colores.size])).clickable(onClick = alTocar),
        contentAlignment = Alignment.Center
    ) {
        Text(libro.titulo, Modifier.requiredWidth(130.dp).rotate(90f), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
