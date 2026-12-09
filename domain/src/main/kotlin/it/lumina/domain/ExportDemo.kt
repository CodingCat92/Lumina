package it.lumina.domain
import kotlinx.serialization.encodeToString
import java.io.File
/** Build-time utility only: no networking, no generated lessons. */
fun main(args:Array<String>) {
    val destination=File(args.firstOrNull() ?: "demo").apply { mkdirs() }
    listOf("ww1","ww2").forEach { key -> File(destination,"storia-$key.lumina").writeBytes(ContentPackage.write(HistoryCourses.adventure(key))) }
    val a=Demo.adventure()
    File(destination,"vulcani.lumina").writeBytes(ContentPackage.write(a))
    File(destination,"manifest.json").writeText(LuminaJson.encodeToString(PackageManifest(adventure=a)))
}
