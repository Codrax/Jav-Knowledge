package jav.knowledge

import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import jav.dcm.DcmConfigFile
import jav.dcm.DcmEngine
import jav.dcm.LogLevel
import jav.link.TlsIdentity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.time.Instant
import java.time.LocalTime
import kotlin.system.exitProcess

private const val USAGE = """
Jav knowledge & personality sync: keeps who Jav is and what it knows about the owner, for every brain.
It links to the proxy (CAP) like a device and offers the "knowledge" capability; brains read it through the
proxy's GET /knowledge?hash= (only when it changed).

  --debug-ui              open the realtime debug window
  --dir <folder>          knowledge.conf, personality.txt, facts.txt (default: ~/.config/jav-knowledge)
  --proxy <host[:port]>   the proxy to dial (default on first start: 127.0.0.1:7720, its HTTPS port; 7721 = old device port)
  --listen <port>         also wait for the proxy to connect here (default 0 = off)
  --name <name>           name on the proxy (default "knowledge")
  --pairing               print the block for the proxy's cap.conf and exit
  --render-png <file>     after 3 s, render the debug UI offscreen to a PNG and exit
"""

fun main(args: Array<String>) {
    val opts = parseArgs(args)
    if ("help" in opts) { println(USAGE.trimIndent()); return }

    val dir = File(opts["dir"] ?: defaultDir())
    dir.mkdirs()
    val confFile = File(dir, "knowledge.conf")
    var (config, created) = DcmConfigFile.load(confFile, opts["name"] ?: "knowledge")
    // It connects to the proxy (owner's design): dial by default, no listening port.
    if (created) config = config.copy(proxyHost = "127.0.0.1", proxyPort = 7720, listenPort = 0)
    opts["name"]?.let { config = config.copy(name = it) }
    opts["listen"]?.toIntOrNull()?.let { config = config.copy(listenPort = it) }
    opts["proxy"]?.let { p -> config = config.copy(proxyHost = p.substringBefore(':'), proxyPort = p.substringAfter(':', "").toIntOrNull() ?: 7720) }

    val changes = File(dir, "knowledge-changes.log")
    lateinit var engine: DcmEngine
    val store = KnowledgeStore(dir) { what ->
        runCatching { changes.appendText("${Instant.now()}\t$what\n") }
        engine.log(LogLevel.INFO, what)
    }
    val caps = listOf(KnowledgeCapability(store))
    if (created) DcmConfigFile.save(confFile, config, caps)
    if ("pairing" in opts) { print(config.proxyEntry()); return }
    val identity = TlsIdentity.loadOrCreate(File(dir, "knowledge-tls.p12"), "jav-knowledge ${config.uuid}")
    engine = DcmEngine(config, identity, "knowledge", caps, saveConfig = { DcmConfigFile.save(confFile, it, caps) })
    if (created) {
        engine.log(LogLevel.INFO, "First start: made a new identity in $confFile")
        println("\nAdd this to the proxy's device list (cap.conf):\n\n" + config.proxyEntry())
    }
    engine.log(LogLevel.INFO, "Knowledge in ${dir.absolutePath}: ${store.snapshot.value.facts.size} facts · hash ${store.snapshot.value.hash}")

    // Hand edits of personality.txt / facts.txt.
    CoroutineScope(Dispatchers.IO).launch {
        while (true) {
            delay(2_000)
            if (store.reloadIfChanged()) engine.log(LogLevel.INFO, "files changed: ${store.snapshot.value.facts.size} facts · hash ${store.snapshot.value.hash}")
        }
    }
    CoroutineScope(Dispatchers.Default).launch {
        engine.logEvents.collect { e -> if (e.level != LogLevel.DEBUG || "verbose" in opts) println("${LocalTime.now().toString().take(12)} ${e.level.name.padEnd(5)} ${e.message}") }
    }
    engine.start()
    Runtime.getRuntime().addShutdownHook(Thread { engine.close() })

    opts["render-png"]?.let { out ->
        Thread.sleep(3_000)
        val scene = androidx.compose.ui.ImageComposeScene(760, 1000, androidx.compose.ui.unit.Density(1f)) { KnowledgeDebugScreen(engine, store) }
        scene.render(0)
        val img = scene.render(1_000_000_000)
        File(out).writeBytes(img.encodeToData(org.jetbrains.skia.EncodedImageFormat.PNG)!!.bytes)
        println("Rendered $out")
        exitProcess(0)
    }
    if ("debug-ui" in opts) {
        application {
            Window(onCloseRequest = ::exitApplication, title = "Jav · knowledge · debug", state = rememberWindowState(width = 760.dp, height = 960.dp)) {
                KnowledgeDebugScreen(engine, store)
            }
        }
        exitProcess(0)
    } else Thread.currentThread().join()
}

private val isWindows = System.getProperty("os.name").lowercase().contains("win")

private fun defaultDir(): String =
    if (isWindows) (System.getenv("APPDATA") ?: System.getProperty("user.home")) + "\\jav-knowledge"
    else (System.getenv("XDG_CONFIG_HOME")?.ifBlank { null } ?: (System.getProperty("user.home") + "/.config")) + "/jav-knowledge"

private fun parseArgs(args: Array<String>): Map<String, String> {
    val flags = setOf("debug-ui", "help", "pairing", "verbose")
    val out = mutableMapOf<String, String>()
    var i = 0
    while (i < args.size) {
        val a = args[i].removePrefix("--")
        if (a in flags || a == "h") { out[if (a == "h") "help" else a] = ""; i++ } else { out[a] = args.getOrElse(i + 1) { "" }; i += 2 }
    }
    return out
}
