package com.estanteria

import android.content.Context
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class Libro(val titulo: String, val portada: String, val paginas: Int)
data class Obra(val clave: String, val titulo: String, val autor: String)

fun cargar(c: Context): List<Libro> {
    val a = JSONArray(c.getSharedPreferences("datos", 0).getString("libros", "[]"))
    return List(a.length()) {
        val o = a.getJSONObject(it)
        Libro(o.getString("titulo"), o.getString("portada"), o.getInt("paginas"))
    }
}

fun guardar(c: Context, libros: List<Libro>) {
    val a = JSONArray()
    libros.forEach { a.put(JSONObject().put("titulo", it.titulo).put("portada", it.portada).put("paginas", it.paginas)) }
    c.getSharedPreferences("datos", 0).edit().putString("libros", a.toString()).apply()
}

private suspend fun pedir(ruta: String): JSONObject = withContext(Dispatchers.IO) {
    val con = URL("https://openlibrary.org$ruta").openConnection() as HttpURLConnection
    con.connectTimeout = 15000
    con.readTimeout = 20000
    con.setRequestProperty("User-Agent", "Estanteria/1.0")
    try { JSONObject(con.inputStream.bufferedReader().readText()) } finally { con.disconnect() }
}

suspend fun buscar(titulo: String): List<Obra> {
    val q = URLEncoder.encode(titulo, "UTF-8")
    val a = pedir("/search.json?q=$q&lang=es&limit=8&fields=key,title,author_name").getJSONArray("docs")
    return List(a.length()) {
        val o = a.getJSONObject(it)
        Obra(o.getString("key"), o.optString("title"), o.optJSONArray("author_name")?.optString(0) ?: "")
    }
}

suspend fun ediciones(obra: Obra): List<Libro> {
    val a = pedir("${obra.clave}/editions.json?limit=100").getJSONArray("entries")
    return (0 until a.length()).mapNotNull {
        val e = a.getJSONObject(it)
        val id = e.optJSONArray("covers")?.optLong(0) ?: 0L
        if (id <= 0) return@mapNotNull null
        val es = e.optJSONArray("languages")?.toString()?.contains("spa") == true
        es to Libro(obra.titulo, "https://covers.openlibrary.org/b/id/$id-M.jpg", e.optInt("number_of_pages"))
    }.sortedByDescending { it.first }.map { it.second }
}
